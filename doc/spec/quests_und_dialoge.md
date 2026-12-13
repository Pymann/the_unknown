# Quests, NPC-Profile und Dialoge (Stand 13.12.2026)

Ausfuehrlicher Vorschlag mit Begruendung: Claude-Dokument "Quests, NPCs und
Dialoge mit der Claude API: Architekturvorschlag" (im Projekt verlinkt).  Hier
steht, was davon im Code gilt.

## Grundsaetze

- Das Modell liefert Daten (`Quest`, `NpcProfil`, `DialogZug`), nie Code, und
  waehlt Arten, Ziele, Aktionen nur aus `story:` in `data/welt/weltbibel.yaml`.
- Alles laeuft durch den `StoryValidator`, im Client und noch einmal auf dem Server.
- Ohne Schluessel ist alles spielbar: jede KI-Stelle hat eine Vorlage (Schritt 2).

## Weltkonsistenz

Die `FaktenBasis` haelt `WeltFakt`e, eindeutig je (art, subjekt).  Jeder
generierte Text bringt seine Aussagen als `Behauptung`en mit.  Der Validator meldet:

- einen anderen Wert als der Fakt (Herberge ist keine Schmiede, Maren bleibt Bierbrauerin),
- eine Art, die ein Text nicht neu einfuehren darf (Krieg, Wetter, Herrscher: nur Ereignisse),
- zwei verschiedene Werte im selben Text (Hoehle im Norden und im Sueden).

Bestaendigkeit je Art (`fest`, `langsam`, `fluechtig`) steht in der Weltbibel.
Geruechte (`geruecht: true`) und Arten in `NpcProfil.luegt_ueber` sind gewollte
Unwahrheiten und werden nicht als Widerspruch gewertet; Geruechte werden nie Fakt.

## Offene Inhalte

Ein Quest-Schritt darf auf einen `InhaltsBedarf` derselben Quest zeigen: etwas,
das es noch nicht gibt.  Der Steckbrief (feste Behauptungen) und die Lage
(`<richtung>:<nah|weit>` von `bezug_zone`) sind verbindlich.  Platzieren
(neue Zone, sonst Notfall durch den Welt-Takt) kommt mit dem Server-Schritt.

## Code

| Datei | Inhalt |
| --- | --- |
| `src/shared/story/quest.aiml` | `QuestSchritt`, `Belohnung`, `Quest` |
| `src/shared/story/welt_fakt.aiml` | `WeltFakt`, `Behauptung`, `InhaltsBedarf` |
| `src/shared/story/dialog.aiml` | `DialogAntwort`, `DialogAktion`, `DialogZug` |
| `src/shared/story/npc_profil.aiml` | `NpcProfil`, `QuestStand` |
| `src/shared/story/story_kataloge.aiml` | Kataloge und Grenzen aus der Weltbibel |
| `src/shared/story/fakten_basis.aiml` | Fakten, Widerspruchspruefung |
| `src/shared/story/story_validator.aiml` | Quest, Profil, Dialog, Bedarfe |
| `src/shared/story/story_runtime.aiml` | classgroup `StoryRuntime` (Kataloge, Fakten, Validator; fuer den Server) |
| `src/shared/story/vorlagen_satz.aiml`, `vorlagen.aiml` | Dialogbaeume und Quests je Rolle aus `data/welt/vorlagen.json` |
| `src/client/story/quest_buch.aiml` | QuestBuch: Quests, Fortschritt ueber Ereignisse, Speichern (`tu_quests`) |
| `src/client/story/gespraech.aiml` | Gespraech durch einen Dialogbaum, jeder Zug durch den Validator |
| `src/client/story/spiel_story.aiml` | classgroup `SpielStory` fuer den Client |

## Ereignisse aus dem Spiel

`SpielUi` meldet dem QuestBuch: Ort betreten und Zone betreten (`gehe_zu`), NPC
angesprochen (`sprich_mit`), Gegner besiegt (`besiege`, Name in Kleinbuchstaben).
Reden spricht den NPC des Raums an, draussen einen der Zone.  Belohnungen:
Gegenstaende in den Beutel; Gold wird nur gemeldet, bis der Spielstand Gold kennt.

Vorlagen fuer den Wirt (Maren): "Das Fass hinter der Theke" (Herberge betreten,
mit Maren reden) und "Der Geist am Brunnen" (Nebelgeist besiegen, mit Maren
reden).  Alle anderen Rollen bekommen die allgemeine Vorlage `*`.

Einschraenkung: `SpielStory` wiederholt die drei Instanzen der `StoryRuntime`,
weil aiml v2.0.0.16 eine classgroup aus einer anderen Datei nicht als Subgroup
findet ("unknown group").

## Schritte

1. [x] Models, Kataloge, Faktenbasis, StoryValidator (`test/unit/test_story_validator.aiml`)
2. [ ] Vorlagen (`data/welt/vorlagen.json`), QuestBuch, DialogBox an Vorlagen
3. [ ] Claude-Client (vorher: blockiert `http.fetch` im Browser das Spiel?)
4. [ ] KiDienst: Auftragsarten, Reparaturrunde, Cache, Fallback
5. [ ] Server: `story_holen`, `story_einreichen`, Fakten, Wetter-Takt, Bedarfe platzieren
6. [ ] Weltzustand aus `story_und_quests.md`
