package dev.gardenprofit.core.track;

import dev.gardenprofit.core.crop.CropType;
import dev.gardenprofit.core.parse.Patterns;
import dev.gardenprofit.core.parse.SackChangeParser;
import dev.gardenprofit.core.parse.SackChangeParser.Change;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Item-Zugänge über Sacks + Inventar (Nutzerwunsch 20.12.: „alles über Sacks, aber manche Items gehen ins Inventar“).
 * Regeln: DATENMODELL §6a.
 * <ul>
 *   <li><b>Sack-Meldung</b> (G12): „+“-Zeilen der gezählten Sacks sind Zugänge. Davon abgezogen wird, was man kurz vorher
 *   im Sack-Menü aus dem Inventar eingelagert hat. „-“-Zeilen heben Inventar-Zugänge desselben Items auf (Herausholen, /gfs).</li>
 *   <li><b>Inventar</b>: Zugang bekannter Sack-Items ohne offenes Menü → wird {@link #HOLD_MS} zurückgehalten
 *   (die Sack-Meldung kommt bis zu 30 s später) und dann gezählt. Abgang ohne Menü (Compactor, Wegwerfen) → Minus.</li>
 *   <li><b>Erwartungen</b> aus dem Chat (Pest-Drop, Rare Crop, Crop Fever, Visitor/Contest): ordnen den Zugang einer Quelle zu.
 *   Kommt das Item nicht an (Pet, Stash …), wird nach {@link #EXPECT_MS} aus dem Chat gebucht. Visitor/Contest sind schon gebucht
 *   → passende Zugänge werden verschluckt.</li>
 * </ul>
 */
public final class ItemFlow {
	public static final long HOLD_MS = 35_000, EXPECT_MS = 45_000, TRANSFER_MS = 40_000, SETTLE_MS = 1_000;

	/** Bucht eine (auch negative) Item-Menge. */
	public interface Booker {
		void book(Source s, String item, long amount);
	}

	private static final class Pending {
		final Source source;
		final String item, key;
		long left;
		final long until;
		final boolean book;

		Pending(Source source, String item, long left, long until, boolean book) {
			this.source = source;
			this.item = item;
			this.key = norm(item);
			this.left = left;
			this.until = until;
			this.book = book;
		}
	}

	/** Drops, die in keinen Sack gehen, aber immer zählen (Nutzer 20.12.): Name → Quelle. */
	static final Map<String, Source> ALWAYS = Map.of(
			"overclocker 3000", Source.PESTS,
			"tool exp capsule", Source.FARMING,
			"rarefinder chip", Source.FARMING,
			"quickdraw chip", Source.FARMING,
			"bookworm's favorite book", Source.PESTS,
			"clipped wings", Source.PESTS,
			"chirping stereo", Source.PESTS);

	private final Booker booker;
	private long lastMenuAt = Long.MIN_VALUE / 4;
	private final List<Pending> expected = new ArrayList<>();
	/** Inventar-Zugänge in der Wartezeit (source = null). */
	private final List<Pending> held = new ArrayList<>();
	/** Im Sack-Menü aus dem Inventar eingelagert (source = null). */
	private final List<Pending> transferred = new ArrayList<>();
	/** Aus dem Sack genommen (Minus-Zeile ohne Menü): wartet auf den passenden Inventar-Zugang, sonst Verlust. */
	private final List<Pending> withdrawn = new ArrayList<>();
	/** Gelernte Sack-Items: Name (klein) → Sack. */
	private final Map<String, String> known = new LinkedHashMap<>();

	private Map<String, Long> base;
	private Map<String, Long> openBase;
	private boolean menuWasOpen, sackMenu;
	private long settleUntil;

	public ItemFlow(Booker booker) {
		this.booker = booker;
	}

	static String norm(String item) {
		return item.toLowerCase(Locale.ROOT);
	}

	// ------------------------------------------------------------------ gelernte Items

	public Map<String, String> known() {
		return known;
	}

	public void setKnown(Map<String, String> m) {
		known.clear();
		if (m != null) m.forEach((k, v) -> {
			if (k != null && v != null) known.put(norm(k), v);
		});
	}

	/** Zählt ein Inventar-Item? Gelerntes Sack-Item, Crop oder gerade erwartet. */
	public boolean tracked(String item) {
		if (item == null || item.isEmpty()) return false;
		if (known.containsKey(norm(item)) || ALWAYS.containsKey(norm(item)) || CropType.isFarmItem(item)) return true;
		for (Pending p : expected) if (p.key.equals(norm(item))) return true;
		return false;
	}

	/** Standardquelle eines Items: Agronomy Sack und Crops → Farming, sonst Pests. */
	public Source defaultSource(String item, String sack) {
		String s = sack != null ? sack : known.get(norm(item));
		if (s != null) return SackChangeParser.farming(s) ? Source.FARMING : Source.PESTS;
		Source fixed = ALWAYS.get(norm(item));
		if (fixed != null) return fixed;
		return CropType.isFarmItem(item) ? Source.FARMING : Source.PESTS;
	}

	// ------------------------------------------------------------------ Eingänge

	/**
	 * Chat hat ein Item angekündigt. @param book true = wird erst hier gebucht (Pests, Rare Crop, Crop Fever),
	 * false = schon anderswo gebucht, passenden Zugang nur verschlucken (Visitor, Contest)
	 */
	public void expect(Source s, String item, long amount, boolean book, long now) {
		if (item == null || amount <= 0) return;
		expected.add(new Pending(s, item, amount, now + EXPECT_MS, book));
	}

	/** G12 ohne Zeitfenster (30 s). */
	public void onSack(List<Change> changes, boolean active, long now) {
		onSack(changes, active, 30_000, now);
	}

	/**
	 * G12. @param active in der Garden (oder gerade erst verlassen) – sonst nur lernen
	 * @param windowMs Zeitraum der Meldung („Last 28s.“)
	 */
	public void onSack(List<Change> changes, boolean active, long windowMs, long now) {
		// Menü im Zeitraum offen → Abgänge sind Umlagern/Visitor/Bazaar/Composter (eigene Regeln), kein Verlust
		boolean menuInWindow = now - lastMenuAt <= windowMs + SETTLE_MS;
		// Selbst-Pressen des Enchanted Agronomy Sack (+118 Enchanted Wheat ↔ -18,880 Wheat) immer verrechnen,
		// auch wenn im Zeitraum ein Menü offen war (Dump 20.12.: sonst 55k Wheat zu viel)
		Map<CropType, Long> compacted = new EnumMap<>(CropType.class);
		for (Change c : changes) {
			CropType from = compactedFrom(c.item());
			if (from != null && c.delta() > 0 && SackChangeParser.tracked(c.sack()))
				compacted.merge(from, c.delta() * from.enchantedFactor, Long::sum);
		}
		for (Change c : changes) {
			if (!SackChangeParser.tracked(c.sack())) continue;
			known.put(norm(c.item()), c.sack());
			if (!active) continue;
			if (c.delta() < 0) {
				// Sack presst selbst (-640 Wheat, +4 Enchanted Wheat) bzw. /gfs ins Inventar → Minus verrechnen
				long loss = c.delta();
				CropType raw = rawCrop(c.item());
				long credit = raw != null ? compacted.getOrDefault(raw, 0L) : 0;
				if (credit > 0) {
					long pressed = Math.min(-loss, credit);
					compacted.put(raw, credit - pressed);
					booker.book(defaultSource(c.item(), c.sack()), bookKey(c.item()), -pressed);
					loss += pressed;
				}
				if (loss < 0 && !menuInWindow) {
					// Sack → Inventar (Dump 20.12.: 6 Vinyls herausgenommen, Panel zeigte kurz 300k weniger):
					// schon im Inventar wartende Zugänge aufheben, Rest auf den Zugang warten lassen
					loss += take(held, c.item(), -loss, now);
					if (loss < 0) withdrawn.add(new Pending(defaultSource(c.item(), c.sack()), c.item(), -loss, now + TRANSFER_MS, true));
				}
				continue;
			}
			long n = c.delta() - take(transferred, c.item(), c.delta(), now);
			if (n > 0) gain(c.item(), n, defaultSource(c.item(), c.sack()), now);
		}
	}

	/**
	 * Eigenes Inventar (Anzeigename → Anzahl, alle Items). @param menuOpen ein Container-Menü ist offen
	 * @param menuTitle Titel des Menüs (für Sack-Menü)
	 */
	public void onInventory(Map<String, Long> counts, boolean menuOpen, String menuTitle, long now) {
		if (menuOpen) lastMenuAt = now;
		if (base == null) {
			base = counts;
			return;
		}
		if (menuOpen) {
			if (!menuWasOpen) {
				menuWasOpen = true;
				openBase = base;
				sackMenu = menuTitle != null && Patterns.get("sackMenu").matcher(menuTitle).matches();
			}
			base = counts;
			return;
		}
		if (menuWasOpen) {
			menuWasOpen = false;
			if (sackMenu && openBase != null) {
				for (Map.Entry<String, Long> e : openBase.entrySet()) {
					long out = e.getValue() - counts.getOrDefault(e.getKey(), 0L);
					if (out > 0 && tracked(e.getKey())) transferred.add(new Pending(null, e.getKey(), out, now + TRANSFER_MS, false));
				}
			}
			openBase = null;
			settleUntil = now + SETTLE_MS;
		}
		if (now < settleUntil) {
			base = counts;
			return;
		}
		Set<String> keys = new HashSet<>(base.keySet());
		keys.addAll(counts.keySet());
		for (String k : keys) {
			long d = counts.getOrDefault(k, 0L) - base.getOrDefault(k, 0L);
			if (d == 0 || !tracked(k)) continue;
			if (d > 0) d -= take(withdrawn, k, d, now);
			if (d > 0) held.add(new Pending(null, k, d, now + HOLD_MS, false));
			else if (CropType.isFarmItem(k)) booker.book(defaultSource(k, null), bookKey(k), d); // Compactor: −160 Crops, +1 Enchanted
			// Drops, die später benutzt/verkauft/weggeworfen werden (Overclocker aufs Tool, Capsule), bleiben Profit (Nutzer 20.12.);
			// landet das Item im Sack, wird der Sack-Zugang verschluckt
			else transferred.add(new Pending(null, k, -d, now + TRANSFER_MS, false));
		}
		base = counts;
	}

	/** Jeden Tick: zurückgehaltene Inventar-Zugänge zählen, abgelaufene Erwartungen aus dem Chat buchen. */
	public void tick(long now) {
		for (Iterator<Pending> it = held.iterator(); it.hasNext(); ) {
			Pending p = it.next();
			if (p.left <= 0) {
				it.remove();
			} else if (p.until <= now) {
				it.remove();
				gain(p.item, p.left, defaultSource(p.item, null), now);
			}
		}
		for (Iterator<Pending> it = expected.iterator(); it.hasNext(); ) {
			Pending p = it.next();
			if (p.left <= 0) {
				it.remove();
			} else if (p.until <= now) {
				it.remove();
				if (p.book) booker.book(p.source, bookKey(p.item), p.left);
			}
		}
		transferred.removeIf(p -> p.left <= 0 || p.until <= now);
		for (Iterator<Pending> it = withdrawn.iterator(); it.hasNext(); ) {
			Pending p = it.next();
			if (p.left <= 0) {
				it.remove();
			} else if (p.until <= now) {
				it.remove();
				// nie im Inventar angekommen: nur Crops sind wirklich weg, andere Drops bleiben Profit (z. B. Köder fürs Sprayen)
				if (CropType.isFarmItem(p.item)) booker.book(p.source, bookKey(p.item), -p.left);
			}
		}
	}

	public void clearPending() {
		expected.clear();
		held.clear();
		transferred.clear();
		withdrawn.clear();
		base = null;
	}

	/** Welt-/Serverwechsel: Inventar neu einlesen (Erwartungen und Wartende bleiben). */
	public void resetInventory() {
		base = null;
		openBase = null;
		menuWasOpen = false;
	}

	// ------------------------------------------------------------------ intern

	/** Zugang: zuerst Erwartungen bedienen, Rest auf die Standardquelle. */
	private void gain(String item, long amount, Source fallback, long now) {
		String k = norm(item);
		long left = amount;
		for (Pending p : expected) {
			if (left <= 0) break;
			if (p.left <= 0 || p.until <= now || !p.key.equals(k)) continue;
			long t = Math.min(p.left, left);
			p.left -= t;
			left -= t;
			if (p.book) booker.book(p.source, bookKey(item), t);
		}
		if (left > 0) booker.book(fallback, bookKey(item), left);
	}

	/** Bis zu {@code amount} aus der Liste abziehen. @return abgezogen */
	private static long take(List<Pending> list, String item, long amount, long now) {
		String k = norm(item);
		long left = amount;
		for (Pending p : list) {
			if (left <= 0) break;
			if (p.left <= 0 || p.until <= now || !p.key.equals(k)) continue;
			long t = Math.min(p.left, left);
			p.left -= t;
			left -= t;
		}
		return amount - left;
	}

	/** Buchungsschlüssel: Crops als Item-ID (Bewertung mit Enchanted-Form), sonst Anzeigename wie im Spiel. */
	/** „Enchanted Wheat“ → WHEAT (Sack presst daraus), sonst null. */
	static CropType compactedFrom(String item) {
		if (item == null) return null;
		String id = item.toUpperCase(Locale.ROOT).replace(' ', '_');
		id = switch (id) {
			case "ENCHANTED_COCOA_BEANS" -> "ENCHANTED_COCOA";
			case "ENCHANTED_NETHER_WART" -> "ENCHANTED_NETHER_STALK";
			case "ENCHANTED_MELON_SLICE" -> "ENCHANTED_MELON";
			default -> id;
		};
		for (CropType c : CropType.values()) if (id.equals(c.enchantedId)) return c;
		return null;
	}

	/** Roh-Crop aus der Sack-Zeile („Wheat“, „Melon Slice“) oder null. */
	static CropType rawCrop(String item) {
		if ("Melon Slice".equalsIgnoreCase(item)) return CropType.MELON;
		return CropType.byLabel(item);
	}

	private String bookKey(String item) {
		CropType c = CropType.byLabel(item);
		return c != null ? c.itemId : item;
	}
}
