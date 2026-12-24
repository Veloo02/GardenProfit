package dev.gardenprofit.core;

import dev.gardenprofit.core.crop.CropType;
import dev.gardenprofit.core.parse.ItemAmount;
import dev.gardenprofit.core.parse.SackChangeParser.Change;
import dev.gardenprofit.core.parse.VisitorOfferParser;
import dev.gardenprofit.core.price.ItemIds;
import dev.gardenprofit.core.price.Valuer;
import dev.gardenprofit.core.track.GardenTracker;
import dev.gardenprofit.core.track.SessionManager;
import dev.gardenprofit.core.track.Settings;
import dev.gardenprofit.core.track.Source;
import dev.gardenprofit.mc.PriceService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** Abgleich mit NEU-REPO und SkyHanni (Stand 22.12.2026): echte Namen, IDs und Visitor-Texte. */
class GameDataTest {
	GardenTracker t;
	long now = 1_000_000;

	@BeforeEach
	void setUp() {
		t = new GardenTracker(new Settings(), new Valuer(new TestPrices()), new SessionManager(null, null, now, 30 * 60_000L));
		t.setInGarden(true);
	}

	private long amount(Source s, String item) {
		return t.sessions().session().amounts.getOrDefault(s.name() + "|" + item, 0L);
	}

	private void sack(long at, Change... c) {
		t.onSack(List.of(c), 5_000, at);
	}

	/** Visitor, für den Items fehlen, dazu Charmed (❤). */
	@Test
	void visitorLoreWithMissingItemsAndHearts() {
		var offer = VisitorOfferParser.parse(List.of("§7Items Required:", " §9Enchanted Sugar Cane §8x9,639", "", "§7Rewards:",
				" §8+§3100k §7Farming XP", " §8+§275 §7Garden Experience", " §8+§c150 Brass §d❤", " §cSpace Helmet", " Visitors' Gratitude §d❤",
				" Astronaut Minion Skin §d❤", "", "§cMissing items!", "", "§7§8This visitor accepts any quantity of",
				"§8the required items until you've given", "§8the full amount!"));
		assertEquals(List.of(new ItemAmount("Enchanted Sugar Cane", 9_639)), offer.required());
		assertEquals(List.of(new ItemAmount("SKYBLOCK_COPPER", 150), new ItemAmount("Space Helmet", 1), new ItemAmount("Visitors' Gratitude", 1),
				new ItemAmount("Astronaut Minion Skin", 1)), offer.rewards());
	}

	@Test
	void visitorRewardNames() {
		var offer = VisitorOfferParser.parse(List.of("Rewards:", " +2x Gold Essence", " Dead Bush", " +2 Pelts", " Fine Flour x3",
				" Turbo-Carrot I Book", " Dedication IV", " +1,241 Gemstone Powder"));
		assertEquals(List.of(new ItemAmount("ESSENCE_GOLD", 2), new ItemAmount("Dead Bush", 1), new ItemAmount("Fine Flour", 3),
				new ItemAmount("ENCHANTMENT_TURBO_CARROT_1", 1), new ItemAmount("ENCHANTMENT_DEDICATION_4", 1)), offer.rewards());
		assertTrue(ItemIds.guessId("Harvest Harbinger V").isEmpty()); // Trank, kein Buch
	}

	/** Alle 13 Turbo-Bücher: Anzeigename → Bazaar-ID (NEU-REPO bazaarstocks). */
	@Test
	void turboBookIds() {
		Map.ofEntries(Map.entry("Wheat", "WHEAT"), Map.entry("Carrot", "CARROT"), Map.entry("Potato", "POTATO"), Map.entry("Pumpkin", "PUMPKIN"),
				Map.entry("Melon", "MELON"), Map.entry("Mushrooms", "MUSHROOMS"), Map.entry("Cocoa", "COCO"), Map.entry("Cacti", "CACTUS"),
				Map.entry("Cane", "CANE"), Map.entry("Warts", "WARTS"), Map.entry("Sunflower", "SUNFLOWER"), Map.entry("Moonflower", "MOONFLOWER"),
				Map.entry("Rose", "ROSE")).forEach((name, id) ->
				assertEquals("ENCHANTMENT_TURBO_" + id + "_1", ItemIds.guessId("Turbo-" + name + " I Book").orElse(null)));
	}

