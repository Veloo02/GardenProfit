package dev.gardenprofit.core;

import dev.gardenprofit.core.parse.PlotMenuParser;
import dev.gardenprofit.core.parse.SackChangeParser.Change;
import dev.gardenprofit.core.parse.SackChangeParser;
import dev.gardenprofit.core.parse.SidebarParser;
import dev.gardenprofit.core.parse.VisitorOfferParser;
import dev.gardenprofit.core.price.ItemIds;
import dev.gardenprofit.core.price.PriceMode;
import dev.gardenprofit.core.price.Quote;
import dev.gardenprofit.core.price.Valuer;
import dev.gardenprofit.core.text.Text;
import dev.gardenprofit.core.track.ActiveClock;
import dev.gardenprofit.core.track.BountifulMatcher;
import dev.gardenprofit.core.track.ConsumableWatcher;
import dev.gardenprofit.core.track.GardenTracker;
import dev.gardenprofit.core.track.ItemFlow;
import dev.gardenprofit.core.track.Ledger;
import dev.gardenprofit.core.track.PanelLines;
import dev.gardenprofit.core.track.SessionManager;
import dev.gardenprofit.core.track.Settings;
import dev.gardenprofit.core.track.Source;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** Testfälle aus docs/TESTFAELLE.md: Eingabe → Buchung. */
class TrackerTest {
	TestPrices prices;
	Settings settings;
	GardenTracker t;
	long now = 1_000_000;

	@BeforeEach
	void setUp() {
		prices = new TestPrices();
		settings = new Settings();
		settings.bazaarTaxPercent = 0; // Tests rechnen mit glatten Preisen; Steuer eigener Test
		t = new GardenTracker(settings, new Valuer(prices), new SessionManager(null, null, now, 30 * 60_000L));
		t.setInGarden(true);
	}

	Ledger session() {
		return t.sessions().session();
	}

	long amount(Source s, String item) {
		return session().amounts.getOrDefault(s.name() + "|" + (item == null ? "" : item), 0L);
	}

	void garden(long purse) {
		t.onSidebar(new SidebarParser.Info(purse, true, null, -1), false, now);
	}

	// ---------------------------------------------------------------- Pests

	@Test
	void pestDropsAndKills() {
		t.onChat("You received 7x Enchanted Potato for killing a Locust!", now);
		t.onChat("You received 1x Overclocker 3000 for killing a Beetle!", now);
		assertEquals(7, amount(Source.PESTS, "Enchanted Potato")); // sofort, ohne auf die Sack-Meldung zu warten
		t.tick(now + ItemFlow.EXPECT_MS + 1);
		assertEquals(7, amount(Source.PESTS, "Enchanted Potato"));
		assertEquals(1, amount(Source.PESTS, "Overclocker 3000"));
		assertEquals(1, session().count(Source.PESTS));
	}

	@Test
	void pestDropsOnlyInGarden() {
		t.setInGarden(false);
		t.onChat("You received 7x Enchanted Potato for killing a Locust!", now);
		assertTrue(session().isEmpty());
	}

	@Test
	void pestCoins() {
		garden(1_000_000);
		t.onChat("You received 7x Enchanted Potato for killing a Locust!", now);
		now += 1_000;
		garden(1_004_500);
		assertEquals(4_500, amount(Source.PESTS, null));
	}

	@Test
	void pestCoinsTooLateOrTooMuch() {
		garden(1_000_000);
		t.onChat("You received 7x Enchanted Potato for killing a Locust!", now);
		now += 5_000;
		garden(1_004_500);
		assertEquals(0, amount(Source.PESTS, null));
		t.onChat("You received 7x Enchanted Potato for killing a Locust!", now);
		now += 1_000;
		garden(1_029_500);
		assertEquals(0, amount(Source.PESTS, null));
	}

	@Test
	void slayerDropIgnored() {
		t.onChat("RARE DROP! Enchanted Book (+150 ✯ Magic Find)", now);
		assertTrue(session().isEmpty());
	}

	// ---------------------------------------------------------------- Sprays

	@Test
	void spraysAreFrozenCosts() {
		prices.put("PLANT_MATTER", 1_000).put("COMPOST", 800);
		t.onChat("SPRAYONATOR! You sprayed Plot - 7 with 3 Plant Matter!", now);
		t.onChat("SPRAYONATOR! You sprayed Plot - 6 with Compost!", now);
		assertEquals(4, session().count(Source.SPRAYS)); // 3 + 1 verbrauchte Köder
		prices.put("PLANT_MATTER", 99_999);
		assertEquals(3_800, session().value(Source.SPRAYS, t.valuer()), 1e-9);
		assertEquals(-3_800, session().profit(t.valuer(), settings::on), 1e-9);
	}

	@Test
	void realDumpSprayLine() {
		prices.put("PLANT_MATTER", 1_600);
		t.onChat("SPRAYONATOR! You sprayed Plot - 11 with 5 Plant Matter!", now);
		t.onChat("SPRAYONATOR! This will expire in 60m!", now);
		assertEquals(5, session().count(Source.SPRAYS));
		assertEquals(8_000, session().value(Source.SPRAYS, t.valuer()), 1e-9);
	}

	@Test
	void vinylAlwaysNpc50k() {
		prices.put("Cicada Symphony Vinyl", 900_000);
		assertEquals(50_000, t.valuer().income("Cicada Symphony Vinyl"), 1e-9);
		assertEquals(50_000, t.valuer().income("VINYL_BEETLE"), 1e-9);
	}

	@Test
	void hoverTooltipTopItems() {
		for (int i = 0; i < 12; i++) prices.put("Item" + i, 1_000 * (i + 1));
		t.setInGarden(true);
		for (int i = 0; i < 12; i++) t.onSack(List.of(ch("Item" + i, 1, "Garden Sack")), 30_000, now);
		t.tick(now + ItemFlow.HOLD_MS + ItemFlow.EXPECT_MS);
		List<Source> rows = new ArrayList<>();
		List<String> lines = PanelLines.build(t, false, rows);
		assertEquals(lines.size(), rows.size());
		assertTrue(rows.contains(Source.PESTS));
		List<String> tip = PanelLines.tooltip(t, Source.PESTS, false, 10);
		assertEquals(12, tip.size()); // Titel + 10 + „+2 more“
		assertTrue(Text.clean(tip.get(1)).startsWith("1x Item11"));
		assertTrue(Text.clean(tip.getLast()).startsWith("+2 more"));
	}

	@Test
	void killsLeftValueRight() {
		prices.put("Squash Item", 1_000);
		t.sessions().session().addIncome(Source.PESTS, "Squash Item", 2, t.valuer());
		t.sessions().session().count(Source.PESTS, 26);
		String row = PanelLines.build(t, false).stream().map(Text::clean).filter(l -> l.startsWith("Pests")).findFirst().orElseThrow();
		assertEquals("Pests (26 kills): 2k", row);
	}

	@Test
	void bountifulInsideFarmingRow() {
		prices.put("WHEAT", 2);
		t.sessions().session().addIncome(Source.FARMING, "WHEAT", 1_000, t.valuer());
		t.sessions().session().addCoins(Source.BOUNTIFUL, 50_000);
		List<String> lines = PanelLines.build(t, false);
		assertTrue(lines.stream().noneMatch(l -> Text.clean(l).startsWith("Bountiful")));
		assertTrue(lines.stream().anyMatch(l -> Text.clean(l).equals("Farming: 52k")), lines.toString());
		List<String> tip = PanelLines.tooltip(t, Source.FARMING, false, 10);
		assertEquals("Bountiful coins: 50k", Text.clean(tip.get(1)));
	}

