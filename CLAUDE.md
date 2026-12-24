# GardenProfit – Anweisungen für Claude Code

Ein clientseitiger Fabric-Mod für **Hypixel SkyBlock**: **ein** Profit-Tracker für die Garden (Farming, Bountiful, Pests, Visitors, Contests, Greenhouse, Composter, minus Kosten) mit Session-, Pro-Stunde- und Gesamtwert.

**Eigenständiges Projekt mit eigenem Repo** (`Veloo02/GardenProfit`, eigene Mod-ID `gardenprofit`, eigene Jar). Kein Teil von BlazeUtils, keine Abhängigkeit davon. Beide Mods können nur gleichzeitig im `mods`-Ordner liegen.
- **Im BlazeUtils-Repo nie etwas ändern, committen oder pushen.** Es dient nur als Vorlage zum Abschauen/Kopieren (gleicher Besitzer), siehe `docs/WIEDERVERWENDEN.md`. Bei Bedarf schreibgeschützt in einen Nebenordner außerhalb dieses Repos klonen.

## Stand (24.12.2026, 0.2.44) – ZUERST LESEN
- **Meilenstein 1 gebaut**, Build grün gegen echtes MC 26.2 **und** 26.3 (eine Jar für beide), **132 JUnit-Tests grün** (`src/test/java/dev/gardenprofit/core/`).
- Im Dev-Client (Einzelspieler) geprüft: Mod lädt, `/gp sim` füllt das Panel (sieht aus wie `docs/mockup-hud.png`), Einstellungsseite, Breakdown-Seite, Speichern. Der Nutzer testet auf Hypixel und schickt Dumps → Dump-Plan in `docs/HYPIXEL-SIGNALE.md`.
- Umgesetzt: T1–T7, T11–T14, E1–E12, B1–B5, X1–X5. T8 Contests (Chat-Block), T9 Greenhouse (seit 0.2.36) und T10 Composter (seit 0.2.25) sind drin, die mit ❓ markierten Spieltexte brauchen noch Dumps.
- **0.2.44 (Nutzer: „weiter arbeiten“ → offene ❓ mit NEU-REPO und SkyHanni vom 22.12. abgeglichen, nichts davon vom Nutzer gemeldet):** Preise 0 behoben: Field Mouse/Beetle/Earthworm Shard (`PriceService.ID_OVERRIDES`), Turbo-Cacti/Turbo-Cocoa (`ItemIds.ALIAS`), Essence, „Dedication IV“ ohne „Book“. Visitor-Lore: Herz bei Charmed Visitors („+150 Brass ❤“ zählte 0), nach den Belohnungen kommen Hinweise („Missing items!“ …) → nicht mehr als Belohnung. Melon: heißt in Sack/Inventar „Melon Slice“ (`CropType.byLabel`), der Block nur „Enchanted Melon“; zweite Pressstufe jetzt mengengenau (`ItemFlow.without`) und mit Hay Bale. Supercraft eines Stücks ohne „x1“. Sunset-Buch (Lunar Moth) zählt wie Pesterminator beim Bazaar-Verkauf, beide haben keine Drop-Zeile. Bestätigt: Mutations Sack, „Greenhouse Plot“, Composter/Craft Item, alle Crop-IDs und Faktor 160. Gegenprobe: alle 9 Dumps (2.121 Zeilen) durch alten und neuen `core/` geschickt → gleiche Buchungen. Tests `GameDataTest`.
- **0.2.43 (Nutzerwunsch: „mehr garden features so hotkeys“, per Rückfrage ausgewählt):** (1) **Garden-Hotkeys** `mc/Hotkeys`: Set spawn, Garden spawn, nächster Pest-Plot, Barn, Desk, Sacks, Wardrobe, Pets. Einzige Stelle, die an Hypixel sendet, siehe Hypixel-Regel 1. Unbelegt, Controls → GardenProfit. `core/track/HotkeyGate`: Halten zählt einmal, 1 s Sperre. Pest-Plot aus der Tab-Liste (`Plots:`), nächster nach Raster `GardenPlots`. `/wardrobe` nicht belegt gefunden (❓), Rest aus SkyHanni. (2) **Timer** unten im Panel: Pest-Cooldown und Spray des aktuellen Plots, unverändert aus der Tab-Liste (`PestTabParser`, E14). (3) **Visitor-Fenster** links neben dem Visitor-Menü: Belohnung minus Items (`PanelLines.visitorOffer`, E15). G24 bestätigt: Lore „Greenhouse Plot“ im Menü „Configure Plots“ (SkyHanni).
- **0.2.42 (Nutzerwunsch: „Finnegan detector … jedes item event etc“):** Eigene Zeile „Finnegan (n kernels)“ (`Source.FINNEGAN`, Schalter auf der Einstellungsseite), Logik in `core/track/Finnegan`. Mayor/Minister aus der Election-API (`mc/ElectionService`, alle 10 min im Preis-Thread; hier gesperrt → ❓ im Dump `== Finnegan ==` prüfen). Entscheidend ist der **Perk**: Grand Feast → 13 Feast-Crops + Feast Flask, Blooming Business → Fine Flour. Ohne API/bei Jerry gilt die Kernel-Zeile oder das Menü „Grand Feast“ 6 h als Beweis. Ist Finnegan nicht im Amt, zählt alles wie vorher (Harvest Feast → Farming). Kernel (Muster `kernelGain`) = Feast I ÷ 25 (`Valuer.kernel`, wie Brass über Green Thumb; vom Nutzer am 23.12. bestätigt). Belohnungen aus Teds Menü (`feastMenu`, `MenuKind.FEAST`) zählen, Carnival Tickets nicht. Finn's Focaccia = Consumable für 50 Kernels. Pest Eradicator, GOATed und +10 % Brass brauchen nichts Eigenes (mehr Pests, Medaillen, Brass stehen schon in deren Zeilen). Quellen: NEU-REPO und SkyHanni vom 22.12. (nur gelesen). Offen: Kernels aus Feast-Milestones (Chatzeile unbekannt → Dump).
- **0.2.41 (Nutzer: „weiter fixen“, beim Durchsehen gefunden, nicht vom Nutzer gemeldet):** Verschieben im **eigenen** Inventar zählte als neuer Drop, weil der Stapel am Mauszeiger nicht mitgezählt wurde (überall bei `ItemFlow.ALWAYS`/gelernten Sack-Items, im Greenhouse bei **jedem** Item; ebenso Rüstung ausziehen). `GameReader` zählt jetzt alles am Spieler (`inventoryMenu` ab Slot 1: 2×2-Feld, Rüstung, Inventar, Offhand, dazu `getCarried()`). Weggeworfen und in 40 s wieder aufgehoben = kein Drop (`transferred` auch bei Inventar-Zugängen). Neue Mutation erst Inventar, dann Sack → nur noch einmal. Greenhouse: Schätzung aus dem Werkzeug-Zähler steht bei Greenhouse statt Farming (`GardenTracker.pending`), die Lern-Meldung zählt schon als Greenhouse, mehr als 3 Treffer im Plot-Menü → ignoriert, Plot-Liste behält 3 Plätze (Absturz in `/gp gh` möglich). Mit echten Mausklicks im Client geprüft (Fabric Client-Gametest in einer Kopie, 26.2 und 26.3): alt bucht Diamanten/Overclocker/Helm/Hacke, neu nichts; HUD-Editor (Ziehen, Pfeile, Rechtsklick) und Texteingabe gehen.
- **0.2.40 (Gesamt-Chat SkyBlockUtils, Nutzer: „Ja push“):** Eine Jar für 26.2 und 26.3. Neue Klasse `mc/Keys` schlägt Tasten-/Mauscodes zur Laufzeit nach (26.3 nutzt SDL: Pfeil links 263 → 80, Rechtsklick 1 → 3, `Type.KEYSYM` → `KEYBOARD`). `GardenProfitClient` nimmt `Keys.keyboard()`, `HudEditorScreen` `Keys.MOUSE_RIGHT`/`LEFT`/`RIGHT`/`UP`/`DOWN` (vorher setzte unter 26.3 ein Linksklick aufs Panel Position/Größe zurück, Pfeiltasten taten nichts). Die drei Dateien sind byte-gleich mit `mods/gardenprofit` in `Veloo02/SkyBlockUtils` (keine Konflikte beim Holen). `fabric.mod.json`: `"minecraft": ">=26.2 <26.4"`. Beide Builds grün, Klassen gleich. Im Client nur in der Gesamt-Mod geprüft (Gesamt-Chat), die Einzel-Jar nicht.
- **0.2.39 (Nutzer: „optimier das“ → Greenhouse automatisch + Code aufräumen):** Greenhouse-Plots werden automatisch gelernt: (1) Plot-Menü offen (Muster `plotMenu` „Configure Plots“, Items `plotItem` „Plot - X“, Lore-Zeile `greenhouseLore` mit „Greenhouse“) ersetzt die Liste (`core/parse/PlotMenuParser`, `GardenTracker.onPlotMenu`); (2) Mutations-Sack-Zugang, während man den ganzen Zeitraum im selben Plot stand → Plot dazu (`Settings.learnGreenhousePlot`, max. 3). Knopf „Add current plot“ in `/gp gh`. Gespeichert über `takeSettingsDirty` im Tick. ❓ Menütitel/Lore ungeprüft → Dump mit offenem Configure-Plots-Menü. Aufräumen: voll qualifizierte Namen → Imports, Imports sortiert, `mostlyGreenhouse` statt doppelter Anteil-Rechnung, `ALWAYS` als `Map.ofEntries` (keine 10-Paare-Grenze mehr). Verhalten sonst unverändert.
- **0.2.38 (Nutzer: „Greenhouse nach main“):** Greenhouse-Stand aus `claude/greenhouse-tab` (0.2.36/0.2.37) ungetestet nach main übernommen. Dump nach Greenhouse-Ernte (Mutationen) weiter offen.
- **0.2.37-greenhouse (Branch `claude/greenhouse-tab`, Nutzerwunsch):** `/gp greenhouse` bzw. `/gp gh` (`gui/GreenhouseScreen`): 1–3 Greenhouse-Plots + Namen wie in der Sidebar („4“), zeigt aktuellen Plot. Alles aus Farming/Bountiful/Pests in diesen Plots → GREENHOUSE (`GardenTracker.route`; Sack-Meldungen nach Anteil der Zeit im Plot im Zeitraum, `ghSamples`). Im Plot zählt außerdem jeder Sack und jeder Inventar-Zugang (`ItemFlow.greenhouse`) → Mutationen, deren Sack/Weg noch unbekannt ist (Dump nach Ernte fehlt).
- **0.2.36-greenhouse (nur Branch `claude/greenhouse-tab`, Nutzerwunsch „abgespalten/forken“):** Greenhouse als eigene Zeile: Sack-Meldungen aus dem „Mutations Sack“ (Muster `greenhouseSack`, auch in `trackedSack`) → Quelle GREENHOUSE (`ItemFlow.defaultSource`). Sack-Name ❓ → Dump nach Greenhouse-Ernte. Erst nach Bestätigung nach main.
- **0.2.35 (Dump 0.2.34):** Pest-Shards: Chat „CHARM! You charmed the Slug and received 2 Keeled Slug Shards!“ (Muster `charmShard`) → sofort Pests (Hunting Box, kein Sack). Preis über Item-Liste (Name), sonst Bazaar-ID `SHARD_<NAME>` (❓ Preis im nächsten Dump prüfen).
- **0.2.34 (Nutzerwunsch):** Wriggling Larva fest 250k (NPC, `Valuer.FIXED`), auch im Inventar gezählt (`ItemFlow.ALWAYS` → Pests). Pest-Coins bleiben (Nutzer). Pest-Shards offen: Chatzeile unbekannt, landen in der Hunting Box → Dump angefordert.
- **0.2.33 (Nutzerwunsch):** Uptime in der Titelzeile hellblau (`§b`, wie „Pest Cooldown“), STOPPED/AFK-Farben bleiben.
- **0.2.32 (Nutzerwunsch + Screenshot):** „Profit Per Hour“ steht jetzt über „Session Profit“ (Haarlinie über Per Hour). Medaillen zeigten „0 ?“: Chip heißt am Bazaar „Mechamind Chip“ → `Valuer.MEDAL_ITEM = MECHAMIND_GARDEN_CHIP` (NEU-REPO). Buch-IDs ohne Namen in der Preisliste → „Turbo-Wheat I“ (`Valuer.bookDisplay`).
- **0.2.31 (Nutzerwunsch):** Pesterminator-Buch zählt nur noch beim Bazaar-Verkauf („[Bazaar] Sold 1x Pesterminator I for 3,373 coins!“, Format aus Dump) zum echten Erlös (`Ledger.addSold`/`sold`, gilt auch außerhalb der Garden), nicht mehr aus Drop/Inventar. „Cheapest fuel“ aus dem Composter-Hover entfernt (nur noch Fenster am Composter-Menü).
- **0.2.30 (Nutzerwunsch):** Squeaky Toy fest 50k (NPC, `Valuer.FIXED`), auch im Inventar gezählt (`ItemFlow.ALWAYS` → Pests).
- **0.2.29 (Nutzer: „Pesterminator als Enchanted Book immer noch nicht drin“):** Bücher im Inventar heißen „Enchanted Book“ → `GameReader.name` nimmt die eine Verzauberung aus `custom_data.enchantments` („Pesterminator I“, `ItemIds.bookFromEnchant`); „pesterminator i“ in `ItemFlow.ALWAYS` (Pests). Chat „RARE DROP! Enchanted Book“ ohne Namen wird nicht gebucht, „Enchanted Book (X)“ → „X“ (`ItemIds.bookName`). Genaue Chatzeile des Drops ungeprüft (Dump).
- **0.2.28 (Nutzerwunsch, Dump 0.2.27):** Eine Zeile je Quelle, Einnahmen minus Ausgaben (`Source.head()`: Farming+Bountiful, Pests+Sprays, Visitors+Visitor items, Composter+Input+Fuel), grün ab 0, rot darunter; Hover teilt in „Profit“/„Costs“. Fuel-Vergleich als eigenes Fenster links neben dem Composter-Menü (`InventoryPanel.registerComposter`, Titel `composterMenu` oder Chat). Inventar-Panel an derselben Stelle wie im HUD (sprang vorher nach links). Zweite Pressstufe im Sack (+Enchanted Baked Potato/-Enchanted Potato, `CropType.SECOND_TIER`) wird ausgelassen → kein Minus bei Farming aus Pest-Drops. Mantid Claw fest 75k, Locust Larva 0, „Pesterminator I“ → `ENCHANTMENT_PESTERMINATOR_1` (Instant Sell). Dump bestätigt „Picked up 13 Compost!“.
- **0.2.27 (Nutzerwunsch):** Chat „Picked up X Compost!“ (Muster `compostPickup`) → sofort Einnahme Composter, Sack-/Inventar-Zugang danach verschluckt. Compost von Pests bleibt beim Spray-Filter 0. Genauer Wortlaut noch ungeprüft (Dump).
- **0.2.26 (Nutzerwunsch):** Hover über Composter-Zeilen zeigt „Cheapest fuel“: Oil Barrel/Volta 10k, Sunflower Oil 20k, Biofuel 3k Fuel (SkyHanni-REPO `constants/Garden.json`, `Valuer.COMPOSTER_FUEL`), Instant Buy je 1k Fuel, günstigstes zuerst (`Valuer.fuelRanking`). Nur Kaufen, kein Craften.
- **0.2.25 (Nutzerwunsch, Dump 0.2.21): Composter (T10).** Composter-Menü per Titel oder Chat „Added … organic matter/fuel to the composter!“ (`ItemFlow.onComposter`). Eingefüllte Crops/Farm-Items = „Composter input“ (Verkaufswert), Rest = „Composter fuel (n)“ (Instant Buy), abgeholtes Compost = Quelle Composter (Spray-Filter nur noch für Pests, `Valuer.income(Source, key)`). Supercraft („You Supercrafted …“, `ItemFlow.onSupercraft`): Farm-Item-Minus der Sack-Meldung = verbrauchte Zutaten → vorher 50 Box of Seeds + 4.000 Enchanted Seeds doppelt. Sack-Minus hebt wartende Inventar-Zugänge jetzt immer auf (auch mit Menü). Biofuel fest 2,5k. Menütitel Composter/Crafting noch ungeprüft → Dump.
- **0.2.24 (Nutzerwunsch):** Einnahmen-Zeilen (Farming, Pests, Visitors, Contests …) ganz grün, Ausgaben rot.
- **0.2.23 (Nutzerwunsch):** Beady Eyes fest 25k (NPC, `Valuer.FIXED`).
- **0.2.22 (Nutzerwunsch):** Haarlinie über „Session Profit“ (`ProfitPanel`, +4 px), Ausgaben-Zeilen (Sprays used, Consumables, Visitor items, Composter input) ganz rot. Im Dev-Client angesehen.
- **0.2.21 (Dump 0.2.17, Panel 8,45M vs Breakdown 9,2M):** Abgänge ohne Menü zählen nur noch bei Crops/Farm-Items (Compactor) als Minus. Andere Drops, die später benutzt/verkauft/weggeworfen werden (Overclocker aufs Tool, Capsule, Köder), bleiben Profit; Inventar-Abgang wird als `transferred` gemerkt (Sack-Zugang danach verschluckt), Sack-Abgang ohne Inventar-Zugang verfällt ohne Minus. Rarefinder Chip fest 1M. Brass mit Bazaar-Steuer. Mengen im Dump passen zu „Sell Sacks Now“.
- **0.2.20 (Nutzerwunsch):** Medaillen (Contest-Claim „+8 gold medals“) → Gold-Gegenwert (2 Bronze = 1 Silber, 4 Silber = 1 Gold, `Valuer.goldMedals`) × Bazaar-Preis „Mecha Mind Chip“ (1 Gold = 1 Chip, `Valuer.MEDAL_ITEM`) statt Tickets. Instant Sell = 0 am Bazaar → Wert 0, kein Ausweichen auf Sell Offer (`PricePick`, z. B. Turbo-Wheat-Buch). Kostenzeilen wie „Sprays used (5): -35k“ (Anzahl links).
- **0.2.19 (Nutzerwunsch):** Pest-Drops fest: Clipped Wings 25k, Chirping Stereo 100k (`Valuer.FIXED`), beide auch im Inventar gezählt (`ItemFlow.ALWAYS` → Pests).
- **0.2.18 (Nutzerwunsch):** Zähler links beim Namen („Pests (26 kills)“, „Visitors (3)“), Wert rechtsbündig wie die anderen Zeilen.
- **0.2.17 (Nutzer: „150k falsch bei 5-min-Test ist fatal“):** „Sell Sacks Now“: Summe der Zeilen 5.723.103, „You earn“ 5.665.869 = genau −1,00 % Bazaar-Steuer. Tracker rechnete ohne Steuer → `Valuer.afterTax` zieht `bazaarTaxPercent` (Standard 1, nur config.json) von Bazaar-Preisen ab (nicht NPC/BIN/feste Werte). Unser Sack-Anteil im Dump 0.2.12: 5,725M vs 5,723M vor Steuer → Mengen/Preise passen, Rest war die Steuer.
- **0.2.16 (Nutzer: „Item-Coins immer etwas daneben, 150k“):** Bazaar-Preise aus dem Orderbuch (`sell_summary[0]` = Instant Sell, `buy_summary[0]` = Sell Offer/Instant Buy) statt `quick_status` (Mittel der obersten 2 %), Ersatz quick_status. Wie „Sell Sacks Now“ (Cropie 25.001 vs 24.164). Gegen die echte API hier nicht prüfbar (api.hypixel.net im Container gesperrt) → Vergleich beim Nutzer.
- **0.2.15 (Dump 0.2.12 + Sell Sacks 5,67M):** Mengen passen alle. Panel zeigte kurz ~300–490k weniger: 6 Vinyls aus dem Vinyl Sack ins Inventar genommen (Minus-Zeile ohne Menü) → sofort Minus, Inventar-Zugang erst nach 35 s. Jetzt: Minus-Zeile hebt wartende Inventar-Zugänge auf bzw. wartet 40 s (`ItemFlow.withdrawn`) auf den Zugang, erst dann Verlust. Session/Per Hour/Total als Kurzzahl (`Fmt.shortNumber`, Nutzerwunsch).
- **0.2.14 (Nutzerwunsch):** Overclocker 3000 fest 250k (NPC, `Valuer.FIXED`).
- **0.2.13 (Nutzerwunsch):** Keine eigene Bountiful-Zeile mehr im Panel: Bountiful steckt im Farming-Wert, im Hover von Farming als Posten „Bountiful coins“. Ledger/Schalter unverändert (Quelle BOUNTIFUL bleibt intern).
- **0.2.12 (Nutzerwunsch, Dump 0.2.11):** Neuer Schalter E13 „Spray items: Ignored/Counted“ (`Valuer.SPRAY_ITEMS`, Standard Ignored → Wert 0). Tool Exp Capsule fest 100k (NPC). Dump-Abgleich mit „Sell Sacks Now“ 3,99M: alle Mengen passen (Hay Bale 12, Ench. Wheat 1.661+613), Rest sind Preisart/Vinyls.
- **0.2.11 (Nutzerwunsch):** Hover über eine Quellenzeile im Inventar-Panel zeigt die Top 10 Posten (`PanelLines.tooltip`, Zeilen-Quellen aus `PanelLines.build(t, sim, rows)`, Flächen in `ProfitPanel.ROWS`), eigener Tooltip links vom Inventar, notfalls kleiner. Kurzzahlen mit einer Nachkommastelle mehr (`Fmt.shortNumber`: 2.71M, 74.52k, 435.3k). Im Dev-Client angesehen.
- **0.2.10 (Nutzer):** Slug-Pet droppt nur noch Common → fest 250k (`Valuer.FIXED` „slug“), Seltenheit-Erkennung aus 0.2.9 wieder entfernt.
- **0.2.9 (Nutzerwunsch):** Feste Werte `Valuer.FIXED`: Quickdraw Chip 25k (NPC, immer im Inventar → Farming wie Rarefinder), Slug-Pet Epic 500k / Legendary 5M. Seltenheit aus der Farbe des Pet-Namens in `PET DROP!` (`PestParser.petRarity`, ChatHook hängt „(Epic)“ an). Brass = Green Thumb ÷ 1.500 zur gewählten Preisart; Dump zeigte `brass: 0.0` → Einstellung „Brass value: Off“ wird einmalig auf Auto gesetzt (`settingsVersion`), Dump zeigt jetzt Modus + Green-Thumb-Preis.
- **0.2.8 (Dump 0.2.6 + Sell Sacks 3,06M):** Farming 1,3M statt ~1,1M: 55.888 Wheat/84.065 Seeds zu viel, weil Minus-Zeilen des Selbst-Pressens ignoriert wurden, sobald im Zeitraum ein Menü offen war. Jetzt wird `-Wheat` bis `+Enchanted Wheat × 160` derselben Meldung immer verrechnet (`ItemFlow.compactedFrom/rawCrop`), nur der Rest folgt der Menü-Regel. Replay des Dumps: Wheat 5.168 = Sack. Pests passten (2,7M vs SkyHanni 2,64M; Enchanted-Crops sind echte Pest-Drops).
- **0.2.7 (Nutzerwunsch):** Vinyls immer zum NPC-Preis, fest 50k pro Stück (`Valuer.VINYL_NPC`, Schlüssel enthält „Vinyl“), unabhängig von der Preisart.
- **0.2.6 (Dump 0.2.3 + Breakdown):** Farming 10× zu hoch, weil Wheat über `ENCHANTED_HAY_BALE/1296` bewertet wurde (≈48 statt ≈2,5) → `CropType.WHEAT` nimmt jetzt `ENCHANTED_WHEAT/160`. Mengen stimmten (155k Wheat ≈ Sack-Inhalt). Sprays: Zähler = verbrauchte Köder aus „with 5 Plant Matter“ (nicht Sprühvorgänge). Bookworm's Favorite Book immer im Inventar (Pests). Total vorher mit falschem Wheat-Preis eingefroren → Nutzer ggf. „Reset total“.
- **0.2.5 (Nutzer: „Delay existiert immer noch“):** Pest-Drops, Rare Crops, Crop Fever werden sofort aus dem Chat gebucht, Sack-Zugang danach nur verschluckt (Erwartung `book=false`). Farming: Panel zeigt sofort eine **Schätzung** aus dem Werkzeug-Zähler (`GardenTracker.pendingFarming`, nur Anzeige, nicht gespeichert), ersetzt durch die echten Sack-Zahlen, sobald die Meldung kommt. Sprays: Nutzer sagt „falsch“, Chatzeile fehlt im Dump → Dump nach dem Sprayen angefordert.
- **0.2.4 (erster echter Dump, 0.2.1):** Sack-Hover hat Hex-Farben `§#55FF55` → `Text.clean` entfernt jetzt `§#RRGGBB` und **jedes** `§x` (Hypixel streut Störcodes wie `§w` in die Sidebar, Purse war kaputt). Sack-Namen `(Agronomy Sack, Agronomy Sack)` / `(Enchanted Agronomy Sack)` → `trackedSack`/`farmingSack` je Teil. Enchanted Agronomy Sack presst selbst (`-640 Wheat`, `+4 Enchanted Wheat`) → Minus-Zeilen werden verrechnet, außer im Zeitraum der Meldung („Last 28s.“) war ein Menü offen. Immer gezählte Inventar-Drops: Overclocker 3000 (Pests), Tool Exp Capsule (Farming, Chat „OVERFLOW!“), Rarefinder Chip (Farming). Inventar-Panel weicht dem Inventar aus, HUD-Panel dort ausgeblendet. Jar heißt jetzt `download/gardenprofit-<version>.jar` (Nutzerwunsch). Screenshots im Dev-Client gehen jetzt über Vulkan (`apt-get install mesa-vulkan-drivers`, Xvfb, `XDG_RUNTIME_DIR`).
- **0.2.3 (Nutzerwunsch):** Uptime rechts in der Titelzeile (+ `AFK`/`STOPPED`), Panel im BlazeUtils-Stil (Titel/Zeit, Haarlinie, Werte rechtsbündig). Im Inventar Knöpfe **Stop/Resume** (= Schalter „Tracker“, hält Uhr und Buchungen an) und **Reset** (zweimal klicken), gezeichnet wie BlazeUtils `SessionInventory` (eigene Klickflächen, `allowMouseClick`). Vergleich mit „Sell Sacks Now“ (3,68M) offen: Nutzer gefragt, ob Sacks am Anfang leer waren; Dump angekündigt.
- **0.2.2:** Erster Hypixel-Vergleich mit SkyHanni-Pest-Tracker: Pests passen (607k vs 552k, Unterschied Pest-Coins/Preisart). Farming „viel zu wenig“ → Fix: gepresste Farming-Items (`CropType.FARM_ITEMS`, Enchanted …/Box of Seeds …) zählen im Inventar mit (vorher: Compactor zog Crops ab, Enchanted-Item zählte nicht). Werkzeug-Zähler wieder Ersatz, wenn 120 s keine Sack-Meldung kam (`GardenTracker.flushCrops`). Dump zeigt `sackMessages`/`lastSack`. Farming-Ursache noch nicht sicher → Dump angefordert.
- **0.2.1:** Nutzer: „Tracker wird nicht angezeigt“ → Garden-Erkennung lockerer (⏣ optional, Pest-Anzeige/Plotnamen) + Ersatz über Tab-Liste `Area: Garden` (Muster `garden`, `tabGarden`); Nutzer bestätigt: Panel wird jetzt angezeigt (26.3, Hypixel). Neu auf Nutzerwunsch: Panel im eigenen Inventar mit Knopf „Reset Session“ (zweimal klicken), `hud/InventoryPanel`. Offen: Nutzer gefragt, was „und so“ im Inventar noch heißt.
- **0.2.0: umgestellt auf Minecraft 26.3** (Nutzerwunsch). Einzige Code-Änderung: `InputConstants.Type.KEYSYM` heißt jetzt `KEYBOARD`. Im Dev-Client lädt die Mod; Fenster startet im Container nicht (neues Render-Backend findet kein GLX-Visual) → HUD auf 26.3 noch nicht angesehen. Letzte 26.2-Jar: Commit `ba6d64a`.
- **0.1.2: Zählen über Sacks + Inventar** (Nutzer: „alles über Sacks, aber manche Items gehen ins Inventar“). Agronomy/Vinyl/Garden Sack (`trackedSack`), Regeln `docs/DATENMODELL.md` §6a, Code `core/track/ItemFlow`. Chat-Zeilen (Pests, Rare Crop, Fever) sind nur noch Erwartungen/Zuordnung; Werkzeug-Zähler nur noch für Bountiful. Gelernte Sack-Items in `sackitems.json`.
- Vorlage BlazeUtils: Gerüst aus `434e26d`, Preislogik aus `3110fb6` (0.3.24) übernommen (nur gelesen, dort nichts geändert):
  Lowest-BIN mit 3 Ausweichquellen (moulberry → hysky.de → tricked.pro, letzte gute zuerst, alte Liste bleibt bei Fehler), HTTP-Status geprüft,
  `core/price/ItemIds` (Buch-/Gemstone-/Runen-IDs, Symbolzeichen weg), Dump-Abschnitt `== Prices ==`. `FixedPrices` bewusst nicht (Blaze-spezifisch).
