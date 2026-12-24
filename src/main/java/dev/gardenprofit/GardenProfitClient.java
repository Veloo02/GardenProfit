package dev.gardenprofit;

import com.mojang.blaze3d.platform.InputConstants;
import dev.gardenprofit.command.GardenProfitCommand;
import dev.gardenprofit.core.track.GardenTracker;
import dev.gardenprofit.gui.SettingsScreen;
import dev.gardenprofit.hud.InventoryPanel;
import dev.gardenprofit.hud.ProfitPanel;
import dev.gardenprofit.mc.ChatHook;
import dev.gardenprofit.mc.GameReader;
import dev.gardenprofit.mc.Hotkeys;
import dev.gardenprofit.mc.Keys;
import dev.gardenprofit.mc.Simulation;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.resources.Identifier;

import java.util.HashSet;
import java.util.Set;

/** Einstiegspunkt: Events, HUD, Taste (Standard: keine) und Befehle registrieren. Alles im Client-Thread. */
public class GardenProfitClient implements ClientModInitializer {
	private static Screen pendingScreen;
	private static KeyMapping menuKey;
	private static final Set<String> GUARD_LOGGED = new HashSet<>();

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(GardenProfit.MOD_ID, path);
	}

	/** Bildschirm im nächsten Tick öffnen (sonst schließt der Chat ihn sofort wieder). */
	public static void open(Screen screen) {
		pendingScreen = screen;
	}

	@Override
	public void onInitializeClient() {
		GardenProfit.init();
		KeyMapping.Category category = KeyMapping.Category.register(id("main"));
		menuKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
				"key.gardenprofit.menu", Keys.keyboard(), InputConstants.UNKNOWN.getValue(), category));
		Hotkeys.register(category);
		HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, id("hud"), ProfitPanel::render);
		ChatHook.register();
		InventoryPanel.register();
		InventoryPanel.registerComposter();
		InventoryPanel.registerVisitor();
		ClientTickEvents.END_CLIENT_TICK.register(GardenProfitClient::onTick);
		ClientCommandRegistrationCallback.EVENT.register((dispatcher, ctx) -> GardenProfitCommand.register(dispatcher));
		ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> client.execute(() -> guard("Join", GardenProfitClient::worldChanged)));
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(() -> {
			guard("Leave", () -> {
				Simulation.stop();
				worldChanged();
			});
			guard("Save", GardenProfit::saveAll);
		}));
		ClientLifecycleEvents.CLIENT_STOPPING.register(client -> GardenProfit.saveAll());
		GardenProfit.LOG.info("GardenProfit geladen ({})", modVersion());
	}

	private static void worldChanged() {
		GardenProfit.tracker().onWorldChange();
		GameReader.reset();
	}

	private static void onTick(Minecraft mc) {
		if (pendingScreen != null) {
			Screen s = pendingScreen;
			pendingScreen = null;
			mc.gui.setScreen(s);
		}
		while (menuKey.consumeClick()) open(new SettingsScreen());
		if (mc.player == null || mc.level == null) return;
		long now = GardenProfit.now();
		guard("Simulation", Simulation::tick);
		if (!Simulation.active()) guard("Reader", () -> GameReader.tick(mc));
		guard("Hotkeys", () -> Hotkeys.tick(mc));
		guard("Finnegan", () -> {
			GardenTracker t = GardenProfit.tracker();
			t.finnegan().update(GardenProfit.ELECTION.current());
			String notice = t.inGarden() && !Simulation.active() ? t.finnegan().notice() : null;
			if (notice != null) Messages.info(notice);
		});
		guard("Tracker", () -> {
			if (GardenProfit.tracker().tick(now)) Messages.info("New session started (you were away from the Garden).");
		});
		guard("Save", () -> GardenProfit.maybeSave(now));
	}

	/** Ein fehlerhafter Teil darf nie das Spiel abstürzen lassen: Fehler einmal je Teil loggen, weiter. */
	private static void guard(String part, Runnable r) {
		try {
			r.run();
		} catch (Exception e) {
			if (GUARD_LOGGED.add(part)) GardenProfit.LOG.warn("Fehler in {} (weitere werden nicht geloggt)", part, e);
		}
	}

	public static String modVersion() {
		return net.fabricmc.loader.api.FabricLoader.getInstance().getModContainer(GardenProfit.MOD_ID)
				.map(c -> c.getMetadata().getVersion().getFriendlyString()).orElse("?");
	}
}
