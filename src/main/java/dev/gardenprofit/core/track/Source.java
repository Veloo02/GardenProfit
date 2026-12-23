package dev.gardenprofit.core.track;

/** Profitquellen (Einnahmen) und Kostenarten. Reihenfolge = Reihenfolge im HUD. */
public enum Source {
	FARMING("Farming", false),
	BOUNTIFUL("Bountiful", false),
	PESTS("Pests", false),
	VISITORS("Visitors", false),
	CONTESTS("Contests", false),
	FINNEGAN("Finnegan", false),
	GREENHOUSE("Greenhouse", false),
	COMPOSTER("Composter", false),
	SPRAYS("Sprays used", true),
	CONSUMABLES("Consumables", true),
	VISITOR_ITEMS("Visitor items", true),
	COMPOSTER_INPUT("Composter input", true),
	COMPOSTER_FUEL("Composter fuel", true);

	public final String label;
	public final boolean cost;

	Source(String label, boolean cost) {
		this.label = label;
		this.cost = cost;
	}

	/** Panel-Zeile, in der die Quelle steht (Nutzerwunsch 20.12.: Einnahme und Ausgabe einer Quelle in einer Zeile). */
	public Source head() {
		return switch (this) {
			case BOUNTIFUL -> FARMING;
			case SPRAYS -> PESTS;
			case VISITOR_ITEMS -> VISITORS;
			case COMPOSTER_INPUT, COMPOSTER_FUEL -> COMPOSTER;
			default -> this;
		};
	}

	/** Zu welcher Einnahmequelle eine Kostenart gehört (für „Quelle aus“ = auch Kosten aus). Sprays/Consumables: keine. */
	public Source parent() {
		return switch (this) {
			case VISITOR_ITEMS -> VISITORS;
			case COMPOSTER_INPUT, COMPOSTER_FUEL -> COMPOSTER;
			default -> this;
		};
	}
}
