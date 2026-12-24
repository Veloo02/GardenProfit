package dev.gardenprofit.core.parse;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

/**
 * Alle Spieltext-Muster an einer Stelle. Standardwerte stehen hier; die Config kann einzelne überschreiben
 * (änderbar ohne Update). Muster arbeiten auf bereinigtem Text ({@code Text.clean}) und werden mit {@code matches} geprüft.
 * Ungültige Überschreibungen werden ignoriert (Standard bleibt).
 */
public final class Patterns {
	/** Overbloom-Symbol u. Ä.: Zeichen aus dem Private-Use-Bereich (Ressourcenpaket-Glyphen). */
	static final String GLYPH = "[\\uE000-\\uF8FF]?";

	public static final Map<String, String> DEFAULTS = new LinkedHashMap<>();

	static {
		// G1 Pest-Kill + Grund-Drop
		DEFAULTS.put("pestDrop", "You received (?<amount>[\\d,]+)x (?<item>.+) for killing an? (?<pest>.+)!");
		// G2 Seltener Pest-Drop: nur mit Overbloom-Klammer (+Zahl) oder (Cocoaleech)
		DEFAULTS.put("pestRare", "(?<rarity>[A-Z][A-Z ]*) DROP! (?<item>.+?)(?: x(?<amount>[\\d,]+))? \\((?:\\+[\\d,.]+" + GLYPH + "|Cocoaleech)\\)");
		// G4 Spray
		DEFAULTS.put("spray", "SPRAYONATOR! You sprayed .+? with (?:(?<amount>\\d+) )?(?<bait>.+)!");
		// G7 Rare Crop
		DEFAULTS.put("rareCrop", "(?:[A-Z]+ )*RARE CROP! (?<item>.+?)(?: \\(\\+[\\d,.]+" + GLYPH + "\\))?(?<donated> \\(automatically donated\\))?");
		// G8 Crop Fever
		DEFAULTS.put("feverStart", "WOAH! You caught a case of the CROP FEVER.*");
		DEFAULTS.put("feverEnd", "GONE! Your CROP FEVER has been cured!.*");
		DEFAULTS.put("feverDrop", "(?<rarity>[A-Z][A-Z ]*)! You dropped (?<amount>[\\d,]+)x (?<item>.+)!");
		// G10 Visitor angenommen
		DEFAULTS.put("visitorAccepted", "OFFER ACCEPTED with (?<name>.+?) \\((?<rarity>[A-Z ]+)\\)");
		// G11 Contest-Abholung
		DEFAULTS.put("contestClaimed", "FARMING CONTEST REWARDS CLAIMED");
		DEFAULTS.put("contestLine", "» .+ Contest on .+");
		DEFAULTS.put("contestRewards", "REWARDS");
		// G12 Sack-Meldung: Chatzeile „[Sacks] +1,234 items, -5 items. (Last 30s.)“, Einzelzeilen im Hover
		DEFAULTS.put("sackMessage", "[^\\w\\[]*\\[Sacks\\] .*");
		DEFAULTS.put("sackLine", "(?<amount>[+-][\\d,]+) (?<item>.+) \\((?<sack>.+? Sack)\\)");
		// Sacks, deren Zugänge zählen (Nutzer 20.12.: alles Wichtige liegt in Agronomy-, Vinyl- und Garden-Sack)
		// Hypixel schreibt „(Agronomy Sack, Agronomy Sack)“ bzw. „(Enchanted Agronomy Sack)“ – geprüft wird jeder Teil
		DEFAULTS.put("trackedSack", "(?:Enchanted )?(?:Agronomy|Vinyl|Garden|Mutations?) Sack");
		// Greenhouse-Ernte (Mutationen) landet im Mutations Sack (PROFITQUELLEN Q7, 40 Pflanzen laut NEU-REPO)
		DEFAULTS.put("greenhouseSack", "(?:Enchanted )?Mutations? Sack");
		// Plot-Menü (Desk → Configure Plots): Greenhouse-Plots automatisch übernehmen (Lore „Greenhouse Plot“, SkyHanni)
		DEFAULTS.put("plotMenu", "Configure Plots|.*Plots?");
		DEFAULTS.put("plotItem", "Plot - (?<plot>.+)");
		DEFAULTS.put("greenhouseLore", "(?i)(?:.*\\W)?greenhouse(?:\\W.*)?");
		DEFAULTS.put("farmingSack", "(?:Enchanted )?Agronomy Sack");
		DEFAULTS.put("sackWindow", ".*\\(Last (?<s>\\d+)s\\.\\)\\s*");
		// Menü, in dem man Items zwischen Inventar und Sack verschiebt
		DEFAULTS.put("sackMenu", ".*Sacks?(?: \\(.*\\))?");
		// Composter (G17) und Crafting (Box of Seeds aus Sack-Seeds): Abgänge zählen dort als Verbrauch
		DEFAULTS.put("composterMenu", "Composter.*");
		DEFAULTS.put("craftMenu", "Craft Item|Crafting.*|.*Recipe.*");
		// Menü von Feast Chef Ted: Belohnungen der Feast-Milestones; „Grand Feast“ heißt es nur unter Finnegan
		DEFAULTS.put("feastMenu", "(?:Harvest|(?<grand>Grand)) Feast");
		// Dump 20.12.: „You Supercrafted Box of Seeds x25!“ (Zutaten kommen aus dem Sack) und
		// „Added 640,000 organic matter to the composter!“ / „Added 210,000 fuel to the composter!“
		DEFAULTS.put("supercraft", "You Supercrafted (?<item>.+?)(?: x(?<n>[\\d,]+))?!"); // bei einem Stück ohne „x1“
		// Compost aus dem Composter abgeholt (Nutzer 20.12.): zählt als Profit, Compost von Pests nicht
		// Dump 0.2.34: „CHARM! You charmed the Slug and received 2 Keeled Slug Shards!“ (Shards gehen in die Hunting Box)
		DEFAULTS.put("charmShard", "CHARM! You charmed the (?<mob>.+?) and received (?<n>[\\d,]+) (?<item>.+? Shard)s?!");
		// Finnegan (Grand Feast): jede gespendete Seasoning gibt 1 Kernel, Wortlaut aus SkyHanni (NPC-Zeile in der Garden)
		DEFAULTS.put("kernelGain", "\\[NPC\\] .+: Thanks for the donation! I've added (?<n>an?|[\\d,]+) Kernels? to your purse.*");
		DEFAULTS.put("compostPickup", "Picked up (?<n>[\\d,]+)x? Compost!?");
		DEFAULTS.put("composterAdded", "Added (?<n>[\\d,]+) (?<what>organic matter|fuel) to the composter!");
		// G13 Buff
		DEFAULTS.put("buff", "BUFF! You (?:have gained|splashed yourself with) (?<effect>.+?)!(?: .*)?");
		// G23 Kaufpreis
		DEFAULTS.put("ahPurchase", "You purchased (?<item>.+) for (?<price>[\\d,.]+) coins!");
		DEFAULTS.put("bazaarSold", "\\[Bazaar\\] Sold (?<amount>[\\d,]+)x (?<item>.+) for (?<price>[\\d,.]+) coins!");
		// Pest-Bücher ohne Chatzeile beim Drop (SkyHanni „noMessageDrops“): Pesterminator (Beetle), Sunset (Lunar Moth)
		DEFAULTS.put("soldOnSale", "(?:Pesterminator|Sunset) [IVX]+");
		DEFAULTS.put("bazaarBought", "\\[Bazaar\\] Bought (?<amount>[\\d,]+)x (?<item>.+) for (?<price>[\\d,.]+) coins!");
		// G5/G16/G22 Sidebar
		DEFAULTS.put("purse", "(?:Purse|Piggy): (?<purse>[\\d,]+)(?: .*)?");
		// ⏣ optional (kann als Ressourcenpaket-Glyphe kommen und wird dann entfernt); Pest-Anzeige „ൠ x2“ am Ende erlaubt
		DEFAULTS.put("garden", "(?:⏣\\s*)?(?:The Garden|Plot - (?<plot>\\S+(?: \\S+)*?))(?:\\s+(?:[^\\w\\s]\\s?)?x\\d+|\\s+[^\\w\\s].*)?");
		// Ersatz über die Tab-Liste
		DEFAULTS.put("tabGarden", "Area: (?:The )?Garden");
		// Pests-Widget der Tab-Liste (Dumps 20.12.; „Plots:“, „READY“ und „MAX PESTS“ aus SkyHanni)
		DEFAULTS.put("tabPestsAlive", "Alive: (?<n>\\d+)");
		DEFAULTS.put("tabPestPlots", "Plots: (?<plots>.+)");
		DEFAULTS.put("tabPestCooldown", "Cooldown: (?<t>.+)");
		DEFAULTS.put("tabSpray", "Spray: (?<item>.+?)(?: \\((?<left>[^)]+)\\))?");
		DEFAULTS.put("brass", "(?:Copper|Brass): (?<brass>[\\d,]+).*");
	}

