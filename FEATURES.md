# GardenProfit – Features (bewusst klein)

**Nutzerwunsch (16.12.2026):** „Die Mod soll nicht so eskalieren mit Settings, es soll nur Profit-Tracker sein.“
→ Ein HUD-Panel, eine Einstellungsseite, ein paar Befehle. **Keine** Extras wie bei BlazeUtils (keine Sounds, Erfolge, Ziele, Trainer, Webhooks, Farbwähler, Profile, Assistenten). Neue Ideen erst mit dem Nutzer absprechen.

Kürzel: **T** = Tracker, **E** = Einstellungen, **B** = Befehle, **X** = Technik.
Prio: **M** = Muss (Meilenstein 1), **S** = Soll (Meilenstein 2), **K** = Kann (Meilenstein 3).

## Tracker
| ID | Feature | Prio | Abnahme |
|---|---|---|---|
| T1 | **Farming**: Crops über Cultivating-Zähler, Weizen/Samen-Split, Wert nach Preisquelle | M | 1 min farmen → Farming-Zeile steigt; Zähler-Differenz × Preis stimmt (JUnit mit Beispiel-Lore/-Daten) |
| T2 | **Rare Crops + Crop Fever** unter Farming | M | Testzeilen aus `HYPIXEL-SIGNALE.md` G7/G8 werden gebucht, „automatically donated“ = 0 |
| T3 | **Bountiful**: Purse-Gutschrift alle 30 s beim Farmen, Plausibilitätsprüfung | M | JUnit: Purse +200 nach 1.000 Crops → gebucht; +5.000 → nicht gebucht |
| T4 | **Pests**: Grund-Drops, seltene Drops, Pest-Coins, Kill-Zähler (Field Mouse/Lunar Moth/Overclocker-Sonderregeln) | M | Alle G1/G2-Beispielzeilen; Field Mouse mit 6 Zeilen = 1 Kill |
| T5 | **Sprays** als Kosten (`Sprays used: N (-X)`) | M | G4-Zeilen, mit und ohne Anzahl; Tasty Cheese = `CHEESE_FUEL` |
| T6 | **Consumables** als Kosten (Tränke, Repellent, Rosewater …), Liste erweiterbar; Preis = gemerkter Kaufpreis (G23), sonst Marktpreis; beim Verbrauch eingefroren | M | Trank im AH für 745k kaufen, trinken → `Consumables: 1 (-745k)`; ohne Kauf → Marktpreis; Item in Truhe legen → nichts |
| T7 | **Visitors**: Angebot lesen, bei `OFFER ACCEPTED` buchen; Einnahmen + Brass, Kosten getrennt | M | JUnit mit Lore aus `PROFITQUELLEN.md` Q5; abgelehnter Visitor → nichts |
| T8 | **Contests**: Abhol-Block lesen (Tickets, Bücher, Overclocker, Medaillen) | S | Beispielblock G11 → richtige Mengen |
| T9 | **Greenhouse**: Mutationen + Crops aus Sack-Meldungen im Greenhouse | S | erst nach Dump (G12/G18) |
| T10 | **Composter**: abgeholter Compost minus Input | K | nach Dump (G17) |
| T11 | **Aktive Zeit** mit AFK-Pause (Standard 60 s) | M | JUnit mit simulierter Uhr: 10 min aktiv + 5 min AFK = 10 min |
| T12 | **Session / Pro Stunde / Gesamt** | M | Session-Reset per Knopf; neue Session nach 30 min außerhalb der Garden; Gesamt bleibt |
| T13 | **HUD-Panel** wie `docs/HUD.md` | M | sieht aus wie `docs/mockup-hud.png`; leere Zeilen versteckt |
| T15 | **Finnegan** (Nutzerwunsch, seit 0.2.42) | – | Finnegan Mayor/Minister → seine Items in eigener Zeile, sonst zählt alles wie vorher |
| T16 | **Garden-Hotkeys** (Nutzerwunsch, seit 0.2.43): Set spawn, Garden spawn, nächster Pest-Plot, Barn, Desk, Sacks, Wardrobe, Pets | – | 1 Tastendruck = 1 Befehl, nur in der Garden, unbelegt ausgeliefert |
| T17 | **Pest-Cooldown + Spray-Restzeit** im Panel (seit 0.2.43) | – | gleiche Werte wie in der Tab-Liste |
| T18 | **Visitor-Fenster** (seit 0.2.43) | – | links neben dem Visitor-Menü: Belohnung minus Items |
| T14 | **Speichern** (total/session atomar, alle 60 s + beim Beenden) | M | Spiel beenden, neu starten → Werte da |

