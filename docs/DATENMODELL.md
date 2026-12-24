# Datenmodell – Buchungen, Session, aktive Zeit, Speichern

Ziel: so wenig Logik wie möglich, alles in `core/` ohne Minecraft-Code und mit JUnit testbar.

## 1. Eine Buchung = ein Eintrag im Kassenbuch
```java
record Entry(
    long timeMs,        // Echtzeit
    Source source,      // FARMING, BOUNTIFUL, PESTS, VISITORS, CONTESTS, GREENHOUSE, COMPOSTER,
                        // SPRAYS, CONSUMABLES, VISITOR_ITEMS, COMPOSTER_INPUT
    String itemId,      // z. B. "ENCHANTED_POTATO", "SKYBLOCK_COPPER"; null bei reinen Coins
    long amount,        // Stückzahl (bei Coins: Coins)
    boolean cost,       // true = Kosten (wird abgezogen)
    double frozenPrice  // NaN = live bewerten; sonst fester Stückpreis (Kosten werden beim Buchen eingefroren)
) {}
```
- **Einnahmen** werden mit **Live-Preisen** bewertet (wie BlazeUtils `SessionProfit`: bei jedem Neuzeichnen neu bewertet, Preise ändern sich → Profit passt sich an).
- **Kosten** frieren den Preis beim Buchen ein (das Geld ist schon weg).
- Coins (Bountiful, Pest-Coins) haben `itemId = null` und zählen 1:1.

Nicht jede Buchung einzeln speichern (bei Farming wären das tausende). Stattdessen **Summen** je `(source, itemId, cost)`:
```java
final class Ledger {
    Map<Key, Long> amounts;          // Key = source + itemId + cost
    Map<Key, Double> frozenCoins;    // nur für Kosten: Summe amount × frozenPrice
    long activeMs;                   // aktive Zeit
    long pestKills, spraysUsed, visitorsAccepted, contestsClaimed; // Zähler für die Anzeige
    void add(Entry e) { … }
    double income(Prices p), costs(Prices p), profit(Prices p), perHour(Prices p);
}
```
Es gibt **zwei** Ledger-Objekte: `session` und `total`. Jede Buchung geht in beide.
- `session` bewertet Einnahmen live (s. o.).
- `total` läuft über Wochen; dort wird **jede Buchung beim Buchen mit dem aktuellen Preis eingefroren** (sonst würde der Gesamtwert alter Ernten mit jedem Preissprung schwanken). Technisch: `total` speichert je Quelle nur Coins (`double`) plus die Zähler.

## 2. Session
- Neue Session: per Knopf „Reset session“ und automatisch, wenn man **länger als 30 min nicht in der Garden** war (Einstellung „New session after … min away“, 0 = nie automatisch). Beim Spielstart wird die gespeicherte Session fortgesetzt, wenn ihre letzte Aktivität weniger als diese 30 min her ist, sonst beginnt eine neue.
- Die letzte Session wird beim Start einer neuen in `history.json` angehängt (max. 50 Einträge: Datum, Dauer, Profit, Profit/h je Quelle). Kein eigenes Verlaufs-Menü – nur für später/Export. ❓ Nutzer fragen, ob er so was überhaupt will; sonst weglassen.

## 3. Aktive Zeit (Pro-Stunde-Basis, Nutzerwunsch „nur aktive Zeit“)
- Die Uhr läuft nur, wenn **beides** gilt:
  1. man ist in der Garden (G16), und
  2. die letzte **Aktivität** ist höchstens `afkSeconds` her (Standard **60 s**, wie SkyHanni-Tracker; Einstellung).
- Aktivität = einer dieser Fälle: Cultivating-Zähler steigt (Q1), Pest-Kill (G1), Spray (G4), Visitor-Menü geöffnet/angenommen (G9/G10), Greenhouse-Ernte (Q7), Contest abgeholt (G11), Composter-Menü (G17).
- Wenn die Uhr nach AFK wieder anläuft, zählt die Pause **nicht** nachträglich.
- Bei Zeit < 60 s zeigt `Profit Per Hour` „–“ statt einer riesigen Zahl.
- Uhr mit simulierbarer Zeitquelle (`LongSupplier now`) bauen → testbar wie BlazeUtils `Session`/`UndoAfkTest`.

