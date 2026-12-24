package dev.gardenprofit.core.parse;

import dev.gardenprofit.core.price.ItemIds;
import dev.gardenprofit.core.text.Numbers;
import dev.gardenprofit.core.text.Text;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * G9: Lore des „Accept Offer“-Items im Visitor-Menü lesen.
 * <pre>
 * Items Required:
 *  Enchanted Hay Bale x28
 *
 * Rewards:
 *  +7.2k Farming XP
 *  +23 Brass
 *  Jacob's Ticket
 * </pre>
 * Brass/Copper wird als {@code SKYBLOCK_COPPER} geliefert. XP, Bits, Powder usw. haben keinen Coin-Wert und fallen weg.
 */
public final class VisitorOfferParser {
	private static final Pattern NAME_X_AMOUNT = Pattern.compile("(?<item>.+?) x(?<amount>[\\d,]+)");
	private static final Pattern AMOUNT_X_NAME = Pattern.compile("\\+?(?<amount>[\\d,.]+[kKmM]?)x? (?<item>.+)");
	/** Belohnungen ohne Coin-Wert (Endungen, klein). */
	private static final List<String> WORTHLESS = List.of("farming xp", "farming experience", "garden experience", "garden xp",
			"bits", "powder", "pelts", "sowdust", "skyblock xp", "carnival ticket");

	private VisitorOfferParser() {
	}

	public record Offer(List<ItemAmount> required, List<ItemAmount> rewards) {
		public boolean isEmpty() {
			return required.isEmpty() && rewards.isEmpty();
		}
	}

	/** @param lore Lore-Zeilen (roh oder bereinigt) */
	public static Offer parse(List<String> lore) {
		List<ItemAmount> required = new ArrayList<>(), rewards = new ArrayList<>();
		List<ItemAmount> target = null;
		boolean rewardSeen = false;
		for (String raw : lore) {
			String l = Text.clean(raw).replaceAll("\\s*❤$", ""); // Herz = Visitor ist charmed
			if (l.startsWith("Items Required")) {
				target = required;
				continue;
			}
			if (l.startsWith("Rewards")) {
				target = rewards;
				continue;
			}
			if (l.isEmpty()) {
				if (rewardSeen) break; // danach nur noch Hinweise („Missing items!“, „This visitor accepts any quantity of …“)
				continue;
			}
			if (l.startsWith("Click to") || l.startsWith("Right-click") || l.startsWith("Left-click")) break;
			if (target == null) continue;
			rewardSeen |= target == rewards;
			ItemAmount ia = target == required ? requiredLine(l) : rewardLine(l);
			if (ia != null) target.add(ia);
		}
		return new Offer(List.copyOf(required), List.copyOf(rewards));
	}

	static ItemAmount requiredLine(String l) {
		Matcher m = NAME_X_AMOUNT.matcher(l);
		if (m.matches()) return new ItemAmount(m.group("item").strip(), Patterns.number(m.group("amount")));
		return new ItemAmount(l, 1);
	}

	/** Bücher als Bazaar-ID, sonst Name (ohne Symbolzeichen). */
	private static ItemAmount item(String name, long amount) {
		String n = ItemIds.canonical(name);
		return new ItemAmount(ItemIds.guessId(n).orElse(n), amount);
	}

	static ItemAmount rewardLine(String l) {
		String lower = l.toLowerCase(Locale.ROOT);
		for (String w : WORTHLESS) if (lower.endsWith(w)) return null;
		Matcher m = AMOUNT_X_NAME.matcher(l);
		if (m.matches()) {
			String item = m.group("item").strip();
			long amount = Numbers.parseShortLong(m.group("amount"), 1);
			if (item.equals("Brass") || item.equals("Copper")) return new ItemAmount("SKYBLOCK_COPPER", amount);
			return item(item, amount);
		}
		m = NAME_X_AMOUNT.matcher(l);
		if (m.matches()) return item(m.group("item").strip(), Patterns.number(m.group("amount")));
		return item(l, 1);
	}
}
