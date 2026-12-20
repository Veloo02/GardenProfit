package dev.gardenprofit.core.parse;

import java.util.Optional;
import java.util.regex.Matcher;

/** G1/G2: Pest-Drops aus dem Chat (bereinigte Zeilen). Kill-Regeln wie SkyHanni PestProfitTracker (nachgebaut). */
public final class PestParser {
	private PestParser() {
	}

	/** Ergebnis einer G1-Zeile. */
	public record Drop(String item, long amount, String pest, boolean countsKill) {
	}

	/** G1: „You received 7x Enchanted Potato for killing a Locust!“ */
	public static Optional<Drop> drop(String clean) {
		Matcher m = Patterns.get("pestDrop").matcher(clean);
		if (!m.matches()) return Optional.empty();
		long amount = Patterns.number(m.group("amount"));
		if (amount <= 0) return Optional.empty();
		String item = dev.gardenprofit.core.price.ItemIds.canonical(m.group("item")), pest = m.group("pest").strip();
		return Optional.of(new Drop(item, amount, pest, countsKill(item, pest)));
	}

	/** Field Mouse (6 Zeilen) nur bei Dung, Lunar Moth (3 Zeilen) nur bei Enchanted Sunflower, Overclocker nie. */
	static boolean countsKill(String item, String pest) {
		if (item.equals("Overclocker 3000")) return false;
		if (pest.equals("Field Mouse")) return item.equals("Dung");
		if (pest.equals("Lunar Moth")) return item.equals("Enchanted Sunflower");
		return true;
	}

	private static final java.util.regex.Pattern PET_COLOR =
			java.util.regex.Pattern.compile("PET DROP! (?:§[0-9a-fk-or]|§#[0-9A-Fa-f]{6})*?(§[0-9a-f]|§#[0-9A-Fa-f]{6})(?:§[k-or])*[^§\\s]");

	/** Seltenheit aus der Farbe des Pet-Namens in „§6§lPET DROP! §5Slug …“ (mit §-Codes), sonst null. */
	public static String petRarity(String legacy) {
		if (legacy == null) return null;
		java.util.regex.Matcher m = PET_COLOR.matcher(legacy);
		if (!m.find()) return null;
		return switch (m.group(1).toUpperCase(java.util.Locale.ROOT)) {
			case "§F", "§#FFFFFF" -> "Common";
			case "§A", "§#55FF55" -> "Uncommon";
			case "§9", "§#5555FF" -> "Rare";
			case "§5", "§#AA00AA" -> "Epic";
			case "§6", "§#FFAA00" -> "Legendary";
			case "§D", "§#FF55FF" -> "Mythic";
			default -> null;
		};
	}

	/** „PET DROP! Slug (+78)“ + Seltenheit → „PET DROP! Slug (Epic) (+78)“, damit der Preis je Seltenheit gilt. */
	public static String withPetRarity(String clean, String legacy) {
		if (clean == null || !clean.contains("PET DROP! ")) return clean;
		String r = petRarity(legacy);
		if (r == null) return clean;
		return clean.replaceFirst("PET DROP! (.+?) \\(", "PET DROP! $1 (" + r + ") (");
	}

	/** G2: „RARE DROP! Mutant Nether Wart x9 (+134)“, „PET DROP! Slug (+78)“, „… (Cocoaleech)“. Nicht „You dropped“ (Crop Fever). */
	public static Optional<ItemAmount> rare(String clean) {
		Matcher m = Patterns.get("pestRare").matcher(clean);
		if (!m.matches()) return Optional.empty();
		String item = dev.gardenprofit.core.price.ItemIds.canonical(m.group("item"));
		if (item.startsWith("You dropped ")) return Optional.empty();
		long amount = m.group("amount") == null ? 1 : Patterns.number(m.group("amount"));
		return amount > 0 ? Optional.of(new ItemAmount(item, amount)) : Optional.empty();
	}
}
