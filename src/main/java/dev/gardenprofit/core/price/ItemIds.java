package dev.gardenprofit.core.price;

import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Anzeigenamen vereinheitlichen und SkyBlock-IDs für Bücher/Gemstones/Runen ableiten (aus BlazeUtils 0.3.14/0.3.18).
 * Hypixel schreibt Buchstufen teils arabisch („Fire Aspect 3“), Visitor/Contest schreiben „Turbo-Cacti I Book“,
 * Drops haben teils Symbolzeichen (Private Use Area) vor dem Namen. Bazaar-IDs: ENCHANTMENT_NAME_STUFE.
 */
public final class ItemIds {
	private static final Pattern GLYPHS = Pattern.compile("[\\uE000-\\uF8FF]");
	private static final Pattern BOOK = Pattern.compile("^Enchanted Book \\((.+?)\\s+([0-9]+|[IVXLC]+)\\)$");
	/** Visitor/Contest-Form: „Turbo-Cacti I Book“, „Dedication IV Book“. */
	private static final Pattern NAME_BOOK = Pattern.compile("^(.+?)\\s+([0-9]+|[IVX]+) Book$");
	/** Ohne „Book“: „Pesterminator I“ (Pest-Drop/Bazaar), „Dedication IV“ (Visitor). Nur Garden-Bücher, Tränke heißen genauso. */
	private static final Pattern BARE_BOOK = Pattern.compile("^(Pesterminator|Sunset|Crop Fever|Dedication|Cultivating|Replenish|Delicate|Green Thumb|Harvesting|Sunder|Feast|Turbo-\\w+)\\s+([IVX]+)$");
	private static final Pattern ESSENCE = Pattern.compile("^(\\w+) Essence$");
	private static final Pattern GEM = Pattern.compile("^(Rough|Flawed|Fine|Flawless|Perfect) ([A-Za-z]+) Gemstone$");
	private static final Pattern RUNE = Pattern.compile("^(?:◆\\s*)?(.+? Rune)\\s+([0-9]+|[IVX]+)$");
	private static final String[] ROMAN = {"", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"};
	/** Ultimate-Verzauberungen: ID-Name weicht vom Anzeigenamen ab. */
	private static final Map<String, String> ULTIMATE = Map.ofEntries(
			Map.entry("duplex", "ULTIMATE_REITERATE"), Map.entry("chimera", "ULTIMATE_CHIMERA"), Map.entry("legion", "ULTIMATE_LEGION"),
			Map.entry("soul eater", "ULTIMATE_SOUL_EATER"), Map.entry("swarm", "ULTIMATE_SWARM"), Map.entry("one for all", "ULTIMATE_ONE_FOR_ALL"),
			Map.entry("last stand", "ULTIMATE_LAST_STAND"), Map.entry("wisdom", "ULTIMATE_WISDOM"), Map.entry("combo", "ULTIMATE_COMBO"),
			Map.entry("bank", "ULTIMATE_BANK"), Map.entry("fatal tempo", "ULTIMATE_FATAL_TEMPO"), Map.entry("inferno", "ULTIMATE_INFERNO"),
			Map.entry("rend", "ULTIMATE_REND"), Map.entry("flash", "ULTIMATE_FLASH"), Map.entry("refrigerate", "ULTIMATE_REFRIGERATE"),
			Map.entry("habanero tactics", "ULTIMATE_HABANERO_TACTICS"), Map.entry("bobbin' time", "ULTIMATE_BOBBIN_TIME"),
			Map.entry("sunset", "ULTIMATE_SUNSET"), Map.entry("crop fever", "ULTIMATE_CROP_FEVER"),
			Map.entry("the one", "ULTIMATE_THE_ONE"), Map.entry("ultimate wise", "ULTIMATE_WISE"), Map.entry("ultimate jerry", "ULTIMATE_JERRY"));

	/** Bücher, deren Bazaar-ID vom Anzeigenamen abweicht (NEU-REPO). */
	private static final Map<String, String> ALIAS = Map.of("TURBO_CACTI", "TURBO_CACTUS", "TURBO_COCOA", "TURBO_COCO");

	private ItemIds() {
	}

	/** Symbolzeichen entfernen, „Enchanted Book (Fire Aspect 3)“ → „… (Fire Aspect III)“. Sonst unverändert (getrimmt). */
	public static String canonical(String name) {
		if (name == null) return "";
		String n = GLYPHS.matcher(name).replaceAll("").strip().replaceAll("\\s+", " ");
		Matcher m = BOOK.matcher(n);
		if (!m.matches()) return n;
		int lvl = level(m.group(2));
		if (lvl < 1 || lvl >= ROMAN.length) return n;
		return "Enchanted Book (" + m.group(1).strip() + " " + ROMAN[lvl] + ")";
	}

	/** „Enchanted Book (Pesterminator I)“ → „Pesterminator I“, sonst unverändert (wie das Buch im Inventar heißt). */
	public static String bookName(String name) {
		String n = canonical(name);
		Matcher m = BOOK.matcher(n);
		return m.matches() ? m.group(1).strip() + " " + m.group(2) : n;
	}

	/** Buch aus custom_data {@code enchantments:{pesterminator:1}} → „Pesterminator I“ (null bei mehreren/keinen). */
	public static String bookFromEnchant(String ench, int level) {
		if (ench == null || ench.isEmpty() || level < 1 || level >= ROMAN.length) return null;
		StringBuilder b = new StringBuilder();
		for (String w : ench.toLowerCase(Locale.ROOT).replace("ultimate_", "").split("_")) {
			if (w.isEmpty()) continue;
			if (b.length() > 0) b.append(' ');
			b.append(Character.toUpperCase(w.charAt(0))).append(w.substring(1));
		}
		return b + " " + ROMAN[level];
	}

	/** ID für Bücher („ENCHANTMENT_TURBO_CACTUS_1“), Gemstones („FINE_OPAL_GEM“) und Runen („X_RUNE;1“), sonst leer. */
	public static Optional<String> guessId(String name) {
		if (name == null) return Optional.empty();
		String n = canonical(name);
		Matcher b = BOOK.matcher(n);
		if (!b.matches()) b = NAME_BOOK.matcher(n);
		if (!b.matches()) b = BARE_BOOK.matcher(n);
		if (b.matches()) {
			int lvl = level(b.group(2));
			if (lvl < 1) return Optional.empty();
			String ench = b.group(1).strip().toLowerCase(Locale.ROOT);
			String id = ULTIMATE.getOrDefault(ench, ench.replace("'", "").replace("-", "_").replace(' ', '_').toUpperCase(Locale.ROOT));
			return Optional.of("ENCHANTMENT_" + ALIAS.getOrDefault(id, id) + "_" + lvl);
		}
		Matcher e = ESSENCE.matcher(n);
		if (e.matches()) return Optional.of("ESSENCE_" + e.group(1).toUpperCase(Locale.ROOT));
		Matcher g = GEM.matcher(n);
		if (g.matches()) return Optional.of(g.group(1).toUpperCase(Locale.ROOT) + "_" + g.group(2).toUpperCase(Locale.ROOT) + "_GEM");
		Matcher r = RUNE.matcher(n);
		if (r.matches()) {
			int lvl = level(r.group(2));
			if (lvl < 1) return Optional.empty();
			return Optional.of(r.group(1).strip().replace("'", "").replace(' ', '_').toUpperCase(Locale.ROOT) + ";" + lvl);
		}
		return Optional.empty();
	}

	static int level(String s) {
		if (!s.isEmpty() && s.chars().allMatch(Character::isDigit)) {
			try {
				return Integer.parseInt(s);
			} catch (NumberFormatException e) {
				return -1;
			}
		}
		for (int i = 1; i < ROMAN.length; i++) if (ROMAN[i].equals(s)) return i;
		return -1;
	}
}
