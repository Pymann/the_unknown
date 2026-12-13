# Charakter- und Kampfsystem (Entwurf, 11.12.2026)

Uebernommen aus DataCreatures.  Quellen dort: `sources/shared/treffer_wurf.aiml`,
`doc/architecture/attribut_wirkungen_2026-11-13.md`,
`doc/architecture/kampf_chance_transformer_2026-11-15.md`,
`sources/shared/character_attributes.aiml`.

## Grundidee

Es gibt keine Schadenszahlen.  Ein Schlag hat vier moegliche Ausgaenge, und ein
Gegner hat drei Vorraete, die Treffer aufbrauchen.

| Ausgang | Wirkung |
| --- | --- |
| kein Treffer | nichts |
| Streifer (schwach) | verbraucht einen Streifer-Vorrat |
| normal | verbraucht einen normalen Vorrat |
| kritisch (stark) | verbraucht einen kritischen Vorrat |

Ist der normale oder der kritische Vorrat leer, ist der Gegner besiegt.  Ist der
Streifer-Vorrat leer, flieht er, ohne Belohnung.

## Zwei Zahlen je Paarung

Fuer jede Paarung Angreifer gegen Verteidiger gibt es zwei Zahlen in [0, 1]:

- **Chance** `p`: wie gut der Angriff durch die Deckung kommt
- **Wucht** `w`: was ein Treffer anrichtet, wenn er durchkommt

Daraus folgen die Anteile (DataCreatures `treffer_wurf.aiml`):

```
kritisch = p · (0,05 + 0,45·w²)
streifer = p · (1 − p) · (1 − 0,5·w)
normal   = p − kritisch − streifer      (nie unter 0)
fehl     = 1 − p
```

Gewuerfelt wird in der Reihenfolge fehl, kritisch, streifer, normal.

## Attribute und Stufe

Attribute wirken als **Faktor im Verhaeltnis zum Gegner**, nie absolut:

```
d      = (eigen − gegner) / (eigen + gegner)      ∈ (−1, +1)
faktor = 2^d                                      ∈ (0,5 ; 2,0)
```

- **Staerke** gegen Staerke des Gegners: Faktor auf die Chance `p`
- **Geschick** gegen Geschick: Faktor auf die Fehlschlagsrate `1 − p`
- **Ausdauer**: Groesse der eigenen Vorraete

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
Regressionskopf ueber die Marken von Angreifer und Gegner, deterministisch,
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
Spieler bewegen sich frei, Gegner laufen auf der Karte, mehrere Spieler koennen
denselben Gegner gemeinsam angreifen.

- **Ein Schlag = ein Wurf.**  Trifft die Schlagzone eines Angriffs den Gegner,
  wird genau einmal gewuerfelt (fehl, Streifer, normal, kritisch) und der
  passende Vorrat verbraucht.
- **Aufladen.**  Nach jedem Schlag laedt eine Leiste in kurzer Zeit wieder auf.
  Wer vor dem vollen Aufladen erneut zuschlaegt, schlaegt mit verminderter
  Chance `p`; wer einen Schlag laenger auflaedt, erhoeht die Wucht `w`.  So
  entsteht der Rhythmus ohne Schadenszahlen.
- **Gegner** greifen nach demselben Wurf an; die Vorraete des Spielers stammen
  aus seiner Ausdauer.
- **Keine Pause.**  Die Welt laeuft immer weiter, auch waehrend ein Spieler
  einen Zauber oder Gegenstand auswaehlt.  Die Auswahl ist ein Overlay ueber dem
  laufenden Spiel; wer waehlt, bleibt angreifbar.  Damit das geht, liegen
  Zauber und Gegenstaende auf Schnelltasten (z. B. vier Plaetze), und das
  Auswahlmenue dient nur zum Belegen dieser Plaetze.  Ein Zauber hat eine
  Wirkzeit, in der er unterbrochen werden kann.

### Gegner kommen von der KI

Gegner werden wie Zonen von der KI erzeugt: Art, Name, Beschreibung, Marken
(Tags), Attribute, Stufe, Groesse der drei Vorraete und ein Verhaltensmuster.
Sie sind Teil des `WeltFragment` einer Zone (neues Feld am Ende, z. B.
`gegner: list<Gegner>`) und laufen durch denselben Validator:

- **Verhalten** waehlt die KI aus einem festen Katalog der Weltbibel
  (z. B. `wandert`, `bewacht_ort`, `flieht_bei_schwaeche`, `greift_aus_entfernung_an`),
  mit wenigen Zahlen wie Reichweite und Tempo.  Die KI schreibt kein Verhalten
  als Code.
- **Werte** muessen in Grenzen je Zonenstufe liegen, damit eine generierte Zone
  nicht unbesiegbar oder leer wird.  Die Grenzen stehen in der Weltbibel.
- **Aussehen**: zuerst ein Sprite aus dem festen Satz je Art; spaeter ein
  generiertes Bild (Schritt Assets).

Zur Laufzeit steuert der Server die erzeugten Gegner nach ihrem
Verhaltensmuster.  Die KI ist beim Kampf nicht beteiligt; sie liefert nur die
Beschreibung, aus der der Server sie spielt.

### Wer rechnet was

