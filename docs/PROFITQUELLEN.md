# Profitquellen – was zählt, woran man es erkennt, wie es bewertet wird

Stand: 16.12.2026. Signal-Kürzel (G1 …) siehe `HYPIXEL-SIGNALE.md`.
Grundsatz: **jede Einnahme hat genau eine Quelle**, damit nichts doppelt zählt. Wo zwei Signale dasselbe Item melden würden (z. B. Chat + Sack-Meldung), gewinnt das in der Tabelle genannte **Hauptsignal**; das andere wird für diese Quelle ignoriert.

## Übersicht

| # | Quelle (HUD-Zeile) | Hauptsignal | Bewertung | Prio |
|---|---|---|---|---|
| Q1 | **Farming** (Crops aus aktivem Farmen) | Sack-Meldung Agronomy Sack + Inventar (G12, seit 0.1.2, DATENMODELL §6a); Cultivating-Zähler (G6) nur noch für Bountiful | Crop-Preis × Menge | Muss |
| Q2 | **Bountiful** | Purse-Zuwachs beim Farmen (G5), Plausibilität: 0,2 × Crops | Coins 1:1 | Muss |
| Q3 | **Rare Crops** (Cropie, Squash, Fermento, Helianthus, Burrowing Spores …) | Chat `RARE CROP! …` (G7) | Bazaar | Muss (zählt zu Farming) |
| Q4 | **Pests** | Sack-Zugänge (Garden/Vinyl Sack, bzw. von Chat G1/G2 zugeordnet) + Inventar; Chat-Fallback nach 45 s; Kills aus G1; Pest-Coins (G3) | Bazaar bzw. Coins | Muss |
| Q5 | **Visitors** | Menü „Accept Offer“ lesen (G9) + Chat `OFFER ACCEPTED` (G10) | Belohnungen − verlangte Items | Muss |
| Q6 | **Contests** | Chat-Block `FARMING CONTEST REWARDS CLAIMED` (G11) | Tickets/Bücher/Overclocker Bazaar, Medaillen umgerechnet | Soll |
| Q7 | **Greenhouse** | Sack-Meldung mit „Mutations Sack“ + Crops, während man im Greenhouse ist (G12, G18) | Bazaar | Soll |
| Q8 | **Composter** | Composter-Menü: „Compost Available“ fällt nach Abholen (G17) | Compost-Preis − eingefüllte Items | Kann |
| K1 | **Sprays** (Kosten) | Chat `SPRAYONATOR! You sprayed …` (G4) | Preis des Köders × Anzahl | Muss |
| K2 | **Consumables** (Kosten): Tränke, Repellent, Rosewater Flask … | Item verschwindet aus dem eigenen Inventar ohne offenes Menü (G21) + `BUFF!`-Zeile (G13) | gemerkter Kaufpreis, sonst Marktpreis | Muss |
| K3 | **Visitor-Kosten** | siehe Q5 (verlangte Items) | Bazaar Buy-Preis ❓ | Muss |
| Q9 | **Finnegan** | Election-API + `RARE CROP! Cane Knot …`, Kernel-Zeile, Menü „Grand Feast“ (G25–G27) | Bazaar, Kernel = Feast I ÷ 25 | seit 0.2.42 |
| K4 | **Composter-Input** | siehe Q8 | Bazaar | Kann |

„Prio“: Muss = erster Build, Soll = zweiter Schritt, Kann = am Ende.

---

