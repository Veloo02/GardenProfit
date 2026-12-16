package dev.gardenprofit.core.parse;

import java.util.Optional;
import java.util.regex.Matcher;

/**
 * G8 Crop Fever: Drops „RARE DROP! You dropped 48x Enchanted Melon Slice!“ zählen nur zwischen Start und Ende.
 * Fehlt die Endzeile, endet das Fieber 90 s nach dem Start von selbst (dauert laut Startzeile 60 s).
 */
public final class CropFever {
	public static final long MAX_MS = 90_000;
	private long startedAt = Long.MIN_VALUE;

	/** @return Drop, falls die Zeile ein Fieber-Drop während des Fiebers ist; Start/Ende werden intern gemerkt. */
	public Optional<ItemAmount> onChat(String clean, long now) {
		if (Patterns.get("feverStart").matcher(clean).matches()) {
			startedAt = now;
			return Optional.empty();
		}
		if (Patterns.get("feverEnd").matcher(clean).matches()) {
			startedAt = Long.MIN_VALUE;
			return Optional.empty();
		}
		if (!active(now)) return Optional.empty();
		Matcher m = Patterns.get("feverDrop").matcher(clean);
		if (!m.matches()) return Optional.empty();
		long amount = Patterns.number(m.group("amount"));
		return amount > 0 ? Optional.of(new ItemAmount(m.group("item").strip(), amount)) : Optional.empty();
	}

	public boolean active(long now) {
		return startedAt != Long.MIN_VALUE && now - startedAt <= MAX_MS;
	}

	public void reset() {
		startedAt = Long.MIN_VALUE;
	}
}
