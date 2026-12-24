# HUD – genau ein Panel

Vorbild vom Nutzer: `referenz/profit-anzeige-vorbild.png` (SkyHanni Pest Profit Tracker). Kostenbeispiel: `referenz/kosten-beispiel-stinky-cheese.png`.
Mockup: `mockup-hud.png`.

![Mockup](mockup-hud.png)

## Zeilen (in dieser Reihenfolge)
| Zeile | Format (Minecraft-Farbcodes) | Wann sichtbar |
|---|---|---|
| Titel | `§e§lGarden Profit Tracker` | immer |
| Farming | `§7Farming: §6<Wert>` (Crops + Rare Crops + Crop Fever) | Wert ≠ 0 |
| Bountiful | seit 0.2.13 keine eigene Zeile: im Farming-Wert enthalten, im Hover von Farming als „Bountiful coins“ | – |
| Pests | `§7Pests §8(<N> kills)§7: §6<Wert>` (Zähler links, Wert rechtsbündig, seit 0.2.18) | Wert ≠ 0 |
| Visitors | `§7Visitors: §6<Wert> §8(<N>)` | Wert ≠ 0 |
| Contests | `§7Contests: §6<Wert>` | Wert ≠ 0 |
| Greenhouse | `§7Greenhouse: §6<Wert>` | Wert ≠ 0 |
| Composter | `§7Composter: §6<Wert>` | Wert ≠ 0 |
| Sprays | `§aSprays used: §a<N> §7(§c-<Kosten>§7)` – **genau wie Screenshot** | N > 0 |
| Consumables | `§aConsumables: §a<N> §7(§c-<Kosten>§7)` | N > 0 |
| Visitor items | `§aVisitor items: §a<N> §7(§c-<Kosten>§7)` | N > 0 |
| Composter input | `§aComposter input: §7(§c-<Kosten>§7)` | Kosten > 0 |
| Pro Stunde | `§eProfit Per Hour: §6<Zahl> coins` („–“ unter 60 s aktiver Zeit) | immer |
| Session | `§eSession Profit: §6<Zahl mit Tausenderpunkten> coins` | immer |
| Gesamt | `§eTotal Profit: §6<Zahl> coins` | immer |
| Pest-Cooldown | `§ePest Cooldown: §b3m 29s` (`§aREADY`, `§cMAX PESTS`), Haarlinie darüber, seit 0.2.43 | Tab-Widget „Pests“ an, E14 |
| Spray | `§eSpray §8(Plant Matter)§7: §b9m` (unter 5 min rot), `§eSpray: §cnone` nur auf einem Plot, seit 0.2.43 | wie oben |

- Werte in den Quellenzeilen kurz (`12.4M`, `820k`, `4.8k`), die drei Summenzeilen ausgeschrieben mit Tausendertrennern – wie im Vorbild. BlazeUtils `core/text/Numbers` + `Fmt` übernehmen.
- Quellenzeilen zeigen die **Session**. Eine Einstellung „Show rows for: Session / Total“ (Standard Session).
- Leere Zeilen weglassen, damit das Panel klein bleibt.
- Abgeschaltete Quellen (Einstellungen) erscheinen nicht und zählen nicht.
- Sichtbar nur in der Garden (Einstellung „Only in Garden“, Standard an). Optional „Hide while farming“ (Standard aus).
- Kein Hintergrund-Kasten nötig (Vorbild hat keinen). Text mit Schatten.

## Verschieben/Skalieren
- HUD-Editor aus BlazeUtils übernehmen, aber nur für dieses eine Element: ziehen, Mausrad = Skalieren, Rechtsklick = zurücksetzen. Öffnen über Knopf „Edit position“ in den Einstellungen.

## Detail (statt Hover – hält es einfach)
- `/gardenprofit breakdown` schreibt die Aufschlüsselung in den Chat: je Quelle die Items mit Menge × Preis, Kosten je Item, aktive Zeit. Gleicher Inhalt als Seite „Breakdown“ im Menü.

## Design seit 0.2.3 (Nutzerwunsch: „wie BlazeUtils“)
- Titelzeile: „Garden Profit Tracker“ links, **Uptime** (aktive Zeit der Session) rechts; davor `AFK` (orange) bzw. `STOPPED` (rot).
- Dünne Linie unter dem Titel, darunter Zeilen mit Label links und Wert rechtsbündig.

## Im Inventar (seit 0.2.1, Knöpfe seit 0.2.3)
Öffnet man das eigene Inventar (E) in der Garden, wird das Panel darüber gezeichnet; darunter (bzw. darüber, wenn unten kein Platz) zwei Knöpfe im BlazeUtils-Stil (dunkles Kästchen, farbige Unterkante):
- **Stop** (orange) / **Resume** (grün): hält Uhr und Zählen an (gleich wie der Schalter „Tracker“ in den Einstellungen).
- **Reset** (rot): Session zurücksetzen, zweimal klicken innerhalb 3 s („Click again!“).
- **Hover** über eine Quellenzeile (Farming, Pests, Visitors …): Tooltip mit den Top 10 Posten (Menge, Name, Wert), Rest als „+N more – /gp breakdown“. Seit 0.2.11.
Code: `hud/InventoryPanel`.