	private static final Map<String, Pattern> COMPILED = new ConcurrentHashMap<>();
	private static volatile Map<String, String> overrides = Map.of();

	private Patterns() {
	}

	/** Überschreibungen aus der Config setzen (ungültige werden verworfen). @return Namen der verworfenen Muster */
	public static List<String> setOverrides(Map<String, String> custom) {
		List<String> bad = new ArrayList<>();
		Map<String, String> ok = new LinkedHashMap<>();
		if (custom != null) {
			custom.forEach((k, v) -> {
				if (v == null || v.isBlank() || !DEFAULTS.containsKey(k) || v.equals(DEFAULTS.get(k))) return;
				try {
					Pattern.compile(v);
					ok.put(k, v);
				} catch (PatternSyntaxException e) {
					bad.add(k);
				}
			});
		}
		overrides = ok;
		COMPILED.clear();
		return bad;
	}

	public static Pattern get(String name) {
		return COMPILED.computeIfAbsent(name, n -> Pattern.compile(overrides.getOrDefault(n, DEFAULTS.get(n))));
	}

	/** Zahl mit Tausenderkommas → long (Dezimalteil abgeschnitten), -1 bei Fehler. */
	public static long number(String s) {
		if (s == null) return -1;
		try {
			return (long) Double.parseDouble(s.replace(",", ""));
		} catch (NumberFormatException e) {
			return -1;
		}
	}

	public static double decimal(String s) {
		if (s == null) return Double.NaN;
		try {
			return Double.parseDouble(s.replace(",", ""));
		} catch (NumberFormatException e) {
			return Double.NaN;
		}
	}
}