	@Test
	void fixedValuesSlugAndQuickdraw() {
		assertEquals(250_000, t.valuer().income("Slug"), 1e-9);
		assertEquals(25_000, t.valuer().income("Quickdraw Chip"), 1e-9);
		assertEquals(100_000, t.valuer().income("Tool Exp Capsule"), 1e-9);
		assertEquals(250_000, t.valuer().income("Overclocker 3000"), 1e-9);
		assertEquals(25_000, t.valuer().income("Clipped Wings"), 1e-9);
		assertEquals(100_000, t.valuer().income("Chirping Stereo"), 1e-9);
		assertEquals(25_000, t.valuer().income("Beady Eyes"), 1e-9);
	}

	@Test
	void bazaarTaxLikeSellSacksNow() {
		// Sell Sacks Now 20.12.: Summe 5.723.103, You earn 5.665.869 = −1,00 %
		settings.bazaarTaxPercent = 1.0;
		t.applySettings();
		prices.put("Cropie", 25_001);
		assertEquals(24_750.99, t.valuer().income("Cropie"), 1e-6);
		assertEquals(50_000, t.valuer().income("Cricket Choir Vinyl"), 1e-9); // feste NPC-Werte ohne Steuer
	}

	@Test
	void instantSellZeroCountsZero() {
		t.settings().priceSource = PriceMode.INSTANT_SELL;
		t.applySettings();
		prices.quotes.put("ENCHANTMENT_TURBO_WHEAT_1", new Quote(9_000, 0, 9_000, Double.NaN, Double.NaN));
		assertEquals(0, t.valuer().income("ENCHANTMENT_TURBO_WHEAT_1"), 1e-9);
	}

	@Test
	void sprayItemsIgnoredByDefault() {
		prices.put("Plant Matter", 3_900).put("Jelly", 600);
		assertEquals(0, t.valuer().income("Plant Matter"), 1e-9);
		t.settings().ignoreSprayItems = false;
		t.applySettings();
		assertEquals(3_900, t.valuer().income("Plant Matter"), 1e-9);
	}

	@Test
	void brassValuedAsGreenThumb() {
		prices.put(Valuer.GREEN_THUMB, 3_000_000);
		assertEquals(2_000, t.valuer().income(Valuer.BRASS), 1e-9); // 1.500 Brass = 1 Buch
	}

	@Test
	void wheatValuedViaEnchantedWheat() {
		// Dump 20.12.: Wheat stand mit 48 Coins im Breakdown (Hay Bale / 1296)
		prices.put("WHEAT", 0.4).put("ENCHANTED_WHEAT", 392).put("ENCHANTED_HAY_BALE", 62_000);
		assertEquals(2.45, t.valuer().income("WHEAT"), 1e-9);
	}

	// ---------------------------------------------------------------- Farming

	@Test
	void farmingCounterIsFallbackWithoutSackMessages() {
		prices.put("POTATO_ITEM", 3);
		t.onHeldTool("THEORETICAL_HOE_POTATO_3", "uuid-1", 1_000_000, false, false, now);
		t.onHeldTool("THEORETICAL_HOE_POTATO_3", "uuid-1", 1_002_400, false, false, now + 1_000);
		assertTrue(session().isEmpty());
		t.tick(now + 1_000 + GardenTracker.CROP_WAIT_MS);
		assertEquals(2_400, amount(Source.FARMING, "POTATO_ITEM"));
		assertEquals(7_200, session().value(Source.FARMING, t.valuer()), 1e-9);
	}

	@Test
	void farmingShownImmediatelyAsEstimate() {
		prices.put("POTATO_ITEM", 3);
		t.onSack(List.of(ch("Potato", 1, "Agronomy Sack")), now); // Sack-Meldungen kommen
		t.onHeldTool("THEORETICAL_HOE_POTATO_3", "uuid-1", 1_000_000, false, false, now + 100);
		t.onHeldTool("THEORETICAL_HOE_POTATO_3", "uuid-1", 1_001_000, false, false, now + 1_000);
		assertEquals(3_000, t.pendingFarming(), 1e-9);
		assertTrue(PanelLines.build(t, false).stream().anyMatch(l -> l.contains("Farming") && l.contains("3k")));
		t.onSack(List.of(ch("Potato", 1_000, "Agronomy Sack")), 28_000, now + 20_000);
		assertEquals(0, t.pendingFarming(), 1e-9); // jetzt echt gebucht, Schätzung weg
		assertEquals(1_001, amount(Source.FARMING, "POTATO_ITEM"));
	}

	@Test
	void farmingCounterUnusedWhileSacksReport() {
		t.onHeldTool("THEORETICAL_HOE_POTATO_3", "uuid-1", 1_000_000, false, false, now);
		t.onHeldTool("THEORETICAL_HOE_POTATO_3", "uuid-1", 1_002_400, false, false, now + 1_000);
		t.onSack(List.of(ch("Potato", 2_400, "Agronomy Sack")), now + 20_000);
		t.onHeldTool("THEORETICAL_HOE_POTATO_3", "uuid-1", 1_003_000, false, false, now + 25_000); // Sack voll → Inventar
		t.tick(now + 25_000 + GardenTracker.CROP_WAIT_MS);
		assertEquals(2_400, amount(Source.FARMING, "POTATO_ITEM"));
	}

	@Test
	void wheatSplitsIntoSeedsInFallback() {
		t.onHeldTool("THEORETICAL_HOE_WHEAT_3", "w", 10_000, false, false, now);
		t.onHeldTool("THEORETICAL_HOE_WHEAT_3", "w", 11_000, false, false, now + 50);
		t.tick(now + 50 + GardenTracker.CROP_WAIT_MS);
		assertEquals(400, amount(Source.FARMING, "WHEAT"));
		assertEquals(600, amount(Source.FARMING, "SEEDS"));
	}

	// ---------------------------------------------------------------- Sacks + Inventar (DATENMODELL §6a)

	static Change ch(String item, long d, String sack) {
		return new Change(item, d, sack);
	}

	@Test
	void sackGainsBookedBySack() {
		prices.put("POTATO_ITEM", 3);
		t.onSack(List.of(ch("Potato", 2_400, "Agronomy Sack"), ch("Beady Eyes", 1, "Garden Sack"), ch("Not Just A Pest Vinyl", 1, "Vinyl Sack"),
				ch("Fish Bait", 5, "Bait Sack"), ch("Potato", -100, "Agronomy Sack")), now);
		t.tick(now + ItemFlow.TRANSFER_MS + ItemFlow.HOLD_MS); // Minus wartet auf Inventar-Zugang, dann Verlust
		assertEquals(2_300, amount(Source.FARMING, "POTATO_ITEM")); // −100 ohne Menü = verrechnet
		assertEquals(6_900, session().value(Source.FARMING, t.valuer()), 1e-9);
		assertEquals(1, amount(Source.PESTS, "Beady Eyes"));
		assertEquals(1, amount(Source.PESTS, "Not Just A Pest Vinyl"));
		assertEquals(0, amount(Source.PESTS, "Fish Bait"));
		assertEquals(0, amount(Source.FARMING, "Fish Bait"));
	}

	@Test
	void pestDropMatchedBySackNotTwice() {
		t.onChat("You received 7x Enchanted Potato for killing a Locust!", now);
		now += 20_000;
		t.onSack(List.of(ch("Enchanted Potato", 10, "Agronomy Sack")), now);
		assertEquals(7, amount(Source.PESTS, "Enchanted Potato"));
		assertEquals(3, amount(Source.FARMING, "Enchanted Potato"));
		t.tick(now + ItemFlow.EXPECT_MS);
		assertEquals(7, amount(Source.PESTS, "Enchanted Potato"));
	}

