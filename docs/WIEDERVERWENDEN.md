# Was aus BlazeUtils übernommen wird (und was nicht)

> GardenProfit hat ein **eigenes Repo**. BlazeUtils wird nur gelesen; die Dateien unten werden in dieses Repo **kopiert** und hier weiterentwickelt. Keine Gradle-Abhängigkeit, kein Submodul, keine Änderungen im BlazeUtils-Repo.

BlazeUtils gehört dem Nutzer (privates Repo `Veloo02/BlazeUtils`, Stand Commit `98af35b`, 16.12.2026) → Code darf frei kopiert werden. Paket `dev.blazeutils` → `dev.gardenprofit` umbenennen. **Nur kopieren, was gebraucht wird**, und beim Kopieren alles Blaze-Spezifische rauswerfen.

## Übernehmen
| BlazeUtils-Datei | Wofür in GardenProfit | Anpassen |
|---|---|---|
| `build.gradle`, `settings.gradle`, `gradle.properties`, `gradle/` + `gradlew*` | Build für MC 26.2 / Java 25 / Loom 1.19 | `archivesName`, `group`, `version=0.1.0`, Mod-ID |
| `.github/workflows/build.yml` | Jar per GitHub Actions bauen (Nutzer hat evtl. kein JDK 25) | Namen |
| `src/main/resources/fabric.mod.json` | Mod-Metadaten | `id: gardenprofit`, Name, Beschreibung, Einstiegspunkt |
| `core/text/Text`, `Numbers`, `Fmt` | Farbcodes entfernen, Zahlen lesen (`1,234` `61.2M`), Kurzformat | – |
| `core/loot/PricePick` | Preisart wählen | um Instant Buy / NPC erweitern |
| `core/loot/MobCoins` | Purse-Beobachtung mit Pausen nach Verkauf/Bank | **Achtung:** `"You received "` steht dort in der Sperrliste – das ist genau die Pest-Drop-Zeile (G1)! Für Pest-Coins diese Sperre nicht anwenden. Logik in neue Klasse `core/coins/PurseWatcher` |
| `mc/PriceService` | Bazaar + Items-API + Lowest BIN + Offline-Cache | zusätzlich `npc_sell_price` aus der Items-API und `ID_OVERRIDES` für Potions. Bazaar-Felder: `quick_status.buyPrice` = niedrigstes Verkaufsangebot = **Sell Offer** und zugleich **Instant-Buy-Preis** (Kosten); `quick_status.sellPrice` = höchste Kauforder = **Instant Sell**. BlazeUtils nutzt `buyPrice` schon richtig für Sell Offer. |
| `mc/SidebarReader` | Sidebar lesen (Garden? Purse? Plot?) | Blaze-Teile raus |
| `mc/ChatHook` | Chatzeilen mitlesen (`ClientReceiveMessageEvents.ALLOW_GAME`) | **nichts ausblenden** – GardenProfit filtert keinen Chat, gibt immer `true` zurück |
| `mc/DumpWriter` | `/gardenprofit dump` | + Hover-Texte, Tab-Liste, Menü-Lore, custom_data |
| `config/ConfigManager` | Gson, atomar speichern | nur die paar Felder aus `FEATURES.md` E1–E12 |
| `hud/Ui`, `hud/Theme` (nur Textzeichnen) | Zeilen mit Farbcodes + Schatten zeichnen | Theme-Vorlagen/Farbwähler weglassen |
| `gui/HudEditorScreen` | Panel verschieben/skalieren | auf ein Element kürzen |
| `mc/PauseMenuButton` | ❓ Nutzer fragen, ob ein Knopf im Pausenmenü gewünscht ist – sonst weglassen | – |
| `src/test/.../ParserTest`-Stil | JUnit-Aufbau | – |

## Nicht übernehmen
`SettingsScreen` (2.500 Zeilen, viel zu groß → eine neue, kurze Seite bauen), `SetupScreen`, `ColorPickerScreen`, `TrainerScreen`, `Profiles`, `Layouts`, `Exporter`, `FullBackup`, `RecordStore`, `Simulation` (neu und klein schreiben), `EntityScanner`, `TargetReader`, `Sounds`, `Webhook`, `WindowAttention`, `DropScreenshot`, `ChatDisplay`, alles in `core/` außer den oben genannten.

## Was BlazeUtils nicht hat – Vorlagen aus anderen Mods (nur lesen, eigene Lösung schreiben)
| Thema | Wo nachsehen | API in 26.x |
|---|---|---|
| Werkzeug-Zähler aus Item-Daten | Skyblocker `skyblock/garden/FarmingHud.java` → `tryGetCounter`; `utils/ItemUtils.getCustomData` | `stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY)` → `CompoundTag` → `getLongOr("farmed_cultivating", 0)`; Skyblocker nutzt dafür einen Accessor (`CustomDataAccessor.getTag()`), alternativ `customData.copyTag()` ❓ |
| Sack-Meldung mit Hover | Skyblocker `skyblock/ItemPickupWidget.java` → `onChatMessage` | `message.getSiblings().getFirst().getStyle().getHoverEvent()` → `instanceof HoverEvent.ShowText st` → `st.value().getString()`; Muster `([+-])([\d,]+) (.+) \((.+)\)` |
| Tab-Liste lesen | Skyblocker `skyblock/tabhud/util/PlayerListManager.java` | `mc.getConnection().getOnlinePlayers()` → `PlayerInfo::getTabListDisplayName` |
| Menü-Inhalt lesen (Visitor, Composter) | Skyblocker `skyblock/garden/visitor/VisitorHelper.java` | `ScreenEvents.afterInit` + `AbstractContainerScreen` → `getMenu().slots`, Titel `screen.getTitle()`; Lore: `stack.get(DataComponents.LORE)` (NoFrills `Utils.getLoreLines`) |
| Visitor-Logik | SkyHanni `features/garden/visitor/VisitorListener.kt`, `VisitorTooltipParser.kt` + Test `VisitorToolTipParserTest.kt` | – |
| Pest-Logik | SkyHanni `features/garden/tracker/PestProfitTracker.kt`, `pests/PestApi.kt` | – |
| Contest-Abholung | SkyHanni `features/chat/CompactJacobClaim.kt` | – |
| Crop-Zähler | SkyHanni `features/garden/tracker/GardenCropBreakTracker.kt` | – |
| Purse | SkyHanni `data/PurseApi.kt` | – |
| Aktive Zeit | SkyHanni `features/garden/GardenUptimeManager.kt` | – |

Lizenzen: SkyHanni LGPL-2.1, Skyblocker LGPL-3.0, NoFrills GPL-3.0 → **nicht kopieren**, nur Verhalten und Spieltexte nachbauen.
