package dev.gardenprofit;

import dev.gardenprofit.config.Config;
import dev.gardenprofit.config.ConfigManager;
import dev.gardenprofit.config.LedgerStore;
import dev.gardenprofit.core.parse.Patterns;
import dev.gardenprofit.core.price.Valuer;
import dev.gardenprofit.core.track.GardenTracker;
import dev.gardenprofit.core.track.SessionManager;
import dev.gardenprofit.mc.ElectionService;
import dev.gardenprofit.mc.PriceService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Zentrale Objekte: Config, Preise, Tracker. Alles läuft im Client-Thread (Preise laden im Hintergrund). */
public final class GardenProfit {
	public static final String MOD_ID = "gardenprofit";
	public static final Logger LOG = LoggerFactory.getLogger("GardenProfit");
	public static final PriceService PRICES = new PriceService();
	public static final ElectionService ELECTION = new ElectionService();

	private static Config config;
	private static GardenTracker tracker;
	private static long lastSave;

	private GardenProfit() {
	}

	public static void init() {
		config = ConfigManager.loadConfig();
		var bad = Patterns.setOverrides(config.patterns);
		if (!bad.isEmpty()) LOG.warn("Ungültige eigene Muster ignoriert: {}", bad);
		long now = now();
		SessionManager sessions = new SessionManager(LedgerStore.loadSession(), LedgerStore.loadTotal(), now,
				config.newSessionMinutes * 60_000L);
		tracker = new GardenTracker(config, new Valuer(PRICES), sessions);
		tracker.consumables().setPurchases(LedgerStore.loadPurchases());
		tracker.flow().setKnown(LedgerStore.loadSackItems());
		PRICES.start();
	}

	public static Config config() {
		return config;
	}

	public static GardenTracker tracker() {
		return tracker;
	}

	public static long now() {
		return System.currentTimeMillis();
	}

	/** Einstellungen geändert: übernehmen und speichern. */
	public static void settingsChanged() {
		config.fill();
		tracker.applySettings();
		ConfigManager.saveConfig(config);
	}

	/** Alle 60 s aus dem Tick. */
	public static void maybeSave(long now) {
		if (now - lastSave < 60_000) return;
		saveAll();
	}

	public static void saveAll() {
		if (tracker == null) return;
		lastSave = now();
		try {
			var s = tracker.sessions();
			LedgerStore.save(s.realSession(), s.total());
			LedgerStore.savePurchases(tracker.consumables().purchases());
			LedgerStore.saveSackItems(tracker.flow().known());
		} catch (Exception e) {
			LOG.warn("Speichern fehlgeschlagen", e);
		}
	}
}
