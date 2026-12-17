# Agentisches MMORPG – Architektur und Datenflüsse

**Stand:** 17.12.2026 · Konzeptentwurf v0.1  
**Grundlage:** Konsolidierung des bisherigen Designgesprächs. Keine Implementierung, keine Python-Prototypen und keine festgelegte Engine oder Datenbanktechnologie.

> **Leitidee:** Ein persistentes, gemeinsames MMORPG, in dem jeder Spieler seine eigene Episode erlebt, die Spieler aber gemeinsam eine erweiterbare Welt, ihre Geschichte, ihre Techniken und ihre Entdeckungen gestalten.

## 1. Anforderungen und Designprinzipien

### 1.1 Festgelegte Anforderungen

- Die KI generiert Inhalte für Orte, NPCs, Quests, Gegenstände, Monster, Bosse, Skills und Rätsel.
- Es gibt eine gemeinsame persistente MMORPG-Welt. Durch Spieler freigeschaltete öffentliche Inhalte können auch andere Spieler erleben oder betreten.
- Individuelle Quests und Episoden sollen nicht doppelt vergeben oder als bloß umformulierte Wiederholung erzeugt werden. Standardquests dürfen wiederholbar sein.
- Einzelne Welten haben endliche geografische und politische Kapazitäten; Portale verbinden verschiedene Welten.
- Spieler wählen ihr Volk. Kultur und Volk beeinflussen Storytelling und grafische Generierung.
- Clans und Gilden sind soziale Strukturen, die bei der Generierung berücksichtigt werden.
- Die Charakterentwicklung ergibt sich aus angenommenen Quests, persönlichen Entscheidungen, Erfahrungen und der Priorisierung der Skill-Domänen.
- Sechs Skill-Domänen: **Kampfskills, Beschwörung, Elementares, Glaube, Okkultes, Verwandlung.**
- Statistische Skill-Verteilungen bleiben erhalten; die KI soll darüber hinaus neue, thematisch sinnvolle Skills erfinden.
- Skills werden durch Benutzung stärker und können sich mechanisch und grafisch weiterentwickeln (z. B. Feuerball erhält eine Explosion und eine veränderte Wirkungsfläche).
- NPC-Lehrer können eine Entwicklungsrichtung vorgeben. Spieler können ihre eigenen Evolutionswege lehren; Schüler entscheiden über die Stärke des Einflusses. Dasselbe Prinzip gilt für Crafting und Harvesting.
- Kampf basiert auf Trefferarten und Trefferpools, nicht auf einer klassischen Lebenspunkteleiste. Modell A ist der aktuelle Standard, Modell B wird erwogen.
- Assets werden primär aus einer Datenbank wiederverwendet; fehlende Assets und VFX sollen über PixelLab ergänzt werden.
- Die KI pflegt die Asset-Datenbank einschließlich räumlicher Regeln, Anschlussmöglichkeiten und Kompatibilitäten mit.
- RAG sichert narrative und thematische Konsistenz. LLM- und Tokenverbrauch sollen möglichst gering bleiben.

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
    P["Spieler"] --> GS["Autoritativer Game Server"]
    GS --> EV[("Event Log")]
    GS --> WS[("Shared World State")]
    GS --> PS[("Player State")]
    GS --> OS[("Organization State")]
    EV --> MB["Memory Builder"]
    MB --> WM[("World Memory")]
    MB --> PM[("Player Memory")]
    MB --> OM[("Clan und Guild Memory")]
    WM --> CB["Context Builder / RAG"]
    PM --> CB
    OM --> CB
    WS --> CB
    PS --> CB
    OS --> CB
    GD --> CB
    WO --> TP["Task Planner"]
    TP --> CB
    CB --> CG["Spezialisierte Content Agents"]
    CG --> CR["Content Resolution und Assembly"]
    REG[("Content Registry")] <--> CR
    CR --> VL["Validation Layer"]
    VL --> GOV["World und Multiverse Governance"]
    GOV --> CM["Conflict Manager / Transaktion"]
    CM --> GS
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
    CAN[("Canon und Spielregeln")] --> L["Orte"]
    CAN --> N["NPCs und Fraktionen"]
    CAN --> S["Skills"]
    CAN --> M["Monster und Bosse"]
    L --> N
    L --> M
    L --> P["Rätsel"]
    S --> M
    S --> P
    S --> I["Items"]
    M --> I
    N --> Q["Quests"]
    L --> Q
    M --> Q
    I --> Q
    P --> Q
    Q --> E["Episode"]
    S --> V["VFX und Assets"]
    M --> V
    L --> V
    N --> V
    I --> V
    P --> V
```

Zirkuläre Abhängigkeiten (z. B. Skill benötigt Monster, Monster benötigt Skill) werden über Blueprints, reservierte IDs, Abhängigkeitspläne und eine gemeinsame Freigabe aufgelöst. Die Reihenfolge darf nicht zu unendlicher rekursiver Generierung führen.

## 3. Gemeinsamer Content-Lifecycle

Der gleiche logische Ablauf gilt für Assets, Skills, Monster, Items, NPCs, Orte, Rätsel, Quests, Lehren und Techniken.

```mermaid
flowchart TD
    T["Content Requirement"] --> R["Resolver: Suche in Registry"]
    DB[("Vorhandene Definitionen")] --> R
    R --> D{"Passender Inhalt vorhanden?"}
    D -->|Ja| N{"Bewusst neue Variante gewünscht?"}
    D -->|Nein| G["Creator Agent"]
    N -->|Nein| W["Wiederverwenden"]
    N -->|Ja| G
    G --> B["Strukturierter Blueprint"]
    B --> DEP["Abhängigkeiten auflösen"]
    DEP --> A["Assembly"]
    A --> CU["Curator: Metadaten und Regel-Delta"]
    CU --> V["Fachliche Validierung"]
    V --> OK{"Gültig?"}
    OK -->|Nein| REV["Gezielte Revision oder Fallback"]
    REV --> G
    OK -->|Ja| ST["Staging und Commit"]
    ST --> DB
    ST --> INT["Freigegebener Inhalt"]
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
    E[("Event Log")] --> MB["Memory Builder"]
    MB --> WM[("World Memory und Timeline")]
    MB --> PM[("Player Memory")]
    MB --> GM[("Guild und Clan Memory")]
    MB --> GR[("Relationship Graph")]
    MC[("Multiverse Canon")] --> WC[("World Canon")]
    WC --> RL[("Regional und Local Lore")]
    CIV[("Civilization Registry")] --> CB["Context Builder"]
    MC --> CB
    WC --> CB
    RL --> CB
    WM --> CB
    PM --> CB
    GM --> CB
    GR --> CB
    DB[("Strukturierte Content Registry")] --> CB
    WS[("Autoritativer State")] --> CB
    CB --> AG["Aufgabenspezifischer Agent Context"]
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

Die Speicher sind logische Verantwortungsbereiche; es sind noch keine konkreten Datenbanksysteme beschlossen. Semantisches RAG wird mit exakten strukturierten Abfragen und Graph-Retrieval kombiniert. Vektorsuche allein ist keine zuverlässige Quelle für verbindliche Zustände.

### 4.2 Retrieval und Token-Budget

```mermaid
flowchart TD
    T["Task mit Scope und Pflichtinformationen"] --> F["Metadatenfilter und Zugriffsprüfung"]
    F --> X["Exakte ID und State Abfragen"]
    F --> S["Semantisches Retrieval"]
    F --> G["Graphnachbarschaft"]
    X --> R["Relevanzranking"]
    S --> R
    G --> R
    R --> DD["Deduplizierung"]
    DD --> C["Hierarchische Verdichtung"]
    C --> B["Token Budget und Pflichtkontext prüfen"]
    B --> A["Agent Context"]
    A --> O["Strukturierter Output mit Referenzen und Deltas"]
```

Hierarchie: Multiverse → Welt → Region → Ort → Entität. Zusammenfassungen sind Index und Kontextverdichtung, nicht Ersatz für verbindliche Fakten. Jeder Agent lädt nur seine relevante Ebene und benötigte Referenzen.

Token- und Kostensparstrategien:

- Metadatenfilter (World-ID, Region, Kultur, Domäne, Auftrag, Sichtbarkeit) vor Vektorsuche.
- Eindeutige IDs statt wiederholter Vollbeschreibungen; notwendige Fakten werden gezielt dereferenziert.
- Kompakte aggregierte Ereignisprofile statt vollständiger Historien oder Kampfprotokolle.
- Embeddings und visuelle Metadaten einmalig bei Ingestion erstellen, bei Änderungen aktualisieren.
- Kontext-Caching gemeinsamer Regeln, inkrementelle Zusammenfassungen und Delta-Updates.
- Deterministische Suche, Filter, Deduplizierung, Tokenzählung, Statistik und Simulation.
- Modellrouting; aufwendige semantische oder multimodale Analyse nur bei Bedarf.
- Begrenzte Revisionen und gezielte Korrektur fehlerhafter Felder.
- Async-Queues, Hintergrundgenerierung, Wiederverwendung und Provider-Cache.

