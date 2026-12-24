# Hypixel-Signale – woran der Tracker etwas erkennt

Stand 16.12.2026. Quelle der Beispielzeilen: SkyHanni-Repo (Commit `3300a07`, 16.12.2026), dort stehen echte Spielzeilen als `REGEX-TEST`-Kommentare. SkyHanni ist LGPL → **Muster nachbauen, nicht kopieren**.
Status: ✅ = in SkyHanni/Skyblocker aktuell benutzt (sehr wahrscheinlich richtig) · ❓ = unsicher, mit Dump prüfen.

**Regeln (wie in BlazeUtils):** `§`-Codes entfernen, trimmen, dann vergleichen. Trigger mit `startsWith`/`matches`, nie `contains` (Spielerchat!). Alle Muster als Standardwert in die Config, damit man sie ohne Update anpassen kann. Jede Beispielzeile hier wird ein JUnit-Test.

| ID | Wofür | Beispiel (ohne Farbcodes, außer wo nötig) | Ort | Status |
|---|---|---|---|---|
| **G1** | Pest-Kill + Grund-Drop | `You received 7x Enchanted Potato for killing a Locust!` · `You received 64x Enchanted Sugar for killing a Mosquito!` | Chat | ✅ |
| **G2** | Seltener Pest-Drop | `RARE DROP! Mutant Nether Wart x9 (+134)` · `PET DROP! Slug (+78)` · `RARE DROP! Not Just a Pest Vinyl (Cocoaleech)` — in der Klammer steht nach der Zahl das Overbloom-Symbol `` | Chat | ✅ |
| **G3** | Pest-Coins | Purse steigt um 1.000–10.000 innerhalb 2 s nach G1, kein Menü offen | Sidebar | ✅ (SkyHanni-Logik) |
| **G4** | Spray benutzt | `SPRAYONATOR! You sprayed Plot - 6 with Compost!` · `SPRAYONATOR! You sprayed Plot - 7 with 3 Plant Matter!` | Chat | ✅ |
| **G5** | Purse | `Purse: 423,085,776 (+5)` · `Piggy: 423,085,766` | Sidebar | ✅ |
| **G6** | Crops gefarmt | Item-Daten des gehaltenen Werkzeugs: `custom_data.farmed_cultivating` (Long); Fallback `mined_crops`; Werkzeug-UUID `custom_data.uuid` | Inventar | ✅ (SH + Skyblocker 26.3) |
| **G7** | Rare Crop | `RARE CROP! Cropie (+97)` · `RARE CROP! Seasoning (+115) (automatically donated)` · `VERY RARE CROP! Burrowing Spores` | Chat | ✅ |
| **G8** | Crop Fever | Start `WOAH! You caught a case of the CROP FEVER for 60 seconds!` · Drops `RARE DROP! You dropped 48x Enchanted Melon Slice!` / `UNCOMMON DROP! You dropped 24x Enchanted Melon Slice!` (Muster `^(?<rarity>[\w ]+)! You dropped (?<amount>\d+)x (?<crop>[\w ]+)!`) · Ende `GONE! Your CROP FEVER has been cured!` | Chat | ✅ |
| **G9** | Visitor-Angebot | Menü: Slot 13 Lore-Zeile 4 = `Offers Accepted: 21`; Slot 29 Name `Accept Offer`, Lore `Items Required:` / ` Enchanted Hay Bale x28` / `Rewards:` / ` +23 Brass` / ` Jacob's Ticket` | Menü | ✅ |
| **G10** | Visitor angenommen | `OFFER ACCEPTED with Duke (UNCOMMON)`, danach `  REWARDS` und Zeilen wie `    +2x Gold Essence`, `    +20 Brass` | Chat | ✅ |
| **G11** | Contest-Belohnung abgeholt | `  FARMING CONTEST REWARDS CLAIMED` · `   » Sunflower Contest on Autumn 31st, Year 472` · `  REWARDS` · `    Jacob's Ticket x271` · `    Carnival Ticket x21` · `    1x Turbo-Cacti I Book` · `    +8 gold medals` · `    +2,293 Bits` · `    Overclocker 3000 x4` | Chat | ✅ |
| **G12** | Sack-Änderung (✅ Dump 20.12.: Hover mit Hex-Farben, „ +1,010 Seeds (Agronomy Sack, Agronomy Sack)“, „(Enchanted Agronomy Sack)“, Zeile endet „(Last 28s.)“) | Chatzeile beginnt mit `[Sacks]`; der **Hover-Text** beginnt mit `Added` bzw. `Removed` und enthält Zeilen wie ` +11 Dustgrain (Mutations Sack)` / ` -11 Fish Bait (Bait Sack)`; Muster ` *([+-][\d,]+) (.+) \((.+)\)`; „other items“ = abgeschnitten | Chat (Hover) | ✅ (Format) / ❓ Mutations-Sack-Name, ❓ exakter Hover-Text im Dump prüfen (seit 0.1.2 Hauptsignal für Farming/Pests) |
| **G13** | Trank/Buff | `BUFF! You have gained Douce Pluie de Stinky Cheese I! Press TAB or type /effects to view your active effects!` · `BUFF! You splashed yourself with Wisp's Ice-Flavored Water I! …` · `BUFF! You have gained Harvest Harbinger V!` | Chat | ✅ |
| **G14** | Verbraucht (allgemein) | `You consumed a Booster Cookie!` (Muster `You consumed a …`) | Chat | ✅ Format, ❓ welche Garden-Items das schreiben |
| **G15** | Repellent aktiv | Tab-Liste: ` Repellent: Regular (58m)` · ` Repellent: MAX (12s)` | Tab | ✅ |
| **G16** | In der Garden | Sidebar-Ortszeile ` ⏣ The Garden` bzw. ` ⏣ Plot - 4`; mit Pests ` ⏣ The Garden <Pest-Symbol> x1`, Plotzeile `Plot - 4 <Pest-Symbol> x1` (Pest-Symbol = `` oder ``, Ressourcenpaket-Glyphe) | Sidebar | ✅ |
| **G17** | Composter | Menü „Composter“, Item-Lore `Compost Available: 62`; Tab-Widget Composter (Organic Matter, Fuel, Time Left) | Menü/Tab/Chat | ✅ Lore, ✅ Chat „Added 640,000 organic matter to the composter!“ / „Added 210,000 fuel to the composter!“ und „You Supercrafted Box of Seeds x25!“ (Dump 0.2.21), bei einem Stück ohne „x1“, ✅ Menütitel „Composter“ und „Craft Item“ (SkyHanni) |
| **G18** | Im Greenhouse | Menü `Configure Plots` (über die Desk): Items in Slot 2–6, 11–15, 20–24, 29–33, 38–42 = 5×5 Plots; Name `§aPlot §7- §b4` (Muster `§.Plot §7- §b(?<name>.*)`), Greenhouse hat die Lore-Zeile `§7Greenhouse Plot`. Plotnamen merken (Config), dann mit der Sidebar-Zeile ` ⏣ Plot - <name>` (G16) vergleichen | Menü + Sidebar | ✅ Menü (SkyHanni `GardenPlotApi`), ❓ Sidebar im Greenhouse |
| **G19** | Visitor-Fenster offen | Inventartitel = Name des Visitors, Erkennung über G9 | Menü | ✅ |
| **G20** | Welt-/Inselwechsel | `ClientPlayConnectionEvents.JOIN`, Sidebar-Ort | – | ✅ |
| **G21** | Item verbraucht | eigenes Inventar: Anzahl eines Items sinkt, kein Screen offen, keine Wurf-Taste in den letzten 10 Ticks | Inventar | ❓ (eigene Logik, testen) |
| **G22** | Brass-Stand | Sidebar `Brass: §c3,416` (Muster `(?:§.)*(?:Copper|Brass): (?:§.)*(?<brass>[\d,]+).*`); Tab-Widget `Copper: …` (altes Wort) | Sidebar/Tab | ✅ |
| **G23** | Kaufpreis merken | AH: `You purchased New Year Cake (Year 143) for 2,000,000 coins!` · Bazaar: `[Bazaar] Bought 1x Small Storage for 3,999.5 coins!` (nicht: `Buy Order Setup!` – das ist nur eine Order) | Chat | ✅ |
| **G24** | Greenhouse-Plots im Plot-Menü | Desk → `Configure Plots`: Item `Plot - 4`, Lore-Zeile mit `Greenhouse` (Muster `plotMenu`/`plotItem`/`greenhouseLore`), Wortlaut `§7Greenhouse Plot` | Menü | ✅ (aus SkyHanni) |
| **G25** | Finnegan im Amt | `api.hypixel.net/v2/resources/skyblock/election` → `mayor.name`, `mayor.perks[].name`, `mayor.minister.perk.name` | API | ❓ (Aufbau aus SkyHanni, Abschnitt `== Finnegan ==` im Dump) |
| **G26** | Kernel bekommen | `[NPC] Feast Chef Ted: Thanks for the donation! I've added a Kernel to your purse.` · dazu `RARE CROP! Seasoning (+115) (automatically donated)` | Chat | ✅ (Wortlaut aus SkyHanni) |
| **G27** | Feast-Belohnung abholen | Menü `Harvest Feast` bzw. `Grand Feast` (nur unter Finnegan) bei Feast Chef Ted | Menü | Titel ✅, Ablauf der Abholung ❓ |
| **G28** | Pests-Widget | Tab: ` Alive: 0` · ` Cooldown: 3m 29s` / `READY` / `MAX PESTS` · ` Spray: Plant Matter (9m)` / `None` (Plot, auf dem man steht) · ` Plots: 4, 12, 13` (nur mit Pests) | Tab-Liste | ✅ (Dump 20.12.), `Plots:`/`READY`/`MAX PESTS` aus SkyHanni |
| **G29** | Befehle der Hotkeys | `/setspawn`, `/warp garden`, `/plottp <Plot>`, `/plottp barn`, `/desk`, `/sax`, `/pet` (SkyHanni), `/wardrobe` | – | `/wardrobe` ❓ |

