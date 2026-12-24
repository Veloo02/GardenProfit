package dev.gardenprofit.core.track;

import dev.gardenprofit.core.crop.CropType;
import dev.gardenprofit.core.parse.ChatLines;
import dev.gardenprofit.core.parse.ContestClaimParser;
import dev.gardenprofit.core.parse.CropFever;
import dev.gardenprofit.core.parse.ItemAmount;
import dev.gardenprofit.core.parse.Patterns;
import dev.gardenprofit.core.parse.PestParser;
import dev.gardenprofit.core.parse.PestTabParser;
import dev.gardenprofit.core.parse.PlotMenuParser;
import dev.gardenprofit.core.parse.RareCropParser;
import dev.gardenprofit.core.parse.SackChangeParser;
import dev.gardenprofit.core.parse.SidebarParser;
import dev.gardenprofit.core.parse.SprayParser;
import dev.gardenprofit.core.parse.VisitorOfferParser.Offer;
import dev.gardenprofit.core.price.Valuer;

import java.util.ArrayDeque;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Matcher;

/**
 * Zentrale Logik ohne Minecraft: bekommt Chatzeilen, Sidebar, Werkzeug-Zähler, Inventar und Visitor-Angebote
 * und bucht in Session + Total. Regeln gegen Doppelzählung: DATENMODELL §6.
 */
public final class GardenTracker {
	/** Pest-Coins: Purse-Zuwachs 1.000–10.000 höchstens 2 s nach einem Kill (G3). */
	public static final long PEST_COINS_MIN = 1_000, PEST_COINS_MAX = 10_000, PEST_COINS_MS = 2_000;
	public static final String DONATED_SUFFIX = " (donated)";

	private final Settings settings;
	private final Valuer valuer;
	private final SessionManager sessions;
	private final ActiveClock clock = new ActiveClock();
	private final FarmingCounter counter = new FarmingCounter();
	private final BountifulMatcher bountiful = new BountifulMatcher();
	private final PurseWatcher purse = new PurseWatcher();
	private final ConsumableWatcher consumables = new ConsumableWatcher();
	private final VisitorTracker visitors = new VisitorTracker();
	private final CropFever fever = new CropFever();
	private final ContestClaimParser contests = new ContestClaimParser();
	/** Mayor-Items (Grand Feast, Fine Flour) in eigener Zeile, wenn Finnegan im Amt ist. */
	private final Finnegan finnegan = new Finnegan();
	/** Item-Zugänge über Sacks + Inventar (DATENMODELL §6a). */
	private final ItemFlow flow = new ItemFlow(this::itemBooking);
	private long lastInGardenAt = Long.MIN_VALUE / 4;
	/** Ersatz, wenn keine Sack-Meldungen kommen (Hypixel-Einstellung aus): Crops vom Werkzeug-Zähler. */
	public static final long CROP_WAIT_MS = 45_000, SACKS_DEAD_MS = 120_000;
	private record CropGain(CropType crop, long amount, long at, boolean greenhouse) {
	}
	private final ArrayDeque<CropGain> cropBuffer = new ArrayDeque<>();
	private long lastSackAt = Long.MIN_VALUE / 4;
	private long sackMessages;

	private boolean inGarden;
	private long lastKillAt = Long.MIN_VALUE / 4;
	private boolean toolHasBountiful;
	/** Gehaltenes Werkzeug ohne Zähler → Hinweis im Panel. */
	private boolean noCultivating;

	public GardenTracker(Settings settings, Valuer valuer, SessionManager sessions) {
		this.settings = settings;
		this.valuer = valuer;
		this.sessions = sessions;
		applySettings();
	}

	/** Nach Änderungen der Einstellungen aufrufen. */
	public void applySettings() {
		valuer.mode = settings.priceSource;
		valuer.brassMode = settings.brassMode;
		valuer.brassCustom = settings.brassCustom;
		valuer.countMedals = settings.countMedals;
		valuer.ignoreSprayItems = settings.ignoreSprayItems;
		valuer.bazaarTaxPercent = settings.bazaarTaxPercent;
		clock.setAfkMs(settings.afkSeconds * 1000L);
		consumables.setTracked(settings.consumables);
	}

	public Settings settings() {
		return settings;
	}

	public Valuer valuer() {
		return valuer;
	}

