package dev.gardenprofit.hud;

import dev.gardenprofit.GardenProfit;
import dev.gardenprofit.config.Config;
import dev.gardenprofit.core.track.PanelLines;
import dev.gardenprofit.core.track.Source;
import dev.gardenprofit.gui.HudEditorScreen;
import dev.gardenprofit.mc.Simulation;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/** T13: das eine HUD-Panel. Text mit Schatten, kein Hintergrund (wie das SkyHanni-Vorbild). */
public final class ProfitPanel {
	/** Zuletzt gezeichnete Fläche [x1, y1, x2, y2] (für den Editor). */
	public static int[] bounds = {0, 0, 0, 0};
	/** Zuletzt gezeichnete Quellenzeilen {x1, y1, x2, y2} mit ihrer Quelle (Hover im Inventar). */
	public static final List<Row> ROWS = new CopyOnWriteArrayList<>();

	public record Row(int x1, int y1, int x2, int y2, Source source) {
	}
	private static boolean errorLogged;

	private ProfitPanel() {
	}

	public static void render(GuiGraphicsExtractor g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		Config cfg = GardenProfit.config();
		if (cfg == null || mc.player == null || mc.gui.hud.isHidden()) return;
		boolean editor = mc.gui.screen() instanceof HudEditorScreen;
		if (editor) return; // der Editor zeichnet selbst
		// im eigenen Inventar zeichnet InventoryPanel (sonst scheint das Panel doppelt durch)
		if (mc.gui.screen() instanceof net.minecraft.client.gui.screens.inventory.InventoryScreen) return;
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

	/** Dünne Linie unter dem Titel (BlazeUtils Theme.HAIR). */
	private static final int HAIR = 0x24FFFFFF;
	private static final int MIN_W = 120, GAP = 10;

	/** Zeichnet das Panel an der eingestellten Position. */
	public static void draw(GuiGraphicsExtractor g, Font font, Config cfg) {
		draw(g, font, cfg, -1);
	}

	/** @param maxRight rechter Rand, den das Panel nicht überschreiten darf (Inventar), -1 = keiner */
	public static void draw(GuiGraphicsExtractor g, Font font, Config cfg, int maxRight) {
		boolean sim = Simulation.active();
		List<Source> src = new ArrayList<>();
		List<String> lines = PanelLines.build(GardenProfit.tracker(), sim, src);
		String title = lines.getFirst(), time = PanelLines.uptime(GardenProfit.tracker(), sim, GardenProfit.now());
		// Zeilen „Label: Wert“ → Label links, Wert rechtsbündig (wie BlazeUtils); Zeilen ohne „: “ ganz links
		int w = Math.max(MIN_W, font.width(title) + GAP + font.width(time));
		for (int i = 1; i < lines.size(); i++) {
			String[] lv = split(lines.get(i));
			w = Math.max(w, lv[1] == null ? font.width(lv[0]) : font.width(lv[0]) + GAP + font.width(lv[1]));
		}
		int lineH = font.lineHeight + 1;
		// Haarlinie über dem Summenblock („Profit Per Hour“ steht zuerst) wie unter dem Titel (Nutzerwunsch 20.12.)
		// und über den Timern (seit 0.2.43)
		int h = lineH + 4 + (lines.size() - 1) * lineH;
		for (int i = 1; i < lines.size(); i++) if (PanelLines.startsBlock(lines, i)) h += 4;
		Minecraft mc = Minecraft.getInstance();
		int sw = mc.getWindow().getGuiScaledWidth(), sh = mc.getWindow().getGuiScaledHeight();
		float s = cfg.hudScale;
		int x = Math.max(0, Math.min(Math.round(sw - w * s), cfg.hudX));
		int y = Math.max(0, Math.min(Math.round(sh - h * s), cfg.hudY));
		if (maxRight > 0 && x + w * s > maxRight) {
			// im Inventar links daneben schieben; reicht der Platz nicht, kleiner zeichnen
			if (w * s > maxRight) s = Math.max(0.5f, maxRight / (float) w);
			x = Math.max(0, Math.round(maxRight - w * s));
		}
		bounds = new int[]{x, y, x + Math.round(w * s), y + Math.round(h * s)};
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		g.pose().scale(s, s);
		g.text(font, title, 0, 0, 0xFFFFFFFF, true);
		g.text(font, time, w - font.width(time), 0, 0xFFFFFFFF, true);
		g.fill(0, lineH, w, lineH + 1, HAIR);
		int ly = lineH + 4;
		List<Row> rows = new ArrayList<>();
		for (int i = 1; i < lines.size(); i++) {
			if (PanelLines.startsBlock(lines, i)) {
				g.fill(0, ly + 1, w, ly + 2, HAIR);
				ly += 4;
			}
			if (src.get(i) != null)
				rows.add(new Row(x, Math.round(y + (ly - 1) * s), x + Math.round(w * s), Math.round(y + (ly + lineH - 1) * s), src.get(i)));
			String[] lv = split(lines.get(i));
			g.text(font, lv[0], 0, ly, 0xFFFFFFFF, true);
			if (lv[1] != null) g.text(font, lv[1], w - font.width(lv[1]), ly, 0xFFFFFFFF, true);
			ly += lineH;
		}
		g.pose().popMatrix();
		ROWS.clear();
		ROWS.addAll(rows);
	}

	/** „§7Farming: §6 24k“ → {„§7Farming“, „§6 24k“}; ohne „: “ → {Zeile, null}. */
	static String[] split(String line) {
		int i = line.indexOf(": ");
		if (i < 0) return new String[]{line, null};
		String label = line.substring(0, i), value = line.substring(i + 2);
		// Farbe des Labels für den Wert nicht übernehmen: Wert bringt eigene Codes mit
		return new String[]{label, value.strip()};
	}
}
