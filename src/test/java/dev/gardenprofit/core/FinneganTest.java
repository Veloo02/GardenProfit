package dev.gardenprofit.core;

import dev.gardenprofit.core.parse.SackChangeParser.Change;
import dev.gardenprofit.core.parse.SidebarParser;
import dev.gardenprofit.core.parse.VisitorOfferParser;
import dev.gardenprofit.core.price.Valuer;
import dev.gardenprofit.core.track.ConsumableWatcher;
import dev.gardenprofit.core.track.Finnegan;
import dev.gardenprofit.core.track.GardenTracker;
import dev.gardenprofit.core.track.PanelLines;
import dev.gardenprofit.core.track.SessionManager;
import dev.gardenprofit.core.track.Settings;
import dev.gardenprofit.core.track.Source;
import dev.gardenprofit.mc.ElectionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** Finnegan-Detector: Mayor/Minister, Grand Feast, Kernels, Fine Flour. */
class FinneganTest {
	static final String KERNEL = "[NPC] Feast Chef Ted: Thanks for the donation! I've added a Kernel to your purse.";
	static final String FINNEGAN_MAYOR = """
			{"success":true,"mayor":{"key":"farming","name":"Finnegan","perks":[
			{"name":"Pest Eradicator","description":"x","minister":false},{"name":"Grand Feast","description":"x","minister":true},
			{"name":"GOATed","description":"x"},{"name":"Blooming Business","description":"x"}],
			"minister":{"key":"mining","name":"Cole","perk":{"name":"Mining Fiesta","description":"x"}},"election":{"year":470,"candidates":[]}}}""";

	TestPrices prices;
	Settings settings;
	GardenTracker t;
	long now = 1_000_000;

	@BeforeEach
	void setUp() {
		prices = new TestPrices().put("ENCHANTMENT_FEAST_1", 500_000).put("Cane Knot", 60_000).put("Feast Flask", 90_000);
		settings = new Settings();
		settings.bazaarTaxPercent = 0;
		t = new GardenTracker(settings, new Valuer(prices), new SessionManager(null, null, now, 30 * 60_000L));
		t.setInGarden(true);
	}

	private void mayor(String name, String... perks) {
		t.finnegan().update(new Finnegan.Election(name, List.of(perks), null, null));
	}

	private long amount(Source s, String item) {
		return t.sessions().session().amounts.getOrDefault(s.name() + "|" + item, 0L);
	}

	@Test
	void readsMayorAndMinisterFromApi() {
		Finnegan.Election e = ElectionService.parse(FINNEGAN_MAYOR);
		assertEquals(new Finnegan.Election("Finnegan", List.of("Pest Eradicator", "Grand Feast", "GOATed", "Blooming Business"),
				"Cole", "Mining Fiesta"), e);
		t.finnegan().update(e);
		assertTrue(t.finnegan().grandFeast());
		assertTrue(t.finnegan().bloomingBusiness());
		// Special-Mayor: kein Minister
		assertEquals(new Finnegan.Election("Jerry", List.of("Perkpocalypse"), null, null),
				ElectionService.parse("{\"mayor\":{\"name\":\"Jerry\",\"perks\":[{\"name\":\"Perkpocalypse\"}]}}"));
		assertThrows(RuntimeException.class, () -> ElectionService.parse("{\"success\":false}"));
	}

	@Test
	void feastCropsAreFinneganOnlyWhileInOffice() {
		mayor("Cole", "Mining Fiesta");
		t.onChat("RARE CROP! Cane Knot (+137.6)", now); // normales Harvest Feast
		assertEquals(1, amount(Source.FARMING, "Cane Knot"));
		mayor("Finnegan", "Grand Feast");
		t.onChat("RARE CROP! Cane Knot (+137.6)", now + 1_000);
		t.onChat("RARE CROP! Cropie (+125)", now + 1_000);
		assertEquals(1, amount(Source.FINNEGAN, "Cane Knot"));
		assertEquals(1, amount(Source.FARMING, "Cane Knot"));
		assertEquals(1, amount(Source.FARMING, "Cropie"));
		// Sack-Meldung danach: nicht doppelt; ohne Chatzeile zählt sie selbst
		t.onSack(List.of(new Change("Cane Knot", 2, "Garden Sack")), 5_000, now + 5_000);
		t.onSack(List.of(new Change("Feastfungus", 1, "Garden Sack")), 5_000, now + 6_000);
		assertEquals(1, amount(Source.FINNEGAN, "Cane Knot"));
		assertEquals(1, amount(Source.FINNEGAN, "Feastfungus"));
		assertEquals(0, amount(Source.PESTS, "Feastfungus"));
	}