## 4. Preise
- BlazeUtils `PriceService` übernehmen (Bazaar alle 15 s, Item-Namen → IDs über Hypixel-Items-API, Lowest BIN über Moulberry, Offline-Cache `prices.json`).
- Benötigte Preisarten je Item: **Sell Offer**, **Instant Sell**, **Instant Buy** (für Kosten), **NPC** (aus Items-API `npc_sell_price`), **Lowest BIN**.
- Einstellung „Price source“ (gilt für Einnahmen): `Sell Offer` (Standard) / `Instant Sell` / `NPC`. Fällt eine Art aus → nächste (Sell Offer → Instant Sell → Lowest BIN → NPC → 0).
- Kosten: gemerkter echter Kaufpreis (nur Consumables, `PROFITQUELLEN.md` K2) → `Instant Buy` → `Lowest BIN` → 0.
- Brass: Einstellung „Brass value“ – Auto (Green-Thumb-I-Preis ÷ 1500), Custom (fester Wert), Off (0).
- Medaille (nur wenn „Count medals“ an): Gold-Gegenwert (2 Bronze = 1 Silber, 4 Silber = 1 Gold) × Bazaar-Preis des Mechamind Chip (seit 0.2.20).
- Unbekannter Preis → Wert 0, Item in `/gardenprofit breakdown` mit „?“ markieren, nie den Profit mit NaN kaputtmachen.

## 5. Speichern
`config/gardenprofit/`
- `config.json` – die paar Einstellungen + HUD-Position.
- `total.json` – Gesamt-Ledger (atomar schreiben wie BlazeUtils `ConfigManager`: temp-Datei + rename).
- `session.json` – laufende Session (damit ein Absturz/Relog sie nicht löscht; beim Start: wenn jünger als 30 min → fortsetzen).
- `history.json` – siehe oben (optional).
- `prices.json` – Preis-Cache.
- Speichern: alle 60 s, beim Verlassen der Welt und beim Beenden.
- **Pro Profil?** Hypixel-Profile (Co-op, Ironman) ❓ Nutzer fragen. Erstmal: ein Gesamtstand für alles.

## 6. Doppelzählung vermeiden – Entscheidungstabelle
| Fall | Regel |
|---|---|
| Pest-Drop kommt per Chat **und** in der Sack-Meldung | Einmal: Chat legt eine Erwartung an (45 s), der Sack-/Inventar-Zugang erfüllt sie → Pests. Kommt nichts an → nach 45 s aus dem Chat buchen. Siehe §6a. |
| Farming-Crops landen in Sacks | Nur über Sacks/Inventar (§6a). Der Werkzeug-Zähler bucht nichts mehr, er dient nur Bountiful und der Aktivzeit. |
| Purse steigt beim Farmen | Bountiful nur, wenn Betrag ≈ 0,2 × Crops seit letzter Gutschrift (±50 %). Sonst nicht buchen. |
| Purse steigt nach Pest-Kill | Pest-Coins nur 1.000–10.000 und ≤ 2 s nach Kill. |
| Purse steigt durch Verkauf/Bank/AH | Nie buchen: nur ohne offenes Menü und nicht in 5 s nach Menü-Schließen (BlazeUtils `MobCoins`-Logik). |
| Visitor-Belohnung im Chat und im gelesenen Angebot | Nur das Angebot (G9); Chat nur als Fallback. |
| Rare Crop im Greenhouse | In einem Greenhouse-Plot (`/gp gh`) zählt alles als Greenhouse, auch Rare Crops und Pests (Nutzerwunsch, seit 0.2.37). |
| Item verschwindet, weil man es in den Composter füllt | Composter-Menü offen → Q8-Kosten, nicht K2. |
| Item verschwindet beim Visitor | Visitor-Menü offen → schon in K3 enthalten, nicht K2. |

