# Agentisches MMORPG – Architektur und Datenflüsse

**Konzept v0.4 vom 17.12.2026** · [Zwölf Designfragen](#202-entscheidungen-vor-dem-ersten-mehrspielertest) · [Risiken und offene Entscheidungen](#20-risiken-und-offene-entscheidungen) · [AIML-Entwurf](agentic_mmorpg_aiml_implementation.md) · [Serverbedarf](agentic_mmorpg_server_resources.md) · [KI-Anbieter](agentic_mmorpg_ai_providers.md)

Die Diagramme beschreiben das Zielbild. Im heutigen Spiel gibt es bereits einen gemeinsamen Zonenvertrag, Fokusregeln, Rätsel und die AIML Asset Engine. Eine atomare Vergabe, durchgängige Serverautorität und die hier beschriebenen Agentenrollen sind Ziele. Der technische Entwurf trennt den geprüften Bestand von den Erweiterungen.

> **Leitidee:** Ein persistentes, gemeinsames MMORPG, in dem jeder Spieler seine eigene Episode erlebt, die Spieler aber gemeinsam eine erweiterbare Welt, ihre Geschichte, ihre Techniken und ihre Entdeckungen gestalten.

## 1. Anforderungen und Designprinzipien

### 1.1 Festgelegte Anforderungen

- Die KI generiert Inhalte für Orte, NPCs, Quests, Gegenstände, Monster, Bosse, Skills und Rätsel.
- Es gibt eine gemeinsame persistente MMORPG-Welt. Durch Spieler freigeschaltete öffentliche Inhalte können auch andere Spieler erleben oder betreten.
- Eine individuelle Quest ist **ab Annahme** einmalig vergeben. Anzeigen und Ablehnen verbrauchen sie nicht. Bloße Umformulierungen zählen als Wiederholungen. Standardquests dürfen wiederholbar sein.
- Welten haben endliche geografische und politische Kapazitäten. Bei Portalreisen wechseln alle Gegenstände, Fähigkeiten und Währungen mit dem Charakter die Welt.
- Spieler wählen ihr Volk. Kultur und Volk beeinflussen Storytelling und grafische Generierung.
- Spieler können ausschließlich Gilden gründen. Bereits bestehende Clans, Fraktionen und Königreiche können die Geschichte beeinflussen.
- Die Charakterentwicklung ergibt sich aus angenommenen Quests, persönlichen Entscheidungen, Erfahrungen und der Priorisierung der Skill-Domänen.
- Ein Charakter kann gleichzeitig höchstens **25 kampfrelevante Skills** beherrschen. Crafting-, Mechanik- und Bewegungsskills sind zahlenmäßig unbegrenzt. Beim vollständigen Vergessen eines Skills geht **die gesamte Übung für diesen Skill** verloren.
- Sechs Skill-Domänen: **Kampfskills, Beschwörung, Elementares, Glaube, Okkultes, Verwandlung.**
- Statistische Skill-Verteilungen bleiben erhalten; die KI soll darüber hinaus neue, thematisch sinnvolle Skills erfinden.
- Skills werden durch Benutzung stärker. Bei jeder Evolution bleibt ihre Materie erhalten. Ein Feuerball kann beim Aufprall explodieren und eine größere Fläche erfassen. Praxis-EXP und langsamere Online-Zeit-EXP der neun Hotbar-Slots bilden den Evolutionsfortschritt (siehe [Spielmodi und Progression](agentic_mmorpg_play_modes_and_progression.md)).
- Reguläre Skills haben maximal **vier Evolutionsstufen**. Pro Charakter können **bis zu drei Skills gleichzeitig** als Ultimate gewählt werden und sich bis **Stufe VI** entwickeln.
- Die Ultimate-Auswahl lässt sich jederzeit ändern. Bei Abwahl fällt ein Skill von V oder VI auf seine bisherige Stufe IV zurück. **Stufe V und VI werden vergessen** und müssen bei erneuter Wahl neu erlernt werden.
- NPC-Lehrer können eine Entwicklungsrichtung vorgeben. Spieler können ihre eigenen Evolutionswege lehren; Schüler entscheiden über die Stärke des Einflusses. Dasselbe Prinzip gilt für Crafting, Mechanik und Bewegung mit einem gemeinsamen Online-Trainingsslot.
- Der Asset Resolver sucht zuerst im Katalog. Fehlende Assets und VFX kann PixelLab ergänzen. Die KI pflegt dazu räumliche Regeln, Anschlussmöglichkeiten und Kompatibilitäten in der Datenbank.
- Individuelle Storyepisoden können mit einem reinen Text-API-Key und vorhandenen Assets beginnen. Ohne autorisierten Textdienst sind lokale Standardquests storyneutral. Details in [Spielmodi und Progression](agentic_mmorpg_play_modes_and_progression.md).
- RAG erschließt die Geschichte eines NPCs. Derselbe NPC kann Spielern je nach Attributen, Skill-Fokus und bisherigen Begegnungen unterschiedliche Quests anbieten. Der Server prüft Rechte und Widersprüche und begrenzt den Tokenverbrauch.

### 1.2 Architekturprinzipien (Vorschläge)

- Reuse first, generate on demand – außer wenn bewusst Neuheit gewünscht ist.
- Agenten erzeugen strukturierte Vorschläge; deterministische Systeme führen Regeln aus und validieren sie.
- Globales Wissen, Weltzustand, persönliches Wissen und physische Spielmechanik trennen.
- Einmal generieren, einmal analysieren, persistent registrieren und vielfach wiederverwenden.
- Kein direkter Schreibzugriff von Kreativagenten auf verbindliche Live-Zustände.
- Hybride Top-down/Bottom-up-Generierung: ein geplanter Rahmen, der sich durch neue Inhalte und Entdeckungen kontrolliert erweitert.
- Einzigartigkeit bedeutet nicht automatisch höhere Stärke. MMO-Fairness und Spielbarkeit haben Vorrang.

### 1.3 Architekturvarianten

```mermaid
flowchart LR
    A["Top-down: Weltregeln"] --> B["Welten und Regionen"] --> C["Orte und Inhalte"]
    D["Bottom-up: Einzelideen"] --> E["Beziehungen"] --> F["Weltstruktur"]
    G["Hybrid: initiale Welt"] --> H["Inhalte und Episoden"] --> I["Kontrollierte Welterweiterung"]
    I --> G
```

Der hybride Ansatz ist der bisherige Vorschlag; die Grundentscheidung über Vorabgenerierung und Laufzeitgenerierung bleibt teilweise offen. Für ein MMO liegt ein asynchroner Hintergrundbetrieb nahe.

## 2. Systemarchitektur: Level 0

```mermaid
flowchart TD
    GD["Game Design und Regelwerke"] --> WO["World Orchestrator"]
    P["Spieler"] --> GS["Autoritativer Game Server"] --> EV[("Event Log")]
    GS --> WS[("Shared World State")] & PS[("Player State")]
    GS --> OS[("Organization State")]
    EV --> MB["Memory Builder"] --> WM[("World Memory")]
    MB --> PM[("Player Memory")] & OM[("Clan und Guild Memory")]
    WM & PM & OM & WS & PS --> CB["Context Builder / RAG"]
    OS & GD --> CB
    WO --> TP["Task Planner"] --> CB --> CG["Spezialisierte Content Agents"]
    CG --> CR["Content Resolution und Assembly"]
    REG[("Content Registry")] <--> CR
    CR --> VL["Validation Layer"] --> GOV["World und Multiverse Governance"]
    GOV --> CM["Conflict Manager / Transaktion"] --> GS
    CM --> REG
    GS --> WO
```

Die KI läuft außerhalb des zeitkritischen Game-Loops. Der Server bleibt autoritativ für Kampfauflösung, Inventare, Besitz, Mitgliedschaften, Ressourcennutzung und Weltveränderungen.

### 2.1 Spezialisierte Rollen

| Rolle | Verantwortung |
|---|---|
| World Orchestrator | Generierungsbedarf, Prioritäten, Abhängigkeiten, Aufgabenplanung |
| Story Architect | Historische Timeline, globale Konflikte, Fraktionen, narrative Arcs |
| Episode Director | Individuelle zusammenhängende Episoden, persönliche und soziale Geschichte |
| Location Creator | Regionen, Städte, Dungeons, Biome, POIs |
| NPC Creator | Identitäten, Motivation, Dialoge, Rollen und Beziehungen |
| Quest Creator | Einzigartige Questziele, Bedingungen, Entscheidungen, Belohnungen |
| Puzzle Creator | Interaktive, lösbare Rätsel |
| Skill Creator | Neue thematisch und mechanisch gültige Fähigkeiten |
| Skill Evolution Agent | Qualitative persönliche Weiterentwicklung |
| Monster / Boss Creator | Kreaturen, Begegnungen, Bossphasen, Verhalten |
| Item Creator | Ausrüstung, Artefakte, Ressourcen, Loot |
| Crafting / Harvesting Evolution Agent | Neue Herstellungs- und Sammeltechniken |
| Civilization Creator / Curator | Völker, Kulturen und dazugehörige Wissensprofile |
| Curator Agents | Klassifikation, Metadaten, Beziehungen, Registry-Änderungsvorschläge |
| World / Multiverse Governor | Kapazitäten, Portalstruktur, globale Konsistenz |

Nicht jede Rolle benötigt ein eigenes Modell oder einen eigenständigen Agenten-Prozess. Resolver, Scheduler, Validatoren und Governor-Regeln sollten möglichst klassische Software sein; ein LLM wird nur für kreative oder semantisch unklare Aufgaben eingesetzt.

### 2.2 Abhängigkeiten der Inhalte

```mermaid
flowchart TD
    CAN[("Canon und Spielregeln")] --> L["Orte"] & N["NPCs und Fraktionen"]
    CAN --> S["Skills"] & M["Monster und Bosse"]
    L --> N & M & P["Rätsel"]
    S --> M & P & I["Items"]
    M --> I
    N & L & M & I & P --> Q["Quests"]
    Q --> E["Episode"]
    S & M & L & N & I --> V["VFX und Assets"]
    P --> V
```

Zirkuläre Abhängigkeiten (z. B. Skill benötigt Monster, Monster benötigt Skill) werden über Blueprints, reservierte IDs, Abhängigkeitspläne und eine gemeinsame Freigabe aufgelöst. Die Reihenfolge darf nicht zu unendlicher rekursiver Generierung führen.

## 3. Gemeinsamer Content-Lifecycle

Der gleiche logische Ablauf gilt für Assets, Skills, Monster, Items, NPCs, Orte, Rätsel, Quests, Lehren und Techniken.

```mermaid
flowchart TD
    T["Content Requirement"] --> R["Resolver: Suche in Registry"]
    DB[("Vorhandene Definitionen")] --> R --> D{"Passender Inhalt vorhanden?"}
    D -->|Ja| N{"Bewusst neue Variante gewünscht?"}
    D -->|Nein| G["Creator Agent"]
    N -->|Nein| W["Wiederverwenden"]
    N -->|Ja| G
    G --> B["Strukturierter Blueprint"] --> DEP["Abhängigkeiten auflösen"]
    DEP --> A["Assembly"] --> CU["Curator: Metadaten und Regel-Delta"]
    CU --> V["Fachliche Validierung"] --> OK{"Gültig?"}
    OK -->|Nein| REV{"Revision sinnvoll und im Budget?"}
    REV -->|Ja| G
    REV -->|Nein| FB["Geprüfte Alternative oder Aufschub"]
    OK -->|Ja| ST["Staging und Commit"]
    ST --> DB & INT["Freigegebener Inhalt"]
    W --> INT
```

Bei einer absichtlich einzigartigen Quest wird der Resolver für vorhandene Bausteine genutzt, nicht für das Kopieren der Quest. Eine begrenzte Retry-Anzahl und Fallbacks vermeiden endlose Agentenschleifen.

### 3.1 Definition, Instanz und Zustand

- **Definition:** Wiederverwendbare, versionierte Vorlage (z. B. Monsterart, Skill, Zaunstück).
- **Instanz:** Konkrete Verwendung in Welt, Inventar oder Charakter.
- **Zustand:** Aktueller Laufzeitstatus einer Instanz (z. B. Standort, Kampfstatus, Questfortschritt).
- **Provenienz:** Herkunft, Entdecker, Erstellungsgrund, Eltern-ID, Version, Canon-Scope und Freigabe.

Änderungen an einer Definition dürfen bestehende Instanzen nicht unkontrolliert verändern. Referenzen speichern IDs und gegebenenfalls die verwendete Version; bewusste Migrationen sind separat zu validieren.

## 4. Wissensarchitektur und RAG

```mermaid
flowchart TD
    E[("Event Log")] --> MB["Memory Builder"] --> WM[("World Memory und Timeline")]
    MB --> PM[("Player Memory")] & GM[("Guild und Clan Memory")]
    MB --> GR[("Relationship Graph")]
    MC[("Multiverse Canon")] --> WC[("World Canon")]
    WC --> RL[("Regional und Local Lore")]
    CIV[("Civilization Registry")] & MC & WC & RL & WM --> CB["Context Builder"]
    PM & GM & GR & DB[("Strukturierte Content Registry")] --> CB
    WS[("Autoritativer State")] --> CB --> AG["Aufgabenspezifischer Agent Context"]
```

### 4.1 Wissensspeicher

| Logischer Speicher | Inhalt |
|---|---|
| Multiverse / World Canon | Verbindliche Geschichte, Weltregeln und historische Zusammenhänge |
| Regionale / lokale Lore | Orte, Kultur, Geschichte, Fraktionen und Legenden |
| World State | Exakte Geografie, Entitäten, Zustände, freigeschaltete Inhalte |
| Relationship Graph | Zugehörigkeit, Verwandtschaft, Besitz, Konflikte, Ursachen, Abhängigkeiten |
| Player State | Skills, Inventar, Prioritäten, Queststatus, Mitgliedschaften |
| Player Memory | Persönliche Entscheidungen, Episoden, Erfahrungen |
| Organisation Memory | Gilden- und Clan-Geschichte, Wissen, Errungenschaften |
| Content Registry | Versionierte Definitionen, Graphen, IDs, Referenzen, Validierungsstatus |
| Visual Canon | Stilregeln, Referenzassets, Paletten und Perspektiven |

Im Spiel liegen bereits strukturierte Daten in AionDB. Für den ersten Ausbau kommen verbindliche Fakten, IDs, Tags und begrenzte Abfragen über Beziehungen zuerst. Eine zusätzliche Ähnlichkeitssuche muss ihren Nutzen gegenüber diesem Verfahren zeigen. Der Server entscheidet anhand des aktuellen Zustands und der Berechtigung, welche Aussagen gelten.

### 4.2 Retrieval und Token-Budget

```mermaid
flowchart TD
    T["Task mit Scope und Pflichtinformationen"] --> F["Metadatenfilter und Zugriffsprüfung"]
    F --> X["Exakte ID und State Abfragen"]
    F -. optional .-> S["Semantisches Retrieval"]
    F --> G["Graphnachbarschaft"]
    X & S & G --> R["Relevanzranking"]
    R --> DD["Deduplizierung"] --> C["Hierarchische Verdichtung"]
    C --> B["Token Budget und Pflichtkontext prüfen"]
    B -->|vollständig| A["Agent Context"]
    B -->|Pflichtfakt fehlt| W["Quelle nachladen oder Generierung vertagen"]
    A --> O["Strukturierter Output mit Referenzen und Deltas"]
```

Der Context Builder geht vom Multiversum über Welt, Region und Ort bis zur Entität. Er filtert zuerst nach Sichtbarkeit, Auftrag, Kultur und Domäne. Er lädt die verbindlichen Fakten über ihre IDs. Zusammenfassungen verdichten den Verlauf und verweisen auf die Quellen.

**Token sparen.** Suche, Filter, Deduplizierung, Zählung und Simulation laufen lokal. Der Server hält häufige Regeln im Cache, aktualisiert Kurzfassungen um bestätigte Ereignisse und erfasst visuelle Metadaten einmal pro Asset-Version. Embeddings nur bei Änderung von Inhalt oder Encoder neu berechnen. Modell und Analyseaufwand nach Aufgabe wählen. Im Hintergrund Ergebnisse wiederverwenden, externe Anfragen bündeln und nur fehlerhafte Felder mit begrenzten Versuchen überarbeiten.

Ein Beispielbudget von 4.000 Tokens umfasst 600 für Systemregeln, 400 für den Auftrag, 1.200 für RAG, 600 für strukturierte Fakten und 1.200 für die Antwort. Die tatsächliche Aufteilung hängt vom Auftrag ab.

### 4.2.1 Eine Schichtleiterin, zwei persönliche Quests

Die Schichtleiterin hat eine Warnung vor einem Einsturz ignoriert. Nun fehlt ein Bergmann. Die [NPC-Datenbank](agentic_mmorpg_aiml_implementation.md#112-npc-geschichte-und-persönliche-questangebote) hält die gemeinsame Geschichte, das belegte Wissen der Schichtleiterin, ihre offenen Ziele und die private Beziehung zum jeweiligen Charakter auseinander.

| Persönlicher Kontext | Mögliches Angebot der Schichtleiterin | Mögliche Folge |
|---|---|---|
| A hat hohe Intuition und priorisiert Elementares. | „Hier ist der Grubenplan. Woher kommt der Luftzug hinter der Mauer?“ A sucht einen sicheren Rettungsweg. | A rettet den Bergmann. Sobald die Schichtleiterin es erfährt, kann sie darauf reagieren. |
| B hat hohes Charisma und priorisiert Glaube. | „Der Zeuge hat im Tempel Schutz gesucht. Frag ihn, wem er die Warnung gegeben hat.“ B gewinnt sein Vertrauen und entscheidet über die Veröffentlichung. | Die Aussage bleibt privat, bis eine dazu berechtigte Handlung sie öffentlich macht. |

Die KI entwickelt aus dem aktuellen Stand den nächsten Schritt. Nach der Rettung kann die Schichtleiterin etwa um Hilfe bei der Untersuchung bitten. Die Zeugensuche bleibt sinnvoll. Der Server prüft erreichbare Lösungen anhand tatsächlicher Fähigkeiten und Hilfsmittel. Erst die Annahme verbraucht eine individuelle Quest.

### 4.3 Canon-Freigabe

```mermaid
flowchart TD
    WC[("Verbindlicher Canon")] --> R["RAG Retrieval"] --> A["Content Agent"]
    A --> P["Neue oder referenzierte Fakten"] --> V["Canon Validator"]
    WC --> V --> D{"Kompatibel?"}
    D -->|Bekannt| U["Bestehende IDs referenzieren"]
    D -->|Neu und konsistent| N["Canon Delta vorschlagen"]
    D -->|Widerspruch| C["Gezielte Revision"]
    C --> A
    U & N --> I["Integration"]
    I --> WC
```

Fakten, Gerüchte, Überzeugungen von NPCs und tatsächliche Spielereignisse sollten unterscheidbar bleiben. Neue Informationen werden nach Prüfung zeitlich und räumlich eingeordnet. Nur freigegebene Fakten gelangen in den verbindlichen Bestand.

## 5. Persistentes MMORPG, Welten und Portale

### 5.1 Geltungsbereiche

```mermaid
flowchart TD
    M["Multiversum"] --> W1["Welt A"] & W2["Welt B"] & W3["Welt C"]
    W1 <-->|Portal| W2
    W2 <-->|Portal| W3
    W1 --> K1["Königreich A"] & K2["Königreich B"]
    K1 --> R["Regionen"] --> L["Orte und Dungeons"]
    P1["Spieler A"] --> E1["Episode A"]
    P2["Spieler B"] --> E2["Episode B"]
    E1 & E2 --> L
```

| Scope | Beispiele |
|---|---|
| Multiversum | Gemeinsame Engine-Regeln, globale Registries, Portalverbindungen |
| Welt | Geografie, politische Struktur, lokale Geschichte, Weltzustand |
| Ort | Zugänge, Rätsel, Encounter, NPCs und öffentliche Veränderungen |
| Organisation | Gildenwissen, Mitgliedschaften, gemeinsame Entdeckungen |
| Spieler | Persönliche Episode, Verständnis, Skill-Mastery, Lehren, Entscheidungen |

Eine Welt ist endlich. Während ein Spieler abwesend ist, entwickelt sich die Welt nur durch das Mitwirken anderer Spieler weiter. Ohne Spielerhandlungen gibt es weder eigenständige Geschichtsfortschreibung noch nachgeholte Ereignisse beim Login. Altern ist vorerst ausgeschlossen. Bei der Rückkehr erhält der Spieler die seit seinem letzten Besuch bestätigten Änderungen. Ohne Spieler darf der Server optional [Skills und Assets auf Vorrat vorbereiten](agentic_mmorpg_server_resources.md#6-vorrat-an-skills-und-assets). Entwürfe im Vorrat verändern weder den Weltzustand noch den Lernstand eines Charakters.

### 5.2 World Governor, Kapazitätsplanung und Portal-Governance

```mermaid
flowchart TD
    E["Episode Director / World Orchestrator"] --> R["Content Request"]
    R & C[("World Canon und State")] --> G["World Governor"]
    B[("World Capacity Budget")] --> G --> D{"Realisierbar?"}
    D -->|Vorhandenes geeignet| U["Existierenden Ort nutzen"]
    D -->|Freie Kapazität| N["Neuen Ort reservieren"]
    D -->|Keine Kapazität| A["Episode anpassen"]
    D -->|Andere Welt sinnvoll| M["Multiverse Governor"]
    M --> P[("Portal Registry")] & W["Bestehende oder neue Zielwelt prüfen"]
    W & U & N --> I["Kontrollierte Freigabe"]
    A --> E
    I --> S[("Shared World State")]
```

Das Kapazitätsbudget kann u. a. geografische Kartengröße, Zahl von Königreichen, Großstädten, Regionen, Siedlungen, Dungeons und bedeutenden NPCs begrenzen. Keine konkreten Obergrenzen sind entschieden. Die früher beispielhaft genannten Werte (6 Königreiche, 18 Großstädte, 40 Regionen, 120 Dörfer, 250 Dungeons, 5.000 dauerhafte NPCs) sind ausdrücklich keine Vorgaben.

Portalübergänge referenzieren gültige Quell- und Zielorte und Zugangsregeln. Der Charakter behält das gesamte Inventar, alle Fähigkeiten samt erlernten Varianten und Ultimate-Auswahl sowie sämtliche Währungsbestände. Die Zielwelt übernimmt den aktuellen Stand genau einmal. Die Geschichte eines Ortes bleibt bei seiner Welt.

### 5.3 Vom persönlichen Abenteuer zur öffentlichen Entdeckung

```mermaid
sequenceDiagram
    participant A as Spieler A
    participant ED as Episode Director
    participant WG as World Governor
    participant S as Shared World
    participant B as Spieler B
    A->>ED: Episode annehmen
    ED->>WG: Verborgenen Dungeon anfordern
    WG->>S: Validierten Ort reservieren
    ED->>A: Individuelle Hinweise
    A->>S: Entdeckung und Zugang freischalten
    S->>S: Öffentliches Ereignis committen
    B->>S: Dungeon betreten
    S->>B: Gemeinsamer Ort und aktueller Zustand
    B->>ED: Eigene Episode an diesem Ort
```

Der Ort wird wiederverwendet, die persönliche Geschichte nicht. Die Origin-ID, der Entdecker, die Episode, Zeitpunkt, Freigabestatus und tatsächliche Veränderungen werden protokolliert. NPC-Dialoge können sich später auf tatsächlich geschehene Ereignisse beziehen.

Eine mögliche Geschichte: A entdeckt eine Mine, B findet dort einen Kristall, C entwickelt eine mit dem Kristall interagierende Fähigkeit, D erlebt eine Episode über den wirtschaftlichen Konflikt, E findet ein Portal. Die Welt wächst aus verbundenen, aber individuellen Erlebnissen.

## 6. Individuelle Episoden und Quest-Einzigartigkeit

```mermaid
flowchart TD
    W[("World Canon und Shared World State")] --> CB["Episode Context"]
    P[("Player Memory und Player State")] --> CB
    S[("Skill-Prioritäten und verfügbare Capabilities")] --> CB
    C[("Civilization und Kultur")] & O[("Clan, Gilde, Fraktionen")] --> CB
    R[("Episode und Quest Registry")] --> CB --> ED["Episode Director"]
    ED --> EB["Episode Blueprint"] --> Q1["Einführung und Entscheidungen"]
    Q1 --> Q2["Entdeckung"] --> Q3["Konflikt und Rätsel"] --> Q4["Entscheidung"]
    Q4 --> Q5["Konsequenz"] --> V["Narrative, Progressions- und Konfliktprüfung"]
    V --> PP["Persönliche Episode zur Annahme anbieten"]
    V --> WP["Öffentliche Weltänderungen vorschlagen"]
```

Der Episode Director kennt Entscheidungen, Beziehungen, bisherige Episoden, relevante kulturelle Hintergründe, Fähigkeiten und aktuelle Weltlage. Vergangene Ereignisse können später erneut als Ursache oder Konsequenz auftreten. Eine Episode besteht aus einem Graphen von Questschritten und möglichen Entscheidungen, nicht zwingend einer linearen Kette.

### 6.1 Quest Fingerprint und Vergabeschutz

```mermaid
flowchart TD
    Q["Quest-Kandidat"] --> F["Fingerprint"]
    F --> N["Narrative Motivation und Struktur"] & M["Ziele und Mechaniken"]
    F --> E["Entitäten und Orte"] & D["Entscheidungen und Konsequenzen"]
    N & M & E & D & DB[("Global Quest Registry")] --> U["Uniqueness Validator"]
    U --> K{"Ausreichend anders?"}
    K -->|Nein| R{"Budget für neue Variante?"}
    R -->|Ja| Q
    R -->|Nein| Fallback["Angebot vertagen oder Standardquest anbieten"]
    K -->|Ja| A{"Spieler nimmt an?"}
    A -->|Nein| X["Keine Vergabe"]
    A -->|Ja| C{"Beim Speichern noch gültig und frei?"}
    C -->|Ja| Z["Fingerprint und Episode gemeinsam festschreiben"] --> DB
    C -->|Nein| R
```

**Ziel der Vergabe.** Der Server vergibt jede individuelle Queststruktur einmalig bei Annahme. Bis dahin bindet eine Vorschau die Quest nicht dauerhaft. Der Fingerprint erfasst Motivation, Rollen, geordnete Ziele, wesentliche Entscheidungen und Folgen. Neue Namen oder eine andere Sprache allein erzeugen keine neue Geschichte. Verzweigungen und Konsequenzen dürfen sich hingegen sinnvoll unterscheiden. Ein exakter Fingerprint schützt nur vor definierten Gleichheiten. Für ähnliche Episoden braucht es menschlich bewertete Beispiele. Die dauerhafte Vergabe ist eine technische Voraussetzung aus [Abschnitt 10.5 des AIML-Entwurfs](agentic_mmorpg_aiml_implementation.md#105-transaktionen-und-wiederanlauf).

| Questtyp | Wiederholbarkeit |
|---|---|
| Standardquest | Wiederholbar, explizit zulässig |
| Individuelle Quest | Einmalig ab bestätigter Annahme. Späterer Abbruch gibt sie nicht erneut frei. |
| Persönliche Episode | Einmalig und spielerbezogen |
| Globale Weltquest | Vorschlag: einmaliges Ereignis mit mehreren Teilnehmern |
| Gruppen-, Clan- oder Gildenquest | Vorschlag: einmalige Episode für eine definierte Gemeinschaft |

### 6.2 Parallelität und Weltkonflikte im MMO

```mermaid
flowchart TD
    A["Episode A"] & B["Episode B"] & C["Episode C"] --> P["World Change Proposal"]
    P & WS[("Live State mit Versionen")] --> M["Conflict Manager"]
    R[("Entity Reservations")] & E[("Aktive Episoden und Abhängigkeiten")] --> M
    M --> D{"Konflikt?"}
    D -->|Ja| REV["Episode revidieren oder reservieren"]
    REV --> P
    D -->|Nein| T["Atomare Servertransaktion"]
    T --> WS & EL[("World Event Log")]
    EL --> N["Betroffene Episoden aktualisieren"]
```

**Beispiel mit einem König.** A soll den König befragen. Während A abwesend ist, stirbt der König dauerhaft infolge einer Handlung von B. Das Königreich bleibt bestehen. Für ein amtliches Siegel kann die Nachfolgerin zuständig sein. Kannte nur der König ein Geheimnis, braucht A eine bereits begründete Spur oder ein anderes erreichbares Ziel. Der Server speichert den Tod und die betroffenen Queständerungen zusammen. RAG darf den Verstorbenen weder als lebenden Gesprächspartner zurückbringen noch sein Wissen ungeprüft vererben.

Spieler dürfen Königreiche weder dauerhaft zerstören noch dauerhaft übernehmen. Eine solche Änderung lehnt der Server bereits als Vorschlag ab. Für wichtige NPCs ist der dauerhafte Tod zulässig. Der Episodenplaner berücksichtigt das bei Abhängigkeiten, etwa mit einer Nachfolge für eine Amtsrolle oder einem alternativen Questzweig.

## 7. Völker, Kulturen, Zivilisationen und visuelle Identität

```mermaid
flowchart TD
    M["Multiversum"] --> V["Völker"] & W["Welten"]
    V --> B["Biologische Profile"] & C["Kulturen und Traditionen"]
    W --> K["Königreiche"] --> F["Fraktionen und Organisationen"]
    V & C & K --> POP["Bevölkerung"]
    POP --> N["NPCs"] & P["Spieler mit gewähltem Volk"]
    B & C --> VFX["Grafische und räumliche Kompatibilität"]
    C --> E["Storytelling und Rätsel"]
```

Volk, Kultur und Königreich sind getrennte Konzepte. Ein Volk kann in mehreren Welten und Königreichen leben und mehrere Kulturen ausprägen. Biologische Merkmale, kulturelle Traditionen und individuelle Eigenschaften dürfen nicht gleichgesetzt werden.

### 7.1 Civilization Registry

| Profil | Daten |
|---|---|
| Biologie | Anatomie, Körperbau, Körpergröße, Lebenserwartung, ggf. mechanische Eigenschaften |
| Kultur | Traditionen, Werte, Rituale, Bestattungsformen |
| Architektur | Materialien, Siedlungsformen, Architekturstile |
| Visual Profile | Kleidung, Silhouette, Proportionen, Paletten, Ornamentik |
| Geschichte | Herkunft, Migration, historische Ereignisse und Epochen |
| Magie und Technologie | Traditionen, Techniken, Werkzeuge, Handwerkskunst |
| Beziehungen | Bündnisse, Konflikte, Handel, Fraktionen |
| Sprache | Namenskonventionen, Schrift, Dialogstil |

### 7.2 Getrennte RAG-Ausschnitte für Narration und Grafik

```mermaid
flowchart TD
    C[("Civilization Registry")] & W[("World Canon")] --> CB["Context Builder"]
    L[("Regional Style")] & V[("Visual Canon")] --> CB
    P[("Player und Organization Memory")] --> CB
    CB --> S["Story Context: Geschichte, Konflikte, Kultur"]
    CB --> A["Asset Context: Proportionen, Stil, Referenzen"]
    CB --> M["Mechanik Context: geeignete Traditionen und Fähigkeiten"]
    S --> ED["Episode, NPC und Quest Creator"]
    A --> AR["Asset Resolver / PixelLab Adapter"]
    M --> SC["Skill, Item und Puzzle Creator"]
```

Kultureller Kontext beeinflusst NPC-Dialoge, Orte, Kleidung, Gegenstände, Symbole, VFX, Handwerk und Rätsel. Beispiel: Ein Bestattungsort kann als Gruft, Gedenkhain oder Ahnenhalle umgesetzt werden. Ein magischer Schutzbuff kann durch Licht, Runen oder Blätter visualisiert werden. Die Beispiele sind keine festgelegten Völker.

Bei der Erstellung neuer Assets werden Kultur-ID, Region, Epoche, Stil-ID, Material, biologische Kompatibilität und Referenzassets berücksichtigt. Mechanische Gleichheit muss nicht grafische Gleichheit bedeuten.

Neue Völker werden kontrolliert vom Multiverse Governor genehmigt. Vorzugsweise bestehendes Volk wiederverwenden, danach kulturelle Variante, erst dann neues Volk erzeugen und seine narrative, biologische, räumliche und visuelle Kompatibilität prüfen. Die Frage nach konkreten spielmechanischen Unterschieden der Völker ist noch offen.

## 8. Charakterentwicklung, Clans und Gilden

Der Spieler wählt das Volk und priorisiert Skill-Domänen. Die Entwicklungsrichtung ist ein probabilistischer Wunsch, keine vorab festgelegte Klasse. Der Spieler kann etwa durch Quests, tatsächliche Skill-Entdeckungen und soziale Verbindungen zu einem Runenkrieger oder Weltenwanderer werden; solche Titel sind Vorschläge, keine mechanischen Klassen.

```mermaid
flowchart TD
    A["Charaktererstellung"] --> V["Gewähltes Volk"] & S["Skill-Prioritäten"]
    V & S --> PS[("Player State")]
    PS --> G["Gameplay"] --> Q["Quests annehmen und entscheiden"]
    G --> U["Skills anwenden und entdecken"] & O["Clan und Gilde"]
    G --> X["Erkunden, Crafting, Harvesting"]
    Q & U & O & X --> EL[("Player Event Log")]
    EL --> PR["Profile Builder"] --> CI["Emergente Charakteridentität"]
    CI --> PM[("Player Memory")] --> ED["Episode Director"] --> G
```

Ausdrückliche Skill-Prioritäten und tatsächlich beobachtetes Verhalten werden separat erfasst. Vergangene Handlungen beeinflussen weitere Angebote, sollen aber keine unausweichliche Charakterklasse oder Gesinnung erzeugen.

### 8.1 Organisationen

| Struktur | Vorläufige Abgrenzung |
|---|---|
| Clan | Bestehende Gemeinschaft mit eigenen Beziehungen und Rivalitäten |
| Gilde | Gemeinsame Interessen, Spezialisierung und Wissensaustausch |
| Fraktion | Politische, religiöse oder gesellschaftliche Organisation |
| Königreich | Territoriale politische Herrschaft |
| Volk | Herkunft / biologische Identität |
| Kultur | Traditionen und historische Prägung |

Nur Gilden können von Spielern gegründet werden. Für Clans, Religionen, Magieschulen und Königreiche gibt es keine Spielergründung. Ein selbst entwickelter Lehrpfad bleibt eine Technik, auch wenn ihn viele Gildenmitglieder weitergeben.

```mermaid
flowchart TD
    P["Spieler"] --> C["Clan"] & G["Gilde"] & F["Fraktion"] & K["Königreich"]
    P --> V["Volk"]
    C & G & F --> OR[("Organization Registry")]
    OR --> RG[("Social Relationship Graph")] & OM[("Organization Memory")]
    OM & RG & PM[("Player Memory")] --> CB["Episode Context"]
    WC[("World Memory")] --> CB --> ED["Episode Director"]
    ED --> E1["Persönliche Episode"] & E2["Clan oder Gildenepisode"]
    ED --> E3["Globales Ereignis"]
```

Organisation Registry: ID, Gründung, Mitglieder, Rollen, Zugriffsrechte, Besitz, Territorien, Historie, Errungenschaften, Allianzen, Konflikte, visuelle Identität, Wissen und gemeinsame Episoden. Gilden können eine eigene Geschichte und gemeinsam gepflegte Lehrpfade entwickeln. Wappen, Banner und Gildenhäuser folgen der normalen Asset-Pipeline.

### 8.2 Charakterfreiheit und Fairness

- Keine feste Entwicklungsklasse. Prioritäten bleiben von bisherigen Fähigkeiten und Entscheidungen unterscheidbar.
- Kulturelle Freiheit; ein Volk legt nicht die gesamte Geschichte fest.
- Persistente Konsequenzen, aber kein automatisches moralisches Urteil aus Einzelentscheidungen.
- Jede Fähigkeit muss erspielt werden. Ein bezahlter Generierungsauftrag erfüllt keine Lernbedingung.
- Gildenwissen und private Player-Memory-Inhalte nur mit der vorgesehenen Zugriffsberechtigung abrufen.

## 9. Asset-Datenbank und visuelles Gedächtnis

Die AIML Asset Engine lädt Texturen und verwaltet sie über ihren Stem. Der fachliche Katalog verknüpft freigegebene Versionen mit Spielregeln für Statik, Überdeckung, Stil und Animation. Die bestehenden Pfade für mitgelieferte und zur Laufzeit erzeugte Bilder stehen in [Kapitel 8 des AIML-Entwurfs](agentic_mmorpg_aiml_implementation.md#8-aiml-asset-engine-fachliche-asset-registry-und-3d-platzierungsregeln-in-2d-pixelwelt).

### 9.1 Asset-Ingestion und Datenmodell

```mermaid
flowchart TD
    I["Importierte Assets"] & PG["PixelLab Resultate"] --> IN["Asset Ingestion"]
    IN --> S[("Staging für Bilder und Animationen")]
    IN --> M["Metadaten und Klassifikation"] & G["Geometrie, Masken und Sockets"]
    S & G & M --> V["Bild, Geometrie und Metadaten gemeinsam prüfen"]
    V -->|gültig| P["Version mit Hash freigeben"]
    V -->|unsicher| Q["Quarantäne"]
    P -. optional .-> E["Embedding erstellen"]
    E & P --> IDX[("Asset Index")]
    IDX & P --> AR["Asset Resolver"]
```

| Feldgruppe | Inhalt |
|---|---|
| Identität | Asset-ID, Klasse, Version, Quelle, Lizenz/Nutzungsrechte |
| Visuelle Daten | Sprite, Animation, Auflösung, Stil, Palette, Perspektive |
| Semantik | Kategorie, Tags, Material, Biome, Zweck, Kultur, Epoche |
| Geometrie | Sprite-Grenze, physischer Footprint, lokaler Ankerpunkt, Höhe |
| Masken | Kollision, Überlappung, Überdeckung, tragfähige Oberfläche |
| Anschlüsse | Sockets mit lokaler X/Y/Z-Position, Richtung, Profil, Typ |
| Gameplay | Interaktion, Bewegungshindernis, Materialeigenschaften |
| Herkunft | Import, PixelLab, Prompt-/Spezifikationsreferenz, Freigabestatus |
| Retrieval | Embeddings, Referenzassets, Kompatibilitäts- und Variantenbeziehungen |

Ein gemeinsamer Visual Canon bzw. eine Style Registry enthält Referenzassets, Farbpaletten, Schattierung, Pixelmaßstab, Perspektive, kulturelle Varianten und regionale Stilregeln. Grafikagent und Validator erhalten denselben relevanten Ausschnitt.

### 9.2 Räumliche Masken, Z und Renderreihenfolge

```mermaid
flowchart TD
    A["Asset Entity"] --> S["Sprite Bounds: sichtbare Ausdehnung"]
    A --> F["Footprint: Bodenbelegung"] & C["Collision Mask"] & O["Occlusion Mask"]
    A --> U["Overlap Mask"] & P["Support Mask"] & Z["Physisches Z-Intervall"]
    A --> D["Render Depth / Sortieranker"]
    A --> K["Ankerpunkt und erlaubte Transformationen"]
    F & C & U & P & Z --> V["Spatial Validator"]
    O & D --> R["Renderer"]
```

X/Y ist die Weltposition, Z die physische Höhe, Render Depth die Zeichenreihenfolge (z. B. Sortierung am Fußpunkt). Diese Konzepte sind nicht gleichzusetzen. Bei einem Baum kann der sichtbare Sprite größer sein als sein tatsächlicher Boden-Footprint.

- Baumkronen dürfen sich visuell überlappen; die Krone eines Baumes kann Stamm oder Wurzel eines anderen verdecken.
- Zwei Stämme dürfen nicht denselben physisch unzulässigen Raum belegen.
- Ein Grabstein kann auf freiem Boden hinter dem Baum stehen und von dessen Krone verdeckt werden.
- Ein Grabstein darf nicht auf einer Baumkrone stehen, wenn diese keine geeignete Tragfläche besitzt.
- Eine physische Support-Maske ermöglicht dagegen bewusst begehbare Dächer, Brücken, Balkone und Gegenstände auf Tischen.

### 9.3 Richtungs- und Socket-basierte Anschlüsse

```mermaid
flowchart LR
    FH["Zaun gerade X"] <-->|"passende Sockets +X / -X"| EC["Zaunecke"]
    EC <-->|"passende Sockets +Y / -Y"| FV["Zaun gerade Y"]
    FH <-->|"gleicher Anschlusstyp"| T["T-Stück"]
    FH <-->|"kompatibles Profil"| G["Tor"]
    FH <-->|"Abschluss"| EN["Endstück"]
```

Jeder Socket: Socket-ID, relative Position X/Y/Z, Anschlussrichtung (+X, -X, +Y, -Y; optional Z), Anschlusstyp, Profil (Höhe/Breite/Form), notwendiger Anschluss oder optional, erlaubte Drehungen/Spiegelungen, explizite kompatible Asset-IDs oder Übergangsausnahmen.

Da paarweise Asset-Listen quadratisch wachsen können, werden Kompatibilitäten primär über Klasse, gemeinsamen Anschlusstyp und geometrisches Profil abgeleitet. Explizite Asset-Referenzen bleiben für besondere Übergänge möglich. Eine automatisch erzeugte Nachbarschaftsliste kann auf den abgeleiteten Regeln basieren, ohne alle bestehenden Datensätze durch den LLM-Agenten neu schreiben zu lassen.

### 9.4 Asset Compatibility Graph

```mermaid
flowchart LR
    A["Baum A"] <-->|CAN_OVERLAP| B["Baum B"]
    A -->|CAN_OCCLUDE| G["Grabstein"]
    F["Boden"] -->|CAN_SUPPORT| G
    F -->|CAN_SUPPORT| A
    A -->|CANNOT_SUPPORT| G
    Z["Zaun gerade"] <-->|CONNECTS_TO| E["Zaunecke"]
    Z <-->|CONNECTS_TO| T["Tor"]
```

| Beziehung | Bedeutung |
|---|---|
| CONNECTS_TO | Anschluss gemäß Sockets |
| CAN_OVERLAP / CANNOT_OVERLAP | Zulässige bzw. verbotene räumliche Überschneidung definierter Masken |
| CAN_OCCLUDE | Gerichtete visuelle Überdeckung |
| CAN_SUPPORT / CANNOT_SUPPORT | Tragfähigkeit für anderes Asset |
| REQUIRES_NEARBY / EXCLUDES_NEARBY | Kontextabhängige Nachbarschaftsanforderung |
| VARIANT_OF | Visuelle oder funktionale Variante |
| TRANSITIONS_TO | Passender geometrischer oder visueller Übergang |

Klassenregeln werden vererbt; individuelle Geometrie und Ausnahmen werden pro Asset dokumentiert. Die Überdeckung ist nicht zwingend symmetrisch. Kollision, Überdeckung und Tragfähigkeit werden separat geprüft.

## 10. Location Generation und Spatial Constraint Solver

```mermaid
flowchart TD
    R["Narratives und kulturelles RAG"] --> LC["Location Creator"]
    LC --> LB["Location Blueprint"] --> SP["Spatial Planner"]
    SP --> ML["Layout: Zonen, Wege, Höhen, Grenzen"]
    LB & ML --> AP["Asset Planner"]
    AP & AD[("Asset Database")] --> CR["Asset Candidate Retrieval"]
    CG[("Compatibility Graph")] --> CR --> CS["Spatial Constraint Solver"]
    ML & OM[("Occupancy and Height Map")] --> CS
    CS --> D{"Gültige Platzierung?"}
    D -->|Ja| AM["Map Assembler"]
    D -->|Nein| B["Alternativen und lokales Backtracking"]
    B --> V{"Lösbar?"}
    V -->|Ja| CS
    V -->|Nein| X["Ursache prüfen: Layout oder echte Asset-Lücke"]
    X -->|Layoutproblem| SP
    X -->|Asset fehlt| AR["Asset Generation Request"]
    AR --> AD
    AM & WS[("World State")] --> GP["Gameplay Placement"]
    GP --> LV["Navigation, Kollision, Erreichbarkeit, Gameplay prüfen"]
    LV --> L["Finale Location"]
```

Ein Location Blueprint beschreibt den Zweck und die Geschichte des Ortes, Region/Biom/Kultur, Topologie, Räume, Verbindungen, Zugang, gewünschte Objekte, Gameplay-Zonen und Capabilities. Der LLM-Agent erzeugt nicht die Koordinaten jedes einzelnen Tiles.

### 10.1 Fünf Ebenen eines Ortes

1. Narrative Ebene: Zweck, Geschichte, Atmosphäre und Bedeutung.
2. Strukturelle Ebene: Zonen, Geometrie, Zugänge, Wege, Gebäude, Höhe.
3. Asset-Ebene: Anforderungen, kompatible IDs, fehlende Assets.
4. Komposition: Solver platziert Terrain, Tiles, Objekte und Dekoration.
5. Gameplay: NPCs, Monster, Items, Rätsel, Trigger, Navigation, Kollision.

### 10.2 Beispiel: Friedhof

```mermaid
flowchart LR
    B["Blueprint: verlassener Friedhof"] --> S["Layout mit Wegen und Eingang"]
    S --> F["Zaunumrandung: gerade, Ecke, Tor"]
    S --> G["Gräber auf geeigneter Bodenfläche"]
    S --> T["Bäume mit Überdeckungsregeln"]
    F & G & T --> V["Spatial und Navigation Validator"]
    V --> M["Spielbare Location"]
```

Der Zaun wird entlang der geplanten Umrandung aus Sockets zusammengesetzt, Gräber werden außerhalb der Wege platziert, Baumkronen dürfen Gräber verdecken, aber keine unzulässigen physischen Schnittmengen entstehen. Der Eingang und erforderliche Interaktionspunkte müssen erreichbar bleiben.

### 10.3 Wave Function Collapse als Teilwerkzeug

```mermaid
flowchart TD
    A["Map mit möglichen Tiles je Zelle"] --> B["Zelle mit geringer Entropie wählen"]
    DB[("Lokale Nachbarschaftsregeln")] --> B
    B --> C["Kompatiblen Kandidaten auswählen"] --> D["Constraints propagieren"]
    D --> E{"Widerspruch?"}
    E -->|Ja| R["Backtracking oder Neustart"]
    R --> B
    E -->|Nein| F{"Vollständig?"}
    F -->|Nein| B
    F -->|Ja| G["Globale räumliche Prüfung"]
```

WFC ist ein möglicher Baustein für lokale Tile-Nachbarschaftsregeln. Allein genügt es nicht für Multi-Tile-Assets, Überlappung, Höhen/Support, globale Erreichbarkeit, zusammenhängende Wege oder narrative Auflagen. Ein größerer Constraint Solver kombiniert diese Prüfungen und passende Platzierungsalgorithmen.

## 11. PixelLab und selbstpflegende Asset-Datenbank

```mermaid
flowchart TD
    R["Asset Requirements"] --> F["Filter: Stil, Kultur, Typ, Größe, Geometrie"]
    AD[("Asset Database")] --> F --> S["Semantisches Retrieval und Ranking"]
    S --> D{"Geeignetes Asset vorhanden?"}
    D -->|Ja| U["Asset-ID wiederverwenden"]
    D -->|Anpassbar| T["Zulässige Transformation / Komposition"]
    D -->|Nein| Q["Asset Specification"]
    Q --> C["Cache und in-flight Requests prüfen"]
    C --> B{"Generierungsbudget verfügbar?"}
    B -->|Nein| FB["Fallback oder Aufschub"]
    B -->|Ja| PA["PixelLab Adapter"]
    VC[("Visual Canon und Referenzassets")] --> PA --> PL["PixelLab API"]
    PL --> J["Async Job Queue / Result Retrieval"] --> CU["Asset Curator"]
    Q & AD --> CU
    CU --> V["Asset und Metadaten validieren"]
    V -->|Bestanden| DB["Versioniert registrieren und indexieren"]
    V -->|Fehler| RV["Begrenzte Revision / Quarantäne"]
    DB --> AD & U
    T --> U
```

[PixelLabGateway](../src/server/pixellab/pixellab_gateway.aiml) verarbeitet bereits asynchrone Tileset-Aufträge. [TileTextures](../src/client/world/tile_textures.aiml) registriert die Bilder im AIML-Cache. Die automatische Bestellung weiterer Typen wie Fluganimationen oder Bossphasen bleibt ein Vorschlag. Vor Freigabe prüfen, ob alle benötigten Frames, Stilvorgaben, Kosten und Rechte abgedeckt sind.

### 11.1 Asset Curator Agent

```mermaid
flowchart TD
    A["Generiertes Bild plus ursprüngliche Spezifikation"] --> C["Klasse und vorhandenes Regelwerk suchen"]
    C --> D{"Bekannte Klasse?"}
    D -->|Ja| I["Klassenregeln erben"]
    I --> E["Individuelle Geometrie und Abweichungen analysieren"]
    D -->|Nein| N["Neue Klasse und Regelvorschläge"]
    E & N --> M["Metadaten, Masken, Sockets, Relationen"]
    M --> V["Deterministische Validatoren"] --> U{"Semantische Unsicherheit?"}
    U -->|Ja| L["Gezielte multimodale Prüfung"]
    L -->|Nachprüfung möglich| V
    L -->|Budget erschöpft| Q
    U -->|Nein| P["Database Change Proposal"]
    P --> S["Staging, Impact-Analyse und Regressionstests"] --> OK{"Freigabe?"}
    OK -->|Ja| DB[("Versionierte Asset Registry")]
    OK -->|Nein| Q["Quarantäne oder gezielte Korrektur"]
```

Der Curator klassifiziert das Asset, pflegt biologische und kulturelle Metadaten, Geometrie, Masken, Anschlüsse und Kompatibilitätsregeln. Er erstellt Deltas, keine unkontrollierten Änderungen an allen bestehenden Datensätzen. Bei einem neuen Baum werden z. B. Baumklassenregeln geerbt; nur die konkrete Geometrie wird neu analysiert. Bei einem Zaun-T-Stück werden Sockets und der gemeinsame Anschlusstyp erfasst, Kompatibilitäten daraus abgeleitet.

Drei Aufwandsstufen:

- Visuelle Variante eines bekannten Assets: minimale Analyse, Regeln wiederverwenden.
- Neues Asset in bekannter Klasse: individuelle Geometrie, Sockets und Abweichungen.
- Neue Asset-Klasse: intensive multimodale Analyse und validierte Regelvorschläge.

Bei globalen Regeländerungen auf bestehende Maps/Assets betroffene Inhalte identifizieren und Regressionstests durchführen. Unsichere Eigenschaften, insbesondere Kollisionsmasken, Höhen und Support, dürfen nicht blind aus dem Bild übernommen werden.

### 11.2 Gekoppelte Wissenskreisläufe

```mermaid
flowchart LR
    A["Narrative Creator"] --> B["Canon Validation"] --> WC[("World Canon")]
    WC --> R["Narratives RAG"] --> A --> P["Location, Skill oder Monster Blueprint"]
    P --> AS["Asset Resolver und Solver"] --> PL["PixelLab bei Bedarf"]
    PL --> CU["Asset Curator"] --> V["Räumliche und visuelle Validation"]
    V --> AD[("Asset Database und Spatial Grammar")] --> AS
    AS --> W["Freigegebener Weltinhalt"]
```

Wachstum des Wissens entsteht nicht durch erneutes Modelltraining, sondern durch persistenten, qualitätsgesicherten Ausbau der Registries. Angestrebt ist langfristig weniger externe Neugenerierung je Inhalt, nicht ein garantierter Kostenrückgang.

## 12. Trefferbasiertes Kampfsystem

### 12.1 Aktueller Standard: Modell A

Ein Gegner besitzt drei Treffergrenzen:

- X normale Treffer bis zur Niederlage.
- Y kritische Treffer bis zur Niederlage.
- Z Streiftreffer bis zur Flucht.

[CombatSupplies.apply](../src/shared/combat/combat_state.aiml) verwaltet getrennte Zähler und hat eine besondere Abschlussregel. War der kritische Startwert größer als 1 und steht er jetzt auf 1, besiegt der nächste Treffer den Gegner. Das gilt auch für einen Streiftreffer, selbst wenn er sonst Flucht auslösen würde. Ein Fehlschlag bleibt ohne Wirkung. Bei einem kritischen Startwert von 1 greift diese Zusatzregel nicht.

**Die Reihenfolge zählt.** Bei X = 5, Y = 2 und Z = 4 kann der Gegner nach vier normalen Treffern und anschließend einem kritischen Treffer weiterkämpfen. Trifft der kritische Treffer zuerst, beendet bereits der nächste normale Treffer den Kampf. Das ist durch den [Kampftest](../test/unit/test_combat_state.aiml) abgedeckt und bei der Auslegung von Brand und Mehrfachtreffern zu berücksichtigen.

### 12.2 Alternative: Modell B mit kombinierter Belastung

Normale und kritische Treffer tragen gemeinsam zur Niederlage bei, etwa nach der Formel:

**Belastung = normale Treffer / X + kritische Treffer / Y**

Bei Belastung >= 1 tritt die Niederlage ein. Streiftreffer bleiben in diesem Entwurf separat für die Flucht verantwortlich.

Beispiel mit denselben Grenzwerten: 4/5 + 1/2 = 1,3. Der Gegner wäre besiegt. Für vergleichbare Kampfdauern sollten die Trefferpools voraussichtlich angehoben werden; die geeigneten Werte hängen von Trefferwahrscheinlichkeiten und Kampfverläufen ab. Dies ist ein zu simulierendes Modell und keine beschlossene Umstellung.

```mermaid
flowchart TD
    A["Angriff auf aktives Ziel"] --> H{"Treffer?"}
    H -->|Nein| M["Fehlschlag protokollieren"]
    H -->|Ja| P{"Kampfprofil"}
    P -->|A| F{"Kritisch anfangs über 1 und jetzt genau 1?"}
    F -->|Ja| Z["Niederlage"]
    F -->|Nein| K{"Trefferklasse"}
    K -->|Normal oder kritisch| D["Passenden Vorrat um eins senken"]
    K -->|Streiftreffer| G["Fluchtvorrat um eins senken"]
    D -->|leer| Z
    G -->|leer| Y["Flucht"]
    G -->|Rest| X["Kampf geht weiter"]
    D -->|Rest| X
    P -->|B als Entwurf| B["Gemeinsame Belastung oder separater Fluchtvorrat"]
    B --> E["Ergebnis gemäß Versuchsregeln"]
    X & Y --> V["Ergebnis einmal protokollieren und erlaubte Folgeeffekte prüfen"]
    Z & E --> V
```

### 12.3 Combat Grammar und eventbasierte Skill-Mechanik

Ein Skill wird aus kontrollierbaren, von der Engine unterstützten Mechaniken aufgebaut: **Trigger → Condition → Effect → Modifier**.

| Komponente | Beispiel |
|---|---|
| Trigger | Treffer, normale/kritische Treffer, Streiftreffer, Parade, Ausweichen, Aufprall, Timer |
| Condition | Ziel brennt, Buff vorhanden, Gegner flieht, Trefferfolge erreicht |
| Effect | Buff, Debuff, geänderte Trefferwahrscheinlichkeit, neues Ereignis, Status, Bewegung |
| Modifier | Dauer, Reichweite, Kosten, Cooldown, Stack-Limit, Zielbeschränkung |

Der Agent erzeugt keine beliebigen klassischen HP-Schäden. Er arbeitet mit Trefferereignissen, nachvollziehbaren Zuständen, Wahrscheinlichkeiten und der Combat Grammar. Effektketten müssen eine definierte Ausführungsreihenfolge und Rekursionsgrenzen besitzen.

### 12.4 Brandschaden und thematisch sinnvolle Effekte

```mermaid
flowchart TD
    F["Feuerskill"] --> H["Treffer"] --> B["Status: Brennen"] --> T["Status-Tick"]
    T --> R["Regelbasierte Brandwirkung"]
    R --> P["Option: zusätzliche Trefferereignisse"]
    R --> M["Option: Fluchtdruck erhöhen"]
    R --> V["Option: Trefferanfälligkeit ändern"]
    R --> C["Option: Konzentrationsverlust"]
    P & M & V & C --> S["Combat State"]
    T --> D{"Dauer beendet?"}
    D -->|Nein| T
    D -->|Ja| E["Status entfernen"]
```

Die tatsächliche Abbildung von Feuer/Brand auf das Trefferpoolsystem ist noch offen. Weitere illustrative Ideen: Glutimpuls gewährt bei einem Treffer einen Wärmebuff; Frostbruch erhöht unter definierten Bedingungen die Wahrscheinlichkeit eines kritischen Folgetreffers; Schreckenshall beeinflusst die Fluchtmechanik; Unbeugsam erzeugt nach einem erlittenen Streiftreffer einen defensiven Buff.

**Die Materie eines Skills bleibt über alle Evolutionsstufen erhalten.** Ein Feuerball besteht aus Feuer. Er kann explodieren, eine Brandfläche hinterlassen oder bei einem Treffer einen Wärme-Buff auslösen. Säurebad, Giftschaden und Komet sind für diesen Pfad ausgeschlossen. Auch ein brennender Komet hätte einen anderen Projektilkörper. Die Regel gilt ebenso für Lehren, Ultimates und die zugehörigen Grafiken.

## 13. Skills, sechs Domänen und KI-Neuentdeckung

### 13.1 Verbindliche sechs Skill-Domänen

| Domäne | Mögliche Mechaniken und Interaktionen (Beispiele) |
|---|---|
| Kampfskills | Waffenführung, Konter, Paraden, Nahkampf, Hindernisse durchtrennen |
| Beschwörung | Begleiter, Geister oder Kreaturen; Schalter betätigen, Gebiete erkunden |
| Elementares | Feuer, Wasser, Eis, Erde, Wind; Entzünden, Gefrieren, Umweltinteraktion |
| Glaube | Segnungen, Schutz, Gebete, Wunder, Heiligtümer |
| Okkultes | Rituale, Flüche, verborgene Kräfte, Geister, Siegel |
| Verwandlung | Alternative Körperformen, Bewegung, Schwimmen, Fliegen, besondere Sinne |

Unterkategorien und Beispiele sind Vorschläge. Eine Skill-Definition besitzt möglicherweise eine primäre Domäne für die Statistik und sekundäre Domänen für sinnvolle Überschneidungen. Diese Zuordnung ist noch nicht endgültig beschlossen. Die sechs Hauptdomänen sind festgelegt.

Sinnvolle Kombinationen: Flammenparade (Kampfskill + Elementares), eine Schutztechnik nach einem Konter (Kampfskill + Glaube), Geisterbeschwörung (Beschwörung + Okkultes), Steinhaut (Verwandlung + Elementares). Keine zufällige Vermischung unpassender Effekte.

### 13.2 Statistische Auswahl und kreative Neugenerierung

```mermaid
flowchart TD
    A["Tat, Fund oder vorgegebene Quelle"] --> D["Lernregel der Quelle anwenden"]
    P[("Persönliche Prioritäten")] --> D
    B[("Praxis, Einsichten und Fundgewichte")] & PR[("Progressionsregeln")] --> D
    D --> C["Vorgegebene Schule behalten oder gemäß Quelle wählen"]
    C --> N{"Bewusst neue Fähigkeit?"}
    N -->|Nein| L["Geeignete vorhandene Skills filtern"]
    SD[("Skill Registry")] --> L --> S["Gewichtete Zufallsauswahl"]
    N -->|Ja| G["Skill Creator"]
    S --> Q{"Lernbedingungen und 25er-Grenze erfüllt?"}
    Q -->|Ja| I["Skill lernen oder gewählten Tausch abschließen"]
    Q -->|Nein| H["Bestand behalten oder Tausch anbieten"]
    G --> V["Validation und VFX Pipeline"] --> R["Skill registrieren"] --> SD
    R --> Q
```

Die Auswahl des Bereichs muss von der Poolgröße entkoppelt sein; andernfalls würden neue Skills einer Domäne die ursprüngliche Verteilung ungewollt verändern. Bei Bedarf hierarchisch erst Domäne, dann Seltenheit und dann konkreten geeigneten Skill auswählen. Fallback für leere Pools vorab definieren.

Die [Weltbibel](../data/world/world_bible.yaml) legt sechs Fokuswerte und Parameter für Praxis und Funde zugrunde. Eine passende Tat erhöht Praxis, während die Schule eines Fundstücks gewichtet gewählt wird. Die Regeln mit Zahlenbeispiel stehen in [Kapitel 7 des AIML-Entwurfs](agentic_mmorpg_aiml_implementation.md#7-skills-persönliche-entwicklung-und-lehrer). Eine separate Neuheitsrate pro Schule, Quelle oder Meilenstein ist offen. Sie entscheidet erst nach der Schulwahl über eine neue Variante. Auch bei verbrauchtem Generierungsbudget bleibt die erworbene Einsicht erhalten.

### 13.3 Skill Creator und Skills als strukturierte Entitäten

```mermaid
flowchart TD
    T["Generation Request und Domäne"] --> CB["Context Builder"]
    D[("Domain Registry")] & S[("Ähnliche Skills und Skill Grammar")] --> CB
    C[("Combat Grammar und Balance Rules")] --> CB
    L[("World Canon und kulturelle Tradition")] --> CB
    P[("Player Memory und Präferenzen")] --> CB --> SC["Skill Creator"]
    SC --> BP["Skill Blueprint"] --> SV["Semantic Validator"]
    SV --> MV["Engine Capability und Mechanik prüfen"]
    MV --> BV["Combat Simulation und Balance"] --> VP["VFX Planner"]
    VP --> AR["Asset Resolver"] --> A["Skill Assembly"] --> CU["Skill Curator"]
    CU --> FV["Final Validation"] --> DB[("Versionierte Skill Registry")]
```

| Feld | Inhalt |
|---|---|
| Identität | Skill-ID, Name, Beschreibung, Herkunft, Version, Entdecker, ursprüngliche Materie |
| Domäne | Primäre/optionale zusätzliche Domänen, Seltenheit, Lernregeln |
| Aktivierung | Trigger, Kosten, Cooldown, Ausführungsphasen |
| Targeting | Zieltyp, Reichweite, Wirkungsfläche, Flugbahn, Kollisionsregeln |
| Mechanik | Effektkomponenten, Bedingungen, Trefferauflösung, Buff/Debuff/Status |
| Capabilities | Interaktionen mit Welt, Gegenständen, Rätseln |
| Balance | Grenzen, Trefferwahrscheinlichkeiten, Leistungs- und Simulationsprofil |
| Visuals | Asset-IDs, Icon, Cast-, Projectile-, Impact-, Area-, Status-VFX, Timing |
| Narrative | Lore-, Volks-, Kultur-, Lehrer- und Episodenreferenzen |
| Lernbarkeit | Berechtigte Anwender, Voraussetzungen, statistische Gewichtung |
| Entwicklung | Root-Skill-ID, Parent-ID, Evolutionsstufe, Evolution Delta, Abstammung |

Spieler, Monster, NPCs und Bosse verwenden dieselbe mechanische Skill-Registry mit differenzierten Actor- und Lernregeln. Definition und persönliche Instanz bleiben getrennt.

**Was zu den 25 zählt.** Aktive und passive Kampffähigkeiten aus allen sechs Schulen teilen sich die Grenze. Eine Beschwörung im Kampf, ein Schutzsegen und ein Feuerball belegen je einen Platz. Ein Skill belegt auch als Ultimate oder in einer höheren Stufe nur einen Platz. Bei 25 Kampffähigkeiten kann der Charakter weiterhin Angeln, Schwimmen und Handwerk erlernen.

**Vergessen oder abwählen.** Wer einen Skill vollständig vergisst, verliert dauerhaft die gesamte dafür gesammelte Übung, seine Meisterschaft und alle erreichten Evolutionsstufen. Beim Wiedererlernen beginnt der Skill in der Grundform mit null Übung. Andere Skills bleiben unverändert. Ein belegter Kampfplatz und gegebenenfalls ein Ultimate-Platz werden frei. Bei reiner Ultimate-Abwahl bleibt der Skill mit seinem Fortschritt bis einschließlich IV erhalten und belegt weiterhin seinen bisherigen Platz. Bei voller Belegung schlägt der [AIML-Entwurf](agentic_mmorpg_aiml_implementation.md#74-skills-lernen-und-vergessen) einen freiwilligen Tausch vor.

### 13.4 Kreativität innerhalb von Skill Grammar und Enginefähigkeiten

```mermaid
flowchart TD
    A["Skill Concept"] --> SEM["Thematische Eignung"]
    SEM --> K{"Mechanik bereits ausdrückbar?"}
    K -->|Ja| C["Neuartige Konfiguration oder Komposition"]
    K -->|Nein| P["Mechanic Extension Proposal"]
    P --> E["Engine Capability Check"]
    E -->|Nicht unterstützt| R["Alternative oder zurückstellen"]
    E -->|Unterstützt| V["Mechanik validieren"]
    V --> G[("Skill Grammar")]
    C & V --> F["Skill Validation"]
```

Drei Kreativitätsebenen: Variation einer bestehenden Mechanik, sinnvolle Komposition bestehender Bausteine und echter Vorschlag neuer mechanischer Ausdrucksmittel. Eine vollkommen neue Mechanik ist erst nutzbar, wenn die Engine sie ausdrücken kann. Kreativagenten sollen nicht eigenmächtig neuen ausführbaren Code in den MMO-Server einbringen.

Thematische Zuordnung (Beispiele): Feuer → Brand/Wärme/Panik; Eis → Verlangsamung/Sprödigkeit; Blitz → Unterbrechung/Kette; Gift → verzögerte Schwächung; Schatten → Tarnung/Täuschung. Eine erzählerische Begründung darf die Materie des Basisskills nicht ändern.

### 13.5 VFX und Animationen

```mermaid
flowchart TD
    B["Validierter Skill Blueprint"] --> P["VFX Manifest"] --> A["Asset Resolver"]
    DB[("Asset Database")] --> A --> D{"Grafische Anforderungen erfüllt?"}
    D -->|Exakter Treffer| U["Asset referenzieren"]
    D -->|Anpassbar| C["Recolor, Skalierung oder Komposition"]
    D -->|Nein| PL["PixelLab Provider"]
    VC[("Visual und Cultural Canon")] --> PL --> AC["Asset Curator"]
    AC --> V["VFX und technische Validation"] --> DB
    V & U & C --> S["Skill Assembly"]
    S --> T["Gameplay Timeline Synchronisierung"] --> SV["Finale Skill Validation"]
```

VFX-Klassen: Cast, Projektil, Impact, Area, persistenter Effekt, Status-Effekt, Icon und ggf. Endeffekt. Metadaten: Ursprung/Ankerpunkt, Frames, Frame-Dauer, Loop-Modus, Richtung, Skalierungsbereich, Render Layer, Blend-Modus, Attachment (Actor oder Weltposition), Tags, Animationsereignisse.

Gameplay-Timing bleibt maßgeblich; die Animation stellt die tatsächliche Wirkungsfläche, Trefferzeitpunkte und Dauer korrekt dar. Beispielhafte Timeline: Cast 0–0,5 s; Area und Status 0,5–4,5 s; Endeffekt 4,5–5 s. Das ist nur ein Designbeispiel.

Beschwörung kann zusätzlich vollständige Kreaturen, eigene Trefferpools, Skills, Verhalten, Lebensdauer und Kollisionsregeln erfordern. Verwandlung kann Körperform, Bewegung, Equipment-Kompatibilität, Resistenzen, Capabilities und Kollisionsmasken verändern. Assets müssen mit Volksanatomie und Kultur kompatibel sein.

### 13.6 Asynchrone Neuheit

```mermaid
flowchart LR
    subgraph BG["Hintergrundgenerierung"]
        M["Pool Monitor"] --> SC["Skill Creator"]
        SC --> V["Mechanik und VFX Validation"]
        V --> U[("Freigegebener unentdeckter Skill-Pool")] --> M
    end
    subgraph GAME["Gameplay"]
        E["Learning Event"] --> S["Statistische Auswahl"]
        K[("Bekannte Skills")] & U --> S
        S --> I["Skill-Entdeckung"] --> K
    end
```

Neue Skills können vorab vorbereitet werden, um Wartezeiten durch LLM und PixelLab beim Lernen zu vermeiden. Personalisierung und Zeitpunkt der Freigabe müssen dabei berücksichtigt werden. Glaube könnte an Gottheiten/Orden, Okkultes an Rituale/verborgenes Wissen und Beschwörung an Entitäten gebunden sein; unterschiedliche Kraftquellen sind ein offener Vorschlag.

## 14. Monster, Bosse, NPCs und Items

### 14.1 Monster Registry und Monster Creator

Monster folgen einer vererbbaren Taxonomie: Basisklasse → Familie → Spezies/Typ → Variante (z. B. Untote → Skelett → Krieger → verfluchter Krieger). Der Curator pflegt individuelle Abweichungen und verbindliche Referenzen.

| Feldgruppe | Inhalt |
|---|---|
| Klassifikation | Spezies, Familie, Untertyp, Parent-ID |
| Combat Profile | Normale, kritische, Streiftrefferpools; Verhalten bei Flucht; Resistenzen |
| Bewegung und Raum | Geschwindigkeit, Footprint, Kollision, Höhe |
| Habitat und Ökologie | Biome, Regionen, Population, Tageszeit, Gruppen |
| Verhalten | Aggressiv, territorial, flüchtend, Patrouille, Angriffsmuster |
| Skill-IDs | Angriffe, Status-Effekte, Fähigkeiten |
| Loot-IDs | Ressourcen, Items und Drop-Regeln |
| Visuals | Sprites, Animationen, VFX |
| Lore | Herkunft, Fraktionen, kultureller und narrativer Kontext |

```mermaid
flowchart TD
    E["Encounter Requirement"] & MD[("Monster Registry")] --> R["Monster Resolver"]
    R --> D{"Geeignetes Monster?"}
    D -->|Ja| I["Monster-Instanz"]
    D -->|Nein| MC["Monster / Boss Creator"]
    WC[("World Canon und Ökologie")] --> MC --> B["Monster Blueprint"]
    B --> SR["Skill Resolver"] & AR["Asset Resolver"]
    B --> IR["Item und Loot Resolver"] & BR["Behavior Resolver"]
    SR & AR & IR & BR --> A["Monster Assembly"]
    A --> CU["Monster Curator"] --> V["Combat, Ökologie und Spatial Validation"]
    V --> MD & I
```

Boss-Blueprints erweitern den Ablauf um Phasen, Auslöser, Mechaniken, arenaabhängige Interaktionen, Rewards und besondere Zustände. Die Regeln für Flucht oder Niederlage können bei Bossen explizit abweichen; dies muss in der Combat Grammar zulässig sein.

### 14.2 Encounter Planning

```mermaid
flowchart TD
    LB["Location Blueprint"] --> EP["Encounter Planner"]
    W[("Regional Lore und World State")] --> EP
    E[("Ecology und Difficulty Profiles")] --> EP --> SP["Spawn Profile"]
    SP --> MR["Monster Resolver"] --> G["Gruppenzusammensetzung und Spawnplätze"]
    G --> SV["Räumliche und Erreichbarkeitsprüfung"] --> CV["Combat Simulation"]
    CV --> S["Spawn-Konfiguration"] --> GS["Game Server"] --> W
```

Definition ≠ Instanz. Ein Monster kann mehrfach vorkommen, sofern Habitat, Spawn-Regeln und Population passen. Spawn-Häufigkeit, Monsterfamilie, Seltenheit und Gruppengröße können statistisch gesteuert werden. Weltzustand und mögliche Ressourcenverknappung werden nicht durch freies LLM-Raten bestimmt.

### 14.3 NPCs und Items

NPC Creator verwendet Volk, Kultur, Fraktion, aktuelle Position, Rolle, Beziehungen, Motive, Wissen, Fähigkeiten und Dialoge. NPCs können Lehrer sein, Hinweise geben, Questgeber oder Teil einer Episode sein. Eine gemeinsame Identität verbindet persönliche Episoden. Alle zum NPC gehörenden Informationen bleiben über seine ID auffindbar. Für das Gespräch erhält die KI eine kurze, berechtigte Auswahl mit Quellen. Bestätigte Handlungen aktualisieren die Geschichte und den nächsten Abruf.

Item Creator erzeugt eine strukturierte Definition mit Kategorie, Seltenheit, Material, Rezept-/Herkunftsreferenzen, mechanischen Eigenschaften, Ausrüstungskompatibilität, Capabilities, Loot-Referenzen, visuellen Asset-IDs und Lore. Gegenstände greifen auf die Combat Grammar statt HP-Schäden zurück. Crafting-Varianten und seltene Ressourcen werden später als eigene Definitionen registriert.

```mermaid
flowchart TD
    C["Quest, Location oder Encounter"] --> N["NPC-Anforderung"]
    C --> I["Item-Anforderung"]
    N --> NR["NPC Resolver / Creator"]
    I --> IR["Item Resolver / Creator"]
    CIV[("Civilization Registry")] --> NR & IR
    W[("World Canon und Beziehungen")] --> NR
    MAT[("Material und Recipe Registry")] --> IR
    NR & IR --> A["Asset und Skill Resolver"]
    A --> V["Fachliche Validierung und Curator"] --> DB[("NPC und Item Registry")]
    V --> C
```

## 15. Rätsel und Capability Graph

Ziel sind originale, in die Spielwelt eingebettete Umgebungsrätsel nach dem Genreprinzip klassischer Action-RPGs (Mystic Quest / frühe Mana-Reihe als Inspiration, keine Übernahme bestehender Rätsel, Karten oder Assets). Ein Rätsel entsteht aus Interaktionen von Räumen, Gegenständen, Fähigkeiten, Wissen und Zustandsübergängen.

### 15.1 Puzzle Grammar

- Positionierung: Objekte verschieben, Druckplatten, Gegenstände platzieren.
- Reihenfolge und Orientierung: Statuen, Schalter, Symbole, Spiegel drehen.
- Elemente: entzünden, gefrieren, Wind, Wasserstand und elektrische Interaktion.
- Timing und Umgebung: zeitabhängige Schalter, bewegliche oder veränderliche Räume.
- Beobachtung und Wissen: Landschaftszeichen, Bücher, NPC-Hinweise, Kultur.
- Fähigkeiten und Gegenstände: passende Capabilities oder Artefakte einsetzen.
- Kreaturen: beschwören, locken oder als Interaktionspartner nutzen.

```mermaid
flowchart TD
    C[("World Canon und Kultur")] --> PC["Puzzle Creator"]
    P[("Player Fähigkeiten und Wissen")] & PG[("Puzzle Grammar")] --> PC
    CG[("Capability Graph")] & AD[("Asset, Item und Skill Registry")] --> PC
    PC --> B["Puzzle Blueprint"] --> L["Ort und Spielobjekte"]
    B --> S["Initialzustand und Übergänge"] & R["Erforderliche Capabilities"]
    B --> H["Hinweise und narrative Bedingungen"] & E["Zielzustand und Belohnung"]
    L & S & R & H & E --> A["Puzzle Assembly"]
    A --> V["Puzzle Solver und Validator"] --> CU["Puzzle Curator"]
    CU --> DB[("Puzzle Registry")] & WI["World Integration"]
```

### 15.2 Capabilities statt konkreter Skill-ID

```mermaid
flowchart LR
    F["Feuerball"] & G["Glutimpuls"] & T["Fackel"] --> I["IGNITE"]
    S["Schwert"] & W["Windklinge"] --> C["CUT"]
    N["Naturtechnik"] --> P["CONTROL_VEGETATION"]
    I & C & P --> R["Rankenhindernis"]
    A["Alternativer geheimer Zugang"] & R --> O["Ort erreichen"]
```

Weitere Capability-Beispiele: FREEZE, PUSH, PULL, ILLUMINATE, CONDUCT, REVEAL, GROW, BREAK. Die Capabilities sind definierte semantisch-mechanische Eigenschaften; sie müssen z. B. durch Reichweite, Material, Zieltyp und Stärke präzisiert werden. Nicht jeder Skill benötigt Umweltinteraktionen. Vergisst ein Spieler den Feuerball während einer Quest, kann eine erreichbare Fackel das Entzünden weiterhin ermöglichen. Bei jeder Änderung der Fähigkeiten sollten die offenen Ziele auf solche Alternativen geprüft werden.

Ein Spieler verbrennt Ranken, ein anderer durchtrennt sie und ein dritter findet einen alternativen Zugang. Das ermöglicht individuelle Erlebnisse in einer gemeinsamen Welt.

### 15.3 Beispielrätsel (originär)

Friedhof „Die drei Wächter der Toten“: Drei Fackeln entzünden und die Statue in Richtung der Gruft ausrichten. Hinweis: „Drei Flammen weisen den Toten den Weg. Der Wächter muss ihnen folgen.“

```mermaid
stateDiagram-v2
    [*] --> Verschlossen
    Verschlossen --> Teilaktiviert: Fackeln entzünden
    Teilaktiviert --> Verschlossen: Flammen erlöschen
    Teilaktiviert --> Bereit: Alle drei Fackeln brennen
    Bereit --> Geoeffnet: Statue korrekt ausgerichtet
    Geoeffnet --> [*]
```

Die Grafik verlangt Fackeln, Statue und Tor mit Zustandsvarianten. Der Mechanismus muss auch die Reihenfolge Statue zuerst / Fackeln danach behandeln, wenn das Rätseldesign diese frei zulässt; das vereinfachte Diagramm illustriert einen Lösungsweg. Kulturelle Hinweise und Symbole sollen verständlich vermittelt werden.

### 15.4 Lösbarkeit, Softlocks und Progression

```mermaid
flowchart TD
    B["Puzzle Blueprint"] --> S["Initial State"]
    P[("Erreichbare Spielerfähigkeiten, Items und Wissen")] --> A["Verfügbare Aktionen"]
    C[("Capability Graph und Spatial Grammar")] --> A --> V["State Space Solver"]
    S --> V --> D{"Gültiger Lösungsweg?"}
    D -->|Nein| R["Puzzle Revision"]
    D -->|Ja| L{"Softlock oder unfaire Voraussetzung?"}
    L -->|Ja| R
    L -->|Nein| H["Hinweise, Schwierigkeit und Progression prüfen"]
    R --> B
    H --> DB["Puzzle registrieren"]
```

Der Solver prüft innerhalb des modellierten Zustandsraums erreichbare Aktionen, Kollision und Zugänge, erforderliche Ressourcen, erreichbare Fähigkeiten, Zeitbedingungen und mögliche irreversibel blockierte Zustände. Ein Lösungsweg muss existieren; Hinweise sollen den Weg verständlich machen. Automatische Prüfung ist umso verlässlicher, je formaler und begrenzter die Puzzle Grammar ist. Semantische Hinweise benötigen ggf. eine zusätzliche Prüfung.

### 15.5 Zustands-Scope für gemeinsame Rätsel

| Rätseltyp | Verhalten (Vorschläge) |
|---|---|
| Global | Ein Spieler löst es und schaltet öffentlichen Inhalt frei |
| Wiederholbar | Jeder Spieler bzw. jede Gruppe kann es erneut lösen |
| Episodisch | Persönlicher Questrelevanz- oder Instanzzustand |
| Kooperativ | Mehrere Spieler müssen gemeinsam handeln |

Puzzle Curator registriert abstrahiertes Template, Zustandsgraph, erforderliche Capabilities, Asset-Referenzen, Lösungswege, Schwierigkeitsprofil und Scope. Templates können variiert werden, ohne einzigartige Episoden zu duplizieren.

## 16. Skill Mastery und individuelle Evolution

Ein Skill wird durch Anwendung stärker. Die Entwicklung kann sowohl Stärke, Trefferwahrscheinlichkeiten und Reichweite als auch neue qualitative Mechaniken, Wirkungsfläche und Grafik betreffen.

**Zählweise für den Entwurf.** Die Grundform zählt als Stufe 0. Regulär folgen I bis IV. Die Wahl zum Ultimate eröffnet zusätzlich V und VI. Jede Stufe muss einzeln erlernt werden. Ein Pfad kann früher enden. Mehrere Varianten derselben Stufe sind Alternativen. Übung, ein Lehrerwechsel und grafische Korrekturen verbrauchen keine Stufe und setzen die Zählung auch nicht zurück.

**Ultimate wechseln.** Wer bereits drei Ultimates hat, kann in einem Schritt einen Skill abwählen und einen anderen auswählen. Der neue Ultimate behält seinen eigenen Entwicklungsstand. Beim abgewählten Skill bleiben bis einschließlich IV der gewählte Zweig und seine Effekte erhalten. Auch wer früher wechselt, gewinnt dadurch keine Stufe. Die Auswahl der anderen Skills bleibt unverändert.

### 16.1 Zwei Entwicklungsebenen (Vorschlag)

| Skill Mastery | Skill Evolution |
|---|---|
| Kontinuierliche Progression | Qualitative Veränderung an Meilensteinen |
| Bestehende Parameter innerhalb erlaubter Grenzen verbessern | Neue Mechanik, Interaktion oder grafische Erscheinung |
| Regelbasiert, ohne LLM pro Anwendung | Nur bei Bedarf Kreativagent |
| Persönlicher Trainingsstand | Neue versionierte Variante mit Abstammung |

```mermaid
flowchart TD
    A["Skill wird verwendet"] --> GS["Autoritative Ausführung"] --> E["Usage Event"]
    E --> U["Validierter Usage Tracker"] --> M["Mastery Progression"]
    M --> P[("Persönlicher Skill-Zustand")]
    U --> H[("Skill Usage Profile")]
    M --> D{"Evolution-Meilenstein erreicht?"}
    D -->|Nein| A
    D -->|Ja| L{"Unter der Grenze von IV bzw. VI als Ultimate?"}
    L -->|Nein| A
    L -->|Ja| R["Evolution Request"]
    H & R --> CB["Evolution Context Builder"]
    PM[("Player Memory und akzeptierte Lehren")] --> CB
    GR[("Skill und Evolution Grammar")] --> CB
    WC[("World Canon und kultureller Kontext")] --> CB
    CB --> EA["Skill Evolution Agent"] --> EB["Mechanical und Visual Delta"]
    EB --> V["Materie des Basisskills, Mechanik und Balance prüfen"]
    V --> AU["VFX und Asset Resolver"] --> CU["Skill Curator"]
    CU --> DB[("Global Skill Registry")]
    CU --> W{"Wahl bestätigt, Stand aktuell und nächste Stufe noch erlaubt?"}
    W -->|Ja| I["Persönliche Skill-Variante übernehmen"] --> P --> A
    W -->|Nein| A
```

Praxis-EXP und Online-Zeit-EXP führen kumulativ bei 100, 1.000, 10.000 und 50.000 EXP zu I–IV. Der Nutzungs-Tracker kann relevante Einsätze von absichtlichem Farming unterscheiden. Zeit-EXP gelten für die neun ausgewählten Hotbar-Slots während der Spielsitzung. Raten, V/VI-Schwellen und Fortschritt an der Obergrenze bleiben Balancing-Fragen (siehe [Spielmodi und Progression](agentic_mmorpg_play_modes_and_progression.md)).

### 16.2 Usage Profile statt vollständigem Kampflog

Aggregiert werden u. a. Anzahl der Nutzungen, normale/kritische/Streiftreffer, getroffene Ziele, Gruppengröße, Reichweite, Kampfkontext, Skill-Kombinationen, relevante Umweltinteraktionen und besondere Episoden. Der Agent bekommt diese kompakten Daten und relevante Ereignisse per RAG.

| Verwendung | Mögliche Evolutionsrichtung |
|---|---|
| Häufig gegen Gruppen | Flächenwirkung |
| Häufig gegen einzelne Bosse | Präzision / kritische Treffer |
| Aus großer Distanz | Reichweite / Projektilgeschwindigkeit |
| Häufig für Umweltinteraktion | Erweiterte Capabilities |
| Mit anderen thematisch passenden Fähigkeiten | Synergien |

Erfahrung beeinflusst die Entwicklung, legt sie aber nicht vollständig fest. Lehrpräferenzen, individuelle Geschichte und ggf. Zufall sind weitere Einflüsse.

### 16.3 Feuerball und mehrere Evolutionszweige

```mermaid
flowchart TD
    F["0 · Feuerball"] --> T["I · Stabilere Flugbahn"]
    T --> M["II · Gebündelter Flammenkern"]
    M --> E["III · Explosion beim Aufprall"] & P["III · Durchdringendes Projektil"]
    E --> B["IV · Brandfläche am Einschlagort"]
    E --> W["IV · Wärme-Buff bei einem Treffer"]
    P --> G["IV · Glutspur entlang der Flugbahn"]
    B -->|Als Ultimate trainiert| V["V · Wachsender Feuerring"]
    V -->|Weiter trainiert| VI["VI · Zweite Flammenwelle"]
    V -.->|Abwahl| B
    VI -.->|Abwahl| B
```

Im Beispiel wählt der Spieler auf Stufe IV nach der Explosion entweder die Brandfläche oder den Wärme-Buff. Der gezeigte Ultimate-Zweig baut auf der Brandfläche auf. Wechselt der Spieler auf VI vom Feuerball zum Schutzsegen, behält der Feuerball seine Brandfläche samt passender Grafik. Feuerring und zweite Flammenwelle gehen verloren. Wählt er den Feuerball erneut, beginnt er bei IV und erarbeitet V und VI neu. Auch andere Zweige können sich als Ultimate weiterentwickeln.

Alle Varianten sind Beispiele. Für Explosion und Flammenwellen muss das Trefferpoolmodell festlegen, wie oft jedes Ziel getroffen werden kann. Die VFX müssen zur jeweils aktiven Wirkungsfläche passen.

Weitere Beispiele: Schwerthieb → Rundumtechnik; Wolfsbeschwörung → Begleiter mit verändertem Jagdverhalten; Schutzsegen → Aura; Geisterblick → Erinnerungen wahrnehmen; Verwandlung → neue Sinne oder Bewegung. Ungewöhnliche Entwicklungen brauchen eine thematisch und mechanisch nachvollziehbare Verbindung.

### 16.4 Evolution Grammar, Grafik und Balance

```mermaid
flowchart TD
    E["Evolution Blueprint"] --> M["Mechanical Delta"] & V["Visual Delta"]
    M --> A["Targeting, Area, Projektil, Trigger, Status, Capability"]
    A --> C["Engine Capability Check"] --> S["Kampf- und Synergiesimulation"]
    V --> R["Bestehende Assets und VFX vergleichen"] --> D{"Neue Grafik nötig?"}
    D -->|Nein| U["Referenz, zulässige Skalierung oder Komposition"]
    D -->|Ja| P["Asset Resolver / PixelLab"]
    P --> CU["Asset Curator"]
    U & CU & S --> ASM["Assembly"]
    ASM --> B["Finale Validierung und Registrierung"]
```

Mögliche evolutionäre Parameter: Area (Kreis/Kegel/Linie/Ring), Targeting, Projektilform und Flugbahn, Trefferart, Präzision, Dauer, Trigger, Cooldown, Buffs und Debuffs, Status, Weltinteraktion, Beschwörungs- und Verwandlungsform. Grafische Veränderungen sind nicht zwingend Neugenerierungen. Die sichtbare Fläche und das tatsächliche Gameplay müssen übereinstimmen.

Vor der Freigabe prüfen Simulationen und ein Stärkebudget die Effekte gegen Einzelziele, Gruppen, Bosse und gegebenenfalls im PvP sowie Buff-Ketten und Synergien. Bereits verbreitete Skills werden auch bei später erkannter Überstärke nicht nachträglich abgeschwächt. Eine neue Area-Fähigkeit darf nicht unbegrenzt alle übrigen Eigenschaften erhöhen. Modell A und B sind separat zu balancieren.

### 16.5 Skill Lineage Graph und öffentliche Wissensweitergabe

```mermaid
flowchart TD
    DB[("Globale Basisdefinition: Feuerball")] --> A["Spieler A: eigene Mastery"]
    DB --> B["Spieler B: eigene Mastery"] & C["Spieler C: eigene Mastery"]
    A --> EA["Explosiver Feuerball"]
    B --> EB["Glutfeuerball"]
    C --> EC["Durchdringender Feuerball"]
    EA --> VA["Weitere Variante A"]
    EB --> VB["Weitere Variante B"]
    EA & EB & EC & VA & VB --> R[("Versionierte Skill Registry")]
```

Abstammungsdaten: Skill-ID, Root-ID, Parent-ID, Evolutionsstufe, Entdecker-ID, relevante Erfahrungen und Lehren, Mechanical Delta, Visual Delta, Asset-Referenzen, Validierungsprofil und Versionsstatus. Spieler ändern nicht die globale Definition eines Skills aller anderen Spieler.

Eine Variante kann exklusiv bleiben oder als Lehre anderen zugänglich werden. Die Weitergabe als Entwicklungsweg ist ausdrücklich erwünscht. Ob eine Variante auch direkt von anderen erlernt werden kann und welche Berechtigungen dafür gelten, bleibt offen.

## 17. NPC-Lehrer, Spielerlehren und gemeinsames Wissenssystem

Das Wissen wird über Skills, Crafting und Harvesting gemeinsam modelliert. Seltene NPC-Lehrer eröffnen Richtungen. Spieler können ihre selbst erfahrenen und entwickelten Evolutionswege zur Verfügung stellen. Ein Schüler kann entscheiden, wie stark eine Lehre Einfluss auf seine eigene Entwicklung nimmt.

### 17.1 Teaching Registry und persönliche Gewichtungen

```mermaid
flowchart TD
    N["NPC-Lehrer"] --> L["Teaching Profile"]
    P["Spieler bietet eigenen Evolutionsweg an"] --> TC["Teaching Curator"] --> L
    L --> V["Teaching Validation"] --> TR[("Teaching Registry")]
    TR --> S["Schüler entdeckt / akzeptiert Lehre"]
    S --> W["Persönliche Gewichtung und Einwilligung"]
    W --> PT[("Persönlich akzeptierte Lehren")] --> R["Personal Development RAG"]
    X[("Usage, Crafting und Harvesting Experience")] --> R
    Q[("Quest Experience")] --> R --> CB["Evolution Context Builder"]
    CB --> EA["Passender Evolution Agent"] --> E["Neue individuelle Entwicklung"]
    E --> X & P
```

Teaching Profile: Teaching-ID, Begründer, Ursprungs-/Elternlehre, Domäne/Tätigkeit, Spezialisierung, Entwicklungsphilosophie, bevorzugte mechanische und visuelle Eigenschaften, Grenzen, Voraussetzungen, Referenzentwicklungen, Lore und kultureller Ursprung, Zugangsregeln, Version und Freigabe.

Eine Lehre beschreibt den tatsächlichen Evolutionsweg beziehungsweise Ansatz. Sie ist kein verpflichtender Skilltree und kein automatisches Übertragen des fertigen Skills.

### 17.2 Einfluss mehrerer Lehrer

```mermaid
flowchart TD
    A["NPC-Lehre: Explosion"] --> R["Teaching Influence Resolver"]
    B["Spielerlehre: nachwirkender Brand"] & C["Spielerlehre: Durchdringung"] --> R
    W[("Explizite persönliche Gewichtungen")] & U[("Nutzungserfahrung")] --> R
    Q[("Relevante Quest-Erfahrungen")] & Z["Optionaler Zufallsanteil"] --> R
    R --> EC["Kontext mit relevanten kompatiblen Lehreinflüssen"]
    EC --> EA["Evolution Agent"] --> V["Themen- und Mechanikvalidierung"]
    V --> S["Eigenständige Entwicklung"]
```

Ein Spieler, der einer Explosionslehre folgt und eine Brand-Lehre teilweise berücksichtigt, könnte einen explosiven Feuerball mit kurzzeitig brennender Fläche entwickeln. Das ist nur ein Beispiel: Gewichte beeinflussen eine Richtung, garantieren keine konkrete Ausprägung. Widersprüchliche Lehren und mechanische Grenzen werden berücksichtigt.

Die Gewichtung der Lehren, Wechselmöglichkeiten, Kosten, Verfügbarkeit, Voraussetzungen für Lehrer und mögliche Obergrenzen sind offen.

### 17.3 Weitergabe, Schulen und Provenienz

```mermaid
flowchart TD
    A["NPC: ursprüngliche Feuerlehre"] --> B["Spieler A: Explosionslehre"]
    A --> C["Spieler B: Präzisionslehre"]
    B --> D["Spieler C: Vulkanische Lehre"] & E["Spieler D: Glutexplosion"]
    C --> F["Spieler E: Flammenlanze"]
    E & F --> G["Spieler F: Flammenfeld"]
```

Der Teaching Lineage Graph ist mit Skill-, Crafting- und Harvesting-Lineages verknüpft. So lassen sich Schulen, Wissensweitergabe, Entdecker und individuelle Weiterentwicklungen über die Lebensdauer des Spiels nachvollziehen.

### 17.4 Gilden als Wissenszentren

```mermaid
flowchart TD
    M["Gildenmitglieder"] --> S["Skills und technische Entdeckungen"]
    M --> C["Crafting-Techniken"] & H["Harvesting-Techniken"] & N["NPC-Lehren"]
    S & C & H & N --> G[("Guild Knowledge Repository")]
    G --> T["Guild Teaching Profiles"]
    T -->|Mitglieder| P["Schüler"]
    T -->|Falls freigegeben extern| P
    P --> E["Eigene Entwicklungen"] --> G
```

Gilden können Schulen und eine Wissensidentität entwickeln. Wissen kann öffentlich, nur für Mitglieder oder unter vereinbarten Bedingungen weitergegeben werden, sofern diese Zugangs- bzw. Handelsregeln später beschlossen werden. Die Registry muss zwischen zugänglicher Lehre und bloßer Existenz einer privaten Lehre unterscheiden.

## 18. Crafting und Harvesting

### 18.1 Crafting-Lifecycle

Unterscheide Rezept, Material, Herstellungstechnik, persönliche Mastery und konkret erzeugtes Item. Ein Rezept bestimmt Anforderungen; die persönliche Technik kann Eigenschaften und Herstellungsoptionen beeinflussen. Die konkreten Materiallisten, garantierten Tags, zwei trainierten Modelle und der gemeinsame Trainingsslot sind in [Spielmodi und Progression](agentic_mmorpg_play_modes_and_progression.md) festgehalten.

```mermaid
flowchart TD
    Q["Crafting Request"] & RD[("Recipe Registry")] --> RR["Recipe Resolver"]
    MD[("Material Registry")] --> RR --> EX["Autoritative Crafting Execution"]
    PM[("Personal Crafting Mastery")] --> EX
    T[("Erlernte Techniken und Lehren")] --> EX --> I["Gefertigte Item-Instanz"]
    EX --> U["Crafting Usage Event"] --> H[("Crafting Experience")]
    H --> E{"Evolution-Meilenstein?"}
    E -->|Ja| CB["Development Context Builder"]
    TR[("Teaching Registry")] & H --> CB
    CB --> EA["Crafting Evolution Agent"]
    EA --> V["Crafting Grammar, Ökonomie und Balance prüfen"]
    V --> NT["Neue Herstellungstechnik"] --> PM
    NT --> CU["Technique und Teaching Curator"] --> TR
    CU --> CR[("Crafting Technique Registry")]
```

Beispiele: Schmieden → mehrschichtige Klinge; Alchemie → stabilere Wirkstoffverbindung; Schneiderei → flexible Schutzstruktur; Holzverarbeitung → besondere Spannkraft; Gravur → kompatible Runen kombinieren. Dies sind illustrative Berufe und Techniken, kein endgültiges Berufssystem.

Zwei Spieler können aus demselben Rezept und denselben Materialien aufgrund unterschiedlicher evolvierter Techniken verschiedene Items erhalten. Auswirkungen auf Treffermechanik, Progression und Ökonomie müssen überprüft werden.

### 18.2 Harvesting-Lifecycle

Ressourcen können vorübergehend knapp werden. Jede abbaubare Quelle muss sich wieder erneuern können. Als Vorschlag zählt dafür aktive Spielzeit in der Welt. Die genaue Dauer bleibt offen.

```mermaid
flowchart TD
    A["Ressource entdecken"] --> EX["Autoritative Harvesting Action"]
    R[("Resource und Material Registry")] & E[("Ecology und World State")] --> EX
    PM[("Personal Harvesting Mastery")] & T[("Erlernte Sammeltechniken")] --> EX
    EX --> H["Harvest Result"] & U["Harvesting Usage Event"]
    H --> Z{"Vorkommen vorübergehend leer?"}
    Z -->|Ja| NXT["Bei weiterer Spielaktivität erneuern"] --> E
    U --> P[("Harvesting Experience")] --> M{"Evolution-Meilenstein?"}
    M -->|Ja| CB["Development Context Builder"]
    T & TR[("Teaching Registry")] & E --> CB
    CB --> EA["Harvesting Evolution Agent"]
    EA --> V["Ökologie, Ressourcen und Balance prüfen"] --> N["Neue Sammeltechnik"]
    N --> PM & CU["Technique und Teaching Curator"]
    CU --> TR & HTR[("Harvesting Technique Registry")]
```

Beispiele: Bergbau → seltene Einschlüsse erkennen; Kräutersammeln → empfindliche Wirkstoffe erhalten; Holzfällerei → besondere Strukturen gewinnen; Angeln → ungewöhnliche Arten gezielt finden; Kristallabbau → Kristalle ohne Strukturverlust extrahieren; Monsterverwertung → seltene Bestandteile unbeschädigt gewinnen.

Ob Materialien selbst dynamisch generierte Eigenschaften erhalten, ist offen. Ressourcen müssen serverseitig verfügbar sein; Harvesting darf nicht durch unkontrollierte Agentenentscheidungen unendliche Ressourcen erzeugen.

### 18.3 Synergien zwischen Skills, Harvesting und Crafting

```mermaid
flowchart LR
    S["Skillevolution"] --> H["Harvesting Capabilities"]
    S --> C["Crafting Capabilities"]
    H --> M["Besondere Materialien"] --> C --> I["Individuelle Items"]
    I --> S --> T[("Teaching Registry")]
    H & C --> T
    T --> P["Andere Spieler und Gilden"] --> S
```

Beispiel: Ein Elementarmagier entwickelt kontrollierte Hitze. Ein Bergarbeiter nutzt sie zum Abbau empfindlicher Kristalle. Ein Schmied entwickelt eine Methode, diese Kristalle in Waffen einzuarbeiten. Eine solche Waffe beeinflusst die Entwicklung eines Kampfskills, sofern die Regeln dies erlauben. Die Gilde dokumentiert die Techniken und lehrt sie. Daraus entsteht eine Wissenswirtschaft zusätzlich zur Material- und Gegenstandswirtschaft.

### 18.4 Gemeinsamer Personal Development Context

```mermaid
flowchart TD
    E[("Player Event Log")] --> MB["Memory Builder"] --> S[("Skill Usage Profile")]
    MB --> C[("Crafting Experience")] & H[("Harvesting Experience")]
    MB --> Q[("Quest Experience")]
    TR[("Teaching Registry")] --> P[("Akzeptierte persönliche Lehren und Gewichte")]
    S & C & H & Q & P --> CB["Development Context Builder"]
    G[("Freigegebenes Guild Knowledge")] & W[("World und Cultural Canon")] --> CB
    CB --> EA["Skill Evolution"] & CE["Crafting Evolution"]
    CB --> HE["Harvesting Evolution"] & ED["Episode Director"]
```

Alle drei Systeme teilen Grundmechanik: **Entdecken → Lernen → Anwenden → Meistern → Weiterentwickeln → Lehren → Andere entwickeln sich weiter.** Sie nutzen aber unterschiedliche Grammars, Simulatoren und Registry-Entitäten. Nur relevante, zugängliche Lehren und kompakte Erfahrung werden in den RAG-Kontext geladen.

## 19. Zusammengeführte Registry- und Regelarchitektur

### 19.1 Logische Registries

```mermaid
flowchart TD
    G["Global Content Registry"] --> A["Asset und Visual Registry"]
    G --> S["Skill und Domain Registry"] & M["Monster und Boss Registry"]
    G --> I["Item, Material und Recipe Registry"]
    G --> L["Location und Portal Registry"] & N["NPC und Civilization Registry"]
    G --> Q["Quest, Episode und Puzzle Registry"]
    G --> O["Clan, Gilde und Fraktion Registry"]
    G --> T["Teaching und Technique Registry"] & B["Behavior Registry"]
    W[("Shared World State")] --> R["Resolver und Context Builder"]
    P[("Player State plus Memory")] --> R
    K[("World, Organization und Development Memory")] & G --> R
    R --> AG["Content und Evolution Agents"] --> CU["Curators und Validation"] --> G
```

Globaler Scope bedeutet nicht automatisch öffentlichen Zugriff. Definitionen, persönliche Entdeckungen, vertrauliches Gildenwissen und öffentlich freigegebene Lehren besitzen getrennte Sichtbarkeitsregeln. Gemeinsame Definitionen werden durch Instanzen referenziert.

### 19.2 Regelwerke

| Regelwerk | Aufgabe |
|---|---|
| Multiverse Canon | Konsistenz zwischen Welten und Portalen |
| World Canon | Geschichte, Lore, tatsächliche Weltfakten |
| Cultural Grammar | Völker, Kultur, Tradition, thematische Bezüge |
| Visual Canon | Stil, Pixelmaß, Palette, kulturelle und regionale Grafik |
| Spatial Grammar | X/Y/Z, Masken, Sockets, Überdeckung, Support, Erreichbarkeit |
| Combat Grammar | Trefferarten, Trefferpools, Flucht, Niederlage, Ereignisse |
| Skill Grammar | Gültige Effektkomponenten und Kombinationen |
| Semantic Grammar | Thematische Plausibilität |
| Skill Evolution Grammar | Unveränderliche Materie, zulässige Folgestufen und Änderungen |
| Puzzle Grammar | Interaktionen, Zustandsübergänge und Rätsellogik |
| Capability Graph | Gemeinsame Interaktionseigenschaften von Skills, Items und Welt |
| Ecology Rules | Monsterpopulationen, Habitate, Ressourcen |
| Behavior Grammar | Kombinierbare NPC-/Monster-Verhaltensbausteine |
| Balance Rules | Stärke, Wahrscheinlichkeiten, Progression, MMO-Fairness |
| Distribution Profiles | Statistische Domänen-, Entdeckungs-, Spawn-Auswahl |
| Character Progression Grammar | Freiheit, Entwicklung und Konsequenzen |
| Crafting Grammar | Rezept-, Material- und Technikkompatibilität |
| Harvesting Grammar | Sammelmechaniken, Ressourcen und Ökologie |
| Teaching Registry / Lineage | Lehren, Einfluss, Herkunft und Wissensweitergabe |

### 19.3 Kontrollierte Integrationspipeline

```mermaid
flowchart TD
    A["Creator oder Evolution Agent"] --> P["Vorschlag mit IDs, Abhängigkeiten und Deltas"]
    P --> S["Staging"] --> V1["Schema, Referenzen, Enginefähigkeiten"]
    S --> V2["Narrative und semantische Prüfung"]
    S --> V3["Spatial und Navigation Solver"] & V4["Combat, Balance und Ökonomie"]
    S --> V5["Quest-Einzigartigkeit, Puzzle-Lösbarkeit"]
    S --> V6["Visueller und kultureller Kontext"]
    V1 & V2 & V3 & V4 & V5 --> G["Freigabegate: alle einschlägigen Prüfungen"]
    V6 --> G --> D{"Bestanden?"}
    D -->|Nein| X["Gezielte Revision, Fallback oder Quarantäne"]
    D -->|Ja| R["Reservierung und Live-Version prüfen"]
    R --> CM["Atomarer Commit über Game Server"]
    CM --> DB[("Versionierte Registry und State")] & EV[("Event Log")]
    EV --> MB["Memory Builder / RAG-Index aktualisieren"]
```

Ein Validator darf keine Freigabe erteilen, wenn ein erforderlicher Validator fehlt oder die verwendete Engine eine Mechanik nicht unterstützt. Simulationen prüfen modellierte Szenarien; sie garantieren unter Laufzeitbedingungen keine absolute Fehlerfreiheit. Global gültige Regeländerungen benötigen Impact-Analyse und Regressionstests. Bei Störungen bleiben bereits gültige Inhalte verfügbar.

### 19.4 Kosten- und Laufzeittrennung

```mermaid
flowchart LR
    subgraph FAST["Game Loop: deterministisch"]
        E["Spieleraktion"] --> GS["Server: Ausführen und validieren"]
        GS --> R["Resultat und Zustandsänderung"] & EV["Kompaktes Ereignis"]
    end
    subgraph SLOW["Hintergrund: agentische Generierung"]
        EV --> Q["Bedarf, Poolgrenzen oder Meilenstein"]
        Q --> TP["Job Queue und Budget Controller"] --> CB["Gezieltes RAG"]
        CB --> AG["Creator / Evolution Agent"]
        AG --> A["Assets und Abhängigkeiten"] --> V["Validation / Curators"]
        V --> ST["Freigabefähiger Inhalt"]
    end
    ST --> GS
```

Der Spieler, der die Generierung beauftragt, trägt die Kosten auch für später gemeinsam genutzte Inhalte. Die freiwillige Vorproduktion im Leerlauf nutzt nur ein separat freigegebenes Gratiskontingent oder lokale Bausteine. Die Zahlung erzeugt keinen persönlichen Fortschritt. Der Charakter muss alle Fähigkeiten, Belohnungen und Freischaltungen erspielen. Die Wiederverwendung freigegebener Inhalte erfordert keinen neuen Auftrag. Normale Aktionen wie Schläge, Sammeln oder Loot-Würfe laufen ohne LLM.

## 20. Risiken und offene Entscheidungen

**Was zuerst geklärt werden sollte.** Eine Weltänderung kann gleichzeitig eine persönliche Geschichte, ein Rätsel, den Zugang zu einer Ressource und eine Lehre betreffen. Die teuersten Fehler werden erst sichtbar, wenn eine zweite Person handelt oder der Server zwischen zwei Schritten ausfällt. Abschnitt 20.2 hält die Spielregeln fest. Die Testfälle und technischen Lösungswege sind Vorschläge.

### 20.1 Die Mine am Nordausgang

A nimmt die Suche nach einer verschwundenen Schichtleiterin an. B übernimmt eine eigene Quest zur Herkunft des Erzes. Beide betreten dieselbe Mine. B öffnet das Tor, während A noch den Schlüssel sucht. Wer jetzt nur das Ziel „Tor öffnen“ prüft, blockiert A. Wer stattdessen jeder Person ein eigenes Tor zeigt, schwächt die gemeinsame Welt.

**Vorschlag.** Den offenen Zugang als öffentliche Tatsache speichern. A kann den Schlüssel als Hinweis auf die Schichtleiterin nutzen und der Spur im Stollen folgen. Die persönliche Entscheidung über die Rettung bleibt bei A. Wenn die Handlung selbst wesentlich war, liefert die Episode eine gleichwertige Aufgabe. Den Zugang durch ein offenes Tor erhält jeder Berechtigte. Die Belohnung für das Öffnen gibt es nur nach der vorher festgelegten Beteiligungsregel.

```mermaid
flowchart TD
    E["Öffentliche Änderung beantragt"] --> D["Betroffene aktive Ziele über Referenzen finden"]
    D --> V{"Bleibt jedes Ziel erreichbar?"}
    V -->|Ja| R["Version und Rechte erneut prüfen"]
    V -->|Nein| A{"Geprüfter Ersatzweg vorhanden?"}
    A -->|Ja| P["Anpassung je betroffener Episode vorbereiten"]
    P --> R
    A -->|Nein| H["Änderung aufschieben oder auf persönliche Folge begrenzen"]
    R -->|Stand geändert| D
    R -->|Stand aktuell| C["Entscheidung und betroffene Zielversionen gemeinsam sichern"]
    C --> O["Öffentlichen Zustand und private Folgen getrennt ausliefern"]
```

Für wiederholte Konflikte gilt eine feste Zahl von Versuchen. Danach bleibt der letzte gültige Zustand bestehen. Eine öffentliche Änderung kann im Hintergrund vorbereitet werden. Vor Veröffentlichung müssen Rechte, betroffene Abhängigkeiten und Versionen noch stimmen.

### 20.2 Entscheidungen vor dem ersten Mehrspielertest

| Nr. | Thema | Spielregel | Beispiel für einen Test |
|---:|---|---|---|
| 1 | Königreiche | Spieler dürfen kein Königreich dauerhaft zerstören oder übernehmen. | Eine siegreiche Gilde darf das Reich weder auflösen noch dauerhaft an sich reißen. |
| 2 | Wichtige NPCs | Auch zentrale Figuren können endgültig sterben. | Der tote König bleibt tot. Eine laufende Quest behält einen Lösungsweg. |
| 3 | Abwesenheit | Nur das Mitwirken anderer Spieler entwickelt die Welt weiter. Vorerst gibt es kein Altern. | Ohne Spielerhandlung bleibt die Welt unverändert. Öffnet B ein Tor, sieht A es bei der Rückkehr offen. |
| 4 | Questvergabe | Erst die Annahme verbraucht eine individuelle Quest. | Ablehnung lässt sie frei. Bei zwei gleichzeitigen Annahmen gewinnt genau eine. |
| 5 | Skill-Evolution | Die Materie des Basisskills bleibt erhalten. | Explosion erlauben, Säurebad und Komet auch auf VI ablehnen. |
| 6 | Persönliche Entwicklung | Maximal 25 kampfrelevante Skills gleichzeitig. Crafting und mechanische Skills sind unbegrenzt. Vollständiges Vergessen löscht den gesamten Übungsfortschritt des Skills. | Einen Feuerball auf IV vergessen und erneut lernen. Er beginnt auf Stufe 0 mit null Übung. |
| 7 | Gründungen | Spieler können ausschließlich Gilden gründen. | Gilde zulassen, Gründung einer Religion, Magieschule oder eines Königreichs ablehnen. Lehrpfade bleiben möglich. |
| 8 | Rohstoffe | Ressourcen können sich nie dauerhaft erschöpfen. | Nach vollständigem Abbau wird die Quelle wieder nutzbar. |
| 9 | Weltenwechsel | Alle Gegenstände, Fähigkeiten und Währungen reisen mit. | Nach einem Verbindungsabbruch fehlen weder Items noch Guthaben. Es gibt keine Kopien. |
| 10 | Generierungskosten | Der beauftragende Spieler zahlt, auch wenn andere das Ergebnis nutzen. | A bezahlt die Generierung einer Mine. B betritt sie ohne weiteren Auftrag. |
| 11 | Verbreitete Skills | Auch zu starke Skills bleiben nach der Verbreitung unverändert. | Vorab testen. Eine spätere Balancebewertung ändert die gelernte Variante nicht. |
| 12 | Zahlung und Fortschritt | Alles muss erspielt werden. Weitere KI-Aufträge erfüllen keine Spielvoraussetzungen. | Die gleiche Aufgabe erfordert nach mehreren Generierungen weiterhin den gleichen Spielnachweis. |

### 20.3 Entscheidungen zu Balance, Erzählung und Betrieb

| Schwierigkeit | Gefahr im Spiel | Vorschlag und Prüfkriterium |
|---|---|---|
| Modell A oder B, Brand und Flächenwirkung | Ein Brandtick könnte nach einem kritischen Treffer sofort den Kampf entscheiden. | A als Vergleich behalten. Brand zunächst als zeitweiligen Zustand ohne eigenen Treffer testen. Für B dieselben Begegnungen mit beiden Profilen auswerten, etwa Kampfdauer, Fluchtanteil und Einfluss der Trefferreihenfolge. Erst danach Pools ändern. |
| Lernen durch Benutzung | Flächenangriffe mit zehn Zielen liefern zehnmal so viel Übung. Die stärkste Variante wird auch am schnellsten stärker. | Meisterschaft zunächst einmal pro sinnvoller Anwendung begrenzen. Fortschritt pro Spielstunde und Schule mit Einzelziel und Fläche vergleichen. |
| Ultimate jederzeit wechseln | Schneller Wechsel könnte Abklingzeiten zurücksetzen oder alte Kräfte wiederherstellen. | Vorschlag für den Test ist, laufende Abklingzeiten beim Wechsel zu erhalten. Über das Verhalten bereits ausgelöster Projektile, Beschwörungen und Buffs beim Wechsel noch entscheiden. |
| Lehrer, Clans und Gilden | Eine verbreitete Lehre verdrängt andere Wege. Ein Gildenaustritt könnte rückwirkend den Charakter entwerten. | Einfluss freiwillig und begrenzt. Bereits Erlerntes bleibt erhalten, Zugriff auf neue geschützte Lektionen endet. Verfügbare Spezialisierungen, Gebühren und Weitergabe durch Schüler bleiben zu klären. |
| Crafting und Harvesting | Kombinationen aus Ertragsbonus, Zerlegen und Wiederherstellen erzeugen unbegrenzt Material. | Vollständige Produktionsketten samt Nebenprodukten, Verschleiß und Erntezeiten prüfen. Zwei gleichzeitige Nutzer des letzten Vorkommens dürfen die verfügbare Menge zusammen nicht überschreiten. |
| Rätsel, Zufalls-Skills und Kooperation | Es gibt einen theoretischen Lösungsweg, aber nach Verbrauch eines Gegenstands oder Ausstieg des Partners ist er versperrt. | Von jedem erreichbaren Zustand aus Lösung oder fairen Reset nachweisen. Den Verlust eines Gruppenmitglieds, fehlende Schule und erschöpfte Ressourcen mitprüfen. Bei überschrittenem Suchbudget vereinfachen. |
| Völker, Kultur und RAG | Ein Gerücht wird Weltgeschichte. Private Gildeninformationen landen in öffentlicher Grafik. Kulturelle Vorlagen machen alle NPCs gleich. | Bei jeder relevanten Aussage Quelle, Zeitpunkt und Sichtbarkeit speichern. Persönliche Ausnahmen von kulturellen Konventionen erlauben. An PixelLab nur freigegebene visuelle Merkmale senden. |
| Grafik und räumliche Regeln | Ein Bild wirkt korrekt, versperrt aber eine Tür, verdeckt einen Hinweis oder zeigt die falsche Angriffsfläche. | Pro Asset-Version Anschluss, Tragfläche und Erreichbarkeit prüfen. Dieselbe Szene mit Ersatzgrafik testen. Eine Feuerfläche muss mit ihrer tatsächlichen Ausdehnung erkennbar bleiben. |
| Viele neue Bilder | Der Grafikspeicher wächst mit jeder Reise. Automatische Verdrängung aus dem AIML-Cache ist im geprüften Stand offen. | Texturen nach finalem Inhalt wiederverwenden. Bei langen Reisen die Zahl der Registrierungen und den Speicher messen, bei erreichtem Budget auf bestehende Bilder ausweichen. |
| Neue Welten und Portale | Ein abgebrochener Wechsel verdoppelt Inventar oder lässt eine Figur in zwei Welten aktiv. | Heimatwelt, Aufenthaltswelt, Kartenebene und physische Höhe auseinanderhalten. Übergabe mit eindeutiger ID und genau einer zuständigen Welt. Kapazitäten für Königreiche, Einwohner und gleichzeitige Besucher getrennt festlegen. |
| Verbreitete Skills | Ein vorab übersehener Effekt bleibt nach Verbreitung bestehen. | Vor Freigabe alle Trefferarten, Folgeeffekte, Lehrpfade und Kombinationen mit anderen Ultimates testen. Bereits verbreitete Skills behalten ihre Wirkung. |

**Was zuerst gebaut werden sollte, bleibt eine Empfehlung.** Die bestehende Asset Engine, Fokusregeln und Zonenanbindung reichen als Ausgangspunkt für die Mine. Die wichtigsten technischen Risiken sind fehlende Speichersammlungen, ungesicherte Mehrfachschreibvorgänge und die noch lokale Zuordnung von KI-Aufträgen. Der [technische Testablauf](agentic_mmorpg_aiml_implementation.md#122-erster-gemeinsamer-spieltest) beschreibt zwei Clients, Neustart, verlorene Bestätigungen, fehlende Bilder und Rechtewechsel.

Offen bleiben unter anderem die genaue Abgrenzung ähnlicher Episoden, die Beteiligungsregel für Gruppenbelohnungen, die Liste der Völker und Traditionen, PvP, die Zahl der Königreiche und Welten sowie Stil- und Nutzungsrechte neuer Assets.

## 21. End-to-End: Spieler als Mitgestalter

```mermaid
flowchart TD
    A["Spieler wählt Volk und Skill-Prioritäten"] --> E["Einzigartige Episode"]
    E --> L["Neuen Ort oder verborgenes Portal entdecken"]
    L --> W["Gemeinsame Welt freischalten"]
    E --> R["Rätsel, Monster, Items, Ressourcen"]
    R --> S["Neue Skills und Capabilities"] --> M["Trainieren und meistern"]
    M --> V["Persönliche Skill Evolution"]
    V --> C["Crafting und Harvesting Innovation"]
    C & V --> T["Spieler bietet eigene Lehren an"]
    T --> G["Schüler, Clans und Gilden entwickeln Wissen"]
    G & W --> P["Weitere individuelle Episoden"]
    P --> E
    W & G --> CAN[("Weltgeschichte und öffentliche Registries")]
    CAN --> E
```

**Das Ziel ist ein MMORPG mit einer noch nicht fertig geschriebenen Geschichte:** Individuelle Episoden, nachvollziehbare Magie und Techniken, gemeinsame räumliche Entdeckungen, kulturell stimmige Inhalte, faire Progression und persistent wachsendes Wissen. Kreative Entscheidungen kommen von Spielern und KI-Agenten; die regelbasierte Spielwelt kontrolliert, was tatsächlich möglich ist.