- Aufbau: Logik komplett in `core/` (ohne Minecraft): `track/GardenTracker` ist die zentrale Klasse (Chat, Sidebar, Werkzeug, Inventar, Visitor-Angebot → Buchungen), `track/PanelLines` baut die HUD-Zeilen, `parse/Patterns` hält alle Spieltext-Muster (in `config.json` → `patterns` überschreibbar). `mc/GameReader` liest jeden Tick, `mc/ChatHook` liest Chat (blendet nie aus).
- Annahmen bis zur Antwort des Nutzers (siehe UEBERGABE.md §5): Visitor-Kosten = Instant Buy; Bountiful nur mit Bountiful-Reforge (`custom_data.modifier`), keine Zeile „Farming coins“; kein `history.json`; ein Stand für alle Profile; kein Pausenmenü-Knopf; Menü-Taste ohne Belegung; Medaillen Standard aus.
- Testen ohne Hypixel: `./gradlew runClient` → Welt → `/gp sim` (45 s, eigene Session, nie ins Total; ohne geladene Preise Demo-Preise), `/gp sim stop`.

## Wichtigste Regel: KLEIN bleiben (Nutzerwunsch)
„Die Mod soll nicht so eskalieren mit Settings, es soll nur Profit-Tracker sein.“
- Genau **ein** HUD-Panel (`docs/HUD.md`), **eine** Einstellungsseite (`FEATURES.md` E1–E12), fünf Befehle.
- Vom Nutzer zusätzlich gewünscht (24.12.): Garden-Hotkeys, Pest-/Spray-Timer, Visitor-Fenster. Sonst bleibt es dabei:
- Keine Extras aus BlazeUtils (Sounds, Erfolge, Ziele, Profile, Farbwähler, Webhooks, Assistenten, Trainer …).
- Neue Ideen: **erst den Nutzer fragen**, nicht einfach bauen.

