package dev.gardenprofit.core.price;

/**
 * Welcher Preis zählt (aus BlazeUtils, um Instant Sell/NPC/Kosten erweitert).
 * Einnahmen: gewählte Art, dann Sell Offer → Instant Sell → Lowest BIN → NPC → NaN.
 * Kosten: Instant Buy → Lowest BIN → NaN.
 */
public final class PricePick {
	private PricePick() {
	}

	public static double income(Quote q, PriceMode mode) {
		if (q == null) return Double.NaN;
		// Instant Sell gewählt und am Bazaar keine Kauforder (0) → zählt 0, nicht Sell Offer (Nutzer 20.12., z. B. Turbo-Wheat-Buch)
		if (mode == PriceMode.INSTANT_SELL && q.instantSell() == 0) return 0;
		double first = switch (mode) {
			case SELL_OFFER -> q.sellOffer();
			case INSTANT_SELL -> q.instantSell();
			case NPC -> q.npc();
		};
		if (Quote.ok(first)) return first;
		for (double v : new double[]{q.sellOffer(), q.instantSell(), q.lowestBin(), q.npc()}) {
			if (Quote.ok(v)) return v;
		}
		return Double.NaN;
	}

	public static double cost(Quote q) {
		if (q == null) return Double.NaN;
		if (Quote.ok(q.instantBuy())) return q.instantBuy();
		if (Quote.ok(q.sellOffer())) return q.sellOffer();
		if (Quote.ok(q.lowestBin())) return q.lowestBin();
		return Double.NaN;
	}
}
