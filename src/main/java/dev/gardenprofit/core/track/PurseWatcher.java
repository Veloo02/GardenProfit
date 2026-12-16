package dev.gardenprofit.core.track;

import java.util.List;

/**
 * Purse-Beobachtung (aus BlazeUtils MobCoins übernommen). Zuwachs zählt nicht, solange ein Menü offen ist,
 * 5 s nach dem Schließen und 5 s nach Verkaufs-/Bank-/Trade-Zeilen.
 * Anders als BlazeUtils: „You received …“ pausiert NICHT – das ist die Pest-Drop-Zeile (G1).
 */
public final class PurseWatcher {
	public static final long PAUSE_MS = 5_000;
	static final List<String> PAUSE_PREFIXES = List.of("[Bazaar]", "[Auction]", "You sold ", "You claimed ", "Deposited ",
			"Withdrew ", "Withdrawing ", "Trade completed", "You collected ", "[NPC] ", "Sold ", "You purchased ", "OFFER ACCEPTED");

	private long last = -1;
	private long pausedUntil = Long.MIN_VALUE;
	private boolean menuOpen;

	public void onChat(String clean, long now) {
		if (clean == null) return;
		for (String p : PAUSE_PREFIXES) {
			if (clean.startsWith(p)) {
				pausedUntil = Math.max(pausedUntil, now + PAUSE_MS);
				return;
			}
		}
	}

	public void setMenuOpen(boolean open, long now) {
		if (menuOpen && !open) pausedUntil = Math.max(pausedUntil, now + PAUSE_MS);
		menuOpen = open;
	}

	/** @return Zuwachs, der ausgewertet werden darf (0 = nichts/gesperrt) */
	public long observe(long purse, long now) {
		if (purse < 0) return 0;
		long prev = last;
		last = purse;
		if (prev < 0 || menuOpen || now < pausedUntil) return 0;
		return Math.max(0, purse - prev);
	}

	public void reset() {
		last = -1;
	}
}
