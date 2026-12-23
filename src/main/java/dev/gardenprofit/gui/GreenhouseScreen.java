package dev.gardenprofit.gui;

import dev.gardenprofit.GardenProfit;
import dev.gardenprofit.config.Config;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** /gp greenhouse: Anzahl Greenhouse-Plots (1–3) und ihre Namen wie in der Sidebar (Nutzerwunsch 20.12.). */
public class GreenhouseScreen extends Screen {
	private final Screen parent;

	public GreenhouseScreen(Screen parent) {
		super(Component.literal("Greenhouse plots"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		Config c = GardenProfit.config();
		while (c.greenhousePlots.size() < 3) c.greenhousePlots.add("");
		int x = width / 2 - 100, y = 40;
		addRenderableWidget(Button.builder(Component.literal("Greenhouse plots: " + c.greenhousePlotCount), b -> {
			c.greenhousePlotCount = c.greenhousePlotCount % 3 + 1;
			GardenProfit.settingsChanged();
			rebuildWidgets();
		}).bounds(x, y, 200, 20).build());
		y += 30;
		for (int i = 0; i < c.greenhousePlotCount; i++) {
			int idx = i;
			EditBox box = new EditBox(font, x, y, 200, 18, Component.literal("Plot " + (i + 1)));
			box.setHint(Component.literal("Plot name, e.g. 4"));
			box.setMaxLength(32);
			box.setValue(c.greenhousePlots.get(i) == null ? "" : c.greenhousePlots.get(i));
			box.setResponder(v -> {
				c.greenhousePlots.set(idx, v.strip());
				GardenProfit.settingsChanged();
			});
			addRenderableWidget(box);
			y += 24;
		}
		String plot = GardenProfit.tracker().plot();
		Button add = Button.builder(Component.literal("Add current plot"), b -> {
			if (c.learnGreenhousePlot(GardenProfit.tracker().plot())) GardenProfit.settingsChanged();
			rebuildWidgets();
		}).bounds(x, y + 20, 200, 20).build();
		add.active = plot != null && !c.greenhousePlot(plot) && c.activeGreenhousePlots().size() < 3;
		addRenderableWidget(add);
		addRenderableWidget(Button.builder(Component.literal("Back"), b -> onClose()).bounds(width / 2 - 50, height - 26, 100, 18).build());
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
		super.extractRenderState(g, mx, my, delta);
		int x = width / 2 - 100;
		g.text(font, "§e§lGreenhouse plots", x, 14, 0xFFFFFFFF, true);
		g.text(font, "§7Everything you get in these plots counts as Greenhouse.", x, 26, 0xFFFFFFFF, true);
		g.text(font, "§8Auto: open Configure Plots at the Desk once.", x, height - 40, 0xFFFFFFFF, true);
		int y = 70 + GardenProfit.config().greenhousePlotCount * 24 + 6;
		String plot = GardenProfit.tracker().plot();
		g.text(font, "§7Current plot: " + (plot == null ? "§8none" : "§f" + plot
				+ (GardenProfit.tracker().inGreenhouse() ? " §a(Greenhouse)" : "")), x, y, 0xFFFFFFFF, true);
	}

	@Override
	public void onClose() {
		minecraft.gui.setScreen(parent);
	}
}
