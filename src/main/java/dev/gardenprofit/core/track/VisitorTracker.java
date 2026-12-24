package dev.gardenprofit.core.track;

import dev.gardenprofit.core.parse.VisitorOfferParser.Offer;

import java.util.Optional;

/**
 * T7: zuletzt gesehenes Angebot merken (G9), bei „OFFER ACCEPTED with …“ (G10) buchen.
 * Passt der Name nicht, gilt das Angebot trotzdem, wenn es höchstens 10 s alt ist (Name im Menütitel kann abweichen).
 */
public final class VisitorTracker {
	public static final long MAX_AGE_MS = 120_000;
	public static final long ANY_NAME_MS = 10_000;

	private Offer offer;
	private String visitor;
	private long seenAt;

	public void onOffer(String visitorName, Offer o, long now) {
		if (o == null || o.isEmpty()) return;
		offer = o;
		visitor = visitorName;
		seenAt = now;
	}

	/** Angebot des gerade offenen Visitor-Menüs (wird jede Sekunde neu gelesen), sonst leer. */
	public Optional<Offer> open(String title, long now) {
		return offer != null && now - seenAt <= 2_000 && title.equals(visitor) ? Optional.of(offer) : Optional.empty();
	}

	public Optional<Offer> onAccepted(String name, long now) {
		if (offer == null || now - seenAt > MAX_AGE_MS) return Optional.empty();
		boolean nameOk = visitor == null || name == null || visitor.equalsIgnoreCase(name) || visitor.contains(name) || name.contains(visitor);
		if (!nameOk && now - seenAt > ANY_NAME_MS) return Optional.empty();
		Offer o = offer;
		offer = null;
		return Optional.of(o);
	}
}