Illustratives Budget von 4.000 Tokens inklusive Output: Systemregeln 600, Auftrag 400, RAG-Kontext 1.200, strukturierte Fakten 600, Output 1.200. Dies ist ein Beispiel, kein gemessener Optimalwert.

### 4.3 Canon-Freigabe

```mermaid
flowchart TD
    WC[("Verbindlicher Canon")] --> R["RAG Retrieval"]
    R --> A["Content Agent"]
    A --> P["Neue oder referenzierte Fakten"]
    P --> V["Canon Validator"]
    WC --> V
    V --> D{"Kompatibel?"}
    D -->|Bekannt| U["Bestehende IDs referenzieren"]
    D -->|Neu und konsistent| N["Canon Delta vorschlagen"]
    D -->|Widerspruch| C["Gezielte Revision"]
    C --> A
    U --> I["Integration"]
    N --> I
    I --> WC
```

Fakten, Gerüchte, Überzeugungen von NPCs und tatsächliche Spielereignisse sollten unterscheidbar bleiben. Neue Informationen werden nach Prüfung zeitlich und räumlich eingeordnet. Nur freigegebene Fakten gelangen in den verbindlichen Bestand.

## 5. Persistentes MMORPG, Welten und Portale

### 5.1 Geltungsbereiche

```mermaid
flowchart TD
    M["Multiversum"] --> W1["Welt A"]
    M --> W2["Welt B"]
    M --> W3["Welt C"]
    W1 <-->|Portal| W2
    W2 <-->|Portal| W3
    W1 --> K1["Königreich A"]
    W1 --> K2["Königreich B"]
    K1 --> R["Regionen"] --> L["Orte und Dungeons"]
    P1["Spieler A"] --> E1["Episode A"]
    P2["Spieler B"] --> E2["Episode B"]
    E1 --> L
    E2 --> L
```

| Scope | Beispiele |
|---|---|
| Multiversum | Gemeinsame Engine-Regeln, globale Registries, Portalverbindungen |
| Welt | Geografie, politische Struktur, lokale Geschichte, Weltzustand |
| Ort | Zugänge, Rätsel, Encounter, NPCs und öffentliche Veränderungen |
| Organisation | Gildenwissen, Mitgliedschaften, gemeinsame Entdeckungen |
| Spieler | Persönliche Episode, Verständnis, Skill-Mastery, Lehren, Entscheidungen |

Eine Welt ist endlich. Neue Welten können über Portale erschlossen werden, sofern das Gesamtsystem dies erlaubt. Globale Definitionen können wiederverwendbar sein, ohne dass jede Welt dieselbe Kultur oder Geschichte haben muss.

### 5.2 World Governor, Kapazitätsplanung und Portal-Governance

```mermaid
flowchart TD
    E["Episode Director / World Orchestrator"] --> R["Content Request"]
    R --> G["World Governor"]
    C[("World Canon und State")] --> G
    B[("World Capacity Budget")] --> G
    G --> D{"Realisierbar?"}
    D -->|Vorhandenes geeignet| U["Existierenden Ort nutzen"]
    D -->|Freie Kapazität| N["Neuen Ort reservieren"]
    D -->|Keine Kapazität| A["Episode anpassen"]
    D -->|Andere Welt sinnvoll| M["Multiverse Governor"]
    M --> P[("Portal Registry")]
    M --> W["Bestehende oder neue Zielwelt prüfen"]
    W --> I["Kontrollierte Freigabe"]
    U --> I
    N --> I
    A --> E
    I --> S[("Shared World State")]
```

Das Kapazitätsbudget kann u. a. geografische Kartengröße, Zahl von Königreichen, Großstädten, Regionen, Siedlungen, Dungeons und bedeutenden NPCs begrenzen. Keine konkreten Obergrenzen sind entschieden. Die früher beispielhaft genannten Werte (6 Königreiche, 18 Großstädte, 40 Regionen, 120 Dörfer, 250 Dungeons, 5.000 dauerhafte NPCs) sind ausdrücklich keine Vorgaben.

Portalübergänge referenzieren gültige Quell- und Zielorte und Zugangsregeln. Der persistente Player State bleibt über Weltwechsel erhalten; die genaue Regelung von Fortschritt, Handel und Zugang ist offen.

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
    C[("Civilization und Kultur")] --> CB
    O[("Clan, Gilde, Fraktionen")] --> CB
    R[("Episode und Quest Registry")] --> CB
    CB --> ED["Episode Director"]
    ED --> EB["Episode Blueprint"]
    EB --> Q1["Einführung und Entscheidungen"]
    Q1 --> Q2["Entdeckung"]
    Q2 --> Q3["Konflikt und Rätsel"]
    Q3 --> Q4["Entscheidung"]
    Q4 --> Q5["Konsequenz"]
    Q5 --> V["Narrative, Progressions- und Konfliktprüfung"]
    V --> PP["Persönliche Episode registrieren"]
    V --> WP["Öffentliche Weltänderungen vorschlagen"]
```

Der Episode Director kennt Entscheidungen, Beziehungen, bisherige Episoden, relevante kulturelle Hintergründe, Fähigkeiten und aktuelle Weltlage. Vergangene Ereignisse können später erneut als Ursache oder Konsequenz auftreten. Eine Episode besteht aus einem Graphen von Questschritten und möglichen Entscheidungen, nicht zwingend einer linearen Kette.

### 6.1 Quest Fingerprint und Vergabeschutz

```mermaid
flowchart TD
    Q["Quest-Kandidat"] --> F["Fingerprint"]
    F --> N["Narrative Motivation und Struktur"]
    F --> M["Ziele und Mechaniken"]
    F --> E["Entitäten und Orte"]
    F --> D["Entscheidungen und Konsequenzen"]
    N --> U["Uniqueness Validator"]
    M --> U
    E --> U
    D --> U
    DB[("Global Quest Registry")] --> U
    U --> K{"Ausreichend anders?"}
    K -->|Nein| R["Gezielte Überarbeitung"]
    R --> Q
    K -->|Ja| A["Atomare Reservierung und Vergabe"]
    A --> DB
```

Identische Vergaben werden verhindert (eindeutige IDs, atomare Reservierung, normalisierte Fingerprints). Semantische Ähnlichkeit wird zusätzlich strukturell und per Embedding bewertet. Absolute narrative Einzigartigkeit ist nicht beweisbar, insbesondere bei gemeinsamer Wiederverwendung von Mechaniken; die Qualitätsgrenze und Ähnlichkeitsschwelle bleiben zu definieren.

| Questtyp | Wiederholbarkeit |
|---|---|
| Standardquest | Wiederholbar, explizit zulässig |
| Individuelle Quest | Einmalig vergeben |
| Persönliche Episode | Einmalig und spielerbezogen |
| Globale Weltquest | Vorschlag: einmaliges Ereignis mit mehreren Teilnehmern |
| Gruppen-, Clan- oder Gildenquest | Vorschlag: einmalige Episode für eine definierte Gemeinschaft |

### 6.2 Parallelität und Weltkonflikte im MMO

```mermaid
flowchart TD
    A["Episode A"] --> P["World Change Proposal"]
    B["Episode B"] --> P
    C["Episode C"] --> P
    P --> M["Conflict Manager"]
    WS[("Live State mit Versionen")] --> M
    R[("Entity Reservations")] --> M
    E[("Aktive Episoden und Abhängigkeiten")] --> M
    M --> D{"Konflikt?"}
    D -->|Ja| REV["Episode revidieren oder reservieren"]
    REV --> P
    D -->|Nein| T["Atomare Servertransaktion"]
    T --> WS
    T --> EL[("World Event Log")]
    EL --> N["Betroffene Episoden aktualisieren"]
