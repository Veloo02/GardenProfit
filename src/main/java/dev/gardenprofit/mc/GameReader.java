package dev.gardenprofit.mc;

import dev.gardenprofit.GardenProfit;
import dev.gardenprofit.core.parse.PestTabParser;
import dev.gardenprofit.core.parse.PlotMenuParser;
import dev.gardenprofit.core.parse.SidebarParser;
import dev.gardenprofit.core.parse.VisitorOfferParser;
import dev.gardenprofit.core.price.ItemIds;
import dev.gardenprofit.core.text.Text;
import dev.gardenprofit.core.track.ConsumableWatcher;
import dev.gardenprofit.core.track.GardenTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Liest jeden Tick, was das Spiel ohnehin zeigt (Sidebar, gehaltenes Werkzeug, eigenes Inventar, offenes Visitor-Menü)
 * und gibt es an den {@link GardenTracker}. Nur lesen: keine Klicks, keine Pakete.
 */
public final class GameReader {
	private static final int SIDEBAR_EVERY = 10;
	private static final int DROP_TICKS = 10;
	private static int tick;
	private static int lastDropTick = -1000;
	private static int lastOfferHash;

	private GameReader() {
	}

	public static void tick(Minecraft mc) {
		tick++;
		if (mc.player == null || mc.level == null) return;
		GardenTracker t = GardenProfit.tracker();
		long now = GardenProfit.now();
		if (mc.options.keyDrop.isDown()) lastDropTick = tick;
		var screen = mc.gui.screen();
		boolean menuOpen = screen instanceof AbstractContainerScreen<?> && !(screen instanceof InventoryScreen);

		if (tick % SIDEBAR_EVERY == 0) {
			List<String> tab = tabLines(mc);
			SidebarParser.Info info = SidebarParser.parse(SidebarReader.rawLines(mc), tab);
			PriceService.fast = info.inGarden();
			t.onSidebar(info, menuOpen, now);
			t.onPestTab(info.inGarden() ? PestTabParser.parse(tab) : PestTabParser.Info.EMPTY);
		}
		if (!t.inGarden()) {
			t.flow().resetInventory(); // außerhalb Gekauftes/Erhaltenes nicht beim Zurückkommen zählen
			return;
		}

		// Werkzeug (T1/T3)
		ItemStack held = mc.player.getMainHandItem();
		CompoundTag tag = ItemData.tag(held);
		String id = ItemData.skyblockId(tag);
		String uuid = tag.getStringOr("uuid", "");
		boolean night = Math.floorMod(mc.level.getDefaultClockTime(), 24000L) >= 12000;
		t.onHeldTool(id, uuid.isEmpty() ? id : uuid, ItemData.cultivating(tag), ItemData.bountiful(tag), night, now);

		// Consumables (T6): nur beobachtete IDs zählen
		Set<String> ids = t.settings().consumables.stream().map(c -> c.id).collect(Collectors.toSet());
		Map<String, Integer> counts = new HashMap<>();
		Map<String, Long> byName = new HashMap<>();
		List<ItemStack> inv = mc.player.getInventory().getNonEquipmentItems();
		for (ItemStack s : inv) {
			if (s.isEmpty()) continue;
			String sid = ItemData.skyblockId(ItemData.tag(s));
			if (ids.contains(sid)) counts.merge(sid, s.getCount(), Integer::sum);
		}
		// Alles, was der Spieler bei sich hat: auch Rüstung, Offhand, 2×2-Feld und der Stapel am Mauszeiger. Sonst sieht
		// Verschieben oder Umziehen im Inventar wie „weg“ und „neu bekommen“ aus und zählt als Profit.
		List<Slot> own = mc.player.inventoryMenu.slots;
		for (int i = InventoryMenu.CRAFT_SLOT_START; i < own.size(); i++) countByName(byName, own.get(i).getItem());
		countByName(byName, mc.player.containerMenu.getCarried());
		t.onInventory(counts, screen != null, tick - lastDropTick <= DROP_TICKS, now);
		// Sack-Items, die ins Inventar gehen (ItemFlow)
		t.onGardenInventory(byName, menuOpen, menuOpen ? Text.clean(screen.getTitle().getString()) : null, now);

		// Visitor-Menü (G9), Plot-Menü (Greenhouse-Plots)
		if (screen instanceof AbstractContainerScreen<?> cs && !(screen instanceof InventoryScreen)) {
			readVisitor(t, cs, now);
			if (tick % 20 == 0) readPlotMenu(t, cs);
		}
		if (t.takeSettingsDirty()) GardenProfit.settingsChanged();
	}

	private static void countByName(Map<String, Long> byName, ItemStack s) {
		if (!s.isEmpty()) byName.merge(name(s, ItemData.skyblockId(ItemData.tag(s))), (long) s.getCount(), Long::sum);
	}

	private static void readPlotMenu(GardenTracker t, AbstractContainerScreen<?> cs) {
		List<PlotMenuParser.Slot> slots = new ArrayList<>();
		for (Slot slot : cs.getMenu().slots) {
			ItemStack s = slot.getItem();
			if (!s.isEmpty()) slots.add(new PlotMenuParser.Slot(s.getHoverName().getString(), ItemData.lore(s)));
		}
		t.onPlotMenu(cs.getTitle().getString(), slots);
	}

	private static void readVisitor(GardenTracker t, AbstractContainerScreen<?> cs, long now) {
		for (Slot slot : cs.getMenu().slots) {
			ItemStack s = slot.getItem();
			if (s.isEmpty() || !Text.clean(s.getHoverName().getString()).equals("Accept Offer")) continue;
			List<String> lore = ItemData.lore(s);
			int hash = lore.hashCode() * 31 + cs.getTitle().getString().hashCode();
			if (hash == lastOfferHash && tick % 20 != 0) return;
			lastOfferHash = hash;
			var offer = VisitorOfferParser.parse(lore);
			t.onVisitorOffer(Text.clean(cs.getTitle().getString()), offer, now);
			return;
		}
	}

	/** Tab-Liste als Text (nur für die Garden-Erkennung). */
	static List<String> tabLines(Minecraft mc) {
		List<String> out = new ArrayList<>();
		try {
			if (mc.getConnection() == null) return out;
			for (var p : mc.getConnection().getListedOnlinePlayers()) {
				var name = p.getTabListDisplayName();
				if (name != null) out.add(name.getString());
			}
		} catch (Exception ignored) {
		}
		return out;
	}

	/** Welt-/Serverwechsel. */
	public static void reset() {
		lastOfferHash = 0;
	}

	/** Für den Hinweis im Menü: beobachtete Consumables. */
	public static List<ConsumableWatcher.Tracked> tracked() {
		return GardenProfit.tracker().settings().consumables;
	}

	/** Anzeigename fürs Zählen; Bücher („Enchanted Book“) nach ihrer einen Verzauberung („Pesterminator I“). */
	private static String name(ItemStack s, String sid) {
		if ("ENCHANTED_BOOK".equals(sid)) {
			try {
				net.minecraft.nbt.CompoundTag e = ItemData.tag(s).getCompoundOrEmpty("enchantments");
				if (e.size() == 1) {
					String k = e.keySet().iterator().next();
					String book = ItemIds.bookFromEnchant(k, e.getIntOr(k, 0));
					if (book != null) return book;
				}
			} catch (Exception ignored) {
			}
		}
		return ItemIds.canonical(Text.clean(s.getHoverName().getString()));
	}
}
