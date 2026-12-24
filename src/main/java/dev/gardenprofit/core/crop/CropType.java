package dev.gardenprofit.core.crop;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Crops: Item-ID (Bazaar), Enchanted-Form mit Faktor und Werkzeug-Präfixe (aus SkyHanni CropType nachgebaut).
 * Alle IDs und der Faktor 160 sind mit den Rezepten im NEU-REPO abgeglichen (22.12.2026).
 */
public enum CropType {
	// Enchanted Wheat = 160 Wheat (Hay Bale als Bezug war falsch: Wheat wurde mit ~48 statt ~2,5 Coins bewertet, Dump 20.12.)
	WHEAT("Wheat", "WHEAT", "ENCHANTED_WHEAT", 160, "THEORETICAL_HOE_WHEAT"),
	SEEDS("Seeds", "SEEDS", "ENCHANTED_SEEDS", 160),
	CARROT("Carrot", "CARROT_ITEM", "ENCHANTED_CARROT", 160, "THEORETICAL_HOE_CARROT"),
	POTATO("Potato", "POTATO_ITEM", "ENCHANTED_POTATO", 160, "THEORETICAL_HOE_POTATO"),
	NETHER_WART("Nether Wart", "NETHER_STALK", "ENCHANTED_NETHER_STALK", 160, "THEORETICAL_HOE_WARTS"),
	PUMPKIN("Pumpkin", "PUMPKIN", "ENCHANTED_PUMPKIN", 160, "PUMPKIN_DICER"),
	MELON("Melon", "MELON", "ENCHANTED_MELON", 160, "MELON_DICER"),
	COCOA("Cocoa Beans", "INK_SACK:3", "ENCHANTED_COCOA", 160, "COCO_CHOPPER"),
	SUGAR_CANE("Sugar Cane", "SUGAR_CANE", "ENCHANTED_SUGAR", 160, "THEORETICAL_HOE_CANE"),
	CACTUS("Cactus", "CACTUS", "ENCHANTED_CACTUS_GREEN", 160, "CACTUS_KNIFE"),
	SUNFLOWER("Sunflower", "DOUBLE_PLANT", "ENCHANTED_SUNFLOWER", 160, "THEORETICAL_HOE_SUNFLOWER"),
	MOONFLOWER("Moonflower", "MOONFLOWER", "ENCHANTED_MOONFLOWER", 160),
	WILD_ROSE("Wild Rose", "WILD_ROSE", "ENCHANTED_WILD_ROSE", 160, "THEORETICAL_HOE_WILD_ROSE"),
	RED_MUSHROOM("Red Mushroom", "RED_MUSHROOM", "ENCHANTED_RED_MUSHROOM", 160, "FUNGI_CUTTER"),
	BROWN_MUSHROOM("Brown Mushroom", "BROWN_MUSHROOM", "ENCHANTED_BROWN_MUSHROOM", 160);

	/** Cultivating zählt bei Weizen auch Samen: 1 Weizen : 1,5 Samen → 40 % Weizen (SkyHanni). */
	public static final double WHEAT_SHARE = 0.4;

	public final String label;
	public final String itemId;
	public final String enchantedId;
	public final int enchantedFactor;
	public final List<String> toolPrefixes;

	CropType(String label, String itemId, String enchantedId, int enchantedFactor, String... toolPrefixes) {
		this.label = label;
		this.itemId = itemId;
		this.enchantedId = enchantedId;
		this.enchantedFactor = enchantedFactor;
		this.toolPrefixes = List.of(toolPrefixes);
	}

	/** Crop zum Werkzeug (SkyBlock-ID des gehaltenen Items) oder null. Sunflower-Hoe nachts = Moonflower. */
	/** Gepresste Farming-Items (Compactor/Crafting), zählen wie Crops zu Farming und auch im Inventar. */
	public static final Set<String> FARM_ITEMS = Set.of(
			"enchanted wheat", "enchanted hay bale", "tightly-tied hay bale", "enchanted seeds", "box of seeds",
			"enchanted carrot", "enchanted golden carrot", "enchanted potato", "enchanted baked potato",
			"enchanted nether wart", "mutant nether wart", "enchanted pumpkin", "polished pumpkin",
			"enchanted melon", "enchanted melon slice", "enchanted melon block", "enchanted glistering melon",
			"enchanted cocoa beans", "enchanted cookie", "enchanted sugar", "enchanted sugar cane",
			"enchanted cactus green", "enchanted cactus", "enchanted sunflower", "compacted sunflower",
			"enchanted moonflower", "compacted moonflower", "enchanted wild rose", "compacted wild rose",
			"enchanted red mushroom", "enchanted brown mushroom", "enchanted red mushroom block",
			"enchanted brown mushroom block");

