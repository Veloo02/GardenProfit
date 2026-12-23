package dev.gardenprofit.core.track;

import dev.gardenprofit.core.price.Valuer;
import dev.gardenprofit.core.text.Fmt;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** T13: Zeilen des HUD-Panels mit Minecraft-Farbcodes (docs/HUD.md). Leere Zeilen und abgeschaltete Quellen fehlen. */
public final class PanelLines {
	private PanelLines() {
	}

	public static List<String> build(GardenTracker t, boolean simulating) {
		return build(t, simulating, null);
	}

	/** @param rows wenn nicht null: je Zeile die Quelle (oder null) – für den Hover-Tooltip im Inventar */
	public static List<String> build(GardenTracker t, boolean simulating, List<Source> rows) {
		List<String> out = lines(t, simulating, rows);
		if (rows != null) while (rows.size() < out.size()) rows.add(null);
		return out;
	}

	private static List<String> lines(GardenTracker t, boolean simulating, List<Source> src) {
		Settings st = t.settings();
		Valuer v = t.valuer();
		Ledger session = t.sessions().session(), total = t.sessions().total();
		Ledger rows = st.rowsShowTotal && !simulating ? total : session;
		List<String> out = new ArrayList<>();
		out.add("§e§lGarden Profit Tracker" + (simulating ? " §7(sim)" : ""));
		if (src != null) src.add(null);
		double pendingAll = 0; // vorläufig, bis die Sack-Meldung kommt
		for (Source s : Source.values()) {
			// eine Zeile je Quelle: Einnahmen minus Ausgaben (Farming+Bountiful, Pests+Sprays, Visitors+Items,
			// Composter+Input+Fuel; Nutzerwunsch 20.12.), grün ab 0, rot darunter; Aufteilung im Hover
			if (s.head() != s) continue;
			double pending = simulating ? 0 : t.pending(s);
			pendingAll += pending;
			double inc = pending, cost = 0;
			boolean any = pending > 0;
			for (Source m : Source.values()) {
				if (m.head() != s || !st.on(m)) continue;
				double val = rows.value(m, v);
				if (m.cost) cost += val;
				else inc += val;
				any |= rows.has(m);
			}
			if (!any || (Math.round(inc) == 0 && Math.round(cost) == 0)) continue;
			double net = inc - cost;
			long n = rows.count(s);
			String extra = switch (s) {
				case PESTS -> n > 0 ? " §8(" + n + (n == 1 ? " kill)" : " kills)") : "";
				case FINNEGAN -> n > 0 ? " §8(" + n + (n == 1 ? " kernel)" : " kernels)") : "";
				case VISITORS, CONSUMABLES -> n > 0 ? " §8(" + n + ")" : "";
				default -> "";
			};
			String c = net < -0.5 ? "§c" : "§a";
			// Zähler links beim Namen, Wert rechtsbündig wie alle anderen (Nutzerwunsch 20.12.)
			out.add(c + s.label + extra + "§7: " + c + (net < -0.5 ? "-" + Fmt.shortNumber(-net) : Fmt.shortNumber(net)));
			if (src != null) src.add(s);
		}
		if (t.noCultivating() && st.on(Source.BOUNTIFUL)) out.add("§cNo Cultivating – Bountiful not counted");
		double profit = session.profit(v, st::on) + pendingAll;
		double perHour = session.activeMs < 60_000 ? Double.NaN : profit / (session.activeMs / 3_600_000.0);
		// gleich gerundet wie die Quellenzeilen (Nutzerwunsch 20.12.)
		// Per Hour vor Session (Nutzerwunsch 20.12.)
		out.add("§eProfit Per Hour: §6" + (Double.isNaN(perHour) ? "–" : Fmt.shortNumber(perHour)));
		out.add("§eSession Profit: §6" + Fmt.shortNumber(profit));
		if (!simulating) out.add("§eTotal Profit: §6" + Fmt.shortNumber(total.profit(v, st::on) + pendingAll));
		return out;
	}

	/** Rechts in der Titelzeile: aktive Zeit, dazu STOPPED bzw. AFK (wie das Session-Panel in BlazeUtils). */
	public static String uptime(GardenTracker t, boolean simulating, long now) {
		long ms = t.sessions().session().activeMs;
		// Zeit hellblau wie „Pest Cooldown: 1m 29s“ (Nutzerwunsch 20.12.)
		if (t.stopped()) return "§cSTOPPED  §b" + Fmt.duration(ms);
		if (!simulating && t.inGarden() && t.afk(now)) return "§6AFK  §b" + Fmt.duration(ms);
		return "§b" + Fmt.duration(ms);
	}

