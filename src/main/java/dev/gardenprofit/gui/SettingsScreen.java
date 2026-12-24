package dev.gardenprofit.gui;

import dev.gardenprofit.GardenProfit;
import dev.gardenprofit.GardenProfitClient;
import dev.gardenprofit.config.Config;
import dev.gardenprofit.core.price.BrassMode;
import dev.gardenprofit.core.track.Source;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.function.Consumer;

/** Die eine Einstellungsseite (FEATURES.md E1–E12). Bewusst klein: Knöpfe, keine Untermenüs außer Consumables/Breakdown. */
public class SettingsScreen extends Screen {
	private static final int[] AFK = {30, 60, 120, 300};
	private static final int[] NEW_SESSION = {0, 15, 30, 60, 120};
	private static final Source[] SOURCES = {Source.FARMING, Source.BOUNTIFUL, Source.PESTS, Source.VISITORS, Source.CONTESTS,
			Source.FINNEGAN, Source.GREENHOUSE, Source.COMPOSTER};

	private int confirmTotal;
	private EditBox brassBox;

	public SettingsScreen() {
		super(Component.literal("GardenProfit"));
	}

	private static String onOff(boolean b) {
		return b ? "§aON" : "§cOFF";
	}

	private int bh = 18;

	private void button(int x, int y, int w, String label, Consumer<Config> change) {
		addRenderableWidget(Button.builder(Component.literal(label), b -> {
			change.accept(GardenProfit.config());
			GardenProfit.settingsChanged();
			rebuildWidgets();
		}).bounds(x, y, w, bh).build());
	}

	private void action(int x, int y, int w, String label, Button.OnPress press) {
		addRenderableWidget(Button.builder(Component.literal(label), press).bounds(x, y, w, 18).build());
	}

	@Override
	protected void init() {
		Config c = GardenProfit.config();
		int w = Math.min(170, (width - 24) / 2), gap = 8;
		int left = width / 2 - w - gap / 2, right = width / 2 + gap / 2;
		int top = 24, bottom = height - 2 * 22 - 6;
		int row = Math.max(14, Math.min(22, (bottom - top) / (c.brassMode == BrassMode.CUSTOM ? 11 : 10))); // rechts: Quellen, 2 Anzeigen, Brass-Feld
		bh = row - 2;
		int y = top;
		button(left, y, w, "Tracker: " + onOff(c.enabled), k -> k.enabled = !k.enabled);
		button(left, y += row, w, "Price source: §e" + c.priceSource.label, k -> k.priceSource = k.priceSource.next());
		button(left, y += row, w, "Deduct costs: " + onOff(c.deductCosts), k -> k.deductCosts = !k.deductCosts);
		button(left, y += row, w, "Brass value: §e" + c.brassMode.label, k -> k.brassMode = k.brassMode.next());
		button(left, y += row, w, "Count medals: " + onOff(c.countMedals), k -> k.countMedals = !k.countMedals);
		button(left, y += row, w, "Spray items: " + (c.ignoreSprayItems ? "§cIgnored" : "§aCounted"), k -> k.ignoreSprayItems = !k.ignoreSprayItems);
		button(left, y += row, w, "AFK pause after: §e" + c.afkSeconds + "s", k -> k.afkSeconds = next(AFK, k.afkSeconds));
		button(left, y += row, w, "New session after: §e" + (c.newSessionMinutes == 0 ? "never" : c.newSessionMinutes + " min"),
				k -> k.newSessionMinutes = next(NEW_SESSION, k.newSessionMinutes));
		button(left, y += row, w, "Show rows for: §e" + (c.rowsShowTotal ? "Total" : "Session"), k -> k.rowsShowTotal = !k.rowsShowTotal);
		button(left, y += row, w, "Only in Garden: " + onOff(c.onlyInGarden), k -> k.onlyInGarden = !k.onlyInGarden);

		int ry = top;
		for (Source s : SOURCES) {
			boolean on = c.sources.getOrDefault(s, true);
			button(right, ry, w, s.label + ": " + onOff(on), k -> k.sources.put(s, !k.sources.getOrDefault(s, true)));
			ry += row;
		}
		button(right, ry, w, "Pest/Spray timers: " + onOff(c.showTimers), k -> k.showTimers = !k.showTimers);
		button(right, ry += row, w, "Visitor offer value: " + onOff(c.showVisitorOffer), k -> k.showVisitorOffer = !k.showVisitorOffer);
		ry += row;
		if (c.brassMode == BrassMode.CUSTOM) {
			brassBox = new EditBox(font, right, ry + 1, w, bh - 2, Component.literal("Coins per Brass"));
			brassBox.setHint(Component.literal("Coins per Brass"));
			brassBox.setValue(c.brassCustom > 0 ? trim(c.brassCustom) : "");
			brassBox.setResponder(v -> {
				try {
					GardenProfit.config().brassCustom = v.isBlank() ? 0 : Double.parseDouble(v.replace(",", "."));
					GardenProfit.settingsChanged();
				} catch (NumberFormatException ignored) {
				}
			});
			addRenderableWidget(brassBox);
		} else brassBox = null;

		int full = 2 * w + gap, bw = (full - 2 * 4) / 3;
		int ay = height - 2 * 22 - 2;
		action(left, ay, bw, "Edit position", b -> minecraft.gui.setScreen(new HudEditorScreen(this)));
		action(left + bw + 4, ay, bw, "Breakdown", b -> minecraft.gui.setScreen(new BreakdownScreen(this)));
		action(left + 2 * (bw + 4), ay, bw, "Consumables", b -> minecraft.gui.setScreen(new ConsumablesScreen(this)));
		ay += 22;
		action(left, ay, bw, "Reset session", b -> {
			GardenProfit.tracker().sessions().resetSession(GardenProfit.now());
			GardenProfit.saveAll();
			b.setMessage(Component.literal("§aSession reset"));
		});
		action(left + bw + 4, ay, bw, confirmTotal > 0 ? "§cClick again!" : "Reset total", b -> {
			if (confirmTotal > 0) {
				GardenProfit.tracker().sessions().resetTotal(GardenProfit.now());
				GardenProfit.saveAll();
				confirmTotal = 0;
			} else confirmTotal = 1;
			rebuildWidgets();
		});
		action(left + 2 * (bw + 4), ay, bw, "Done", b -> onClose());
	}

	private static String trim(double d) {
		return d == Math.rint(d) ? Long.toString((long) d) : Double.toString(d);
	}

	private static int next(int[] values, int cur) {
		for (int v : values) if (v > cur) return v;
		return values[0];
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
		super.extractRenderState(g, mx, my, delta);
		String title = "§e§lGardenProfit §7" + GardenProfitClient.modVersion() + "  §7Prices: "
				+ (GardenProfit.PRICES.known() > 0 ? "§a" + GardenProfit.PRICES.known() + " items" : "§cnone yet")
				+ (GardenProfit.PRICES.lastError().isEmpty() ? "" : " §8(" + GardenProfit.PRICES.lastError() + ")");
		g.text(font, title, (width - font.width(title)) / 2, 8, 0xFFFFFFFF, true);
	}

	@Override
	public void onClose() {
		GardenProfit.settingsChanged();
		Minecraft.getInstance().gui.setScreen(null);
	}
}
