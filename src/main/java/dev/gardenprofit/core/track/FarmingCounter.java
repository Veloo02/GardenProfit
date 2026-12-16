package dev.gardenprofit.core.track;

import java.util.HashMap;
import java.util.Map;

/**
 * T1: Cultivating-Zähler je Werkzeug (UUID). Beim ersten Sehen nur merken; sinkt der Zähler oder springt er
 * unplausibel weit (anderes Item mit gleicher ID ohne UUID), wird nur die Basis neu gesetzt.
 */
public final class FarmingCounter {
	/** Mehr Zuwachs zwischen zwei Lesungen ist kein Farmen (ein Tick liest normalerweise &lt; 100). */
	public static final long MAX_STEP = 20_000;
	private final Map<String, Long> last = new HashMap<>();

	/** @return gefarmte Crops seit der letzten Lesung dieses Werkzeugs (0 beim ersten Sehen) */
	public long observe(String toolKey, long counter) {
		if (toolKey == null || counter < 0) return 0;
		Long prev = last.put(toolKey, counter);
		if (prev == null) return 0;
		long d = counter - prev;
		return d > 0 && d <= MAX_STEP ? d : 0;
	}

	public void clear() {
		last.clear();
	}
}
