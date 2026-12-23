package dev.gardenprofit.core.track;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * T6/K2 Consumables: Ein beobachtetes Item verschwindet aus dem eigenen Inventar, ohne dass ein Menü offen ist und ohne
 * Wurf-Taste → verbraucht. Hat der Eintrag einen Effektnamen, muss innerhalb von 2 s eine passende BUFF-Zeile kommen
 * (vorher oder nachher). Preis: ältester gemerkter Kaufpreis (G23, FIFO, max. 20 je Item), sonst NaN (= Marktpreis).
 */
public final class ConsumableWatcher {
	public static final long MATCH_MS = 2_000;
	public static final int MAX_PURCHASES = 20;

	/** E11-Eintrag: Item-ID, Anzeigename (für Kaufzeilen), optional Effektname der BUFF-Zeile. */
	public static final class Tracked {
		public String id;
		public String name;
		public String effect;

		public Tracked() {
		}

		public Tracked(String id, String name, String effect) {
			this.id = id;
			this.name = name;
			this.effect = effect;
		}

		boolean needsBuff() {
			return effect != null && !effect.isBlank();
		}
	}

	/** Standardliste aus PROFITQUELLEN.md K2 (Potion-IDs ❓ per Dump prüfen). */
	public static List<Tracked> defaults() {
		List<Tracked> l = new ArrayList<>();
		l.add(new Tracked("POTION_STINKY_CHEESE;1", "Douce Pluie de Stinky Cheese I Potion", "Douce Pluie de Stinky Cheese I"));
		l.add(new Tracked("POTION_HARVEST_HARBINGER;5", "Harvest Harbinger V Potion", "Harvest Harbinger V"));
		l.add(new Tracked("PEST_REPELLENT", "Pest Repellent", ""));
		l.add(new Tracked("PEST_REPELLENT_MAX", "Pest Repellent MAX", ""));
		l.add(new Tracked("ROSEWATER_FLASK", "Rosewater Flask", ""));
		l.add(new Tracked("FINNS_FOCACCIA", "Finn's Focaccia", ""));
		return l;
	}

	/** Eine Verbrauchs-Buchung. {@code unitPrice} NaN = kein Kauf gemerkt → Marktpreis. */
	public record Used(String id, long amount, double unitPrice) {
	}

	private record Pending(Tracked t, long amount, long at) {
	}

	private record Buff(String effect, long at) {
	}

	private List<Tracked> tracked = defaults();
	private final Map<String, Integer> lastCounts = new HashMap<>();
	private final List<Pending> pending = new ArrayList<>();
	private final Deque<Buff> buffs = new ArrayDeque<>();
	/** Name klein → Kaufpreise (FIFO). Wird gespeichert. */
	private Map<String, Deque<Double>> purchases = new HashMap<>();

	public void setTracked(List<Tracked> list) {
		tracked = list == null ? defaults() : list;
	}

	public List<Tracked> tracked() {
		return tracked;
	}

	public Map<String, Deque<Double>> purchases() {
		return purchases;
	}

	public void setPurchases(Map<String, Deque<Double>> p) {
		purchases = p == null ? new HashMap<>() : new HashMap<>(p);
	}

	private Tracked byName(String name) {
		for (Tracked t : tracked) if (t.name != null && t.name.equalsIgnoreCase(name)) return t;
		return null;
	}

	/** G23: Kauf merken (nur Items der Liste). */
	public void onPurchase(String itemName, long amount, double unitPrice) {
		Tracked t = byName(itemName);
		if (t == null || amount <= 0 || Double.isNaN(unitPrice)) return;
		Deque<Double> q = purchases.computeIfAbsent(t.name.toLowerCase(Locale.ROOT), k -> new ArrayDeque<>());
		for (long i = 0; i < Math.min(amount, MAX_PURCHASES); i++) q.addLast(unitPrice);
		while (q.size() > MAX_PURCHASES) q.removeFirst();
	}

	/** G13 */
	public void onBuff(String effect, long now) {
		buffs.addLast(new Buff(effect, now));
		while (buffs.size() > 20) buffs.removeFirst();
	}

	/**
	 * Inventar-Stand (Item-ID → Anzahl, nur eigenes Inventar). @param screenOpen Menü/Container offen
	 * @param dropRecent Wurf-Taste in den letzten 10 Ticks
	 */
	public List<Used> onInventory(Map<String, Integer> counts, boolean screenOpen, boolean dropRecent, long now) {
		for (Tracked t : tracked) {
			if (t.id == null) continue;
			int cur = counts.getOrDefault(t.id, 0);
			Integer prev = lastCounts.put(t.id, cur);
			if (prev != null && cur < prev && !screenOpen && !dropRecent) pending.add(new Pending(t, prev - cur, now));
		}
		return resolve(now);
	}

	/** Offene Fälle auflösen (auch im Tick aufrufen). */
	public List<Used> resolve(long now) {
		List<Used> out = new ArrayList<>();
		for (Iterator<Pending> it = pending.iterator(); it.hasNext(); ) {
			Pending p = it.next();
			if (!p.t.needsBuff()) {
				it.remove();
				for (long i = 0; i < p.amount; i++) out.add(new Used(p.t.id, 1, nextPrice(p.t)));
				continue;
			}
			Buff b = takeBuff(p.t.effect, p.at);
			if (b != null) {
				it.remove();
				out.add(new Used(p.t.id, 1, nextPrice(p.t)));
			} else if (now - p.at > MATCH_MS) {
				it.remove();
			}
		}
		buffs.removeIf(b -> now - b.at > MATCH_MS * 2);
		return merge(out);
	}

	private static List<Used> merge(List<Used> in) {
		if (in.size() <= 1) return in;
		List<Used> out = new ArrayList<>();
		for (Used u : in) {
			Used last = out.isEmpty() ? null : out.getLast();
			if (last != null && last.id.equals(u.id) && (Double.compare(last.unitPrice, u.unitPrice) == 0)) {
				out.set(out.size() - 1, new Used(u.id, last.amount + 1, u.unitPrice));
			} else out.add(u);
		}
		return out;
	}

	private Buff takeBuff(String effect, long at) {
		for (Iterator<Buff> it = buffs.iterator(); it.hasNext(); ) {
			Buff b = it.next();
			if (b.effect.equalsIgnoreCase(effect) && Math.abs(b.at - at) <= MATCH_MS) {
				it.remove();
				return b;
			}
		}
		return null;
	}

	private double nextPrice(Tracked t) {
		if (t.name == null) return Double.NaN;
		Deque<Double> q = purchases.get(t.name.toLowerCase(Locale.ROOT));
		Double p = q == null ? null : q.pollFirst();
		return p == null ? Double.NaN : p;
	}

	/** Welt-/Serverwechsel: Inventar wird neu geladen → Basis vergessen. */
	public void resetInventory() {
		lastCounts.clear();
		pending.clear();
	}
}