	public SessionManager sessions() {
		return sessions;
	}

	public ConsumableWatcher consumables() {
		return consumables;
	}

	public ItemFlow flow() {
		return flow;
	}

	public boolean inGarden() {
		return inGarden;
	}

	/** AFK: Uhr steht, bis wieder etwas passiert. */
	public boolean afk(long now) {
		return !clock.active(now);
	}

	/** Stop/Resume aus dem Inventar: Tracker an/aus (Uhr und Buchungen). */
	public void setStopped(boolean stopped) {
		settings.enabled = !stopped;
	}

	public boolean stopped() {
		return !settings.enabled;
	}

	public boolean noCultivating() {
		return noCultivating;
	}

	private boolean tracking() {
		return settings.enabled;
	}

	// ------------------------------------------------------------------ Greenhouse-Plots

	/** Aufenthalt im Greenhouse-Plot (Sidebar-Proben, ~0,5 s Abstand), für Sack-Meldungen mit Zeitraum. */
	private final ArrayDeque<long[]> ghSamples = new ArrayDeque<>();
	private boolean inGreenhouse;
	private long lastNow;
	/** Zeitraum der gerade verarbeiteten Sack-Meldung, sonst -1 (= jetzt). */
	private long routeWindowMs = -1;

	private String plot;
	/** Seit wann der Spieler im aktuellen Plot steht (für das automatische Lernen). */
	private long plotSince;
	/** Einstellungen hat der Tracker selbst geändert (Greenhouse-Plot gelernt) → speichern. */
	private boolean settingsDirty;

	/** @return true einmal nach einer eigenen Änderung der Einstellungen (dann speichern) */
	public boolean takeSettingsDirty() {
		boolean d = settingsDirty;
		settingsDirty = false;
		return d;
	}

	/** Plot-Menü offen: dort markierte Greenhouse-Plots übernehmen (ersetzt die Liste). */
	public void onPlotMenu(String title, List<PlotMenuParser.Slot> slots) {
		List<String> gh = PlotMenuParser.greenhousePlots(title, slots);
		if (gh != null && settings.setGreenhousePlots(gh)) settingsDirty = true;
	}

	/** Plotname aus der Sidebar („4“), null außerhalb eines Plots. */
	public String plot() {
		return plot;
	}

	public boolean inGreenhouse() {
		return inGreenhouse;
	}

	/** War der Spieler im Zeitraum (bis jetzt) überwiegend im Greenhouse? Ohne Proben: Stand jetzt. */
	private boolean mostlyGreenhouse(long windowMs) {
		int all = 0, gh = 0;
		for (long[] x : ghSamples) {
			if (x[0] < lastNow - windowMs || x[0] > lastNow) continue;
			all++;
			if (x[1] != 0) gh++;
		}
		return all == 0 ? inGreenhouse : gh * 2 >= all;
	}

	public Finnegan finnegan() {
		return finnegan;
	}

	/** Finnegans Items in seine Zeile, sonst Farming/Pests aus einem Greenhouse-Plot als Greenhouse (Nutzerwunsch 20.12.). */
	private Source route(Source s, String item) {
		if (!s.cost && s != Source.CONTESTS && finnegan.owns(item)) return Source.FINNEGAN;
		if (s != Source.FARMING && s != Source.BOUNTIFUL && s != Source.PESTS) return s;
		boolean gh = routeWindowMs < 0 ? inGreenhouse : mostlyGreenhouse(routeWindowMs);
		return gh ? Source.GREENHOUSE : s;
	}

	private void income(Source s, String item, long amount) {
		add(route(s, item), item, amount);
	}

	/** Einnahme auf genau diese Quelle buchen (ohne Greenhouse-Zuordnung nach dem aktuellen Plot). */
	private void add(Source s, String item, long amount) {
		if (!tracking() || !settings.on(s) || amount <= 0) return;
		sessions.session().addIncome(s, item, amount, valuer);
		Ledger t = sessions.totalOrNull();
		if (t != null) t.addIncome(s, item, amount, valuer);
	}

	private void sold(Source s, String item, long amount, double coins) {
		if (!settings.enabled || !settings.on(s) || amount <= 0) return;
		sessions.session().addSold(s, item, amount, coins);
		Ledger t = sessions.totalOrNull();
		if (t != null) t.addSold(s, item, amount, coins);
	}

