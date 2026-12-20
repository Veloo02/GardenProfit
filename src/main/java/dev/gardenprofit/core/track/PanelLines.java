package dev.gardenprofit.core.track;

import dev.gardenprofit.core.price.Valuer;
import dev.gardenprofit.core.text.Fmt;

import java.util.ArrayList;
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
		double pending = simulating ? 0 : t.pendingFarming(); // vorläufig, bis die Sack-Meldung kommt
		for (Source s : Source.values()) {
			// Bountiful steckt in der Farming-Zeile (Nutzerwunsch 20.12.), Aufschlüsselung im Hover
			if (s == Source.BOUNTIFUL) continue;
			boolean bountiful = s == Source.FARMING && st.on(Source.BOUNTIFUL);
			if (!st.on(s) && !bountiful) continue;
			double val = (st.on(s) ? rows.value(s, v) : 0) + (s == Source.FARMING ? pending : 0)
					+ (bountiful ? rows.value(Source.BOUNTIFUL, v) : 0);
			long n = rows.count(s);
			if (!s.cost) {
				if (Math.round(val) == 0) continue;
				String extra = switch (s) {
					case PESTS -> n > 0 ? " §8(" + n + (n == 1 ? " kill)" : " kills)") : "";
					case VISITORS -> n > 0 ? " §8(" + n + ")" : "";
					default -> "";
				};
				// Zähler links beim Namen, Wert rechtsbündig wie alle anderen (Nutzerwunsch 20.12.)
				out.add("§a" + s.label + extra + "§7: §a" + Fmt.shortNumber(val)); // Einnahmen grün, Ausgaben rot (Nutzerwunsch)
				if (src != null) src.add(s);
			} else if (s == Source.COMPOSTER_INPUT) {
				if (val > 0) {
					out.add("§cComposter input§7: §c-" + Fmt.shortNumber(val));
					if (src != null) src.add(s);
				}
			} else if (n > 0) {
				// Anzahl links, Kosten rechtsbündig (wie Pests/Visitors)
				out.add("§c" + s.label + " §8(" + n + ")§7: §c-" + Fmt.shortNumber(val)); // Ausgaben rot (Nutzerwunsch)
				if (src != null) src.add(s);
			}
		}
		if (t.noCultivating() && st.on(Source.BOUNTIFUL)) out.add("§cNo Cultivating – Bountiful not counted");
		double profit = session.profit(v, st::on) + pending;
		double perHour = session.activeMs < 60_000 ? Double.NaN : profit / (session.activeMs / 3_600_000.0);
		// gleich gerundet wie die Quellenzeilen (Nutzerwunsch 20.12.)
		out.add("§eSession Profit: §6" + Fmt.shortNumber(profit));
		out.add("§eProfit Per Hour: §6" + (Double.isNaN(perHour) ? "–" : Fmt.shortNumber(perHour)));
		if (!simulating) out.add("§eTotal Profit: §6" + Fmt.shortNumber(total.profit(v, st::on) + pending));
		return out;
	}

	/** Rechts in der Titelzeile: aktive Zeit, dazu STOPPED bzw. AFK (wie das Session-Panel in BlazeUtils). */
	public static String uptime(GardenTracker t, boolean simulating, long now) {
		long ms = t.sessions().session().activeMs;
		if (t.stopped()) return "§cSTOPPED  §7" + Fmt.duration(ms);
		if (!simulating && t.inGarden() && t.afk(now)) return "§6AFK  §7" + Fmt.duration(ms);
		return "§7" + Fmt.duration(ms);
	}

	/** Hover im Inventar: die größten Posten einer Quelle (wie das Panel: Session bzw. Total laut E9). */
	public static List<String> tooltip(GardenTracker t, Source s, boolean simulating, int max) {
		Valuer v = t.valuer();
		Ledger l = t.settings().rowsShowTotal && !simulating ? t.sessions().total() : t.sessions().session();
		List<Ledger.Line> items = new ArrayList<>(t.settings().on(s) ? l.breakdown(s, v) : List.of());
		if (s == Source.FARMING && t.settings().on(Source.BOUNTIFUL)) {
			// Bountiful-Coins als eigener Posten in der Farming-Liste
			double b = l.value(Source.BOUNTIFUL, v);
			if (Math.round(b) != 0) items.add(new Ledger.Line(Source.BOUNTIFUL, "Bountiful", 0, b, true));
			items.sort(java.util.Comparator.comparingDouble((Ledger.Line x) -> -x.coins()));
		}
		List<String> out = new ArrayList<>();
		out.add((s.cost ? "§c" : "§a") + s.label + " §8(" + (l == t.sessions().total() ? "total" : "session") + ")");
		if (s == Source.FARMING && !simulating && t.pendingFarming() > 0)
			out.add("§7Pending (sack update): §6" + Fmt.shortNumber(t.pendingFarming()));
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
			out.add("§7" + Fmt.grouped(line.amount()) + "x §f" + v.displayName(line.item()) + "§7: " + (s.cost ? "§c-" : "§6")
					+ Fmt.shortNumber(line.coins()) + (line.known() ? "" : " §c?"));
		}
		if (items.size() > max) out.add("§8+" + (items.size() - max) + " more – /gp breakdown");
		if (items.isEmpty()) out.add("§8Nothing yet");
		if (s == Source.COMPOSTER || s == Source.COMPOSTER_INPUT || s == Source.COMPOSTER_FUEL) {
			// Welches Fuel ist am günstigsten zu kaufen? (Nutzerwunsch 20.12.)
			out.add("§eCheapest fuel §8(Instant Buy, per 1k fuel)");
			for (Valuer.FuelPrice f : v.fuelRanking())
				out.add("§7" + f.item() + " §8(" + Fmt.shortNumber(f.fuel()) + ")§7: "
						+ (Double.isNaN(f.per1k()) ? "§8no Bazaar price" : "§6" + Fmt.shortNumber(f.per1k()) + " §8@ " + Fmt.shortNumber(f.price())));
		}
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
