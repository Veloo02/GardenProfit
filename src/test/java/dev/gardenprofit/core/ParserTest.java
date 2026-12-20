package dev.gardenprofit.core;

import dev.gardenprofit.core.parse.SackChangeParser;
import dev.gardenprofit.core.parse.ChatLines;
import dev.gardenprofit.core.parse.ContestClaimParser;
import dev.gardenprofit.core.parse.CropFever;
import dev.gardenprofit.core.parse.ItemAmount;
import dev.gardenprofit.core.parse.PestParser;
import dev.gardenprofit.core.parse.RareCropParser;
import dev.gardenprofit.core.parse.SidebarParser;
import dev.gardenprofit.core.parse.SprayParser;
import dev.gardenprofit.core.parse.VisitorOfferParser;
import dev.gardenprofit.core.text.Text;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

/** Alle Beispielzeilen aus docs/HYPIXEL-SIGNALE.md und docs/TESTFAELLE.md. */
class ParserTest {
	// ---------------------------------------------------------------- G1/G2 Pests

	@Test
	void pestDropCountsKill() {
		var d = PestParser.drop("You received 7x Enchanted Potato for killing a Locust!").orElseThrow();
		assertEquals("Enchanted Potato", d.item());
		assertEquals(7, d.amount());
		assertEquals("Locust", d.pest());
		assertTrue(d.countsKill());
		var m = PestParser.drop("You received 64x Enchanted Sugar for killing a Mosquito!").orElseThrow();
		assertEquals(64, m.amount());
		assertTrue(m.countsKill());
		var moth = PestParser.drop("You received 6x Enchanted Cocoa Beans for killing a Moth!").orElseThrow();
		assertEquals("Enchanted Cocoa Beans", moth.item());
		assertTrue(moth.countsKill());
	}

	@Test
	void pestDropWithFormatCodes() {
		String raw = "§eYou received §a7x Enchanted Potato §efor killing a §2Locust§e!";
		assertEquals(7, PestParser.drop(Text.clean(raw)).orElseThrow().amount());
	}

	@Test
	void fieldMouseOnlyDungCountsKill() {
		String[] items = {"Enchanted Wheat", "Enchanted Carrot", "Enchanted Potato", "Enchanted Pumpkin", "Enchanted Melon", "Dung"};
		int kills = 0;
		for (String i : items) {
			var d = PestParser.drop("You received 2x " + i + " for killing a Field Mouse!").orElseThrow();
			if (d.countsKill()) kills++;
		}
		assertEquals(1, kills);
	}

	@Test
	void lunarMothAndOverclocker() {
		assertFalse(PestParser.drop("You received 3x Enchanted Moonflower for killing a Lunar Moth!").orElseThrow().countsKill());
		assertTrue(PestParser.drop("You received 3x Enchanted Sunflower for killing a Lunar Moth!").orElseThrow().countsKill());
		var oc = PestParser.drop("You received 1x Overclocker 3000 for killing a Beetle!").orElseThrow();
		assertEquals("Overclocker 3000", oc.item());
		assertFalse(oc.countsKill());
	}

	@Test
	void rarePestDrops() {
		assertEquals(new ItemAmount("Mutant Nether Wart", 9), PestParser.rare("RARE DROP! Mutant Nether Wart x9 (+134)").orElseThrow());
		assertEquals(new ItemAmount("Mutant Nether Wart", 9), PestParser.rare("RARE DROP! Mutant Nether Wart x9 (+134)").orElseThrow());
		assertEquals(new ItemAmount("Mutant Nether Wart", 9),
				PestParser.rare(Text.clean("§6§lRARE DROP! §9Mutant Nether Wart §8x9 §e(§e+134)")).orElseThrow());
		assertEquals(new ItemAmount("Slug", 1), PestParser.rare("PET DROP! Slug (+78)").orElseThrow());
		assertEquals(new ItemAmount("Not Just a Pest Vinyl", 1), PestParser.rare("RARE DROP! Not Just a Pest Vinyl (Cocoaleech)").orElseThrow());
	}

	@Test
	void slugPetRarityFromColor() {
		assertEquals("Epic", PestParser.petRarity("§6§lPET DROP! §5Slug §e(§e+78)"));
		assertEquals("Legendary", PestParser.petRarity("§#FFAA00§lPET DROP! §#FFAA00Slug §#FFFF55(+78)"));
		String clean = PestParser.withPetRarity("PET DROP! Slug (+78)", "§6§lPET DROP! §6Slug §e(§e+78)");
		assertEquals(new ItemAmount("Slug (Legendary)", 1), PestParser.rare(clean).orElseThrow());
	}

