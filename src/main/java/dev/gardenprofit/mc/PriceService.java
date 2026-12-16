package dev.gardenprofit.mc;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.gardenprofit.GardenProfit;
import dev.gardenprofit.config.ConfigManager;
import dev.gardenprofit.core.price.PriceSource;
import dev.gardenprofit.core.price.Quote;
import dev.gardenprofit.core.text.Text;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Preise (aus BlazeUtils, erweitert um Instant Buy/NPC/Potion-IDs). Lädt im Hintergrund – nie im Render-/Tick-Thread:
 * Bazaar alle 15 s (in der Garden, sonst alle 5 min), Lowest BIN, Items-API (Namen → IDs, NPC-Preis) stündlich.
 * Normale Webabrufe – keine Minecraft-Server-Kommunikation. Letzter Stand in config/gardenprofit/prices.json.
 */
public final class PriceService implements PriceSource {
	private static final String BAZAAR = "https://api.hypixel.net/v2/skyblock/bazaar";
	private static final String ITEMS = "https://api.hypixel.net/v2/resources/skyblock/items";
	private static final String LOWEST_BIN = "https://moulberry.codes/lowestbin.json";
	private static final long ITEMS_EVERY_MS = 60 * 60_000L;

	/** Anzeigenamen, die die Items-API nicht kennt (❓ per /gardenprofit price prüfen). */
	public static final Map<String, String> ID_OVERRIDES = Map.of(
			"douce pluie de stinky cheese i potion", "POTION_STINKY_CHEESE;1",
			"harvest harbinger v potion", "POTION_HARVEST_HARBINGER;5",
			"brass", "SKYBLOCK_COPPER",
			"copper", "SKYBLOCK_COPPER");

	/** Auf Platte gespeicherter Stand. Arrays: [sellOffer, instantSell, instantBuy, lowestBin, npc]. */
	static final class Cache {
		long savedAt;
		Map<String, double[]> quotes = new HashMap<>();
		Map<String, String> names = new HashMap<>();
	}

	private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
	private ScheduledExecutorService scheduler;
	/** ID → Preise */
	private volatile Map<String, Quote> quotes = Map.of();
	/** Name klein → ID */
	private volatile Map<String, String> nameToId = Map.of();
	/** ID → Anzeigename */
	private volatile Map<String, String> idToName = Map.of();
	private volatile Map<String, Double> idNpc = Map.of();
	private volatile long itemsLoadedAt = -1;
	private volatile long lastUpdate = -1;
	private volatile long lastSaved = -1;
	private volatile String lastError = "";
	private volatile boolean errorLogged;
	/** Vom Tick gesetzt: in der Garden schneller abrufen. */
	public static volatile boolean fast;

	private static java.nio.file.Path cacheFile() {
		return ConfigManager.dataDir().resolve("prices.json");
	}