## Q1 Farming (aktives Farmen)
- **Seit 0.1.2:** gezählt wird, was im Agronomy Sack bzw. im Inventar ankommt (DATENMODELL §6a). Der folgende Zähler-Text gilt nur noch für Bountiful.
- **Erkennen:** Das gehaltene Werkzeug hat in den Item-Daten (`minecraft:custom_data`) den Zähler `farmed_cultivating` (Long, kommt von Cultivating). Steigt er, kommt die Differenz als Crops dazu. Fallback-Reihenfolge wie SkyHanni `GardenApi.readCounter`: `farmed_cultivating` → `levelable_exp` (Double, Werkzeug-XP der leveling Tools, nur Näherung ❓) → `mined_crops` (alte Hoes). Vorbild: SkyHanni `GardenCropBreakTracker`, Skyblocker `FarmingHud.tryGetCounter` (Java, 26.3, `ItemUtils.getCustomData(stack).getLongOr("farmed_cultivating", 0)`).
- **Welche Crop:** aus dem Werkzeug (Item-ID enthält die Crop, z. B. `THEORETICAL_HOE_WHEAT_3`, `CACTUS_KNIFE`, `MELON_DICER`) – Zuordnungstabelle in `core/crop/CropType`. Neue Tools seit 0.24 (SkyMart, „Specialized Farming Tools“) ❓ per Dump prüfen.
- **Weizen-Sonderfall:** Cultivating zählt Weizen **und** Samen. SkyHanni rechnet `Zuwachs × 0,4` = Weizen, Rest = Samen (1 Weizen : 1,5 Samen). Beides bewerten (Samen = `SEEDS`).
- **Werkzeugwechsel:** Zähler je Item-UUID merken (`uuid` in custom_data). Beim ersten Sehen nur merken, nichts gutschreiben.
- **Kein Zähler (kein Cultivating):** einmal Hinweis im Panel „No Cultivating – farming not counted“. Kein Schätzen über Fortune (zu ungenau, hält den Mod schlank).
- **Bewertung:** Preis der Basis-Crop. IDs (aus SkyHanni `CropType`): `WHEAT`, `CARROT_ITEM`, `POTATO_ITEM`, `NETHER_STALK`, `PUMPKIN`, `MELON`, `INK_SACK:3` (Kakao), `SUGAR_CANE`, `CACTUS`, `DOUBLE_PLANT` (Sunflower), `MOONFLOWER`, `WILD_ROSE`; Pilze droppen `RED_MUSHROOM`/`BROWN_MUSHROOM` (Mischung ❓, Standard 50/50).
  Werkzeug → Crop (Item-ID beginnt mit): `THEORETICAL_HOE_WHEAT`, `THEORETICAL_HOE_CARROT`, `THEORETICAL_HOE_POTATO`, `THEORETICAL_HOE_WARTS`, `THEORETICAL_HOE_CANE`, `THEORETICAL_HOE_SUNFLOWER` (Sunflower **und** Moonflower: SkyHanni entscheidet über die Tageszeit des Servers – `level.getDayTime() % 24000 >= 12000` → Moonflower, sonst Sunflower), `THEORETICAL_HOE_WILD_ROSE`, `PUMPKIN_DICER`, `MELON_DICER`, `COCO_CHOPPER`, `CACTUS_KNIFE`, `FUNGI_CUTTER`.
  Einstellung „Price source“: *Sell Offer* (Standard, wie BlazeUtils) / *Instant Sell* / *NPC*. Bei Sell Offer/Instant Sell: das Maximum aus Basis-Crop und „Enchanted-Form ÷ Faktor“ nehmen (Spieler verkaufen meist die Enchanted-Form). Faktoren: 160 für alle außer ❓ (aus NEU-Rezept lesen oder Tabelle).
- **Zählt auch während Contests** – kein Sonderfall nötig.

## Q2 Bountiful
- **Fakt:** Bountiful gibt +0,2 Coins pro geernteter Crop (nicht pro Block); seit 02.08.2024 werden die Coins **alle 30 Sekunden gesammelt** gutgeschrieben (Wiki „Bountiful“).
- **Erkennen:** Purse-Zuwachs aus der Sidebar (`Purse: 423,085,776 (+5)`, G5), solange in den letzten 35 s gefarmt wurde (Q1-Zähler stieg), kein Menü offen ist und der Betrag zur Erwartung passt: `0,2 × Crops seit letzter Gutschrift`, Toleranz ±50 %. Passt es nicht → nicht als Bountiful buchen (dann war es etwas anderes, z. B. Pest-Coins).
- **Ohne Bountiful am Werkzeug** (Reforge im Item-Namen/Lore bzw. custom_data `modifier = "bountiful"`): Quelle nicht aktiv.
- Andere Coin-Effekte pro Crop (z. B. Mayor-Perks) landen hier mit – Zeile heißt im HUD deshalb „Bountiful“ nur, wenn das Werkzeug Bountiful hat; sonst „Farming coins“. ❓ Nutzer fragen, ob das so passt.

