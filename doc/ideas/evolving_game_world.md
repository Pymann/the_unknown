# Action-RPG – Persistente und evolutionäre Spielwelt

## 1. Grundidee

Ein Action-RPG mit einer persistenten Spielwelt, in der nicht nur Spielercharaktere, sondern auch Monster und Items individuelle Identitäten, Entwicklungsmöglichkeiten und eine dauerhafte Geschichte besitzen.

Die Spielwelt entwickelt sich unabhängig von einzelnen Spielern weiter. Legendäre Monster, Artefakte und historische Ereignisse entstehen dynamisch durch die Interaktion verschiedener Spielsysteme.

## 2. Use Cases: Monster

| ID | Use Case | Beschreibung |
|---|---|---|
| M01 | Einzigartige Monster | Jedes registrierte Monster besitzt eine eindeutige ID und individuelle Eigenschaften. |
| M02 | Persistente Existenz | Monster existieren unabhängig von einzelnen Spielerbegegnungen und behalten ihren Zustand. |
| M03 | Monster-Leveling | Monster sammeln Erfahrung durch Kämpfe, Überleben und Siege. |
| M04 | Adaptive Evolution | Monster entwickeln abhängig von ihren Erfahrungen neue Fähigkeiten, Resistenzen und Mutationen mit entsprechenden Nachteilen. |
| M05 | Prozedurale Genetik | Ein genetischer Code bestimmt Aussehen, Eigenschaften und Entwicklungspotenzial. |
| M06 | Fortpflanzung | Monster erzeugen Nachkommen, die Eigenschaften ihrer Eltern erben und neue Mutationen entwickeln können. |
| M07 | Stammbäume | Abstammung und evolutionäre Entwicklung bleiben nachvollziehbar. |
| M08 | Permanenter Tod | Getötete Individuen kehren nicht zurück; ihre Geschichte bleibt erhalten. |
| M09 | Dynamische Bedrohungsstufen | Erfolgreiche Monster entwickeln sich organisch zu Nemesis-Gegnern, regionalen Schrecken oder Weltenfeinden. |
| M10 | Historische Monsterjagd | Spieler erforschen und bekämpfen außergewöhnlich mächtige, möglicherweise jahrelang unbesiegte Monster. |

### Beispielhafte Bedrohungsstufen

1. Kreatur
2. Jäger
3. Alpha
4. Nemesis
5. Schrecken
6. Katastrophe
7. Weltenfeind

Ein Weltenfeind kann durch seine individuelle Entwicklung nahezu unbezwingbar werden. Ein Sieg muss jedoch theoretisch möglich bleiben. Seine Schwächen können Forschung, besondere Builds oder die Zusammenarbeit mehrerer Gilden erfordern.

## 3. Use Cases: Items

| ID | Use Case | Beschreibung |
|---|---|---|
| I01 | Einzigartige Item-Identität | Seltene Gegenstände besitzen eine eindeutige ID. |
| I02 | Item-Historie | Herkunft, Besitzer, Verbesserungen und besondere Ereignisse werden dokumentiert. |
| I03 | Evolutionäre Items | Gegenstände entwickeln sich abhängig von ihrer Verwendung weiter. |
| I04 | Monstergebundener Loot | Einzigartige Items übernehmen Eigenschaften und Geschichte eines besiegten Monsters. |
| I05 | Limitierte Artefakte | Gegenstände können in einer festgelegten Stückzahl oder als Unikat existieren. |
| I06 | Permanentes Crafting | Ausgangsitems werden bei bestimmten Crafting-Vorgängen unwiderruflich verbraucht. |
| I07 | Item-Stammbäume | Neue Artefakte können Eigenschaften und historische Referenzen ihrer Ausgangsitems erben. |
| I08 | Spielerhandel | Gegenstände können zwischen Spielern übertragen werden, ohne ihre Identität und Geschichte zu verlieren. |

### Beispiel

Ein seit Jahren unbesiegter Urdrache wird endgültig getötet. Aus seinen Überresten entsteht eine einzigartige Waffe, deren Eigenschaften aus seiner Genetik und seinen Mutationen abgeleitet werden. Da das Individuum nicht erneut existiert, kann dieses konkrete Artefakt nicht erneut als Loot entstehen.

## 4. Use Cases: Charaktere

| ID | Use Case | Beschreibung |
|---|---|---|
| C01 | Persistente Charakteridentität | Charaktere besitzen eine dauerhafte Identität, optional über Seasons hinweg. |
| C02 | Fortschrittschronik | Level-Meilensteine, Achievements, Ranglisten und Klassenmeisterschaften werden dokumentiert. |
| C03 | Hardcore-Historie | Permanente Charaktertode bleiben als historische Ereignisse erhalten. |
| C04 | Historische Errungenschaften | Spieler und Gilden werden dauerhaft mit besonderen Ereignissen verbunden. |
| C05 | Spezialisierte Spielerrollen | Spieler können sich etwa als Monsterjäger, Forscher, Fährtenleser oder Züchter spezialisieren. |
| C06 | Season-übergreifendes Vermächtnis | Trophäen und historische Leistungen können unabhängig vom saisonalen Fortschritt erhalten bleiben. |

## 5. Use Cases: Dynamische Spielwelt

