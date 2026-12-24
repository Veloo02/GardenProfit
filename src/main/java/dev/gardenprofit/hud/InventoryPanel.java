package dev.gardenprofit.hud;

import dev.gardenprofit.GardenProfit;
import dev.gardenprofit.config.Config;
import dev.gardenprofit.config.ConfigManager;
import dev.gardenprofit.core.parse.Patterns;
import dev.gardenprofit.core.text.Text;
import dev.gardenprofit.core.track.GardenTracker;
import dev.gardenprofit.core.track.PanelLines;
import dev.gardenprofit.mc.Simulation;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Panel im eigenen Inventar (Taste E), Design wie das Session-Panel aus BlazeUtils: darunter Knöpfe „Stop/Resume“
 * (Uhr und Zählen anhalten) und „Reset“ (zweimal klicken). Nur ein Klick auf den eigenen Knopf wird abgefangen,
 * alles andere geht unverändert ans Spiel – nichts wird gesendet.
 */
public final class InventoryPanel {
	private static final long CONFIRM_MS = 3_000;
	private static final int STOP = 0, RESET = 1;
	/** Breite des Inventar-Fensters (InventoryScreen.imageWidth); leftPos ist nicht öffentlich. */
	private static final int INVENTORY_WIDTH = 176;
	/** {x1, y1, x2, y2, Aktion} der zuletzt gezeichneten Knöpfe. */
	private static final List<int[]> BUTTONS = new CopyOnWriteArrayList<>();
	private static long confirmUntil;
	private static boolean errorLogged;

	private InventoryPanel() {
	}