	/** Buchung aus {@link ItemFlow}: auch negativ (Item im Inventar verbraucht/weggeworfen). */
	/** Composter-Menü offen (für das Fuel-Fenster). */
	public boolean composterOpen() {
		return flow.composterOpen();
	}

	private void itemBooking(Source s, String item, long amount) {
		s = route(s, item);
		if (s.cost) {
			// Composter: Input zum Verkaufswert (war vorher Profit), Fuel zum Kaufpreis
			cost(s, item, amount, s == Source.COMPOSTER_INPUT ? valuer.income(item) : Double.NaN);
			if (s == Source.COMPOSTER_FUEL) count(s, amount);
			return;
		}
		if (amount > 0) {
			income(s, item, amount);
			return;
		}
		if (!tracking() || !settings.on(s) || amount == 0) return;
		sessions.session().addIncome(s, item, amount, valuer);
		Ledger t = sessions.totalOrNull();
		if (t != null) t.addIncome(s, item, amount, valuer);
	}

	private void coins(Source s, long coins) {
		s = route(s, null);
		if (!tracking() || !settings.on(s) || coins <= 0) return;
		sessions.session().addCoins(s, coins);
		Ledger t = sessions.totalOrNull();
		if (t != null) t.addCoins(s, coins);
	}

	private void cost(Source s, String item, long amount, double unitPrice) {
		if (!tracking() || !settings.on(s) || amount <= 0) return;
		double p = Double.isNaN(unitPrice) ? valuer.cost(item) : unitPrice;
		sessions.session().addCost(s, item, amount, p);
		Ledger t = sessions.totalOrNull();
		if (t != null) t.addCost(s, item, amount, p);
	}

	private void count(Source s, long n) {
		if (!tracking() || !settings.on(s)) return;
		sessions.session().count(s, n);
		Ledger t = sessions.totalOrNull();
		if (t != null) t.count(s, n);
	}

	private void activity(long now) {
		clock.activity(now);
	}

	// ------------------------------------------------------------------ Eingänge