## Details, die man leicht falsch macht
- **G1 Field Mouse / Lunar Moth:** mehrere G1-Zeilen pro Kill. Kill nur zählen bei Item `Dung` (Field Mouse) bzw. `Enchanted Sunflower` (Lunar Moth). `Overclocker 3000` in G1-Form nie als Kill zählen.
- **G2 nicht mit Slayer-Drops verwechseln:** nur Zeilen mit `(+Zahl)` oder `(Cocoaleech)` am Ende; und nur auf der Garden-Insel.
- **G8 vs. G2:** `RARE DROP! You dropped …` (mit „You dropped“) gehört zu Crop Fever, `RARE DROP! <Item> (+…)` zu Pests.
- **G10:** Die REWARDS-Zeilen sind 4 Leerzeichen eingerückt, mit `+` davor; Brass/Bits/XP stehen da auch. Für den Wert reicht das gelesene Angebot aus G9 – die Chatzeilen nur nehmen, wenn das Angebot fehlt (z. B. Menü nicht offen gesehen) ❓.
- **G11:** Bei Sammel-Abholung („Claim multiple farming contest“) kommen mehrere `»`-Zeilen und eine gemeinsame REWARDS-Liste → einmal buchen.
- **G12:** Sack-Meldungen fassen die **letzten 30 s** zusammen → für Zuordnung „wo war ich in den letzten 30 s“ merken. Nicht auswerten, wenn in den letzten 10 s ein Sack-Menü offen war (sonst zählt Rein-/Rausräumen).
- **Brass = Copper:** Hypixel hat Copper in „Brass“ umbenannt (SkyHanni-Migration 150, NEU-Repo `SKYBLOCK_COPPER` heißt jetzt „Brass“). Muster für beide Wörter schreiben: `(?:Copper|Brass)`.
- **Tasty Cheese** hat die ID `CHEESE_FUEL`.
- **Bountiful** wird alle 30 s gesammelt in die Purse gebucht (Wiki) – also keine Einzel-Gutschriften pro Crop erwarten.

