package dev.gardenprofit.gui;

import dev.gardenprofit.GardenProfit;
import dev.gardenprofit.config.Config;
import dev.gardenprofit.hud.ProfitPanel;
import dev.gardenprofit.mc.Keys;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.Locale;

/** HUD-Editor (aus BlazeUtils, auf ein Element gekürzt): ziehen, Mausrad = Größe, Rechtsklick = zurücksetzen, Pfeiltasten = 1 px. */
public class HudEditorScreen extends Screen {
	private final Screen parent;
	private boolean dragging;
	private int grabX, grabY;

	public HudEditorScreen(Screen parent) {
		super(Component.literal("Edit position"));
		this.parent = parent;
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		g.fill(0, 0, width, height, 0x40000000);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
		super.extractRenderState(g, mx, my, delta);
		var font = Minecraft.getInstance().font;
		ProfitPanel.draw(g, font, GardenProfit.config());
		int[] b = ProfitPanel.bounds;
		int col = dragging || inside(mx, my) ? 0xFFFACC15 : 0x88FFFFFF;
		g.fill(b[0] - 2, b[1] - 2, b[2] + 2, b[1] - 1, col);
		g.fill(b[0] - 2, b[3] + 1, b[2] + 2, b[3] + 2, col);
		g.fill(b[0] - 2, b[1] - 1, b[0] - 1, b[3] + 1, col);
		g.fill(b[2] + 1, b[1] - 1, b[2] + 2, b[3] + 1, col);
		String help = "Drag · scroll = size (" + String.format(Locale.ROOT, "%.2f", GardenProfit.config().hudScale)
				+ "x) · right-click = default · arrows = 1 px · ESC";
		g.text(font, help, (width - font.width(help)) / 2, height - 30, 0xFFE5E5E5, true);
	}

	private boolean inside(double mx, double my) {
		int[] b = ProfitPanel.bounds;
		return mx >= b[0] && mx < b[2] && my >= b[1] && my < b[3];
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (!inside(event.x(), event.y())) return super.mouseClicked(event, doubleClick);
		Config cfg = GardenProfit.config();
		if (event.button() == Keys.MOUSE_RIGHT) {
			Config def = new Config();
			cfg.hudX = def.hudX;
			cfg.hudY = def.hudY;
			cfg.hudScale = def.hudScale;
			return true;
		}
		dragging = true;
		grabX = (int) event.x() - ProfitPanel.bounds[0];
		grabY = (int) event.y() - ProfitPanel.bounds[1];
		return true;
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		if (!dragging) return super.mouseDragged(event, dx, dy);
		Config cfg = GardenProfit.config();
		cfg.hudX = Math.max(0, ((int) event.x() - grabX) / 2 * 2);
		cfg.hudY = Math.max(0, ((int) event.y() - grabY) / 2 * 2);
		return true;
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		dragging = false;
		return super.mouseReleased(event);
	}

	@Override
	public boolean mouseScrolled(double x, double y, double h, double v) {
		Config cfg = GardenProfit.config();
		cfg.hudScale = Math.max(0.5f, Math.min(3f, cfg.hudScale + (v > 0 ? 0.1f : -0.1f)));
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		int key = event.key();
		Config cfg = GardenProfit.config();
		int ddx = key == Keys.RIGHT ? 1 : key == Keys.LEFT ? -1 : 0;
		int ddy = key == Keys.DOWN ? 1 : key == Keys.UP ? -1 : 0;
		if (ddx != 0 || ddy != 0) {
			cfg.hudX = Math.max(0, cfg.hudX + ddx);
			cfg.hudY = Math.max(0, cfg.hudY + ddy);
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public void onClose() {
		GardenProfit.settingsChanged();
		Minecraft.getInstance().gui.setScreen(parent);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
