package dev.gardenprofit.mc;

import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** SkyBlock-Daten eines Items lesen ({@code minecraft:custom_data}, Lore). Nur lesen. */
public final class ItemData {
	private ItemData() {
	}

	public static CompoundTag tag(ItemStack stack) {
		if (stack == null || stack.isEmpty()) return new CompoundTag();
		CustomData cd = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
		return cd.copyTag();
	}

	/** SkyBlock-ID. Tränke: {@code POTION_<NAME>;<level>} (❓ Feldnamen per Dump prüfen). */
	public static String skyblockId(CompoundTag t) {
		String id = t.getStringOr("id", "");
		if (id.equals("POTION")) {
			String potion = t.getStringOr("potion", "");
			int level = t.getIntOr("potion_level", 0);
			if (!potion.isEmpty()) return "POTION_" + potion.toUpperCase(Locale.ROOT) + (level > 0 ? ";" + level : "");
		}
		return id;
	}

	/** Cultivating-Zähler (Fallback alte Hoes: mined_crops) oder -1. */
	public static long cultivating(CompoundTag t) {
		long c = t.getLongOr("farmed_cultivating", -1);
		if (c >= 0) return c;
		return t.getLongOr("mined_crops", -1);
	}

	public static boolean bountiful(CompoundTag t) {
		return t.getStringOr("modifier", "").equalsIgnoreCase("bountiful");
	}

	public static List<String> lore(ItemStack stack) {
		List<String> out = new ArrayList<>();
		if (stack == null || stack.isEmpty()) return out;
		ItemLore lore = stack.get(DataComponents.LORE);
		if (lore != null) for (Component c : lore.lines()) out.add(c.getString());
		return out;
	}
}
