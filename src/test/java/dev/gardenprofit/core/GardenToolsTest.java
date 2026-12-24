package dev.gardenprofit.core;

import dev.gardenprofit.core.parse.PestTabParser;
import dev.gardenprofit.core.parse.PlotMenuParser;
import dev.gardenprofit.core.parse.SidebarParser;
import dev.gardenprofit.core.parse.VisitorOfferParser;
import dev.gardenprofit.core.price.Valuer;
import dev.gardenprofit.core.track.GardenPlots;
import dev.gardenprofit.core.track.GardenTracker;
import dev.gardenprofit.core.track.HotkeyGate;
import dev.gardenprofit.core.track.PanelLines;
import dev.gardenprofit.core.track.SessionManager;
import dev.gardenprofit.core.track.Settings;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Garden-Hotkeys, Pest-/Spray-Timer und Visitor-Fenster (Nutzerwunsch 24.12.). */
class GardenToolsTest {
	TestPrices prices;
	Settings settings;
	GardenTracker t;
	long now = 1_000_000;

	@BeforeEach
	void setUp() {
		prices = new TestPrices();
		settings = new Settings();
		settings.bazaarTaxPercent = 0;
		t = new GardenTracker(settings, new Valuer(prices), new SessionManager(null, null, now, 30 * 60_000L));
		t.onSidebar(new SidebarParser.Info(-1, true, "11", -1), false, now);
	}

	private List<String> timers(String... tab) {
		t.onPestTab(PestTabParser.parse(List.of(tab)));
		return PanelLines.build(t, false).stream().filter(l -> l.contains("Cooldown") || l.contains("Spray")).toList();
	}

	/** Echte Zeilen aus dem Dump vom 20.12. 17:59 (Reihenfolge dort zufällig). */
	@Test
	void readsPestWidget() {
		PestTabParser.Info i = PestTabParser.parse(List.of("§b§lVisitors: §f(8)", "§r Cooldown: §e3m 29s", "§r Alive: §40", "§r Next Visitor: §b7m",
				"§4§lPests:", "§r Repellent: §7None", "§r Spray: §aPlant Matter §7(9m)", "§r Bonus: §6+400 §b9m", "§r Bonus Pest Chance: §2386"));
		assertEquals(new PestTabParser.Info(0, List.of(), "3m 29s", "Plant Matter", "9m"), i);
		i = PestTabParser.parse(List.of(" Alive: 8", " Plots: 4, 12, 13", " Cooldown: MAX PESTS", " Spray: None"));
		assertEquals(new PestTabParser.Info(8, List.of("4", "12", "13"), "MAX PESTS", "None", null), i);
		assertEquals(PestTabParser.Info.EMPTY, PestTabParser.parse(List.of("Area: Garden")));
	}

	@Test
	void timersInPanel() {
		assertEquals(List.of("§ePest Cooldown: §b3m 29s", "§eSpray §8(Plant Matter)§7: §b9m"), timers("Cooldown: 3m 29s", "Spray: Plant Matter (9m)"));
		assertEquals(List.of("§ePest Cooldown: §aREADY", "§eSpray §8(Honey Jar)§7: §c53s"), timers("Cooldown: READY", "Spray: Honey Jar (53s)"));
		assertEquals(List.of("§ePest Cooldown: §cMAX PESTS", "§eSpray §8(Compost)§7: §c1m 3s"), timers("Cooldown: MAX PESTS", "Spray: Compost (1m 3s)"));
		assertEquals(List.of("§eSpray: §cnone"), timers("Spray: None"));
		// Haarlinie nur über der ersten Timer-Zeile und über „Profit Per Hour“
		timers("Cooldown: READY", "Spray: None");
		List<String> l = PanelLines.build(t, false);
		int first = l.indexOf("§ePest Cooldown: §aREADY");
		assertTrue(PanelLines.startsBlock(l, first));
		assertFalse(PanelLines.startsBlock(l, first + 1));
		// Barn: kein „Spray: none“; ohne Widget oder abgeschaltet: nichts
		t.onSidebar(new SidebarParser.Info(-1, true, null, -1), false, now);
		assertEquals(List.of(), timers("Spray: None"));
		assertEquals(List.of(), timers("Area: Garden"));
		settings.showTimers = false;
		assertEquals(List.of(), timers("Cooldown: READY"));
	}

