package dev.gardenprofit.core.track;

import dev.gardenprofit.core.price.BrassMode;
import dev.gardenprofit.core.price.PriceMode;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Einstellungen E1–E11 (ohne Minecraft). Die Config erbt davon und ergänzt HUD-Position und Muster. */
public class Settings {
	/** E1 */
	public boolean enabled = true;
	/** E2 */
	public PriceMode priceSource = PriceMode.SELL_OFFER;
	/** E3: Quelle an/aus (fehlt = an). */
	public Map<Source, Boolean> sources = new EnumMap<>(Source.class);
	/** E4 */
	public boolean deductCosts = true;
	/** E5 */
	public BrassMode brassMode = BrassMode.AUTO;
	public double brassCustom = 0;
	/** Stand der Einstellungen (Migrationen). 1: Brass zählt wieder als Green Thumb (0.2.9). */
	public int settingsVersion = 0;
	/** E6 */
	public boolean countMedals = false;
	/** E13: Spray-Köder (Plant Matter, Compost, Jelly …) beim Profit ignorieren */
	public boolean ignoreSprayItems = true;
	/** Bazaar-Steuer in % (nur config.json, Standard 1 % wie „Sell Sacks Now“; ohne Bazaar-Flipper-Upgrade 1,25) */
	public double bazaarTaxPercent = 1.0;
	/** E7 */
	public int afkSeconds = 60;
	/** E8 (0 = nie automatisch) */
	public int newSessionMinutes = 30;
	/** E9: Quellenzeilen für Total statt Session */
	public boolean rowsShowTotal = false;
	/** E10 */
	public boolean onlyInGarden = true;
	/** Greenhouse: Anzahl Plots (1–3) und ihre Namen wie in der Sidebar „Plot - 4“ (/gp greenhouse, Nutzerwunsch 20.12.) */
	public int greenhousePlotCount = 1;
	public List<String> greenhousePlots = new java.util.ArrayList<>();

	/** Ist dieser Sidebar-Plot ein Greenhouse-Plot? */
	public boolean greenhousePlot(String plot) {
		if (plot == null || greenhousePlots == null) return false;
		String p = plot.strip();
		for (int i = 0; i < Math.min(greenhousePlotCount, greenhousePlots.size()); i++) {
			String g = greenhousePlots.get(i);
			if (g != null && !g.isBlank() && g.strip().equalsIgnoreCase(p)) return true;
		}
		return false;
	}

	/** E11 */
	public List<ConsumableWatcher.Tracked> consumables = ConsumableWatcher.defaults();

	/** Quelle aktiv? Kosten folgen ihrer Einnahmequelle (Visitor items ↔ Visitors) und E4. */
	public boolean on(Source s) {
		if (s.cost && !deductCosts) return false;
		Source p = s.parent();
		if (p != s && !sources.getOrDefault(p, true)) return false;
		return sources.getOrDefault(s, true);
	}

	/** Nach dem Laden fehlende Werte ergänzen. */
	public void fill() {
		if (priceSource == null) priceSource = PriceMode.SELL_OFFER;
		if (brassMode == null) brassMode = BrassMode.AUTO;
		if (settingsVersion < 1) {
			if (brassMode == BrassMode.OFF) brassMode = BrassMode.AUTO;
			settingsVersion = 1;
		}
		if (sources == null) sources = new EnumMap<>(Source.class);
		if (consumables == null) consumables = ConsumableWatcher.defaults();
		if (greenhousePlots == null) greenhousePlots = new java.util.ArrayList<>();
		greenhousePlotCount = Math.max(1, Math.min(3, greenhousePlotCount));
		consumables = new ArrayList<>(consumables);
		consumables.removeIf(t -> t == null || t.id == null || t.id.isBlank());
		afkSeconds = Math.max(10, afkSeconds);
		newSessionMinutes = Math.max(0, newSessionMinutes);
	}
}
