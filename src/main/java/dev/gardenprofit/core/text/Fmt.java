package dev.gardenprofit.core.text;

import java.util.Locale;

/** Anzeigeformate (aus BlazeUtils, gekürzt): Kurzzahlen, Tausendertrenner, Dauer. */
public final class Fmt {
	private Fmt() {
	}

	/** 61_200_000 → „61.2M“, 4_800 → „4.8k“, 820 → „820“ (Hypixel-Stil). */
	public static String shortNumber(double v) {
		double a = Math.abs(v);
		String suffix;
		double n;
		if (a >= 1e9) {
			n = v / 1e9;
			suffix = "B";
		} else if (a >= 1e6) {
			n = v / 1e6;
			suffix = "M";
		} else if (a >= 1e3) {
			n = v / 1e3;
			suffix = "k";
		} else {
			return String.format(Locale.ROOT, "%.0f", v);
		}
		// eine Nachkommastelle mehr als früher (Nutzerwunsch 20.12.): 2.71M, 74.52k, 435.3k
		String num = Math.abs(n) >= 100 ? String.format(Locale.ROOT, "%.1f", n) : String.format(Locale.ROOT, "%.2f", n);
		if (num.contains(".")) num = num.replaceAll("0+$", "").replaceAll("\\.$", "");
		return num + suffix;
	}

	/** Ganze Zahl mit Kommas als Tausendertrenner (wie Hypixel/SkyHanni): 1234567 → „1,234,567“. */
	public static String grouped(long v) {
		return String.format(Locale.ROOT, "%,d", v);
	}

	/** Dauer: „45s“, „12m 05s“, „3h 05m“. */
	public static String duration(long ms) {
		long s = Math.max(0, ms) / 1000;
		if (s < 60) return s + "s";
		long m = s / 60;
		if (m < 60) return m + "m " + String.format(Locale.ROOT, "%02d", s % 60) + "s";
		return (m / 60) + "h " + String.format(Locale.ROOT, "%02d", m % 60) + "m";
	}
}
