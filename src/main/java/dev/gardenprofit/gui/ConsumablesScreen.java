package dev.gardenprofit.gui;

import dev.gardenprofit.GardenProfit;
import dev.gardenprofit.core.track.ConsumableWatcher.Tracked;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.Locale;

/** E11: beobachtete Consumables (Item-ID, Name für Kaufzeilen, optional Effektname der BUFF-Zeile), + / −. */
public class ConsumablesScreen extends Screen {
	private final Screen parent;
	private EditBox id, name, effect;

	public ConsumablesScreen(Screen parent) {
		super(Component.literal("Tracked consumables"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		List<Tracked> list = GardenProfit.config().consumables;
		int y = 30;
		for (Tracked t : list) {
			Tracked ref = t;
			addRenderableWidget(Button.builder(Component.literal("§c−"), b -> {
				GardenProfit.config().consumables.remove(ref);
				GardenProfit.settingsChanged();
				rebuildWidgets();
			}).bounds(width / 2 + 160, y - 4, 16, 16).build());
			y += 18;
		}
		int fy = height - 52;
		int w = 116;
		id = new EditBox(font, width / 2 - 182, fy, w, 16, Component.literal("Item ID"));
		id.setHint(Component.literal("Item ID (e.g. PEST_REPELLENT)"));
		id.setMaxLength(64);
		name = new EditBox(font, width / 2 - 62, fy, w, 16, Component.literal("Item name"));
		name.setHint(Component.literal("Item name (for prices)"));
		name.setMaxLength(80);
		effect = new EditBox(font, width / 2 + 58, fy, w, 16, Component.literal("Effect"));
		effect.setHint(Component.literal("Effect (optional)"));
		effect.setMaxLength(80);
		addRenderableWidget(id);
		addRenderableWidget(name);
		addRenderableWidget(effect);
		addRenderableWidget(Button.builder(Component.literal("§a+"), b -> {
			String i = id.getValue().strip().toUpperCase(Locale.ROOT);
			if (i.isEmpty()) return;
			GardenProfit.config().consumables.add(new Tracked(i, name.getValue().strip(), effect.getValue().strip()));
			GardenProfit.settingsChanged();
			rebuildWidgets();
		}).bounds(width / 2 + 178, fy, 16, 16).build());
		addRenderableWidget(Button.builder(Component.literal("Back"), b -> onClose()).bounds(width / 2 - 50, height - 26, 100, 18).build());
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
		super.extractRenderState(g, mx, my, delta);
		g.text(font, "§e§lTracked consumables §7(item leaves inventory, no menu open)", width / 2 - 182, 12, 0xFFFFFFFF, true);
		int y = 30;
		for (Tracked t : GardenProfit.config().consumables) {
			String l = "§f" + t.id + " §7" + (t.name == null ? "" : t.name) + (t.effect == null || t.effect.isBlank() ? "" : " §8· buff: " + t.effect);
			g.text(font, l, width / 2 - 182, y, 0xFFFFFFFF, true);
			y += 18;
		}
	}

	@Override
	public void onClose() {
		minecraft.gui.setScreen(parent);
	}
}
