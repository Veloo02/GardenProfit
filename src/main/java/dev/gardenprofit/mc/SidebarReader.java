package dev.gardenprofit.mc;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerScoreEntry;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Sidebar in Anzeigereihenfolge lesen (aus BlazeUtils). Zeilen mit Formatcodes, Emoji/Glyphen entfernt. */
public final class SidebarReader {
	private SidebarReader() {
	}

	public static List<String> rawLines(Minecraft mc) {
		Objective obj = sidebar(mc);
		if (obj == null) return List.of();
		Scoreboard board = mc.level.getScoreboard();
		List<PlayerScoreEntry> entries = new ArrayList<>();
		for (PlayerScoreEntry e : board.listPlayerScores(obj)) {
			if (!e.isHidden()) entries.add(e);
		}
		entries.sort(Comparator.comparingInt(PlayerScoreEntry::value).reversed());
		List<String> lines = new ArrayList<>(entries.size());
		for (PlayerScoreEntry e : entries) {
			Component name;
			if (e.display() != null) {
				name = e.display();
			} else {
				PlayerTeam team = board.getPlayersTeam(e.owner());
				name = PlayerTeam.formatNameForTeam(team, Component.literal(e.owner()));
			}
			lines.add(removeJunk(name.getString()));
		}
		return lines;
	}

	public static String title(Minecraft mc) {
		Objective obj = sidebar(mc);
		return obj == null ? "" : obj.getDisplayName().getString();
	}

	private static Objective sidebar(Minecraft mc) {
		if (mc.level == null) return null;
		return mc.level.getScoreboard().getDisplayObjective(DisplaySlot.SIDEBAR);
	}

	/** Hypixel streut Emoji/Glyphen in Team-Namen. Diese entfernen, ⏣ (Gebiet) behalten. */
	static String removeJunk(String s) {
		StringBuilder b = new StringBuilder(s.length());
		s.codePoints().forEach(cp -> {
			boolean junk = cp >= 0x1F000 || (cp >= 0x2600 && cp <= 0x26FF) || (cp >= 0xFE00 && cp <= 0xFE0F)
					|| (cp >= 0x200B && cp <= 0x200F) || cp == 0xFEFF || (cp >= 0xE000 && cp <= 0xF8FF);
			if (!junk) b.appendCodePoint(cp);
		});
		return b.toString();
	}
}
