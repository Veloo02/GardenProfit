package dev.gardenprofit.core.price;

/** E5: Wert von Brass (früher Copper). */
public enum BrassMode {
	AUTO("Auto"), CUSTOM("Custom"), OFF("Off");

	public final String label;

	BrassMode(String label) {
		this.label = label;
	}

	public BrassMode next() {
		return values()[(ordinal() + 1) % values().length];
	}
}
