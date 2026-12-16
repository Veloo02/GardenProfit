# Testfälle – Eingabe → erwartete Buchung

Direkt als JUnit-Tests übernehmen (Formatcodes vorher entfernen, außer wo angegeben). Quelle der Zeilen: SkyHanni-Tests/REGEX-TEST (Stand 16.12.2026); Zeilen mit *(gebaut)* sind nach dem Muster selbst zusammengesetzt und mit dem ersten Dump zu prüfen. `Entry(source, itemId|Name, amount, cost)`.

## Pests (G1–G3)
| Eingabe | Erwartet |
|---|---|
| `You received 7x Enchanted Potato for killing a Locust!` | PESTS, „Enchanted Potato“ ×7; Kill +1 |
| `You received 64x Enchanted Sugar for killing a Mosquito!` | PESTS, „Enchanted Sugar“ ×64; Kill +1 |
| `You received 6x Enchanted Cocoa Beans for killing a Moth!` | PESTS, „Enchanted Cocoa Beans“ ×6; Kill +1 |
| 6 Zeilen Field Mouse, eine davon `… Dung for killing a Field Mouse!` | 6 Items gebucht; Kill +1 (nur bei Dung) |
| `You received 1x Overclocker 3000 for killing a Beetle!` *(gebaut)* | Item gebucht, **kein** Kill |
| `RARE DROP! Mutant Nether Wart x9 (+134)` | PESTS, „Mutant Nether Wart“ ×9 |
| `PET DROP! Slug (+78)` | PESTS, „Slug“ ×1 |
| `RARE DROP! Not Just a Pest Vinyl (Cocoaleech)` | PESTS, „Not Just a Pest Vinyl“ ×1 |
| `RARE DROP! Enchanted Book (+150 ✯ Magic Find)` (Slayer) *(gebaut)* | **nichts** |
| Purse 1.000.000 → 1.004.500, 1 s nach Kill, kein Menü | PESTS, Coins 4.500 |
| Purse +4.500, 5 s nach Kill | **nichts** |
| Purse +25.000, 1 s nach Kill | **nichts** |

## Sprays (G4)
| Eingabe | Erwartet |
|---|---|
| `SPRAYONATOR! You sprayed Plot - 6 with Compost!` | SPRAYS, `COMPOST` ×1, Kosten |
| `SPRAYONATOR! You sprayed Plot - 7 with 3 Plant Matter!` | SPRAYS, `PLANT_MATTER` ×3, Kosten |
| `SPRAYONATOR! You sprayed Plot - 2 with Tasty Cheese!` *(gebaut)* | SPRAYS, `CHEESE_FUEL` ×1, Kosten |

## Farming (G6–G8, Q2)
| Eingabe | Erwartet |
|---|---|
| Hoe `THEORETICAL_HOE_POTATO_3`, `farmed_cultivating` 1.000.000 → 1.002.400 | FARMING, `POTATO_ITEM` ×2.400 |
| Hoe zum ersten Mal gesehen (Zähler 5.000.000) | **nichts** (nur merken) |
| Wheat-Hoe, Zähler +1.000 | `WHEAT` ×400, `SEEDS` ×600 |
| `RARE CROP! Cropie (+97)` | FARMING, „Cropie“ ×1 |
| `RARE CROP! Cane Knot (+137.6)` | FARMING, „Cane Knot“ ×1 (Dezimalzahl in der Klammer!) |
| `VERY RARE CROP! Burrowing Spores` | FARMING, „Burrowing Spores“ ×1 (ohne Klammer) |
| `RARE CROP! Seasoning (+115) (automatically donated)` | FARMING, Wert 0 |
| `WOAH! You caught a case of the CROP FEVER for 60 seconds!` dann `RARE DROP! You dropped 48x Enchanted Melon Slice!` | FARMING, „Enchanted Melon Slice“ ×48 |
| … und `UNCOMMON DROP! You dropped 24x Enchanted Melon Slice!` | FARMING, „Enchanted Melon Slice“ ×24 |
| `RARE DROP! You dropped 48x Enchanted Melon Slice!` **ohne** Crop-Fever-Start | **nichts** |
| 1.000 Crops in 30 s, Bountiful-Hoe, Purse +200 | BOUNTIFUL, Coins 200 |
| 1.000 Crops, Purse +5.000 | **kein** Bountiful |

## Visitors (G9/G10)
| Eingabe | Erwartet |
|---|---|
| Accept-Offer-Lore aus `PROFITQUELLEN.md` Q5, dann `OFFER ACCEPTED with Duke (UNCOMMON)` | VISITORS: Brass ×23, „Jacob's Ticket“ ×1, „Flowering Bouquet“ ×1; VISITOR_ITEMS (Kosten): „Enchanted Hay Bale“ ×28; Visitors +1 |
| Lore gelesen, Menü geschlossen, kein `OFFER ACCEPTED` | **nichts** |
| `+7.2k Farming XP`, `+15 Garden Experience`, `+10 Bits` | Wert 0, nicht gebucht |

## Contests (G11)
| Eingabe | Erwartet |
|---|---|
| Block aus `PROFITQUELLEN.md` Q6 | CONTESTS: „Jacob's Ticket“ ×271, „Turbo-Cacti I“ ×1, „Overclocker 3000“ ×4; Gold-Medaillen ×8 (nur bei „Count medals“); Carnival Ticket/Bits: nichts |

## Consumables (G13, G21, G23)
| Eingabe | Erwartet |
|---|---|
| `You purchased Douce Pluie de Stinky Cheese I Potion for 745,000 coins!`, später Trank weg aus Inventar (kein Menü) + `BUFF! You have gained Douce Pluie de Stinky Cheese I! Press TAB or type /effects to view your active effects!` | CONSUMABLES, ×1, Kosten 745.000 (eingefroren) |
| Trank weg aus Inventar, **ohne** BUFF-Zeile | **nichts** (Effektname ist Pflicht) |
| Trank in eine Truhe gelegt (Container offen) | **nichts** |
| Pest Repellent weg, kein Menü, kein Kauf gemerkt | CONSUMABLES, `PEST_REPELLENT` ×1, Kosten = Instant-Buy-Preis |
| `[Bazaar] Buy Order Setup! 50x Enchanted Iron Ingot for 26,085 coins.` | **kein** Kaufpreis merken (nur Order) |

## Aktive Zeit / Session
| Eingabe | Erwartet |
|---|---|
| 10 min mit Aktivität alle 20 s, dann 5 min nichts, AFK 60 s | aktive Zeit 11 min (10 + die 60 s bis zur AFK-Erkennung; Festlegung: diese Wartezeit zählt mit, das hält die Uhr einfach) |
| Aktive Zeit 30 s, Profit 1M | Profit/h „–“ |
| 45 min nicht in der Garden, dann wieder rein | neue Session, Total unverändert |
