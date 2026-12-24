package dev.gardenprofit.core.price;

import dev.gardenprofit.core.crop.CropType;
import dev.gardenprofit.core.track.Source;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Bewertet Items in Coins – mit Sonderfällen Brass, Medaillen, Crops (Enchanted-Form ÷ 160) und wertlosen Dingen.
 * Unbekannter Preis → 0 (nie NaN nach außen), {@link #known(String)} sagt, ob ein Preis gefunden wurde.
 */
public final class Valuer {
	public static final String BRASS = "SKYBLOCK_COPPER";
	public static final String GREEN_THUMB = "ENCHANTMENT_GREEN_THUMB_1";
	public static final String TICKET = "JACOBS_TICKET";
	/** Anita: 1 Gold-Medaille = 1 Mechamind Chip (Nutzer 20.12.), Preis vom Bazaar (ID laut NEU-REPO). */
	public static final String MEDAL_ITEM = "MECHAMIND_GARDEN_CHIP";
	public static final String MEDAL_GOLD = "MEDAL_GOLD", MEDAL_SILVER = "MEDAL_SILVER", MEDAL_BRONZE = "MEDAL_BRONZE";
	/** Brass für Green Thumb I im SkyMart. */
	public static final double GREEN_THUMB_BRASS = 1500;
	/** Kernels (Grand Feast): 25 Kernels = 1 Feast I in der Grand Bakery, das Buch ist am Bazaar handelbar (NEU-REPO). */
	public static final String KERNEL = "SKYBLOCK_KERNEL", FEAST_BOOK = "ENCHANTMENT_FEAST_1", FOCACCIA = "FINNS_FOCACCIA";
	public static final double FEAST_BOOK_KERNELS = 25, FOCACCIA_KERNELS = 50;
	/** Vinyls (Pest-Drops) immer zum NPC-Preis: 50k pro Stück (Nutzerwunsch 20.12.). */
	public static final double VINYL_NPC = 50_000;
	/** Feste Werte (Nutzerwunsch 20.12.), Schlüssel klein: Name oder ID. */
	static final Map<String, Double> FIXED = Map.ofEntries(
			Map.entry("quickdraw chip", 25_000.0),
			Map.entry("quickdraw_garden_chip", 25_000.0),
			Map.entry("tool exp capsule", 100_000.0),
			Map.entry("tool_exp_capsule", 100_000.0),
			Map.entry("overclocker 3000", 250_000.0),
			Map.entry("overclocker_3000", 250_000.0),
			Map.entry("clipped wings", 25_000.0),
			Map.entry("clipped_wings", 25_000.0),
			Map.entry("chirping stereo", 100_000.0),
			Map.entry("chirping_stereo", 100_000.0),
			Map.entry("rarefinder chip", 1_000_000.0),
			Map.entry("rarefinder_garden_chip", 1_000_000.0),
			Map.entry("beady eyes", 25_000.0),
			Map.entry("beady_eyes", 25_000.0),
			Map.entry("mantid claw", 75_000.0), // Nutzer 20.12.
			Map.entry("squeaky toy", 50_000.0), // NPC, Nutzer 20.12.
			Map.entry("wriggling larva", 250_000.0), // NPC, Nutzer 20.12.
			Map.entry("locust larva", 0.0), // Nutzer 20.12.: nicht reinrechnen
			Map.entry("biofuel", 2_500.0), // NPC, Visitor-Belohnung (Nutzer 20.12.: BIN 220k falsch)
			Map.entry("slug", 250_000.0)); // Slug-Pet droppt nur noch Common


	private final PriceSource source;
	public PriceMode mode = PriceMode.SELL_OFFER;
	public BrassMode brassMode = BrassMode.AUTO;
	public double brassCustom = 0;
	public boolean countMedals = false;
	/** E13: Spray-Köder (Pest-Drops) beim Profit ignorieren (Nutzerwunsch 20.12.). */
	public boolean ignoreSprayItems = true;
	/** Bazaar-Steuer beim Verkauf in Prozent („Sell Sacks Now“: You earn = Summe − 1,00 %, Nutzer 20.12.). */
	public double bazaarTaxPercent = 1.0;
	/** Köder für den Sprayonator, droppen auch von Pests. */
	public static final Set<String> SPRAY_ITEMS = Set.of(
			"compost", "honey jar", "dung", "plant matter", "tasty cheese", "jelly",
			"COMPOST", "HONEY_JAR", "DUNG", "PLANT_MATTER", "CHEESE_FUEL", "JELLY");

	public Valuer(PriceSource source) {
		this.source = source;
	}

	/** Wert je Quelle: Spray-Filter gilt nur für Pest-Drops (Compost aus dem Composter zählt, Nutzer 20.12.). */
	public double income(Source s, String key) {
		if (s != Source.PESTS && key != null && ignoreSprayItems && isSprayItem(key)) {
			boolean was = ignoreSprayItems;
			ignoreSprayItems = false;
			try {
				return income(key);
			} finally {
				ignoreSprayItems = was;
			}
		}
		return income(key);
	}

	static boolean isSprayItem(String key) {
		return SPRAY_ITEMS.contains(key) || SPRAY_ITEMS.contains(key.toLowerCase(Locale.ROOT));
	}

	/** Wert eines Stücks als Einnahme (0 wenn unbekannt). */
	public double income(String key) {
		double v = incomeRaw(key);
		return Double.isNaN(v) ? 0 : v;
	}

	/** Wert eines Stücks als Kosten (0 wenn unbekannt). */
	/** Composter-Fuel je Item (SkyHanni-REPO constants/Garden.json „fuel“, Dump 20.12.: 21 Oil Barrel = 210,000 Fuel). */
	public static final Map<String, Integer> COMPOSTER_FUEL = Map.of(
			"Oil Barrel", 10_000, "Volta", 10_000, "Sunflower Oil", 20_000, "Biofuel", 3_000);

	/** Ein Fuel-Item mit Kaufpreis (Instant Buy) und Coins je 1.000 Fuel (NaN = kein Bazaar-Preis). */
	public record FuelPrice(String item, int fuel, double price, double per1k) {
	}

	/** Fuel-Items, günstigstes zuerst (Nutzerwunsch 20.12.: kaufen, nicht craften). */
	public List<FuelPrice> fuelRanking() {
		List<FuelPrice> out = new ArrayList<>();
		COMPOSTER_FUEL.forEach((item, fuel) -> {
			double p = PricePick.cost(source.quote(item));
			boolean ok = !Double.isNaN(p) && p > 0;
			out.add(new FuelPrice(item, fuel, ok ? p : Double.NaN, ok ? p * 1_000 / fuel : Double.NaN));
		});
		out.sort(Comparator.comparingDouble(f -> Double.isNaN(f.per1k()) ? Double.MAX_VALUE : f.per1k()));
		return out;
	}

	public double cost(String key) {
		if (key == null) return 1;
		double v = PricePick.cost(source.quote(key));
		if (Double.isNaN(v) && FOCACCIA.equals(key)) v = FOCACCIA_KERNELS * kernel(); // gibt es sonst nur für Kernels
		return Double.isNaN(v) ? 0 : v;
	}

	public String displayName(String key) {
		if (key == null) return "Coins";
		return switch (key) {
			case BRASS -> "Brass";
			case KERNEL -> "Kernel";
			case MEDAL_GOLD -> "Gold medal";
			case MEDAL_SILVER -> "Silver medal";
			case MEDAL_BRONZE -> "Bronze medal";
			default -> {
				String n = source.displayName(key);
				if (n.equals(key) && key.startsWith("ESSENCE_")) yield key.charAt(8) + key.substring(9).toLowerCase(Locale.ROOT) + " Essence";
				yield n.equals(key) && key.startsWith("ENCHANTMENT_") ? bookDisplay(key) : n;
			}
		};
	}

	/** „ENCHANTMENT_TURBO_WHEAT_1“ → „Turbo-Wheat I“, wenn die Preisliste keinen Namen kennt. */
	static String bookDisplay(String id) {
		String[] p = id.substring("ENCHANTMENT_".length()).split("_");
		StringBuilder sb = new StringBuilder();
		int last = p.length - 1;
		boolean level = last > 0 && p[last].matches("\\d+");
		for (int i = 0; i < (level ? last : p.length); i++) {
			String w = p[i].toLowerCase(Locale.ROOT);
			if (w.isEmpty()) continue;
			if (sb.length() > 0) sb.append(sb.toString().endsWith("Turbo") ? "-" : " ");
			sb.append(Character.toUpperCase(w.charAt(0))).append(w.substring(1));
		}
		if (level) {
			String[] roman = {"", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"};
			int n = Integer.parseInt(p[last]);
			sb.append(' ').append(n < roman.length ? roman[n] : p[last]);
		}
		return sb.toString();
	}

	public boolean known(String key) {
		return !Double.isNaN(incomeRaw(key));
	}

	double incomeRaw(String key) {
		if (key == null) return 1; // reine Coins
		if (key.endsWith(" (donated)")) return 0; // automatisch gespendet: nicht verkaufbar
		switch (key) {
			case BRASS -> {
				return brass();
			}
			case KERNEL -> {
				return kernel();
			}
			case MEDAL_GOLD, MEDAL_SILVER, MEDAL_BRONZE -> {
				if (!countMedals) return 0;
				// Medaillen → Gold-Medaillen → Mecha Mind Chips (statt Tickets, Nutzer 20.12.)
				Quote cq = source.quote(MEDAL_ITEM);
				double chip = afterTax(cq, PricePick.income(cq, mode));
				if (Double.isNaN(chip)) return Double.NaN;
				return chip * goldMedals(key);
			}
			default -> {
			}
		}
		if (ignoreSprayItems && isSprayItem(key)) return 0;
		if (isVinyl(key)) return VINYL_NPC;
		Double fixed = FIXED.get(key.toLowerCase(Locale.ROOT));
		if (fixed != null) return fixed;
		Quote q = source.quote(key);
		double v = afterTax(q, PricePick.income(q, mode));
		// Crops: Spieler verkaufen meist die Enchanted-Form → Maximum aus Basis-Crop und Enchanted ÷ Faktor (nicht bei NPC)
		CropType crop = CropType.byItemId(key);
		if (crop != null && crop.enchantedId != null && mode != PriceMode.NPC) {
			Quote eq = source.quote(crop.enchantedId);
			double e = afterTax(eq, PricePick.income(eq, mode));
			if (Quote.ok(e)) {
				double per = e / crop.enchantedFactor;
				if (Double.isNaN(v) || per > v) v = per;
			}
		}
		return v;
	}

	/** Preis kam vom Bazaar (Sell Offer/Instant Sell, nicht NPC/BIN) → Steuer abziehen. */
	private double afterTax(Quote q, double v) {
		if (q == null || !Quote.ok(v) || bazaarTaxPercent <= 0) return v;
		boolean bazaar = (Quote.ok(q.sellOffer()) && v == q.sellOffer()) || (Quote.ok(q.instantSell()) && v == q.instantSell());
		return bazaar ? v * (1 - bazaarTaxPercent / 100) : v;
	}

	/** Vinyl per Name („Cicada Symphony Vinyl“) oder ID (enthält VINYL). */
	static boolean isVinyl(String key) {
		return key.toUpperCase(Locale.ROOT).contains("VINYL");
	}

	/** Wert pro Brass. */
	public double brass() {
		return switch (brassMode) {
			case OFF -> 0;
			case CUSTOM -> Math.max(0, brassCustom);
			case AUTO -> bookValue(GREEN_THUMB) / GREEN_THUMB_BRASS;
		};
	}

	/** Wert pro Kernel (NaN ohne Preis für Feast I). */
	public double kernel() {
		return bookValue(FEAST_BOOK) / FEAST_BOOK_KERNELS;
	}

	/** Erlös eines Buchs am Bazaar nach Steuer; Bücher haben keinen NPC-Preis → dann Sell Offer. */
	private double bookValue(String id) {
		Quote q = source.quote(id);
		return afterTax(q, PricePick.income(q, mode == PriceMode.NPC ? PriceMode.SELL_OFFER : mode));
	}

	/** Gold-Gegenwert einer Medaille (Nutzer 20.12.: 2 Bronze = 1 Silber, 4 Silber = 1 Gold). */
	public static double goldMedals(String medalKey) {
		return switch (medalKey) {
			case MEDAL_GOLD -> 1;
			case MEDAL_SILVER -> 0.25;
			case MEDAL_BRONZE -> 0.125;
			default -> 0;
		};
	}
}