## Q3 Rare Crops
- Chat `RARE CROP! Cropie (+97)`, `VERY RARE CROP! Burrowing Spores`, `RARE CROP! Seasoning (+115) (automatically donated)` (G7). Bekannte Namen (SkyHanni `RareCropTracker`): Cropie, Squash, Fermento, Helianthus, Seasoning, Cornucopia, Carrot Zest, Deepfries, Aggourdian, Cane Knot, Melon Juice, Cactus Flower, Designer Coffee Beans, Feastfungus, Botroot, Salted Sunflower Seeds, Crystalized Moonlight, Floral Gelatin, Rarefinder Chip, Burrowing Spores, Warty.
- „automatically donated“ → Wert 0 (geht ans Museum/Event, nicht verkaufbar) ❓.
- Seit 0.24 droppen die Farming-Rüstungen Cropie/Squash/Fermento/Helianthus auch im Greenhouse → zählt trotzdem hier (Chat ist eindeutig).
- Im HUD unter **Farming** zusammengefasst (Aufschlüsselung per `/gardenprofit breakdown`, siehe `HUD.md`).
- Crop Fever (G8): `WOAH! You caught a case of the CROP FEVER …` bis `GONE! Your CROP FEVER has been cured!`; dazwischen `RARE DROP! You dropped 48x Enchanted Melon Slice!` → zählt zu Farming. Muster nur zwischen Start und Ende auswerten (sonst kollidiert es mit normalen RARE DROPs).

## Q4 Pests
- **Grund-Drop:** `§eYou received §a7x Enchanted Potato §efor killing a §2Locust§e!` (G1). Item-Name → ID über die Hypixel-Items-Liste (BlazeUtils `PriceService` macht das schon).
- **Kill zählen:** eine G1-Zeile = ein Kill, **außer** Field Mouse (droppt 6 Items, nur bei `Dung` zählen) und Lunar Moth (3 Crops, nur bei `Enchanted Sunflower` zählen); Zeilen mit `Overclocker 3000` nie als Kill zählen (alles aus SkyHanni `PestProfitTracker`).
- **Seltene Drops:** `§6§lRARE DROP! §9Mutant Nether Wart §8x9 §e(§e+134\uE02B)` (Overbloom-Symbol) bzw. `PET DROP! …` – nur mit der Overbloom-Klammer `(+…)` oder `(Cocoaleech)`, damit Slayer-/Kampf-Drops nicht mitzählen (G2). Vinyls, Clipped Wings, Beady Eyes, Mantid Claw, Dung Dye, Pets usw. **Vinyls immer NPC: fest 50k pro Stück** (`Valuer.VINYL_NPC`, seit 0.2.7). Slug-Pet fest 250k (nur Common, seit 0.2.10). **Pesterminator-Buch** zählt erst beim Verkauf: `[Bazaar] Sold 1x Pesterminator I for 3,373 coins!` → Pests zum echten Erlös (`Ledger.sold`, Muster `bazaarSold`/`soldOnSale`, seit 0.2.31), Drop/Inventar zählt nicht.
- **Pest-Coins:** Purse-Zuwachs zwischen 1.000 und 10.000 innerhalb von 2 s nach einem Kill, ohne offenes Menü (G3, SkyHanni-Logik).
- **Bits** (5 × Bits-Multiplikator pro Kill, nur mit Booster Cookie): **nicht** zählen – Bits sind keine Coins. Bewusst weggelassen, hält es einfach.
- **Shards** aus Pests (seit 0.2.35, Chat `CHARM! …`): Bazaar-ID `SHARD_<NAME>`, außer Field Mouse → `SHARD_PEST`, Beetle → `SHARD_CROPEETLE`, Earthworm → `SHARD_TERMITE` (NEU-REPO, seit 0.2.44).
- **Pest-Bücher** Pesterminator (Beetle) und Sunset (Lunar Moth): keine Chatzeile beim Drop, zählen beim Bazaar-Verkauf zum echten Erlös (0.2.31/0.2.44).
- Pest-Währung für Pesthunter Phillip: kein Coin-Wert, ignorieren.

