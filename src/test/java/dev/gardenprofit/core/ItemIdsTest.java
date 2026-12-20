package dev.gardenprofit.core;

import dev.gardenprofit.core.parse.PestParser;
import dev.gardenprofit.core.price.ItemIds;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

/** Buch-/Gemstone-IDs und Symbolzeichen (Fälle aus BlazeUtils-Dumps + Garden-Bücher). */
class ItemIdsTest {
	@Test
	void books() {
		assertEquals("Enchanted Book (Fire Aspect III)", ItemIds.canonical("Enchanted Book (Fire Aspect 3)"));
		assertEquals(Optional.of("ENCHANTMENT_FIRE_ASPECT_3"), ItemIds.guessId("Enchanted Book (Fire Aspect 3)"));
		assertEquals(Optional.of("ENCHANTMENT_ULTIMATE_REITERATE_1"), ItemIds.guessId("Enchanted Book (Duplex I)"));
		assertEquals(Optional.of("ENCHANTMENT_TURBO_CACTI_1"), ItemIds.guessId("Turbo-Cacti I Book"));
		assertEquals(Optional.of("ENCHANTMENT_DEDICATION_4"), ItemIds.guessId("Dedication IV Book"));
		assertEquals(Optional.of("ENCHANTMENT_GREEN_THUMB_1"), ItemIds.guessId("Enchanted Book (Green Thumb I)"));
	}

	@Test
	void gemsAndGlyphs() {
		assertEquals("Fine Opal Gemstone", ItemIds.canonical("\uE027 Fine Opal Gemstone"));
		assertEquals(Optional.of("FINE_OPAL_GEM"), ItemIds.guessId("\uE027 Fine Opal Gemstone"));
		assertEquals("Mutant Nether Wart", PestParser.rare("RARE DROP! \uE027 Mutant Nether Wart x9 (+134)").orElseThrow().item());
	}

	@Test
	void normalItemsUntouched() {
		assertEquals(Optional.empty(), ItemIds.guessId("Enchanted Potato"));
		assertEquals(Optional.empty(), ItemIds.guessId("Jacob's Ticket"));
		assertEquals("Overclocker 3000", ItemIds.canonical("Overclocker 3000"));
	}

	@Test
	void pesterminatorBook() {
		// Nutzer 20.12.: Pesterminator-Buch zum Instant-Sell-Preis (Bazaar „Sold 1x Pesterminator I“)
		org.junit.jupiter.api.Assertions.assertEquals("ENCHANTMENT_PESTERMINATOR_1",
				dev.gardenprofit.core.price.ItemIds.guessId("Pesterminator I").orElse(""));
	}
}