	@Test
	void sackOutsideGardenIgnored() {
		garden(1_000);
		t.onSidebar(new SidebarParser.Info(1_000, false, null, -1), false, now + 60_000);
		t.onSack(List.of(ch("Potato", 100, "Agronomy Sack")), now + 60_000);
		assertTrue(session().isEmpty());
		assertTrue(t.flow().tracked("Potato"));
	}

	@Test
	void inventoryGainCountsAfterHold() {
		t.onSack(List.of(ch("Squash", 1, "Garden Sack")), now); // lernt: Squash gehört in einen Sack
		t.onGardenInventory(Map.of(), false, null, now);
		t.onGardenInventory(Map.of("Squash", 2L, "Dirt", 64L), false, null, now + 50);
		t.tick(now + 100);
		assertEquals(1, amount(Source.PESTS, "Squash"));
		t.tick(now + 50 + ItemFlow.HOLD_MS);
		assertEquals(3, amount(Source.PESTS, "Squash"));
		assertEquals(0, amount(Source.PESTS, "Dirt"));
	}

	@Test
	void getFromSacksIsNoGain() {
		t.onGardenInventory(Map.of(), false, null, now);
		t.onGardenInventory(Map.of("Potato", 640L), false, null, now + 50); // /gfs
		t.onSack(List.of(ch("Potato", -640, "Agronomy Sack")), now + 20_000);
		t.tick(now + 50 + ItemFlow.HOLD_MS);
		assertEquals(0, amount(Source.FARMING, "POTATO_ITEM")); // −640 im Sack, +640 im Inventar
	}

	@Test
	void sackMenuInsertIsNoGain() {
		t.onGardenInventory(Map.of("Potato", 640L), false, null, now);
		t.onGardenInventory(Map.of("Potato", 640L), true, "Agronomy Sack", now + 50);
		t.onGardenInventory(Map.of(), true, "Agronomy Sack", now + 100);
		t.onGardenInventory(Map.of(), false, null, now + 150);
		t.onSack(List.of(ch("Potato", 700, "Agronomy Sack")), now + 20_000);
		assertEquals(60, amount(Source.FARMING, "POTATO_ITEM"));
	}

	@Test
	void menuGainsAndCompactorNetOut() {
		t.onGardenInventory(Map.of("Potato", 160L), false, null, now);
		t.onGardenInventory(Map.of("Potato", 800L), true, "Bazaar ➜ Farming", now + 50); // gekauft
		t.onGardenInventory(Map.of("Potato", 800L), false, null, now + 100);
		t.onGardenInventory(Map.of("Potato", 800L), false, null, now + 2_000);
		// Compactor: 160 Kartoffeln → 1 Enchanted Potato
		t.onSack(List.of(ch("Enchanted Potato", 1, "Agronomy Sack")), now + 2_000);
		t.onGardenInventory(Map.of("Potato", 640L, "Enchanted Potato", 1L), false, null, now + 2_100);
		t.tick(now + 2_100 + ItemFlow.HOLD_MS);
		assertEquals(-160, amount(Source.FARMING, "POTATO_ITEM"));
		assertEquals(2, amount(Source.FARMING, "Enchanted Potato"));
	}

	@Test
	void compactorInInventoryKeepsValue() {
		// Sack voll: Kakteen ins Inventar, Compactor macht daraus Enchanted Cactus Green (nie in einer Sack-Meldung gesehen)
		t.onGardenInventory(Map.of(), false, null, now);
		t.onGardenInventory(Map.of("Cactus", 160L), false, null, now + 50);
		t.onGardenInventory(Map.of("Enchanted Cactus Green", 1L), false, null, now + 100);
		t.tick(now + 100 + ItemFlow.HOLD_MS);
		assertEquals(0, amount(Source.FARMING, "CACTUS")); // +160 −160
		assertEquals(1, amount(Source.FARMING, "Enchanted Cactus Green"));
	}

	@Test
	void realDumpSackMessageWithAutoCompact() {
		// Dump 20.12.: Hex-Farben, „(Agronomy Sack, Agronomy Sack)“, Enchanted Agronomy Sack presst selbst
		prices.put("WHEAT", 1).put("SEEDS", 1).put("ENCHANTED_WHEAT", 160).put("ENCHANTED_SEEDS", 160);
		var changes = SackChangeParser.parse(List.of(
				"§#55FF55Added items:\n§#55FF55  +6 §#FFFF55Enchanted Seeds§#555555 (Enchanted Agronomy Sack)§#55FF55\n"
						+ "§#55FF55  +4 §#FFFF55Enchanted Wheat§#555555 (Enchanted Agronomy Sack)§#55FF55\n"
						+ "§#55FF55  +1,010 §#FFFF55Seeds§#555555 (Agronomy Sack, Agronomy Sack)§#55FF55\n"
						+ "§#55FF55  +659 §#FFFF55Wheat§#555555 (Agronomy Sack, Agronomy Sack)§#55FF55\n\n§#555555This message can be disabled in the settings.",
				"§#FF5555Removed items:\n§#FF5555  -981 §#FFFF55Seeds§#555555 (Agronomy Sack, Agronomy Sack)§#FF5555\n"
						+ "§#FF5555  -640 §#FFFF55Wheat§#555555 (Agronomy Sack, Agronomy Sack)§#FF5555"));
		assertEquals(6, changes.size());
		long window = SackChangeParser.windowMs("[Sacks] +1,679 items, -1,621 items. (Last 6s.)");
		assertEquals(6_000, window);
		t.onSack(changes, window, now);
		t.tick(now + ItemFlow.TRANSFER_MS + 1);
		assertEquals(19, amount(Source.FARMING, "WHEAT"));
		assertEquals(4, amount(Source.FARMING, "Enchanted Wheat"));
		assertEquals(29, amount(Source.FARMING, "SEEDS"));
		assertEquals(6, amount(Source.FARMING, "Enchanted Seeds"));
		assertEquals(0, session().value(Source.PESTS, t.valuer()), 1e-9);
	}

	@Test
	void realDumpCropieAndPests() {
		t.onChat("RARE CROP! Cropie (+125)", now);
		t.onChat("You received 154x Enchanted Brown Mushroom for killing a Slug!", now);
		t.onSack(List.of(ch("Cropie", 1, "Garden Sack"), ch("Enchanted Brown Mushroom", 154, "Enchanted Agronomy Sack")), 28_000, now + 5_000);
		assertEquals(1, amount(Source.FARMING, "Cropie"));
		assertEquals(154, amount(Source.PESTS, "Enchanted Brown Mushroom"));
		assertEquals(0, amount(Source.FARMING, "Enchanted Brown Mushroom"));
	}

	@Test
	void sackRemovalWhileMenuOpenIsNoLoss() {
		t.onGardenInventory(Map.of(), true, "Bazaar ➜ Farming", now);
		t.onGardenInventory(Map.of(), false, null, now + 1_000);
		t.onSack(List.of(ch("Wheat", -6_400, "Agronomy Sack, Agronomy Sack")), 28_000, now + 20_000);
		assertEquals(0, amount(Source.FARMING, "WHEAT"));
	}

	@Test
	void sackCompactionCountsEvenWithMenuOpen() {
		// Dump 20.12.: Menü im Zeitraum offen → Minus-Zeilen wurden ignoriert, 55k Wheat zu viel
		t.onGardenInventory(Map.of(), true, "Bazaar ➜ Oddities", now);
		t.onGardenInventory(Map.of(), false, null, now + 1_000);
		t.onSack(List.of(ch("Enchanted Wheat", 118, "Enchanted Agronomy Sack"), ch("Wheat", 18_933, "Agronomy Sack, Agronomy Sack"),
				ch("Enchanted Seeds", 171, "Enchanted Agronomy Sack"), ch("Seeds", 27_937, "Agronomy Sack, Agronomy Sack"),
				ch("Seeds", -27_956, "Agronomy Sack, Agronomy Sack"), ch("Wheat", -18_880, "Agronomy Sack, Agronomy Sack")), 30_000, now + 20_000);
		t.tick(now + 20_000 + ItemFlow.HOLD_MS + ItemFlow.EXPECT_MS);
		assertEquals(53, amount(Source.FARMING, "WHEAT"));
		assertEquals(577, amount(Source.FARMING, "SEEDS")); // 27,937 - 171×160; Rest (596) war Menü → kein Verlust
		assertEquals(118, amount(Source.FARMING, "Enchanted Wheat"));
	}

