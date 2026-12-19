# Character- und Kampfsystem (Entwurf, 11.12.2026)

Uebernommen aus DataCreatures.  Quellen dort: `sources/shared/hit_roll.aiml`,
`doc/architecture/attribute_wirkungen_2026-11-13.md`,
`doc/architecture/combat_chance_transformer_2026-11-15.md`,
`sources/shared/character_attributes.aiml`.

## Grundidee

Es gibt keine Schadenszahlen.  Ein Schlag hat vier moegliche Ausgaenge, und ein
Enemy hat drei Vorraete, die Treffer aufbrauchen.

| Ausgang | Wirkung |
| --- | --- |
| kein Treffer | nichts |
| Streifer (schwach) | verbraucht einen Streifer-Vorrat |
| normal | verbraucht einen normalen Vorrat |
| kritisch (stark) | verbraucht einen kritischen Vorrat |

Ist der normale oder der kritische Vorrat leer, ist der Enemy besiegt.  Ist der
Streifer-Vorrat leer, flieht er, ohne Reward.

## Zwei Zahlen je Paarung

Fuer jede Paarung Angreifer gegen Verteidiger gibt es zwei Zahlen in [0, 1]:

- **Chance** `p`: wie gut der Angriff durch die Deckung kommt
- **Wucht** `w`: was ein Treffer anrichtet, wenn er durchkommt

Daraus folgen die Anteile (DataCreatures `hit_roll.aiml`):

```
kritisch = p · (0,05 + 0,45·w²)
streifer = p · (1 − p) · (1 − 0,5·w)
normal   = p − kritisch − streifer      (nie unter 0)
fehl     = 1 − p
```

Gewuerfelt wird in der Reihenfolge fehl, kritisch, streifer, normal.

## Attribute und Stufe

Attribute wirken als **Faktor im Verhaeltnis zum Enemy**, nie absolut:

```
d      = (eigen − gegner) / (eigen + gegner)      ∈ (−1, +1)
faktor = 2^d                                      ∈ (0,5 ; 2,0)
```

- **Staerke** gegen Staerke des Gegners: Faktor auf die Chance `p`
- **Geschick** gegen Geschick: Faktor auf die Fehlschlagsrate `1 − p`
- **Ausdauer**: Groesse der eigenen Vorraete (`HeroSupplies`, Weltbibel `combat.hero_supplies`: je Vorrat Grundwert + Ausdauer / je; die Stufe fuellt nur auf, Nikolai 17.12.2026)

Gleiche Werte ergeben genau 1,0.  Die Stufe wirkt auf dieselbe Weise ueber
einen Stufenfaktor (eigene Stufe gegen Stufe des Gegners), damit ein
Stufenunterschied spuerbar, aber nie absolut ist.

Fuer den Anfang reichen drei Attribute (Staerke, Geschick, Ausdauer) plus
Stufe.  Die uebrigen 14 aus DataCreatures kommen dazu, wenn es Spielsysteme
gibt, die sie lesen.

## Woher Chance und Wucht kommen

**Stufe 1 (jetzt): Formel.**  `p` und `w` kommen aus einer festen Grundformel
ueber Ausruestungs-Marken (Tags) beider Seiten, danach wirken Attribut- und
Stufenfaktor.  Eine Formel ist deterministisch, sofort testbar und vor allem
**balancierbar**: jede Zahl laesst sich erklaeren und gezielt aendern.

**Stufe 2 (spaeter): Transformer.**  Wie in DataCreatures ein Encoder mit
Regressionskopf ueber die Marken von Angreifer und Enemy, deterministisch,
ohne Seed.  Er wird **auf die Formel und echte Kampfprotokolle** trainiert und
ersetzt die Formel erst, wenn er sie auf einer zurueckgehaltenen Menge mindestens
erreicht.  Ohne geladene Gewichte gilt die Formel.  Attribut- und Stufenfaktor
bleiben ausserhalb des Modells, damit Balance-Aenderungen kein Neutraining
brauchen.