| Datei | Inhalt |
|---|---|
| `FEATURES.md` | Was gebaut wird (Tracker T1–T14, Einstellungen, Befehle), Prio, Abnahme |
| `docs/PROFITQUELLEN.md` | Jede Einnahme-/Kostenquelle: Erkennung, Bewertung, Sonderfälle |
| `docs/HYPIXEL-SIGNALE.md` | Spieltexte G1–G23 mit Beispielzeilen (→ JUnit) und Status ✅/❓, Dump-Plan |
| `docs/DATENMODELL.md` | Kassenbuch, Session, aktive Zeit, Preise, Speichern, Regeln gegen Doppelzählung |
| `docs/HUD.md` + `docs/mockup-hud.png` | So sieht das Panel aus (Vorbild: `docs/referenz/`) |
| `docs/WIEDERVERWENDEN.md` | Was aus BlazeUtils kopiert wird, Vorlagen aus anderen Mods |
| `docs/TESTFAELLE.md` | Eingabe → erwartete Buchung, direkt als JUnit-Tests |

## Über den Nutzer
- Azubi Fachinformatiker für Systemintegration, spielt Hypixel SkyBlock auf **Minecraft Java 26.3** (seit 20.12.; vorher 26.2).
- Mit ihm **Deutsch**, kurz und praktisch. Bei Unklarheiten fragen statt raten; er liefert Dumps (`/gardenprofit dump`).
- Er will nach jedem Update den **Download-Link** der Jar: Jar als `download/gardenprofit-<version>.jar` (Version im Namen, Nutzerwunsch 20.12.; alte Jar aus `download/` entfernen), pushen, Link mit `main` und mit Commit-Hash nennen. Version in `gradle.properties` bei jedem Update erhöhen.
- Er nutzt den Composter kaum → Composter zuletzt.