## Q5 Visitors
- **Angebot lesen:** Öffnet man einen Visitor, liegt in Slot 29 das Item „Accept Offer“. Lore (Beispiel aus SkyHanni-Test):
  ```
  Items Required:
   Enchanted Hay Bale x28

  Rewards:
   +7.2k Farming XP
   +15 Garden Experience
   +23 Brass
   +10 Bits
   Jacob's Ticket
   Flowering Bouquet

  Click to give!
  ```
  Info-Item (Slot 13) hat als 4. Lore-Zeile `Offers Accepted: N` → daran erkennt man das Visitor-Menü. Name des Visitors = Name des Info-Items.
- **Buchen** erst bei `OFFER ACCEPTED with Duke (UNCOMMON)` (G10) – Angebot des zuletzt geöffneten Visitors nehmen. Abgelehnt/geschlossen = nichts buchen.
- **Einnahmen:** Items aus „Rewards“ (Bazaar/Lowest BIN), **Brass** (früher „Copper“, Item-ID weiter `SKYBLOCK_COPPER`) mit Wert pro Brass. Farming XP, Garden Experience, Bits, Powder: Wert 0.
- **Brass-Wert:** Standard wie SkyHanni = Preis von *Green Thumb I* ÷ 1500 (Green Thumb I kostet 1500 Brass im SkyMart). Einstellung „Brass value“: *Auto* (Standard, Green Thumb I ÷ 1500) / *Custom* (fester Wert pro Brass) / *Off* (Brass zählt nicht).
- **Kosten (K3):** verlangte Items × **Bazaar-Kaufpreis** (Instant Buy), weil man sie meist kauft. ❓ Nutzer fragen: Kaufpreis oder Verkaufspreis (wenn man sie selbst gefarmt hat)? Standard: Kaufpreis.
- Im HUD: Zeile „Visitors: +X“ (Einnahmen) und darunter „Visitor items: N (-Y)“ (Kosten) – getrennt wie im Vorbild-Screenshot.

## Q6 Contests
- **Erkennen:** Beim Abholen bei Jacob kommt ein Block (G11):
  ```
    FARMING CONTEST REWARDS CLAIMED
     » Sunflower Contest on Autumn 31st, Year 472
    REWARDS
      Jacob's Ticket x271
      Carnival Ticket x21
      1x Turbo-Cacti I Book
      +8 gold medals
      +2,293 Bits
      Overclocker 3000 x4
  ```
  Zeilen nach `REWARDS` sammeln, bis eine Zeile ohne 4 Leerzeichen Einzug kommt oder 1 s vergeht.
- **Bewertung:** Jacob's Ticket (`JACOBS_TICKET`, Bazaar), Turbo-Bücher (`ENCHANTMENT_TURBO_<CROP>_1`; „Turbo-Cacti“ → `CACTUS`, „Turbo-Cocoa“ → `COCO`), Overclocker 3000 (`OVERCLOCKER_3000`). Carnival Ticket, Bits: 0.
- **Medaillen** sind keine Items (nur Anita-Währung) und lassen sich **nicht** in Coins oder Tickets zurücktauschen. Bei Anita kann man Medaillen mit Tickets kaufen (laut Wiki-Tabelle 2 Tickets = Bronze, 4 = Silber, 16 = Gold; umtauschen 2 Bronze → 1 Silber, 4 Silber → 1 Gold; ❓ im Anita-Menü prüfen, seit 0.24 geändert). Wert = was die Medaille in Tickets kosten würde × Ticketpreis („Wiederbeschaffungswert“). Schalter „Count medals“ (Standard **aus**, weil es kein echtes Geld ist; Nutzer fragen). **Seit 0.2.20 (Nutzer):** Wert = Gold-Gegenwert (2 Bronze = 1 Silber, 4 Silber = 1 Gold) × Bazaar-Preis „Mechamind Chip“ (`MECHAMIND_GARDEN_CHIP`, 1 Gold = 1 Chip bei Anita; Name korrigiert in 0.2.32).
- Die Crops, die man im Contest farmt, laufen ganz normal über Q1.

