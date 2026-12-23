package dev.gardenprofit.mc;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.gardenprofit.core.text.Text;
import dev.gardenprofit.core.track.Finnegan;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;

/**
 * Mayor und Minister aus der öffentlichen Election-API (ohne Key), für den Finnegan-Detector. Läuft im Hintergrund-Thread
 * der Preise mit; ein Fehler ändert den letzten Stand nicht und stört die Preise nicht.
 */
public final class ElectionService {
	private static final String URL = "https://api.hypixel.net/v2/resources/skyblock/election";
	private static final long EVERY_MS = 10 * 60_000L, RETRY_MS = 60_000L;

	private volatile Finnegan.Election current;
	private volatile long lastOk = -1, lastTry = -1;
	private volatile String lastError = "";

	/** Höchstens alle 10 min (nach einem Fehler jede Minute) neu laden. */
	void refreshIfDue(Function<String, CompletableFuture<String>> get) {
		long now = System.currentTimeMillis();
		if (now - lastTry < RETRY_MS || lastError.isEmpty() && now - lastOk < EVERY_MS) return;
		lastTry = now;
		try {
			current = parse(get.apply(URL).get(15, TimeUnit.SECONDS));
			lastOk = now;
			lastError = "";
		} catch (Exception e) {
			lastError = String.valueOf(e.getCause() != null ? e.getCause() : e);
		}
	}

	/** Antwort der API; wirft bei fehlendem Mayor (dann bleibt der alte Stand). */
	public static Finnegan.Election parse(String json) {
		JsonObject mayor = JsonParser.parseString(json).getAsJsonObject().getAsJsonObject("mayor");
		List<String> perks = new ArrayList<>();
		if (mayor.has("perks")) for (JsonElement p : mayor.getAsJsonArray("perks")) perks.add(name(p.getAsJsonObject()));
		// Special-Mayors (Jerry, Derpy, Scorpius) haben keinen Minister
		JsonObject minister = mayor.has("minister") && mayor.get("minister").isJsonObject() ? mayor.getAsJsonObject("minister") : null;
		JsonObject perk = minister != null && minister.has("perk") && minister.get("perk").isJsonObject() ? minister.getAsJsonObject("perk") : null;
		return new Finnegan.Election(name(mayor), List.copyOf(perks), minister == null ? null : name(minister), perk == null ? null : name(perk));
	}

	private static String name(JsonObject o) {
		return Text.clean(o.get("name").getAsString()).strip();
	}

	public Finnegan.Election current() {
		return current;
	}

	public long lastOkMillis() {
		return lastOk;
	}

	public String lastError() {
		return lastError;
	}
}