```

Beispiel: Zwei Episoden planen widersprüchliche Ereignisse rund um denselben König. Die Agenten dürfen keine konkurrierenden Änderungen direkt committen. Versionsprüfung, Reservierungen und Abhängigkeitsprüfung verhindern widersprüchliche Fakten. Öffentliche Weltänderungen müssen mit laufenden Episoden vereinbar sein.

Dynamik der Welt (offen): statische Kernwelt, dynamische Städte/Herrscher/Fraktionen oder vollständig emergente Welt mit Untergang und Gründung von Reichen. Bisheriger Vorschlag: dynamische Welt mit geschützten strukturellen Grenzen.

## 7. Völker, Kulturen, Zivilisationen und visuelle Identität

```mermaid
flowchart TD
    M["Multiversum"] --> V["Völker"]
    M --> W["Welten"]
    V --> B["Biologische Profile"]
    V --> C["Kulturen und Traditionen"]
    W --> K["Königreiche"]
    K --> F["Fraktionen und Organisationen"]
    V --> POP["Bevölkerung"]
    C --> POP
    K --> POP
    POP --> N["NPCs"]
    POP --> P["Spieler mit gewähltem Volk"]
    B --> VFX["Grafische und räumliche Kompatibilität"]
    C --> VFX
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
    C[("Civilization Registry")] --> CB["Context Builder"]
    W[("World Canon")] --> CB
    L[("Regional Style")] --> CB
    V[("Visual Canon")] --> CB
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
    A["Charaktererstellung"] --> V["Gewähltes Volk"]
    A --> S["Skill-Prioritäten"]
    V --> PS[("Player State")]
    S --> PS
    PS --> G["Gameplay"]
    G --> Q["Quests annehmen und entscheiden"]
    G --> U["Skills anwenden und entdecken"]
    G --> O["Clan und Gilde"]
    G --> X["Erkunden, Crafting, Harvesting"]
    Q --> EL[("Player Event Log")]
    U --> EL
    O --> EL
    X --> EL
    EL --> PR["Profile Builder"]
    PR --> CI["Emergente Charakteridentität"]
    CI --> PM[("Player Memory")]
    PM --> ED["Episode Director"]
    ED --> G
```

Ausdrückliche Skill-Prioritäten und tatsächlich beobachtetes Verhalten werden separat erfasst. Vergangene Handlungen beeinflussen weitere Angebote, sollen aber keine unausweichliche Charakterklasse oder Gesinnung erzeugen.

### 8.1 Organisationen

| Struktur | Vorläufige Abgrenzung |
|---|---|
| Clan | Spieler-Gemeinschaft, Allianzen, Rivalitäten |
| Gilde | Gemeinsame Interessen, Spezialisierung und Wissensaustausch |
| Fraktion | Politische, religiöse oder gesellschaftliche Organisation |
| Königreich | Territoriale politische Herrschaft |
| Volk | Herkunft / biologische Identität |
| Kultur | Traditionen und historische Prägung |

Die genaue Unterscheidung zwischen spielergegründeten Clans und Gilden bzw. NPC-geführten Organisationen ist offen.

```mermaid
flowchart TD
    P["Spieler"] --> C["Clan"]
    P --> G["Gilde"]
    P --> F["Fraktion"]
    P --> K["Königreich"]
    P --> V["Volk"]
    C --> OR[("Organization Registry")]
    G --> OR
    F --> OR
    OR --> RG[("Social Relationship Graph")]
    OR --> OM[("Organization Memory")]
    OM --> CB["Episode Context"]
    RG --> CB
    PM[("Player Memory")] --> CB
    WC[("World Memory")] --> CB
    CB --> ED["Episode Director"]
    ED --> E1["Persönliche Episode"]
    ED --> E2["Clan oder Gildenepisode"]
    ED --> E3["Globales Ereignis"]
```

Organisation Registry: ID, Gründung, Mitglieder, Rollen, Zugriffsrechte, Besitz, Territorien, Historie, Errungenschaften, Allianzen, Konflikte, visuelle Identität, Wissen und gemeinsame Episoden. Gilden können eine eigene Entwicklungsgeschichte und Schulen ausbilden. Wappen, Banner und Gildenhäuser folgen der normalen Asset-Pipeline.

### 8.2 Charakterfreiheit und Fairness

- Keine fest erzwungene Entwicklungsklasse.
- Prioritäten bleiben von bisherigen Fähigkeiten und Entscheidungen unterscheidbar.
- Kulturelle Freiheit; ein Volk legt nicht die gesamte Geschichte fest.
- Persistente Konsequenzen, aber kein automatisches moralisches Urteil aus Einzelentscheidungen.
- Einzigartige Fähigkeiten dürfen nicht automatisch überlegen sein.
- Gildenwissen und private Player-Memory-Inhalte nur mit der vorgesehenen Zugriffsberechtigung abrufen.

## 9. Asset-Datenbank und visuelles Gedächtnis

Assets sind nicht bloß Bilder, sondern räumlich und semantisch beschriebene Spielbausteine.

### 9.1 Asset-Ingestion und Datenmodell

```mermaid
flowchart TD
    I["Importierte Assets"] --> IN["Asset Ingestion"]
    PG["PixelLab Resultate"] --> IN
    IN --> S[("Asset Storage: Bilddateien und Animationen")]
    IN --> M["Metadaten und Klassifikation"]
    IN --> G["Geometrie, Masken und Sockets"]
    M --> E["Embedding erstellen"]
    G --> V["Technische Validierung"]
    M --> V
    E --> IDX[("Asset Index")]
    V --> IDX
    IDX --> AR["Asset Resolver"]
    S --> AR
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
    A --> F["Footprint: Bodenbelegung"]
    A --> C["Collision Mask"]
    A --> O["Occlusion Mask"]
    A --> U["Overlap Mask"]
    A --> P["Support Mask"]
    A --> Z["Physisches Z-Intervall"]
    A --> D["Render Depth / Sortieranker"]
    A --> K["Ankerpunkt und erlaubte Transformationen"]
    F --> V["Spatial Validator"]
    C --> V
    U --> V
    P --> V
    Z --> V
    O --> R["Renderer"]
    D --> R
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
    LC --> LB["Location Blueprint"]
    LB --> SP["Spatial Planner"]
    SP --> ML["Layout: Zonen, Wege, Höhen, Grenzen"]
    LB --> AP["Asset Planner"]
    ML --> AP
    AP --> CR["Asset Candidate Retrieval"]
    AD[("Asset Database")] --> CR
    CG[("Compatibility Graph")] --> CR
    CR --> CS["Spatial Constraint Solver"]
    ML --> CS
    OM[("Occupancy and Height Map")] --> CS
    CS --> D{"Gültige Platzierung?"}
    D -->|Ja| AM["Map Assembler"]
    D -->|Nein| B["Alternativen und lokales Backtracking"]
    B --> V{"Lösbar?"}
    V -->|Ja| CS
    V -->|Nein| X["Ursache prüfen: Layout oder echte Asset-Lücke"]
    X -->|Layoutproblem| SP
    X -->|Asset fehlt| AR["Asset Generation Request"]
    AR --> AD
    AM --> GP["Gameplay Placement"]
    WS[("World State")] --> GP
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
    F --> V["Spatial und Navigation Validator"]
    G --> V
    T --> V
    V --> M["Spielbare Location"]
```

Der Zaun wird entlang der geplanten Umrandung aus Sockets zusammengesetzt, Gräber werden außerhalb der Wege platziert, Baumkronen dürfen Gräber verdecken, aber keine unzulässigen physischen Schnittmengen entstehen. Der Eingang und erforderliche Interaktionspunkte müssen erreichbar bleiben.

### 10.3 Wave Function Collapse als Teilwerkzeug

```mermaid
flowchart TD
    A["Map mit möglichen Tiles je Zelle"] --> B["Zelle mit geringer Entropie wählen"]
    DB[("Lokale Nachbarschaftsregeln")] --> B
    B --> C["Kompatiblen Kandidaten auswählen"]
    C --> D["Constraints propagieren"]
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
    AD[("Asset Database")] --> F
    F --> S["Semantisches Retrieval und Ranking"]
    S --> D{"Geeignetes Asset vorhanden?"}
    D -->|Ja| U["Asset-ID wiederverwenden"]
    D -->|Anpassbar| T["Zulässige Transformation / Komposition"]
    D -->|Nein| Q["Asset Specification"]
    Q --> C["Cache und in-flight Requests prüfen"]
    C --> B{"Generierungsbudget verfügbar?"}
    B -->|Nein| FB["Fallback oder Aufschub"]
    B -->|Ja| PA["PixelLab Adapter"]
    VC[("Visual Canon und Referenzassets")] --> PA
    PA --> PL["PixelLab API"]
    PL --> J["Async Job Queue / Result Retrieval"]
    J --> CU["Asset Curator"]
    Q --> CU
    AD --> CU
    CU --> V["Asset und Metadaten validieren"]
    V -->|Bestanden| DB["Versioniert registrieren und indexieren"]
    V -->|Fehler| RV["Begrenzte Revision / Quarantäne"]
    DB --> AD
    DB --> U
    T --> U
