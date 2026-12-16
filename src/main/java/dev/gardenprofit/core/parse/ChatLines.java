package dev.gardenprofit.core.parse;

import java.util.Optional;
import java.util.regex.Matcher;

/** Einzeilige Muster: G10 Visitor angenommen, G13 Buff, G23 Kaufpreis. */
public final class ChatLines {
	private ChatLines() {
	}

	/** G10: „OFFER ACCEPTED with Duke (UNCOMMON)“ → Name des Visitors. */
	public static Optional<String> visitorAccepted(String clean) {
		Matcher m = Patterns.get("visitorAccepted").matcher(clean);
		return m.matches() ? Optional.of(m.group("name").strip()) : Optional.empty();
	}

	/** G13: „BUFF! You have gained Douce Pluie de Stinky Cheese I! Press TAB …“ → Effektname. */
	public static Optional<String> buff(String clean) {
		Matcher m = Patterns.get("buff").matcher(clean);
		return m.matches() ? Optional.of(m.group("effect").strip()) : Optional.empty();
	}

	/** Gekauftes Item mit Stückpreis. */
	public record Purchase(String item, long amount, double unitPrice) {
	}

	/** G23: AH „You purchased X for 745,000 coins!“ oder Bazaar „[Bazaar] Bought 1x X for 3,999.5 coins!“ (keine Buy-Order-Zeilen). */
	public static Optional<Purchase> purchase(String clean) {
		Matcher m = Patterns.get("bazaarBought").matcher(clean);
		if (m.matches()) {
			long n = Patterns.number(m.group("amount"));
			double total = Patterns.decimal(m.group("price"));
			if (n > 0 && total >= 0) return Optional.of(new Purchase(m.group("item").strip(), n, total / n));
			return Optional.empty();
		}
		m = Patterns.get("ahPurchase").matcher(clean);
		if (m.matches()) {
			double total = Patterns.decimal(m.group("price"));
			if (total >= 0) return Optional.of(new Purchase(m.group("item").strip(), 1, total));
		}
		return Optional.empty();
	}
}