Begruendung: In DataCreatures war die Balance schwer, weil die Chance direkt aus
dem Modell kam und Formfehler des Modells (kurze Marken-Beutel, fehlende
Ausruestungsteile) als Balance-Probleme auftraten.  Mit der Formel als
Referenz ist jede Abweichung des Modells messbar.

## Echtzeit-Kampf (Action-RPG)

Gekaempft wird in Echtzeit direkt auf der Karte, ohne eigenen Kampfbildschirm,
im Stil klassischer 2D-Action-RPGs (Vorbild laut Vorgabe: Secret of Mana).
Spieler bewegen sich frei, Enemy laufen auf der Karte, mehrere Spieler koennen
denselben Enemy gemeinsam angreifen.

- **Ein Schlag = ein Wurf.**  Trifft die Schlagzone eines Angriffs den Enemy,
  wird genau einmal gewuerfelt (fehl, Streifer, normal, kritisch) und der
  passende Vorrat verbraucht.
- **Aufladen.**  Nach jedem Schlag laedt eine Leiste in kurzer Zeit wieder auf.
  Wer vor dem vollen Aufladen erneut zuschlaegt, schlaegt mit verminderter
  Chance `p`; wer einen Schlag laenger auflaedt, erhoeht die Wucht `w`.  So
  entsteht der Rhythmus ohne Schadenszahlen.
- **Enemy** greifen nach demselben Wurf an; die Vorraete des Spielers stammen
  aus seiner Ausdauer.
- **Keine Pause.**  Die Welt laeuft immer weiter, auch waehrend ein Spieler
  einen Zauber oder Item auswaehlt.  Die Auswahl ist ein Overlay ueber dem
  laufenden Spiel; wer waehlt, bleibt angreifbar.  Damit das geht, liegen
  Zauber und Gegenstaende auf Schnelltasten (z. B. vier Plaetze), und das
  Auswahlmenue dient nur zum Belegen dieser Plaetze.  Ein Zauber hat eine
  Wirkzeit, in der er unterbrochen werden kann.

### Enemy kommen von der KI

Enemy werden wie Zonen von der KI erzeugt: Art, Name, Beschreibung, Marken
(Tags), Attribute, Stufe, Groesse der drei Vorraete und ein Verhaltensmuster.
Sie sind Teil des `WorldFragment` einer Zone (neues Feld am Ende, z. B.
`enemy: list<Enemy>`) und laufen durch denselben Validator:

- **Verhalten** waehlt die KI aus einem festen Katalog der Weltbibel
  (z. B. `wanders`, `guarded_place`, `flees_at_weakness`, `attacks_off_distance_on`),
  mit wenigen Zahlen wie Reichweite und Tempo.  Die KI schreibt kein Verhalten
  als Code.
- **Werte** muessen in Grenzen je Zonenstufe liegen, damit eine generierte Zone
  nicht unbesiegbar oder leer wird.  Die Grenzen stehen in der Weltbibel.
- **Aussehen**: zuerst ein Sprite aus dem festen Satz je Art; spaeter ein
  generiertes Bild (Schritt Assets).

Zur Laufzeit steuert der Server die erzeugten Enemy nach ihrem
Verhaltensmuster.  Die KI ist beim Kampf nicht beteiligt; sie liefert nur die
Beschreibung, aus der der Server sie spielt.

### Wer rechnet was

| Teil | Wo | Warum |
| --- | --- | --- |
| Bewegung, Animation, Schlagzonen | Client | Echtzeit braucht sofortige Rueckmeldung |
| Kontakt melden (Enemy, Ladezustand) | Client → Server | per RPC, je Schlag einmal |
| Wurf und Vorraete der Enemy | Server | mehrere Spieler treffen denselben Enemy; der Ausgang darf nicht vom Client kommen |
| Enemy-KI und -Position | Server | gemeinsame Welt, per `mirror` an alle Clients in der Zone |
| Plausibilitaet (Abstand, Ladezeit, Schlagrate) | Server | verwirft unmoegliche Kontakte |