| Teil | Wo | Warum |
| --- | --- | --- |
| Bewegung, Animation, Schlagzonen | Client | Echtzeit braucht sofortige Rueckmeldung |
| Kontakt melden (Gegner, Ladezustand) | Client → Server | per RPC, je Schlag einmal |
| Wurf und Vorraete der Gegner | Server | mehrere Spieler treffen denselben Gegner; der Ausgang darf nicht vom Client kommen |
| Gegner-KI und -Position | Server | gemeinsame Welt, per `mirror` an alle Clients in der Zone |
| Plausibilitaet (Abstand, Ladezeit, Schlagrate) | Server | verwirft unmoegliche Kontakte |

Der Client zeigt den Schlag sofort und den Ausgang, sobald die Antwort kommt
(bei lokalem Netz wenige Millisekunden).  Das weicht von DataCreatures ab, wo
der Client den Kampf allein rechnet und der Server nur das Ergebnis prueft:
dort kaempft jeder fuer sich, hier teilen sich Spieler die Gegner.

### Umsetzung im Client (Dezember 2026)

Solange es keinen Kampf-Server gibt, rechnet der Client allein; die Teile, die
spaeter auf den Server wandern, liegen schon in `src/shared/kampf/`.

| Teil | Datei |
| --- | --- |
| Gegner als Daten (`Gegner`, Feld `gegner` am Ende von `WeltFragment`) | `src/shared/kampf/gegner.aiml` |
| Katalog und Grenzen aus der Weltbibel (`kampf:`), `GegnerValidator` | `src/shared/kampf/gegner_katalog.aiml` |
| Kampfformel Stufe 1 (`TrefferWurf`) | `src/shared/kampf/treffer_wurf.aiml` |
| Gegner auf der Karte, Verhalten, Schlag, Held-Werte | `src/client/welt/kampf_feld.aiml` |

- **Woher Gegner kommen.**  Neue Zonen (`ZonenErzeuger`) bekommen ein bis drei
  Gegner aus dem Katalog auf Gras abseits der Raender.  Nimmt der Spieler eine
  Quest mit Schritt `besiege` an, stellt das Spiel die verlangten Gegner
  draussen in die Zone (`quest_id` gesetzt, hoechstens drei je Schritt).  Jeder
  so erzeugte Gegner geht durch den `GegnerValidator`.
- **Verhalten** (Katalog `kampf.verhalten`): `wandert` streift um seinen Platz
  und verfolgt bis 400 px weit; `bewacht` bleibt stehen und verfolgt nur
  128 px vom Platz; `flieht_bei_schwaeche` flieht beim letzten Treffer- oder
  Kritisch-Vorrat.  Sicht 150 px; in 36 px schlaegt der Gegner alle 2 s.
- **Schlag des Helden** (Taste 1, Leertaste, Schwert-Knopf): trifft den
  naechsten Gegner in 52 px, bevorzugt in Blickrichtung.  Die Ladung (0..100)
  multipliziert `p` mit `0,4 + 0,6 * Ladung/100`; volle Ladung gibt +0,15 Wucht.
  Grundwerte: `p = 0,6`, `w = 0,4`.
- **Besiegt / geflohen:** Der Gegner verschwindet aus Karte und Fragment (der
  Spielstand bringt ihn nicht zurueck).  Besiegt gibt 10 Erfahrung je Stufe
  des Gegners, zaehlt fuer Quests (`besiege` mit der Art) und laesst mit
  25 % + 5 % je Stufe einen Heiltrank zurueck.
- **Stufe:** Erfahrung ueber `erfahrung_naechste` hebt die Stufe; je Stufe +1
  auf Staerke, Geschick, Ausdauer und jeden Vorrat, danach sind die Vorraete
  voll; die naechste Schwelle ist das 1,5-fache.
- **Held getroffen:** Streifer verbraucht Streifer (ist keiner mehr da, zaehlt
  er als normaler Treffer); leerer Treffer- oder Kritisch-Vorrat macht
  ohnmaechtig: Vorraete voll, der Held steht nahe der Kartenmitte, die Gegner
  gehen nach Hause und lassen ihn 8 s in Ruhe.
- **Erholung:** nach 4 s ohne Treffer alle 1,5 s ein Vorrat (Treffer, dann
  Kritisch, dann Streifer).  Taste 2 trinkt einen Heiltrank aus dem Beutel und
  fuellt alle Vorraete.
- **Spielstand:** Die Werte stehen im `Spielstand` (`werte_da`, `werte`).

## Charakter ohne Login

Der Charakter wird beim Spielstart angelegt (RPC `beitreten`: Name, Rasse).
Eine Klasse gibt es nicht; sie kann spaeter aus dem Verhalten entstehen.

Damit derselbe Charakter nach einem Neuladen wieder erkannt wird, bekommt der
Client beim Beitritt ein **Charakter-Geheimnis** (zufaellig, 256 Bit), das er
lokal speichert (localStorage).  Ein spaeterer Login bindet Charakter-Geheimnisse
an ein Konto; der Login-Code wird aus DataCreatures/The9Rooms uebernommen.

## Offen

- Startwerte der drei Attribute je Rasse und wie sie steigen (Erfahrung pro
  Kampf? pro Entdeckung?)
- Grundformel fuer `p` und `w` aus Marken: Tabelle Marke gegen Marke oder
  Gewichte je Markengruppe
- Ladezeit und Wirkung des Aufladens auf `p` und `w` (Zahlen)
- Waffenarten mit eigener Reichweite und Schlagzone?
- Magie und Faehigkeiten im Echtzeitkampf: Wirkzeiten, Unterbrechung, Anzahl der Schnelltasten
