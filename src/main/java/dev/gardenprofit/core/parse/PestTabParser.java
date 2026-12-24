package dev.gardenprofit.core.parse;

import dev.gardenprofit.core.text.Text;

import java.util.List;
import java.util.regex.Matcher;

/**
 * G28: Pests-Widget der Tab-Liste („Cooldown: 3m 29s“, „Spray: Plant Matter (9m)“, „Plots: 4, 12“, „Alive: 0“).
 * Die Zeiten rechnet Hypixel selbst (Finnegan, Pest Vest usw. stecken schon drin). Die Reihenfolge der Zeilen ist egal.
 */
public final class PestTabParser {
	private PestTabParser() {
	}

	/**
	 * @param alive lebende Pests, -1 = Widget nicht gesehen @param plots Plots mit Pests
	 * @param cooldown „3m 29s“, „READY“, „MAX PESTS“ oder null @param spray Köder auf dem aktuellen Plot, „None“ oder null
	 * @param sprayLeft Restzeit („9m“) oder null
	 */
	public record Info(int alive, List<String> plots, String cooldown, String spray, String sprayLeft) {
		public static final Info EMPTY = new Info(-1, List.of(), null, null, null);

		public boolean sprayed() {
			return spray != null && !spray.equalsIgnoreCase("None");
		}
	}

	public static Info parse(List<String> tabLines) {
		int alive = -1;
		List<String> plots = List.of();
		String cooldown = null, spray = null, left = null;
		for (String raw : tabLines) {
			String l = Text.clean(raw);
			Matcher m;
			if (alive < 0 && (m = Patterns.get("tabPestsAlive").matcher(l)).matches()) alive = (int) Patterns.number(m.group("n"));
			else if (plots.isEmpty() && (m = Patterns.get("tabPestPlots").matcher(l)).matches()) plots = List.of(m.group("plots").strip().split("\\s*,\\s*"));
			else if (cooldown == null && (m = Patterns.get("tabPestCooldown").matcher(l)).matches()) cooldown = m.group("t").strip();
			else if (spray == null && (m = Patterns.get("tabSpray").matcher(l)).matches()) {
				spray = m.group("item").strip();
				left = m.group("left");
			}
		}
		return new Info(alive, plots, cooldown, spray, left);
	}
}