	@Test
	void slayerDropIsNotAPestDrop() {
		assertTrue(PestParser.rare("RARE DROP! Enchanted Book (+150 ✯ Magic Find)").isEmpty());
		assertTrue(PestParser.rare("RARE DROP! You dropped 48x Enchanted Melon Slice!").isEmpty());
		assertTrue(PestParser.drop("[MVP+] Someone: You received 7x Enchanted Potato for killing a Locust!").isEmpty());
	}

	// ---------------------------------------------------------------- G4 Sprays

	@Test
	void sprays() {
		assertEquals(new ItemAmount("COMPOST", 1), SprayParser.parse("SPRAYONATOR! You sprayed Plot - 6 with Compost!").orElseThrow());
		assertEquals(new ItemAmount("PLANT_MATTER", 3), SprayParser.parse("SPRAYONATOR! You sprayed Plot - 7 with 3 Plant Matter!").orElseThrow());
		assertEquals(new ItemAmount("CHEESE_FUEL", 1), SprayParser.parse("SPRAYONATOR! You sprayed Plot - 2 with Tasty Cheese!").orElseThrow());
	}

	// ---------------------------------------------------------------- G7/G8 Farming

	@Test
	void rareCrops() {
		var c = RareCropParser.parse("RARE CROP! Cropie (+97)").orElseThrow();
		assertEquals("Cropie", c.item());
		assertFalse(c.donated());
		assertEquals("Cane Knot", RareCropParser.parse("RARE CROP! Cane Knot (+137.6)").orElseThrow().item());
		assertEquals("Burrowing Spores", RareCropParser.parse("VERY RARE CROP! Burrowing Spores").orElseThrow().item());
		var s = RareCropParser.parse("RARE CROP! Seasoning (+115) (automatically donated)").orElseThrow();
		assertEquals("Seasoning", s.item());
		assertTrue(s.donated());
	}

	@Test
	void cropFeverOnlyWhileActive() {
		CropFever f = new CropFever();
		assertTrue(f.onChat("RARE DROP! You dropped 48x Enchanted Melon Slice!", 0).isEmpty());
		f.onChat("WOAH! You caught a case of the CROP FEVER for 60 seconds!", 1_000);
		assertEquals(new ItemAmount("Enchanted Melon Slice", 48), f.onChat("RARE DROP! You dropped 48x Enchanted Melon Slice!", 2_000).orElseThrow());
		assertEquals(new ItemAmount("Enchanted Melon Slice", 24), f.onChat("UNCOMMON DROP! You dropped 24x Enchanted Melon Slice!", 3_000).orElseThrow());
		f.onChat("GONE! Your CROP FEVER has been cured!", 4_000);
		assertTrue(f.onChat("RARE DROP! You dropped 48x Enchanted Melon Slice!", 5_000).isEmpty());
	}

	@Test
	void cropFeverExpiresWithoutEndLine() {
		CropFever f = new CropFever();
		f.onChat("WOAH! You caught a case of the CROP FEVER for 60 seconds!", 0);
		assertTrue(f.onChat("RARE DROP! You dropped 48x Enchanted Melon Slice!", CropFever.MAX_MS + 1).isEmpty());
	}

	// ---------------------------------------------------------------- G9/G10 Visitors

	static final List<String> OFFER_LORE = List.of(
			"§7Items Required:",
			" §aEnchanted Hay Bale §8x28",
			"",
			"§7Rewards:",
			" §8+§37.2k §7Farming XP",
			" §8+§215 §7Garden Experience",
			" §8+§c23 Brass",
			" §8+§b10 §7Bits",
			" §9Jacob's Ticket",
			" §9Flowering Bouquet",
			"",
			"§eClick to give!");

	@Test
	void visitorOffer() {
		var o = VisitorOfferParser.parse(OFFER_LORE);
		assertEquals(List.of(new ItemAmount("Enchanted Hay Bale", 28)), o.required());
		assertEquals(List.of(new ItemAmount("SKYBLOCK_COPPER", 23), new ItemAmount("Jacob's Ticket", 1), new ItemAmount("Flowering Bouquet", 1)),
				o.rewards());
	}

