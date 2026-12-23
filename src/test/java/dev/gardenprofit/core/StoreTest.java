package dev.gardenprofit.core;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import dev.gardenprofit.core.price.Valuer;
import dev.gardenprofit.core.track.Ledger;
import dev.gardenprofit.core.track.Settings;
import dev.gardenprofit.core.track.Source;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** T14: Kassenbuch und Einstellungen überleben Speichern/Laden (Gson wie im Spiel). */
class StoreTest {
	final Gson gson = new GsonBuilder().serializeSpecialFloatingPointValues().create();

	@Test
	void ledgerRoundTrip() {
		TestPrices prices = new TestPrices().put("Enchanted Potato", 100);
		Valuer v = new Valuer(prices);
		v.bazaarTaxPercent = 0;
		Ledger l = new Ledger(false, 5);
		l.addIncome(Source.PESTS, "Enchanted Potato", 7, v);
		l.addCoins(Source.BOUNTIFUL, 200);
		l.addCost(Source.SPRAYS, "COMPOST", 2, 800);
		l.count(Source.PESTS, 1);
		l.activeMs = 120_000;
		Ledger back = gson.fromJson(gson.toJson(l), Ledger.class);
		assertEquals(l.profit(v, s -> true), back.profit(v, s -> true), 1e-9);
		assertEquals(1, back.count(Source.PESTS));
		assertEquals(120_000, back.activeMs);
		assertEquals(700 + 200 - 1_600, back.profit(v, s -> true), 1e-9);
	}

	@Test
	void settingsRoundTripKeepsDisabledSource() {
		Settings s = new Settings();
		s.sources.put(Source.VISITORS, false);
		Settings back = gson.fromJson(gson.toJson(s), Settings.class);
		back.fill();
		assertFalse(back.on(Source.VISITORS));
		assertFalse(back.on(Source.VISITOR_ITEMS));
		assertTrue(back.on(Source.PESTS));
		assertEquals(6, back.consumables.size()); // seit 0.2.42 mit Finn's Focaccia
	}
}