	public static void register() {
		ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
			if (!(screen instanceof InventoryScreen)) return;
			ScreenEvents.afterExtract(screen).register((s, g, mx, my, delta) -> {
				BUTTONS.clear();
				try {
					if (!visible()) return;
					// gleiche Stelle wie im HUD (Nutzer 20.12.: Panel sprang beim Öffnen des Inventars)
					ProfitPanel.draw(g, mc.font, GardenProfit.config());
					buttons(g, mc.font);
					for (ProfitPanel.Row r : ProfitPanel.ROWS) {
						if (mx >= r.x1() && mx < r.x2() && my >= r.y1() && my < r.y2()) {
							tooltip(g, mc.font, PanelLines.tooltip(GardenProfit.tracker(), r.source(), Simulation.active(), TOP), mx, my, s.width, s.height);
							break;
						}
					}
				} catch (Exception e) {
					BUTTONS.clear();
					if (!errorLogged) {
						errorLogged = true;
						GardenProfit.LOG.warn("Fehler beim Panel im Inventar (weitere werden nicht geloggt)", e);
					}
				}
			});
			ScreenMouseEvents.allowMouseClick(screen).register((s, event) -> {
				for (int[] b : BUTTONS) {
					if (event.x() >= b[0] && event.x() < b[2] && event.y() >= b[1] && event.y() < b[3]) {
						click(b[4]);
						return false; // Klick gehört zum Knopf, nicht ans Inventar
					}
				}
				return true;
			});
		});
	}

	/** Fuel-Vergleich als eigenes Fenster links neben dem Composter-Menü (Nutzerwunsch 20.12.). */
	public static void registerComposter() {
		ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
			if (!(screen instanceof net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?>) || screen instanceof InventoryScreen) return;
			ScreenEvents.afterExtract(screen).register((s, g, mx, my, delta) -> {
				try {
					String title = Text.clean(s.getTitle().getString());
					boolean composter = Patterns.get("composterMenu").matcher(title).matches()
							|| GardenProfit.tracker().composterOpen();
					if (!composter) return;
					List<String> lines = new ArrayList<>();
					lines.add("§e§lCheapest Fuel §8(per 1k fuel)");
					lines.addAll(PanelLines.fuelLines(GardenProfit.tracker().valuer()));
					box(g, mc.font, lines, s.width, s.height);
				} catch (Exception e) {
					if (!errorLogged) {
						errorLogged = true;
						GardenProfit.LOG.warn("Fehler beim Fuel-Fenster (weitere werden nicht geloggt)", e);
					}
				}
			});
		});
	}

	/** Gewinn/Verlust links neben dem Visitor-Menü (Nutzerwunsch 24.12.). */
	public static void registerVisitor() {
		ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
			if (!(screen instanceof net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?>) || screen instanceof InventoryScreen) return;
			ScreenEvents.afterExtract(screen).register((s, g, mx, my, delta) -> {
				try {
					if (!GardenProfit.config().showVisitorOffer) return;
					GardenTracker t = GardenProfit.tracker();
					String title = Text.clean(s.getTitle().getString());
					t.openOffer(title, GardenProfit.now()).ifPresent(o ->
							box(g, mc.font, PanelLines.visitorOffer(title, o, t.valuer()), s.width, s.height));
				} catch (Exception e) {
					if (!errorLogged) {
						errorLogged = true;
						GardenProfit.LOG.warn("Fehler beim Visitor-Fenster (weitere werden nicht geloggt)", e);
					}
				}
			});
		});
	}

	/** Kasten im Panel-Stil links neben dem Menü (Kisten-Menü 176 breit, bis 222 hoch). */
	private static void box(GuiGraphicsExtractor g, Font font, List<String> lines, int sw, int sh) {
		int w = 0;
		for (String l : lines) w = Math.max(w, font.width(l));
		int lineH = font.lineHeight + 1, bw = w + 8, bh = lines.size() * lineH + 6;
		int left = (sw - INVENTORY_WIDTH) / 2 - 4;
		float s = bw > left ? Math.max(0.5f, left / (float) bw) : 1f;
		int x = Math.max(0, Math.round(left - bw * s)), y = Math.max(4, (sh - 222) / 2);
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		g.pose().scale(s, s);
		g.fill(0, 0, bw, bh, 0xF01E1E1E);
		g.fill(0, bh - 1, bw, bh, 0xFF55FF55);
		int ly = 3;
		for (int i = 0; i < lines.size(); i++) {
			g.text(font, lines.get(i), 4, ly, 0xFFFFFFFF, true);
			ly += lineH + (i == 0 ? 2 : 0);
		}
		g.pose().popMatrix();
	}

	/** Top-N-Posten im Hover. */
	private static final int TOP = 10;

	/** Eigener Tooltip (dunkler Kasten, BlazeUtils-Stil) neben der Maus; ragt nie ins Inventar, notfalls kleiner. */
	private static void tooltip(GuiGraphicsExtractor g, Font font, List<String> lines, int mx, int my, int sw, int sh) {
		int w = 0;
		for (String l : lines) w = Math.max(w, font.width(l));
		int lineH = font.lineHeight + 1, bw = w + 8, bh = lines.size() * lineH + 4;
		// das Spielermodell im Inventar würde über den Tooltip gezeichnet → neben dem Inventar bleiben (Seite der Maus)
		int invLeft = (sw - INVENTORY_WIDTH) / 2 - 2, invRight = (sw + INVENTORY_WIDTH) / 2 + 2;
		boolean right = mx >= sw / 2;
		int room = right ? sw - invRight : invLeft;
		float s = bw > room ? Math.max(0.5f, room / (float) bw) : 1f;
		int x = right ? Math.max(invRight, Math.min(mx + 12, Math.round(sw - bw * s)))
				: Math.max(0, Math.min(mx + 12, Math.round(invLeft - bw * s)));
		int y = Math.max(0, Math.min(my + 10, Math.round(sh - bh * s)));
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		g.pose().scale(s, s);
		g.fill(0, 0, bw, bh, 0xF01E1E1E);
		g.fill(0, bh - 1, bw, bh, 0xFF55FF55);
		int ly = 3;
		for (String l : lines) {
			g.text(font, l, 4, ly, 0xFFFFFFFF, true);
			ly += lineH;
		}
		g.pose().popMatrix();
	}

	private static boolean visible() {
		Config cfg = GardenProfit.config();
		if (cfg == null || Minecraft.getInstance().player == null) return false;
		return Simulation.active() || !cfg.onlyInGarden || GardenProfit.tracker().inGarden();
	}

	/** Dunkles Kästchen mit farbiger Unterkante (BlazeUtils-Stil), unter dem Panel bzw. darüber, wenn unten kein Platz ist. */
	private static void buttons(GuiGraphicsExtractor g, Font font) {
		boolean stopped = GardenProfit.tracker().stopped();
		boolean confirm = GardenProfit.now() < confirmUntil;
		String[] labels = {stopped ? "Resume" : "Stop", confirm ? "Click again!" : "Reset"};
		int[] colors = {stopped ? 0xFF55FF55 : 0xFFFFAA00, 0xFFFF5555};
		int[] r = ProfitPanel.bounds;
		int bx = r[0], by = r[3] + 4;
		if (by + 14 > Minecraft.getInstance().getWindow().getGuiScaledHeight()) by = r[1] - 16;
		for (int i = 0; i < labels.length; i++) {
			int bw = font.width(labels[i]) + 10;
			g.fill(bx, by, bx + bw, by + 12, 0xFF1E1E1E);
			g.fill(bx, by + 11, bx + bw, by + 12, colors[i]);
			g.text(font, labels[i], bx + 5, by + 2, colors[i], true);
			BUTTONS.add(new int[]{bx, by, bx + bw, by + 12, i});
			bx += bw + 4;
		}
	}

	private static void click(int action) {
		long now = GardenProfit.now();
		var t = GardenProfit.tracker();
		if (action == STOP) {
			t.setStopped(!t.stopped());
			ConfigManager.saveConfig(GardenProfit.config());
		} else if (action == RESET) {
			if (now < confirmUntil) {
				confirmUntil = 0;
				t.sessions().resetSession(now);
				GardenProfit.saveAll();
			} else confirmUntil = now + CONFIRM_MS;
		}
	}
}