	/**
	 * Zweite Pressstufe → Zutat (klein geschrieben). Der Enchanted Agronomy Sack presst auch selbst weiter
	 * (Dump 20.12.: +2 Enchanted Baked Potato, -320 Enchanted Potato aus Pest-Drops).
	 */
	public static final Map<String, String> SECOND_TIER = Map.ofEntries(
			Map.entry("enchanted baked potato", "enchanted potato"),
			Map.entry("enchanted golden carrot", "enchanted carrot"),
			Map.entry("mutant nether wart", "enchanted nether wart"),
			Map.entry("polished pumpkin", "enchanted pumpkin"),
			Map.entry("enchanted melon", "enchanted melon slice"), // der Block heißt im Spiel nur „Enchanted Melon“
			Map.entry("enchanted hay bale", "enchanted wheat"),
			Map.entry("enchanted cookie", "enchanted cocoa beans"),
			Map.entry("enchanted sugar cane", "enchanted sugar"),
			Map.entry("enchanted cactus", "enchanted cactus green"),
			Map.entry("compacted sunflower", "enchanted sunflower"),
			Map.entry("compacted moonflower", "enchanted moonflower"),
			Map.entry("compacted wild rose", "enchanted wild rose"),
			Map.entry("enchanted red mushroom block", "enchanted red mushroom"),
			Map.entry("enchanted brown mushroom block", "enchanted brown mushroom"),
			Map.entry("tightly-tied hay bale", "enchanted hay bale"),
			Map.entry("box of seeds", "enchanted seeds"));

	/** So viele der Zutat stecken in einem Stück der zweiten Pressstufe. */
	public static int secondTierFactor(String name) {
		return name.equals("tightly-tied hay bale") ? 144 : 160;
	}

	/** Crop oder gepresstes Farming-Item? */
	public static boolean isFarmItem(String name) {
		return name != null && (byLabel(name) != null || FARM_ITEMS.contains(name.toLowerCase(Locale.ROOT)));
	}

	/** Anzeigename (wie in Sack-Meldung/Inventar, z. B. „Cocoa Beans“) → Crop, sonst null. */
	public static CropType byLabel(String name) {
		if (name == null) return null;
		if (name.equalsIgnoreCase("Melon Slice")) return MELON; // so heißt sie in Sack und Inventar
		for (CropType c : values()) if (c.label.equalsIgnoreCase(name)) return c;
		return null;
	}

	public static CropType byTool(String toolId, boolean night) {
		if (toolId == null || toolId.isEmpty()) return null;
		for (CropType c : values()) {
			for (String p : c.toolPrefixes) {
				if (toolId.startsWith(p)) return c == SUNFLOWER && night ? MOONFLOWER : c;
			}
		}
		return null;
	}

	public static CropType byItemId(String itemId) {
		if (itemId == null) return null;
		for (CropType c : values()) if (c.itemId.equals(itemId)) return c;
		return null;
	}

	/**
	 * Zähler-Zuwachs → Items (ID → Menge). Weizen: 40 % Weizen, Rest Samen. Pilze: halb rot, halb braun (❓ Mischung).
	 */
	public Map<String, Long> split(long delta) {
		if (delta <= 0) return Map.of();
		return switch (this) {
			case WHEAT -> {
				long wheat = Math.round(delta * WHEAT_SHARE);
				yield Map.of(WHEAT.itemId, wheat, SEEDS.itemId, delta - wheat);
			}
			case RED_MUSHROOM, BROWN_MUSHROOM -> {
				long red = (delta + 1) / 2;
				yield delta - red > 0 ? Map.of(RED_MUSHROOM.itemId, red, BROWN_MUSHROOM.itemId, delta - red) : Map.of(RED_MUSHROOM.itemId, red);
			}
			default -> Map.of(itemId, delta);
		};
	}
}
