package dev.gardenprofit.core.parse;

import dev.gardenprofit.core.text.Text;

import java.util.List;
import java.util.regex.Matcher;

/** G5/G16/G22: Purse, „in der Garden?“, Plotname und Brass aus den Sidebar-Zeilen. */
public final class SidebarParser {
	private SidebarParser() {
	}

	/** @param purse -1 = unbekannt; @param plot null = kein Plot (z. B. Barn) */
	public record Info(long purse, boolean inGarden, String plot, long brass) {
		public static final Info EMPTY = new Info(-1, false, null, -1);
	}

	public static Info parse(List<String> rawLines) {
		long purse = -1, brass = -1;
		boolean garden = false;
		String plot = null;
		for (String raw : rawLines) {
			String l = Text.clean(raw);
			Matcher m;
			if (purse < 0 && (m = Patterns.get("purse").matcher(l)).matches()) {
				purse = Patterns.number(m.group("purse"));
			} else if (!garden && (m = Patterns.get("garden").matcher(l)).matches()) {
				garden = true;
				plot = m.group("plot") == null ? null : m.group("plot").strip();
			} else if (brass < 0 && (m = Patterns.get("brass").matcher(l)).matches()) {
				brass = Patterns.number(m.group("brass"));
			}
		}
		return new Info(purse, garden, plot, brass);
	}
}