	@Test
	void supercraftAndComposterLikeDump() {
		// Dump 20.12.: Supercraft 25 Box of Seeds aus dem Sack, /gfs ins Inventar, in den Composter, Oil Barrels als Fuel
		prices.put("Box of Seeds", 25_000).put("Enchanted Seeds", 150).put("Oil Barrel", 1_200);
		t.onGardenInventory(Map.of(), false, null, now);
		t.onChat("You Supercrafted Box of Seeds x25!", now);
		t.onGardenInventory(Map.of("Box of Seeds", 25L), false, null, now + 5_400); // „Moved 25 Box of Seeds …“
		// Bazaar: Oil Barrels kaufen
		t.onGardenInventory(Map.of("Box of Seeds", 25L), true, "Bazaar ➜ Farming", now + 6_000);
		t.onGardenInventory(Map.of("Box of Seeds", 25L, "Oil Barrel", 21L), true, "Bazaar ➜ Farming", now + 6_500);
		t.onGardenInventory(Map.of("Box of Seeds", 25L, "Oil Barrel", 21L), false, null, now + 7_000);
		// Composter (Titel unbekannt → Chatzeile entscheidet)
		t.onGardenInventory(Map.of("Box of Seeds", 25L, "Oil Barrel", 21L), true, "Something", now + 8_500);
		t.onGardenInventory(Map.of("Oil Barrel", 21L), true, "Something", now + 9_000);
		t.onChat("Added 640,000 organic matter to the composter!", now + 9_000);
		t.onGardenInventory(Map.of(), true, "Something", now + 9_500);
		t.onChat("Added 210,000 fuel to the composter!", now + 9_500);
		t.onGardenInventory(Map.of(), false, null, now + 10_000);
		t.onSack(List.of(ch("Box of Seeds", 25, "Enchanted Agronomy Sack"), ch("Box of Seeds", -25, "Enchanted Agronomy Sack"),
				ch("Enchanted Seeds", -4_000, "Enchanted Agronomy Sack")), 10_000, now + 11_000);
		t.tick(now + 200_000);
		assertEquals(25, amount(Source.FARMING, "Box of Seeds")); // einmal, nicht doppelt
		assertEquals(-4_000, amount(Source.FARMING, "Enchanted Seeds")); // Zutaten weg
		assertEquals(25, amount(Source.COMPOSTER_INPUT, "Box of Seeds"));
		assertEquals(21, amount(Source.COMPOSTER_FUEL, "Oil Barrel"));
		assertEquals(21, session().count(Source.COMPOSTER_FUEL));
		// Farming 25×25k − 4000×150 = 25k; Kosten (positiv): Input 625k, Fuel 25,2k
		assertEquals(25 * 25_000 - 4_000 * 150, session().value(Source.FARMING, t.valuer()), 1e-6);
		assertEquals(625_000, session().value(Source.COMPOSTER_INPUT, t.valuer()), 1e-6);
		assertEquals(21 * 1_200, session().value(Source.COMPOSTER_FUEL, t.valuer()), 1e-6);
	}

	@Test
	void composterCompostCountsDespiteSprayFilter() {
		prices.put("Compost", 5_000);
		t.onGardenInventory(Map.of(), false, null, now);
		t.onGardenInventory(Map.of(), true, "Composter", now + 1_000);
		t.onSack(List.of(ch("Compost", 3, "Garden Sack")), 5_000, now + 2_000);
		t.onGardenInventory(Map.of(), false, null, now + 3_000);
		assertEquals(3, amount(Source.COMPOSTER, "Compost"));
		assertEquals(15_000, session().value(Source.COMPOSTER, t.valuer()), 1e-6);
		// Compost als Pest-Drop bleibt beim Spray-Filter 0
		t.onChat("You received 1x Compost for killing a Mite!", now + 200_000);
		assertEquals(0, session().value(Source.PESTS, t.valuer()), 1e-6);
	}

	@Test
	void cheapestFuelRanking() {
		prices.put("Oil Barrel", 1_182).put("Volta", 5_000).put("Sunflower Oil", 6_000);
		List<Valuer.FuelPrice> r = t.valuer().fuelRanking();
		assertEquals("Oil Barrel", r.get(0).item());
		assertEquals(118.2, r.get(0).per1k(), 1e-9);
		assertEquals("Sunflower Oil", r.get(1).item()); // 300 je 1k
		assertEquals("Volta", r.get(2).item()); // 500 je 1k
		assertEquals("Biofuel", r.get(3).item()); // kein Bazaar-Preis → hinten
		assertTrue(Double.isNaN(r.get(3).per1k()));
		// Fuel-Vergleich nur noch im Fenster am Composter, nicht im Hover
		assertTrue(PanelLines.tooltip(t, Source.COMPOSTER_FUEL, false, 10).stream().noneMatch(l -> l.contains("Cheapest fuel")));
	}

	@Test
	void compostPickupFromChat() {
		prices.put("Compost", 5_000);
		t.onGardenInventory(Map.of(), false, null, now);
		t.onChat("Picked up 62 Compost!", now);
		assertEquals(62, amount(Source.COMPOSTER, "Compost")); // sofort
		t.onGardenInventory(Map.of(), true, "Composter", now + 500);
		t.onSack(List.of(ch("Compost", 62, "Garden Sack")), 5_000, now + 2_000);
		t.onGardenInventory(Map.of(), false, null, now + 3_000);
		t.tick(now + 200_000);
		assertEquals(62, amount(Source.COMPOSTER, "Compost")); // nicht doppelt
		assertEquals(0, amount(Source.PESTS, "Compost"));
		assertEquals(310_000, session().value(Source.COMPOSTER, t.valuer()), 1e-6);
	}

	@Test
	void sackSecondTierFromPestDropsIsNoFarmingLoss() {
		// Dump 0.2.27: Pest-Drop Enchanted Potato, Sack presst selbst zu Enchanted Baked Potato → Farming zeigte -320
		t.onGardenInventory(Map.of(), false, null, now);
		t.onChat("You received 302x Enchanted Potato for killing a Locust!", now);
		t.onSack(List.of(ch("Enchanted Baked Potato", 1, "Enchanted Agronomy Sack"), ch("Enchanted Potato", 302, "Enchanted Agronomy Sack"),
				ch("Enchanted Potato", -160, "Enchanted Agronomy Sack")), 5_000, now + 5_000);
		t.tick(now + 200_000);
		assertEquals(302, amount(Source.PESTS, "Enchanted Potato"));
		assertEquals(0, amount(Source.FARMING, "Enchanted Potato"));
		assertEquals(0, amount(Source.FARMING, "Enchanted Baked Potato"));
		assertEquals(0, amount(Source.PESTS, "Enchanted Baked Potato"));
	}

