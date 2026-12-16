package dev.gardenprofit.core;

import dev.gardenprofit.core.price.PriceSource;
import dev.gardenprofit.core.price.Quote;

import java.util.HashMap;
import java.util.Map;

/** Einfache Preistabelle für Tests. */
public final class TestPrices implements PriceSource {
	public final Map<String, Quote> quotes = new HashMap<>();

	/** Gleicher Preis für alle Arten. */
	public TestPrices put(String key, double price) {
		quotes.put(key, new Quote(price, price, price, Double.NaN, Double.NaN));
		return this;
	}

	public TestPrices put(String key, Quote q) {
		quotes.put(key, q);
		return this;
	}

	@Override
	public Quote quote(String itemKey) {
		return quotes.getOrDefault(itemKey, Quote.NONE);
	}
}
