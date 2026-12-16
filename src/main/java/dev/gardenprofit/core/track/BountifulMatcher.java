package dev.gardenprofit.core.track;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * T3 Bountiful: +0,2 Coins pro Crop, alle 30 s gesammelt gutgeschrieben. Ein Purse-Zuwachs zählt nur, wenn
 * in den letzten 35 s gefarmt wurde und der Betrag zu 0,2 × Crops seit der letzten Gutschrift passt (±50 %).
 */
public final class BountifulMatcher {
	public static final double COINS_PER_CROP = 0.2;
	public static final double TOLERANCE = 0.5;
	public static final long FARM_WINDOW_MS = 35_000;
	/** Crops, die älter sind, gehören sicher nicht mehr zur nächsten Gutschrift. */
	public static final long KEEP_MS = 45_000;

	private record Batch(long at, long crops) {
	}

	private final Deque<Batch> batches = new ArrayDeque<>();
	private long lastFarmAt = Long.MIN_VALUE / 4;

	public void onCrops(long crops, long now) {
		if (crops <= 0) return;
		batches.addLast(new Batch(now, crops));
		lastFarmAt = now;
		prune(now);
	}

	/** Erwartete Gutschrift für die Crops seit der letzten Gutschrift. */
	public double expected(long now) {
		prune(now);
		long sum = 0;
		for (Batch b : batches) sum += b.crops;
		return sum * COINS_PER_CROP;
	}

	/** @return true = Purse-Zuwachs ist eine Bountiful-Gutschrift (dann beginnt die Zählung neu) */
	public boolean onPurseGain(long delta, long now) {
		if (delta <= 0 || now - lastFarmAt > FARM_WINDOW_MS) return false;
		double e = expected(now);
		if (e <= 0) return false;
		if (delta < e * (1 - TOLERANCE) || delta > e * (1 + TOLERANCE)) return false;
		batches.clear();
		return true;
	}

	private void prune(long now) {
		while (!batches.isEmpty() && now - batches.peekFirst().at > KEEP_MS) batches.removeFirst();
	}

	public void clear() {
		batches.clear();
	}
}