| ID | Use Case | Beschreibung |
|---|---|---|
| W01 | Autonomes Ökosystem | Monsterpopulationen entwickeln sich unabhängig von einzelnen Spielern. |
| W02 | Natürliche Selektion | Überlebensfähige Eigenschaften verbreiten sich abhängig von Umwelt und Spielerverhalten. |
| W03 | Aussterben von Arten | Monsterarten können durch Jagd oder Konkurrenz dauerhaft verschwinden. |
| W04 | Territoriale Dynamik | Monster konkurrieren um Lebensräume und erobern Gebiete. |
| W05 | Dynamische Weltveränderungen | Mächtige Monster beeinflussen Siedlungen, Handelsrouten und regionale Gefahren. |
| W06 | Emergente Quests | Ereignisse in der Simulation erzeugen neue Jagd-, Forschungs- oder Verteidigungsaufgaben. |
| W07 | Weltchronik | Historische Ereignisse, Monstergeburten, Todesfälle und bedeutende Siege werden dokumentiert. |
| W08 | Dynamische Legendenbildung | Denkmäler, NPC-Erzählungen und Überlieferungen erinnern an tatsächlich stattgefundene Ereignisse. |
| W09 | Individuelle Servergeschichte | Verschiedene Welten entwickeln unterschiedliche Populationen, Artefakte und historische Ereignisse. |
| W10 | Emergentes Endgame | Neue Herausforderungen entstehen aus der Simulation statt ausschließlich aus vorgefertigten Bossen und Content-Updates. |

## 6. Technische Umsetzung

### Empfohlene Architektur

- **Autoritativer Gameserver:** Kampflogik, Loot, Anti-Cheat und verbindliche Spielregeln.
- **Evolutionssimulation:** Genetik, Mutationen, Populationen und autonome Monsterentwicklung.
- **Relationale Datenbank (z. B. PostgreSQL):** Identitäten, aktueller Weltzustand, Inventare und Charakterdaten.
- **Event Store / Event Sourcing:** Chronologische Speicherung relevanter Zustandsänderungen und historischer Ereignisse.
- **Optionale kryptografische Signaturen und Hash-Verkettung:** Nachträgliche Veränderungen an protokollierten Ereignissen können unter geeigneten Vertrauens- und Prüfbedingungen erkennbar werden.

### Beispielhafte Ereignisse

- `MonsterBorn`
- `MonsterLeveledUp`
- `MonsterMutated`
- `MonsterDefeatedPlayer`
- `MonsterReproduced`
- `MonsterThreatRankChanged`
- `MonsterPermanentlyKilled`
- `SpeciesExtinct`
- `ItemCreated`
- `ItemEvolved`
- `ItemTransferred`
- `ItemDestroyed`
- `CharacterMilestoneReached`
- `WorldEventOccurred`

Nicht jede Bewegung oder Schadensberechnung muss dauerhaft protokolliert werden. Umfang, Detailgrad und Simulationsfrequenz sind abhängig von Skalierung und Spielanforderungen festzulegen.

## 7. Optionale Blockchain-Use-Cases

| ID | Use Case | Möglicher Mehrwert |
|---|---|---|
| B01 | Dezentrales Herkunftsregister | Unabhängig überprüfbare Herkunft und Historie registrierter Entitäten. |
| B02 | Betreiberübergreifende Identitäten | Gemeinsames Register für mehrere unabhängige Serverbetreiber. |
| B03 | Übertragbare digitale Besitzrechte | Transfer registrierter Gegenstände unabhängig von einer zentralen Handelsdatenbank. |
| B04 | Dezentrale Weltchronik | Historische Einträge können bei geeigneter Dezentralisierung unabhängig überprüft werden. |
| B05 | Verbindliche Token-Limitierung | Smart Contracts können die Ausgabe und Vernichtung offizieller Tokens begrenzen. |
| B06 | Spielübergreifende Identitäten | Andere Spiele können registrierte Identitäten erkennen, sofern gemeinsame Standards und Spielregeln vereinbart werden. |

**Einschränkung:** Eine Blockchain bestätigt registrierte Daten, aber nicht automatisch die Legitimität der zugrunde liegenden Spielereignisse. Token-Besitz garantiert weder Nutzbarkeit im Spiel noch dauerhaften Spielbetrieb. Keine der zentralen Gameplay-Mechaniken benötigt eine Blockchain.

## 8. Designprinzipien und offene Fragen

- Nahezu unbesiegbare Monster dürfen nicht grundsätzlich unbesiegbar sein.
- Adaptive Evolution benötigt Trade-offs und erkennbare Schwächen.
- Sichere Gebiete und alternative Fortschrittswege verhindern eine Blockade des Spiels.
- Monster-Leveling und Loot müssen gegen absichtliche Manipulation und Farming-Exploits abgesichert werden.
- Permanente Verluste und Aussterben benötigen Regeln zur langfristigen Stabilität der Spielwelt.
- Echtgeldhandel und Pay-to-win sind keine Voraussetzung des Konzepts.
- Umfang der Persistenz gewöhnlicher Monster, Levelgrenzen, Simulationskosten und Balancing sind noch offen.

## 9. Fazit

Die zentrale Innovation ist eine persistente, evolutionäre Spielwelt, in der Monster und Gegenstände ebenso individuelle Geschichten entwickeln wie Spielercharaktere.

Empfehlung: Zunächst ohne Blockchain entwickeln. Eine Blockchain erst dann ergänzen, wenn ein konkreter Bedarf an dezentraler Kontrolle, unabhängiger Überprüfbarkeit oder betreiberübergreifenden Besitzrechten entsteht.

---

## Anhang: Einschätzung (Claude, 15.12.2026)

- Herkunftsregister und Weltchronik (B01, B04) lassen sich ohne Blockchain umsetzen: ein Event Store mit Hash-Verkettung und Signaturen macht die Geschichte nachvollziehbar und manipulationssicher.
- Eine Blockchain bringt erst echten Mehrwert, wenn mehrere unabhängige Betreiber oder Spiele sich ein Register teilen (B02, B06). Das ist für the_unknown noch weit weg.
- Stand: nur Idee, noch keine Implementierung geplant.
