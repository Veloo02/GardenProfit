package dev.gardenprofit.core.price;

/** Rohe Marktpreise (im Spiel: PriceService, in Tests: Map). Schlüssel = Item-ID oder Anzeigename. */
public interface PriceSource {
	/** @return Preise oder {@link Quote#NONE} */
	Quote quote(String itemKey);
}