## Q7 Greenhouse (Sack-Name und Plot-Menü bestätigt, Dump nach einer Ernte fehlt noch)
- Ernte im Greenhouse landet in Sacks/Inventar. Mutationen haben eigene Item-IDs (z. B. `DUSTGRAIN`, `ASHWREATH`) und einen eigenen **Mutations Sack** (40 Pflanzen laut NEU-REPO `constants/sacks.json`); Mutationen werden laut Coflnet-Guide auf dem Bazaar gehandelt.
- **Plan:** Sack-Meldungen (G12) auswerten:
  - Zeilen mit Sack „Mutations Sack“ → immer Greenhouse.
  - Crop-Zeilen (Agronomy Sack) nur, wenn man sich in den 30 s davor im Greenhouse-Plot aufgehalten hat **und** der Q1-Zähler in der Zeit nicht stieg (sonst wären es Farming-Crops).
  - Items, die direkt ins Inventar gehen (z. B. Jerryflower, passt in keinen Mutations Sack): Inventar-Zuwachs, während man im Greenhouse steht.
- **Greenhouse erkennen (G18):** Einmal Desk → „Configure Plots“ öffnen; dort trägt jeder Greenhouse-Plot die Lore-Zeile `Greenhouse Plot`. Die Mod merkt sich die Plotnamen (Config) und vergleicht sie mit der Sidebar-Zeile ` ⏣ Plot - <name>`. Solange nichts gemerkt ist: einmalige Chat-Zeile „Open Desk → Configure Plots once to enable Greenhouse tracking.“ (So macht es SkyHanni.) Fallback, falls die Sidebar im Greenhouse keinen Plotnamen zeigt ❓: Position → Plot über das 5×5-Raster (96 Blöcke je Plot, Mitte = Plot 0, Raster von x/z −240 bis 240; Plot-IDs je Zeile 21 13 9 14 22 / 15 5 1 6 16 / 10 2 0 3 11 / 17 7 4 8 18 / 23 19 12 20 24).
- **Ernte-Ertrag:** wird laut Wiki gleich in die Enchanted-Form umgewandelt; jede Ernte gibt außerdem +320 Farming XP (Wert 0). Bonus-Drops: Ethereal Vine, Evergreen Chip, Synthesis Chip (Bazaar, falls handelbar).
- **Crop Analyzer:** Mutationen analysieren gibt Brass. Erkennen über den Brass-Stand in der Sidebar (G22): steigt er, während man im Greenhouse ist und in den letzten 5 s **kein** Visitor angenommen wurde → Greenhouse-Brass (Wert wie Q5). Ob der Analyzer die Mutation verbraucht ❓: falls ja, ihren Wert in **derselben** Greenhouse-Zeile wieder abziehen (Sack-Meldung „Removed …“ bzw. Inventar, während das Analyzer-Menü offen ist). Sonst wäre die Mutation doppelt drin (einmal als Ernte, einmal als Brass). Keine eigene Kostenzeile.
- Kosten im Greenhouse (Rosewater Flask, Ethereal Vine …) laufen über K2.

