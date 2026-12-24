package dev.gardenprofit.mc;

import dev.gardenprofit.GardenProfit;
import dev.gardenprofit.GardenProfitClient;
import dev.gardenprofit.config.ConfigManager;
import dev.gardenprofit.core.price.Valuer;
import dev.gardenprofit.core.text.Text;
import dev.gardenprofit.core.track.Source;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Locale;

/**
 * B4 Debug-Dump nach config/gardenprofit/dumps/: letzte 300 Chatzeilen mit Formatcodes und Hover-Texten, Sidebar,
 * Tab-Liste, offenes Menü (Titel + Lore), gehaltenes Item mit custom_data, eigenes Inventar (IDs).
 */
public final class DumpWriter {
	private static final int CHAT_BUFFER = 300;
	private static final Deque<String> CHAT = new ArrayDeque<>();

	private DumpWriter() {
	}

	static void rememberChat(Component message) {
		StringBuilder b = new StringBuilder(LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_TIME)).append("  ").append(Texts.legacy(message));
		for (String h : Texts.hovers(message)) b.append("\n      [hover] ").append(h.replace("\n", "\n              "));
		CHAT.addLast(b.toString());
		while (CHAT.size() > CHAT_BUFFER) CHAT.removeFirst();
	}

	private static String ago(long ms) {
		return ms <= 0 ? "never" : (System.currentTimeMillis() - ms) / 1000 + " s ago";
	}

	/** Preis-Status und je gebuchtem Item: Menge, gezählter Wert, alle Preisarten (aus BlazeUtils 0.3.15). */
	private static void appendPrices(StringBuilder b) {
		var p = GardenProfit.PRICES;
		var cfg = GardenProfit.config();
		b.append("known: ").append(p.known()).append("  last update: ").append(ago(p.lastUpdateMillis()))
				.append("  last try: ").append(ago(p.lastAttemptMillis())).append("  error: '").append(p.lastError()).append("'\n");
		b.append("BIN source: ").append(p.binSourceUsed().isEmpty() ? "none" : p.binSourceUsed()).append("  BIN age: ")
				.append(ago(p.lastBinsMillis())).append("  price source: ").append(cfg.priceSource.label)
				.append("  brass: ").append(String.format(Locale.ROOT, "%.1f", GardenProfit.tracker().valuer().brass()))
				.append(" (").append(cfg.brassMode.label).append(", Green Thumb ").append(p.quote(Valuer.GREEN_THUMB)).append(")\n");
		var t = GardenProfit.tracker();
		var v = t.valuer();
		var l = t.sessions().session();
		for (var s : Source.values()) {
			for (var line : l.breakdown(s, v)) {
				String item = line.item();
				b.append(s.name()).append("  ").append(item == null ? "coins" : item).append(" -> ")
						.append(item == null ? "" : String.valueOf(p.resolveId(item))).append("  x").append(line.amount())
						.append(String.format(Locale.ROOT, "  = %,.0f", line.coins())).append(line.known() ? "" : "  NO PRICE");
				if (item != null) {
					var q = p.quote(item);
					b.append(String.format(Locale.ROOT, "  [offer %.1f, instant %.1f, buy %.1f, bin %.1f, npc %.1f]",
							q.sellOffer(), q.instantSell(), q.instantBuy(), q.lowestBin(), q.npc()));
				}
				b.append('\n');
			}
		}
	}

	/** @return Pfad der Datei oder null */
	public static Path write(Minecraft mc) {
		StringBuilder b = new StringBuilder();
		b.append("GardenProfit Dump ").append(LocalDateTime.now()).append("  version ").append(GardenProfitClient.modVersion()).append("\n\n");
		var t = GardenProfit.tracker();
		b.append("== State ==\ninGarden=").append(t.inGarden()).append(" noCultivating=").append(t.noCultivating())
				.append(" sackItems=").append(t.flow().known().size()).append(" sackMessages=").append(t.sackMessages())
				.append(" lastSack=").append(t.lastSackAt() < 0 ? "never" : (GardenProfit.now() - t.lastSackAt()) / 1000 + " s ago")
				.append(" prices=").append(GardenProfit.PRICES.known()).append(" ").append(GardenProfit.PRICES.lastError()).append('\n').append("plot=").append(t.plot()).append(" pestTab=").append(t.pestTab()).append('\n');

		var f = t.finnegan();
		b.append("\n== Finnegan ==\nelection=").append(f.election()).append("  loaded: ").append(ago(GardenProfit.ELECTION.lastOkMillis()))
				.append("  error: '").append(GardenProfit.ELECTION.lastError()).append("'\nperks=").append(f.perks()).append(" grandFeast=").append(f.grandFeast())
				.append(" bloomingBusiness=").append(f.bloomingBusiness()).append(String.format(Locale.ROOT, " kernel=%.1f", t.valuer().kernel()))
				.append(" (Feast I ").append(GardenProfit.PRICES.quote(Valuer.FEAST_BOOK)).append(")\n");

		b.append("\n== Prices ==\n");
		appendPrices(b);

		b.append("\n== Sidebar (raw | cleaned) ==\nTitle: ").append(SidebarReader.title(mc)).append('\n');
		for (String line : SidebarReader.rawLines(mc)) b.append(line).append("   |   ").append(Text.clean(line)).append('\n');

		b.append("\n== Tab list ==\n");
		try {
			if (mc.getConnection() != null) {
				for (PlayerInfo p : mc.getConnection().getListedOnlinePlayers()) {
					Component name = p.getTabListDisplayName();
					if (name != null) b.append(Texts.legacy(name)).append('\n');
				}
			}
		} catch (Exception e) {
			b.append("(error: ").append(e).append(")\n");
		}

		b.append("\n== Open menu ==\n");
		if (mc.gui.screen() instanceof AbstractContainerScreen<?> cs) {
			b.append("Title: ").append(Texts.legacy(cs.getTitle())).append('\n');
			int i = 0;
			for (Slot slot : cs.getMenu().slots) {
				ItemStack s = slot.getItem();
				if (!s.isEmpty()) {
					b.append("[").append(i).append("] ").append(Texts.legacy(s.getHoverName())).append("  x").append(s.getCount())
							.append("  ").append(ItemData.tag(s)).append('\n');
					for (String l : ItemData.lore(s)) b.append("      ").append(l).append('\n');
				}
				i++;
			}
		} else b.append("(none)\n");

		b.append("\n== Held item ==\n");
		if (mc.player != null) {
			ItemStack held = mc.player.getMainHandItem();
			b.append(Texts.legacy(held.getHoverName())).append('\n').append(ItemData.tag(held)).append('\n');
			for (String l : ItemData.lore(held)) b.append("      ").append(l).append('\n');
			b.append("\n== Inventory (slot: id x count) ==\n");
			int i = 0;
			for (ItemStack s : mc.player.getInventory().getNonEquipmentItems()) {
				if (!s.isEmpty()) b.append(i).append(": ").append(ItemData.skyblockId(ItemData.tag(s))).append(" x").append(s.getCount())
						.append("  ").append(s.getHoverName().getString()).append('\n');
				i++;
			}
		}

		b.append("\n== Last chat lines (with format codes) ==\n");
		for (String c : CHAT) b.append(c).append('\n');

		try {
			Path dir = ConfigManager.dataDir().resolve("dumps");
			Files.createDirectories(dir);
			Path file = dir.resolve("dump-" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss")) + ".txt");
			Files.writeString(file, b.toString(), StandardCharsets.UTF_8);
			return file;
		} catch (Exception e) {
			GardenProfit.LOG.warn("Dump failed", e);
			return null;
		}
	}
}