```

PixelLab ist als externer austauschbarer Asset Provider vorgesehen. Die genaue API, Endpunkte, VFX-Animationsmöglichkeiten, Stilreferenzen, Job-Mechanik, Limits und Qualität müssen vor Implementierung überprüft werden. Die Architektur sieht eine asynchrone Schnittstelle vor und behauptet nicht, dass PixelLab alle Anforderungsarten direkt unterstützt.

### 11.1 Asset Curator Agent

```mermaid
flowchart TD
    A["Generiertes Bild plus ursprüngliche Spezifikation"] --> C["Klasse und vorhandenes Regelwerk suchen"]
    C --> D{"Bekannte Klasse?"}
    D -->|Ja| I["Klassenregeln erben"]
    I --> E["Individuelle Geometrie und Abweichungen analysieren"]
    D -->|Nein| N["Neue Klasse und Regelvorschläge"]
    E --> M["Metadaten, Masken, Sockets, Relationen"]
    N --> M
    M --> V["Deterministische Validatoren"]
    V --> U{"Semantische Unsicherheit?"}
    U -->|Ja| L["Gezielte multimodale Prüfung"]
    L --> V
    U -->|Nein| P["Database Change Proposal"]
    P --> S["Staging, Impact-Analyse und Regressionstests"]
    S --> OK{"Freigabe?"}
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
    A["Narrative Creator"] --> B["Canon Validation"]
    B --> WC[("World Canon")]
    WC --> R["Narratives RAG"]
    R --> A
    A --> P["Location, Skill oder Monster Blueprint"]
    P --> AS["Asset Resolver und Solver"]
    AS --> PL["PixelLab bei Bedarf"]
    PL --> CU["Asset Curator"]
    CU --> V["Räumliche und visuelle Validation"]
    V --> AD[("Asset Database und Spatial Grammar")]
    AD --> AS
    AS --> W["Freigegebener Weltinhalt"]
```

Wachstum des Wissens entsteht nicht durch erneutes Modelltraining, sondern durch persistenten, qualitätsgesicherten Ausbau der Registries. Angestrebt ist langfristig weniger externe Neugenerierung je Inhalt, nicht ein garantierter Kostenrückgang.

## 12. Trefferbasiertes Kampfsystem

### 12.1 Aktueller Standard: Modell A

Ein Gegner besitzt drei Treffergrenzen:

- X normale Treffer bis zur Niederlage.
- Y kritische Treffer bis zur Niederlage.
- Z Streiftreffer bis zur Flucht.

Die Schwellen werden im Modell A getrennt betrachtet. Beispiel: X=5, Y=2, Z=4. Nach vier normalen und einem kritischen Treffer ist der Gegner noch nicht besiegt. Er flieht beim Erreichen der separaten Streiftreffergrenze, sofern er nicht bereits besiegt ist. Die Priorität gleichzeitiger Ereignisse und Sonderfälle sind noch festzulegen.

### 12.2 Alternative: Modell B mit kombinierter Belastung

Normale und kritische Treffer tragen gemeinsam zur Niederlage bei, etwa nach der Formel:

**Belastung = normale Treffer / X + kritische Treffer / Y**

Bei Belastung >= 1 tritt die Niederlage ein. Streiftreffer bleiben in diesem Entwurf separat für die Flucht verantwortlich.

Beispiel mit denselben Grenzwerten: 4/5 + 1/2 = 1,3. Der Gegner wäre besiegt. Für vergleichbare Kampfdauern sollten die Trefferpools voraussichtlich angehoben werden; die geeigneten Werte hängen von Trefferwahrscheinlichkeiten und Kampfverläufen ab. Dies ist ein zu simulierendes Modell und keine beschlossene Umstellung.

```mermaid
flowchart TD
    A["Skill oder Angriff"] --> T["Target Resolution"]
    T --> H["Hit Resolution"]
    H --> MI["Miss"]
    H --> G["Streiftreffer"]
    H --> N["Normaler Treffer"]
    H --> C["Kritischer Treffer"]
    N --> CM{"Combat Profile"}
    C --> CM
    CM -->|A| A1["Unabhängige Schwellen"]
    CM -->|B| B1["Kombinierte Belastung"]
    G --> F1["Fluchtpool"]
    A1 --> E["Outcome Evaluation"]
    B1 --> E
    F1 --> E
    E --> X["Kampfbereit"]
    E --> Y["Flucht"]
    E --> Z["Niederlage"]
    MI --> EV["Combat Events"]
    G --> EV
    N --> EV
    C --> EV
    E --> EV
    EV --> SE["Conditional Skill Effects"]
    SE --> ST["Buffs, Debuffs, Status, Folgeereignisse"]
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
    F["Feuerskill"] --> H["Treffer"]
    H --> B["Status: Brennen"]
    B --> T["Status-Tick"]
    T --> R["Regelbasierte Brandwirkung"]
    R --> P["Option: zusätzliche Trefferereignisse"]
    R --> M["Option: Fluchtdruck erhöhen"]
    R --> V["Option: Trefferanfälligkeit ändern"]
    R --> C["Option: Konzentrationsverlust"]
    P --> S["Combat State"]
    M --> S
    V --> S
    C --> S
    T --> D{"Dauer beendet?"}
    D -->|Nein| T
    D -->|Ja| E["Status entfernen"]
```

Die tatsächliche Abbildung von Feuer/Brand auf das Trefferpoolsystem ist noch offen. Weitere illustrative Ideen: Glutimpuls gewährt bei einem Treffer einen Wärmebuff; Frostbruch erhöht unter definierten Bedingungen die Wahrscheinlichkeit eines kritischen Folgetreffers; Schreckenshall beeinflusst die Fluchtmechanik; Unbeugsam erzeugt nach einem erlittenen Streiftreffer einen defensiven Buff.

Ein „Feuerball mit Giftschaden“ als zufälliger Effektmix passt ausdrücklich nicht zum gewünschten Kreativitätsprinzip. Effekte müssen sich aus Thema, Mechanik und gegebenenfalls Lore sinnvoll ergeben.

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
    A["Skill Learning Event"] --> D["Distribution Resolver"]
    P[("Persönliche Prioritäten")] --> D
    B[("Basisverteilung der sechs Domänen")] --> D
    PR[("Progressionsregeln")] --> D
    D --> C["Domäne gewichtet auswählen"]
    C --> N{"Bewusst neue Fähigkeit?"}
    N -->|Nein| L["Geeignete vorhandene Skills filtern"]
    SD[("Skill Registry")] --> L
    L --> S["Gewichtete Zufallsauswahl"]
    N -->|Ja| G["Skill Creator"]
    S --> I["Spieler lernt Skill"]
    G --> V["Validation und VFX Pipeline"]
    V --> R["Skill registrieren"]
    R --> SD
    R --> I
```

Die Auswahl des Bereichs muss von der Poolgröße entkoppelt sein; andernfalls würden neue Skills einer Domäne die ursprüngliche Verteilung ungewollt verändern. Bei Bedarf hierarchisch erst Domäne, dann Seltenheit und dann konkreten geeigneten Skill auswählen. Fallback für leere Pools vorab definieren.

Die sechs Basiswahrscheinlichkeiten und deren genaue bisherige Modellierung sind noch zu übernehmen. Eine zusätzliche Novelty Probability ermöglicht gezielt neue Skills, auch wenn bereits passende vorhanden sind. Sie könnte pro Domäne, Progressionsstufe oder Situation variieren. Illustration: Bei 15 % Neugenerierung und 100 Events wären unter vereinfachten Bedingungen 15 Neuentdeckungen zu erwarten, nicht garantiert. Konkrete Werte sind nicht entschieden.

### 13.3 Skill Creator und Skills als strukturierte Entitäten

```mermaid
flowchart TD
    T["Generation Request und Domäne"] --> CB["Context Builder"]
    D[("Domain Registry")] --> CB
    S[("Ähnliche Skills und Skill Grammar")] --> CB
    C[("Combat Grammar und Balance Rules")] --> CB
    L[("World Canon und kulturelle Tradition")] --> CB
    P[("Player Memory und Präferenzen")] --> CB
    CB --> SC["Skill Creator"]
    SC --> BP["Skill Blueprint"]
    BP --> SV["Semantic Validator"]
    SV --> MV["Engine Capability und Mechanik prüfen"]
    MV --> BV["Combat Simulation und Balance"]
    BV --> VP["VFX Planner"]
    VP --> AR["Asset Resolver"]
    AR --> A["Skill Assembly"]
    A --> CU["Skill Curator"]
    CU --> FV["Final Validation"]
    FV --> DB[("Versionierte Skill Registry")]
```