	@Test
	void everyFeastCropIsKnown() {
		mayor("Finnegan", "Grand Feast");
		for (String i : List.of("Cornucopia", "Carrot Zest", "Deepfries", "Aggourdian", "Cane Knot", "Melon Juice", "Cactus Flower",
				"Designer Coffee Beans", "Feastfungus", "Botroot", "Salted Sunflower Seeds", "Crystalized Moonlight", "Floral Gelatin")) {
			t.onChat("RARE CROP! " + i + " (+115)", now);
			assertEquals(1, amount(Source.FINNEGAN, i), i);
		}
	}

	@Test
	void kernelsCountAndProveGrandFeast() {
		assertFalse(t.finnegan().grandFeast()); // API nicht erreichbar
		t.onChat("RARE CROP! Seasoning (+115) (automatically donated)", now);
		t.onChat(KERNEL, now);
		assertTrue(t.finnegan().grandFeast());
		t.onChat("RARE CROP! Seasoning (+115) (automatically donated)", now + 1_000);
		t.onChat(KERNEL, now + 1_000);
		assertEquals(2, amount(Source.FINNEGAN, Valuer.KERNEL));
		assertEquals(40_000, t.sessions().session().value(Source.FINNEGAN, t.valuer()), 1e-6); // 2 × 500.000 ÷ 25
		assertTrue(PanelLines.build(t, false).stream().anyMatch(l -> l.contains("Finnegan") && l.contains("(2 kernels)") && l.contains("40k")));
		assertEquals("Kernel", t.valuer().displayName(Valuer.KERNEL));
		// Beweis gilt 6 h (Jerry: Zusatz-Mayor wechselt)
		t.tick(now + 1_000 + Finnegan.EVIDENCE_MS);
		assertTrue(t.finnegan().grandFeast());
		t.tick(now + 2_000 + Finnegan.EVIDENCE_MS);
		assertFalse(t.finnegan().grandFeast());
	}

	@Test
	void ministerBringsOnlyHisOnePerk() {
		t.finnegan().update(new Finnegan.Election("Cole", List.of("Mining Fiesta"), "Finnegan", "GOATed"));
		t.onChat("RARE CROP! Cane Knot (+137.6)", now);
		assertEquals(1, amount(Source.FARMING, "Cane Knot"));
		assertEquals("Finnegan is Minister: GOATed.", t.finnegan().notice());
		t.finnegan().update(new Finnegan.Election("Cole", List.of("Mining Fiesta"), "Finnegan", "Grand Feast"));
		t.onChat("RARE CROP! Cane Knot (+137.6)", now);
		assertEquals(1, amount(Source.FINNEGAN, "Cane Knot"));
	}

	@Test
	void votedOutEndsDetectionAtOnce() {
		mayor("Finnegan", "Grand Feast");
		t.onChat(KERNEL, now);
		mayor("Diana", "Mythological Ritual");
		assertFalse(t.finnegan().grandFeast());
	}

	@Test
	void noticeOncePerTerm() {
		assertNull(t.finnegan().notice());
		mayor("Finnegan", "Grand Feast", "GOATed");
		assertEquals("Finnegan is Mayor: Grand Feast, GOATed. His items count in the Finnegan row.", t.finnegan().notice());
		assertNull(t.finnegan().notice());
		mayor("Finnegan", "Pest Eradicator", "Grand Feast", "GOATed");
		assertEquals(List.of("§7Pest Eradicator, Grand Feast", "§7GOATed"), PanelLines.tooltip(t, Source.FINNEGAN, false, 10).subList(1, 3));
	}

