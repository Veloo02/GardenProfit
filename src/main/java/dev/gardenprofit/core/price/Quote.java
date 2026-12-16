package dev.gardenprofit.core.price;

/**
 * Preise eines Items je Art (NaN = unbekannt).
 * Bazaar: {@code sellOffer} = {@code quick_status.buyPrice} (niedrigstes Verkaufsangebot, zugleich Instant Buy),
 * {@code instantSell} = {@code quick_status.sellPrice} (höchste Kauforder).
 */
public record Quote(double sellOffer, double instantSell, double instantBuy, double lowestBin, double npc) {
	public static final Quote NONE = new Quote(Double.NaN, Double.NaN, Double.NaN, Double.NaN, Double.NaN);

	public static boolean ok(double v) {
		return v > 0 && !Double.isNaN(v) && !Double.isInfinite(v);
	}
}