| Feld | Inhalt |
|---|---|
| Identität | Skill-ID, Name, Beschreibung, Herkunft, Version, Entdecker |
| Domäne | Primäre/optionale zusätzliche Domänen, Seltenheit, Lernregeln |
| Aktivierung | Trigger, Kosten, Cooldown, Ausführungsphasen |
| Targeting | Zieltyp, Reichweite, Wirkungsfläche, Flugbahn, Kollisionsregeln |
| Mechanik | Effektkomponenten, Bedingungen, Trefferauflösung, Buff/Debuff/Status |
| Capabilities | Interaktionen mit Welt, Gegenständen, Rätseln |
| Balance | Grenzen, Trefferwahrscheinlichkeiten, Leistungs- und Simulationsprofil |
| Visuals | Asset-IDs, Icon, Cast-, Projectile-, Impact-, Area-, Status-VFX, Timing |
| Narrative | Lore-, Volks-, Kultur-, Lehrer- und Episodenreferenzen |
| Lernbarkeit | Berechtigte Anwender, Voraussetzungen, statistische Gewichtung |
| Entwicklung | Root-Skill-ID, Parent-ID, Evolution Delta, Abstammung |

Spieler, Monster, NPCs und Bosse verwenden dieselbe mechanische Skill-Registry mit differenzierten Actor- und Lernregeln. Definition und persönliche Instanz bleiben getrennt.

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
    C --> F["Skill Validation"]
    V --> F
```

Drei Kreativitätsebenen: Variation einer bestehenden Mechanik, sinnvolle Komposition bestehender Bausteine und echter Vorschlag neuer mechanischer Ausdrucksmittel. Eine vollkommen neue Mechanik ist erst nutzbar, wenn die Engine sie ausdrücken kann. Kreativagenten sollen nicht eigenmächtig neuen ausführbaren Code in den MMO-Server einbringen.

Thematische Zuordnung (Beispiele): Feuer → Brand/Wärme/Panik; Eis → Verlangsamung/Sprödigkeit; Blitz → Unterbrechung/Kette; Gift → verzögerte Schwächung; Schatten → Tarnung/Täuschung. Abweichungen brauchen eine nachvollziehbare Begründung.

### 13.5 VFX und Animationen

```mermaid
flowchart TD
    B["Validierter Skill Blueprint"] --> P["VFX Manifest"]
    P --> A["Asset Resolver"]
    DB[("Asset Database")] --> A
    A --> D{"Grafische Anforderungen erfüllt?"}
    D -->|Exakter Treffer| U["Asset referenzieren"]
    D -->|Anpassbar| C["Recolor, Skalierung oder Komposition"]
    D -->|Nein| PL["PixelLab Provider"]
    VC[("Visual und Cultural Canon")] --> PL
    PL --> AC["Asset Curator"]
    AC --> V["VFX und technische Validation"]
    V --> DB
    V --> S["Skill Assembly"]
    U --> S
    C --> S
    S --> T["Gameplay Timeline Synchronisierung"]
    T --> SV["Finale Skill Validation"]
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
        V --> U[("Freigegebener unentdeckter Skill-Pool")]
        U --> M
    end
    subgraph GAME["Gameplay"]
        E["Learning Event"] --> S["Statistische Auswahl"]
        K[("Bekannte Skills")] --> S
        U --> S
        S --> I["Skill-Entdeckung"]
        I --> K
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
    E["Encounter Requirement"] --> R["Monster Resolver"]
    MD[("Monster Registry")] --> R
    R --> D{"Geeignetes Monster?"}
    D -->|Ja| I["Monster-Instanz"]
    D -->|Nein| MC["Monster / Boss Creator"]
    WC[("World Canon und Ökologie")] --> MC
    MC --> B["Monster Blueprint"]
    B --> SR["Skill Resolver"]
    B --> AR["Asset Resolver"]
    B --> IR["Item und Loot Resolver"]
    B --> BR["Behavior Resolver"]
    SR --> A["Monster Assembly"]
    AR --> A
    IR --> A
    BR --> A
    A --> CU["Monster Curator"]
    CU --> V["Combat, Ökologie und Spatial Validation"]
    V --> MD
    V --> I
```

Boss-Blueprints erweitern den Ablauf um Phasen, Auslöser, Mechaniken, arenaabhängige Interaktionen, Rewards und besondere Zustände. Die Regeln für Flucht oder Niederlage können bei Bossen explizit abweichen; dies muss in der Combat Grammar zulässig sein.

### 14.2 Encounter Planning

```mermaid
flowchart TD
    LB["Location Blueprint"] --> EP["Encounter Planner"]
    W[("Regional Lore und World State")] --> EP
    E[("Ecology und Difficulty Profiles")] --> EP
    EP --> SP["Spawn Profile"]
    SP --> MR["Monster Resolver"]
    MR --> G["Gruppenzusammensetzung und Spawnplätze"]
    G --> SV["Räumliche und Erreichbarkeitsprüfung"]
    SV --> CV["Combat Simulation"]
    CV --> S["Spawn-Konfiguration"]
    S --> GS["Game Server"]
    GS --> W
```

Definition ≠ Instanz. Ein Monster kann mehrfach vorkommen, sofern Habitat, Spawn-Regeln und Population passen. Spawn-Häufigkeit, Monsterfamilie, Seltenheit und Gruppengröße können statistisch gesteuert werden. Weltzustand und mögliche Ressourcenverknappung werden nicht durch freies LLM-Raten bestimmt.

### 14.3 NPCs und Items

NPC Creator verwendet Volk, Kultur, Fraktion, aktuelle Position, Rolle, Beziehungen, Motive, Wissen, Fähigkeiten und Dialoge. NPCs können Lehrer sein, Hinweise geben, Questgeber oder Teil einer Episode sein. Eine öffentliche NPC-Identität darf nicht pro Spieler widersprüchlich neu definiert werden; persönliche Beziehungen sind separate Zustände.

Item Creator erzeugt eine strukturierte Definition mit Kategorie, Seltenheit, Material, Rezept-/Herkunftsreferenzen, mechanischen Eigenschaften, Ausrüstungskompatibilität, Capabilities, Loot-Referenzen, visuellen Asset-IDs und Lore. Gegenstände greifen auf die Combat Grammar statt HP-Schäden zurück. Crafting-Varianten und seltene Ressourcen werden später als eigene Definitionen registriert.

```mermaid
flowchart TD
    C["Quest, Location oder Encounter"] --> N["NPC-Anforderung"]
    C --> I["Item-Anforderung"]
    N --> NR["NPC Resolver / Creator"]
    I --> IR["Item Resolver / Creator"]
    CIV[("Civilization Registry")] --> NR
    CIV --> IR
    W[("World Canon und Beziehungen")] --> NR
    MAT[("Material und Recipe Registry")] --> IR
    NR --> A["Asset und Skill Resolver"]
    IR --> A
    A --> V["Fachliche Validierung und Curator"]
    V --> DB[("NPC und Item Registry")]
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
    P[("Player Fähigkeiten und Wissen")] --> PC
    PG[("Puzzle Grammar")] --> PC
    CG[("Capability Graph")] --> PC
    AD[("Asset, Item und Skill Registry")] --> PC
    PC --> B["Puzzle Blueprint"]
    B --> L["Ort und Spielobjekte"]
    B --> S["Initialzustand und Übergänge"]
    B --> R["Erforderliche Capabilities"]
    B --> H["Hinweise und narrative Bedingungen"]
    B --> E["Zielzustand und Belohnung"]
    L --> A["Puzzle Assembly"]
    S --> A
    R --> A
    H --> A
    E --> A
    A --> V["Puzzle Solver und Validator"]
    V --> CU["Puzzle Curator"]
    CU --> DB[("Puzzle Registry")]
    CU --> WI["World Integration"]
```

### 15.2 Capabilities statt konkreter Skill-ID

```mermaid
flowchart LR
    F["Feuerball"] --> I["IGNITE"]
    G["Glutimpuls"] --> I
    T["Fackel"] --> I
    S["Schwert"] --> C["CUT"]
    W["Windklinge"] --> C
    N["Naturtechnik"] --> P["CONTROL_VEGETATION"]
    I --> R["Rankenhindernis"]
    C --> R
    P --> R
    A["Alternativer geheimer Zugang"] --> O["Ort erreichen"]
    R --> O
