package dev.gardenprofit.gui;

import dev.gardenprofit.GardenProfit;
import dev.gardenprofit.core.track.PanelLines;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;

/** B3 als Menüseite: Aufschlüsselung Session/Total, Mausrad scrollt. */
public class BreakdownScreen extends Screen {
	private final Screen parent;
	private boolean total;
	private int scroll;

	public BreakdownScreen(Screen parent) {
		super(Component.literal("Breakdown"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		addRenderableWidget(Button.builder(Component.literal(total ? "Showing: Total" : "Showing: Session"), b -> {
			total = !total;
			scroll = 0;
			rebuildWidgets();
		}).bounds(width / 2 - 104, height - 26, 100, 18).build());
		addRenderableWidget(Button.builder(Component.literal("Back"), b -> onClose()).bounds(width / 2 + 4, height - 26, 100, 18).build());
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
		super.extractRenderState(g, mx, my, delta);
		List<String> lines = PanelLines.breakdown(GardenProfit.tracker(), total);
		int y = 12 - scroll * 10;
		for (String l : lines) {
			if (y >= 4 && y < height - 36) g.text(font, l, 20, y, 0xFFFFFFFF, true);
			y += 10;
		}
	}

	@Override
	public boolean mouseScrolled(double x, double y, double h, double v) {
		scroll = Math.max(0, scroll - (int) Math.signum(v) * 3);
		return true;
	}

	@Override
	public void onClose() {
		minecraft.gui.setScreen(parent);
	}
}