	/** Eine Chatzeile (bereinigt). */
	public void onChat(String clean, long now) {
		if (clean == null || clean.isEmpty()) return;
		purse.onChat(clean, now);
		// G23 Kaufpreis merken – überall, nicht nur in der Garden (gekauft wird im Hub/AH)
		if (!sessions.simulating()) ChatLines.purchase(clean).ifPresent(p -> consumables.onPurchase(p.item(), p.amount(), p.unitPrice()));
		ChatLines.buff(clean).ifPresent(e -> consumables.onBuff(e, now));
		contests.onChat(clean, now).ifPresent(c -> bookContest(c, now));
		// Pesterminator-Buch zählt erst beim Bazaar-Verkauf, zum echten Erlös (Nutzerwunsch 20.12.; Drop-Zeile unklar)
		Matcher sale = Patterns.get("bazaarSold").matcher(clean);
		if (sale.matches() && !sessions.simulating()) {
			String item = sale.group("item").strip();
			if (Patterns.get("soldOnSale").matcher(item).matches()) {
				sold(Source.PESTS, item, Patterns.number(sale.group("amount")),
						Patterns.decimal(sale.group("price")));
				return;
			}
		}
		if (!inGarden) return;

		if (Patterns.get("supercraft").matcher(clean).matches()) {
			flow.onSupercraft(now);
			return;
		}
		// Shards von Pests (Charm): direkt buchen, landen in der Hunting Box (kein Sack/Inventar)
		Matcher shard = Patterns.get("charmShard").matcher(clean);
		if (shard.matches()) {
			income(Source.PESTS, shard.group("item").strip(), Patterns.number(shard.group("n")));
			activity(now);
			return;
		}
		// Grand Feast: Seasoning gespendet → 1 Kernel. Kernels gibt es nur unter Finnegan
		Matcher kernel = Patterns.get("kernelGain").matcher(clean);
		if (kernel.matches()) {
			finnegan.evidence(now);
			long n = Character.isDigit(kernel.group("n").charAt(0)) ? Patterns.number(kernel.group("n")) : 1;
			add(Source.FINNEGAN, Valuer.KERNEL, n);
			count(Source.FINNEGAN, n);
			activity(now);
			return;
		}
		Matcher pick = Patterns.get("compostPickup").matcher(clean);
		if (pick.matches()) {
			long n = Long.parseLong(pick.group("n").replace(",", ""));
			// sofort buchen, späterer Sack-/Inventar-Zugang wird verschluckt
			income(Source.COMPOSTER, "Compost", n);
			flow.expect(Source.COMPOSTER, "Compost", n, false, now);
			activity(now);
			return;
		}
		if (Patterns.get("composterAdded").matcher(clean).matches()) {
			flow.onComposter(now);
			activity(now);
			return;
		}
		Optional<PestParser.Drop> drop = PestParser.drop(clean);
		if (drop.isPresent()) {
			PestParser.Drop d = drop.get();
			// sofort buchen (kein Warten auf die Sack-Meldung); der spätere Sack-Zugang wird nur noch verschluckt
			income(Source.PESTS, d.item(), d.amount());
			flow.expect(Source.PESTS, d.item(), d.amount(), false, now);
			if (d.countsKill()) {
				count(Source.PESTS, 1);
				lastKillAt = now;
			}
			activity(now);
			return;
		}
		Optional<ItemAmount> fev = fever.onChat(clean, now);
		if (fev.isPresent()) {
			income(Source.FARMING, fev.get().item(), fev.get().amount());
			flow.expect(Source.FARMING, fev.get().item(), fev.get().amount(), false, now);
			return;
		}
		Optional<ItemAmount> rare = PestParser.rare(clean);
		// „RARE DROP! Enchanted Book“ nennt die Verzauberung nicht → Pesterminator zählt beim Bazaar-Verkauf
		if (rare.isPresent() && rare.get().item().equalsIgnoreCase("Enchanted Book")) return;
		if (rare.isPresent()) {
			income(Source.PESTS, rare.get().item(), rare.get().amount());
			flow.expect(Source.PESTS, rare.get().item(), rare.get().amount(), false, now);
			return;
		}
		Optional<RareCropParser.RareCrop> rc = RareCropParser.parse(clean);
		if (rc.isPresent()) {
			// gespendet: kommt nie an, Wert 0 – nur zur Anzeige direkt buchen
			// (Seasoning steht im Grand Feast schon als Kernel im Kassenbuch)
			if (rc.get().donated() && finnegan.grandFeast() && rc.get().item().equalsIgnoreCase("Seasoning")) return;
			if (rc.get().donated()) income(Source.FARMING, rc.get().item() + DONATED_SUFFIX, 1);
			else {
				income(Source.FARMING, rc.get().item(), 1);
				flow.expect(Source.FARMING, rc.get().item(), 1, false, now);
			}
			return;
		}
		Optional<ItemAmount> spray = SprayParser.parse(clean);
		if (spray.isPresent()) {
			cost(Source.SPRAYS, spray.get().item(), spray.get().amount(), Double.NaN);
			count(Source.SPRAYS, spray.get().amount()); // Nutzer: Anzahl verbrauchter Köder zählen, nicht Sprühvorgänge
			activity(now);
			return;
		}
		Optional<String> accepted = ChatLines.visitorAccepted(clean);
		if (accepted.isPresent()) {
			activity(now);
			visitors.onAccepted(accepted.get(), now).ifPresent(o -> bookVisitor(o, now));
		}
	}

	private void bookVisitor(Offer o, long now) {
		count(Source.VISITORS, 1);
		for (ItemAmount r : o.rewards()) {
			income(Source.VISITORS, r.item(), r.amount());
			flow.expect(Source.VISITORS, r.item(), r.amount(), false, now); // landet evtl. im Sack: nicht doppelt
		}
		for (ItemAmount r : o.required()) cost(Source.VISITOR_ITEMS, r.item(), r.amount(), Double.NaN);
		if (!o.required().isEmpty()) count(Source.VISITOR_ITEMS, 1); // HUD: „Visitor items: N“ = bediente Visitors
	}

	private void bookContest(ContestClaimParser.Claim c, long now) {
		activity(now);
		count(Source.CONTESTS, c.contests());
		for (ItemAmount r : c.rewards()) {
			income(Source.CONTESTS, r.item(), r.amount());
			flow.expect(Source.CONTESTS, r.item(), r.amount(), false, now);
		}
	}