## 6a. Zählen über Sacks + Inventar (seit 0.1.2, Nutzerwunsch 20.12.)
„Alles über Sacks, aber es gibt auch Items, die ins Inventar gehen.“ Code: `core/track/ItemFlow`.
| Fall | Regel |
|---|---|
| Sack-Meldung (G12) „+N Item (Sack)“ | Zählt nur für Sacks aus Muster `trackedSack` (Standard: Agronomy, Enchanted Agronomy, Vinyl, Garden; Hypixel schreibt z. B. „(Agronomy Sack, Agronomy Sack)“). (Enchanted) Agronomy → Farming, sonst → Pests, außer eine Erwartung ordnet es anders zu. Nur in der Garden bzw. ≤ 45 s nach Verlassen. |
| Sack-Meldung „-N Item“ | Seit 0.2.4: Minus bei derselben Quelle (Sack presst selbst: −640 Wheat / +4 Enchanted Wheat; `/gfs` ins Inventar: −N im Sack, +N im Inventar). **Kein** Minus, wenn im Zeitraum der Meldung („Last 28s.“) ein Menü offen war (Visitor, Bazaar, Sack-Menü, Composter). Ausnahme seit 0.2.8: Roh-Crop-Minus bis „+Enchanted × 160“ derselben Meldung wird **immer** verrechnet (Selbst-Pressen), nur der Rest folgt der Menü-Regel. Seit 0.2.15: Rest-Minus ohne Menü wartet 40 s auf den passenden Inventar-Zugang (Sack → Inventar = kein Verlust), wartende Inventar-Zugänge werden aufgehoben. |
| Item kommt ins Inventar (Sack voll, kein Sack) | Nur Items, die schon einmal in einem gezählten Sack waren (`sackitems.json`), Crops oder gerade im Chat erwartete. Ohne offenes Menü, 1 s nach Menü-Schließen nicht. 35 s zurückhalten, dann zählen. |
| Item verschwindet aus dem Inventar ohne Menü | Minus bei derselben Quelle (Compactor macht aus 160 Potato 1 Enchanted Potato, Wegwerfen). Seit 0.2.21 nur noch Crops/Farm-Items; andere Drops bleiben Profit (benutzt, verkauft). |
| Im eigenen Inventar verschieben, Rüstung wechseln | Zählt nie: verglichen wird alles am Spieler (Inventar, Rüstung, Offhand, 2×2-Feld, Stapel am Mauszeiger; seit 0.2.41). |
| Weggeworfen und wieder aufgehoben | Abgang wird 40 s gemerkt, der gleiche Zugang danach verschluckt (seit 0.2.41). |
| Im Sack-Menü Inventar einlagern | Abgang wird gemerkt (40 s) und von der nächsten „+“-Zeile abgezogen. |
| Item im Menü bekommen (Bazaar, AH, Handel, Crafting) | Nie zählen. Ausnahme seit 0.2.42: Feast Chef Teds Menü („Harvest Feast“/„Grand Feast“), auch noch 1 s nach dem Schließen; Crops und Carnival Tickets nicht. |
| Visitor-/Contest-Belohnung landet im Sack | Schon über das Angebot/den Chat-Block gebucht → passende Zugänge werden 45 s lang verschluckt. |
| Rare Crop / Crop Fever / Pest-Drop | Seit 0.2.5 sofort aus dem Chat gebucht (kein Warten); der spätere Sack-/Inventar-Zugang desselben Items wird 45 s lang verschluckt. Gespendete Rare Crops: Wert 0. |
| Farming bis zur Sack-Meldung | Panel zeigt eine Schätzung aus dem Werkzeug-Zähler (nur Anzeige, nicht gespeichert). Kommt die Meldung, verschwindet die Schätzung und die echten Zahlen stehen im Kassenbuch. |
| Keine Sack-Meldungen (Hypixel-Einstellung aus) | Seit 120 s keine Meldung eines gezählten Sacks → Crops vom Werkzeug-Zähler nach 45 s buchen (alte Q1-Logik). Kommen Meldungen, verfallen die Zähler-Crops. |
| Compactor im Inventar | Crops und gepresste Farming-Items (`CropType.FARM_ITEMS`) zählen immer im Inventar → −160 Crops, +1 Enchanted. |
| Crops in der Buchung | Als Item-ID (z. B. `POTATO_ITEM`), damit die Bewertung „Basis oder Enchanted/160“ greift. |
| Bekannte Lücken | Sack-Meldung kürzt bei vielen Items („and N other items“). Hypixel-Einstellung „Sack Notifications“ muss an sein. Stash-Abholung zählt erst beim Abholen. |
