package dev.gardenprofit.hud;

import dev.gardenprofit.GardenProfit;
import dev.gardenprofit.config.Config;
import dev.gardenprofit.core.track.PanelLines;
import dev.gardenprofit.gui.HudEditorScreen;
import dev.gardenprofit.mc.Simulation;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.util.List;

/** T13: das eine HUD-Panel. Text mit Schatten, kein Hintergrund (wie das SkyHanni-Vorbild). */
public final class ProfitPanel {
	/** Zuletzt gezeichnete Fläche [x1, y1, x2, y2] (für den Editor). */
	public static int[] bounds = {0, 0, 0, 0};
	private static boolean errorLogged;

	private ProfitPanel() {
	}

	public static void render(GuiGraphicsExtractor g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		Config cfg = GardenProfit.config();
		if (cfg == null || mc.player == null || mc.gui.hud.isHidden()) return;
		boolean editor = mc.gui.screen() instanceof HudEditorScreen;
		if (editor) return; // der Editor zeichnet selbst
		if (!Simulation.active() && cfg.onlyInGarden && !GardenProfit.tracker().inGarden()) return;
		try {
			draw(g, mc.font, cfg);
		} catch (Exception e) {
			if (!errorLogged) {
				errorLogged = true;
				GardenProfit.LOG.warn("HUD-Fehler (weitere werden nicht geloggt)", e);
			}
		}
	}

	/** Zeichnet das Panel an der eingestellten Position. */
	public static void draw(GuiGraphicsExtractor g, Font font, Config cfg) {
		List<String> lines = PanelLines.build(GardenProfit.tracker(), Simulation.active());
		int w = 0;
		for (String l : lines) w = Math.max(w, font.width(l));
		int lineH = font.lineHeight + 1;
		int h = lines.size() * lineH;
		Minecraft mc = Minecraft.getInstance();
		int sw = mc.getWindow().getGuiScaledWidth(), sh = mc.getWindow().getGuiScaledHeight();
		float s = cfg.hudScale;
		int x = Math.max(0, Math.min(Math.round(sw - w * s), cfg.hudX));
		int y = Math.max(0, Math.min(Math.round(sh - h * s), cfg.hudY));
		bounds = new int[]{x, y, x + Math.round(w * s), y + Math.round(h * s)};
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		g.pose().scale(s, s);
		int ly = 0;
		for (String l : lines) {
			g.text(font, l, 0, ly, 0xFFFFFFFF, true);
			ly += lineH;
		}
		g.pose().popMatrix();
	}
}
