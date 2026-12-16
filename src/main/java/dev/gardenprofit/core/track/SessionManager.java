package dev.gardenprofit.core.track;

/**
 * T12: Session + Total. Neue Session per Knopf oder automatisch nach {@code newSessionMs} außerhalb der Garden.
 * Simulation: eigene Session, die echte wird beiseitegelegt und danach zurückgeholt; Total bleibt unberührt.
 */
public final class SessionManager {
	private Ledger session;
	private Ledger total;
	private Ledger stashed;
	private boolean simulating;

	public SessionManager(Ledger session, Ledger total, long now, long newSessionMs) {
		this.total = total != null ? total : new Ledger(false, now);
		this.total.live = false;
		this.session = resume(session, now, newSessionMs);
	}

	/** Gespeicherte Session fortsetzen, wenn ihre letzte Garden-Zeit jünger als {@code newSessionMs} ist. */
	static Ledger resume(Ledger saved, long now, long newSessionMs) {
		if (saved == null) return new Ledger(true, now);
		saved.live = true;
		long last = Math.max(saved.lastActivityMs, saved.startedMs);
		if (newSessionMs > 0 && now - last > newSessionMs) return new Ledger(true, now);
		return saved;
	}

	public Ledger session() {
		return session;
	}

	public Ledger total() {
		return total;
	}

	/** Die echte Session (auch während der Simulation) – zum Speichern. */
	public Ledger realSession() {
		return simulating ? stashed : session;
	}

	public boolean simulating() {
		return simulating;
	}

	/** Im Tick: Garden-Zeit merken, nach langer Abwesenheit neue Session. @return true = neue Session begonnen */
	public boolean tick(long now, boolean inGarden, long newSessionMs, long activeAdd) {
		if (!inGarden) return false;
		boolean fresh = false;
		long last = Math.max(session.lastActivityMs, session.startedMs);
		if (!simulating && newSessionMs > 0 && session.lastActivityMs > 0 && now - last > newSessionMs && !session.isEmpty()) {
			resetSession(now);
			fresh = true;
		}
		session.lastActivityMs = now;
		session.activeMs += activeAdd;
		if (!simulating) {
			total.lastActivityMs = now;
			total.activeMs += activeAdd;
		}
		return fresh;
	}

	public void resetSession(long now) {
		session = new Ledger(true, now);
		session.lastActivityMs = now;
	}

	public void resetTotal(long now) {
		total = new Ledger(false, now);
	}

	public void startSimulation(long now) {
		if (simulating) return;
		stashed = session;
		session = new Ledger(true, now);
		simulating = true;
	}

	public void stopSimulation() {
		if (!simulating) return;
		session = stashed;
		stashed = null;
		simulating = false;
	}

	/** Für Buchungen: Total nur ohne Simulation. */
	Ledger totalOrNull() {
		return simulating ? null : total;
	}
}