	@Test
	void fineFlourFromVisitors() {
		prices.put("Fine Flour", 1_000).put("Flowering Bouquet", 30_000);
		var offer = VisitorOfferParser.parse(List.of("Items Required:", " Enchanted Hay Bale x1", "", "Rewards:", " +2 Fine Flour", " Flowering Bouquet"));
		t.onVisitorOffer("Duke", offer, now);
		t.onChat("OFFER ACCEPTED with Duke (UNCOMMON)", now + 1_000);
		assertEquals(2, amount(Source.VISITORS, "Fine Flour"));
		mayor("Finnegan", "Blooming Business");
		t.onVisitorOffer("Jacob", offer, now + 60_000);
		t.onChat("OFFER ACCEPTED with Jacob (UNCOMMON)", now + 61_000);
		assertEquals(2, amount(Source.FINNEGAN, "Fine Flour"));
		assertEquals(2, amount(Source.VISITORS, "Flowering Bouquet"));
	}

	/** Feast-Milestones bei Ted abholen: im Menü oder kurz danach; Tickets und Einkäufe zählen nicht. */
	@Test
	void feastMenuRewards() {
		t.onGardenInventory(Map.of(), false, null, now);
		t.onGardenInventory(Map.of(), true, "Grand Feast", now + 100);
		t.onGardenInventory(Map.of("Feast Flask", 1L, "Carnival Ticket", 5L), true, "Grand Feast", now + 200);
		t.onGardenInventory(Map.of("Feast Flask", 1L, "Carnival Ticket", 5L), false, null, now + 300);
		t.onGardenInventory(Map.of("Feast Flask", 3L, "Carnival Ticket", 5L), false, null, now + 400);
		t.tick(now + 60_000);
		assertEquals(3, amount(Source.FINNEGAN, "Feast Flask"));
		assertEquals(0, amount(Source.FINNEGAN, "Carnival Ticket"));
		t.onGardenInventory(Map.of("Feast Flask", 3L), true, "Bazaar", now + 61_000);
		t.onGardenInventory(Map.of("Feast Flask", 9L), true, "Bazaar", now + 61_100);
		t.onGardenInventory(Map.of("Feast Flask", 9L), false, null, now + 61_200);
		t.tick(now + 120_000);
		assertEquals(3, amount(Source.FINNEGAN, "Feast Flask"));
	}

	@Test
	void harvestFeastMenuStaysFarming() {
		t.onGardenInventory(Map.of(), true, "Harvest Feast", now);
		t.onGardenInventory(Map.of("Feast Flask", 1L), true, "Harvest Feast", now + 100);
		t.onGardenInventory(Map.of("Feast Flask", 1L), false, null, now + 200);
		t.tick(now + 60_000);
		assertFalse(t.finnegan().grandFeast());
		assertEquals(1, amount(Source.FARMING, "Feast Flask"));
	}

	/** Im Greenhouse-Plot bleiben Finnegans Items bei Finnegan, alles andere ist Greenhouse. */
	@Test
	void finneganBeatsGreenhousePlot() {
		settings.greenhousePlots = new ArrayList<>(List.of("4"));
		mayor("Finnegan", "Grand Feast");
		t.onSidebar(new SidebarParser.Info(-1, true, "4", -1), false, now);
		t.onChat("RARE CROP! Floral Gelatin (+115)", now);
		t.onChat("RARE CROP! Fermento (+150)", now);
		assertEquals(1, amount(Source.FINNEGAN, "Floral Gelatin"));
		assertEquals(1, amount(Source.GREENHOUSE, "Fermento"));
	}

	@Test
	void focacciaCostsItsKernels() {
		assertEquals(1_000_000, t.valuer().cost("FINNS_FOCACCIA"), 1e-6); // 50 Kernels × 20.000
		// vorhandene Config ohne Focaccia bekommt sie genau einmal
		Settings old = new Settings();
		old.settingsVersion = 1;
		old.consumables = new ArrayList<>(List.of(new ConsumableWatcher.Tracked("PEST_REPELLENT", "Pest Repellent", "")));
		old.fill();
		old.fill();
		assertEquals(List.of("PEST_REPELLENT", "FINNS_FOCACCIA"), old.consumables.stream().map(c -> c.id).toList());
		Settings fresh = new Settings();
		fresh.fill();
		assertEquals(1, fresh.consumables.stream().filter(c -> c.id.equals("FINNS_FOCACCIA")).count());
	}
}
