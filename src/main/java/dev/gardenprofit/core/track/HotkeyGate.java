package dev.gardenprofit.core.track;

import java.util.HashSet;
import java.util.Set;

/**
 * Sorgt dafür, dass ein Tastendruck höchstens einen Befehl auslöst (Nutzerentscheidung 24.12.: 1 Taste = 1 Befehl):
 * Gedrückt halten zählt nur einmal, und zwischen zwei Befehlen liegt mindestens {@link #GAP_MS}.
 */
public final class HotkeyGate {
	public static final long GAP_MS = 1_000;

	private final Set<String> held = new HashSet<>();
	private long lastAt = Long.MIN_VALUE / 4;

	/** Jeden Tick für jede Taste. @param clicked seit dem letzten Tick gedrückt (auch Tastenwiederholung) @return neuer Druck */
	public boolean fresh(String key, boolean clicked, boolean down) {
		boolean fresh = clicked && !held.contains(key);
		if (down) held.add(key);
		else held.remove(key);
		return fresh;
	}

	/** Darf jetzt ein Befehl raus? Merkt sich den Zeitpunkt. */
	public boolean allow(long now) {
		if (now - lastAt < GAP_MS) return false;
		lastAt = now;
		return true;
	}
}
