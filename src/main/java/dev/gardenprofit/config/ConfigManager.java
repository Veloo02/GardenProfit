package dev.gardenprofit.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import dev.gardenprofit.GardenProfit;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/**
 * JSON lesen/schreiben (aus BlazeUtils). Schreiben über Temp-Datei + atomares Umbenennen;
 * kaputte Dateien werden als *.broken gesichert und durch Standardwerte ersetzt – das Spiel crasht nie.
 */
public final class ConfigManager {
	public static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping()
			.serializeSpecialFloatingPointValues().setStrictness(com.google.gson.Strictness.LENIENT).create();

	private ConfigManager() {
	}

	/** config/gardenprofit/ */
	public static Path dataDir() {
		Path p = FabricLoader.getInstance().getConfigDir().resolve("gardenprofit");
		try {
			Files.createDirectories(p);
		} catch (IOException e) {
			GardenProfit.LOG.warn("Konnte {} nicht anlegen", p, e);
		}
		return p;
	}

	public static Config loadConfig() {
		Path file = dataDir().resolve("config.json");
		Config cfg = read(file, Config.class);
		if (cfg == null) cfg = new Config();
		cfg.fill();
		save(file, cfg);
		return cfg;
	}

	public static void saveConfig(Config cfg) {
		save(dataDir().resolve("config.json"), cfg);
	}

	public static <T> T read(Path file, Class<T> type) {
		if (!Files.exists(file)) return null;
		try {
			return GSON.fromJson(Files.readString(file, StandardCharsets.UTF_8), type);
		} catch (Exception e) {
			GardenProfit.LOG.warn("Datei {} ist beschädigt – wird gesichert und neu angelegt", file, e);
			try {
				Files.copy(file, file.resolveSibling(file.getFileName() + ".broken"), StandardCopyOption.REPLACE_EXISTING);
			} catch (IOException ignored) {
			}
			return null;
		}
	}

	public static void save(Path file, Object data) {
		try {
			Files.createDirectories(file.getParent());
			Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
			Files.writeString(tmp, GSON.toJson(data), StandardCharsets.UTF_8);
			try {
				Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
			} catch (AtomicMoveNotSupportedException e) {
				Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
			}
		} catch (IOException e) {
			GardenProfit.LOG.warn("Konnte {} nicht speichern", file, e);
		}
	}
}