## Sprache im Projekt
- Alles, was der Spieler sieht (HUD, Menü, Chat): **Englisch**, kurz, SkyHanni-Stil.
- Code Englisch, Kommentare/Doku Deutsch.

## Technik (wie BlazeUtils, dort verifiziert)
| Was | Version |
|---|---|
| Minecraft | 26.2 und 26.3 in **einer** Jar, Standard-Build 26.3 (nicht obfuskiert: Mojang-Namen, keine `mappings`-Zeile, `implementation` statt `modImplementation`) |
| Java | 25 |
| Fabric Loader | 0.20.1 |
| Fabric Loom | 1.19-SNAPSHOT, Plugin-ID `net.fabricmc.fabric-loom` |
| Fabric API | 0.170.0+26.3 (26.2: 0.161.2+26.2) |
| Gradle | 9.8.2 |
- HUD-Klasse heißt `GuiGraphicsExtractor`, IDs `Identifier`. Farben ARGB → Alpha `0xFF…` nicht vergessen.
- **`main` wird von `Veloo02/SkyBlockUtils` (Gesamt-Mod, Gesamt-Chat) per `git subtree` geholt.** Deshalb muss alles auf 26.2 und 26.3 laufen: vor jedem Push gegen beide bauen (`./gradlew build -Pminecraft_version=26.2 -Pfabric_api_version=0.161.2+26.2` und `-Pminecraft_version=26.3 -Pfabric_api_version=0.170.0+26.3`), Klassen beider Jars vergleichen (nur `MANIFEST.MF` darf abweichen).
- **Nie feste Tasten- oder Mauscodes** (`InputConstants.KEY_*`, `Type.KEYSYM`/`KEYBOARD`, Zahlen, `button() == 1`): immer `mc/Keys`. Fällt beim Bauen nicht auf, da Konstanten eingesetzt werden.
- Abhängigkeiten: nur Fabric API (+ JUnit 5 für Tests). Kein Kotlin, keine Config-Bibliothek.