	@Test
	void netRowsGreenOrRed() {
		prices.put("Brass Item", 1_000);
		t.sessions().session().addIncome(Source.VISITORS, "Brass Item", 10, t.valuer());
		t.sessions().session().count(Source.VISITORS, 2);
		t.sessions().session().addCost(Source.VISITOR_ITEMS, "Compost", 3, 1_000);
		t.sessions().session().addCost(Source.COMPOSTER_FUEL, "Oil Barrel", 2, 1_000);
		List<String> lines = PanelLines.build(t, false);
		assertTrue(lines.contains("§aVisitors §8(2)§7: §a7k"), lines.toString());
		assertTrue(lines.contains("§cComposter§7: §c-2k"), lines.toString());
		assertTrue(lines.stream().noneMatch(l -> l.contains("Visitor items") || l.contains("Composter fuel")));
		List<String> tip = PanelLines.tooltip(t, Source.VISITORS, false, 10).stream().map(Text::clean).toList();
		assertTrue(tip.contains("Profit: 10k") && tip.contains("Costs: -3k"), tip.toString());
	}

	@Test
	void mantidClawAndLocustLarva() {
		prices.put("Mantid Claw", 59_000).put("Locust Larva", 27_000);
		assertEquals(75_000, t.valuer().income("Mantid Claw"), 1e-9);
		assertEquals(0, t.valuer().income("Locust Larva"), 1e-9);
		assertEquals(50_000, t.valuer().income("Squeaky Toy"), 1e-9);
		assertEquals(250_000, t.valuer().income("Wriggling Larva"), 1e-9);
	}

	@Test
	void pesterminatorBookCountsOnBazaarSale() {
		prices.put("Pesterminator I", 3_400);
		t.onGardenInventory(Map.of(), false, null, now);
		t.onChat("RARE DROP! Enchanted Book (+130)", now);
		t.onGardenInventory(Map.of("Pesterminator I", 1L), false, null, now + 500);
		t.tick(now + 200_000);
		assertEquals(0, amount(Source.PESTS, "Pesterminator I")); // Drop/Inventar zählt nicht
		assertEquals(0, amount(Source.PESTS, "Enchanted Book"));
		t.onChat("[Bazaar] Sold 1x Pesterminator I for 3,373 coins!", now + 300_000);
		t.onChat("[Bazaar] Sold 2x Clipped Wings for 39,638 coins!", now + 300_000); // andere Verkäufe nicht
		assertEquals(1, amount(Source.PESTS, "Pesterminator I"));
		assertEquals(3_373, session().value(Source.PESTS, t.valuer()), 1e-6); // echter Erlös, nicht Bazaar-Preis
		assertEquals("Pesterminator I", ItemIds.bookFromEnchant("pesterminator", 1));
		assertEquals("Pesterminator I", ItemIds.bookName("Enchanted Book (Pesterminator I)"));
	}

	@Test
	void biofuelFixed2500() {
		assertEquals(2_500, t.valuer().income("Biofuel"), 1e-9);
	}

	@Test
	void sackToInventoryIsNoLoss() {
		prices.put("Slow and Groovy Vinyl", 1);
		t.onSack(List.of(ch("Slow and Groovy Vinyl", 0, "Vinyl Sack")), 5_000, now); // Sack-Item gelernt (wie aus sackitems.json)
		t.onGardenInventory(Map.of(), false, null, now);
		// Inventar-Zugang zuerst, Sack-Meldung bis 30 s später
		t.onGardenInventory(Map.of("Slow and Groovy Vinyl", 5L), false, null, now + 1_000);
		t.onSack(List.of(ch("Slow and Groovy Vinyl", -5, "Vinyl Sack")), 5_000, now + 20_000);
		t.tick(now + 120_000);
		assertEquals(0, amount(Source.PESTS, "Slow and Groovy Vinyl"));
		// umgekehrt: Sack-Meldung zuerst
		t.onSack(List.of(ch("Slow and Groovy Vinyl", -2, "Vinyl Sack")), 5_000, now + 130_000);
		assertEquals(0, amount(Source.PESTS, "Slow and Groovy Vinyl"));
		t.onGardenInventory(Map.of("Slow and Groovy Vinyl", 7L), false, null, now + 131_000);
		t.tick(now + 300_000);
		assertEquals(0, amount(Source.PESTS, "Slow and Groovy Vinyl"));
		// aus dem Sack weg ohne Inventar (benutzt/verkauft): Drop bleibt Profit
		t.onSack(List.of(ch("Slow and Groovy Vinyl", -1, "Vinyl Sack")), 5_000, now + 400_000);
		t.tick(now + 400_000 + ItemFlow.TRANSFER_MS + 1);
		assertEquals(0, amount(Source.PESTS, "Slow and Groovy Vinyl"));
	}

	@Test
	void usedDropStaysProfit() {
		// Overclocker aufs Tool angewendet: verschwindet ohne Menü aus dem Inventar → kein Minus
		t.onGardenInventory(Map.of(), false, null, now);
		t.onGardenInventory(Map.of("Overclocker 3000", 1L), false, null, now + 50);
		t.tick(now + 50 + ItemFlow.HOLD_MS);
		t.onGardenInventory(Map.of(), false, null, now + 60_000);
		t.tick(now + 200_000);
		assertEquals(1, amount(Source.PESTS, "Overclocker 3000"));
		assertEquals(1_000_000, t.valuer().income("Rarefinder Chip"), 1e-9);
	}

	@Test
	void alwaysTrackedInventoryDrops() {
		t.onGardenInventory(Map.of(), false, null, now);
		t.onGardenInventory(Map.of("Tool Exp Capsule", 4L, "Overclocker 3000", 1L, "Rarefinder Chip", 1L), false, null, now + 50);
		t.tick(now + 50 + ItemFlow.HOLD_MS);
		assertEquals(4, amount(Source.FARMING, "Tool Exp Capsule"));
		assertEquals(1, amount(Source.FARMING, "Rarefinder Chip"));
		assertEquals(1, amount(Source.PESTS, "Overclocker 3000"));
	}

	@Test
	void visitorRewardInSackNotTwice() {
		prices.put("Jacob's Ticket", 10_000).put("Enchanted Hay Bale", 1_000).put(Valuer.GREEN_THUMB, 1_500_000);
		t.onVisitorOffer("Duke", VisitorOfferParser.parse(ParserTest.OFFER_LORE), now);
		t.onChat("OFFER ACCEPTED with Duke (UNCOMMON)", now + 500);
		t.onSack(List.of(ch("Jacob's Ticket", 1, "Garden Sack")), now + 10_000);
		assertEquals(1, amount(Source.VISITORS, "Jacob's Ticket"));
		assertEquals(0, amount(Source.PESTS, "Jacob's Ticket"));
	}

	@Test
	void enchantedFormPriceWins() {
		prices.put("POTATO_ITEM", 1).put("ENCHANTED_POTATO", 320);
		assertEquals(2, t.valuer().income("POTATO_ITEM"), 1e-9);
	}

	@Test
	void rareCropsAndFever() {
		prices.put("Cropie", 25_000).put("Seasoning", 50_000);
		t.onChat("RARE CROP! Cropie (+97)", now);
		t.onChat("RARE CROP! Seasoning (+115) (automatically donated)", now);
		t.onChat("WOAH! You caught a case of the CROP FEVER for 60 seconds!", now);
		t.onChat("RARE DROP! You dropped 48x Enchanted Melon Slice!", now + 100);
		t.onChat("UNCOMMON DROP! You dropped 24x Enchanted Melon Slice!", now + 200);
		t.onSack(List.of(ch("Cropie", 1, "Garden Sack"), ch("Enchanted Melon Slice", 72, "Agronomy Sack")), now + 15_000);
		t.tick(now + ItemFlow.EXPECT_MS + 500);
		assertEquals(0, amount(Source.PESTS, "Cropie"));
		assertEquals(1, amount(Source.FARMING, "Seasoning (donated)"));
		assertEquals(1, amount(Source.FARMING, "Cropie"));
		assertEquals(72, amount(Source.FARMING, "Enchanted Melon Slice"));
		assertEquals(25_000, session().value(Source.FARMING, t.valuer()), 1e-9);
	}

