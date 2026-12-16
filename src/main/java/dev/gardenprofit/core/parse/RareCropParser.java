package dev.gardenprofit.core.parse;

import java.util.Optional;
import java.util.regex.Matcher;

/** G7: „RARE CROP! Cropie (+97)“, „VERY RARE CROP! Burrowing Spores“, „… (automatically donated)“ (= Wert 0). */
public final class RareCropParser {
	private RareCropParser() {
	}

	public record RareCrop(String item, boolean donated) {
	}

	public static Optional<RareCrop> parse(String clean) {
		Matcher m = Patterns.get("rareCrop").matcher(clean);
		if (!m.matches()) return Optional.empty();
		return Optional.of(new RareCrop(m.group("item").strip(), m.group("donated") != null));
	}
}