## Hilfsmittel, ohne eigenen Dump-Befehl (Nutzer hat evtl. SkyHanni)
- `latest.log` (Instanzordner `logs/`): jede Chatzeile als `[CHAT] …` – ohne Farbcodes und ohne Hover, reicht aber für G1, G4, G7, G8, G10, G11, G13, G23.
- SkyHanni-Befehle (kopieren in die Zwischenablage): `/shcopyitem` (Item-Daten inkl. custom_data → G6, Potion-IDs), `/shcopyinternalname`, `/shcopyscoreboard` (G5, G16, G18, G22), `/shcopytablist` (G15, G17).
- Screenshots für Hover-Texte (`[Sacks]`-Meldung G12, „Accept Offer“ G9); F3+H zeigt erweiterte Tooltips.

## Dump-Plan (für den Nutzer, ein Durchgang reicht)
`/gardenprofit dump` schreibt die letzten 300 Chatzeilen (mit Formatcodes und Hover-Texten), Sidebar, Tab-Liste, Titel des offenen Menüs, Lore der Menü-Items und custom_data des gehaltenen Items nach `config/gardenprofit/dumps/`. Danach einmal:
1. 2 Minuten mit Cultivating-Werkzeug farmen (G5, G6, Bountiful-Gutschrift).
2. Einen Pest töten (G1, G3).
3. Einen Spray benutzen (G4).
4. Einen Visitor öffnen und annehmen (G9, G10).
5. Ins Greenhouse gehen, ernten (G12, G18). Vorher Desk → Configure Plots offen lassen und dumpen (G24).
6. Einen Trank trinken / Repellent benutzen (G13, G15, G21).
7. Nach einem Contest bei Jacob abholen (G11).
8. Unter Finnegan: ein paar Kernels farmen, in der Garden bei Feast Chef Ted einen Milestone abholen, danach dumpen (G25–G27).