	@Test
	void bountifulMatcher() {
		BountifulMatcher b = new BountifulMatcher();
		b.onCrops(1_000, 0);
		assertTrue(b.onPurseGain(200, 30_000));
		b.onCrops(1_000, 31_000);
		assertFalse(b.onPurseGain(5_000, 60_000));
	}

	@Test
	void bountifulBookedViaPurse() {
		garden(5_000_000);
		t.onHeldTool("THEORETICAL_HOE_POTATO_3", "u", 0, true, false, now);
		t.onHeldTool("THEORETICAL_HOE_POTATO_3", "u", 1_000, true, false, now + 10_000);
		now += 30_000;
		garden(5_000_200);
		assertEquals(200, amount(Source.BOUNTIFUL, null));
		t.onHeldTool("THEORETICAL_HOE_POTATO_3", "u", 2_000, true, false, now + 10_000);
		now += 30_000;
		garden(5_005_200);
		assertEquals(200, amount(Source.BOUNTIFUL, null));
	}

	@Test
	void purseGainWithMenuOpenIgnored() {
		garden(1_000);
		t.onChat("You received 7x Enchanted Potato for killing a Locust!", now);
		t.onSidebar(new SidebarParser.Info(5_000, true, null, -1), true, now + 500);
		assertEquals(0, amount(Source.PESTS, null));
	}

	// ---------------------------------------------------------------- Visitors

	@Test
	void visitorAcceptedBooksOffer() {
		prices.put("Jacob's Ticket", 10_000).put("Enchanted Hay Bale", 1_000).put(Valuer.GREEN_THUMB, 1_500_000);
		var offer = VisitorOfferParser.parse(ParserTest.OFFER_LORE);
		t.onVisitorOffer("Duke", offer, now);
		t.onChat("OFFER ACCEPTED with Duke (UNCOMMON)", now + 500);
		assertEquals(23, amount(Source.VISITORS, Valuer.BRASS));
		assertEquals(1, amount(Source.VISITORS, "Jacob's Ticket"));
		assertEquals(1, amount(Source.VISITORS, "Flowering Bouquet"));
		assertEquals(28, amount(Source.VISITOR_ITEMS, "Enchanted Hay Bale"));
		assertEquals(1, session().count(Source.VISITORS));
		assertEquals(23 * 1_000 + 10_000, session().value(Source.VISITORS, t.valuer()), 1e-9);
		assertEquals(28_000, session().value(Source.VISITOR_ITEMS, t.valuer()), 1e-9);
	}

	@Test
	void visitorDeclinedBooksNothing() {
		t.onVisitorOffer("Duke", VisitorOfferParser.parse(ParserTest.OFFER_LORE), now);
		t.tick(now + 1_000);
		assertTrue(session().amounts.isEmpty());
	}

	@Test
	void visitorCostsUseInstantBuy() {
		prices.put("Enchanted Hay Bale", new Quote(900, 800, 1_000, Double.NaN, Double.NaN));
		t.onVisitorOffer("Duke", VisitorOfferParser.parse(ParserTest.OFFER_LORE), now);
		t.onChat("OFFER ACCEPTED with Duke (UNCOMMON)", now + 500);
		assertEquals(28_000, session().value(Source.VISITOR_ITEMS, t.valuer()), 1e-9);
	}

	// ---------------------------------------------------------------- Contests

	@Test
	void contestRewardsAndMedals() {
		prices.put("Jacob's Ticket", 1_000).put("JACOBS_TICKET", 1_000).put(Valuer.MEDAL_ITEM, 50_000);
		for (String l : new String[]{"FARMING CONTEST REWARDS CLAIMED", "» Sunflower Contest on Autumn 31st, Year 472", "REWARDS",
				"Jacob's Ticket x271", "Carnival Ticket x21", "1x Turbo-Cacti I Book", "+8 gold medals", "+2,293 Bits", "Overclocker 3000 x4"}) {
			t.onChat(l, now);
		}
		t.tick(now + 2_000);
		assertEquals(271, amount(Source.CONTESTS, "Jacob's Ticket"));
		assertEquals(8, amount(Source.CONTESTS, Valuer.MEDAL_GOLD));
		assertEquals(271_000 + 4 * 250_000, session().value(Source.CONTESTS, t.valuer()), 1e-9);
		settings.countMedals = true;
		t.applySettings();
		assertEquals(271_000 + 4 * 250_000 + 8 * 50_000, session().value(Source.CONTESTS, t.valuer()), 1e-9);
		assertEquals(50_000 / 8.0, t.valuer().income(Valuer.MEDAL_BRONZE), 1e-9); // 2 Bronze = 1 Silber, 4 Silber = 1 Gold
	}

	// ---------------------------------------------------------------- Consumables

	static final String POTION = "POTION_STINKY_CHEESE;1";

	@Test
	void potionWithRememberedPurchase() {
		prices.put(POTION, 1_380_000);
		t.onChat("You purchased Douce Pluie de Stinky Cheese I Potion for 745,000 coins!", now);
		t.onInventory(Map.of(POTION, 1), false, false, now);
		t.onInventory(Map.of(), false, false, now + 50);
		t.onChat("BUFF! You have gained Douce Pluie de Stinky Cheese I! Press TAB or type /effects to view your active effects!", now + 100);
		t.tick(now + 150);
		assertEquals(1, session().count(Source.CONSUMABLES));
		assertEquals(745_000, session().value(Source.CONSUMABLES, t.valuer()), 1e-9);
	}

	@Test
	void potionWithoutBuffLineNotBooked() {
		t.onInventory(Map.of(POTION, 1), false, false, now);
		t.onInventory(Map.of(), false, false, now + 50);
		t.tick(now + 5_000);
		assertEquals(0, session().count(Source.CONSUMABLES));
	}

	@Test
	void potionIntoChestNotBooked() {
		t.onInventory(Map.of(POTION, 1), false, false, now);
		t.onInventory(Map.of(), true, false, now + 50);
		t.onChat("BUFF! You have gained Douce Pluie de Stinky Cheese I!", now + 100);
		t.tick(now + 5_000);
		assertEquals(0, session().count(Source.CONSUMABLES));
	}

	@Test
	void repellentUsesInstantBuyWithoutPurchase() {
		prices.put("PEST_REPELLENT", new Quote(40_000, 35_000, 42_000, Double.NaN, Double.NaN));
		t.onInventory(Map.of("PEST_REPELLENT", 3), false, false, now);
		t.onInventory(Map.of("PEST_REPELLENT", 2), false, false, now + 50);
		assertEquals(1, session().count(Source.CONSUMABLES));
		assertEquals(42_000, session().value(Source.CONSUMABLES, t.valuer()), 1e-9);
	}

	@Test
	void buyOrderIsNotAPurchase() {
		settings.consumables.add(new ConsumableWatcher.Tracked("ENCHANTED_IRON", "Enchanted Iron Ingot", ""));
		t.applySettings();
		t.onChat("[Bazaar] Buy Order Setup! 50x Enchanted Iron Ingot for 26,085 coins.", now);
		assertTrue(t.consumables().purchases().isEmpty());
		t.onChat("[Bazaar] Bought 2x Enchanted Iron Ingot for 1,000 coins!", now);
		assertEquals(2, t.consumables().purchases().get("enchanted iron ingot").size());
	}

	// ---------------------------------------------------------------- Aktive Zeit / Session

