package dev.gardenprofit;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/** Eigene Chatzeilen – nur lokal angezeigt, nie an den Server gesendet. */
public final class Messages {
	private Messages() {
	}

	public static MutableComponent prefix() {
		return Component.literal("[GP] ").withStyle(ChatFormatting.GREEN);
	}

	public static void info(String text) {
		send(prefix().append(Component.literal(text).withStyle(ChatFormatting.GRAY)));
	}

	/** Zeile mit §-Codes (wird von Minecraft beim Zeichnen ausgewertet). */
	public static void raw(String legacy) {
		send(Component.literal(legacy));
	}

	public static void send(Component c) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player != null) mc.player.sendSystemMessage(c);
	}
}
