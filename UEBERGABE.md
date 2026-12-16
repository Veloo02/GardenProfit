# Übergabe an Claude Code – GardenProfit

## 1. Vorbereitung (Nutzer, einmalig)
1. Auf GitHub ein **neues privates Repo** anlegen, z. B. `Veloo02/GardenProfit` (leer, ohne README).
2. Den Inhalt dieser ZIP in den Repo-Ordner entpacken (`CLAUDE.md` liegt dann ganz oben) und pushen – oder Claude Code macht das.
3. Claude Code in diesem Ordner starten (oder als Cloud-Session mit dem Repo).

## 2. Start-Prompt (so in Claude Code einfügen)
```
Lies CLAUDE.md, FEATURES.md und alle Dateien in docs/. Baue GardenProfit, einen
schlanken Garden-Profit-Tracker für Hypixel SkyBlock (Fabric, MC 26.2), als
eigenständigen Mod in DIESEM Repo. Mein Repo Veloo02/BlazeUtils darfst du nur
lesen: Gerüst und die in docs/WIEDERVERWENDEN.md genannten Klassen von dort
hierher kopieren, dort aber nichts ändern oder pushen. Arbeite Meilenstein 1 ab (alle M-Punkte),
jeder Parser mit JUnit-Tests aus docs/HYPIXEL-SIGNALE.md. Halte dich an die Regel
"klein bleiben": ein HUD-Panel, eine Einstellungsseite, keine Extras ohne Rückfrage.
Wenn der Build grün ist: Jar nach download/gardenprofit.jar, pushen, mir den Link geben
und sagen, welche Dump-Schritte ich im Spiel machen soll.
```

## 3. Reihenfolge
| Schritt | Inhalt | Fertig, wenn |
|---|---|---|
| 1 | Gerüst (aus BlazeUtils kopiert), Mod-ID `gardenprofit`, Build + GitHub Actions im **eigenen** Repo | `./gradlew build` grün, Jar läuft allein und zusammen mit BlazeUtils |
| 2 | `core/`: Text/Numbers, Ledger, ActiveClock, SessionManager + Tests | Tests grün |
| 3 | Parser G1, G2, G4, G7, G8, G9/G10, G13 + Tests | alle Beispielzeilen grün |
| 4 | Preise (PriceService übernehmen, Instant Buy + NPC ergänzen) | `/gardenprofit price Enchanted Potato` zeigt Preis |
| 5 | Anbinden: Chat, Sidebar (Purse, Garden), Werkzeug-Zähler, Inventar-Watcher, Visitor-Menü | Simulation füllt alle Zeilen |
| 6 | HUD-Panel + Editor + Einstellungsseite + Befehle | sieht aus wie `docs/mockup-hud.png` |
| 7 | Speichern (total/session) | Neustart behält Werte |
| 8 | Jar an Nutzer → Dump-Plan (`docs/HYPIXEL-SIGNALE.md` unten) | Dump liegt vor |
| 9 | ❓ aus Dump auflösen, Meilenstein 2 (Contests, Greenhouse) | – |
| 10 | Meilenstein 3 (Composter) | – |

## 4. Test ohne Hypixel
`./gradlew runClient` → Einzelspielerwelt → `/gardenprofit sim` spielt Beispielzeilen ab (Pest-Kills, Spray, Rare Crop, Visitor, Contest, Trank) und erhöht einen simulierten Werkzeug-Zähler. Simulierte Buchungen gehen in eine **eigene** Session und nie in `total.json`.

## 5. Offene Fragen an den Nutzer (Claude Code soll sie stellen, nicht raten)
1. **Visitor-Kosten:** verlangte Items zum Bazaar-**Kaufpreis** bewerten (Standard) oder zum Verkaufspreis, weil du sie selbst farmst?
2. **Zeile „Bountiful“:** Wenn das Werkzeug kein Bountiful hat, aber trotzdem Coins pro Crop kommen (z. B. Mayor-Perk) – eigene Zeile „Farming coins“ oder weglassen?
3. **Session-Verlauf** (`history.json`, letzte 50 Sessions): brauchst du den, oder reicht Session + Gesamt?
4. **Profile:** ein Gesamtstand für alle SkyBlock-Profile oder getrennt je Profil?
5. **Knopf im Pausenmenü** wie bei BlazeUtils – ja/nein?
6. **Taste fürs Menü:** welche? (I ist bei BlazeUtils belegt.)
7. **Medaillen** mitzählen (Ticket-Gegenwert, Standard aus) – ja/nein?

## 6. Was diese Übergabe bewusst offen lässt (❓, braucht Dump)
Der Nutzer kann ohne eigenen Dump-Befehl helfen: `latest.log` und SkyHanni-Befehle `/shcopyitem`, `/shcopyscoreboard`, `/shcopytablist` (siehe `docs/HYPIXEL-SIGNALE.md` → Hilfsmittel).
- Greenhouse: ob die Sidebar im Greenhouse den Plotnamen zeigt, Name des Mutations-Sacks in der Sack-Meldung, wie Ernte in Sacks/Inventar landet (G12/G18). Erkennung des Greenhouse-Plots selbst ist geklärt (Configure Plots).
- Bountiful-Gutschrift: kommt sie wirklich als ein Purse-Sprung alle 30 s?
- Potion-Preise: Item-Daten des Tranks (`/shcopyitem`) und welcher Lowest-BIN-Schlüssel greift (`POTION_STINKY_CHEESE` bei Coflnet geprüft, `POTION_STINKY_CHEESE;1` im NEU-Repo).
- Crop Analyzer: verbraucht er die Mutation? (Regel steht in `PROFITQUELLEN.md` Q7.)
- Kaufpreis-Zeilen (G23) im echten Spiel, damit der Trank mit dem echten Preis (z. B. 745k) abgezogen wird.
- Medaillen: Ticket-Kurs im Anita-Menü (seit 0.24 geändert).
- Neue Farming-Tools (seit 0.24 im SkyMart): Item-IDs und ob sie `farmed_cultivating` tragen.
- Composter: Ablauf beim Abholen.
