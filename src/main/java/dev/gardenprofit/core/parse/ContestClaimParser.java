package dev.gardenprofit.core.parse;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * G11: Block „FARMING CONTEST REWARDS CLAIMED“ → Belohnungen. Zeilen nach „REWARDS“ werden gesammelt, bis eine Zeile
 * kein Belohnungsformat hat oder 1 s vergeht. Mehrere „»“-Zeilen (Sammel-Abholung) = mehrere Contests, eine Buchung.
 * Bücher: „1x Turbo-Cacti I Book“ → Bazaar-ID {@code ENCHANTMENT_TURBO_CACTI_1} (❓). Medaillen als MEDAL_GOLD/SILVER/BRONZE.
 */
public final class ContestClaimParser {
	public static final long TIMEOUT_MS = 1_000;
	private static final Pattern NAME_X = Pattern.compile("(?<item>.+?) x(?<amount>[\\d,]+)");
	private static final Pattern X_NAME = Pattern.compile("(?<amount>[\\d,]+)x (?<item>.+)");
	private static final Pattern PLUS = Pattern.compile("\\+(?<amount>[\\d,]+) (?<item>.+)");
	private static final Pattern MEDALS = Pattern.compile("(?<kind>gold|silver|bronze) medals?", Pattern.CASE_INSENSITIVE);
	private static final Pattern BOOK = Pattern.compile("(?<name>.+?) (?<level>[IVX]+)(?: Book)?");

	public record Claim(int contests, List<ItemAmount> rewards) {
	}

	private enum State { IDLE, HEADER, REWARDS }

	private State state = State.IDLE;
	private long lastLineAt;
	private int contests;
	private final List<ItemAmount> rewards = new ArrayList<>();

	/** Zeile verarbeiten (bereinigt). @return fertiger Block, sobald er endet */
	public Optional<Claim> onChat(String clean, long now) {
		Optional<Claim> done = flush(now);
		if (Patterns.get("contestClaimed").matcher(clean).matches()) {
			Optional<Claim> prev = done.isPresent() ? done : finish();
			state = State.HEADER;
			lastLineAt = now;
			return prev;
		}
		if (state == State.IDLE) return done;
		lastLineAt = now;
		if (state == State.HEADER) {
			if (Patterns.get("contestLine").matcher(clean).matches()) contests++;
			else if (Patterns.get("contestRewards").matcher(clean).matches()) state = State.REWARDS;
			return done;
		}
		ItemAmount ia = reward(clean);
		if (ia == RECOGNIZED_NO_VALUE) return done;
		if (ia == null) return finish();
		rewards.add(ia);
		return done;
	}

	/** Im Tick aufrufen: beendet einen Block nach 1 s ohne neue Zeile. */
	public Optional<Claim> flush(long now) {
		if (state == State.REWARDS && now - lastLineAt > TIMEOUT_MS) return finish();
		if (state == State.HEADER && now - lastLineAt > TIMEOUT_MS) reset();
		return Optional.empty();
	}

	private Optional<Claim> finish() {
		if (state != State.REWARDS) {
			reset();
			return Optional.empty();
		}
		Claim c = new Claim(Math.max(1, contests), List.copyOf(rewards));
		reset();
		return Optional.of(c);
	}

	private void reset() {
		state = State.IDLE;
		contests = 0;
		rewards.clear();
	}

	private static final ItemAmount RECOGNIZED_NO_VALUE = new ItemAmount("", 0);

	/** Eine Belohnungszeile → Item, {@link #RECOGNIZED_NO_VALUE} (Bits, Carnival Ticket) oder null (keine Belohnungszeile). */
	static ItemAmount reward(String l) {
		Matcher m = PLUS.matcher(l);
		if (m.matches()) {
			long n = Patterns.number(m.group("amount"));
			Matcher md = MEDALS.matcher(m.group("item"));
			if (md.matches()) return new ItemAmount("MEDAL_" + md.group("kind").toUpperCase(java.util.Locale.ROOT), n);
			return RECOGNIZED_NO_VALUE; // Bits, XP …
		}
		String item;
		long n;
		if ((m = NAME_X.matcher(l)).matches() || (m = X_NAME.matcher(l)).matches()) {
			item = m.group("item").strip();
			n = Patterns.number(m.group("amount"));
		} else {
			return null;
		}
		if (item.startsWith("Carnival Ticket")) return RECOGNIZED_NO_VALUE;
		if (item.startsWith("Turbo-")) return new ItemAmount(bookId(item), n);
		return new ItemAmount(item, n);
	}

	/** „Turbo-Cacti I Book“ → „ENCHANTMENT_TURBO_CACTI_1“ (❓ Bazaar-ID prüfen). */
	static String bookId(String item) {
		Matcher b = BOOK.matcher(item);
		if (!b.matches()) return item;
		String name = b.group("name").toUpperCase(java.util.Locale.ROOT).replace('-', '_').replace(' ', '_');
		int lvl = dev.gardenprofit.core.text.Numbers.roman(b.group("level"));
		return "ENCHANTMENT_" + name + "_" + Math.max(1, lvl);
	}
}