	@Test
	void activeClockCountsAfkWaitButNotPause() {
		ActiveClock c = new ActiveClock();
		c.setAfkMs(60_000);
		long active = 0;
		for (long s = 0; s <= 900; s++) {
			long ms = s * 1_000;
			if (s <= 600 && s % 20 == 0) c.activity(ms);
			active += c.tick(ms, true);
		}
		assertEquals(11 * 60_000, active);
	}

	@Test
	void perHourDashUnderOneMinute() {
		Ledger l = new Ledger(true, 0);
		l.addCoins(Source.PESTS, 1_000_000);
		l.activeMs = 30_000;
		assertTrue(Double.isNaN(l.perHour(t.valuer(), s -> true)));
		l.activeMs = 30 * 60_000;
		assertEquals(2_000_000, l.perHour(t.valuer(), s -> true), 1e-6);
	}

	@Test
	void newSessionAfterAwayTotalStays() {
		t.onChat("You received 7x Enchanted Potato for killing a Locust!", now);
		t.tick(now);
		long totalKills = t.sessions().total().count(Source.PESTS);
		t.setInGarden(false);
		t.tick(now + 1_000);
		now += 45 * 60_000;
		t.setInGarden(true);
		assertTrue(t.tick(now));
		assertTrue(session().amounts.isEmpty());
		assertEquals(totalKills, t.sessions().total().count(Source.PESTS));
		assertEquals(1, totalKills);
	}

	@Test
	void savedSessionResumesOnlyWhenRecent() {
		Ledger saved = new Ledger(true, 0);
		saved.addCoins(Source.PESTS, 5);
		saved.lastActivityMs = 10 * 60_000;
		assertSame(saved, new SessionManager(saved, null, 20 * 60_000, 30 * 60_000).session());
		assertNotSame(saved, new SessionManager(saved, null, 60 * 60_000, 30 * 60_000).session());
	}

	@Test
	void totalFreezesIncomeAtBookingPrice() {
		prices.put("Enchanted Potato", 100);
		t.onChat("You received 10x Enchanted Potato for killing a Locust!", now);
		t.tick(now + ItemFlow.EXPECT_MS + 1);
		prices.put("Enchanted Potato", 200);
		assertEquals(2_000, session().value(Source.PESTS, t.valuer()), 1e-9);
		assertEquals(1_000, t.sessions().total().value(Source.PESTS, t.valuer()), 1e-9);
	}

	@Test
	void simulationNeverTouchesTotal() {
		t.sessions().startSimulation(now);
		t.onChat("You received 7x Enchanted Potato for killing a Locust!", now);
		t.onChat("You received 3x Enchanted Sugar for killing a Mosquito!", now + 40_000);
		t.tick(now + ItemFlow.EXPECT_MS + 1);
		assertEquals(7, amount(Source.PESTS, "Enchanted Potato"));
		assertTrue(t.sessions().total().isEmpty());
		t.sessions().stopSimulation();
		t.clearPending(); // offene Sim-Erwartungen dürfen nicht in die echte Session
		t.tick(now + 2 * ItemFlow.EXPECT_MS);
		assertTrue(session().isEmpty());
	}

	@Test
	void disabledSourceNotCounted() {
		settings.sources.put(Source.VISITORS, false);
		t.onVisitorOffer("Duke", VisitorOfferParser.parse(ParserTest.OFFER_LORE), now);
		t.onChat("OFFER ACCEPTED with Duke (UNCOMMON)", now);
		assertTrue(session().amounts.isEmpty());
	}

	@Test
	void unknownPriceIsZeroNotNaN() {
		t.onChat("You received 7x Mystery Thing for killing a Locust!", now);
		t.tick(now + ItemFlow.EXPECT_MS + 1);
		assertEquals(0, session().profit(t.valuer(), settings::on), 1e-9);
		assertFalse(session().breakdown(Source.PESTS, t.valuer()).getFirst().known());
	}

	@Test
	void stopFreezesClockAndBookings() {
		t.onChat("SPRAYONATOR! You sprayed Plot - 7 with Compost!", now);
		t.tick(now);
		t.tick(now + 10_000);
		long active = session().activeMs;
		assertTrue(active > 0);
		assertFalse(PanelLines.uptime(t, false, now + 10_000).contains("STOPPED"));
		t.setStopped(true);
		t.tick(now + 20_000);
		t.onChat("SPRAYONATOR! You sprayed Plot - 7 with Compost!", now + 20_000);
		assertEquals(active, session().activeMs);
		assertEquals(1, session().count(Source.SPRAYS));
		assertTrue(PanelLines.uptime(t, false, now + 20_000).startsWith("§cSTOPPED"));
		t.setStopped(false);
		assertFalse(t.stopped());
	}

	@Test
	void bookIdsGetReadableNames() {
		assertEquals("Turbo-Wheat I", t.valuer().displayName("ENCHANTMENT_TURBO_WHEAT_1"));
		assertEquals("Turbo-Mushrooms I", t.valuer().displayName("ENCHANTMENT_TURBO_MUSHROOMS_1"));
		assertEquals("Pesterminator I", t.valuer().displayName("ENCHANTMENT_PESTERMINATOR_1"));
	}

	@Test
	void charmShardsFromPests() {
		prices.put("Keeled Slug Shard", 10_000).put("Field Mouse Shard", 2_000);
		t.onChat("CHARM! You charmed the Field Mouse and received 1 Field Mouse Shard!", now);
		t.onChat("CHARM! You charmed the Slug and received 2 Keeled Slug Shards!", now + 1000);
		assertEquals(1, amount(Source.PESTS, "Field Mouse Shard"));
		assertEquals(2, amount(Source.PESTS, "Keeled Slug Shard"));
	}

	@Test
	void mutationsSackIsGreenhouse() {
		prices.put("Ashwreath", 5_000);
		t.onSack(List.of(new SackChangeParser.Change("Ashwreath", 3, "Mutations Sack")), 30_000, now);
		assertEquals(3, amount(Source.GREENHOUSE, "Ashwreath"));
		assertEquals(0, amount(Source.PESTS, "Ashwreath"));
		assertTrue(PanelLines.build(t, false, null).stream().anyMatch(l -> l.contains("Greenhouse")));
	}

	@Test
	void greenhousePlotRoutesFarmingAndPests() {
		settings.greenhousePlotCount = 1;
		settings.greenhousePlots = new ArrayList<>(List.of("4"));
		prices.put("Wild Rose", 2).put("Fermento", 240_000);
		// im Greenhouse-Plot 4: Ernte + Rare Drop → Greenhouse
		for (int i = 0; i < 60; i++) t.onSidebar(new SidebarParser.Info(-1, true, "4", -1), false, now + i * 500L);
		long at = now + 30_000;
		t.onSack(List.of(ch("Wild Rose", 288, "Agronomy Sack")), 28_000, at);
		t.onChat("RARE DROP! Fermento (+150)", at);
		assertEquals(288, amount(Source.GREENHOUSE, "WILD_ROSE"));
		assertEquals(0, amount(Source.FARMING, "WILD_ROSE"));
		assertEquals(1, amount(Source.GREENHOUSE, "Fermento"));
		// Mutation aus unbekanntem Sack und direkt ins Inventar → Greenhouse
		t.onSack(List.of(ch("Ashwreath", 3, "Some Unknown Sack")), 28_000, at);
		assertEquals(3, amount(Source.GREENHOUSE, "Ashwreath"));
		t.onGardenInventory(Map.of(), false, null, at);
		t.onGardenInventory(Map.of("Jerryflower", 2L), false, null, at + 500);
		t.tick(at + 40_000);
		assertEquals(2, amount(Source.GREENHOUSE, "Jerryflower"));
		// draußen in Plot 3 → Farming
		for (int i = 0; i < 60; i++) t.onSidebar(new SidebarParser.Info(-1, true, "3", -1), false, at + 1_000 + i * 500L);
		t.onSack(List.of(ch("Wild Rose", 100, "Agronomy Sack")), 28_000, at + 31_000);
		assertEquals(100, amount(Source.FARMING, "WILD_ROSE"));
		assertEquals(288, amount(Source.GREENHOUSE, "WILD_ROSE"));
	}