	@Test
	void nearestPestPlot() {
		// Spieler steht in Plot 11 (Ostrand, Mitte bei x=192, z=0)
		assertEquals("3", GardenPlots.nearestPestPlot(List.of("21", "3", "10"), "11", 192, 0));
		assertEquals("16", GardenPlots.nearestPestPlot(List.of("11", "24", "16"), "11", 192, -20)); // eigener Plot wird übersprungen
		assertEquals("22", GardenPlots.nearestPestPlot(List.of("23", "22"), "11", 192, 0)); // Ecken: Nordost vor Südwest
		assertNull(GardenPlots.nearestPestPlot(List.of("11"), "11", 192, 0));
		assertNull(GardenPlots.nearestPestPlot(List.of(), "11", 192, 0));
		assertEquals("22a", GardenPlots.nearestPestPlot(List.of("22a"), null, 0, 0)); // unbekannter Name geht trotzdem
	}

	/** 1 Tastendruck = höchstens 1 Befehl, auch beim Gedrückthalten mit Tastenwiederholung. */
	@Test
	void oneCommandPerKeyPress() {
		HotkeyGate g = new HotkeyGate();
		int sent = 0;
		for (int i = 0; i < 100; i++) if (g.fresh("spawn", true, true) && g.allow(now + i * 50L)) sent++; // 5 s gehalten
		assertEquals(1, sent);
		assertFalse(g.fresh("spawn", false, false)); // losgelassen
		assertTrue(g.fresh("spawn", true, true));
		assertTrue(g.allow(now + 5_100));
		assertFalse(g.allow(now + 5_500)); // zweite Taste sofort danach: Sperre 1 s
		assertTrue(g.allow(now + 6_100));
		assertTrue(g.fresh("barn", true, false)); // kurz getippt, im selben Tick wieder los
	}

	@Test
	void visitorOfferValue() {
		prices.put("Enchanted Hay Bale", 1_000).put("Flowering Bouquet", 30_000).put("ENCHANTMENT_GREEN_THUMB_1", 1_500_000);
		var offer = VisitorOfferParser.parse(List.of("Items Required:", " Enchanted Hay Bale x28", " Mystery Thing x2", "",
				"Rewards:", " +7.2k Farming XP", " +23 Brass", " Flowering Bouquet"));
		List<String> l = PanelLines.visitorOffer("Duke", offer, t.valuer());
		assertEquals("§e§lDuke", l.get(0));
		assertEquals("§eProfit: §a25k", l.get(1)); // 30.000 + 23 × 1.000 − 28.000
		assertTrue(l.contains("§aRewards: §a53k"), l.toString());
		assertTrue(l.contains("§cItems: §c-28k"), l.toString());
		assertTrue(l.stream().anyMatch(x -> x.contains("Mystery Thing") && x.contains("?")), l.toString());
		prices.put("Enchanted Hay Bale", 100_000);
		assertEquals("§eProfit: §c-2.75M", PanelLines.visitorOffer("Duke", offer, t.valuer()).get(1));
		// nur solange genau dieses Menü offen ist
		t.onVisitorOffer("Duke", offer, now);
		assertTrue(t.openOffer("Duke", now + 1_000).isPresent());
		assertTrue(t.openOffer("Bazaar", now + 1_000).isEmpty());
		assertTrue(t.openOffer("Duke", now + 5_000).isEmpty());
	}

	/** G24: Wortlaut aus SkyHanni („§7Greenhouse Plot“). */
	@Test
	void greenhouseLineInPlotMenu() {
		assertEquals(List.of("4"), PlotMenuParser.greenhousePlots("Configure Plots", List.of(
				new PlotMenuParser.Slot("§aPlot §7- §b4", List.of("§7Greenhouse Plot", "", "§eClick to teleport!")),
				new PlotMenuParser.Slot("§aPlot §7- §b5", List.of("§7Cleanup: §b0% Completed")),
				new PlotMenuParser.Slot("§aThe Barn", List.of()))));
	}
}