```

Weitere Capability-Beispiele: FREEZE, PUSH, PULL, ILLUMINATE, CONDUCT, REVEAL, GROW, BREAK. Die Capabilities sind definierte semantisch-mechanische Eigenschaften; sie müssen z. B. durch Reichweite, Material, Zieltyp und Stärke präzisiert werden. Nicht jeder Skill benötigt Umweltinteraktionen. Ein Rätsel sollte nicht auf einen konkreten zufällig erlernten Skill angewiesen sein, sofern es nicht bewusst einen später erreichbaren Progressionspfad definiert.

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
    C[("Capability Graph und Spatial Grammar")] --> A
    A --> V["State Space Solver"]
    S --> V
    V --> D{"Gültiger Lösungsweg?"}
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

### 16.1 Zwei Entwicklungsebenen (Vorschlag)

| Skill Mastery | Skill Evolution |
|---|---|
| Kontinuierliche Progression | Qualitative Veränderung an Meilensteinen |
| Bestehende Parameter innerhalb erlaubter Grenzen verbessern | Neue Mechanik, Interaktion oder grafische Erscheinung |
| Regelbasiert, ohne LLM pro Anwendung | Nur bei Bedarf Kreativagent |
| Persönlicher Trainingsstand | Neue versionierte Variante mit Abstammung |

```mermaid
flowchart TD
    A["Skill wird verwendet"] --> GS["Autoritative Ausführung"]
    GS --> E["Usage Event"]
    E --> U["Validierter Usage Tracker"]
    U --> M["Mastery Progression"]
    M --> P[("Persönlicher Skill-Zustand")]
    U --> H[("Skill Usage Profile")]
    M --> D{"Evolution-Meilenstein erreicht?"}
    D -->|Nein| A
    D -->|Ja| R["Evolution Request"]
    H --> CB["Evolution Context Builder"]
    R --> CB
    PM[("Player Memory und akzeptierte Lehren")] --> CB
    GR[("Skill und Evolution Grammar")] --> CB
    WC[("World Canon und kultureller Kontext")] --> CB
    CB --> EA["Skill Evolution Agent"]
    EA --> EB["Mechanical und Visual Delta"]
    EB --> V["Semantic, Combat und Balance Validation"]
    V --> AU["VFX und Asset Resolver"]
    AU --> CU["Skill Curator"]
    CU --> DB[("Global Skill Registry")]
    CU --> I["Neue persönliche Skill-Variante freigeben"]
    I --> P
    P --> A
```

Der Nutzungs-Tracker kann relevante Einsätze von absichtlichem Farming unterscheiden (z. B. folgenlose Wiederholungen gegen eine Wand). Die konkreten Anti-Farming-Regeln, Mastery-Grenzen, Meilensteine und Häufigkeiten sind offen.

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
    F["Feuerball"] --> T["Trainierter Feuerball"]
    T --> M["Gemeisterter Feuerball"]
    M --> E["Explosiver Feuerball"]
    M --> P["Durchdringender Feuerball"]
    M --> B["Glutfeuerball"]
    M --> W["Flammenkern"]
    E --> E1["Area: Explosion beim Aufprall"]
    P --> P1["Ziele entlang der Flugbahn"]
    B --> B1["Nachwirkender Brandbereich"]
    W --> W1["Treffer erzeugt Wärme-Buff"]
```

Der explosive Feuerball ist ein Kernbeispiel des Nutzers. Er erhält eine veränderte Wirkungsfläche und gegebenenfalls neue Explosion-VFX. Die anderen Zweige sind illustrative Vorschläge, keine fest vorgegebenen Skilltrees. Eine Explosion muss mit dem Trefferpoolmodell und einer klar definierten Trefferauflösung pro Ziel funktionieren.

Weitere Beispiele: Schwerthieb → Rundumtechnik; Wolfsbeschwörung → Begleiter mit verändertem Jagdverhalten; Schutzsegen → Aura; Geisterblick → Erinnerungen wahrnehmen; Verwandlung → neue Sinne oder Bewegung. Ungewöhnliche Entwicklungen brauchen eine thematisch und mechanisch nachvollziehbare Verbindung.

### 16.4 Evolution Grammar, Grafik und Balance

```mermaid
flowchart TD
    E["Evolution Blueprint"] --> M["Mechanical Delta"]
    E --> V["Visual Delta"]
    M --> A["Targeting, Area, Projektil, Trigger, Status, Capability"]
    A --> C["Engine Capability Check"]
    C --> S["Kampf- und Synergiesimulation"]
    V --> R["Bestehende Assets und VFX vergleichen"]
    R --> D{"Neue Grafik nötig?"}
    D -->|Nein| U["Referenz, zulässige Skalierung oder Komposition"]
    D -->|Ja| P["Asset Resolver / PixelLab"]
    P --> CU["Asset Curator"]
    U --> ASM["Assembly"]
    CU --> ASM
    S --> ASM
    ASM --> B["Finale Validierung und Registrierung"]
```

Mögliche evolutionäre Parameter: Area (Kreis/Kegel/Linie/Ring), Targeting, Projektilform und Flugbahn, Trefferart, Präzision, Dauer, Trigger, Cooldown, Buffs und Debuffs, Status, Weltinteraktion, Beschwörungs- und Verwandlungsform. Grafische Veränderungen sind nicht zwingend Neugenerierungen. Die sichtbare Fläche und das tatsächliche Gameplay müssen übereinstimmen.

Ein Power Budget und Simulationen prüfen Einzelziel, Gegnergruppen, Bosse, Buff-Ketten, Synergien und gegebenenfalls PvP. Eine neue Area-Fähigkeit darf nicht unbegrenzt alle übrigen Eigenschaften erhöhen. Modell A und B sind separat zu balancieren.

### 16.5 Skill Lineage Graph und öffentliche Wissensweitergabe

```mermaid
flowchart TD
    DB[("Globale Basisdefinition: Feuerball")] --> A["Spieler A: eigene Mastery"]
    DB --> B["Spieler B: eigene Mastery"]
    DB --> C["Spieler C: eigene Mastery"]
    A --> EA["Explosiver Feuerball"]
    B --> EB["Glutfeuerball"]
    C --> EC["Durchdringender Feuerball"]
    EA --> VA["Weitere Variante A"]
    EB --> VB["Weitere Variante B"]
    EA --> R[("Versionierte Skill Registry")]
    EB --> R
    EC --> R
    VA --> R
    VB --> R
```

Abstammungsdaten: Skill-ID, Root-ID, Parent-ID, Evolutionsgeneration, Entdecker-ID, relevante Erfahrungen und Lehren, Mechanical Delta, Visual Delta, Asset-Referenzen, Validierungsprofil und Versionsstatus. Spieler ändern nicht die globale Definition eines Skills aller anderen Spieler.

Eine Variante kann exklusiv bleiben oder als Lehre anderen zugänglich werden. Die Weitergabe als Entwicklungsweg ist ausdrücklich erwünscht. Ob eine Variante auch direkt von anderen erlernt werden kann und welche Berechtigungen dafür gelten, bleibt offen.

## 17. NPC-Lehrer, Spielerlehren und gemeinsames Wissenssystem

Das Wissen wird über Skills, Crafting und Harvesting gemeinsam modelliert. Seltene NPC-Lehrer eröffnen Richtungen. Spieler können ihre selbst erfahrenen und entwickelten Evolutionswege zur Verfügung stellen. Ein Schüler kann entscheiden, wie stark eine Lehre Einfluss auf seine eigene Entwicklung nimmt.

### 17.1 Teaching Registry und persönliche Gewichtungen

```mermaid
flowchart TD
    N["NPC-Lehrer"] --> L["Teaching Profile"]
    P["Spieler bietet eigenen Evolutionsweg an"] --> TC["Teaching Curator"]
    TC --> L
    L --> V["Teaching Validation"]
    V --> TR[("Teaching Registry")]
    TR --> S["Schüler entdeckt / akzeptiert Lehre"]
    S --> W["Persönliche Gewichtung und Einwilligung"]
    W --> PT[("Persönlich akzeptierte Lehren")]
    PT --> R["Personal Development RAG"]
    X[("Usage, Crafting und Harvesting Experience")] --> R
    Q[("Quest Experience")] --> R
    R --> CB["Evolution Context Builder"]
    CB --> EA["Passender Evolution Agent"]
    EA --> E["Neue individuelle Entwicklung"]
    E --> X
    E --> P
```

Teaching Profile: Teaching-ID, Begründer, Ursprungs-/Elternlehre, Domäne/Tätigkeit, Spezialisierung, Entwicklungsphilosophie, bevorzugte mechanische und visuelle Eigenschaften, Grenzen, Voraussetzungen, Referenzentwicklungen, Lore und kultureller Ursprung, Zugangsregeln, Version und Freigabe.

Eine Lehre beschreibt den tatsächlichen Evolutionsweg beziehungsweise Ansatz. Sie ist kein verpflichtender Skilltree und kein automatisches Übertragen des fertigen Skills.

### 17.2 Einfluss mehrerer Lehrer