	@Test
	void greenhousePlotsLearnedAutomatically() {
		settings.greenhousePlots = new ArrayList<>();
		// Plot-Menü: Plot 4 und 7 haben eine Greenhouse-Zeile
		var slots = List.of(
				new PlotMenuParser.Slot("§aPlot - 4", List.of("§7Type: §aGreenhouse")),
				new PlotMenuParser.Slot("Plot - 3", List.of("Wheat")),
				new PlotMenuParser.Slot("Plot - 7", List.of("Greenhouse Tier I")),
				new PlotMenuParser.Slot("Plot - 9", List.of("Unlock a Greenhousey thing")));
		t.onPlotMenu("Visitor's Logbook", slots);
		assertTrue(settings.activeGreenhousePlots().isEmpty());
		t.onPlotMenu("Configure Plots", slots);
		assertEquals(List.of("4", "7"), settings.activeGreenhousePlots());
		assertTrue(t.takeSettingsDirty());
		assertFalse(t.takeSettingsDirty());
		// Mutations Sack wächst, Spieler stand 30 s in Plot 2 → Plot 2 dazu
		for (int i = 0; i < 61; i++) t.onSidebar(new SidebarParser.Info(-1, true, "2", -1), false, now + i * 500L);
		t.onSack(List.of(ch("Ashwreath", 3, "Mutations Sack")), 28_000, now + 30_000);
		assertEquals(List.of("4", "7", "2"), settings.activeGreenhousePlots());
		assertEquals(3, amount(Source.GREENHOUSE, "Ashwreath"));
		// gerade erst den Plot gewechselt → nicht lernen (und voll)
		settings.setGreenhousePlots(List.of("4"));
		t.onSidebar(new SidebarParser.Info(-1, true, "5", -1), false, now + 31_000);
		t.onSack(List.of(ch("Ashwreath", 3, "Mutations Sack")), 28_000, now + 32_000);
		assertEquals(List.of("4"), settings.activeGreenhousePlots());
	}

	private void inPlot(String plot, long from, long ms) {
		for (long at = from; at <= from + ms; at += 500) t.onSidebar(new SidebarParser.Info(-1, true, plot, -1), false, at);
	}

	/** Weggeworfen und wieder aufgehoben ist kein neuer Drop. */
	@Test
	void droppedAndPickedUpAgainIsNoProfit() {
		prices.put("Euclid's Wheat Hoe", 50_000_000);
		t.onGardenInventory(Map.of("Overclocker 3000", 1L), false, null, now);
		t.onGardenInventory(Map.of(), false, null, now + 100);
		t.onGardenInventory(Map.of("Overclocker 3000", 1L), false, null, now + 2_000);
		t.tick(now + 60_000);
		assertEquals(0, amount(Source.PESTS, "Overclocker 3000"));
		// im Greenhouse zählt jeder Zugang – aber nicht das eigene Werkzeug
		settings.greenhousePlots = new ArrayList<>(List.of("4"));
		inPlot("4", now + 60_000, 0);
		t.onGardenInventory(Map.of("Overclocker 3000", 1L, "Euclid's Wheat Hoe", 1L), false, null, now + 60_000);
		t.tick(now + 100_000);
		session().amounts.clear();
		t.onGardenInventory(Map.of("Overclocker 3000", 1L), false, null, now + 100_100);
		t.onGardenInventory(Map.of("Overclocker 3000", 1L, "Euclid's Wheat Hoe", 1L), false, null, now + 102_000);
		t.tick(now + 160_000);
		assertEquals(0, amount(Source.GREENHOUSE, "Euclid's Wheat Hoe"));
	}

	/** Neue Mutation: erst Inventar, dann Sack → nur einmal. */
	@Test
	void greenhouseItemMovedToSackCountsOnce() {
		settings.greenhousePlots = new ArrayList<>(List.of("4"));
		inPlot("4", now, 0);
		t.onGardenInventory(Map.of(), false, null, now);
		t.onGardenInventory(Map.of("Jerryflower", 3L), false, null, now + 500);
		t.onGardenInventory(Map.of(), false, null, now + 1_000);
		t.onSack(List.of(ch("Jerryflower", 3, "Some Unknown Sack")), 5_000, now + 5_000);
		t.tick(now + 60_000);
		assertEquals(3, amount(Source.GREENHOUSE, "Jerryflower"));
	}

	/** Die Meldung, aus der der Plot gelernt wird, zählt schon ganz als Greenhouse. */
	@Test
	void learningMessageAlreadyCountsAsGreenhouse() {
		inPlot("2", now, 30_000);
		t.onSack(List.of(ch("Ashwreath", 3, "Mutations Sack"), ch("Wild Rose", 288, "Agronomy Sack")), 28_000, now + 30_000);
		assertEquals(List.of("2"), settings.activeGreenhousePlots());
		assertEquals(288, amount(Source.GREENHOUSE, "WILD_ROSE"));
		assertEquals(0, amount(Source.FARMING, "WILD_ROSE"));
	}

	/** Mehr als 3 Treffer im Plot-Menü: „Greenhouse“ steht dort allgemein in der Lore → nichts übernehmen. */
	@Test
	void plotMenuWithGenericGreenhouseLineIsIgnored() {
		settings.greenhousePlots = new ArrayList<>(List.of("4"));
		List<PlotMenuParser.Slot> slots = new ArrayList<>();
		for (int i = 1; i <= 24; i++) slots.add(new PlotMenuParser.Slot("Plot - " + i, List.of("Build a Greenhouse here!")));
		t.onPlotMenu("Configure Plots", slots);
		assertEquals(List.of("4"), settings.activeGreenhousePlots());
		assertFalse(t.takeSettingsDirty());
	}

	/** Eingabefelder in /gp gh schreiben per Index in die Liste: sie muss nach dem Lernen 3 Plätze behalten. */
	@Test
	void learningKeepsThreeEditablePlots() {
		settings.greenhousePlotCount = 3;
		settings.greenhousePlots = new ArrayList<>(List.of("4", "", ""));
		assertTrue(settings.learnGreenhousePlot("2"));
		assertEquals(3, settings.greenhousePlotCount);
		assertEquals(3, settings.greenhousePlots.size());
		assertEquals(List.of("4", "2"), settings.activeGreenhousePlots());
	}


	/** Schätzung aus dem Werkzeug-Zähler steht im Greenhouse-Plot bei Greenhouse, nicht bei Farming. */
	@Test
	void estimateInGreenhouseIsGreenhouse() {
		prices.put("POTATO_ITEM", 3);
		settings.greenhousePlots = new ArrayList<>(List.of("4"));
		inPlot("4", now, 0);
		t.onSack(List.of(ch("Potato", 1, "Agronomy Sack")), now);
		t.onHeldTool("THEORETICAL_HOE_POTATO_3", "uuid-1", 1_000_000, false, false, now + 100);
		t.onHeldTool("THEORETICAL_HOE_POTATO_3", "uuid-1", 1_001_000, false, false, now + 1_000);
		assertEquals(0, t.pendingFarming(), 1e-9);
		assertEquals(3_000, t.pending(Source.GREENHOUSE), 1e-9);
		List<String> lines = PanelLines.build(t, false);
		assertTrue(lines.stream().anyMatch(l -> l.contains("Greenhouse") && l.contains("3k")));
		assertTrue(lines.stream().noneMatch(l -> l.contains("Farming")));
	}
}
