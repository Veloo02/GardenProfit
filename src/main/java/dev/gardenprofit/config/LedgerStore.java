package dev.gardenprofit.config;

import com.google.gson.reflect.TypeToken;
import dev.gardenprofit.core.track.Ledger;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;

/** T14: total.json, session.json und gemerkte Kaufpreise (purchases.json), atomar gespeichert. */
public final class LedgerStore {
	private LedgerStore() {
	}

	public static Ledger loadTotal() {
		return ConfigManager.read(ConfigManager.dataDir().resolve("total.json"), Ledger.class);
	}

	public static Ledger loadSession() {
		return ConfigManager.read(ConfigManager.dataDir().resolve("session.json"), Ledger.class);
	}

	public static void save(Ledger session, Ledger total) {
		if (total != null) ConfigManager.save(ConfigManager.dataDir().resolve("total.json"), total);
		if (session != null) ConfigManager.save(ConfigManager.dataDir().resolve("session.json"), session);
	}

	public static Map<String, Deque<Double>> loadPurchases() {
		Path f = ConfigManager.dataDir().resolve("purchases.json");
		if (!Files.exists(f)) return null;
		try {
			return ConfigManager.GSON.fromJson(Files.readString(f, StandardCharsets.UTF_8),
					new TypeToken<Map<String, ArrayDeque<Double>>>() {
					}.getType());
		} catch (Exception e) {
			return null;
		}
	}

	/** Gelernte Sack-Items (Name → Sack), damit sie auch im Inventar zählen. */
	public static Map<String, String> loadSackItems() {
		Path f = ConfigManager.dataDir().resolve("sackitems.json");
		if (!Files.exists(f)) return null;
		try {
			return ConfigManager.GSON.fromJson(Files.readString(f, StandardCharsets.UTF_8), new TypeToken<Map<String, String>>() {
			}.getType());
		} catch (Exception e) {
			return null;
		}
	}

	public static void saveSackItems(Map<String, String> m) {
		ConfigManager.save(ConfigManager.dataDir().resolve("sackitems.json"), m);
	}

	public static void savePurchases(Map<String, Deque<Double>> p) {
		ConfigManager.save(ConfigManager.dataDir().resolve("purchases.json"), p);
	}
}