## Q8 Composter (Nutzer nutzt ihn kaum → zuletzt)
- **Einnahmen:** Im Menü „Composter“ zeigt ein Item `Compost Available: 62` (G17). Fällt die Zahl auf 0, nachdem man abgeholt hat → +62 Compost (`COMPOST`, Bazaar).
- **Kosten:** Organic Matter und Fuel, die man einfüllt: Items, die bei offenem Composter-Menü aus Inventar/Sacks verschwinden (Inventar-Differenz + Sack-Meldung „Removed …“).
- **Umgesetzt 0.2.25 (Nutzerwunsch, Dump 20.12.):** Composter-Menü = Titel `Composter…` **oder** Chatzeile „Added 640,000 organic matter / 210,000 fuel to the composter!“ (setzt das offene Menü auf Composter). Abgänge im Menü: Crops/Farm-Items/„Box of …“ → **Composter input** (zum Verkaufswert, war vorher Profit), alles andere → **Composter fuel** (Instant Buy, Zähler = Stück, z. B. Oil Barrel). Compost-Zugang im Sack/Inventar bei Composter-Menü → Quelle Composter; der Spray-Filter gilt nur für Pest-Drops.
- **Supercraft** („You Supercrafted Box of Seeds x25!“): Minus-Zeilen von Farm-Items in der nächsten Sack-Meldung sind verbrauchte Zutaten → Minus bei Farming (vorher doppelt: Zutaten + Ergebnis). Crafting im Menü `Craft Item`/`…Recipe…`: Inventar-Differenz der Farm-Items wird gebucht.
- Biofuel (Visitor-Belohnung) fest 2.500 (NPC), BIN zeigte 220k.
- **Abholen (0.2.27):** Chat „Picked up X Compost!“ → sofort Einnahme Composter (Compost-Preis), späterer Sack-Zugang wird verschluckt. Compost als Pest-Drop bleibt beim Spray-Filter 0.
- **Fuel-Vergleich (0.2.26):** Hover über Composter-Zeilen: Coins je 1.000 Fuel zum Instant-Buy-Preis. Fuel je Item: Oil Barrel 10.000, Volta 10.000, Sunflower Oil 20.000, Biofuel 3.000 (SkyHanni-REPO `constants/Garden.json`; Oil Barrel im Dump bestätigt: 21 → 210.000).

## Q9 Finnegan (seit 0.2.42, Nutzerwunsch 23.12.)
Stand der Perks: NEU-REPO und SkyHanni vom 22.12.2026. Nur solange Finnegan Mayor ist (alle seine Perks) oder Minister (ein Perk).
| Perk | Was er bringt | Im Tracker |
|---|---|---|
| Grand Feast | Harvest Feast das ganze Jahr. Je Crop ein seltener Drop: Cornucopia, Carrot Zest, Deepfries, Aggourdian, Cane Knot, Melon Juice, Cactus Flower, Designer Coffee Beans, Feastfungus, Botroot, Salted Sunflower Seeds, Crystalized Moonlight, Floral Gelatin (alle im Garden Sack) | Zeile Finnegan |
| | Seasoning (kein Item, wird automatisch gespendet) → 1 Kernel | Zeile Finnegan, Kernel = Feast I ÷ 25 (Grand Bakery: 25 Kernels, Buch am Bazaar handelbar) |
| | Feast-Milestones bei Feast Chef Ted: Feast Flask, Carnival Tickets (unverkäuflich), Kernels ❓ | Neues aus Teds Menü in der Garden; Kernels aus Milestones fehlen noch (Chatzeile unbekannt) |
| | Finn's Focaccia (50 Kernels) | Consumables |
| Blooming Business | Jeder Visitor gibt Fine Flour, +10 % Brass, mehr seltene Visitors | Fine Flour → Finnegan, Brass und Rest bleiben bei Visitors |
| GOATed | 10 % mehr Plätze je Contest-Medaille | steckt in Contests |
| Pest Eradicator | Pests kommen 20 % schneller | steckt in Pests |

Ohne Finnegan laufen dieselben Drops im normalen Harvest Feast unter Farming, Fine Flour unter Visitors. Einkäufe in der Grand Bakery zählen nie (die Kernels sind schon gebucht).

## K1 Sprays
- `SPRAYONATOR! You sprayed Plot - 7 with 3 Plant Matter!` (G4, ohne Zahl = 1). Köder → Item-ID: Compost `COMPOST`, Plant Matter `PLANT_MATTER`, Dung `DUNG`, Honey Jar `HONEY_JAR`, Tasty Cheese **`CHEESE_FUEL`**, Jelly `JELLY`, Moondew `MOONDEW`.
- HUD-Zeile genau wie im Screenshot: `Sprays used: 5 (-4.8k)`.

