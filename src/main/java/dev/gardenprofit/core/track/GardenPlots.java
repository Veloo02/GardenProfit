package dev.gardenprofit.core.track;

import java.util.List;

/** Lage der Garden-Plots: 5×5 Felder zu je 96 Blöcken, die Barn liegt in der Mitte um 0/0. */
public final class GardenPlots {
	private static final int SIZE = 96;
	/** Plot-Nummern von Nordwest nach Südost, 0 = Barn. */
	private static final int[][] GRID = {
			{21, 13, 9, 14, 22},
			{15, 5, 1, 6, 16},
			{10, 2, 0, 3, 11},
			{17, 7, 4, 8, 18},
			{23, 19, 12, 20, 24}};

	private GardenPlots() {
	}

	/** Abstand (Quadrat) zur Mitte eines Plots; unbekannter Name = ganz hinten. */
	static double distance(String plot, double x, double z) {
		for (int r = 0; r < 5; r++) {
			for (int c = 0; c < 5; c++) {
				if (!Integer.toString(GRID[r][c]).equals(plot)) continue;
				double dx = (c - 2) * SIZE - x, dz = (r - 2) * SIZE - z;
				return dx * dx + dz * dz;
			}
		}
		return Double.MAX_VALUE;
	}

	/** Nächster Plot mit Pests, ohne den, in dem der Spieler schon steht. @return null = kein anderer */
	public static String nearestPestPlot(List<String> infested, String current, double x, double z) {
		String best = null;
		double bestAt = 0;
		for (String p : infested) {
			if (p.isBlank() || p.equalsIgnoreCase(current)) continue;
			double d = distance(p, x, z);
			if (best == null || d < bestAt) {
				best = p;
				bestAt = d;
			}
		}
		return best;
	}
}