	@Test
	void visitorOfferOldCopperWordAndAmounts() {
		var o = VisitorOfferParser.parse(List.of("Items Required:", " Wheat x1,280", " Enchanted Potato x4", "", "Rewards:", " +40 Copper",
				" +2x Gold Essence", " Dedication IV Book x1"));
		assertEquals(List.of(new ItemAmount("Wheat", 1280), new ItemAmount("Enchanted Potato", 4)), o.required());
		assertEquals(List.of(new ItemAmount("SKYBLOCK_COPPER", 40), new ItemAmount("Gold Essence", 2), new ItemAmount("ENCHANTMENT_DEDICATION_4", 1)),
				o.rewards());
	}

	@Test
	void visitorAccepted() {
		assertEquals(Optional.of("Duke"), ChatLines.visitorAccepted("OFFER ACCEPTED with Duke (UNCOMMON)"));
		assertEquals(Optional.of("Jacob"), ChatLines.visitorAccepted("OFFER ACCEPTED with Jacob (LEGENDARY)"));
		assertTrue(ChatLines.visitorAccepted("OFFER ACCEPTED").isEmpty());
	}

	// ---------------------------------------------------------------- G11 Contests

	@Test
	void contestBlock() {
		ContestClaimParser p = new ContestClaimParser();
		String[] lines = {"FARMING CONTEST REWARDS CLAIMED", "» Sunflower Contest on Autumn 31st, Year 472", "REWARDS",
				"Jacob's Ticket x271", "Carnival Ticket x21", "1x Turbo-Cacti I Book", "+8 gold medals", "+2,293 Bits", "Overclocker 3000 x4"};
		long t = 0;
		for (String l : lines) assertTrue(p.onChat(l, t += 10).isEmpty());
		var claim = p.onChat("Some other line", t + 10).orElseThrow();
		assertEquals(1, claim.contests());
		assertEquals(List.of(new ItemAmount("Jacob's Ticket", 271), new ItemAmount("ENCHANTMENT_TURBO_CACTI_1", 1),
				new ItemAmount("MEDAL_GOLD", 8), new ItemAmount("Overclocker 3000", 4)), claim.rewards());
	}

	@Test
	void contestBlockEndsAfterTimeout() {
		ContestClaimParser p = new ContestClaimParser();
		p.onChat("FARMING CONTEST REWARDS CLAIMED", 0);
		p.onChat("» Wheat Contest on Spring 2nd, Year 400", 1);
		p.onChat("» Cactus Contest on Spring 5th, Year 400", 2);
		p.onChat("REWARDS", 3);
		p.onChat("Jacob's Ticket x10", 4);
		assertTrue(p.flush(500).isEmpty());
		var c = p.flush(2_000).orElseThrow();
		assertEquals(2, c.contests());
		assertEquals(List.of(new ItemAmount("Jacob's Ticket", 10)), c.rewards());
	}

	// ---------------------------------------------------------------- G13/G23

	@Test
	void buffs() {
		assertEquals(Optional.of("Douce Pluie de Stinky Cheese I"),
				ChatLines.buff("BUFF! You have gained Douce Pluie de Stinky Cheese I! Press TAB or type /effects to view your active effects!"));
		assertEquals(Optional.of("Wisp's Ice-Flavored Water I"),
				ChatLines.buff("BUFF! You splashed yourself with Wisp's Ice-Flavored Water I! Press TAB or type /effects to view your active effects!"));
		assertEquals(Optional.of("Harvest Harbinger V"), ChatLines.buff("BUFF! You have gained Harvest Harbinger V!"));
	}

	@Test
	void purchases() {
		var ah = ChatLines.purchase("You purchased Douce Pluie de Stinky Cheese I Potion for 745,000 coins!").orElseThrow();
		assertEquals("Douce Pluie de Stinky Cheese I Potion", ah.item());
		assertEquals(745_000, ah.unitPrice(), 1e-9);
		var cake = ChatLines.purchase("You purchased New Year Cake (Year 143) for 2,000,000 coins!").orElseThrow();
		assertEquals("New Year Cake (Year 143)", cake.item());
		var bz = ChatLines.purchase("[Bazaar] Bought 1x Small Storage for 3,999.5 coins!").orElseThrow();
		assertEquals(1, bz.amount());
		assertEquals(3_999.5, bz.unitPrice(), 1e-9);
		var bz4 = ChatLines.purchase("[Bazaar] Bought 4x Pest Repellent for 100,000 coins!").orElseThrow();
		assertEquals(25_000, bz4.unitPrice(), 1e-9);
		assertTrue(ChatLines.purchase("[Bazaar] Buy Order Setup! 50x Enchanted Iron Ingot for 26,085 coins.").isEmpty());
	}

