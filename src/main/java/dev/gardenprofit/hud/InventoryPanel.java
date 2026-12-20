package dev.gardenprofit.hud;

import dev.gardenprofit.GardenProfit;
import dev.gardenprofit.config.Config;
import dev.gardenprofit.mc.Simulation;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;

/**
 * Panel im eigenen Inventar (Taste E) wie bei SkyHanni: Panel wird über dem Inventar gezeichnet, darunter ein Knopf
 * „Reset Session“ (zweimal klicken). Nur eigenes Klicken auf eigenen Knopf – nichts wird ans Spiel/den Server gesendet.
 */
public final class InventoryPanel {
	private static final long CONFIRM_MS = 3_000;
	private static long confirmUntil;
	private static boolean errorLogged;

	private InventoryPanel() {
	}

	public static void register() {
		ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
			if (!(screen instanceof InventoryScreen)) return;
			Button reset = Button.builder(Component.literal("Reset Session"), InventoryPanel::click).bounds(0, 0, 80, 14).build();
			reset.visible = false;
			Screens.getWidgets(screen).add(reset);
			ScreenEvents.afterExtract(screen).register((s, g, mx, my, delta) -> {
				try {
					boolean show = visible();
					reset.visible = show;
					if (!show) return;
					ProfitPanel.draw(g, mc.font, GardenProfit.config());
					int[] r = ProfitPanel.bounds;
					reset.setPosition(r[0], r[3] + 3);
					long now = GardenProfit.now();
					reset.setMessage(Component.literal(now < confirmUntil ? "§cClick again!" : "Reset Session"));
				} catch (Exception e) {
					if (!errorLogged) {
						errorLogged = true;
						GardenProfit.LOG.warn("Fehler beim Panel im Inventar (weitere werden nicht geloggt)", e);
					}
				}
			});
		});
	}

	private static boolean visible() {
		Config cfg = GardenProfit.config();
		Minecraft mc = Minecraft.getInstance();
		if (cfg == null || mc.player == null) return false;
		return Simulation.active() || !cfg.onlyInGarden || GardenProfit.tracker().inGarden();
	}

	private static void click(Button b) {
		long now = GardenProfit.now();
		if (now < confirmUntil) {
			confirmUntil = 0;
			GardenProfit.tracker().sessions().resetSession(now);
			GardenProfit.saveAll();
		} else confirmUntil = now + CONFIRM_MS;
	}
}
