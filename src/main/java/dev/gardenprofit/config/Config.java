package dev.gardenprofit.config;

import dev.gardenprofit.core.track.Settings;

import java.util.LinkedHashMap;
import java.util.Map;

/** config/gardenprofit/config.json: Einstellungen E1–E11 + HUD-Position + eigene Muster. */
public class Config extends Settings {
	/** Linke obere Ecke in GUI-Pixeln. */
	public int hudX = 6;
	public int hudY = 60;
	public float hudScale = 1.0f;
	/** Muster-Überschreibungen (Name → Regex), siehe core/parse/Patterns. Leer = Standard. */
	public Map<String, String> patterns = new LinkedHashMap<>();

	@Override
	public void fill() {
		super.fill();
		if (patterns == null) patterns = new LinkedHashMap<>();
		if (hudScale < 0.5f || hudScale > 3f) hudScale = 1f;
	}
}
