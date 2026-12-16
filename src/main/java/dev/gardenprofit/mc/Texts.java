package dev.gardenprofit.mc;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/** Component → Text mit §-Codes (für Dumps) und Hover-Texte einsammeln. Nur lesen. */
public final class Texts {
	private Texts() {
	}

	public static String legacy(Component c) {
		if (c == null) return "";
		StringBuilder b = new StringBuilder();
		c.visit((style, text) -> {
			if (!text.isEmpty()) b.append(codes(style)).append(text);
			return Optional.empty();
		}, Style.EMPTY);
		return b.toString();
	}

	private static String codes(Style s) {
		StringBuilder b = new StringBuilder();
		TextColor color = s.getColor();
		if (color != null) {
			String name = color.serialize();
			if (name.startsWith("#")) b.append("§#").append(name.substring(1));
			else {
				try {
					b.append(ChatFormatting.valueOf(name.toUpperCase(Locale.ROOT)));
				} catch (IllegalArgumentException e) {
					b.append("§r");
				}
			}
		} else b.append("§r");
		if (s.isBold()) b.append(ChatFormatting.BOLD);
		if (s.isItalic()) b.append(ChatFormatting.ITALIC);
		if (s.isUnderlined()) b.append(ChatFormatting.UNDERLINE);
		if (s.isStrikethrough()) b.append(ChatFormatting.STRIKETHROUGH);
		if (s.isObfuscated()) b.append(ChatFormatting.OBFUSCATED);
		return b.toString();
	}

	/** Alle Hover-Texte (ShowText) der Nachricht und ihrer Teile, mit §-Codes. */
	public static List<String> hovers(Component c) {
		List<String> out = new ArrayList<>();
		collect(c, out, 0);
		return out;
	}

	private static void collect(Component c, List<String> out, int depth) {
		if (c == null || depth > 8) return;
		HoverEvent h = c.getStyle().getHoverEvent();
		if (h instanceof HoverEvent.ShowText st) {
			String s = legacy(st.value());
			if (!out.contains(s)) out.add(s);
		}
		for (Component sib : c.getSiblings()) collect(sib, out, depth + 1);
	}
}