	public synchronized void start() {
		if (scheduler != null) return;
		try {
			Cache c = ConfigManager.read(cacheFile(), Cache.class);
			if (c != null && c.quotes != null && !c.quotes.isEmpty()) {
				quotes = toQuotes(c.quotes);
				if (c.names != null) setNames(c.names);
				lastUpdate = c.savedAt;
			}
		} catch (Exception e) {
			GardenProfit.LOG.debug("Preis-Cache nicht lesbar: {}", e.toString());
		}
		scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
			Thread t = new Thread(r, "GardenProfit prices");
			t.setDaemon(true);
			return t;
		});
		scheduler.schedule(this::loop, 0, TimeUnit.SECONDS);
	}

	private void loop() {
		try {
			refreshNow();
		} finally {
			if (scheduler != null) scheduler.schedule(this::loop, fast ? 15 : 300, TimeUnit.SECONDS);
		}
	}

	private void setNames(Map<String, String> idNames) {
		Map<String, String> n2i = new HashMap<>();
		idNames.forEach((id, name) -> n2i.putIfAbsent(normalize(name), id));
		ID_OVERRIDES.forEach(n2i::put);
		nameToId = n2i;
		idToName = Map.copyOf(idNames);
	}

	private static Map<String, Quote> toQuotes(Map<String, double[]> m) {
		Map<String, Quote> out = new HashMap<>();
		m.forEach((id, a) -> {
			if (a != null && a.length >= 5) out.put(id, new Quote(a[0], a[1], a[2], a[3], a[4]));
		});
		return out;
	}

	public void refreshNow() {
		try {
			boolean needItems = idToName.isEmpty() || System.currentTimeMillis() - itemsLoadedAt > ITEMS_EVERY_MS;
			CompletableFuture<String> bz = get(BAZAAR), bin = get(LOWEST_BIN), items = needItems ? get(ITEMS) : null;
			if (items != null) {
				Map<String, String> names = new HashMap<>();
				Map<String, Double> npcs = new HashMap<>();
				for (JsonElement el : JsonParser.parseString(items.get(20, TimeUnit.SECONDS)).getAsJsonObject().getAsJsonArray("items")) {
					JsonObject o = el.getAsJsonObject();
					if (!o.has("name") || !o.has("id")) continue;
					String id = o.get("id").getAsString();
					names.put(id, Text.clean(o.get("name").getAsString()));
					if (o.has("npc_sell_price")) npcs.put(id, o.get("npc_sell_price").getAsDouble());
				}
				setNames(names);
				idNpc = npcs;
				itemsLoadedAt = System.currentTimeMillis();
			}
			Map<String, double[]> raw = new HashMap<>();
			boolean binFailed = false;
			try {
				JsonObject bins = JsonParser.parseString(bin.get(15, TimeUnit.SECONDS)).getAsJsonObject();
				for (Map.Entry<String, JsonElement> e : bins.entrySet()) {
					raw.put(e.getKey(), new double[]{Double.NaN, Double.NaN, Double.NaN, e.getValue().getAsDouble(), Double.NaN});
				}
			} catch (Exception e) {
				binFailed = true;
			}
			JsonObject products = JsonParser.parseString(bz.get(15, TimeUnit.SECONDS)).getAsJsonObject().getAsJsonObject("products");
			for (Map.Entry<String, JsonElement> e : products.entrySet()) {
				JsonObject qs = e.getValue().getAsJsonObject().getAsJsonObject("quick_status");
				if (qs == null) continue;
				// Hypixel: buyPrice = niedrigstes Verkaufsangebot (Sell Offer, zugleich Instant Buy), sellPrice = höchste Kauforder (Instant Sell)
				double offer = qs.has("buyPrice") ? qs.get("buyPrice").getAsDouble() : Double.NaN;
				double instant = qs.has("sellPrice") ? qs.get("sellPrice").getAsDouble() : Double.NaN;
				double[] a = raw.computeIfAbsent(e.getKey(), k -> new double[]{Double.NaN, Double.NaN, Double.NaN, Double.NaN, Double.NaN});
				a[0] = offer;
				a[1] = instant;
				a[2] = offer;
			}
			for (Map.Entry<String, Double> e : idNpc.entrySet()) {
				double[] a = raw.computeIfAbsent(e.getKey(), k -> new double[]{Double.NaN, Double.NaN, Double.NaN, Double.NaN, Double.NaN});
				a[4] = e.getValue();
			}
			if (raw.isEmpty()) throw new IllegalStateException("no prices");
			quotes = toQuotes(raw);
			lastUpdate = System.currentTimeMillis();
			errorLogged = false;
			lastError = binFailed ? "Lowest BIN unreachable" : "";
			if (lastUpdate - lastSaved >= 5 * 60_000) {
				lastSaved = lastUpdate;
				Cache c = new Cache();
				c.savedAt = lastUpdate;
				c.quotes = raw;
				c.names = new HashMap<>(idToName);
				ConfigManager.save(cacheFile(), c);
			}
		} catch (Exception e) {
			lastError = quotes.isEmpty() ? "Prices unreachable" : "offline – using last known prices";
			if (!errorLogged) {
				errorLogged = true;
				GardenProfit.LOG.warn("Preis-Update fehlgeschlagen (weitere Fehler werden nicht geloggt): {}", e.toString());
			}
		}
	}

	private CompletableFuture<String> get(String url) {
		HttpRequest req = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(15))
				.header("User-Agent", "GardenProfit (Minecraft mod)").GET().build();
		return http.sendAsync(req, HttpResponse.BodyHandlers.ofString()).thenApply(HttpResponse::body);
	}

	static String normalize(String name) {
		return Text.clean(name).replace("◆", "").strip().toLowerCase(Locale.ROOT);
	}

	/** Schlüssel (ID oder Name) → ID, oder null. Potions: mit und ohne „;Level“ (Coflnet vs. NEU). */
	public String resolveId(String key) {
		if (key == null) return null;
		if (quotes.containsKey(key) || idToName.containsKey(key)) return key;
		String id = nameToId.get(normalize(key));
		if (id != null) return id;
		int semi = key.indexOf(';');
		if (semi > 0 && quotes.containsKey(key.substring(0, semi))) return key.substring(0, semi);
		return null;
	}

	/** Nur für /gardenprofit sim ohne geladene Preise: Beispielpreise, damit das Panel etwas zeigt. */
	private static final Map<String, Double> DEMO = Map.ofEntries(Map.entry("POTATO_ITEM", 3.0), Map.entry("Enchanted Potato", 480.0),
			Map.entry("Mutant Nether Wart", 1_200_000.0), Map.entry("PLANT_MATTER", 1_600.0), Map.entry("Cropie", 26_000.0),
			Map.entry("Enchanted Melon Slice", 330.0), Map.entry("ENCHANTMENT_GREEN_THUMB_1", 4_200_000.0),
			Map.entry("Jacob's Ticket", 9_000.0), Map.entry("Flowering Bouquet", 30_000.0), Map.entry("Enchanted Hay Bale", 190_000.0),
			Map.entry("ENCHANTMENT_TURBO_CACTI_1", 18_000.0), Map.entry("Overclocker 3000", 350_000.0), Map.entry("JACOBS_TICKET", 9_000.0), Map.entry("POTION_STINKY_CHEESE;1", 745_000.0));
	public static volatile boolean demo;

	@Override
	public Quote quote(String key) {
		if (demo && quotes.isEmpty()) {
			Double d = DEMO.get(key);
			return d == null ? Quote.NONE : new Quote(d, d, d, Double.NaN, Double.NaN);
		}
		String id = resolveId(key);
		if (id == null) return Quote.NONE;
		Quote q = quotes.get(id);
		if (q == null && id.indexOf(';') > 0) q = quotes.get(id.substring(0, id.indexOf(';')));
		if (q == null && id.startsWith("POTION_") && id.indexOf(';') < 0) q = quotes.get(id + ";1");
		return q == null ? Quote.NONE : q;
	}

	@Override
	public String displayName(String key) {
		if (key == null) return "";
		String n = idToName.get(key);
		return n != null ? n : key;
	}

	public long lastUpdateMillis() {
		return lastUpdate;
	}

	public String lastError() {
		return lastError;
	}

	public int known() {
		return quotes.size();
	}
}
