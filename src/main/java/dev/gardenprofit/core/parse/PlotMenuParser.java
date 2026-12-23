package dev.gardenprofit.core.parse;

import dev.gardenprofit.core.text.Text;

import java.util.ArrayList;
import java.util.List;

/**
 * Greenhouse-Plots aus dem Plot-Menü (Desk → „Configure Plots“) lesen: Items „Plot - 4“, deren Lore
 * eine Greenhouse-Zeile hat. ❓ Titel und Lore-Wortlaut ungeprüft → Muster in config.json änderbar, Dump.
 */
public final class PlotMenuParser {
	private PlotMenuParser() {
	}

	/** Ein Slot: Anzeigename und Lore (mit oder ohne §-Codes). */
	public record Slot(String name, List<String> lore) {
	}

	/**
	 * @return Greenhouse-Plots in Menü-Reihenfolge, null wenn das kein Plot-Menü ist, keiner gefunden wurde oder mehr als
	 * 3 passen (mehr Greenhouses gibt es nicht – dann steht das Wort dort nur allgemein in der Lore)
	 */
	public static List<String> greenhousePlots(String title, List<Slot> slots) {
		if (title == null || !Patterns.get("plotMenu").matcher(Text.clean(title).strip()).matches()) return null;
		List<String> out = new ArrayList<>();
		for (Slot s : slots) {
			var m = Patterns.get("plotItem").matcher(Text.clean(s.name()).strip());
			if (!m.matches()) continue;
			for (String l : s.lore()) {
				if (Patterns.get("greenhouseLore").matcher(Text.clean(l).strip()).matches()) {
					String p = m.group("plot").strip();
					if (!out.contains(p)) out.add(p);
					break;
				}
			}
		}
		return out.isEmpty() || out.size() > 3 ? null : out;
	}
}
