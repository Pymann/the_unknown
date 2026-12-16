# Gilden, Dorfverteidigung, Jagd- und Sammelquests

Stand 16.12.2026.  Wunsch von Nikolai: Gildenkaempfe (ruhig computergesteuert),
Monster fuer Quests erlegen, Sachen sammeln, ein Dorf gegen Monsterwellen
verteidigen, mit der Wache mit dem Speer an der Seite.

Alles hier sind **Daten aus der Weltbibel** (`data/world/world_bible.yaml`,
Abschnitte `guilds:`, `defense:`, `combat.drops`) und Code; das Sprachmodell
erzeugt dafuer nichts.  Quests, die der Client erzeugt (Verteidigung), laufen
wie jede andere Quest durch `StoryValidator.quest_check`.

## 1. Gilden (Server)

`GuildKeeper` (`src/server/guild/guild_keeper.aiml`) haelt den Zustand
`GuildWorld` (`src/shared/guild/guild.aiml`) und speichert ihn im DataStore
(Sammlung `guilds`, Schluessel `world`).

- Drei Gilden aus der Weltbibel: Ashen Spears (rot), Mist Wardens (blau),
  Black Hoods (grau).  Jede hat eine Staerke (`power_start` 50, 10..100).
- Gebiete sind alle bekannten Zonen ausser denen mit Tag `safe` (Startort).
- Alle `tick_s` (150 s) ein Schritt: die schwaechste Gilde nimmt freies Land;
  sonst greift eine Gilde (nach Staerke gewichtet) ein fremdes Gebiet an,
  bevorzugt eines, in dem gerade ein Spieler ist (`watched`).
- Ein Kampf dauert `battle_s` (120 s).  Meldet kein Client ein Ergebnis,
  entscheidet der Server: Staerke + Glueck, der Verteidiger hat +10.
- Sieg +8, Niederlage -5 Staerke.  Nachrichten (hoechstens 12) erzaehlen,
  wer was nahm oder hielt, mit "A wanderer fought at their side.", wenn ein
  Spieler geholfen hat.
- API (`GameApi`): `guilds_get`, `guild_join`, `guild_battle`
  (`src/shared/api/guild_api.aiml`).  Der Server prueft bei `guild_battle`,
  dass in der Zone wirklich ein Kampf laeuft und der Sieger eine der beiden
  Seiten ist.  Nach einem Neustart klemmt er Zeiten, die weit in der Zukunft
  liegen.

## 2. Gildenkampf im Spiel (Client)

`WorldEvents` (`src/client/world/world_events.aiml`) fragt alle 6 s den Server.
Ist die Zone, in der der Held steht, umkaempft, beginnt `GuildSkirmish`:

- je `side_size` (3) Kaempfer pro Seite; Verteidiger um die Kartenmitte,
  Angreifer vom Kartenrand, sie marschieren zur Mitte.
- Mitglied einer der beiden Gilden: die eigene Seite kaempft als Verbuendete
  (`AllyFighters`), die andere ist feindlich.  Sonst stehen die Verteidiger
  auf der Seite des Helden, die Angreifer lassen ihn in Ruhe (`peaceful`),
  bis er einen von ihnen schlaegt (`CombatField.provoke`).
- Ende: alle Feinde fallen oder alle Verbuendeten liegen.  Der Client meldet
  den Sieger; hat der Held mitgekaempft und seine Seite gewinnt, gibt es
  `reward_gold` (40).  Wer die Karte verlaesst, bricht den Kampf ab.
- Menue -> "Guilds": Gildenfenster mit Staerke, Gebieten, Beitritt/Austritt
  und den Nachrichten.  NPCs erzaehlen die neueste Nachricht als Geruecht.

## 3. Dorfverteidigung

`VillageDefense` (`src/client/world/village_defense.aiml`), nur draussen in
Zonen mit einer Wache (Rolle `guard`, im Startort Brann am Brunnen).

- Erst nach `first_after_s`, dann alle `every_s`: Brann ruft zu den Waffen;
  dazu entsteht die Quest "Defend <Ort>" (Schritt `defend`).
- Drei Wellen (`defense.waves`): Woelfe; Skelette und Woelfe; ein Knochenfuerst
  mit Skeletten.  Sie kommen von einem Kartenrand und ziehen zum Brunnen.
  Brann kaempft mit (als Verbuendeter, mit dem Speer).
- Wer den Dorfplatz erreicht, schadet dem Dorf (`damage_per_s`); faellt es
  auf 0, ist die Verteidigung verloren.  Sonst: Quest erfuellt,
  `reward_gold` 60.

## 4. Wege um Waende (MarchRoute)

Marschierende Gegner und Verbuendete gehen nicht mehr geradeaus, sondern
folgen einer Breitensuche vom Ziel ueber freie Kacheln
(`src/client/world/march_route.aiml`); Tueren zaehlen als Wand.  Neu gebaut
wird nur, wenn das Ziel die Kachel wechselt.

## 5. Jagd- und Sammelquests, Beute

- `combat.drops`: Wolf -> Wolfsfell, Skelett/Knochenfuerst -> Knochen,
  Riesenspinne -> Spinnenseide, Wegelagerer -> gestohlene Muenze.
- Ein Sammelschritt, dessen Ding ein Gegner traegt, legt keine Gegenstaende
  ins Gras, sondern bringt diese Gegner in die Zone; jeder Sieg ueber einen
  davon zaehlt fuer den Schritt ("You take Wolf pelt.").
- Brann vergibt (Vorlagen in `data/world/templates.json`): Woelfe erlegen,
  Wolfsfelle bringen (Lederwams), Knochen sammeln.

## Tests

`test/unit/test_guild_keeper.aiml`, `test/unit/test_world_events.aiml`,
`test/unit/test_march_route.aiml`, `test/ui/test_world_events.aiml`
(Bildschirmfotos `logs/ui/events_*.png`).