Der Client zeigt den Schlag sofort und den Ausgang, sobald die Antwort kommt
(bei lokalem Netz wenige Millisekunden).  Das weicht von DataCreatures ab, wo
der Client den Kampf allein rechnet und der Server nur das Ergebnis prueft:
dort kaempft jeder fuer sich, hier teilen sich Spieler die Enemy.

### Umsetzung im Client (Dezember 2026)

Solange es keinen Kampf-Server gibt, rechnet der Client allein; die Teile, die
spaeter auf den Server wandern, liegen schon in `src/shared/combat/`.

| Teil | Datei |
| --- | --- |
| Enemy als Daten (`Enemy`, Feld `enemy` am Ende von `WorldFragment`) | `src/shared/combat/enemy.aiml` |
| Katalog und Grenzen aus der Weltbibel (`combat:`), `EnemyValidator` | `src/shared/combat/enemy_catalog.aiml` |
| Kampfformel Stufe 1 (`HitRoll`) | `src/shared/combat/hit_roll.aiml` |
| Enemy auf der Karte, Verhalten, Schlag, Held-Werte | `src/client/world/combat_field.aiml` |

- **Woher Enemy kommen.**  Neue Zonen (`ZoneGenerator`) bekommen ein bis drei
  Enemy aus dem Katalog auf Gras abseits der Raender.  Nimmt der Spieler eine
  Quest mit Schritt `defeat` an, stellt das Spiel die verlangten Enemy
  draussen in die Zone (`quest_id` gesetzt, hoechstens drei je Schritt).  Jeder
  so erzeugte Enemy geht durch den `EnemyValidator`.
- **Verhalten** (Katalog `combat.behavior`): `wanders` streift um seinen Platz
  und verfolgt bis 400 px weit; `guarded` bleibt stehen und verfolgt nur
  128 px vom Platz; `flees_at_weakness` flieht beim letzten Treffer- oder
  Kritisch-Vorrat.  Sicht 150 px; in 36 px schlaegt der Enemy alle 2 s.
- **Schlag des Helden** (Taste 1, Leertaste, Schwert-Knopf): trifft den
  naechsten Enemy in 52 px, bevorzugt in Blickrichtung.  Die Ladung (0..100)
  multipliziert `p` mit `0,4 + 0,6 * Charge/100`; volle Ladung gibt +0,15 Wucht.
  Grundwerte: `p = 0,6`, `w = 0,4`.
- **Besiegt / geflohen:** Der Enemy verschwindet aus Karte und Fragment (der
  SaveState bringt ihn nicht zurueck).  Besiegt gibt 10 Erfahrung je Stufe
  des Gegners, zaehlt fuer Quests (`defeat` mit der Art) und laesst mit
  25 % + 5 % je Stufe einen Heiltrank zurueck.
- **Stufe:** Erfahrung ueber `experience_next` hebt die Stufe; danach sind
  die Vorraete voll, Attribute und Vorratsgroessen bleiben (die Vorraete
  haengen an der Ausdauer, Nikolai 17.12.2026); die naechste Schwelle ist das
  1,5-fache.
- **Held getroffen:** Streifer verbraucht Streifer (ist keiner mehr da, zaehlt
  er als normaler Treffer); leerer Treffer- oder Kritisch-Vorrat macht
  ohnmaechtig: Vorraete voll, der Held steht nahe der Kartenmitte, die Enemy
  gehen nach Hause und lassen ihn 8 s in Ruhe.
- **Erholung:** nach 4 s ohne Treffer alle 1,5 s ein Vorrat (Treffer, dann
  Kritisch, dann Streifer).  Taste 2 trinkt einen Heiltrank aus dem Beutel und
  fuellt alle Vorraete.
