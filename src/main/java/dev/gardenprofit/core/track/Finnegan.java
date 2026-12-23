package dev.gardenprofit.core.track;

import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Finnegan-Detector (Nutzerwunsch 23.12.): Ist Finnegan Mayor (alle seine Perks) oder Minister (ein Perk), zählen seine
 * Items in der eigenen Zeile „Finnegan“. Entscheidend ist der Perk, nicht nur der Name.
 * Quelle ist die Election-API. Ersatz (API nicht erreichbar, Jerrys Perkpocalypse): Spieltexte, die es nur im Grand Feast gibt.
 */
public final class Finnegan {
	public static final String NAME = "Finnegan", GRAND_FEAST = "Grand Feast", BLOOMING_BUSINESS = "Blooming Business";
	/** So lange gilt ein Spieltext als Beweis (Jerry wechselt seinen Zusatz-Mayor alle 6 h). */
	public static final long EVIDENCE_MS = 6 * 60 * 60_000L;
	/** Feast-Drops: je Crop einer (NEU-REPO, Stand 22.12.), dazu die Belohnung der Feast-Milestones. */
	static final Set<String> FEAST_ITEMS = Set.of("cornucopia", "carrot zest", "deepfries", "aggourdian", "cane knot", "melon juice",
			"cactus flower", "designer coffee beans", "feastfungus", "botroot", "salted sunflower seeds", "crystalized moonlight",
			"floral gelatin", "feast flask");
	private static final String FINE_FLOUR = "fine flour";

	/** Wer regiert. @param ministerPerk der eine Perk des Ministers, null ohne Minister */
	public record Election(String mayor, List<String> perks, String minister, String ministerPerk) {
	}

	private Election election;
	private List<String> perks = List.of();
	private long evidenceUntil = Long.MIN_VALUE;
	private String announced = "";

	/** Neuer Stand aus der API (null = noch keiner). */
	public void update(Election e) {
		if (e == null || e.equals(election)) return;
		boolean had = perks.contains(GRAND_FEAST);
		election = e;
		if (NAME.equalsIgnoreCase(e.mayor())) perks = List.copyOf(e.perks());
		else if (NAME.equalsIgnoreCase(e.minister()) && e.ministerPerk() != null) perks = List.of(e.ministerPerk());
		else perks = List.of();
		if (had && !perks.contains(GRAND_FEAST)) clearEvidence(); // abgewählt
	}

	public Election election() {
		return election;
	}

	/** Seine gerade aktiven Perks (leer = nicht im Amt). */
	public List<String> perks() {
		return perks;
	}

	/** Spieltext gesehen, den es nur im Grand Feast gibt. */
	public void evidence(long now) {
		evidenceUntil = now + EVIDENCE_MS;
	}

	public void clearEvidence() {
		evidenceUntil = Long.MIN_VALUE;
	}

	public void tick(long now) {
		if (now > evidenceUntil) clearEvidence();
	}

	public boolean grandFeast() {
		return perks.contains(GRAND_FEAST) || evidenceUntil != Long.MIN_VALUE;
	}

	public boolean bloomingBusiness() {
		return perks.contains(BLOOMING_BUSINESS);
	}

	/** Kommt dieses Item gerade von Finnegan? Name („Cane Knot“) oder ID („CANE_KNOT“). */
	public boolean owns(String item) {
		if (item == null) return false;
		String k = item.toLowerCase(Locale.ROOT).replace('_', ' ');
		return grandFeast() && FEAST_ITEMS.contains(k) || bloomingBusiness() && FINE_FLOUR.equals(k);
	}

	/** Hinweis für den Chat, einmal je Amtsstand und Spielstart, sonst null. */
	public String notice() {
		String state = !perks.isEmpty() ? (NAME.equalsIgnoreCase(election.mayor()) ? "Mayor" : "Minister") + ": " + String.join(", ", perks)
				: grandFeast() ? "Grand Feast" : "";
		if (state.isEmpty() || state.equals(announced)) return null;
		announced = state;
		String text = perks.isEmpty() ? "Grand Feast detected." : "Finnegan is " + state + ".";
		return grandFeast() || bloomingBusiness() ? text + " His items count in the Finnegan row." : text;
	}
}