	/** Sidebar (alle 10 Ticks). @param menuOpen Container-Menü offen */
	public void onSidebar(SidebarParser.Info info, boolean menuOpen, long now) {
		inGarden = info.inGarden();
		lastNow = now;
		String p = inGarden ? info.plot() : null;
		if (!Objects.equals(p, plot)) plotSince = now;
		plot = p;
		inGreenhouse = inGarden && settings.greenhousePlot(info.plot());
		ghSamples.addLast(new long[]{now, inGreenhouse ? 1 : 0});
		flow.greenhouse = inGreenhouse;
		while (!ghSamples.isEmpty() && ghSamples.peekFirst()[0] < now - 180_000) ghSamples.pollFirst();
		if (inGarden) lastInGardenAt = now;
		purse.setMenuOpen(menuOpen, now);
		long gain = purse.observe(info.purse(), now);
		if (gain <= 0 || !inGarden) return;
		if (now - lastKillAt <= PEST_COINS_MS && gain >= PEST_COINS_MIN && gain <= PEST_COINS_MAX) {
			coins(Source.PESTS, gain);
			lastKillAt = Long.MIN_VALUE / 4; // eine Gutschrift pro Kill
			return;
		}
		if (toolHasBountiful && bountiful.onPurseGain(gain, now)) coins(Source.BOUNTIFUL, gain);
	}

	/**
	 * Gehaltenes Item (jeden Tick). @param toolId SkyBlock-ID oder null @param toolKey UUID (sonst ID)
	 * @param cultivating Zähler oder -1 @param hasBountiful Reforge Bountiful @param night Server-Nacht (Moonflower)
	 */
	public void onHeldTool(String toolId, String toolKey, long cultivating, boolean hasBountiful, boolean night, long now) {
		CropType crop = CropType.byTool(toolId, night);
		if (crop == null) {
			noCultivating = false;
			return;
		}
		toolHasBountiful = hasBountiful;
		noCultivating = cultivating < 0 && hasBountiful;
		if (!inGarden) return;
		long d = counter.observe(toolKey, cultivating);
		if (d <= 0) return;
		// Crops selbst zählen über Sacks/Inventar (ItemFlow); der Zähler dient nur noch Bountiful und der Aktivzeit
		activity(now);
		bountiful.onCrops(d, now);
		cropBuffer.add(new CropGain(crop, d, now, inGreenhouse));
	}

	/**
	 * Vorläufiger Farming-Wert: Crops vom Werkzeug-Zähler, die noch in keiner Sack-Meldung standen. Nur für die Anzeige
	 * (gespeichert wird erst, was die Sack-Meldung bzw. das Inventar meldet) – damit das Panel nicht 30 s hinterherhängt.
	 */
	public double pendingFarming() {
		return pending(Source.FARMING);
	}

	/** Wie {@link #pendingFarming}, getrennt nach FARMING und GREENHOUSE (im Greenhouse-Plot geerntet). */
	public double pending(Source s) {
		if (s != Source.FARMING && s != Source.GREENHOUSE || !tracking() || !settings.on(s)) return 0;
		double sum = 0;
		for (CropGain c : cropBuffer) {
			if (c.greenhouse() != (s == Source.GREENHOUSE)) continue;
			for (Map.Entry<String, Long> e : c.crop().split(c.amount()).entrySet()) sum += e.getValue() * valuer.income(e.getKey());
		}
		return sum;
	}

	/** Zuletzt eine Sack-Meldung mit gezähltem Sack gesehen (für Dump). */
	public long lastSackAt() {
		return lastSackAt;
	}

	public long sackMessages() {
		return sackMessages;
	}

	/** Werkzeug-Zähler als Ersatz: nur wenn seit {@link #SACKS_DEAD_MS} keine Sack-Meldung kam. */
	private void flushCrops(long now) {
		while (!cropBuffer.isEmpty() && cropBuffer.peekFirst().at() + CROP_WAIT_MS <= now) {
			CropGain c = cropBuffer.pollFirst();
			if (now - lastSackAt <= SACKS_DEAD_MS) continue;
			for (Map.Entry<String, Long> e : c.crop().split(c.amount()).entrySet())
				add(c.greenhouse() ? Source.GREENHOUSE : Source.FARMING, e.getKey(), e.getValue());
		}
	}

