package dev.gardenprofit.core.parse;

import dev.gardenprofit.core.price.ItemIds;
import dev.gardenprofit.core.text.Text;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;

/**
 * G12: Sack-Meldung. Die Chatzeile beginnt mit {@code [Sacks]}; die Einzelzeilen stehen im Hover-Text
 * („Added items:“ / „Removed items:“, darunter „ +11 Enchanted Potato (Agronomy Sack)“). Hypixel fasst die letzten 30 s zusammen.
 */
public final class SackChangeParser {
	private SackChangeParser() {
	}

	/** Eine Zeile: Item (Anzeigename), Änderung (+/-), Sack-Name. */
	public record Change(String item, long delta, String sack) {
	}

	public static boolean isSackMessage(String clean) {
		return clean != null && Patterns.get("sackMessage").matcher(clean).matches();
	}

	/** @param hovers Hover-Texte der Nachricht (mit oder ohne §-Codes, mehrzeilig) */
	public static List<Change> parse(List<String> hovers) {
		List<Change> out = new ArrayList<>();
		for (String h : hovers) {
			for (String raw : h.split("\n")) {
				Matcher m = Patterns.get("sackLine").matcher(Text.clean(raw).strip());
				if (!m.matches()) continue;
				String a = m.group("amount");
				long n = Patterns.number(a.substring(1));
				if (n <= 0) continue;
				out.add(new Change(ItemIds.canonical(m.group("item")), a.startsWith("-") ? -n : n, m.group("sack").strip()));
			}
		}
		return out;
	}

	/** Zählt dieser Sack (Muster {@code trackedSack})? Mehrere Sacks „A, B“: einer reicht. */
	public static boolean tracked(String sack) {
		return any(sack, "trackedSack");
	}

	/** Agronomy Sack (auch „Enchanted Agronomy Sack“) → Farming. */
	public static boolean farming(String sack) {
		return any(sack, "farmingSack");
	}

	/** Mutations Sack → Greenhouse (eigene Zeile, Nutzerwunsch 20.12.). */
	public static boolean greenhouse(String sack) {
		return any(sack, "greenhouseSack");
	}

	private static boolean any(String sack, String pattern) {
		if (sack == null) return false;
		for (String part : sack.split(",")) if (Patterns.get(pattern).matcher(part.strip()).matches()) return true;
		return false;
	}

	/** „(Last 28s.)“ am Ende der Chatzeile → 28 000 ms; sonst 30 s. */
	public static long windowMs(String clean) {
		var m = clean == null ? null : Patterns.get("sackWindow").matcher(clean);
		return m != null && m.matches() ? Long.parseLong(m.group("s")) * 1000 : 30_000;
	}
}
