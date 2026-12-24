package dev.gardenprofit.mc;

import com.mojang.blaze3d.platform.InputConstants;
import dev.gardenprofit.GardenProfit;
import dev.gardenprofit.Messages;
import dev.gardenprofit.core.track.GardenPlots;
import dev.gardenprofit.core.track.GardenTracker;
import dev.gardenprofit.core.track.HotkeyGate;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;

/**
 * Garden-Hotkeys (Nutzerwunsch 24.12.). Die einzige Stelle der Mod, die etwas an Hypixel sendet: genau ein Befehl je
 * Tastendruck des Spielers, nur in der Garden, nie von selbst. Am Anfang unbelegt (Controls → GardenProfit).
 */
public final class Hotkeys {
	enum Action {
		SET_SPAWN("setspawn"), SPAWN("warp garden"), PEST_PLOT(null), BARN("plottp barn"),
		DESK("desk"), SACKS("sax"), WARDROBE("wardrobe"), PETS("pet");

		/** Befehl ohne „/“, null = hängt vom Spielstand ab. */
		final String command;

		Action(String command) {
			this.command = command;
		}
	}

	private static final Map<Action, KeyMapping> KEYS = new EnumMap<>(Action.class);
	private static final HotkeyGate GATE = new HotkeyGate();

	private Hotkeys() {
	}

	public static void register(KeyMapping.Category category) {
		for (Action a : Action.values()) {
			KEYS.put(a, KeyMappingHelper.registerKeyMapping(new KeyMapping("key.gardenprofit." + a.name().toLowerCase(Locale.ROOT),
					Keys.keyboard(), InputConstants.UNKNOWN.getValue(), category)));
		}
	}

	/** Jeden Tick (auch außerhalb der Garden, damit alte Drücke nicht nachwirken). */
	public static void tick(Minecraft mc) {
		GardenTracker t = GardenProfit.tracker();
		boolean usable = mc.player != null && mc.gui.screen() == null && t.inGarden() && !Simulation.active();
		for (Map.Entry<Action, KeyMapping> e : KEYS.entrySet()) {
			KeyMapping k = e.getValue();
			boolean clicked = false;
			while (k.consumeClick()) clicked = true;
			if (GATE.fresh(e.getKey().name(), clicked, k.isDown()) && usable) press(mc, t, e.getKey());
		}
	}

	private static void press(Minecraft mc, GardenTracker t, Action a) {
		String command = a.command;
		if (a == Action.PEST_PLOT) {
			var pests = t.pestTab();
			String plot = GardenPlots.nearestPestPlot(pests.plots(), t.plot(), mc.player.getX(), mc.player.getZ());
			if (plot == null) {
				Messages.info(pests.alive() < 0 ? "Pests widget not found in the tab list. Turn it on with /widget."
						: pests.plots().isEmpty() ? "No Pests on your plots right now." : "You are already on the only plot with Pests.");
				return;
			}
			command = "plottp " + plot;
		}
		if (GATE.allow(GardenProfit.now())) mc.player.connection.sendCommand(command);
	}
}