## K2 Consumables (Nutzerwunsch: z. B. „Douce Pluie de Stinky Cheese I Potion“ für 745k)
- **Erkennen (einfach und allgemein):** Ein Item aus der Liste „Tracked consumables“ verschwindet aus dem eigenen Inventar, **ohne** dass ein Menü/Container offen ist (kein Verkauf, kein Trade, keine Truhe) und ohne Wurf (Q-Taste) → 1 Stück verbraucht. Zur Absicherung: innerhalb von 2 s kommt eine passende Zeile `BUFF! You have gained Douce Pluie de Stinky Cheese I! Press TAB …` bzw. `BUFF! You splashed yourself with …` (G13) – wenn die Liste für das Item einen Effektnamen hat, ist die Zeile Pflicht.
- **Standardliste** (NEU-IDs, im Menü erweiterbar):
  | Item | ID | Effekt-Zeile |
  |---|---|---|
  | Douce Pluie de Stinky Cheese I Potion | `POTION_STINKY_CHEESE;1` (Pricing-Key ❓) | Douce Pluie de Stinky Cheese I |
  | Harvest Harbinger V Potion | `POTION_HARVEST_HARBINGER;5` | Harvest Harbinger V |
  | Pest Repellent | `PEST_REPELLENT` | – (Tab ` Repellent: Regular (58m)`, G15) |
  | Pest Repellent MAX | `PEST_REPELLENT_MAX` | – (Tab ` Repellent: MAX (…)`) |
  | Rosewater Flask | `ROSEWATER_FLASK` | – |
  | Moondew (in Fallen) | `MOONDEW` | – ❓ Fallen-Köder wird nicht im Chat gemeldet |
- **Preis – erst der echte Kaufpreis, sonst Marktpreis:**
  1. Hat man das Item vorher gekauft, merkt sich die Mod den Stückpreis aus dem Chat: AH `You purchased Douce Pluie de Stinky Cheese I Potion for 745,000 coins!` bzw. Bazaar `[Bazaar] Bought 1x Small Storage for 3,999.5 coins!` (Beispielzeilen aus SkyHanni-Tests). Gespeichert je Item-Name, die letzten 20 Käufe, nur für Items aus der Consumables-Liste. Wird ein Stück verbraucht, zählt der älteste noch nicht verbrauchte Kaufpreis (FIFO).
  2. Sonst Marktpreis beim Verbrauch: Bazaar Instant Buy, sonst Lowest BIN.
  - Grund: Beim Nutzer-Beispiel lag der AH-Kauf bei 745k, der Marktpreis laut Coflnet am 16.12.2026 aber bei rund 1,37–1,40 Mio. Mit Marktpreis allein wäre die Kostenzeile fast doppelt so hoch wie das, was er bezahlt hat.
  - Der Preis wird beim Verbrauch **eingefroren** (sonst ändert sich die Kostenzeile mit dem Markt).
- **Potion-IDs für Preise:** Tränke haben in den Item-Daten `id = POTION` plus `potion = STINKY_CHEESE` und `potion_level = 1` ❓ (per `/shcopyitem` prüfen). Preis-Schlüssel: Coflnet nutzt `POTION_STINKY_CHEESE` (geprüft 16.12.2026), das NEU-Repo `POTION_STINKY_CHEESE;1`. PriceService soll beide Varianten versuchen (mit und ohne `;Level`).
- HUD-Zeile: `Consumables: 1 (-745k)`, je Item in `/gardenprofit breakdown`.

## Nicht zählen (bewusst, damit es schlank bleibt)
- Bits, Farming XP, Garden XP, Powder, Pest-Währung, Sowdust, Carnival Tickets.
- Minions, Bazaar-Flips, AH-Verkäufe, alles außerhalb der Garden.
- Werkzeug-/Rüstungskäufe (einmalige Investitionen, keine laufenden Kosten).
- Pest-Fallen-Köder (wird nicht gemeldet) ❓ – nur wenn ein Dump eine Meldung zeigt.