	/** Hover im Inventar: die größten Posten einer Quelle (wie das Panel: Session bzw. Total laut E9). */
	public static List<String> tooltip(GardenTracker t, Source row, boolean simulating, int max) {
		Source s = row.head();
		Valuer v = t.valuer();
		Settings st = t.settings();
		Ledger l = st.rowsShowTotal && !simulating ? t.sessions().total() : t.sessions().session();
		List<Ledger.Line> income = new ArrayList<>(), costs = new ArrayList<>();
		for (Source m : Source.values()) {
			if (m.head() != s || !st.on(m)) continue;
			if (m == Source.BOUNTIFUL) {
				// Bountiful-Coins als eigener Posten in der Farming-Liste
				double b = l.value(Source.BOUNTIFUL, v);
				if (Math.round(b) != 0) income.add(new Ledger.Line(Source.BOUNTIFUL, "Bountiful", 0, b, true));
				continue;
			}
			(m.cost ? costs : income).addAll(l.breakdown(m, v));
		}
		Comparator<Ledger.Line> big = Comparator.comparingDouble((Ledger.Line x) -> -x.coins());
		income.sort(big);
		costs.sort(big);
		List<String> out = new ArrayList<>();
		out.add((s.cost ? "§c" : "§a") + s.label + " §8(" + (l == t.sessions().total() ? "total" : "session") + ")");
		if (s == Source.FINNEGAN) {
			List<String> perks = t.finnegan().perks(); // zwei je Zeile, sonst wird der Hover zu breit und damit klein
			for (int i = 0; i < perks.size(); i += 2) out.add("§7" + String.join(", ", perks.subList(i, Math.min(i + 2, perks.size()))));
		}
		if (!simulating && t.pending(s) > 0)
			out.add("§7Pending (sack update): §6" + Fmt.shortNumber(t.pending(s)));
		boolean split = !costs.isEmpty() && !s.cost;
		if (split) {
			double sum = 0;
			for (Ledger.Line x : income) sum += x.coins();
			out.add("§aProfit: §a" + Fmt.shortNumber(sum));
		}
		lines(out, income, v, false, max);
		if (split) {
			double sum = 0;
			for (Ledger.Line x : costs) sum += x.coins();
			out.add("§cCosts: §c-" + Fmt.shortNumber(sum));
		}
		lines(out, costs, v, true, split ? Math.max(3, max / 2) : max);
		if (income.isEmpty() && costs.isEmpty()) out.add("§8Nothing yet");
		return out;
	}

	private static void lines(List<String> out, List<Ledger.Line> items, Valuer v, boolean cost, int max) {
		for (int i = 0; i < Math.min(max, items.size()); i++) {
			Ledger.Line line = items.get(i);
			if (line.item() == null) {
				out.add("§7Coins: §6" + Fmt.shortNumber(line.coins()));
				continue;
			}
			if (line.source() == Source.BOUNTIFUL) {
				out.add("§7Bountiful coins: §6" + Fmt.shortNumber(line.coins()));
				continue;
			}
			out.add("§7" + Fmt.grouped(line.amount()) + "x §f" + v.displayName(line.item()) + "§7: " + (cost ? "§c-" : "§6")
					+ Fmt.shortNumber(line.coins()) + (line.known() ? "" : " §c?"));
		}
		if (items.size() > max) out.add("§8+" + (items.size() - max) + " more – /gp breakdown");
	}

	/** Fuel-Vergleich, günstigstes zuerst (Hover und Fenster am Composter). */
	public static List<String> fuelLines(Valuer v) {
		List<String> out = new ArrayList<>();
		for (Valuer.FuelPrice f : v.fuelRanking())
			out.add("§7" + f.item() + " §8(" + Fmt.shortNumber(f.fuel()) + ")§7: "
					+ (Double.isNaN(f.per1k()) ? "§8no Bazaar price" : "§6" + Fmt.shortNumber(f.per1k()) + " §8@ " + Fmt.shortNumber(f.price())));
		return out;
	}

	/** B3: Aufschlüsselung (für Chat und Menüseite), ohne Farbcodes-Abhängigkeit im Inhalt. */
	public static List<String> breakdown(GardenTracker t, boolean useTotal) {
		Settings st = t.settings();
		Valuer v = t.valuer();
		Ledger l = useTotal ? t.sessions().total() : t.sessions().session();
		List<String> out = new ArrayList<>();
		out.add("§e§l" + (useTotal ? "Total" : "Session") + " breakdown §7(active " + Fmt.duration(l.activeMs) + ")");
		for (Source s : Source.values()) {
			if (!st.on(s) || !l.has(s)) continue;
			double val = l.value(s, v);
			out.add((s.cost ? "§c" : "§a") + s.label + ": " + (s.cost ? "-" : "") + Fmt.shortNumber(val)
					+ (l.count(s) > 0 ? " §8(" + l.count(s) + ")" : ""));
			for (Ledger.Line line : l.breakdown(s, v)) {
				if (line.item() == null) {
					out.add("  §7Coins: §6" + Fmt.shortNumber(line.coins()));
					continue;
				}
				String name = v.displayName(line.item());
				String each = line.amount() > 0 && line.item() != null ? " §8@ " + Fmt.shortNumber(line.coins() / line.amount()) : "";
				out.add("  §7" + Fmt.grouped(line.amount()) + "x " + name + "§7: §6" + Fmt.shortNumber(line.coins()) + each
						+ (line.known() ? "" : " §c?"));
			}
		}
		out.add("§eProfit: §6" + Fmt.grouped(Math.round(l.profit(v, st::on))) + " coins");
		return out;
	}
}