```mermaid
flowchart TD
    A["NPC-Lehre: Explosion"] --> R["Teaching Influence Resolver"]
    B["Spielerlehre: nachwirkender Brand"] --> R
    C["Spielerlehre: Durchdringung"] --> R
    W[("Explizite persönliche Gewichtungen")] --> R
    U[("Nutzungserfahrung")] --> R
    Q[("Relevante Quest-Erfahrungen")] --> R
    Z["Optionaler Zufallsanteil"] --> R
    R --> EC["Kontext mit relevanten kompatiblen Lehreinflüssen"]
    EC --> EA["Evolution Agent"]
    EA --> V["Themen- und Mechanikvalidierung"]
    V --> S["Eigenständige Entwicklung"]
```

Ein Spieler, der einer Explosionslehre folgt und eine Brand-Lehre teilweise berücksichtigt, könnte einen explosiven Feuerball mit kurzzeitig brennender Fläche entwickeln. Das ist nur ein Beispiel: Gewichte beeinflussen eine Richtung, garantieren keine konkrete Ausprägung. Widersprüchliche Lehren und mechanische Grenzen werden berücksichtigt.

Die Gewichtung der Lehren, Wechselmöglichkeiten, Kosten, Verfügbarkeit, Voraussetzungen für Lehrer und mögliche Obergrenzen sind offen.

### 17.3 Weitergabe, Schulen und Provenienz

```mermaid
flowchart TD
    A["NPC: ursprüngliche Feuerlehre"] --> B["Spieler A: Explosionslehre"]
    A --> C["Spieler B: Präzisionslehre"]
    B --> D["Spieler C: Vulkanische Lehre"]
    B --> E["Spieler D: Glutexplosion"]
    C --> F["Spieler E: Flammenlanze"]
    E --> G["Spieler F: Flammenfeld"]
    F --> G
```

Der Teaching Lineage Graph ist mit Skill-, Crafting- und Harvesting-Lineages verknüpft. So lassen sich Schulen, Wissensweitergabe, Entdecker und individuelle Weiterentwicklungen über die Lebensdauer des Spiels nachvollziehen.

### 17.4 Gilden als Wissenszentren

```mermaid
flowchart TD
    M["Gildenmitglieder"] --> S["Skills und technische Entdeckungen"]
    M --> C["Crafting-Techniken"]
    M --> H["Harvesting-Techniken"]
    M --> N["NPC-Lehren"]
    S --> G[("Guild Knowledge Repository")]
    C --> G
    H --> G
    N --> G
    G --> T["Guild Teaching Profiles"]
    T -->|Mitglieder| P["Schüler"]
    T -->|Falls freigegeben extern| P
    P --> E["Eigene Entwicklungen"]
    E --> G
```

Gilden können Schulen und eine Wissensidentität entwickeln. Wissen kann öffentlich, nur für Mitglieder oder unter vereinbarten Bedingungen weitergegeben werden, sofern diese Zugangs- bzw. Handelsregeln später beschlossen werden. Die Registry muss zwischen zugänglicher Lehre und bloßer Existenz einer privaten Lehre unterscheiden.

## 18. Crafting und Harvesting

### 18.1 Crafting-Lifecycle

Unterscheide Rezept, Material, Herstellungstechnik, persönliche Mastery und konkret erzeugtes Item. Ein Rezept bestimmt Anforderungen; die persönliche Technik kann Eigenschaften und Herstellungsoptionen beeinflussen.

```mermaid
flowchart TD
    Q["Crafting Request"] --> RR["Recipe Resolver"]
    RD[("Recipe Registry")] --> RR
    MD[("Material Registry")] --> RR
    RR --> EX["Autoritative Crafting Execution"]
    PM[("Personal Crafting Mastery")] --> EX
    T[("Erlernte Techniken und Lehren")] --> EX
    EX --> I["Gefertigte Item-Instanz"]
    EX --> U["Crafting Usage Event"]
    U --> H[("Crafting Experience")]
    H --> E{"Evolution-Meilenstein?"}
    E -->|Ja| CB["Development Context Builder"]
    TR[("Teaching Registry")] --> CB
    H --> CB
    CB --> EA["Crafting Evolution Agent"]
    EA --> V["Crafting Grammar, Ökonomie und Balance prüfen"]
    V --> NT["Neue Herstellungstechnik"]
    NT --> PM
    NT --> CU["Technique und Teaching Curator"]
    CU --> TR
    CU --> CR[("Crafting Technique Registry")]
```

Beispiele: Schmieden → mehrschichtige Klinge; Alchemie → stabilere Wirkstoffverbindung; Schneiderei → flexible Schutzstruktur; Holzverarbeitung → besondere Spannkraft; Gravur → kompatible Runen kombinieren. Dies sind illustrative Berufe und Techniken, kein endgültiges Berufssystem.

Zwei Spieler können aus demselben Rezept und denselben Materialien aufgrund unterschiedlicher evolvierter Techniken verschiedene Items erhalten. Auswirkungen auf Treffermechanik, Progression und Ökonomie müssen überprüft werden.

### 18.2 Harvesting-Lifecycle

```mermaid
flowchart TD
    A["Ressource entdecken"] --> EX["Autoritative Harvesting Action"]
    R[("Resource und Material Registry")] --> EX
    E[("Ecology und World State")] --> EX
    PM[("Personal Harvesting Mastery")] --> EX
    T[("Erlernte Sammeltechniken")] --> EX
    EX --> H["Harvest Result"]
    EX --> U["Harvesting Usage Event"]
    U --> P[("Harvesting Experience")]
    P --> M{"Evolution-Meilenstein?"}
    M -->|Ja| CB["Development Context Builder"]
    T --> CB
    TR[("Teaching Registry")] --> CB
    E --> CB
    CB --> EA["Harvesting Evolution Agent"]
    EA --> V["Ökologie, Ressourcen und Balance prüfen"]
    V --> N["Neue Sammeltechnik"]
    N --> PM
    N --> CU["Technique und Teaching Curator"]
    CU --> TR
    CU --> HTR[("Harvesting Technique Registry")]
```

Beispiele: Bergbau → seltene Einschlüsse erkennen; Kräutersammeln → empfindliche Wirkstoffe erhalten; Holzfällerei → besondere Strukturen gewinnen; Angeln → ungewöhnliche Arten gezielt finden; Kristallabbau → Kristalle ohne Strukturverlust extrahieren; Monsterverwertung → seltene Bestandteile unbeschädigt gewinnen.

Ob Materialien selbst dynamisch generierte Eigenschaften erhalten, ist offen. Ressourcen müssen serverseitig verfügbar sein; Harvesting darf nicht durch unkontrollierte Agentenentscheidungen unendliche Ressourcen erzeugen.

### 18.3 Synergien zwischen Skills, Harvesting und Crafting

```mermaid
flowchart LR
    S["Skillevolution"] --> H["Harvesting Capabilities"]
    S --> C["Crafting Capabilities"]
    H --> M["Besondere Materialien"]
    M --> C
    C --> I["Individuelle Items"]
    I --> S
    S --> T[("Teaching Registry")]
    H --> T
    C --> T
    T --> P["Andere Spieler und Gilden"]
    P --> S
```

Beispiel: Ein Elementarmagier entwickelt kontrollierte Hitze. Ein Bergarbeiter nutzt sie zum Abbau empfindlicher Kristalle. Ein Schmied entwickelt eine Methode, diese Kristalle in Waffen einzuarbeiten. Eine solche Waffe beeinflusst die Entwicklung eines Kampfskills, sofern die Regeln dies erlauben. Die Gilde dokumentiert die Techniken und lehrt sie. Daraus entsteht eine Wissenswirtschaft zusätzlich zur Material- und Gegenstandswirtschaft.

### 18.4 Gemeinsamer Personal Development Context

```mermaid
flowchart TD
    E[("Player Event Log")] --> MB["Memory Builder"]
    MB --> S[("Skill Usage Profile")]
    MB --> C[("Crafting Experience")]
    MB --> H[("Harvesting Experience")]
    MB --> Q[("Quest Experience")]
    TR[("Teaching Registry")] --> P[("Akzeptierte persönliche Lehren und Gewichte")]
    S --> CB["Development Context Builder"]
    C --> CB
    H --> CB
    Q --> CB
    P --> CB
    G[("Freigegebenes Guild Knowledge")] --> CB
    W[("World und Cultural Canon")] --> CB
    CB --> EA["Skill Evolution"]
    CB --> CE["Crafting Evolution"]
    CB --> HE["Harvesting Evolution"]
    CB --> ED["Episode Director"]
```

Alle drei Systeme teilen Grundmechanik: **Entdecken → Lernen → Anwenden → Meistern → Weiterentwickeln → Lehren → Andere entwickeln sich weiter.** Sie nutzen aber unterschiedliche Grammars, Simulatoren und Registry-Entitäten. Nur relevante, zugängliche Lehren und kompakte Erfahrung werden in den RAG-Kontext geladen.

