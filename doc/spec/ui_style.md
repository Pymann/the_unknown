# UI-Stil: Retro-RPG (Stand 11.12.2026)

Ziel: Fenster, Schrift und Symbole wie in einem 16-Bit-Rollenspiel, aber
eigene Optik, keine Nachbildung eines bestimmten Spiels.  Alles laeuft auf
Telefon (Hoch- und Querformat, Touch) und am Rechner (Maus, Tasten).

## Regeln

1. **Nichts haelt das Spiel an.**  Es ist ein MMO: kein Fenster, kein Menue und
   keine Faehigkeitenwahl stoppt die Spielschleife.  Fenster nehmen Eingaben
   nur in ihrer Flaeche (`set_input_blocking`), darunter laeuft alles weiter
   (Test: `test/ui/test_game_ui.aiml` prueft die Angriffsladung bei offenem
   Beutel).  Kein Ringmenue (Nikolai, 11.12.2026).
2. **Kleine Leinwand, ganzzahlig skaliert.**  Kurze Seite ca. 360 Design-Pixel;
   die Engine skaliert um einen ganzen Faktor (1280x720 -> 640x360 x2,
   1080x2400 -> 360x800 x3).  `UiLayout` (src/client/ui/ui_layout.aiml).
3. **Grosse Fenster** (Nikolai, 17.12.2026: "nutze fuer die Menue-Screens ruhig
   noch mehr vom Bildschirm"): Beutel, Held, Fokus, Skill-Buch, Questbuch,
   Haendler und Gilden sind 600x340 Design-Pixel, Menue 460x300, Wegstein
   460x240; das passt in die kleinste Querformat-Leinwand 640x360.  Sie decken
   die Fensterleiste ab; X (oder dieselbe Taste) schliesst.  `UiLayout.fit`
   setzt sie mittig und verkleinert sie, wo die Leinwand schmaler ist
   (Hochformat, nur Probe am Rechner; das Telefon laeuft quer).
4. **Touch zuerst**: Knoepfe mindestens 36x36, HUD-Knoepfe 52x48 Design-Pixel.
   Jede Aktion geht auch per Tippen; Tasten sind Abkuerzungen.
5. **Pixel bleiben Pixel**: Rahmen und Symbole werden zur Laufzeit in
   Design-Groesse gemalt und mit NEAREST gefiltert (FramePainter, PixelSymbols).
6. **Spielertext mit Umlauten**, Code und Bezeichner wie im Repo ohne.

## Bausteine

| Teil | Datei | Inhalt |
| --- | --- | --- |
| Rahmen | `src/client/ui/frame_painter.aiml` | Pixel-Rahmen in jeder Groesse: abgeschnittene Ecken, Kontur, Fase, gerasterter Verlauf (Bayer 4x4). Stile: Fenster (blau), HUD (dunkel, durchscheinend), Pergament, Holz |
| Symbole | `src/client/ui/pixel_symbols.aiml`, `assets/ui/symbols.yaml` | 12x12-Pixelbilder als **Daten** (Zeichen + 4 Farben), mit Pruefregel; spaeter koennen erzeugte Symbole dazukommen |
| Schriften | `assets/fonts/` | Press Start 2P (Titel, Knoepfe, Zahlen), Pixelify Sans (Text); beide SIL OFL 1.1 |
| Layout | `src/client/ui/ui_layout.aiml` | Leinwand, Up-/Landscape, Platz fuer Fenster und Leisten |
| Start | `src/client/ui/ui_start.aiml` | Fenster, Leinwand, Schriften in einem Aufruf |

## Farben

| Name | Wert | Wofuer |
| --- | --- | --- |
| Nacht | `0x0B0B1A` | Konturen, Faecher |
| Pergament | `0xE8D9A8` | Rahmen, Knopfrand |
| Gold | `0xFFD86B` | Titel, Auswahl, aktuelle Zone |
| Text | `0xF4F0E0` | Fliesstext |
| Gedaempft | `0x8A93C0` | Beschriftungen, Hinweise |
| Holz | `0x5A3A1A` / Hover `0x7A5226` | Knoepfe |
| Streifer | `0xE0B030` | Vorrat und Trefferanzeige "schwach" |
| Treffer | `0xD04030` | Vorrat und Trefferanzeige "normal" |
| Kritisch | `0xB050D0` | Vorrat und Trefferanzeige "stark" |
| Ladung | `0x5AC8E0` (voll: Gold) | Angriffsladung |

## Bildschirme

| Bildschirm | Datei | Test |
| --- | --- | --- |
| Charaktererstellung (Name, Volk mit Pfeilen, kein Login) | `character_creation.aiml` | `test/ui/test_character_creation.aiml` |
| HUD: Status, Zone, Fensterleiste unten (Bag/Hero/Map/Talk/Quests/Menu), Aktionsfeld 3x3 rechts unten (Tasten 1-9, Angriff = Feld 9 unten rechts und Leertaste, Trank = Feld 8), Meldungen | `hud.aiml` + `ui_layout.aiml` | `test/ui/test_game_ui.aiml`, `test/unit/test_control_pad.aiml` |
| Menü im Spiel: Weiterspielen, Speichern, Claude-Key mit KI on/off, PixelLab-Key | `game_menu.aiml` | `test/ui/test_game_ui.aiml` |
| Beutel und Ausruestung | `inventory_view.aiml` + `src/shared/player/inventory.aiml` | `test/ui/test_inventory_view.aiml`, `test/unit/test_inventory.aiml` |
| CharacterSheet (Attribute, Stufe, Vorraete; SKILLS, FOCUS) | `character_sheet.aiml` | `test/ui/test_game_ui.aiml` |
| Fokus-Regler und Skills in Kurzform | `skill_sheet.aiml` | `test/ui/test_game_ui.aiml` |
| Skill-Buch: alle beherrschten Skills, eine Seite je Skill (Taste K) | `skill_book.aiml` + `page_index.aiml` | `test/unit/test_skill_book.aiml`, `test/ui/test_game_ui.aiml` |
| Questbuch: eine Quest pro Seite, Verzeichnis links, scrollbare Seite rechts | `quest_log.aiml` + `page_index.aiml` | `test/unit/test_quest_pages.aiml`, `test/ui/test_game_ui.aiml` |
| Dialog mit Namensschild, Schreibmaschine, Antworten | `dialog_box.aiml` | `test/ui/test_game_ui.aiml` |
| Karte (5x5 um die aktuelle Zone, Nebel = noch nicht erzeugt) | `zone_map.aiml` + `map_grid.aiml` | `test/unit/test_map_grid.aiml`, `test/ui/test_game_ui.aiml` |
| Kampfanzeige (Echtzeit): aufsteigende Trefferanzeigen, Enemy-Plakette | `combat_display.aiml` + `src/shared/combat/combat_state.aiml` | `test/unit/test_combat_state.aiml`, `test/ui/test_game_ui.aiml` |
| Steuerpad unten links (Daumen-Joystick zum Laufen) | `control_pad.aiml` | `test/unit/test_control_pad.aiml`, `test/ui/test_world_walk.aiml` |
| Alles zusammen | `game_ui.aiml`, Demo: `src/client/client_main.aiml` | `run_tests.sh` (Rauchtest) |

Steuerung (Nikolai, 13.12.2026): links unten das Steuerpad, rechts unten als
Gegenpol das Aktionsfeld (3x3; unten rechts der Angriff, links daneben der
Trank, der Rest fuer Skills), dazwischen am unteren Rand die Fensterleiste.
Passt die Leiste nicht zwischen Pad und Feld (schmale Bildschirme), steht sie
mittig ueber dem Feld.  Tap/Klicken ueberall; Tasten B (Beutel), C (Held),
M (Karte), J (Quests), K (Skill-Buch), Esc (Menü), 1-9 (Aktionsfeld), Leertaste (Angriff).  Laufen: WASD/Pfeile, auf dem Handy das Steuerpad unten
links (aufsetzen und ziehen, Richtung frei, Totzone in der Mitte; der Daumen
darf aus dem Pad hinauswandern).  Tippen auf die Karte setzt weiterhin ein
Laufziel.  Die Engine kennt nur einen Finger (spec/44_0 §2.2): ein zweiter
Finger bricht den Druck ab, Pad und Knopf gehen also nacheinander, nicht
gleichzeitig.  Das Kampfsystem ist Echtzeit-Action; die Kampfformel
selbst steht in `doc/spec/character_system.md` (Entwurf, eigener Thread).

## Tests

`./run_tests.sh` startet die UI-Tests unter `xvfb-run`, wenn kein Display da
ist.  Sie klicken per `input.post_*` ueber `@ui_test` (aiml spec/44_9) und
pruefen mit dem Hit-Trace, dass der Klick wirklich das Widget getroffen hat.
Bildschirmfotos: `logs/ui/` (Querformat `landscape_*`, Hochformat `up_*`).

Bilder vom Stand dieses Dokuments (aus den Tests): `doc/charts/ui/`
(`landscape_*` 1280x720, `up_*` 720x1280).