## Einstellungen (eine Seite, mehr nicht)
| ID | Einstellung | Standard |
|---|---|---|
| E1 | Tracker an/aus | an |
| E2 | Price source: Sell Offer / Instant Sell / NPC | Sell Offer |
| E3 | Quellen einzeln an/aus: Farming, Bountiful, Pests, Visitors, Contests, Greenhouse, Composter | alle an |
| E4 | Kosten abziehen (Sprays, Consumables, Visitor items, Composter input) | an |
| E5 | Brass value: Auto (Green Thumb I ÷ 1500) / Custom (Zahl) / Off | Auto |
| E6 | Count medals (Ticket-Gegenwert, kein echtes Geld) | aus |
| E7 | AFK pause after … s | 60 |
| E8 | New session after … min away (0 = nie) | 30 |
| E9 | Show rows for: Session / Total | Session |
| E10 | Only in Garden | an |
| E11 | Tracked consumables (Liste: Item-ID + optional Effektname, + / −) | siehe Q K2 |
| E12 | Knöpfe: Edit position · Reset session · Reset total (mit Bestätigung) | – |
| E13 | Spray items: Ignored/Counted – Sprayonator-Köder (Plant Matter, Compost, Jelly, Honey Jar, Dung, Tasty Cheese) zählen 0 beim Profit (Standard: Ignored, seit 0.2.12) | Ignored |
| E14 | Pest/Spray timers (seit 0.2.43) | an |
| E15 | Visitor offer value (seit 0.2.43) | an |

Menü öffnen: `/gardenprofit` (Alias `/gp`) und eine Taste (Standard: keine Belegung, damit nichts mit BlazeUtils' **I** kollidiert).

## Befehle
| ID | Befehl | Prio |
|---|---|---|
| B1 | `/gardenprofit` – Menü | M |
| B2 | `/gardenprofit reset [session|total]` | M |
| B3 | `/gardenprofit breakdown` – Aufschlüsselung im Chat | M |
| B4 | `/gardenprofit dump` – Debug-Dump (Chat inkl. Hover, Sidebar, Tab, Menü-Lore, custom_data des gehaltenen Items) | M |
| B5 | `/gardenprofit price <Name>` – zeigt gefundenen Preis/ID (zum Prüfen der Potion-IDs) | M |

## Technik
| ID | Punkt | Prio |
|---|---|---|
| X1 | Eigenständiger Mod im eigenen Repo (Mod-ID `gardenprofit`), unabhängig von BlazeUtils, beide gleichzeitig installierbar | M |
| X2 | Code aus BlazeUtils übernehmen statt neu schreiben (`docs/WIEDERVERWENDEN.md`) | M |
| X3 | Alle Parser in `core/` mit JUnit-Tests aus den Beispielzeilen | M |
| X4 | Nur lesen: keine Pakete senden/verändern, keine Klicks, kein Automatisieren | M |
| X5 | Simulation `/gardenprofit sim` füttert alle Quellen mit Testzeilen (HUD ohne Hypixel prüfen) | M |

## Bewusst NICHT
- Bits, XP, Powder, Pest-Währung, Sowdust bewerten.
- Kaufpreis aus dem Auktionshaus suchen (Marktpreis reicht).
- Mehrere HUD-Panels, Diagramme, Verlauf-Menüs, Sounds, Discord, Erfolge.
- Farming-Schätzung ohne Cultivating.
