package dev.gardenprofit.core.parse;

import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;

/** G4: „SPRAYONATOR! You sprayed Plot - 7 with 3 Plant Matter!“ → Köder-ID × Anzahl (ohne Zahl = 1). */
public final class SprayParser {
	/** Köder (Anzeigename) → Item-ID. Tasty Cheese = CHEESE_FUEL. */
	public static final Map<String, String> BAIT_IDS = Map.of(
			"Compost", "COMPOST",
			"Plant Matter", "PLANT_MATTER",
			"Dung", "DUNG",
			"Honey Jar", "HONEY_JAR",
			"Tasty Cheese", "CHEESE_FUEL",
			"Jelly", "JELLY",
			"Moondew", "MOONDEW");

	private SprayParser() {
	}

	public static Optional<ItemAmount> parse(String clean) {
		Matcher m = Patterns.get("spray").matcher(clean);
		if (!m.matches()) return Optional.empty();
		long amount = m.group("amount") == null ? 1 : Patterns.number(m.group("amount"));
		String bait = m.group("bait").strip();
		return Optional.of(new ItemAmount(BAIT_IDS.getOrDefault(bait, bait), Math.max(1, amount)));
	}
}