## 19. Zusammengeführte Registry- und Regelarchitektur

### 19.1 Logische Registries

```mermaid
flowchart TD
    G["Global Content Registry"] --> A["Asset und Visual Registry"]
    G --> S["Skill und Domain Registry"]
    G --> M["Monster und Boss Registry"]
    G --> I["Item, Material und Recipe Registry"]
    G --> L["Location und Portal Registry"]
    G --> N["NPC und Civilization Registry"]
    G --> Q["Quest, Episode und Puzzle Registry"]
    G --> O["Clan, Gilde und Fraktion Registry"]
    G --> T["Teaching und Technique Registry"]
    G --> B["Behavior Registry"]
    W[("Shared World State")] --> R["Resolver und Context Builder"]
    P[("Player State plus Memory")] --> R
    K[("World, Organization und Development Memory")] --> R
    G --> R
    R --> AG["Content und Evolution Agents"]
    AG --> CU["Curators und Validation"]
    CU --> G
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
| Skill Evolution Grammar | Zulässige Weiterentwicklungen und Deltas |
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
    P --> S["Staging"]
    S --> V1["Schema, Referenzen, Enginefähigkeiten"]
    S --> V2["Narrative und semantische Prüfung"]
    S --> V3["Spatial und Navigation Solver"]
    S --> V4["Combat, Balance und Ökonomie"]
    S --> V5["Quest-Einzigartigkeit, Puzzle-Lösbarkeit"]
    S --> V6["Visueller und kultureller Kontext"]
    V1 --> G["Freigabegate: alle einschlägigen Prüfungen"]
    V2 --> G
    V3 --> G
    V4 --> G
    V5 --> G
    V6 --> G
    G --> D{"Bestanden?"}
    D -->|Nein| X["Gezielte Revision, Fallback oder Quarantäne"]
    D -->|Ja| R["Reservierung und Live-Version prüfen"]
    R --> CM["Atomarer Commit über Game Server"]
    CM --> DB[("Versionierte Registry und State")]
    CM --> EV[("Event Log")]
    EV --> MB["Memory Builder / RAG-Index aktualisieren"]
```

Ein Validator darf keine Freigabe erteilen, wenn ein erforderlicher Validator fehlt oder die verwendete Engine eine Mechanik nicht unterstützt. Simulationen prüfen modellierte Szenarien; sie garantieren unter Laufzeitbedingungen keine absolute Fehlerfreiheit. Global gültige Regeländerungen benötigen Impact-Analyse und Regressionstests. Bei Störungen bleiben bereits gültige Inhalte verfügbar.

### 19.4 Kosten- und Laufzeittrennung

```mermaid
flowchart LR
    subgraph FAST["Game Loop: deterministisch"]
        E["Spieleraktion"] --> GS["Server: Ausführen und validieren"]
        GS --> R["Resultat und Zustandsänderung"]
        GS --> EV["Kompaktes Ereignis"]
    end
    subgraph SLOW["Hintergrund: agentische Generierung"]
        EV --> Q["Bedarf, Poolgrenzen oder Meilenstein"]
        Q --> TP["Job Queue und Budget Controller"]
        TP --> CB["Gezieltes RAG"]
        CB --> AG["Creator / Evolution Agent"]
        AG --> A["Assets und Abhängigkeiten"]
        A --> V["Validation / Curators"]
        V --> ST["Freigabefähiger Inhalt"]
    end
    ST --> GS
```

Keine LLM-Aufrufe pro Tile, Schlag, normalem Skill-Einsatz, Crafting-Aktion, Loot-Wurf oder Harvesting-Interaktion. Ausnahmen sind bewusst ausgelöste narrative oder kreative Generierungsaufgaben; komplexe externe Generierung kann asynchron vorbereitet werden.

## 20. Offene Architekturentscheidungen und nächste Planungsschritte

| Thema | Aktueller Stand / offene Entscheidung |
|---|---|
| Welterstellung | Hybrid vorgeschlagen; Anteil Vorab- vs. Hintergrund-/Laufzeitgenerierung, Weltgrößen und Kapazitäten festlegen |
| Weltveränderungen | Reichweite dauerhafter Veränderungen, geschützte Kernentitäten, verpasste Inhalte und öffentliche Freigabe |
| Portale | Maximale Weltanzahl, Zugangsregeln, Wiederbesuch, Persistenz und Wechsel |
| Quests | Konkreter Fingerprint, Ähnlichkeitsschwelle, reservierte vs. abgeschlossene Vergabe, Gruppenepisoden |
| Völker | Konkrete Liste, anatomische und mechanische Unterschiede, Kultur-/Magietraditionen |
| Clans und Gilden | Wer darf gründen, Mitgliedschaften, NPC-vorgegebene oder spielergesteuerte Organisationen, Zugang zu Lehren |
| Kampf | Modell A aktuell, Modell B als Option; Fluchtlogik, gemischte Schwellen, Brand, Buffs und Trefferwahrscheinlichkeiten |
| Skill-Statistik | Vorhandene Verteilungen und Priorisierungsregeln für sechs Domänen übernehmen; Neuheitsrate und Fallback definieren |
| Skill-Evolution | Meilensteine, quantitative Mastery, Budget, Anti-Farming, Entscheidung über Evolutionszweig |
| Lehrer | Einflussgewichte, Kombinationen, Wechsel, Zugänge, Lehrkosten, Voraussetzungen, direkte Skill-Weitergabe |
| Crafting/Harvesting | Konkrete Tätigkeiten, Rezepte und Ressourcensystem, dynamische Materialeigenschaften |
| Rätsel | Capability-Typisierung, Scope, Schwierigkeitsprofil, Reset- und Mehrspielerregeln |
| Grafik | Ob Top-down, isometrisch oder frei platziert; Rastergröße, Z-Semantik, Render- und Kollisionsmodell |
| PixelLab | Reale API-Funktionen, Job-Handling, Referenzbilder, VFX/Animationen, Kosten, Nutzungsrechte, Qualitätsprüfung |
| Asset Curator | Genauigkeit automatischer Masken und Sockets, Klassentaxonomie, Unsicherheits- und Freigabeprozess |
| MMO | PvP-Regeln (falls vorgesehen), Fairness, Wirtschaft, Parallelität und Servergrenzen |
| Technische Umsetzung | Keine Engine, Frameworks, Programmiersprache, Datenbank oder konkrete Agenten-API beschlossen |

Vorgeschlagene weitere reine Designarbeit:

1. Terminologie und Scope-/ID-Modell festlegen.
2. Bestehende Kampf- und Skill-Statistik exakt dokumentieren und ihre Ereignisgrammatik definieren.
3. Semantisches Datenmodell der wichtigen Registries und deren Referenzen entwickeln.
4. Spatial Grammar mit konkreten Masken, Socket-Typen und Testfällen (Zaun, Baum, Grabstein, Brücke) präzisieren.
5. Blueprint-Verträge für Location, Quest/Episode, Skill, Monster, Puzzle und Evolution ausarbeiten.
6. RAG-Kontextverträge, Token-Budgets und Freigabezustände festlegen.
7. MMO-Transaktions-, Reservierungs- und Sichtbarkeitsmodell definieren.
8. Erst nach dieser konzeptionellen Phase technische Prototypen und API-Integration planen.

## 21. End-to-End: Spieler als Mitgestalter

```mermaid
flowchart TD
    A["Spieler wählt Volk und Skill-Prioritäten"] --> E["Einzigartige Episode"]
    E --> L["Neuen Ort oder verborgenes Portal entdecken"]
    L --> W["Gemeinsame Welt freischalten"]
    E --> R["Rätsel, Monster, Items, Ressourcen"]
    R --> S["Neue Skills und Capabilities"]
    S --> M["Trainieren und meistern"]
    M --> V["Persönliche Skill Evolution"]
    V --> C["Crafting und Harvesting Innovation"]
    C --> T["Spieler bietet eigene Lehren an"]
    V --> T
    T --> G["Schüler, Clans und Gilden entwickeln Wissen"]
    G --> P["Weitere individuelle Episoden"]
    W --> P
    P --> E
    W --> CAN[("Weltgeschichte und öffentliche Registries")]
    G --> CAN
    CAN --> E
```

**Das Ziel ist ein MMORPG mit einer noch nicht fertig geschriebenen Geschichte:** Individuelle Episoden, nachvollziehbare Magie und Techniken, gemeinsame räumliche Entdeckungen, kulturell stimmige Inhalte, faire Progression und persistent wachsendes Wissen. Kreative Entscheidungen kommen von Spielern und KI-Agenten; die regelbasierte Spielwelt kontrolliert, was tatsächlich möglich ist.
