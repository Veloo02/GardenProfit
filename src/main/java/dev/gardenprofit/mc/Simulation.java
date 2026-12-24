package dev.gardenprofit.mc;

import dev.gardenprofit.GardenProfit;
import dev.gardenprofit.Messages;
import dev.gardenprofit.core.parse.PestTabParser;
import dev.gardenprofit.core.parse.SackChangeParser.Change;
import dev.gardenprofit.core.parse.SidebarParser;
import dev.gardenprofit.core.parse.VisitorOfferParser;
import dev.gardenprofit.core.track.GardenTracker;

import java.util.List;
import java.util.Map;

/**
 * X5 {@code /gardenprofit sim}: spielt Beispielzeilen aus docs/HYPIXEL-SIGNALE.md ab (Pests, Spray, Rare Crop, Crop Fever,
 * Visitor, Contest, Trank), erhöht einen simulierten Werkzeug-Zähler (Bountiful) und schickt Sack-Meldungen (Crops, Pest-Drops)
 * – HUD ohne Hypixel prüfen.
 * Simulierte Buchungen gehen in eine eigene Session und nie ins Total. {@code /gardenprofit sim stop} holt die echte Session zurück.
 */
public final class Simulation {
	private static final int LENGTH_TICKS = 45 * 20;
	private static final String TOOL = "THEORETICAL_HOE_POTATO_3";
	private static int tick = -1;
	private static boolean shown;
	private static long counter;
	private static long purse;

	private Simulation() {
	}

	/** Läuft gerade ein Skript oder wird die Sim-Session noch angezeigt? */
	public static boolean active() {
		return shown;
	}

	public static void start() {
		GardenTracker t = GardenProfit.tracker();
		t.sessions().stopSimulation();
		t.sessions().startSimulation(GardenProfit.now());
		t.clearPending();
		shown = true;
		PriceService.demo = true;
		t.onPestTab(new PestTabParser.Info(1, List.of("7"), "3m 29s", "Plant Matter", "9m"));
		tick = 0;
		counter = 1_000_000;
		purse = 50_000_000;
		Messages.info("Simulation started (45 s). Separate session – total is not touched. Stop: /gardenprofit sim stop"
				+ (GardenProfit.PRICES.known() == 0 ? " (no prices loaded – using demo prices)" : ""));
	}

	public static void stop() {
		if (!shown) return;
		shown = false;
		PriceService.demo = false;
		tick = -1;
		GardenProfit.tracker().sessions().stopSimulation();
		GardenProfit.tracker().clearPending();
		GardenProfit.tracker().setInGarden(false);
		Messages.info("Simulation ended – real session restored.");
	}

	private static void chat(String line) {
		GardenProfit.tracker().onChat(line, GardenProfit.now());
	}

	private static void sack(List<Change> changes) {
		GardenProfit.tracker().onSack(changes, GardenProfit.now());
	}

	private static void sidebar() {
		GardenProfit.tracker().onSidebar(new SidebarParser.Info(purse, true, "4", -1), false, GardenProfit.now());
	}

	public static void tick() {
		if (!shown) return;
		GardenTracker t = GardenProfit.tracker();
		t.setInGarden(true);
		if (tick < 0) return;
		long now = GardenProfit.now();
		// Farmen: 20 Crops pro Sekunde mit Bountiful-Hoe (Zähler alle 5 Ticks)
		if (tick < 40 * 20 && tick % 5 == 0) {
			if (tick > 0) counter += 5;
			t.onHeldTool(TOOL, "sim-hoe", counter, true, false, now);
		}
		switch (tick) {
			case 20 -> sidebar();
			case 40 -> chat("You received 7x Enchanted Potato for killing a Locust!");
			case 60 -> {
				purse += 4_500;
				sidebar();
			}
			case 100 -> chat("RARE DROP! Mutant Nether Wart x9 (+134)");
			case 140 -> chat("SPRAYONATOR! You sprayed Plot - 7 with 3 Plant Matter!");
			case 180 -> chat("RARE CROP! Cropie (+97)");
			case 200 -> chat("[NPC] Feast Chef Ted: Thanks for the donation! I've added a Kernel to your purse.");
			case 210 -> chat("RARE CROP! Cane Knot (+137.6)");
			case 220 -> chat("WOAH! You caught a case of the CROP FEVER for 60 seconds!");
			case 240 -> chat("RARE DROP! You dropped 48x Enchanted Melon Slice!");
			case 260 -> chat("GONE! Your CROP FEVER has been cured!");
			case 300 -> t.onVisitorOffer("Duke", VisitorOfferParser.parse(List.of("Items Required:", " Enchanted Hay Bale x28", "",
					"Rewards:", " +7.2k Farming XP", " +23 Brass", " +10 Bits", " Jacob's Ticket", " Flowering Bouquet")), now);
			case 320 -> chat("OFFER ACCEPTED with Duke (UNCOMMON)");
			case 360 -> sack(List.of(new Change("Potato", 360, "Agronomy Sack"), new Change("Enchanted Potato", 7, "Agronomy Sack"),
					new Change("Mutant Nether Wart", 9, "Agronomy Sack"), new Change("Enchanted Melon Slice", 48, "Agronomy Sack"),
					new Change("Cropie", 1, "Garden Sack")));
			case 400 -> {
				for (String l : new String[]{"FARMING CONTEST REWARDS CLAIMED", "» Sunflower Contest on Autumn 31st, Year 472", "REWARDS",
						"Jacob's Ticket x271", "Carnival Ticket x21", "1x Turbo-Cacti I Book", "+8 gold medals", "+2,293 Bits", "Overclocker 3000 x4"}) {
					chat(l);
				}
			}
			case 480 -> {
				t.onInventory(Map.of("POTION_STINKY_CHEESE;1", 1), false, false, now);
			}
			case 500 -> t.onInventory(Map.of(), false, false, now);
			case 505 -> chat("BUFF! You have gained Douce Pluie de Stinky Cheese I! Press TAB or type /effects to view your active effects!");
			case 600 -> sack(List.of(new Change("Potato", 300, "Agronomy Sack"), new Change("Beady Eyes", 1, "Garden Sack")));
			case 610 -> {
				// Bountiful-Gutschrift: 0,2 Coins × 30 s × 20 Crops/s ≈ 120 Coins
				purse += 120;
				sidebar();
			}
			case LENGTH_TICKS -> {
				tick = -1;
				Messages.info("Simulation finished. The sim session stays visible until /gardenprofit sim stop.");
				return;
			}
			default -> {
			}
		}
		tick++;
	}
}
