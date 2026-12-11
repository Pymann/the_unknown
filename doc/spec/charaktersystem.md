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
- Wo der Kampf laeuft: in DataCreatures rechnet der Client den Echtzeitkampf
  und der Server prueft das Ergebnis.  Fuer the_unknown dieselbe Aufteilung?
