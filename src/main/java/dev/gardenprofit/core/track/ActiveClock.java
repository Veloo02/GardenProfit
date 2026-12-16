package dev.gardenprofit.core.track;

/**
 * T11 Aktive Zeit (DATENMODELL §3): die Uhr läuft nur in der Garden und höchstens {@code afkMs} nach der letzten Aktivität.
 * Die Wartezeit bis zur AFK-Erkennung zählt mit; die AFK-Pause selbst wird nie nachträglich gezählt.
 */
public final class ActiveClock {
	private long afkMs = 60_000;
	private long lastActivity = Long.MIN_VALUE / 4;
	private long lastTick = Long.MIN_VALUE;

	public void setAfkMs(long ms) {
		afkMs = Math.max(1_000, ms);
	}

	public void activity(long now) {
		lastActivity = now;
	}

	public long lastActivity() {
		return lastActivity;
	}

	/** @return wie viele ms seit dem letzten Tick als aktiv zählen */
	public long tick(long now, boolean inGarden) {
		if (lastTick == Long.MIN_VALUE || !inGarden || now <= lastTick) {
			lastTick = Math.max(lastTick, now);
			return 0;
		}
		long end = Math.min(now, lastActivity + afkMs);
		long add = Math.max(0, end - lastTick);
		lastTick = now;
		return add;
	}

	public boolean active(long now) {
		return now - lastActivity <= afkMs;
	}
}
