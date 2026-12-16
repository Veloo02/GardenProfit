package dev.gardenprofit.core.text;

import java.util.Locale;
import java.util.OptionalDouble;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Zahlen im Hypixel-Stil lesen: {@code 61.2M}, {@code 4.8k}, {@code 1,234}, {@code 2.5B}. */
public final class Numbers {
	private static final Pattern SHORT = Pattern.compile("^([0-9][0-9,]*(?:\\.[0-9]+)?)\\s*([kKmMbB]?)$");

	private Numbers() {
	}

	/** Liest eine Kurzzahl. Kommas sind Tausendertrenner (englisches Format wie bei Hypixel). */
	public static OptionalDouble parseShort(String text) {
		if (text == null) return OptionalDouble.empty();
		Matcher m = SHORT.matcher(text.strip());
		if (!m.matches()) return OptionalDouble.empty();
		double base;
		try {
			base = Double.parseDouble(m.group(1).replace(",", ""));
		} catch (NumberFormatException e) {
			return OptionalDouble.empty();
		}
		double factor = switch (m.group(2).toLowerCase(Locale.ROOT)) {
			case "k" -> 1_000d;
			case "m" -> 1_000_000d;
			case "b" -> 1_000_000_000d;
			default -> 1d;
		};
		return OptionalDouble.of(base * factor);
	}

	/** Wie {@link #parseShort(String)}, aber als long (gerundet) oder {@code fallback}. */
	public static long parseShortLong(String text, long fallback) {
		OptionalDouble d = parseShort(text);
		return d.isPresent() ? Math.round(d.getAsDouble()) : fallback;
	}

	/** Römische Zahl I–X → 1–10, sonst -1. */
	public static int roman(String text) {
		if (text == null) return -1;
		return switch (text.strip().toUpperCase(Locale.ROOT)) {
			case "I" -> 1;
			case "II" -> 2;
			case "III" -> 3;
			case "IV" -> 4;
			case "V" -> 5;
			case "VI" -> 6;
			case "VII" -> 7;
			case "VIII" -> 8;
			case "IX" -> 9;
			case "X" -> 10;
			default -> {
				try {
					yield Integer.parseInt(text.strip());
				} catch (NumberFormatException e) {
					yield -1;
				}
			}
		};
	}
}
