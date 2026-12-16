package dev.gardenprofit.mc;

import dev.gardenprofit.GardenProfit;
import dev.gardenprofit.GardenProfitClient;
import dev.gardenprofit.core.text.Text;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.network.chat.Component;

/**
 * Liest jede System-Chatzeile mit (vor anderen Mods, damit ausgeblendete Zeilen trotzdem ankommen).
 * GardenProfit blendet NIE etwas aus: gibt immer true zurück. Keine Pakete werden verändert oder gesendet.
 */
public final class ChatHook {
	private static boolean errorLogged;

	private ChatHook() {
	}

	public static void register() {
		var early = GardenProfitClient.id("read_first");
		ClientReceiveMessageEvents.ALLOW_GAME.addPhaseOrdering(early, net.fabricmc.fabric.api.event.Event.DEFAULT_PHASE);
		ClientReceiveMessageEvents.ALLOW_GAME.register(early, ChatHook::onGameMessage);
	}

	private static boolean onGameMessage(Component message, boolean overlay) {
		if (overlay) return true;
		try {
			DumpWriter.rememberChat(message);
			if (Simulation.active()) return true; // während der Simulation nur simulierte Zeilen
			GardenProfit.tracker().onChat(Text.clean(message.getString()), GardenProfit.now());
		} catch (Exception e) {
			if (!errorLogged) {
				errorLogged = true;
				GardenProfit.LOG.warn("Fehler im Chat-Hook (weitere werden nicht geloggt)", e);
			}
		}
		return true;
	}
}
