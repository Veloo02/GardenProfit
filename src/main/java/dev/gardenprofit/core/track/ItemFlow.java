package dev.gardenprofit.core.track;

import dev.gardenprofit.core.crop.CropType;
import dev.gardenprofit.core.parse.Patterns;
import dev.gardenprofit.core.parse.SackChangeParser.Change;
import dev.gardenprofit.core.parse.SackChangeParser;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Item-Zugänge über Sacks + Inventar (Nutzerwunsch 20.12.: „alles über Sacks, aber manche Items gehen ins Inventar“).
 * Regeln: DATENMODELL §6a.
 * <ul>
 *   <li><b>Sack-Meldung</b> (G12): „+“-Zeilen der gezählten Sacks sind Zugänge. Davon abgezogen wird, was man kurz vorher
 *   im Sack-Menü aus dem Inventar eingelagert hat. „-“-Zeilen heben Inventar-Zugänge desselben Items auf (Herausholen, /gfs).</li>
 *   <li><b>Inventar</b>: Zugang bekannter Sack-Items ohne offenes Menü → wird {@link #HOLD_MS} zurückgehalten
 *   (die Sack-Meldung kommt bis zu 30 s später) und dann gezählt. Abgang ohne Menü (Compactor, Wegwerfen) → Minus.</li>
 *   <li><b>Erwartungen</b> aus dem Chat (Pest-Drop, Rare Crop, Crop Fever, Visitor/Contest): ordnen den Zugang einer Quelle zu.
 *   Kommt das Item nicht an (Pet, Stash …), wird nach {@link #EXPECT_MS} aus dem Chat gebucht. Visitor/Contest sind schon gebucht
 *   → passende Zugänge werden verschluckt.</li>
 * </ul>
 */
public final class ItemFlow {
	public static final long HOLD_MS = 35_000, EXPECT_MS = 45_000, TRANSFER_MS = 40_000, SETTLE_MS = 1_000;

	/** Bucht eine (auch negative) Item-Menge. */
	public interface Booker {
		void book(Source s, String item, long amount);
	}

	private static final class Pending {
		final Source source;
		final String item, key;
		long left;
		final long until;
		final boolean book;

		Pending(Source source, String item, long left, long until, boolean book) {
			this.source = source;
			this.item = item;
			this.key = norm(item);
			this.left = left;
			this.until = until;
			this.book = book;
		}
	}

	/** Drops, die in keinen Sack gehen, aber immer zählen (Nutzer 20.12.): Name → Quelle. */
	static final Map<String, Source> ALWAYS = Map.ofEntries(
			Map.entry("overclocker 3000", Source.PESTS),
			Map.entry("tool exp capsule", Source.FARMING),
			Map.entry("rarefinder chip", Source.FARMING),
			Map.entry("quickdraw chip", Source.FARMING),
			Map.entry("bookworm's favorite book", Source.PESTS),
			Map.entry("clipped wings", Source.PESTS),
			Map.entry("chirping stereo", Source.PESTS),
			Map.entry("squeaky toy", Source.PESTS),
			Map.entry("wriggling larva", Source.PESTS),
			Map.entry("feast flask", Source.FARMING)); // unter Finnegan → FINNEGAN (GardenTracker.route)

	private final Booker booker;
	private final List<Pending> expected = new ArrayList<>();
	/** Inventar-Zugänge in der Wartezeit (source = null). */
	private final List<Pending> held = new ArrayList<>();
	/** Im Sack-Menü aus dem Inventar eingelagert (source = null). */
	private final List<Pending> transferred = new ArrayList<>();
	/** Aus dem Sack genommen (Minus-Zeile ohne Menü): wartet auf den passenden Inventar-Zugang, sonst Verlust. */
	private final List<Pending> withdrawn = new ArrayList<>();
	/** Gelernte Sack-Items: Name (klein) → Sack. */
	private final Map<String, String> known = new LinkedHashMap<>();

	private Map<String, Long> base;
	private Map<String, Long> openBase;
	private boolean menuWasOpen, sackMenu;
	private long settleUntil;

	/** Art eines Menüs: Composter und Crafting verbrauchen Items, alles andere (Bazaar, Visitor …) nicht. */
	enum MenuKind { NONE, OTHER, FEAST, CRAFT, COMPOSTER }

	private record MenuSpan(MenuKind kind, long from, long to) {
	}

	/** Zuletzt offene Menüs (für die Sack-Meldung, die bis 30 s später kommt). */
	private final ArrayDeque<MenuSpan> menus = new ArrayDeque<>();
	private MenuKind openKind = MenuKind.NONE;
	private String openTitle;
	private long openedAt;

	static MenuKind kind(String title) {
		if (title == null) return MenuKind.OTHER;
		if (Patterns.get("composterMenu").matcher(title).matches()) return MenuKind.COMPOSTER;
		if (Patterns.get("craftMenu").matcher(title).matches()) return MenuKind.CRAFT;
		if (Patterns.get("feastMenu").matcher(title).matches()) return MenuKind.FEAST;
		return MenuKind.OTHER;
	}

	/** Wichtigstes Menü im Zeitraum [from, to]: Composter vor Crafting vor anderen. */
	private MenuKind menuIn(long from, long to) {
		MenuKind k = MenuKind.NONE;
		List<MenuSpan> all = new ArrayList<>(menus);
		if (menuWasOpen) all.add(new MenuSpan(openKind, openedAt, Long.MAX_VALUE));
		for (MenuSpan m : all) {
			if (m.to() < from || m.from() > to) continue;
			if (m.kind().ordinal() > k.ordinal()) k = m.kind();
		}
		return k;
	}

	/** Composter-Verbrauch: Crops/Farm-Items sind Input (zum Verkaufswert), alles andere Fuel (Nutzer 20.12.). */
	private void composterUse(String item, long amount) {
		if (amount <= 0) return;
		booker.book(CropType.isFarmItem(item) || CropType.isFarmItem(item.replaceFirst("^Box of ", "")) ? Source.COMPOSTER_INPUT
				: Source.COMPOSTER_FUEL, bookKey(item), amount);
	}

	private long supercraftAt = Long.MIN_VALUE / 4;

	/** „You Supercrafted …“: Zutaten kommen aus dem Sack, die nächste Minus-Zeile sind verbrauchte Zutaten. */
	public void onSupercraft(long now) {
		supercraftAt = now;
	}

	/** „Added … to the composter!“: Menü ist der Composter, egal wie es heißt. */
	public void onComposter(long now) {
		if (menuWasOpen) openKind = MenuKind.COMPOSTER;
		else menus.addLast(new MenuSpan(MenuKind.COMPOSTER, now - 5_000, now));
	}

	/** Composter-Menü gerade offen (Titel oder Chat „Added … to the composter!“). */
	public boolean composterOpen() {
		return menuWasOpen && openKind == MenuKind.COMPOSTER;
	}

	static boolean isCompost(String item) {
		return item != null && (item.equalsIgnoreCase("Compost") || item.equalsIgnoreCase("COMPOST"));
	}

	public ItemFlow(Booker booker) {
		this.booker = booker;
	}

	static String norm(String item) {
		return item.toLowerCase(Locale.ROOT);
	}

	// ------------------------------------------------------------------ gelernte Items

	public Map<String, String> known() {
		return known;
	}

	public void setKnown(Map<String, String> m) {
		known.clear();
		if (m != null) m.forEach((k, v) -> {
			if (k != null && v != null) known.put(norm(k), v);
		});
	}

	/** Zählt ein Inventar-Item? Gelerntes Sack-Item, Crop oder gerade erwartet. */
	public boolean tracked(String item) {
		if (item == null || item.isEmpty()) return false;
		if (known.containsKey(norm(item)) || ALWAYS.containsKey(norm(item)) || CropType.isFarmItem(item)) return true;
		for (Pending p : expected) if (p.key.equals(norm(item))) return true;
		return false;
	}

	/** Standardquelle eines Items: Agronomy Sack und Crops → Farming, sonst Pests. */
	public Source defaultSource(String item, String sack) {
		String s = sack != null ? sack : known.get(norm(item));
		if (s != null) {
			if (SackChangeParser.greenhouse(s)) return Source.GREENHOUSE;
			return SackChangeParser.farming(s) ? Source.FARMING : Source.PESTS;
		}
		Source fixed = ALWAYS.get(norm(item));
		if (fixed != null) return fixed;
		return CropType.isFarmItem(item) ? Source.FARMING : Source.PESTS;
	}

	// ------------------------------------------------------------------ Eingänge

	/**
	 * Chat hat ein Item angekündigt. @param book true = wird erst hier gebucht (Pests, Rare Crop, Crop Fever),
	 * false = schon anderswo gebucht, passenden Zugang nur verschlucken (Visitor, Contest)
	 */
	public void expect(Source s, String item, long amount, boolean book, long now) {
		if (item == null || amount <= 0) return;
		expected.add(new Pending(s, item, amount, now + EXPECT_MS, book));
	}

	/** G12 ohne Zeitfenster (30 s). */
	public void onSack(List<Change> changes, boolean active, long now) {
		onSack(changes, active, 30_000, now);
	}

	/**
	 * G12. @param active in der Garden (oder gerade erst verlassen) – sonst nur lernen
	 * @param windowMs Zeitraum der Meldung („Last 28s.“)
	 */
	/** Im Greenhouse-Plot: jeder Sack und jeder Inventar-Zugang zählt (Mutationen, Nutzerwunsch 20.12.). */
	public boolean greenhouse;

	private boolean trackedSack(String sack) {
		return greenhouse || SackChangeParser.tracked(sack);
	}

	public void onSack(List<Change> changes, boolean active, long windowMs, long now) {
		// Menü im Zeitraum offen → Abgänge sind Umlagern/Visitor/Bazaar/Composter (eigene Regeln), kein Verlust
		MenuKind menu = menuIn(now - windowMs - SETTLE_MS, now);
		boolean menuInWindow = menu != MenuKind.NONE;
		// Selbst-Pressen des Enchanted Agronomy Sack (+118 Enchanted Wheat ↔ -18,880 Wheat) immer verrechnen,
		// auch wenn im Zeitraum ein Menü offen war (Dump 20.12.: sonst 55k Wheat zu viel)
		Map<CropType, Long> compacted = new EnumMap<>(CropType.class);
		for (Change c : changes) {
			CropType from = compactedFrom(c.item());
			if (from != null && c.delta() > 0 && trackedSack(c.sack()))
				compacted.merge(from, c.delta() * from.enchantedFactor, Long::sum);
		}
		// Zweite Pressstufe im Sack (+2 Enchanted Baked Potato, -320 Enchanted Potato): reines Umwandeln von schon
		// gezählten Items → beide Zeilen auslassen (sonst Minus bei Farming und Plus mit falscher Quelle). Nicht beim Supercraft.
		boolean craftedNow = supercraftAt >= now - windowMs - 5_000;
		// Nur so viel auslassen, wie die Zutat hergibt: echte Drops derselben Sorte bleiben.
		Map<String, Long> skipPlus = new HashMap<>(), skipMinus = new HashMap<>();
		if (!craftedNow) {
			Map<String, Long> plus = new HashMap<>(), minus = new HashMap<>();
			for (Change c : changes) {
				if (trackedSack(c.sack())) (c.delta() > 0 ? plus : minus).merge(norm(c.item()), Math.abs(c.delta()), Long::sum);
			}
			plus.forEach((p, made) -> {
				String from = CropType.SECOND_TIER.get(p);
				int factor = CropType.secondTierFactor(p);
				long pressed = from == null ? 0 : Math.min(made, minus.getOrDefault(from, 0L) / factor);
				if (pressed <= 0) return;
				skipPlus.put(p, pressed);
				skipMinus.merge(from, pressed * factor, Long::sum);
			});
		}
		for (Change change : changes) {
			if (!trackedSack(change.sack())) continue;
			known.put(norm(change.item()), change.sack());
			if (!active) continue;
			Change c = without(change, change.delta() > 0 ? skipPlus : skipMinus);
			if (c.delta() == 0) continue;
			if (c.delta() < 0) {
				// Sack presst selbst (-640 Wheat, +4 Enchanted Wheat) bzw. /gfs ins Inventar → Minus verrechnen
				long loss = c.delta();
				CropType raw = rawCrop(c.item());
				long credit = raw != null ? compacted.getOrDefault(raw, 0L) : 0;
				if (credit > 0) {
					long pressed = Math.min(-loss, credit);
					compacted.put(raw, credit - pressed);
					booker.book(defaultSource(c.item(), c.sack()), bookKey(c.item()), -pressed);
					loss += pressed;
				}
				// Sack → Inventar (/gfs, „Moved … to your inventory“): wartende Inventar-Zugänge aufheben, egal welches Menü
				if (loss < 0) loss += take(held, c.item(), -loss, now);
				boolean crafted = supercraftAt >= now - windowMs - 5_000;
				if (loss < 0 && crafted && CropType.isFarmItem(c.item())) {
					// Supercraft aus dem Sack (Enchanted Seeds → Box of Seeds): Zutaten weg, Ergebnis zählt dafür (Nutzer 20.12.: sonst doppelt)
					booker.book(defaultSource(c.item(), c.sack()), bookKey(c.item()), loss);
					continue;
				}
				if (loss < 0 && menu == MenuKind.COMPOSTER) {
					composterUse(c.item(), -loss); // aus dem Sack in den Composter
					continue;
				}
				if (loss < 0 && menu == MenuKind.CRAFT && CropType.isFarmItem(c.item())) {
					// Super-Craft aus dem Sack (Seeds → Box of Seeds): Zutaten weg, Ergebnis zählt dafür (Nutzer 20.12.: sonst doppelt)
					booker.book(defaultSource(c.item(), c.sack()), bookKey(c.item()), loss);
					continue;
				}
				if (loss < 0 && !menuInWindow) {
					// Sack → Inventar (Dump 20.12.: 6 Vinyls herausgenommen): Rest auf den Inventar-Zugang warten lassen
					withdrawn.add(new Pending(defaultSource(c.item(), c.sack()), c.item(), -loss, now + TRANSFER_MS, true));
				}
				continue;
			}
			if (menu == MenuKind.COMPOSTER && isCompost(c.item())) {
				gain(c.item(), c.delta(), Source.COMPOSTER, now); // abgeholtes Compost (schon per Chat gebucht → verschluckt)
				continue;
			}
			long n = c.delta() - take(transferred, c.item(), c.delta(), now);
			if (n > 0) gain(c.item(), n, defaultSource(c.item(), c.sack()), now);
		}
	}

	/** Umgewandelte Menge aus der Zeile herausnehmen (und aus {@code skip} streichen). */
	private static Change without(Change c, Map<String, Long> skip) {
		long cut = Math.min(Math.abs(c.delta()), skip.getOrDefault(norm(c.item()), 0L));
		if (cut == 0) return c;
		skip.merge(norm(c.item()), -cut, Long::sum);
		return new Change(c.item(), c.delta() - Long.signum(c.delta()) * cut, c.sack());
	}

	/**
	 * Eigenes Inventar (Anzeigename → Anzahl, alle Items). @param menuOpen ein Container-Menü ist offen
	 * @param menuTitle Titel des Menüs (für Sack-Menü)
	 */
	public void onInventory(Map<String, Long> counts, boolean menuOpen, String menuTitle, long now) {
		if (base == null) {
			base = counts;
			if (!menuOpen) return;
		}
		if (menuOpen && menuWasOpen && !Objects.equals(menuTitle, openTitle)) closeMenu(base, now); // Menü gewechselt
		if (menuOpen) {
			if (!menuWasOpen) {
				menuWasOpen = true;
				openBase = base;
				openTitle = menuTitle;
				openKind = kind(menuTitle);
				if (openKind == MenuKind.FEAST) feastSource = grandFeast(menuTitle) ? Source.FINNEGAN : Source.FARMING;
				openedAt = now;
				sackMenu = menuTitle != null && Patterns.get("sackMenu").matcher(menuTitle).matches();
			}
			base = counts;
			return;
		}
		if (menuWasOpen) {
			feastSettle = openKind == MenuKind.FEAST ? feastSource : null;
			closeMenu(counts, now);
			settleUntil = now + SETTLE_MS;
			base = counts;
		}
		if (now < settleUntil) {
			if (feastSettle != null) feastRewards(base, counts, feastSettle, now); // Belohnung kam erst nach dem Schließen an
			base = counts;
			return;
		}
		Set<String> keys = new HashSet<>(base.keySet());
		keys.addAll(counts.keySet());
		for (String k : keys) {
			long d = counts.getOrDefault(k, 0L) - base.getOrDefault(k, 0L);
			boolean gh = greenhouse && !tracked(k);
			if (d == 0 || !(tracked(k) || gh)) continue;
			if (d > 0) {
				d -= take(withdrawn, k, d, now);
				d -= take(transferred, k, d, now); // gerade erst verschwunden (weggeworfen und aufgehoben) → kein neuer Drop
				if (d > 0) held.add(new Pending(gh ? Source.GREENHOUSE : null, k, d, now + HOLD_MS, false));
			} else if (CropType.isFarmItem(k)) booker.book(defaultSource(k, null), bookKey(k), d); // Compactor: −160 Crops, +1 Enchanted
			// Drops, die später benutzt/verkauft/weggeworfen werden (Overclocker aufs Tool, Capsule), bleiben Profit (Nutzer 20.12.);
			// landet das Item im Sack, wird der Sack-Zugang verschluckt
			else transferred.add(new Pending(null, k, -d, now + TRANSFER_MS, false));
		}
		base = counts;
	}

	/** Quelle für Belohnungen aus dem gerade offenen Feast-Menü und für die Sekunde nach dem Schließen (sonst null). */
	private Source feastSource, feastSettle;

	/** „Grand Feast“ (Finnegan) statt „Harvest Feast“. */
	static boolean grandFeast(String title) {
		if (title == null) return false;
		var m = Patterns.get("feastMenu").matcher(title);
		return m.matches() && m.group("grand") != null;
	}

	/** Bei Feast Chef Ted abgeholt (Feast Flask …): alles Neue außer Crops und den unverkäuflichen Carnival Tickets. */
	private void feastRewards(Map<String, Long> from, Map<String, Long> to, Source s, long now) {
		for (Map.Entry<String, Long> e : to.entrySet()) {
			long d = e.getValue() - from.getOrDefault(e.getKey(), 0L);
			if (d > 0 && !CropType.isFarmItem(e.getKey()) && !norm(e.getKey()).equals("carnival ticket")) gain(e.getKey(), d, s, now);
		}
	}

	/** Menü zu (oder gewechselt): Inventar-Unterschied seit dem Öffnen je nach Menüart auswerten. */
	private void closeMenu(Map<String, Long> counts, long now) {
		menuWasOpen = false;
		menus.addLast(new MenuSpan(openKind, openedAt, now));
		while (menus.size() > 20 || (!menus.isEmpty() && menus.peekFirst().to() < now - 120_000)) menus.removeFirst();
		if (openBase != null && openKind == MenuKind.FEAST) feastRewards(openBase, counts, feastSource, now);
		else if (openBase != null) {
			Set<String> keys = new HashSet<>(openBase.keySet());
			keys.addAll(counts.keySet());
			for (String k : keys) {
				long d = counts.getOrDefault(k, 0L) - openBase.getOrDefault(k, 0L);
				if (d == 0) continue;
				if (openKind == MenuKind.COMPOSTER) {
					if (d < 0) composterUse(k, -d); // in den Composter gelegt
					else if (isCompost(k)) gain(k, d, Source.COMPOSTER, now); // Compost abgeholt
				} else if (openKind == MenuKind.CRAFT && CropType.isFarmItem(k)) {
					booker.book(defaultSource(k, null), bookKey(k), d); // Zutaten weg, Ergebnis dazu
				} else if (sackMenu && d < 0 && tracked(k)) {
					transferred.add(new Pending(null, k, -d, now + TRANSFER_MS, false));
				}
			}
		}
		openBase = null;
		openTitle = null;
		openKind = MenuKind.NONE;
	}

	/** Jeden Tick: zurückgehaltene Inventar-Zugänge zählen, abgelaufene Erwartungen aus dem Chat buchen. */
	public void tick(long now) {
		for (Iterator<Pending> it = held.iterator(); it.hasNext(); ) {
			Pending p = it.next();
			if (p.left <= 0) {
				it.remove();
			} else if (p.until <= now) {
				it.remove();
				gain(p.item, p.left, p.source != null ? p.source : defaultSource(p.item, null), now);
			}
		}
		for (Iterator<Pending> it = expected.iterator(); it.hasNext(); ) {
			Pending p = it.next();
			if (p.left <= 0) {
				it.remove();
			} else if (p.until <= now) {
				it.remove();
				if (p.book) booker.book(p.source, bookKey(p.item), p.left);
			}
		}
		transferred.removeIf(p -> p.left <= 0 || p.until <= now);
		for (Iterator<Pending> it = withdrawn.iterator(); it.hasNext(); ) {
			Pending p = it.next();
			if (p.left <= 0) {
				it.remove();
			} else if (p.until <= now) {
				it.remove();
				// nie im Inventar angekommen: nur Crops sind wirklich weg, andere Drops bleiben Profit (z. B. Köder fürs Sprayen)
				if (CropType.isFarmItem(p.item)) booker.book(p.source, bookKey(p.item), -p.left);
			}
		}
	}

	public void clearPending() {
		expected.clear();
		held.clear();
		transferred.clear();
		withdrawn.clear();
		menus.clear();
		base = null;
	}

	/** Welt-/Serverwechsel: Inventar neu einlesen (Erwartungen und Wartende bleiben). */
	public void resetInventory() {
		base = null;
		openBase = null;
		menuWasOpen = false;
	}

	// ------------------------------------------------------------------ intern

	/** Zugang: zuerst Erwartungen bedienen, Rest auf die Standardquelle. */
	private void gain(String item, long amount, Source fallback, long now) {
		String k = norm(item);
		long left = amount;
		for (Pending p : expected) {
			if (left <= 0) break;
			if (p.left <= 0 || p.until <= now || !p.key.equals(k)) continue;
			long t = Math.min(p.left, left);
			p.left -= t;
			left -= t;
			if (p.book) booker.book(p.source, bookKey(item), t);
		}
		if (left > 0) booker.book(fallback, bookKey(item), left);
	}

	/** Bis zu {@code amount} aus der Liste abziehen. @return abgezogen */
	private static long take(List<Pending> list, String item, long amount, long now) {
		String k = norm(item);
		long left = amount;
		for (Pending p : list) {
			if (left <= 0) break;
			if (p.left <= 0 || p.until <= now || !p.key.equals(k)) continue;
			long t = Math.min(p.left, left);
			p.left -= t;
			left -= t;
		}
		return amount - left;
	}

	/** Buchungsschlüssel: Crops als Item-ID (Bewertung mit Enchanted-Form), sonst Anzeigename wie im Spiel. */
	/** „Enchanted Wheat“ → WHEAT (Sack presst daraus), sonst null. */
	static CropType compactedFrom(String item) {
		if (item == null) return null;
		String id = item.toUpperCase(Locale.ROOT).replace(' ', '_');
		id = switch (id) {
			case "ENCHANTED_COCOA_BEANS" -> "ENCHANTED_COCOA";
			case "ENCHANTED_NETHER_WART" -> "ENCHANTED_NETHER_STALK";
			case "ENCHANTED_MELON_SLICE" -> "ENCHANTED_MELON";
			case "ENCHANTED_MELON" -> ""; // der Block, zweite Stufe
			default -> id;
		};
		for (CropType c : CropType.values()) if (id.equals(c.enchantedId)) return c;
		return null;
	}

	/** Roh-Crop aus der Sack-Zeile („Wheat“, „Melon Slice“) oder null. */
	static CropType rawCrop(String item) {
		return CropType.byLabel(item);
	}

	private String bookKey(String item) {
		CropType c = CropType.byLabel(item);
		return c != null ? c.itemId : item;
	}
}
