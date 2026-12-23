package dev.gardenprofit.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import dev.gardenprofit.GardenProfit;
import dev.gardenprofit.GardenProfitClient;
import dev.gardenprofit.Messages;
import dev.gardenprofit.core.price.PricePick;
import dev.gardenprofit.core.price.Quote;
import dev.gardenprofit.core.text.Fmt;
import dev.gardenprofit.core.track.PanelLines;
import dev.gardenprofit.gui.GreenhouseScreen;
import dev.gardenprofit.gui.SettingsScreen;
import dev.gardenprofit.mc.DumpWriter;
import dev.gardenprofit.mc.Simulation;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.client.Minecraft;

import java.util.Locale;

/** B1–B5 (+ sim): /gardenprofit bzw. /gp. Alles lokal im Client, nichts geht an den Server. */
public final class GardenProfitCommand {
	private GardenProfitCommand() {
	}

	public static void register(CommandDispatcher<FabricClientCommandSource> dispatcher) {
		for (String name : new String[]{"gardenprofit", "gp"}) {
			dispatcher.register(ClientCommands.literal(name)
					.executes(ctx -> run(() -> GardenProfitClient.open(new SettingsScreen())))
					.then(ClientCommands.literal("reset")
							.executes(ctx -> run(() -> Messages.info("Usage: /" + name + " reset session|total")))
							.then(ClientCommands.literal("session").executes(ctx -> run(() -> {
								GardenProfit.tracker().sessions().resetSession(GardenProfit.now());
								GardenProfit.saveAll();
								Messages.info("Session reset.");
							})))
							.then(ClientCommands.literal("total").executes(ctx -> run(() -> {
								GardenProfit.tracker().sessions().resetTotal(GardenProfit.now());
								GardenProfit.saveAll();
								Messages.info("Total reset.");
							}))))
					.then(ClientCommands.literal("breakdown")
							.executes(ctx -> run(() -> breakdown(false)))
							.then(ClientCommands.literal("total").executes(ctx -> run(() -> breakdown(true)))))
					.then(ClientCommands.literal("dump").executes(ctx -> run(() -> {
						var file = DumpWriter.write(Minecraft.getInstance());
						Messages.info(file != null ? "Dump saved: config/gardenprofit/dumps/" + file.getFileName() : "Dump failed (see log)");
					})))
					.then(ClientCommands.literal("price")
							.executes(ctx -> run(() -> Messages.info("Usage: /" + name + " price <item name or ID>")))
							.then(ClientCommands.argument("item", StringArgumentType.greedyString())
									.executes(ctx -> run(() -> price(StringArgumentType.getString(ctx, "item"))))))
					.then(ClientCommands.literal("greenhouse").executes(ctx -> run(() -> GardenProfitClient.open(new GreenhouseScreen(null)))))
					.then(ClientCommands.literal("gh").executes(ctx -> run(() -> GardenProfitClient.open(new GreenhouseScreen(null)))))
					.then(ClientCommands.literal("sim")
							.executes(ctx -> run(Simulation::start))
							.then(ClientCommands.literal("stop").executes(ctx -> run(Simulation::stop)))));
		}
	}

	private static int run(Runnable r) {
		try {
			r.run();
		} catch (Exception e) {
			GardenProfit.LOG.warn("Befehl fehlgeschlagen", e);
			Messages.info("Error: " + e.getMessage());
		}
		return Command.SINGLE_SUCCESS;
	}

	private static void breakdown(boolean total) {
		for (String l : PanelLines.breakdown(GardenProfit.tracker(), total)) Messages.raw(l);
	}

	/** B5: zeigt gefundene ID und Preise (zum Prüfen der Potion-IDs). */
	private static void price(String query) {
		var p = GardenProfit.PRICES;
		String id = p.resolveId(query.strip());
		if (id == null) id = p.resolveId(query.strip().toUpperCase(Locale.ROOT).replace(' ', '_'));
		if (id == null) {
			Messages.info("No item found for \"" + query + "\"" + (p.known() == 0 ? " (prices not loaded yet)" : ""));
			return;
		}
		Quote q = p.quote(id);
		var v = GardenProfit.tracker().valuer();
		Messages.raw("§e" + p.displayName(id) + " §8(" + id + ")");
		Messages.raw("§7Sell Offer: §6" + f(q.sellOffer()) + " §7· Instant Sell: §6" + f(q.instantSell()) + " §7· Instant Buy: §6" + f(q.instantBuy()));
		Messages.raw("§7Lowest BIN: §6" + f(q.lowestBin()) + " §7· NPC: §6" + f(q.npc()));
		Messages.raw("§7Counted as income: §6" + f(v.income(id)) + " §7(" + GardenProfit.config().priceSource.label + ") · as cost: §6"
				+ f(PricePick.cost(q)));
	}

	private static String f(double v) {
		return Quote.ok(v) ? Fmt.shortNumber(v) + (v < 1000 ? String.format(Locale.ROOT, " (%.1f)", v) : "") : "–";
	}
}
