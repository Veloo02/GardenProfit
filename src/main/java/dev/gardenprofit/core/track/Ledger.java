package dev.gardenprofit.core.track;

import dev.gardenprofit.core.price.Valuer;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Kassenbuch (DATENMODELL §1): Summen je (Quelle, Item), keine Einzelbuchungen.
 * <ul>
 *   <li>{@code live = true} (Session): Einnahmen werden bei jeder Abfrage mit aktuellen Preisen bewertet.</li>
 *   <li>{@code live = false} (Total): jede Buchung wird beim Buchen mit dem aktuellen Preis eingefroren.</li>
 *   <li>Kosten und reine Coins sind immer eingefroren.</li>
 * </ul>
 * Felder sind schlicht gehalten, damit Gson die Klasse direkt speichern kann.
 */
public final class Ledger {
	/** Item-Schlüssel für reine Coins. */
	public static final String COINS = "";

	public boolean live;
	public long startedMs;
	public long lastActivityMs;
	public long activeMs;
	/** "QUELLE|item" → Menge. */
	public Map<String, Long> amounts = new LinkedHashMap<>();
	/** "QUELLE|item" → eingefrorene Coins (nur für eingefrorene Buchungen). */
	public Map<String, Double> frozen = new LinkedHashMap<>();
	/** "QUELLE|item" → tatsächlicher Verkaufserlös (Bazaar-Verkauf, immer fest). */
	public Map<String, Double> sold = new LinkedHashMap<>();
	/** Zähler je Quelle (Kills, Visitors, Sprays …). */
	public Map<String, Long> counts = new LinkedHashMap<>();

	public Ledger() {
	}

	public Ledger(boolean live, long now) {
		this.live = live;
		this.startedMs = now;
	}

	static String key(Source s, String item) {
		return s.name() + "|" + (item == null ? COINS : item);
	}

	/** Einnahme (Item-Menge). */
	public void addIncome(Source s, String item, long amount, Valuer v) {
		if (amount == 0 || s.cost) return;
		String k = key(s, item);
		amounts.merge(k, amount, Long::sum);
		if (!live || item == null) frozen.merge(k, amount * (item == null ? 1 : v.income(s, item)), Double::sum);
	}

	/** Einnahme zum echten Verkaufserlös (z. B. „[Bazaar] Sold 1x Pesterminator I for 3,373 coins!“). */
	public void addSold(Source s, String item, long amount, double coins) {
		if (amount <= 0 || s.cost) return;
		String k = key(s, item);
		amounts.merge(k, amount, Long::sum);
		if (sold == null) sold = new LinkedHashMap<>();
		sold.merge(k, coins, Double::sum);
	}

	/** Coins 1:1 (Bountiful, Pest-Coins). */
	public void addCoins(Source s, long coins) {
		if (coins == 0) return;
		String k = key(s, null);
		amounts.merge(k, coins, Long::sum);
		frozen.merge(k, (double) coins, Double::sum);
	}

	/** Kosten mit festem Stückpreis (wird eingefroren). */
	public void addCost(Source s, String item, long amount, double unitPrice) {
		if (amount == 0) return;
		String k = key(s, item);
		amounts.merge(k, amount, Long::sum);
		frozen.merge(k, amount * (Double.isNaN(unitPrice) ? 0 : unitPrice), Double::sum);
	}

	public void count(Source s, long n) {
		if (n != 0) counts.merge(s.name(), n, Long::sum);
	}

	public long count(Source s) {
		return counts.getOrDefault(s.name(), 0L);
	}

	/** Wert einer Quelle in Coins (Kosten positiv). */
	public double value(Source s, Valuer v) {
		double sum = 0;
		for (Line l : breakdown(s, v)) sum += l.coins();
		return sum;
	}

	public boolean has(Source s) {
		String prefix = s.name() + "|";
		for (String k : amounts.keySet()) if (k.startsWith(prefix)) return true;
		return count(s) > 0;
	}

	public double income(Valuer v, java.util.function.Predicate<Source> on) {
		double sum = 0;
		for (Source s : Source.values()) if (!s.cost && on.test(s)) sum += value(s, v);
		return sum;
	}

	public double costs(Valuer v, java.util.function.Predicate<Source> on) {
		double sum = 0;
		for (Source s : Source.values()) if (s.cost && on.test(s)) sum += value(s, v);
		return sum;
	}

	public double profit(Valuer v, java.util.function.Predicate<Source> on) {
		return income(v, on) - costs(v, on);
	}

	/** Profit pro Stunde über die aktive Zeit; NaN unter 60 s. */
	public double perHour(Valuer v, java.util.function.Predicate<Source> on) {
		if (activeMs < 60_000) return Double.NaN;
		return profit(v, on) * 3_600_000d / activeMs;
	}

	/** Eine Zeile der Aufschlüsselung. */
	public record Line(Source source, String item, long amount, double coins, boolean known) {
	}

	/** Aufschlüsselung je Quelle, größter Wert zuerst. */
	public List<Line> breakdown(Source s, Valuer v) {
		List<Line> out = new ArrayList<>();
		String prefix = s.name() + "|";
		for (Map.Entry<String, Long> e : amounts.entrySet()) {
			if (!e.getKey().startsWith(prefix)) continue;
			String item = e.getKey().substring(prefix.length());
			Double f = frozen.get(e.getKey());
			boolean useFrozen = f != null && (!live || s.cost || item.isEmpty());
			Double fix = sold == null ? null : sold.get(e.getKey());
			double coins = fix != null ? fix : useFrozen ? f : e.getValue() * v.income(s, item);
			boolean known = item.isEmpty() || coins != 0 || v.known(item);
			out.add(new Line(s, item.isEmpty() ? null : item, e.getValue(), coins, known));
		}
		out.sort(Comparator.comparingDouble((Line l) -> -l.coins()));
		return out;
	}

	public boolean isEmpty() {
		return amounts.isEmpty() && counts.isEmpty();
	}
}
