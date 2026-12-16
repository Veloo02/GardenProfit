package dev.gardenprofit.core.price;

/** E2: Preisart für Einnahmen. */
public enum PriceMode {
	SELL_OFFER("Sell Offer"), INSTANT_SELL("Instant Sell"), NPC("NPC");

	public final String label;

	PriceMode(String label) {
		this.label = label;
	}

	public PriceMode next() {
		return values()[(ordinal() + 1) % values().length];
	}
}