	// ---------------------------------------------------------------- Sidebar G5/G16/G22

	@Test
	void sidebar() {
		var info = SidebarParser.parse(List.of("§7Spring 3rd", " §7⏣ §aPlot - 4 x1", "Purse: §6423,085,776 §e(+5)", "Brass: §c3,416"));
		assertEquals(423_085_776L, info.purse());
		assertTrue(info.inGarden());
		assertEquals("4", info.plot());
		assertEquals(3_416, info.brass());
		var garden = SidebarParser.parse(List.of(" ⏣ The Garden", "Piggy: 423,085,766"));
		assertTrue(garden.inGarden());
		assertNull(garden.plot());
		assertEquals(423_085_766L, garden.purse());
		assertFalse(SidebarParser.parse(List.of(" ⏣ Village", "Purse: 5")).inGarden());
		assertEquals(3_416, SidebarParser.parse(List.of("Copper: 3,416")).brass());
		// Varianten: Glyphe statt ⏣ (entfernt), Pest-Anzeige, Plot mit Namen
		assertTrue(SidebarParser.parse(List.of("The Garden")).inGarden());
		assertTrue(SidebarParser.parse(List.of("⏣ The Garden ൠ x3")).inGarden());
		assertEquals("7", SidebarParser.parse(List.of("Plot - 7 ൠ x2")).plot());
		assertEquals("Hay Farm", SidebarParser.parse(List.of("⏣ Plot - Hay Farm")).plot());
		assertFalse(SidebarParser.parse(List.of("⏣ The Barn")).inGarden());
		assertTrue(SidebarParser.parse(List.of("⏣ Village"), List.of("§b§lArea: §7Garden")).inGarden());
		assertFalse(SidebarParser.parse(List.of("⏣ Village"), List.of("Area: Hub")).inGarden());
	}

	// ---------------------------------------------------------------- G12 Sacks

	@Test
	void sackMessage() {
		assertTrue(SackChangeParser.isSackMessage("[Sacks] +1,234 items, -5 items. (Last 30s.)"));
		assertFalse(SackChangeParser.isSackMessage("Sacks are cool"));
		assertTrue(SackChangeParser.isSackMessage("\uE00A [Sacks] +12 items. (Last 30s.)"));
		var c = SackChangeParser.parse(List.of("§aAdded items:\n§a +1,234 §fPotato §7(Agronomy Sack)\n §a+11 §fDustgrain §7(Mutations Sack)\n"
				+ "§7This message can be disabled in the settings.", "§cRemoved items:\n §c-11 §fFish Bait §7(Bait Sack)"));
		assertEquals(List.of(new SackChangeParser.Change("Potato", 1_234, "Agronomy Sack"), new SackChangeParser.Change("Dustgrain", 11, "Mutations Sack"),
				new SackChangeParser.Change("Fish Bait", -11, "Bait Sack")), c);
		assertTrue(SackChangeParser.tracked("Agronomy Sack"));
		assertTrue(SackChangeParser.tracked("Vinyl Sack"));
		assertTrue(SackChangeParser.tracked("Garden Sack"));
		assertFalse(SackChangeParser.tracked("Bait Sack"));
		assertTrue(SackChangeParser.tracked("Agronomy Sack, Agronomy Sack"));
		assertTrue(SackChangeParser.tracked("Enchanted Agronomy Sack"));
		assertTrue(SackChangeParser.farming("Enchanted Agronomy Sack"));
		assertFalse(SackChangeParser.farming("Garden Sack"));
		// Hypixel-Störcodes in der Sidebar (Dump 20.12.)
		var info = SidebarParser.parse(List.of(" §7 §aPlot §7- §y§b11 §6", "Purse: §61,309,7§w§655,485", "Brass: §c9,155§u"));
		assertEquals("11", info.plot());
		assertEquals(1_309_755_485L, info.purse());
		assertEquals(9_155, info.brass());
	}
}