	/** Lunar-Moth-Buch: wie Pesterminator ohne Drop-Zeile, zählt beim Bazaar-Verkauf. */
	@Test
	void sunsetBookCountsOnBazaarSale() {
		t.onChat("[Bazaar] Sold 1x Sunset I for 250,000 coins!", now);
		assertEquals(1, amount(Source.PESTS, "Sunset I"));
		assertEquals(250_000, t.sessions().session().value(Source.PESTS, t.valuer()), 1e-6);
		assertEquals("ENCHANTMENT_ULTIMATE_SUNSET_1", ItemIds.guessId("Sunset I").orElse(null));
	}

	/** Bazaar-ID weicht vom Namen ab. */
	@Test
	void pestShardIds() {
		assertEquals("SHARD_PEST", PriceService.ID_OVERRIDES.get("field mouse shard"));
		assertEquals("SHARD_CROPEETLE", PriceService.ID_OVERRIDES.get("beetle shard"));
		assertEquals("SHARD_TERMITE", PriceService.ID_OVERRIDES.get("earthworm shard"));
	}

	/** In Sack und Inventar heißt die Crop „Melon Slice“. */
	@Test
	void melonSliceIsTheCrop() {
		assertEquals(CropType.MELON, CropType.byLabel("Melon Slice"));
		sack(now, new Change("Melon Slice", 1_000, "Agronomy Sack"));
		assertEquals(1_000, amount(Source.FARMING, "MELON"));
		// Compactor im Inventar: −160 Melon Slice, +1 Enchanted Melon Slice
		t.onGardenInventory(Map.of("Melon Slice", 160L), false, null, now);
		t.onGardenInventory(Map.of("Enchanted Melon Slice", 1L), false, null, now + 100);
		t.tick(now + 60_000);
		assertEquals(840, amount(Source.FARMING, "MELON"));
		assertEquals(1, amount(Source.FARMING, "Enchanted Melon Slice"));
	}

	/** Zweite Pressstufe: „Enchanted Melon“ (Block) und „Enchanted Hay Bale“ sind nur umgewandelt. */
	@Test
	void secondTierPressing() {
		sack(now, new Change("Enchanted Melon Slice", 300, "Enchanted Agronomy Sack"));
		sack(now + 10_000, new Change("Enchanted Melon", 1, "Enchanted Agronomy Sack"), new Change("Enchanted Melon Slice", -160, "Enchanted Agronomy Sack"));
		sack(now + 20_000, new Change("Enchanted Wheat", 400, "Enchanted Agronomy Sack"));
		sack(now + 30_000, new Change("Enchanted Hay Bale", 2, "Enchanted Agronomy Sack"), new Change("Enchanted Wheat", -320, "Enchanted Agronomy Sack"));
		t.tick(now + 200_000);
		assertEquals(300, amount(Source.FARMING, "Enchanted Melon Slice"));
		assertEquals(0, amount(Source.FARMING, "Enchanted Melon"));
		assertEquals(400, amount(Source.FARMING, "Enchanted Wheat"));
		assertEquals(0, amount(Source.FARMING, "Enchanted Hay Bale"));
	}

	/** Nur so viel ist umgewandelt, wie die Zutat hergibt: 12 echte Hay Bales, einer davon gepresst. */
	@Test
	void secondTierKeepsRealDrops() {
		sack(now, new Change("Enchanted Hay Bale", 12, "Enchanted Agronomy Sack"), new Change("Enchanted Wheat", -160, "Enchanted Agronomy Sack"));
		t.tick(now + 200_000);
		assertEquals(11, amount(Source.FARMING, "Enchanted Hay Bale"));
		assertEquals(0, amount(Source.FARMING, "Enchanted Wheat"));
	}

	/** Bei genau einem Stück fehlt „x1“ (SkyHanni: „You Supercrafted Enchanted Ender Pearl!“). */
	@Test
	void supercraftOfOne() {
		sack(now, new Change("Enchanted Seeds", 500, "Enchanted Agronomy Sack"));
		t.onChat("You Supercrafted Box of Seeds!", now + 10_000);
		sack(now + 12_000, new Change("Box of Seeds", 1, "Enchanted Agronomy Sack"), new Change("Enchanted Seeds", -160, "Enchanted Agronomy Sack"));
		t.tick(now + 200_000);
		assertEquals(340, amount(Source.FARMING, "Enchanted Seeds"));
		assertEquals(1, amount(Source.FARMING, "Box of Seeds"));
	}
}