	/** G12 Sack-Meldung. */
	public void onSack(List<SackChangeParser.Change> changes, long now) {
		onSack(changes, 30_000, now);
	}

	/** G12 mit Zeitraum aus „(Last 28s.)“. */
	public void onSack(List<SackChangeParser.Change> changes, long windowMs, long now) {
		if (changes.stream().anyMatch(c -> SackChangeParser.tracked(c.sack()))) {
			lastSackAt = now;
			sackMessages++;
			cropBuffer.removeIf(c -> c.at() <= now); // diese Crops stehen in der Sack-Meldung
		}
		lastNow = now;
		// Mutations Sack wächst, Spieler stand die ganze Zeit im selben Plot → das ist ein Greenhouse-Plot
		if (inGarden && plot != null && now - plotSince >= windowMs
				&& changes.stream().anyMatch(c -> c.delta() > 0 && SackChangeParser.greenhouse(c.sack()))
				&& settings.learnGreenhousePlot(plot)) {
			settingsDirty = true;
			inGreenhouse = true;
			for (long[] x : ghSamples) if (x[0] >= plotSince) x[1] = 1; // auch diese Meldung zählt schon als Greenhouse
		}
		routeWindowMs = windowMs;
		flow.greenhouse = mostlyGreenhouse(windowMs);
		try {
			flow.onSack(changes, inGarden || now - lastInGardenAt <= ItemFlow.EXPECT_MS, windowMs, now);
		} finally {
			routeWindowMs = -1;
			flow.greenhouse = inGreenhouse;
		}
	}

	/** Eigenes Inventar nach Anzeigenamen (für Sack-Items, die ins Inventar gehen). */
	public void onGardenInventory(Map<String, Long> byName, boolean menuOpen, String menuTitle, long now) {
		if (menuOpen && ItemFlow.grandFeast(menuTitle)) finnegan.evidence(now);
		flow.onInventory(byName, menuOpen, menuTitle, now);
	}

	/** Eigenes Inventar (Item-ID → Anzahl). */
	public void onInventory(Map<String, Integer> counts, boolean screenOpen, boolean dropRecent, long now) {
		book(consumables.onInventory(counts, screenOpen, dropRecent, now));
	}

	private void book(List<ConsumableWatcher.Used> used) {
		for (ConsumableWatcher.Used u : used) {
			cost(Source.CONSUMABLES, u.id(), u.amount(), u.unitPrice());
			count(Source.CONSUMABLES, u.amount());
		}
	}

	/** Pests-Widget der Tab-Liste (Cooldown, Spray, befallene Plots). */
	private PestTabParser.Info pestTab = PestTabParser.Info.EMPTY;

	public PestTabParser.Info pestTab() {
		return pestTab;
	}

	public void onPestTab(PestTabParser.Info info) {
		pestTab = info;
	}

	/** Angebot des gerade offenen Visitor-Menüs. */
	public Optional<Offer> openOffer(String title, long now) {
		return visitors.open(title, now);
	}

	/** G9: Angebot im Visitor-Menü gesehen. */
	public void onVisitorOffer(String visitor, Offer offer, long now) {
		visitors.onOffer(visitor, offer, now);
		activity(now);
	}

	/** Jeden Tick. @return true = automatisch neue Session begonnen */
	public boolean tick(long now) {
		book(consumables.resolve(now));
		flow.tick(now);
		flushCrops(now);
		finnegan.tick(now);
		contests.flush(now).ifPresent(c -> bookContest(c, now));
		long add = clock.tick(now, inGarden && tracking());
		return sessions.tick(now, inGarden, settings.newSessionMinutes * 60_000L, add);
	}

	/** Welt-/Serverwechsel. */
	public void onWorldChange() {
		consumables.resetInventory();
		flow.resetInventory();
		purse.reset();
		fever.reset();
		bountiful.clear();
		pestTab = PestTabParser.Info.EMPTY;
		inGarden = false;
	}

	/** Simulation Start/Ende: offene Erwartungen und wartende Zugänge verwerfen (gehören zur anderen Session). */
	public void clearPending() {
		flow.clearPending();
		finnegan.clearEvidence();
	}

	/** Nur für Simulation/Tests: Garden-Status direkt setzen. */
	public void setInGarden(boolean v) {
		inGarden = v;
	}
}