## Hypixel-Regeln (hart)
1. **Keine Automatisierung:** nie klicken, Tasten drücken, Slots wechseln, Befehle/Chat senden, Menüs bedienen.
   **Einzige Ausnahme (Nutzer, 24.12.):** Garden-Hotkeys in `mc/Hotkeys` – ein Tastendruck des Spielers = genau ein Befehl, nur in der Garden, 1 s Sperre, nie von selbst, nie Befehlsketten, nie Klicks in Menüs. Neue Hotkeys nur nach Rückfrage.
2. **Server-Kommunikation nicht verändern:** keine Pakete senden/abfangen/verzögern. Mixins nur lesend, `"defaultRequire": 0`.
3. **Nichts Unsichtbares anzeigen.** 4. **Keine Spielmechanik ändern.**
5. Erlaubt: Infos, die das Spiel ohnehin zeigt (Chat inkl. Hover, Sidebar, Tab-Liste, eigenes Inventar, offene Menüs), anders darstellen und zusammenrechnen.
6. GardenProfit blendet **keinen** Chat aus.

## Architektur
```
dev.gardenprofit
├── GardenProfitClient     Einstieg: Events, HUD, Befehle registrieren
├── GardenProfit           zentrale Objekte (Tracker, Preise, Config)
├── core/                  REINES JAVA + JUnit
│   ├── text/              Text, Numbers, Fmt (aus BlazeUtils)
│   ├── crop/              CropType (Werkzeug → Crop → Item-ID, Basis-Drops)
│   ├── parse/             Patterns (alle Spieltexte), PestParser, PestTabParser, SprayParser, RareCropParser,
│   │                      VisitorOfferParser, ContestClaimParser, SackChangeParser, SidebarParser,
│   │                      PlotMenuParser, CropFever, ChatLines
│   ├── track/             GardenTracker (zentral), ItemFlow (Sacks + Inventar), Ledger, Source, Settings, PanelLines,
│   │                      SessionManager, ActiveClock, FarmingCounter, BountifulMatcher, PurseWatcher,
│   │                      ConsumableWatcher, VisitorTracker, Finnegan, GardenPlots, HotkeyGate
│   └── price/             Valuer (Bewertung), PriceSource (Interface), PricePick, Quote, ItemIds, PriceMode, BrassMode
├── mc/                    Minecraft lesen: GameReader (jeden Tick), ChatHook, SidebarReader, ItemData, Texts, Keys;
│                          Hotkeys, PriceService, ElectionService, DumpWriter, Simulation
├── hud/                   ProfitPanel (zeichnet), InventoryPanel (Inventar, Composter- und Visitor-Fenster)
├── gui/                   SettingsScreen (eine Seite), HudEditorScreen, BreakdownScreen, ConsumablesScreen, GreenhouseScreen
├── config/                Config, ConfigManager, LedgerStore
└── command/               GardenProfitCommand (/gardenprofit, /gp)
```
**Regeln**
- Jede Beispielzeile aus `HYPIXEL-SIGNALE.md` wird ein JUnit-Test im passenden Parser.
- Erst `core/` + Test, dann anbinden, dann Schalter.
- `§`-Codes entfernen, trimmen, dann vergleichen; `startsWith`/`matches`, nie `contains`.
- Spieltexte als Standardmuster in die Config (änderbar ohne Update).
- Nichts darf crashen: Reader in try/catch, Fehler einmal loggen.
- Netzwerk nur asynchron (Preise).
- Doppelzählung: Entscheidungstabelle in `docs/DATENMODELL.md` §6 ist verbindlich.

## Arbeitsweise
1. Projekt aus BlazeUtils-Gerüst aufsetzen (`docs/WIEDERVERWENDEN.md`), `./gradlew build` grün.
2. Meilenstein 1 (alle **M** aus `FEATURES.md`), dabei `/gardenprofit sim` früh bauen.
3. Jar an den Nutzer, Dump nach `HYPIXEL-SIGNALE.md` → Dump-Plan anfordern, ❓ auflösen.
4. Meilenstein 2 (**S**: Contests, Greenhouse), dann 3 (**K**: Composter).
5. Code aus SkyHanni/Skyblocker/NoFrills (GPL/LGPL) nur lesen, nicht kopieren.