- **SaveState:** Die Werte stehen im `SaveState` (`stat_da`, `stats`).

### Ausruestung und Gegnerstufe (Dezember 2026)

Nikolai (16.12.2026): Der Spieler soll sehen, was ihm Ausruestung bringt und
wie stark ein Gegner ist, und in der offenen Welt sollen Gegner zu seiner Stufe
passen.

- **Ausruestung** (`GearRules`, Weltbibel `gear`): jedes angelegte Item bringt
  `[staerke, geschick, schutz]`.  Staerke und Geschick kommen im Kampf auf die
  Seite des Helden (`HeroCombat.side`), Schutz zieht Prozentpunkte von der
  Trefferchance der Gegner ab (`CombatField.gear_ward`, Summe hoechstens
  `ward_max`).  Werte je item_id, sonst je Platz.  Im Beutel zeigt die Info den
  Vergleich mit dem Getragenen (gruen besser, rot schlechter), beim Haendler
  steht er hinter dem Preis.
- **Beutel** (Nikolai, 19.12.2026): 48 Plaetze auf drei Seiten zu 16, im
  Beutel- und im Handelsfenster mit Pfeilen zu blaettern.  Heiltraenke,
  Materialien (`mat_`) und Erzeugnisse der Werkbank (`craft_`) stapeln sich auf
  einem Platz (`Item.count`, die Zahl steht unten rechts im Fach); anlegbare
  Dinge und Lehr-Items nie.  Trinken und Verkaufen nehmen ein Stueck.  Nach
  einem Verkauf ist beim Haendler das naechstgelegene Fach gewaehlt (derselbe
  Platz, sonst das letzte), so laesst sich mehrmals hintereinander verkaufen.
- **Gegnerstufe**: das Schild ueber dem naechsten Gegner zeigt `LV n`, rot ab
  drei Stufen ueber dem Helden, orange darueber, hell gleich, gruen darunter.
- **Mitwachsen** (`EnemyScaling`, Weltbibel `combat.scaling`): beim Aufstellen
  auf der Karte steht jeder Gegner auf Heldenstufe +-`spread` (fest je
  enemy_id), Bosse `boss_above` darueber.  Die Stufe aendert nur die
  Wahrscheinlichkeiten (Stufenfaktor, dazu Attribute je `attribute_every`
  Stufen); die Vorraete und damit die Treffer bis zum Sieg bleiben wie
  gespeichert (Nikolai, 17.12.2026); sie schwanken je Gegner um
  +-`supply_spread`.  Haelt ein Gegner mehr als einen kritischen Treffer aus
  und ist nur noch einer uebrig, besiegt ihn jeder weitere Treffer
  (`CombatSupplies.apply`).  Gespeichert bleibt die Vorlage, der
  Validator prueft sie unveraendert.

## Character ohne Login

Der Character wird beim Spielstart angelegt (RPC `join`: Name, Rasse).
Eine Klasse gibt es nicht; sie kann spaeter aus dem Verhalten entstehen.

Damit derselbe Character nach einem Neuladen wieder erkannt wird, bekommt der
Client beim Beitritt ein **Character-Geheimnis** (zufaellig, 256 Bit), das er
lokal speichert (localStorage).  Ein spaeterer Login bindet Character-Geheimnisse
an ein Konto; der Login-Code wird aus DataCreatures/The9Rooms uebernommen.

## Offen

- Startwerte der drei Attribute je Rasse und wie sie steigen (Erfahrung pro
  Kampf? pro Entdeckung?)
- Grundformel fuer `p` und `w` aus Marken: Tabelle Marke gegen Marke oder
  Gewichte je Markengruppe
- Ladezeit und Wirkung des Aufladens auf `p` und `w` (Zahlen)
- Waffenarten mit eigener Reichweite und Schlagzone?
- Magie und Faehigkeiten im Echtzeitkampf: Wirkzeiten, Unterbrechung, Anzahl der Schnelltasten
