# Agentisches MMORPG in AIML – technischer Umsetzungsentwurf

**Begleitdokument** zu [Agentic MMORPG Architecture](agentic_mmorpg_architecture.md) und den [zwölf Designfragen](agentic_mmorpg_architecture.md#202-entscheidungen-vor-dem-ersten-mehrspielertest). Ergänzend beschreiben [Serverbedarf und Vorrat](agentic_mmorpg_server_resources.md) sowie [Anbieterwahl und Kontingente](agentic_mmorpg_ai_providers.md) den geplanten Betrieb.

**Stand der Quelltextprüfung** · [the_unknown 7546578](https://github.com/Pymann/the_unknown/tree/75465784f33d566cb6c9b1bb8ba59562190d4277) und [AIML da1a2c8](https://github.com/Pymann/aiml/tree/da1a2c88596b25deb9de69a4579de506672dd8fe) am 17.12.2026. Die AIML-Ausschnitte sind unkompilierte Entwürfe. Neue Models, Operationen und APIs beschreiben Vorschläge. Der installierte Compiler kann vom geprüften Quellstand abweichen.

**Für die erste spielbare Mehrspielerfassung** haben vier Aufgaben Vorrang. [Kapitel 10](#10-datenbanken-und-haltbarkeit) erklärt die Speichergrenzen und [Kapitel 12](#12-migration-projektstruktur-tests) beschreibt den Abnahmetest.

| Reihenfolge | Risiko | Vor der Freigabe zeigen |
|---|---|---|
| 1 | Verlust alter Fakten sowie unvollständige Chronik und Gildenstände | Alle elf unten ermittelten Sammlungen über einen Prozessneustart lesen. Fehlgeschlagene Migrationen lassen das Original intakt. |
| 2 | Halbe Weltänderung, doppelte Vergabe oder Belohnung | Ein Abbruch an jeder Schreibgrenze lässt sich eindeutig auflösen. Derselbe Auftrag hat nach Wiederholung dieselbe Wirkung. |
| 3 | Spieler erhalten fremde Ergebnisse oder bezahlen für fremde Aufträge | Zwei Verbindungen, getrennte Charaktere und Berechtigungen. Abbruch, Neuverbindung und Gildenaustritt gezielt prüfen. |
| 4 | Weltänderungen blockieren laufende Episoden, falsche Grafik signalisiert die Wirkung | Zwei Charaktere besuchen denselben Ort, sehen unterschiedliche Ziele und können sie trotz veränderter Welt abschließen. |

## 1. Leitentscheidung

AIML ist hier die Programmiersprache aus [Pymann/aiml](https://github.com/Pymann/aiml), nicht die XML-Chatbotsprache. Wir nutzen:

- **Models** für serialisierbare, typisierte Daten.
- **Enums** für fest definierte mechanische Vokabulare; dynamische Inhalte über IDs.
- **Interfaces** für Provider und austauschbare Serverdienste.
- **Classgroups** für die Zusammensetzung und Abhängigkeiten der Serverkomponenten.
- **Cascades und Function Cascades** für fest typisierte, zusammensetzbare Spielregeln sowie dafür abgeleitete Darstellungen.
- **AionDB** für Kataloge und vorhandene Spielstände. Der Nachweis dauerhafter, gemeinsamer Änderungen an mehreren Datensätzen ist offen. Die untersuchte Implementierung von `db.begin`, `db.commit` und `db.rollback` liefert jeweils nur 0.
- **LLMs** für kreative Entscheidungen und neue Datenentwürfe, niemals für die direkte Ausführung beliebigen Codes.
- **PixelLab** für gezielte Grafikaufträge, nicht als Autorität über Kollision, Raster, Verbindungen und Spielbalance.
- **AIML Asset Engine** für Stem-Lookup, Build-Bundles und dynamische Texturen; vorhandene Engine-APIs statt eigener Lade-/GPU-Registry nutzen. AionDB erweitert diese um dauerhafte fachliche Metadaten und Versionen (Kapitel 8).

| Entscheidung | Begründung |
|---|---|
| Serverautorität | Dieselbe Welt und dieselben Regeln für sämtliche Spieler |
| Daten statt generiertem Code | Neue Inhalte in bestehenden überprüfbaren mechanischen Grenzen |
| Eine gemeinsame Registry | Wiederverwendbare Assets, Monster, Skills und Orte |
| Persönliche Episoden und Entwicklung | Individuelle Entscheidungen ohne Kopieren der gesamten Welt |
| Structured RAG zuerst | Bestehende Fakten, IDs, Indizes und kleine Kontexte |
| Generierung asynchron | Keine LLM-/Bild-API-Aufrufe im Spieltick |
| Speicher nach Verlustfolgen wählen | AionDB trägt wiederaufbaubare Kataloge. Questvergabe, Besitzwechsel und Belohnungen brauchen eine belastbare Entscheidung über die gemeinsame Speicherung. |

```mermaid
flowchart LR
    Client["Spieler / Client"] --> API["GameApi / ServerCore"]
    API --> Runtime["Deterministischer Spieltick"]
    API --> Jobs["Generation Coordinator"]
    Runtime --> Events["Domänenereignisse"]
    Events --> Jobs
    Jobs --> Recall["RAG und Registries"]
    Recall --> Plan["Planner und Spezialisten"]
    Plan --> LLM["LLM über AiService"]
    Plan --> Art["PixelLabGateway"]
    LLM --> Stage["Staging"]
    Art --> Stage
    Stage --> Validate["Validatoren und Simulatoren"]
    Validate -->|gültig| Commit["Commit Coordinator"]
    Validate -->|korrigierbar| Jobs
    Commit --> DB[("Verbindlicher Speicher nach Abschnitt 10.5")]
    Stage --> Binary[("Geprüfte Asset-Dateien")]
    Binary -->|Hash und Verfügbarkeit| Validate
    Commit -->|Manifest| Client
    DB --> Recall
    DB --> Runtime
    Binary --> Client
```

## 2. Anschluss an den vorhandenen Code

Der Entwurf soll kein zweites Spiel neben dem bestehenden erzeugen.

| Bereich | Bereits vorhanden in the_unknown | Gezielte Erweiterung |
|---|---|---|
| Server | [ServerCore](../src/server/server_core.aiml), GameApi, ServerLink, GameServer (mirror) | Scheduler, getrennte Generation-Subgroups, CommitCoordinator, weitere RPC-Endpunkte |
| Persistenz | [DataStore](../src/server/store/data_store.aiml), KvBackend, Memory-/Device-/AionBackend | Registry-Adapter, zusätzliche Collections, atomare Veröffentlichungen |
| KI | [AiJob / AiResult](../src/shared/api/ai_job.aiml), AiService, AiKind, CanonBuilder, MemoryRecall, ChronicleKeeper, KeywordSieve, TokenLedger; [AI-Workflow](spec/ai_workflow.md) | Planer, Budgetierung, explizite Abhängigkeiten, Registry Lookup, Reservierungen |
| Welt | WorldFragment, ZonePlan, WorldService, ZoneGenerator, ZoneFurnisher, MapValidator | Königreichs- und Portalgraph, Asset-Sockets, Höhenregeln, Ortskapazitäten |
| Skills | [Skill](../src/shared/skill/skill.aiml), [SkillSchool etc.](../src/shared/skill/skill_enums.aiml), SkillWireCodec, SkillCatalog, SkillValidator, CharacterSkills | Varianten, Cascade-Grammatik, Mastery, Lehre, VFX |
| Kampf | [Enemy](../src/shared/combat/enemy.aiml), [CombatSupplies](../src/shared/combat/combat_state.aiml), HitRoll, bestehende Trefferregeln | Varianten, Bossphasen, Effekt-Dispatcher, zusätzliche Balancetests |
| Quests und Rätsel | Quest, QuestStep, Reward, ContentNeed, Puzzle; bestehende Puzzletypen | Episodenledger, Einmaligkeit, Lösbarkeitsprüfung, zusätzliche Rätselgrammatik |
| Grafik | PixelLabGateway, AssetPrep (PrepReport), MapGraphics, TileTextures, PlaceholderCache, AIML Asset Registry mit gl.tex/gl.decode_texture/gl.register_texture, 32-Pixel-Kacheln | Fachliche Metadaten-Registry, versionierte Manifest-/Stem-Auflösung, verallgemeinerter Download/Import über vorhandenen Engine-Cache, Socket-/Z-Regeln |
| Gesellschaft | Völker, GuildKeeper, persönliche Charakterspeicher | Kulturen, Beziehungen, Lehre, Clan-/Gildenpolitik, versionierte Fakten |

Die bestehende AI-Integration verwendet strukturierte Provider-Schemas, Weltbibel, Fakten, Chronik und Auswahllogik. Beibehalten, nicht durch eine beliebige Vektor-Datenbank ersetzen. Der vorhandene AiService besitzt einen asynchronen Start/tick/collect-Ablauf mit einer laufenden Anfrage; echte Mehrspieler-Abarbeitung und getrennte Credentials erfordern explizite Erweiterungen.

Relevante Repo-Konventionen: CLAUDE.md (AIML-Syntax anhand der Sprachspezifikation prüfen; Zustände in Klassen; keine unkontrollierten globalen Zustände; höchstens drei Modelle/Klassen pro Datei; 1499 Zeilen harte Grenze, 999 Warnschwelle; neue Felder anhängen; keine Spieler-Keys speichern/loggen; KI-Daten validieren). Provider-Schemas werden über die vorhandene exodus-Generierung mit den Wire-Modellen synchron gehalten. Änderungen an GameApi müssen auf Client, lokaler ServerLink-Implementierung und entferntem GameServer konsistent sein.

## 3. AIML als deklarative Spielplattform

| Sprachmittel | Einsatz | Grenze |
|---|---|---|
| model (spec/15) | Definition, Zustand, Wire DTO, Event | Kein Verhalten; Struct-Schema allein beweist keine Fachgültigkeit |
| enum (spec/14) | Status, Ereignis, Trigger, Wirkung, Richtung, feste Effekt-Codes | Keine KI-generierten Enum-Mitglieder; numerische Wire-Werte stabil |
| class / interface (spec/16) | Vertrag, Implementierung, Validator, Repository | Enger Vertrag; kein beliebiger Zugriff |
| classgroup (spec/58) | Abhängigkeiten, Instanzen, explizite Ports, Subgroups | Gruppierung ist keine Job-Queue; kein globaler Service Locator |
| cascade (spec/44.7) | Typisierte numerische Zeile als Effekt- oder Bedingungsgrammatik | Formprüfung, keine fachlichen Garantien; zusätzliche Range-Checks |
| cascade_class (spec/57) | Automatisch abgeleitete Beschreibung, Preview, später geprüfter Dispatcher | Draft/Teilimplementierung; zuerst konkrete Tests mit den tatsächlich unterstützten Carriern |
| Asset Registry (spec/44.7, Asset Registry) | Compile-time Stem-Auflösung und gemeinsame Laufzeittexturen über gl.tex, gl.decode_texture und gl.register_texture | Kein persistenter Welt-/Asset-Metadatenkatalog; Runtime-Registrierung derzeit Textur-API; kein fertiger Cache-Eviction-Mechanismus |
| uses_assets (spec/74) | Statische Abhängigkeiten für dynamisch adressierte Bundle-Stems, Folder-/Manifest-Prüfung | Draft, Pfad-/Existenzprüfung implementiert; Tree-Shake und Build-Depfile nicht voraussetzen |
| schemed_model (spec/77) | Provider-Schemas und generierte Typen | Domain-Validator bleibt nötig |
| union (spec/78) | Spätere diskriminierte Varianten, wenn notwendig | Draft; keine kritische Abhängigkeit im MVP |
| pipeline (spec/62) | Build- und Testmatrizen | Nicht die Laufzeit-Orchestrierung |
| service (spec/66) | Perspektivische Servicebeschreibung | Kein Ersatz für vorhandene GameApi/RPC, solange Implementierung nicht gesichert |

AIML-eigene AI-Builtins (spec/51) unterstützen numerische KI-Berechnungen; sie ersetzen weder den LLM-Provider noch ein Text-/Bild-Embedding-Modell.

### 3.1 Datenebenen und Versionen

- Definition: immutable Version eines global wiederverwendbaren Skill-/Monster-/Asset-Typs.
- Instanz: Entity-ID, Definition-ID + Version, Position, veränderlicher Zustand.
- Zum persönlichen Zustand je Charakter gehören Questfortschritt, Mastery, Ultimate-Auswahl und Lehrwege.
- Canon-Fakt: Subjekt, Prädikat, Objekt, Bereich, Gültigkeit, Provenienz und Version.
- Vorschlag: unpublizierte Draft-Version; nicht durch normale Spielabfragen erreichbar.
- Ereignis: persistente fachliche Änderung mit ID, Sequenz und Commit-ID.

Nie alte Definitionen überschreiben, auf die publizierte Inhalte verweisen. Neue Felder mit geeigneten Defaults am Ende anhängen; Spielregel-Version und Schema-Version getrennt führen. IDs und Content-Hashes sind unterschiedliche Dinge. Neue Inhalte erhalten serverseitig IDs; frei erfundene IDs in KI-Antworten sind nur temporäre Referenzen.

```mermaid
erDiagram
    DEFINITION ||--o{ DEFINITION_VERSION : versioniert
    DEFINITION_VERSION ||--o{ WORLD_INSTANCE : referenziert
    DEFINITION_VERSION ||--o{ PLAYER_MASTERY : gelernt
    CHARACTER ||--o{ PLAYER_MASTERY : besitzt
    CHARACTER ||--o{ EPISODE : erlebt
    WORLD_INSTANCE ||--o{ EPISODE : schauplatz
    COMMIT ||--o{ DEFINITION_VERSION : publiziert
    COMMIT ||--o{ CANON_FACT : bestaetigt
    COMMIT ||--o{ DOMAIN_EVENT : protokolliert
    DEFINITION_VERSION ||--o{ ASSET_REF : verwendet
    ASSET_REF }o--|| ASSET_VERSION : bindet
```

## 4. ServerCore mit Classgroups erweitern

Die vorhandene Classgroup ServerCore verdrahtet die Dienste des Servers. Die Gruppen unten sind vorgeschlagene fachliche Grenzen, keine einzelnen LLMs. Gruppierung verhindert Importzyklen und erlaubt deterministische Unit-Tests mit Fake-Providern.

| Gruppe | Komponenten | Zuständigkeit |
|---|---|---|
| GenerationRuntime | JobScheduler, GenerationCoordinator, ContextAssembler, DraftValidator | Planung, Budget, Abhängigkeiten, Retry |
| AssetDomainRuntime | AssetRegistry, AssetResolver, SpatialValidator, AssetCurator | Suche, Platzierung, PixelLab-Aufträge, Metadaten |
| WorldRuntime | WorldService, RegionPlanner, MapValidator, QuestValidator, PuzzleSolver | Orte, Zonen, Erreichbarkeit, Weltkapazität |
| ProgressionRuntime | SkillValidator, ProgressionService, TeachingService, BalanceValidator | Lernen, Evolution, Crafting, Harvesting |
| CombatRuntime | CombatService, EffectInterpreter, EncounterFactory | Serverautoritatives Ausführen ohne KI |
| Persistence | DataStore, RegistryStore, CommitCoordinator, RecoveryService | Speicher, Commit, Recovery |

Die vorhandenen Instanzen werden schrittweise weiter genutzt. Eine Registry darf nicht über eine unkontrollierte Datenbankverbindung selbst Inhalte veröffentlichen. Der CommitCoordinator ist einzige Schreibinstanz für neue veröffentlichte Definitionen, Fakten und Episodenreservierungen. Runtime-Schreibpfade (z.B. Charakterzustand) benutzen denselben Autoritäts-/Transaktionsmechanismus für betroffene Datensätze.

```mermaid
flowchart TD
    Core["ServerCore"] --> API["GameApi"]
    Core --> Storage["DataStore / RegistryStore"]
    Core --> Gen["GenerationRuntime"]
    Core --> Assets["AssetDomainRuntime"]
    Core --> World["WorldRuntime"]
    Core --> Progress["ProgressionRuntime"]
    Core --> Combat["CombatRuntime"]
    Gen -->|read port| Storage
    Assets -->|read port| Storage
    World -->|read port| Storage
    Progress -->|read port| Storage
    Gen -->|prüfen| Assets
    Gen -->|prüfen| World
    Gen -->|prüfen| Progress
    Gen -->|CommitProposal| Writer["CommitCoordinator"]
    Writer --> Storage
    Combat -->|nur veröffentlichte Versionen| Storage
    Combat -->|Event| Progress
```

### 4.1 Classgroup-Syntax: gemeinsame Instanzen und Ports

Kleines **illustratives Zielbild** (Klassen- und Methodendeklarationen separat zu ergänzen), basierend auf spec/58 und test_classgroup_subgroup_port.aiml. Die Ports sind auf die Basis-Klassen-API typisiert; für einen gruppenübergreifenden Vertrag dessen schmale Basisklasse oder unterstützte Interface-Kante verwenden. Kein Re-Import des Eltern-Classgroups; Konstruktoren dürfen sees-Abhängigkeiten nicht voraussetzen. Abhängige Initialisierung erst nach Verdrahtung.

```yaml
- classgroup:
    name: AssetDomainRuntime
    requires: [[registry, RegistryStore]]
    instances:
      - class: AssetResolver
        instance: resolver
        sees: [registry]
      - class: SpatialValidator
        instance: spatial
        sees: [registry]
    export: [resolver, spatial]

- classgroup:
    name: GenerationHost
    instances:
      - class: RegistryStore
        instance: registry
      - class: GenerationCoordinator
        instance: coordinator
        sees: [registry, assets.resolver, assets.spatial]
    subgroups: [[assets, AssetDomainRuntime, { registry: registry }]]
    export: [coordinator]
```

GenerationHost illustriert den Mechanismus und wird nicht zusätzlich zur ServerCore-Wurzel eingeführt. Real werden vorhandene ServerCore-Instanzen gebunden. Implementierungen können in getrennten Dateien über groupmethods ergänzt werden; eine schmale öffentliche Basisklassenmethode bleibt bei Ports erreichbar.

### 4.2 Interface-Vertrag statt direkter Provider-Kopplung

Dieses Beispiel folgt der Reihenfolge `[Name, Argumentliste, Rückgabetyp]` im vorhandenen [GameApi](../src/shared/api/game_api.aiml) und in [spec/19](https://github.com/Pymann/aiml/blob/masterv2/spec/19_inheritance.md). Das folgende Beispiel ist ein synchroner **lokaler** Registry-Lookup. Für Provider gelten start/poll/cancel bzw. der vorhandene AiService-Ablauf, keine blockierende Anfrage.

```yaml
- model:
    name: AssetLookupRequest
    fields:
      - [kind, string]
      - [style_id, string]
      - [tags, list<string>]
      - [max_results, i32, 16]

- model:
    name: AssetLookupResult
    fields:
      - [asset_version_ids, list<string>]
      - [diagnostic, string, ""]

- interface:
    name: AssetLookup
    methods:
      - [resolve, [[req, AssetLookupRequest]], AssetLookupResult]
```

Eine Resolver-Klasse implementiert AssetLookup; ein Fake liefert Testfixtures. Weitere Verträge: ContextReader, ProposalValidator, CommitWriter, ArtJobGateway, EvolutionEvaluator. Kein Interface erlaubt ungeprüftes Publizieren. Fehlerergebnis muss explizit sein, nicht leere Default-Struktur als Erfolg. Bestehenden KvBackend nicht durch dieses Interface ersetzen.

## 5. Agentisches Laufzeit-Protokoll (kein unbeschränktes Multi-Agent-System)

Die Koordination ist ein endlicher gerichteter Abhängigkeitsgraph aus Jobs. Jeder Job hat einen bestimmten Eingabe-/Ausgabetyp, Budgets und Verantwortlichkeiten. Eine LLM-Antwort kann Folge-Bedarf vorschlagen, die Engine entscheidet, welche erlaubten Jobs angelegt werden.

| Jobtyp (Vorschlag) | Output | Validierung |
|---|---|---|
| EpisodePlan | Figuren-/Orts-IDs, Motivation, Konflikt, Ziele, Bedarfe | Canon, Originalität, Kapazität |
| NpcStoryProposal | Nächster Schritt eines NPCs, Quellen, Dialog und möglicher QuestPlan | Wissen der Figur, Adressat, Auslöser, aktuelle Handlungsstränge und Weltzustand |
| ZonePlan | semantische Räume, Verbindungen, Kultur, Asset-Bedarf | Portal-/Regionsgraph, Durchgang, Platzierung |
| QuestPlan | Schritte und Voraussetzungen, Rewards | Zustandsautomat, Lösungssuche, Eindeutigkeit |
| MonsterProposal | Rolle, bestehende Typ-Referenz oder neue Parameter, Verhalten | Trefferpools, Stärke, Spawn, Assets |
| SkillProposal / Evolution | existierende Operationen, Parameter, Auslöser, VFX-Bedarf | Grammatik, Schulen, Balance, Lehrweg |
| PuzzleProposal | Regeln, Schritte, Hinweisstufen | Lösungssuche, Rücksetzbarkeit, Multiplayer |
| ArtRequest | Grafik passend zur freigegebenen Spezifikation | Pixelformat, Framecount, Palette, Rechte/Provenienz |
| AssetMetadata | Masken, Sockets, Klassen, Overlap-Policy, Referenzen | Geometrie, Anschluss-/Konflikttests |
| CanonDelta | neue oder abgelöste Fakten mit Provenienz | Scope, Konflikt, bestehende Abhängigkeiten |

Kleine LLM-Aufträge mit Schema, kompakter Canon-/Registry-Auswahl und expliziter Bedarfsliste. Kein erneutes Generieren aller Subobjekte, keine LLM-Kette für bereits lösbare Aufgaben. Ein Planner kann mehrere Bedarfe in einem Aufruf erzeugen; Validatoren sind deterministisch. Bei Ablehnung nur fehlerhafte Felder + relevante Regeln zurückgeben. Korrektur max. konfigurierbare Versuche, dann bestehender Inhalt, späterer Retry oder kein Inhalt; niemals invaliden Content publizieren.

```mermaid
flowchart TD
    Req["Event / bewusst ausgelöste Generation"] --> Auth{"Berechtigung und Budget?"}
    Auth -->|nein| Defer["Bekannte Inhalte / warten"]
    Auth -->|ja| A["Job-ID und Scope reservieren"]
    A --> R["Structured RAG + Registry"]
    R --> Ready{"Passender vorhandener Inhalt?"}
    Ready -->|ja| Compose["Komposition"]
    Ready -->|nein| P["Gezielte kreative Proposal-Generierung"]
    P --> V["Schema + Fachregeln prüfen"]
    V -->|fehlende Voraussetzungen| Dep["Erlaubte Subjobs als DAG"]
    Dep --> R
    V -->|ungültig| Retry["Begrenzte Reparatur"]
    Retry -->|Budget vorhanden| P
    Retry -->|erschöpft| Defer
    V -->|gültig| Compose
    Compose --> Sim["Simulation + Canon + Einmaligkeit"]
    Sim -->|konflikt| Retry
    Sim -->|ok| Publish["Atomar publizieren"]
    Publish --> Done["Spieler erleben Ergebnis"]
```

```mermaid
stateDiagram-v2
    [*] --> Queued
    Queued --> AwaitCredentials: keine autorisierte Session
    AwaitCredentials --> Queued: Autorisierung vorhanden
    Queued --> Running: lease und Budget
    Running --> WaitingDependencies: Subjobs
    WaitingDependencies --> Queued: bereit
    Running --> Staged: Proposal / Datei fertig
    Running --> Retryable: transienter Fehler
    Staged --> Validating
    Validating --> Retryable: lokaler Fehler
    Retryable --> Queued: Budget und Versuch frei
    Retryable --> Rejected: Limit erreicht
    Validating --> Committing: gültig
    Committing --> Published: sichtbarer Commit
    Committing --> Retryable: Versionskonflikt
    WaitingDependencies --> Rejected: Voraussetzung endgültig gescheitert
    Running --> Reconciling: Antwort oder Lease unklar
    Committing --> Reconciling: Bestätigung fehlt
    Reconciling --> Published: verbindliches Ergebnis gefunden
    Reconciling --> Staged: Providerergebnis wiedergefunden
    Reconciling --> Retryable: sicher ohne Wirkung und Budget frei
    Reconciling --> Rejected: Auftrag nach Klärung aufgegeben
    Queued --> Cancelled
    Rejected --> [*]
    Published --> [*]
    Cancelled --> [*]
```

### 5.1 Job-Envelope

Vorschlag: vom bestehenden AiJob/Wire-Contract getrennt halten; der Scheduler besitzt die Metadaten, AiService übernimmt die zulässige Provider-Anfrage. Neue Felder im bestehenden Model nur am Ende ergänzen. Provider-Key ist kein Feld dieses Models.

```yaml
- enum:
    name: GenerationState
    values: [queued, awaiting_credentials, running, waiting_dependencies,
             staged, validating, committing, published, retryable, rejected,
             cancelled, reconciling]

- model:
    name: GenerationJob
    fields:
      - [job_id, string]
      - [kind_key, string]
      - [scope_key, string]
      - [request_id, string]
      - [input_ref, string]
      - [context_hash, string]
      - [policy_version, i32]
      - [state, GenerationState]
      - [dependency_ids, list<string>]
      - [idempotency_key, string]
      - [attempt, i32, 0]
      - [lease_until_ms, i64, 0]
      - [input_token_cap, i32, 0]
      - [output_token_cap, i32, 0]
      - [art_job_cap, i32, 0]
      - [result_ref, string, ""]
      - [owner_id, string, ""]
      - [root_job_id, string, ""]
      - [lease_epoch, i64, 0]
      - [worker_id, string, ""]
      - [provider_job_id, string, ""]
      - [commit_id, string, ""]
```

### 5.2 Vom lokalen ServerLink zum gemeinsamen Server

**Ist-Stand.** [GameApi](../src/shared/api/game_api.aiml) beschreibt 26 Methoden. [GameServer.distribute](../src/server/game_server.aiml) transportiert über mirror derzeit `join`, `zone_get` und `fragment_submit`. Die übrigen Methoden werden im lokalen Modell über [ServerLink](../src/client/net/server_link.aiml) verwendet. Die folgende Bewertung beschreibt Risiken bei der Erweiterung auf mehrere Benutzer. Sie behauptet keine heute über das Netz erreichbaren privaten Methoden.

| Übergang | Was beim direkten Übertragen schiefgehen kann | Vorgeschlagene Regel |
|---|---|---|
| Verbindung → Figur | `join` erzeugt mit dem Zähler `next_id` pro Prozess Werte wie `c1`. [CharacterRepository.fresh_id](../src/server/store/character_repository.aiml) erzeugt separat Speicherplatz-IDs wie `tu_s1_`. Keiner dieser Werte allein belegt Eigentum. | Dauerhafte Charakter-ID mit Konto verknüpfen. Die Verbindung dem berechtigten Charakter zuordnen. Auch nach Neustart, Neuverbindung und Gildenwechsel prüfen. |
| Speichern → Spielfortschritt | `character_save` nimmt einen Save entgegen. `quests_save` prüft u. a. gleich lange Listen. Das beweist keinen erspielten Fortschritt. | Der Client meldet die Aktion. Der Server prüft Voraussetzungen und Version und berechnet Belohnung, Inventar, Meisterschaft und Weltänderung. Alte Saves nur über einen separaten Import übernehmen. |
| Auftrag → Ergebnis | [AiPollReq](../src/shared/api/ai_api.aiml) enthält nur `take`. [ai_status / ai_poll](../src/server/api/game_api_server.aiml#L502-L544) greifen auf einen gemeinsamen Dienst zu. Ein fremder Abruf könnte ein fertiges Ergebnis lesen oder verbrauchen. | Status pro `job_id` mit Eigentümer prüfen. Wiederholtes Lesen liefert dasselbe Ergebnis. Die Bestätigung erfolgt getrennt und wiederholbar. Auch ein zweiter Submit bei belegtem Dienst darf kein fremdes Resultat im Status liefern. |
| Spieler → kostenpflichtiger Auftrag | AiService und PixelLabGateway halten jeweils veränderlichen Auftragszustand. Ein Verbindungsabbruch kann ein Ergebnis oder einen Schlüssel länger als gewollt liegen lassen. | Zunächst je Dienst seriell ausführen. Schlüssel pro autorisiertem Auftrag nur vorübergehend im Speicher halten und bei Abschluss, Ablauf oder Abbruch entfernen. Für die spätere Fernübertragung einen geschützten Kanal vorsehen. |
| Prüfung → Fakten | `quest_check` übernimmt erfolgreiche Claims. `ai_poll(take)` kann Dialog- und Profilfakten übernehmen. Eine reine Vorschau könnte so bereits die spätere Geschichte verändern. | Validierung gibt ein geprüftes Faktendelta zurück. Erst die bestätigte fachliche Handlung schreibt Fakten. Wiederholte Vorschau und verworfene Entwürfe müssen den Zustand unverändert lassen. |

**Wiederholungen und Kosten.** Die Berechtigung wird aus der Sitzung abgeleitet. Jeder Auftrag trägt einen stabilen Schlüssel je logischer Anfrage. Unteraufträge teilen sich die Grenzen des Hauptauftrags für Tiefe, Anzahl, Zeit, Text und Bilder. Bei Übernahme durch einen neuen Worker steigt `lease_epoch`. Verspätete Ergebnisse einer älteren Epoche dürfen nichts veröffentlichen. Externe Aufrufe laufen außerhalb der Schreibphase.

Geht eine Bestätigung verloren, zuerst gespeicherte Entscheidung bzw. Providerauftrag nachschlagen. Ein Timeout allein erlaubt keinen weiteren kostenpflichtigen Auftrag. Bei ungeklärtem Ergebnis bleibt `reconciling` aktiv, bis Kosten und Ausgang geklärt sind. Nach Neustart ohne autorisierten Schlüssel wartet ein noch benötigter Provideraufruf auf `awaiting_credentials`. Ein anderer Besucher der Zone kann den Auftrag nicht automatisch auf sein Budget übernehmen. Ohne Schlüssel bleibt ein geprüfter lokaler Weg spielbar.

## 6. Function Cascades für die Spielmechanik

**Wichtig:** Die AIML Function Cascade ist keine Agentenkaskade. Sie verarbeitet eine per cascade definierte numerische Zeile, deren Opcode sowie Feldtypen bekannt sind. Ein cascade_class kombiniert Handler-Klassen und läuft über die typisierte Zeile. Damit kann eine gemeinsame Grammatik Beschreibungstexte, Vorschau, später eine geprüfte Auswertung und Testfälle unterstützen, ohne für jede KI-generierte Fähigkeit eine neue Klasse zu schreiben.

Wir definieren im Spiel die zulässigen primitiven Wirkungen. Die KI erzeugt nur ihre Kombination und Parameter, keine AIML-Quelldateien. Ein neues mechanisches Primitiv ist dagegen eine bewusste Entwicklerentscheidung mit Regressionstests. Skills/Rezepte/Monster besitzen dynamische IDs; EffectCode ist ein stabiler Engine-Enum.

### 6.1 Beispiel: Wirkungsvokabular und Cascade

Die vorhandenen Enums EffectTarget und SkillSchool bleiben bestehen. Die folgenden IDs und Zahlen sind ein neuer, beispielhafter Namespace; bestehende SkillEffect-Kanäle nicht stillschweigend neu interpretieren. Die Vorschau-Beispiele folgen AIML spec/44.7 und spec/57 sowie den verlinkten Tests.

```yaml
- enum:
    name: SkillOp
    values: [{ impact_area: 1 }, { apply_status: 2 }, { grant_buff: 3 }]

- enum:
    name: StatusKind
    values: [{ burning: 1 }, { slowed: 2 }]

- enum:
    name: BuffKind
    values: [{ focus: 1 }, { ward: 2 }]

- cascade:
    name: SkillEffectRow
    opcode: SkillOp
    nodes:
      # Radius in 1/100 Tile; Impact nutzt bestehende HitRoll-Mechanik
      - [impact_area, i32]
      # Status, Effektziel (bestehender EffectTarget), Dauer in Sekunden
      - [apply_status, StatusKind, EffectTarget, i32]
      # Buff, Effektziel, Dauer in Sekunden
      - [grant_buff, BuffKind, EffectTarget, i32]
```

Beispielzeilen (interner numerischer Datensatz): [1, 200] = Radius 2 Tiles; [2, 1, 1, 4] = Status burning auf enemy, 4 Sekunden; [3, 1, 0, 3] = Fokus-Buff auf self, 3 Sekunden. EffectTarget-Ordinals entsprechen dem aktuellen Enum. Diese Zeilen beschreiben keine Lebenspunkte und keinen freien Schaden. Impact wendet das vorhandene Trefferverfahren auf gültige Ziele an; die Anzahl der möglichen Treffer pro Wirkung, Status-Ticks, Reichweite usw. werden streng begrenzt.

Der Server validiert jede einzelne Zeile mit cascade.validate("SkillEffectRow", row). Rückgabe -1 bedeutet gültige Struktur; -2 unbekannter Cascade-Name; ein nichtnegativer Wert zeigt die fehlerhafte Feldposition. Ein zusätzlicher Validator soll Reichweite, Dauer, Schule und Element, Cooldown, Auslösung, Ressourcen und Mehrfachtreffer absichern. Heute prüft [SkillValidator](../src/shared/skill/skill_validator.aiml) unter anderem Kanäle, Beträge, Dauer und Tierbudget. [SkillEffects](../src/shared/skill/skill_effects.aiml) begrenzt Summen je Kanal. Die vorgeschlagenen Cascade-Zeilen sind Erweiterungen. Pro Versions-ID genau einen ausführbaren Regelsatz auswählen, damit Legacy-Effekt und Cascade denselben Treffer nicht zweimal anwenden. i32 allein prüft keine Wertebereiche. On-hit-Procs werden höchstens einmal pro berechtigtem Trefferereignis mit Guard ausgelöst; Proc-Effekte dürfen keine unbeschränkte rekursive Kaskade erzeugen. Das KI-Wire-Format verwendet lesbare Namen und wird mit einem Codec auf die numerischen Zeilen abgebildet; kein blindes Parsen frei formulierter Effekte.

### 6.2 Function Cascade in AIML: Beschreibung und Vorschau

AIML-Test test_cascade_class_render.aiml belegt die Handler-Dispatch- und field()-Mechanik; test_cascade_class_ability_text.aiml belegt verschachtelte Auflösung. Der folgende Ausschnitt illustriert eine Text-Variante mit homogenem `list<string>`-Carrier. Weitere Handler für StatusKind, EffectTarget, BuffKind und Dauer sind zu ergänzen; hier ausschließlich Opcode-Labels, keine vollständige lokalisierte Skillbeschreibung.

```yaml
- class:
    name: SkillOpcodeText
    renders: SkillEffectRow
    rules:
      - before: []
        on: impact_area
        def:
          name: describe_area
          args: [[carry, list<string>]]
          body:
            - call: [carry.push, "Flächentreffer"]
      - before: []
        on: apply_status
        def:
          name: describe_status
          args: [[carry, list<string>]]
          body:
            - call: [carry.push, "Status anwenden"]
      - before: []
        on: grant_buff
        def:
          name: describe_buff
          args: [[carry, list<string>]]
          body:
            - call: [carry.push, "Buff gewähren"]

- cascade_class:
    name: SkillPreview
    binds_cascade: SkillEffectRow
    carrier: list<string>
    taker: list<string>
    members: [SkillOpcodeText]
```

Auswertung sinngemäß wie im Test: pool = new SkillPreview; pool.render(carry, row). Ein Feld-Handler kann den tatsächlichen Wert mittels { call: [<.field] } lesen. Nicht alle Draft-Funktionen voraussetzen: kein Carrier-Typwechsel, keine komplizierte kontextsensitive rekursive Suche im MVP. Für positionsabhängige numerische Felder stattdessen semantisch eindeutige Typen/Handler oder eigene Vorschau. Die Preview nutzt denselben validierten Datensatz wie der Runtime-Interpreter. Zunächst ist ein expliziter EffectInterpreter (switch über SkillOp) kleiner, überprüfbarer und zuverlässig; Austausch gegen ausführende Function Cascades erst nach Gleichheits-/Side-Effect-Tests.

### 6.3 Trigger, Bedingungen und Aktionen

Konzeptionelle Grammatik; jede Regel hat einen festen Trigger, eine begrenzte Menge Bedingungen und Effekte. Eine Regel referenziert keine beliebige Funktion. Strings werden nur dort gespeichert, wo dynamische Definitionen per ID gemeint sind (z.B. Beschwörungsdefinition). Zu Anfang kleine flache Regeln, später verifizierte verschachtelte Cascades.

| Trigger | Zulässige Bedingung | Aktion |
|---|---|---|
| on_cast | cooldown ready, resource available | projectile, summon, transform |
| on_impact | valid impact tile | AoE impact, VFX |
| on_hit | HitRoll normal/critical; Roll-/Proc-Limit | burning, buff, debuff |
| on_graze | Trefferart graze | explizit erlaubte Reaktion |
| on_timeout | Timer abgelaufen | Status entfernen, Form beenden |
| on_craft_complete | gültiges Rezept, Ressourcen verbraucht | Ergebnis und Mastery |
| on_harvest | berechtigte Quelle und Tool | Ertrag, vorübergehende Erschöpfung, Mastery |

Triggers, Bedingungscodes und Operations sind Engine-Enums; Knoten können vordefinierte Bedingungen wie min_tier, has_status oder target_relation referenzieren. Für dynamische Referenzen eine geprüfte Seitentabelle mit Index → Versions-ID statt freie Strings in numerischen Cascade-Rows. Pro Regel versionierter Grammar-ID, maximale Row-Länge, Op-Limit, Zeitlimit und Actions-per-Tick. Kein Schadens-/Buff-Loop durch gegenseitige Trigger.

### 6.4 Kampf ohne HP-Leiste

CombatSupplies und HitRoll sind die Autorität. In der aktuellen Implementierung gibt es MISS, GRAZE, NORMAL, CRITICAL (0–3); getrennte Vorräte für normale, kritische und Streiftreffer entscheiden, wann ein Gegner besiegt ist bzw. flieht. **Besonderheit vorhandener Code:** War critical_max größer als 1 und ist critical auf genau 1 abgesunken, führt der nächste Treffer (einschließlich Graze) zur Niederlage. Diese besondere Finisher-Regel darf ein Modell-A-Refactor nicht versehentlich entfernen. Der [Regressionstest](../test/unit/test_combat_state.aiml) unterscheidet den heruntergespielten kritischen Pool vom Startwert 1. Ein Fehlschlag verbraucht in beiden Fällen nichts.

| Profil | Bedeutung |
|---|---|
| A (aktuelle Grundlage) | Separate Pools; bestehende Finisher-Sonderregel und Fluchtgrenze. |
| B (experimentell) | Optional gemischte Wirkungen auf mehrere Pools, angehobene Pools und eigenes Tuning. Ob Finisher-Regel auch für B gilt, ist ausdrücklich zu entscheiden; keine stille Änderung. |

Ein Skill verändert Trefferwahrscheinlichkeit, Force, Anzahl erlaubter Gelegenheiten, Reichweite oder Status. Ein Brand kann z.B. eine begrenzte Chance auf ein regelkonformes Folgeereignis haben; er ist kein Gift und kein HP-DPS. Status-Ticks dürfen nicht ohne explizit freigegebene Balance-Regel die Pools abbauen. Gegner-Varianten besitzen eigene Definitionen; einzelne Gegner-Instanzen halten ihre aktuellen Pools. Bosse nutzen versionierte Phasendefinitionen (Trigger auf Pools oder Rätselzustände, Übergänge, Spawn/Action-Limits), keine KI-Schiedsrichter im Kampf.

```mermaid
flowchart LR
    Cast["Validierter Cast"] --> Rules["SkillRule: Trigger/Bedingung"]
    Rules --> Dispatch["EffectInterpreter"]
    Dispatch --> Roll["HitRoll"]
    Roll --> Kind{"Trefferklasse"}
    Kind -->|miss| End["Kampfergebnis protokollieren"]
    Kind -->|graze| Pools["CombatSupplies.apply"]
    Kind -->|normal| Pools
    Kind -->|critical| Pools
    Pools --> Outcome["Unverändert / besiegt / geflohen"]
    Outcome -->|erlaubter Auslöser| Proc["Einmal je Auslöser und Ziel prüfen"]
    Proc --> Status["Buff / Brand / Status"]
    Status --> End
    Outcome --> End
    End --> Mastery["Gültige Praxis-Ereignisse"]
    End --> Display["VFX nach Ergebnis"]
```

## 7. Skills, persönliche Entwicklung und Lehrer

Vorhandenen Skill und CharacterSkills beibehalten; nicht sechs neue Skillschulen erfinden oder die Ordnung ändern. Die bestehende SkillSchool-Ordinalreihenfolge ist faith, summoning, martial, elemental, transformation, occult, any. Sechs Fokuswerte in dieser Reihenfolge, Summe 100; any ist Sentinel, kein siebter Bereich.

| Slot | School | Deutsch |
|---:|---|---|
| 0 | faith | Glaube |
| 1 | summoning | Beschwörung |
| 2 | martial | Kampfskills |
| 3 | elemental | Elementares |
| 4 | transformation | Verwandlung |
| 5 | occult | Okkultes |

SkillCatalog/SkillWireCodec bleiben Quelle für Labels und Wire-Konvertierung. Skill enthält bereits school, use, role, element, tier, cooldown, Effekte, Form/Kreatur, Quelle, Story und origin. Erweiterung mit separaten versionierten SkillVariant/SkillRule-Daten. Für veröffentlichte Skill-Definitionen ist eine Variante ein eigenständiges, unveränderbares Ergebnis; der persönliche Mastery-Datensatz verweist darauf. Derselbe Basis-Skill kann unterschiedliche Evolutionspfade nehmen, andere Spieler können eine entwickelte Technik lernen, ohne die individuelle Charakterhistorie zu kopieren.

**Wie schnell lernt man heute?** [SkillRules.deed](../src/shared/skill/skill_rules.aiml) und [LoreRules](../src/shared/skill/lore_rules.aiml) wenden den Fokus unterschiedlich an. Die aktuellen Zahlen stehen in der [Weltbibel](../data/world/world_bible.yaml).

| Lernquelle | Aktuelle Regel | Beispiel bei 60 Fokus |
|---|---|---|
| Tat | Nur die zugeordneten Schulen erhalten je `2 × (Fokus + 10)` Hundertstel Praxis. Die Schwelle beträgt `60000 × (1 + bekannte Skills und wartende Einsichten dieser Schule)` Hundertstel. | 140 Hundertstel pro passender Tat, also 429 Taten bis zur ersten Einsicht bei null Startpraxis und leerer Schule. |
| Fundstück | Die Auswahl gewichtet Schulen mit `Fokus + 10`. Bei sechs Schulen mit Summe 100 ergeben sich 160 Gewichtspunkte. Die Fundchance für die gewählte Schule beträgt `4 + floor(Fokus × 30 / 100)` Promille. | 70/160 Auswahlgewicht und danach 22 ‰ bedingte Fundchance. |

Die bestehenden Gewichte bei der KI-Auswahl beibehalten. Ein gültiger Treffer kann Praxis beitragen, zehn Treffer eines Flächenzaubers dürfen den Lernfortschritt nur nach einer bewusst festgelegten Regel vervielfachen. Für den ersten Vergleich je bestätigter Anwendung höchstens einmal persönliche Meisterschaft gutschreiben. Die getrennte Frage, ob aus dieser Einsicht eine neue Variante entsteht, ändert die Schule nicht.

**Pro Charakter lassen sich jederzeit bis zu drei Skills als Ultimate auswählen.** Die Grundform zählt im Entwurf als Stufe 0. Die reguläre Obergrenze ist IV, für ausgewählte Ultimates VI. Bei Abwahl eines Ultimates auf V oder VI kehrt der Skill zur eigenen Variante der Stufe IV zurück. Der Charakter vergisst V und VI. Eine erneute Wahl setzt neues Training für beide Stufen voraus. Das bestehende [`Skill.tier`](spec/skills.md) bestimmt weiterhin das Stärkebudget von 1 bis 5. Der persönliche `mastery_rank` beschreibt die Übung. Beide Werte sind unabhängig von der Evolutionsstufe. Kumulative EXP-Schwellen I–IV: 100, 1.000, 10.000 und 50.000. V/VI sind noch zu balancieren (siehe [Spielmodi und Progression](agentic_mmorpg_play_modes_and_progression.md)).

**Materie als feste Eigenschaft.** Im Entwurf bekommt jede Basisdefinition mit materieller Wirkung einen `matter_key`. Der Server liest ihn über `base_skill_id` aus der freigegebenen Definition und gibt ihn als unveränderliche Vorgabe an KI, Lehrpfad und VFX-Planung weiter. Ein Feuerball bleibt ein Projektil aus Feuer. Ein Komet aus brennendem Gestein kann denselben Elementwert haben, verletzt aber diese Vorgabe. Der Validator prüft deshalb zusätzlich Projektilkörper, Wirkungen und Grafikreferenzen gegen die erlaubten Formen des Basisskills. Er verwirft Säurebad, Gift und Komet bereits vor einem Bildauftrag. Ein Feuerball mit Explosion, Brandfläche oder Wärme-Buff ist zulässig.

**Balance vor der Verbreitung.** Vor der Freigabe den vollständigen Skill samt geerbten Effekten, Flächentreffern und Triggerketten simulieren. Für bereits verbreitete Skills gibt es keine nachträgliche Balancekorrektur. Referenzierte Regeln und Wirkungen bleiben in ihrer veröffentlichten Version gültig, auch wenn sie sich später als zu stark erweisen.

**Lerngrenze und Vergessen.** Pro Charakter zählen höchstens **25 gleichzeitig beherrschte kampfrelevante Skills** über alle Schulen hinweg. Für die Zählung passt [`SkillUse`](../src/shared/skill/skill_enums.aiml) gemäß [Skillspezifikation](spec/skills.md). `active` und `passive` belegen jeweils einen Platz pro erlernter Basis-ID. `mechanic` umfasst in der bisherigen SkillUse-Klassifikation auch Bewegung; Crafting-, Mechanik- und Bewegungsskills sind unbegrenzt. `any` steht nur für die offene Auswahl. Auch Beschwörungen und Heilzauber können einen Platz belegen, unabhängig von der Schule `martial`. Eine erlernte Fähigkeit und ihre Ultimate-Variante teilen sich denselben Platz.

### 7.1 Beispiel einer gemeinsamen Progression-Datenform

AIML-Entwurf: die Basisreferenzen werden von CharacterSkills bzw. Craft-/Harvest-Katalogen aufgelöst. Die Domänen teilen Mastery-/Lehrpfad-Mechanik mit getrennten Effekten. Mechanik und Bewegung sind fachlich gesondert vorzusehen; Harvesting gehört zur Mechanik. Separate Praxis-/Zeit-EXP, neun Hotbar-Slots und genau ein gemeinsamer Trainingsslot für Crafting, Mechanik und Bewegung gemäß [Spielmodi und Progression](agentic_mmorpg_play_modes_and_progression.md) sind bei der Implementierung zu ergänzen.

```yaml
- enum:
    name: ProgressionDomain
    values: [skill, crafting, harvesting]

- model:
    name: MasteryRecord
    fields:
      - [character_id, string, "", { db_indexed: true }]
      - [domain, ProgressionDomain]
      - [base_definition_id, string]
      - [current_version_id, string]
      - [practice_count, i64, 0]
      - [mastery_rank, i32, 0]
      - [insight_ids, list<string>]
      - [accepted_teaching_ids, list<string>]
      - [last_evolved_at_ms, i64, 0]
      - [learning_id, string]

- model:
    name: UltimateSlot
    fields:
      - [base_skill_id, string]
      - [selection_id, string]
      - [practice_for_next_stage, i64, 0]

- model:
    name: UltimateSelection
    fields:
      - [character_id, string, "", { db_indexed: true }]
      - [revision, i64, 0]
      - [slots, list<UltimateSlot>]

- model:
    name: TeachingPath
    fields:
      - [path_id, string]
      - [teacher_id, string, "", { db_indexed: true }]
      - [domain, ProgressionDomain]
      - [basis_version_id, string]
      - [guidance_tags, list<string>]
      - [published_milestone_ids, list<string>]
      - [visibility_key, string]
      - [path_version, i32, 1]
```

TeachingAcceptance separat: learner_id, path_id/version, Gewicht in festem Bereich, angenommen_am, widerrufen_am. Lehrpfade können von NPCs oder Spielern stammen und nur publizierte, gültige Wegabschnitte nutzen; Gewicht ist freiwillig und kann geändert werden. Lehrpfad beeinflusst mögliche Evolutionen, erzwingt sie nicht. Für RAG werden nur angenommene und zugelassene Wege und relevante Meilensteine geladen. Persönliche Informationen eines anderen Spielers bleiben privat; zum Teilen explizit abgespeckte TeachingPath-Version veröffentlichen.

Für Skills verweist `MasteryRecord.current_version_id` auf die aktive `SkillVariant`. Diese speichert `base_skill_id`, `parent_version_id` und `evolution_stage` (`i32`, 0 bis 6). Der Server setzt die Grundform auf 0 und berechnet bei einer Evolution die Stufe aus der Elternvariante plus eins. Die Basis-ID bleibt gleich. Eine reine VFX-Korrektur behält die Stufe. Ein Lehrpfad beeinflusst die Auswahl. Auch bei einer später möglichen direkten Übernahme einer Variante gelten die persönliche Obergrenze und das erforderliche Training für V und VI. Für Crafting und Harvesting ist keine solche Obergrenze festgelegt.

### 7.2 Lern- und Evolutionsroutine

Pseudocode (keine neue AIML-Syntax):

1. Ein bestätigtes `PracticeEvent` für die aktuelle `learning_id` aktualisiert den Übungsstand. Ereignisse früherer Lern-IDs verwerfen. Künstliche Trigger-Ketten und doppelte Praxisereignisse verhindern. Zusätzlich langsame Online-Zeit-EXP für ausgewählte Hotbar-Skills bzw. den gemeinsamen nicht kampfrelevanten Trainingsslot verbuchen. Offline keine Zeit-EXP.
2. Lernquelle auswerten. Tat, Fundstück, Lehrer und Quest können unterschiedliche Vorgaben für die Schule haben. Eine bereits bestimmte Schule bleibt erhalten. Der Anteil kreativer Neugenerierungen wird erst innerhalb der gültigen Möglichkeiten entschieden.
3. Bei erreichtem Meilenstein zuerst die aktive Variante prüfen. Für Skills ermittelt der Server das Limit anhand der aktuellen `UltimateSelection`. Es beträgt 6 bei gewählter Basis-ID, sonst 4. Am Limit endet die Evolutionsroutine. Es entfallen RAG-Abfrage, KI-Auftrag und PixelLab-Aufruf für eine weitere Stufe. Für den Schritt auf V oder VI vor jeder Suche prüfen, ob der Charakter die nötige Übung seit der letzten Wahl und dem letzten Stufenaufstieg gesammelt hat.
4. Kandidaten aus Katalog und Lehre suchen. Bei Bedarf einen KI-Auftrag für eine individuelle Variante anlegen. Angebote und Aufträge für V und VI an `selection_id` und Elternversion binden. ContextAssembler liefert nur Basisversion, relevante Regeln, Nutzungsmuster (aggregiert), akzeptierte Lehrer-Richtung, Kultur, freigegebene Facts und erlaubte Weiterentwicklungsoptionen.
5. KI schlägt SkillDelta vor (z.B. 2-Tile-Flächenimpact als Fireball-Evolution, Brand-Proc oder Fokus-Buff nach Treffer). Der Server prüft zuerst die Materie des Basisskills. BalanceValidator prüft School/Element, SkillRule, Cooldown, Anzahl potentieller Treffer, die nachhaltige Wirkung auf getrennte Pools und den Lehrweg.
6. AssetResolver sucht vorhandene VFX (Projektil, Impact, Status). Fehlende Bausteine nur mit autorisiertem Bilddienst generieren; sonst passenden Bestand nutzen, den Entwurf vor Veröffentlichung anpassen oder die Evolution zurückstellen. Neue Grafik darf das mechanische Treffergebiet nicht falsch signalisieren. Veröffentliche erst mit passenden Assets oder vorab zulässigem Platzhalter.
7. Beim Annehmen prüft der Server für Skills erneut, ob die angebotene Elternversion noch aktiv ist, Lern-ID und Basis-ID des Angebots zum aktuellen Eintrag passen und `Zielstufe = aktuelle Stufe + 1 ≤ aktuelles Limit` gilt. Für V und VI zusätzlich `selection_id` und Training erneut prüfen. Die persönliche Version nur bei unverändertem Ausgangsstand wechseln und das Lernereignis samt Abstammung genau einmal verbuchen (Abschnitt 10.5). Veraltete Angebote verwerfen.
8. Spieler kann seinen Evolutionsweg als neue TeachingPath-Version anbieten. Verfügbarkeit, Voraussetzungen und Gildenrechte prüfen.

Das gewählte Volk gibt kulturellen Kontext. Questentscheidungen und freiwillige Lehre beeinflussen die Richtung. Crafting prüft Rezept, Werkzeug, Materialverbrauch und Ertrag. Harvesting prüft Vorkommen, Standort und Nachwachsen. `ResourceNode` braucht bei leerem Vorrat einen erreichbaren Rückweg zur Verfügbarkeit. Als Vorschlag läuft die Erholungsfrist nur während aktiver Spielzeit in dieser Welt. Die letzte Einheit kann genau einmal entnommen werden. Beide verwenden das gemeinsame Mastery-Modell mit eigenen fachlichen Regeln. Die Herstellung nutzt ein trainiertes Output-Tag-Modell und ein getrenntes kontextuelles Interaktionsmodell; Garantien, Materiallisten, Mechanik und Bewegungszugänge siehe [Spielmodi und Progression](agentic_mmorpg_play_modes_and_progression.md).

```mermaid
flowchart TD
    Practice["Skill / Craft / Harvest verwendet"] --> Valid["Server bestätigt PracticeEvent"]
    Valid --> Mastery["Mastery aggregieren"]
    Mastery --> M{"Meilenstein?"}
    M -->|nein| End["Normaler Spielfluss"]
    M -->|ja| L{"Skill am Limit von IV oder als Ultimate VI?"}
    L -->|ja| End
    L -->|nein| T["Fokus + Entscheidungen + akzeptierte Lehre"]
    T --> Retrieve["Katalog und persönliche RAG-Fakten"]
    Retrieve --> Options{"Geeignete Evolution?"}
    Options -->|vorhanden| Offer["Optionen zusammenstellen"]
    Options -->|neue Idee sinnvoll| Propose["KI: erlaubter Skill-/Recipe-/Harvest-Delta"]
    Propose --> Check["Regeln, Materie bei Skills und Balance prüfen"]
    Check --> A["VFX/Asset Resolver"]
    A --> Offer
    Offer --> Choose{"Spieler wählt"}
    Choose -->|ablehnen| End
    Choose -->|annehmen| Recheck{"Version und Auswahl aktuell, Folgestufe zulässig?"}
    Recheck -->|nein| End
    Recheck -->|ja| Commit["Version + persönliche Mastery + Facts"]
    Commit --> Share["Optional: neuen Lehrpfad publizieren"]
    Share -->|freiwillig angenommen| Future["Einfluss beim nächsten passenden Meilenstein"]
```

### 7.3 Ultimate-Auswahl wechseln und Stufen vergessen

Der Server verarbeitet `ultimate_set` jederzeit für den eigenen Charakter. Der Client übermittelt die gewünschte Gesamtauswahl, die erwartete Revision und eine Vorgangs-ID. Die Liste darf leer sein oder bis zu drei verschiedene erlernte Basis-Skills enthalten. Ein Tausch erfolgt in einem Vorgang. Eine ungültige oder veraltete Anfrage lässt die bisherige Auswahl samt Fortschritt bestehen.

```mermaid
flowchart TD
    A["Gewünschte Auswahl"] --> B{"Revision aktuell und bis zu drei eigene Skills?"}
    B -->|Nein| C["Aktuellen Stand zurückgeben"]
    B -->|Ja| D["Unveränderte Einträge samt Training behalten"]
    D --> E["Abgewählte Skills auf höchstens IV zurückführen"]
    E --> F["Für abgewählte Skills das Training und die Angebote für V und VI verwerfen"]
    F --> G["Neu gewählten Skills eine frische Auswahl-ID geben"]
    G --> H["Auswahl und Skillversionen gemeinsam sichern"]
    H --> I["Aktive Effekte und VFX für neue Anwendungen aktualisieren"]
```

- **Abwahl.** Bei V oder VI über `parent_version_id` bis zur eigenen IV zurückgehen und `current_version_id` darauf setzen. Bei 0 bis IV bleibt die aktive Variante erhalten. Den entfernten Slot samt Teilfortschritt, zugehörigen Einsichten und offenen Angeboten für V und VI verwerfen. Ein Wechsel darf keine zusätzliche Stufe verleihen.
- **Wiederwahl.** Jede neue Belegung erhält eine frische `selection_id` und startet mit null Übung für die Zusatzstufen. Für V und VI zählt nur neue Praxis ab IV bzw. V innerhalb dieser Belegung. Nach Erreichen von V den Zähler für VI neu starten. Alte Mastery-Werte, Lehrpfade, RAG-Treffer und verspätete KI-Ergebnisse dürfen keine vergessene Stufe wiederherstellen.
- **Speicherung.** Auswahländerung, erhöhte Revision und Rückstufungen als eine dauerhafte Entscheidung gemäß Abschnitt 10.5 sichern. Bei konkurrierender Evolution die betroffenen Skillversionen erneut prüfen. Wiederholte Vorgangs-IDs nur einmal anwenden. Nach Neustart gilt das bestätigte Ergebnis. Gemeinsame Varianten, Assets und der Lernstand anderer Charaktere bleiben erhalten. Für die Rückstufung genügen die bestehenden IV-Daten und VFX.

### 7.4 Skills lernen und vergessen

[SkillPlay.settle](../src/client/story/skill_play.aiml) prüft mit `SkillRules.twin`, ob eine vorhandene Fähigkeit aufgewertet wird. Neue lokale IDs verwenden unter anderem die Listenlänge. Nach dem Vergessen eines mittleren Eintrags kann dieselbe Länge erneut auftreten. Für den Serverentwurf daher stabile, niemals wiederverwendete Lern-IDs und eine Revision des persönlichen Skillbestands vorsehen.

```mermaid
flowchart TD
    A["Lernangebot oder bestätigtes Vergessen"] --> B{"Vorgang?"}
    B -->|Vergessen| F["Skill und gesamten Übungsstand zur Entfernung vormerken"]
    B -->|Lernen| C{"Neuer kampfrelevanter Basisskill?"}
    C -->|Nein| V["Lernbedingungen und Versionsstand prüfen"]
    C -->|Ja| D{"Schon 25 gelernt?"}
    D -->|Nein| V
    D -->|Ja| E{"Spieler wählt einen Kampfskill zum Vergessen?"}
    E -->|Nein| N["Bestand unverändert"]
    E -->|Ja| R["Tausch mit Verlust der bisherigen Übung vorbereiten"] --> V
    V -->|ungültig| N
    F --> W{"Revision aktuell und Grenzen im Zielbestand eingehalten?"}
    V -->|gültig| W
    W -->|Nein| N
    W -->|Ja| H["Bestand, Übungsstand, Auswahl und Ereignis gemeinsam sichern"]
```

- **Platzbedarf.** Bei 25 belegten Plätzen kann der Charakter einen neuen aktiven oder passiven Skill erst nach dem Vergessen eines kampfrelevanten Skills erlernen. Tier-Upgrade, Evolution und Ultimate-Wahl desselben Skills brauchen keinen zusätzlichen Platz. Nach jeder Änderung zählt der Server den tatsächlichen Zielbestand. Bei einem Wechsel von einer mechanischen zu einer kampfrelevanten Wirkung muss die Grenze ebenfalls gelten.
- **Vollständig vergessen.** `skill_forget` entfernt die Fähigkeit und ihren persönlichen `MasteryRecord` einschließlich Übung, Meisterschaft und Evolutionsfortschritt. Der Server verwirft das zugehörige Nutzungsprofil, offene Evolutionsangebote und gegebenenfalls den Ultimate-Platz samt Zusatztraining. Andere Skills und gemeinsam genutzte Definitionen bleiben erhalten. Die reine Ultimate-Abwahl in Abschnitt 7.3 erhält den Fortschritt bis einschließlich IV und gibt keinen Kampfplatz frei.
- **Wiedererlernen.** Der Server vergibt eine neue `learning_id` für dieselbe Basis-ID. Der Skill beginnt auf Stufe 0 mit `practice_count = 0` und `mastery_rank = 0`. Frühere Erlebnisse dürfen in der Geschichte vorkommen. Für Übung und Evolution zählt nur die aktuelle Lern-ID. Auch nach einem Neustart dürfen alte Ereignisse, RAG-Treffer und verspätete Aufträge keinen Fortschritt zurückbringen.
- **Vorschlag für den Tausch.** Den Verlust der gesamten Übung vor der Wahl anzeigen. Vergessen und Neuerwerb in einem Vorgang sichern. Bei Ablehnung, Versionskonflikt oder ungültigem Angebot bleiben Bestand, Übung und Lernquelle unverändert. Für offene Rätsel bei Bedarf eine Alternative zum vergessenen Skill prüfen, etwa eine Fackel zum Entzünden.

## 8. AIML Asset Engine, fachliche Asset Registry und 3D-Platzierungsregeln in 2D-Pixelwelt

**Zentrale Abgrenzung:** Die Asset Engine ist bereits Teil von AIML. Wir bauen weder einen zweiten Stem-Resolver noch einen zweiten GPU-Texturcache. Der fachliche Asset-Katalog in AionDB ist eine komplementäre Schicht (IDs, Versionen, räumliche Regeln, Kultur, Animationen, Provenienz und Freigabe). Der Client nutzt die vorhandene Asset Engine; der headless Server braucht keine GL-Handles. Die hier vorgeschlagene Classgroup AssetDomainRuntime ist Spielcode, nicht die namensähnliche C++-Asset-Runtime von AIML.

Ausgangspunkt ist die vorhandene Raster-/Tileset-Engine. X/Y sind Kartenkoordinaten (Spalte/Zeile); Z ist physische Höhe, nicht Sprite-Zeichenreihenfolge. Vorschlag: +X entlang Spalten, +Y entlang Zeilen; View-Projektion separat. Physische Höhe, Ground-Footprint, Collision/Support und sichtbares Überdecken sind unabhängige Begriffe. Normierte Einheiten (Tiles/Unterzellen in Fixed Point) und eine versionierte Koordinatenkonvention. Kein automatischer Schluss von Alpha-Maske auf physische Kollision. Bestehende Tile-Collision bleibt zunächst Basis. Insbesondere die vorhandene Klasse `Layers` beschreibt Welt-/Portal-Ebenen (layer_*-Tags), nicht die physische lokale Z-Höhe eines Assets; Realm-Ebene, physische Z-Höhe und Render-Tiefe (`set_z`) sind drei getrennte Konzepte.

### 8.1 Registrierung und Datenform

- AssetRecord: globale ID, Versions-ID, **fachliche** Kategorie (z.B. fence, tree, fireball), Stil/Paket, Volks-/Kultur-Tags, Binary-/Frame-Referenzen, Abmessungen, Animation, Pivot/Anchor, Policy-ID, Metadatenstatus. Technischer Asset-Kind und Stem werden in BinaryManifest bzw. AssetFrameRef geführt; kein GL-Handle in AionDB.
- AssetSpatial: belegte Zellen inkl. Höhenintervalle; solid/collision, support, walkable, render footprint, erlaubte Orientation, Platzierungsanker, Layer; Masken ggf. als komprimierte Rasterdaten mit separater Prüfsumme.
- AssetSocket: lokaler Anchor, Richtung (+/-X, +/-Y, +/-Z), Höhe, Sockettyp, Kompatibilitätsfamilie, Anschlussgröße, Verbindungspflicht und zulässige Gegenstücke.
- PlacementPolicy: source_class, target_class, Art der Beziehung, Priorität, max. Overlap, Z-Bezug, Bedingungen; Default deny für physisch unzulässige Kombinationen.
- SocketCompatibility: explizite Verweise auf Fortführungen bzw. Klassenregeln, plus Ausnahmen auf konkreter Versions-ID. Symmetrische Gegenrichtungen prüfen, gerichtete Regeln klar deklarieren.

Beispiel: Zaun-Ecke mit -X und +Y Sockets (gemäß Orientierung) akzeptiert Zaunsegmente mit +X bzw. -Y komplementärem Socket auf gleicher Höhe und in derselben Anschlussfamilie. Die Beziehung kann aus Klassenregeln abgeleitet werden, um nicht jeden Asset-Typ quadratisch mit allen anderen zu verknüpfen; explizite Referenzen für Sonderfälle. Rotierte Varianten müssen alle Sockets/Masken mitrotieren. Bäume: Kronen dürfen in der Projektion Stämme/Wurzeln verdecken und sich je nach Policy überlappen; die tatsächliche Stammkollision bleibt. Ein Grabstein kann auf Ground-Support hinter dem Baum liegen, aber nicht auf einer Krone, deren Support-Maske keine physische Tragfähigkeit für Grabsteine enthält. Keine dauerhafte negative Kollisionsregel allein wegen visuellem Überdecken.

```yaml
- enum:
    name: SocketDirection
    values: [plus_x, minus_x, plus_y, minus_y, plus_z, minus_z]

- model:
    name: AssetSocket
    fields:
      - [socket_id, string]
      - [direction, SocketDirection]
      - [x_subtile, i32]
      - [y_subtile, i32]
      - [z_subtile, i32]
      - [family_id, string]
      - [compatible_version_ids, list<string>]

- model:
    name: AssetRecord
    fields:
      - [asset_version_id, string]
      - [asset_id, string, "", { db_indexed: true }]
      - [kind_key, string, "", { db_indexed: true }]
      - [style_id, string, "", { db_indexed: true }]
      - [tags, list<string>, "", { db_indexed: true }]
      - [binary_hash, string]
      - [manifest_uri, string]
      - [spatial_ref, string]
      - [sockets, list<AssetSocket>]
      - [policy_id, string]
      - [metadata_version, i32, 1]
```

Weitere Models je Datei getrennt. Beispielindex für AionDB §45; dynamische Familie/Style/Asset-ID sind Strings, nicht Enums. Daten für kompatible Fortführung sind gezielt abrufbar, aber der Geometrievalidator bleibt verbindlich. Falls ein Asset für die aktuelle Kultur/Region ungeeignet ist, kann Look-and-Feel anders gewählt werden, ohne Physikregeln zu ändern.

### 8.2 PixelLab und KI-Curator

Ein neuer Bildauftrag ist zweite Wahl: zunächst bestehende Asset-Versionen anhand Kind, Stil, Volks-/Kultur-Fit, Größe, gewünschter Anschlüsse, Masken-/VFX-Kompatibilität abrufen. PixelLab erhält nur die bereits freigegebene Grafikbeschreibung (Look, Pixelgröße, Perspektive, Palette, Animation, gewünschte geometrische Eigenschaften und Referenzen), keinen gesamten Lore-Kontext. PixelLab liefert eine Grafik, keine verbindliche Physik. Danach KI-Curator schlägt Metadaten und Anschlussfamilien vor, unterstützt durch deterministisch aus Pixeln/Designvorgabe gewonnene Maße. Validator prüft Format, Hash, Pivot, physische Masken, Z-Support, erlaubte Socket-Richtungen, Gegenstücke, Policy-Konflikte und Probeplatzierung. Unsichere Semantik (z.B. Wurzeln, Support in Baumkrone) bleibt staged/Quarantäne, bis geprüft. Ein neuer Datensatz und neue Links werden zusammen veröffentlicht; referenzierende Orte warten. Asset-Binaries in content-addressed Ablage / Static Host, Registrierung in DB, niemals große PNG/Binärdaten in Prompts. Die vorhandene AIML Asset Engine trägt den Render-Teil bereits: Build-Assets per `gl.tex(stem)` und Runtime-Texturen per `gl.decode_texture` + `gl.register_texture`. `TileTextures.login` ist dafür eine konkrete Spielimplementierung. Nur der versionsgebundene Manifest-/Transportadapter, fachliche Prüfung und die Verallgemeinerung über Tilesets hinaus müssen ergänzt werden (8.3–8.6).

```mermaid
flowchart TD
    Need["Semantischer AssetNeed"] --> Lookup["Indexabfrage nach Typ/Stil/Familie"]
    Lookup --> Test["Socket-, Masken- und Z-Prüfung"]
    Test -->|kompatibel| Existing["Asset-Version referenzieren"]
    Test -->|kein Treffer| Budget{"Neugenerierung genehmigt?"}
    Budget -->|nein| Wait["Alternative / Platzhalter / später"]
    Budget -->|ja| Art["PixelLabGateway"]
    Art --> Stage["Datei und Manifest staged"]
    Stage --> Meta["KI-Curator: typisierte Metadaten"]
    Meta --> Verify["Validator + lokale Probeplatzierung"]
    Verify -->|unsicher| Quarantine["Quarantäne / Korrektur"]
    Verify -->|ok| Publish["Commit Asset + Metadaten + Links"]
    Publish --> Lookup
    Existing --> Map["ZoneFurnisher / Encounter / Skill-VFX"]
```

**PixelLab-Transport und Budget (Erweiterungsentwurf).** Der [Praxistest REST/MCP](agentic_mmorpg_ai_providers.md#41-praxistest-rest-402-trotz-verfügbarer-mcp-generierung) zeigt die Ablehnung von PixFlux über REST bei 0,8 verbleibenden Testeinheiten, während MCP denselben Bildbedarf mit einer Generation annahm. Unter dem bestehenden `PixelLabGateway` einen REST- und einen MCP-Adapter (HTTP/JSON-RPC `tools/call`) mit gemeinsamer interner Auftrags-ID, Budgetprüfung und Statusverfolgung vorsehen. Der MCP-Adapter übersetzt PixFlux-Größen in `width` und `height`, REST verwendet `image_size`. Tagesbonus und Testrest getrennt erfassen; PixFlux bei gesichert kostenfreier MCP-Nutzung bevorzugen. Das vorhandene REST-Tileset-Verfahren bleibt erhalten. Der Transportwechsel geschieht nur nach eindeutigem Fehlschlag ohne angenommene Bestellung. Die anschließende Asset-Aufbereitung und Registrierung bleiben transportunabhängig. Dieser Adapter ist geplant und nicht Teil der bisherigen REST-Implementierung.

### 8.3 Ist-Stand der nativen AIML Asset Engine

Gelesene Quellen: [spec/44_7_asset_registry.md](https://github.com/Pymann/aiml/blob/masterv2/spec/44_7_asset_registry.md), [spec/74_asset_use.md](https://github.com/Pymann/aiml/blob/masterv2/spec/74_asset_use.md), [asset_runtime.h](https://github.com/Pymann/aiml/blob/masterv2/src/sys/asset_runtime.h), [asset_runtime.cpp](https://github.com/Pymann/aiml/blob/masterv2/src/sys/asset_runtime.cpp), [art_runtime.cpp](https://github.com/Pymann/aiml/blob/masterv2/src/sys/art_runtime.cpp). Der Standardbranch des Sprachrepos ist `masterv2`.

| Zuständigkeit | In AIML bereits vorhanden | Im Spiel zu ergänzen |
|---|---|---|
| Build-Registry | exodus übergibt asset_directories als --asset-roots; AssetScanner scannt Directory oder Datei, klassifiziert nach Extension und prüft Literal-Stems | Bundle-Katalog mit fachlichen Metadaten importieren und gegen vorhandene Stems prüfen |
| Identität | je Asset-Kind eindeutiger Dateiname ohne Extension (Stem); unterschiedliche Kinds dürfen denselben Stem haben | globaler fachlicher asset_id, immutable asset_version_id, Hash und Frame-Referenzen |
| Texture Lookup | gl.tex(stem), Lazy Loading und gemeinsamer Engine-Cache; auch dynamische Stem-Argumente möglich | gültigen Stem aus Manifest und freigegebener Version ermitteln |
| Runtime-Texturen | gl.has_texture(stem), gl.decode_texture(encoded_buffer), gl.register_texture(stem, tex); synthetischer Stem @art:sha256 | Payload beziehen, Größe/Hash/Format prüfen, laufende Downloads deduplizieren, sichere Fehler-/Fallback-Behandlung |
| Procedural Graphics | gl.create_texture(width,height,buffer), anschließend register_texture | bestehende PlaceholderCache-/VFX-Strategie verwenden |
| Audio / Font / Data / Mesh | audio.sfx/music, gl.font(stem,size), io.read_asset, gltf.model; per-kind Auflösung; Mesh-Handles unique ohne gemeinsamen Scene-Cache | separate technische Kind-Adapter, zuerst Runtime-Texturen; keine generische Live-Registrierungs-API für diese anderen Kinds behaupten |
| Bundling | native/WASM Build-Registrierung, dynamische Lookup-Argumente aus Daten | kompatibles Client-Bundle/Manifest; live erzeugte Assets ohne Rebuild |
| Asset-use (spec/74) | parameterisierter uses_assets-Decorator, Folder-/Manifest-Auflösung und fehlende Assets als Buildfehler | deklarieren, welche ausgelieferten Assets über dynamische Stems adressiert werden; noch kein automatisches Tree-Shaking oder Depfile voraussetzen |
| Lifetime | gl.register_texture und gl.tex übergeben Textur in Besitz des Runtime-Caches (disown); keine unabhängigen GPU-Owner | Registry speichert ausschließlich Daten, Monitoring und Budget für GPU/RAM; Cache-Eviction/Hot-Reload nicht als fertig voraussetzen |

Für Bundle-Stems: lowercase/sichere Namen, keine Pfade, keine Dateiendung. Gleichnamige Texturen aus zwei unterschiedlichen Verzeichnissen sind ein Buildfehler; überlappende Roots mit derselben Datei werden dedupliziert. Suchabfragen zu Baumkronen, Kollisionsregeln und Lore übernimmt der fachliche Katalog. Sie beantwortet die technische Frage „Wie löse ich dieses Asset auf und verwende es?“. AionDB beantwortet „Welches Asset ist für diese Spielentscheidung zulässig, und in welcher Version?“.

Das Build-Asset-System in the_unknown ist bereits aktiviert: [exodus-client.json](../exodus-client.json) und [exodus-web.json](../exodus-web.json) deklarieren beide asset_directories: ["assets"]. Der Web-Build verwendet WASM/ASYNCIFY. Der vorhandene AIML Asset-Scanner registriert die Bundle-Stems und prüft statische Aufrufe; Live-Texturen verwenden später denselben technischen Lookup.

```mermaid
flowchart LR
    Build["exodus-client / exodus-web"] --> Scanner["AIML AssetScanner: asset-roots"]
    Scanner --> Bundle["Bundle-Stem-Mapping"]
    Bundle --> Engine["AIML Asset Runtime / Texturcache"]
    Server["Server + AionDB Fachkatalog"] --> Manifest["Immutable AssetVersion / FrameRef"]
    Manifest --> Client["MapGraphics / SkillFx / Animate"]
    Client -->|bundle stem| Engine
    Server --> Bytes["Freigegebene Bildbytes"]
    Bytes --> Verify["Client: Größenlimit + Hash + Typ"]
    Verify --> Decode["gl.decode_texture"]
    Decode --> Register["gl.register_texture: @art:hash"]
    Register --> Engine
    Client -->|gl.tex mit dynamischem Stem| Engine
    Engine --> Screen["Sprite / Prefab / Karte"]
```

### 8.4 Bestehende Integration in the_unknown weiterverwenden

| Code / Modell | Ist-Verhalten | Erweiterung |
|---|---|---|
| [PixelLabGateway](../src/server/pixellab/pixellab_gateway.aiml) | Wang-Tileset-Auftrag, 16 Kombinationen bei 32px, POST und Poll; TileSentence je Terrain in tilesets; BYOK-Key nur während Auftrag | vorhandenen Pfad beibehalten, versionierte AssetRequests für weitere Typen, strengere Prüfungen/Staging vor Publikation; kein GL auf Server |
| [TileSentence / save_state](../src/shared/player/save_state.aiml) | masks: list<i32>, images: `list<string>` (PNG Base64) | vorhandener kompatibler Transfer; perspektivisch pro Maske eine immutable FrameRef und separater Blob-Transport |
| [Tileset API](../src/shared/api/tileset_api.aiml) | tileset_get / tileset_order / tileset_poll | keine zweite Tileset-API; generischer Manifest-/Blobzugriff für weitere Assettypen |
| [TileTextures.login](../src/client/world/tile_textures.aiml) | base64.decode → gl.decode_texture → NEAREST → gl.register_texture(trunk_mask, tex) | gleiche Engine-Schnittstelle für NPCs, Objekte, VFX, Ausrüstung; aus immutable Frame-Mapping laden, Cache-Hit vor Decode |
| [MapGraphics](../src/client/world/map_graphics.aiml) | ImageGraphics oder PlaceholderGraphics; Methoden liefern Stem, Maße, Richtungs-/Animationsbild; generierte Boden-Sätze werden durch painted_ground gesteuert | RegistryGraphics/Resolver adaptieren; vorhandenes Interface erweitern/kompatibel halten; Stil-Gate statt unkontrolliertem Mix |
| [MapView](../src/client/world/map_view.aiml) | gl.tex(trunk), NEAREST; Objektprefab MapImage{width}x{height}; Fußpunkt-Sortierung, flache Objekte hinter Figuren | vor Lookup validierte Version/Stem und Fallback; null-sicherer Lookup; neue erlaubte Größen oder getestetes generisches Sprite/Preset; Render-Tiefe aus Fußpunkt/Layer und ggf. physischem Z ableiten |
| [MapObject / MapCollision](../src/shared/world/tile_map.aiml) | Grundfläche als Rechteck, Sonderarten begehbar, Türkoordinaten, 0/1/2 Raster | additive Versions-/Spatial-Referenz bzw. separate PlacementRecord; Kollisionsraster und Z-/Socket-Validator aus denselben serverautoritativen Metadaten |
| [EnemyImages / ObjectImages / FormImages](../src/client/world/sprite_images.aiml), [NpcImages](../src/client/world/npc_images.aiml) | vorhandene Kind-/Rollen- und Richtungs-Stems, bekannte Grafikgrößen | Manifest-gebundene Frames/Anker für neue Definitionen; Rückfall auf bestehende Stems |
| [SkillVisual / SkillFx / SkillFxView](../src/client/world/skill_fx.aiml) | definierte FxKind-Wirkungen, z.B. fireball mit Flug-/Explosionsframes, wohldefinierte Prefabgrößen/Pivots | manifestbasierte VFX-Varianten und AnimationClips; feste FxKind-Semantik bleibt; Trefferfläche/Timing aus SkillRule statt aus Bildmaßen |
| [PlaceholderCache](../src/client/world/placeholder_painter.aiml) | prüft gl.has_texture, malt RGBA mit PlaceholderPainter, gl.create_texture, NEAREST, registriert pl_*-Stems | kompatible Standardgrafik, klar getrennte Fallback-Identität; keine Registrierung eines Ersatzbilds unter echtem Inhalts-Hash |

**Konkrete Ist-Grenzen:** PixelLabGateway.tile_load akzeptiert im gelesenen Code einen TileSentence mit wenigstens einem Bild und speichert per Terrain; für Veröffentlichung eines vollständigen Wang-Satzes zusätzlich Masken 0–15 auf Einmaligkeit/Vollständigkeit, gleiche Bildmaße 32×32, Alpha-/Seam- und Stil-Fit prüfen. Bestehende Maske NW=8, NE=4, SW=2, SE=1 bleibt identisch. TileTextures.login erzeugt jede Textur neu und meldet sie unter trunk_mask an; künftig vor Decoder-Aufruf Cache-Hit nutzen und Stamm/Manifest mit Version binden. MapGraphics.ImageGraphics.painted_ground ist im Code initial 0, da bisher generierte helle Grassätze nicht zur dunklen Haut passten. Die Freigabe darf also nicht nur die Dateidimension bestätigen, sondern auch den konkreten Stil/Referenzsatz. MapView.texture ruft nach gl.tex direkt set_filter auf: für fehlende dynamische Stems vor Verwendung sichere Fallback-Prüfung ergänzen. Dies sind Quelltextbefunde, keine ausgeführten Laufzeittests.

**Lückenhafter Kachelsatz als Fehlertest.** `ZoneTravel.new_build` nutzt die einzelne Maske 15 als Hinweis auf einen vorhandenen Satz. Ein dekodiertes Bild mit dieser Maske reicht dafür heute aus. Für das neue Manifest den Satz erst dann aktiv schalten, wenn alle erforderlichen Masken und ihre Versionen verfügbar sind. Bei fehlender Maske 3 den vollständigen kompatiblen Ersatzsatz beibehalten, selbst wenn Maske 15 bereits im Cache liegt. Anschließend den fehlenden Frame gezielt nachladen und erst an einer Bildgrenze umschalten.

**AssetPrep ist nicht neu zu bauen.** Das vorhandene [Asset-Werkzeug](spec/asset_prep.md) und die Klassen unter [src/shared/assetprep](../src/shared/assetprep) bereiten Sheets, Bodentiles und Einzel-/Animationsbilder bereits auf. PrepOptions (objects/tiles/single, 32er Raster, Palette, Padding, Frames/Boxes) steuert AssetPrep.run. PixelGrid und Downscaler, BackgroundCutter/FringeCleaner, ObjectFinder und PaletteFit übernehmen messbare Bildaufbereitung; PrepItem und PrepReport liefern u.a. Name, Datei, Breite, Höhe, tiles_wide/high, art_width/height, seam und Rastererkennung, dazu manifest.json und Vorschau. Der Curator erhält kompaktes Report/Preview plus AssetNeed, schlägt nur fehlende fachliche Metadaten vor. Das gegenwärtig dateibasierte Tool kann auf dem Server in Staging ausgeführt oder mit einem geprüften Buffer-Adapter verwendet werden. Keine doppelte Freistellungs-/Downscaling-Pipeline; bereits exakte PixelLab-32px-Tiles nicht unnötig zerschneiden oder umfärben. Animationsframes auf identischem Fuß-/Kontaktpunkt ausrichten (frames/boxes). Fehlende oder zweifelhafte Prep-Ergebnisse nicht als Canon übernehmen.

```mermaid
flowchart TD
    Need["AssetNeed: fachlich und stilistisch"] --> Lookup["AionDB Registry: bereits freigegebene Version?"]
    Lookup -->|ja| Bind["Version + FrameRefs an Content binden"]
    Lookup -->|nein| Art["PixelLabGateway / neuer Art-Job"]
    Art --> Stage["Bildantwort im Staging: bytes"]
    Stage --> Prep["Vorhandenes AssetPrep / PrepOptions"]
    Prep --> Report["PNG / PrepReport / Preview"]
    Report --> Deterministic["Prüfung: Maße, Masken, Palette, Pivot, Animation"]
    Deterministic --> Curator["KI-Metadaten: physische Regeln, Kultur, Sockets"]
    Curator --> Domain["Spatial-/Fachvalidator: Testplatzierung"]
    Domain -->|ungültig| Repair["Retry oder Quarantäne"]
    Domain -->|gültig| Commit["Versioniertes AssetManifest + Hash + Metadaten"]
    Commit --> Bind
    Bind --> Client["Bestehende TileTextures / MapGraphics / SkillFx"]
    Client --> Engine["AIML Stem- und Texturcache"]
```

### 8.5 Einheitliche Asset-Referenz: Bundle und Live-Textur

Die Engine-Identität (kind + stem) ist nicht Asset-ID, Bild-Hash oder Version. Ein Baum und ein VFX können denselben Bild-Blob referenzieren, besitzen aber unterschiedliche fachliche Eigenschaften. Ein Asset kann aus mehreren Animation-/Richtungsframes bestehen; jedes Frame referenziert einen unveränderlichen Blob oder einen konkret versionierten Bundle-Stem. Folgendes ergänzende Model ist ein Vorschlag, kein bestehender Compiler-Typ. Der neue FrameRef wird per asset_version_id bzw. in einer versionsgebundenen Frame-Liste dem AssetRecord zugeordnet, statt Markdown- oder Prompt-Pfade als Quelle des Loaders zu verwenden.

```yaml
- enum:
    name: AssetSourceKind
    values: [bundle, runtime_texture]

- model:
    name: AssetFrameRef
    fields:
      - [asset_version_id, string, "", { db_indexed: true }]
      - [frame_key, string]
      - [source_kind, AssetSourceKind]
      - [engine_kind, string, "texture"]
      - [bundle_stem, string, ""]
      - [bundle_revision, string, ""]
      - [binary_hash, string, ""]
      - [encoded_bytes, i64, 0]
      - [width_px, i32]
      - [height_px, i32]
      - [pivot_x_px, i32]
      - [pivot_y_px, i32]
      - [duration_ms, i32, 0]
```

Frame-Key z.B. tile_mask_11, walk_south_2, impact_0 oder crown. AssetRecord.kind_key bleibt die fachliche Kategorie, engine_kind ist "texture" / "audio" / "font" / "data" / "mesh" (Shader separat nach tatsächlicher Runtime-Unterstützung). Runtime-Textur: stem deterministisch "@art:" + sha256 der **finalen kodierten Bytes nach Prep**, binary_hash und encoded_bytes im Manifest. Hash bezieht sich nicht auf Prompt, Asset-ID, Original vor Prep oder Position. Bundle: stem + bundle_revision; keine beliebigen Pfade oder externen URLs aus KI-Ausgaben. Client-Builder importiert den geprüften Katalog vorhandener Stems; neue Build-Assets können über asset_directories und optional AIML-Assetpackaging (spec/68) in spätere Bundle-Versionen aufgenommen werden. Live-Assets benötigen keinen Build. Wenn eine spätere Bundle-Version für einen alten Stem andere Bytes hat, explizite Versionsauflösung (neuer Stem/Bundle-Mapping oder alter Runtime-Blob), keine stille Änderung bestehender Weltinhalte.

Für dynamisch ausgewählte **mitgelieferte** Texturen kann die bestehende Asset-use-Syntax aus spec/74 genutzt werden, z.B. als Deklaration an der Bundle-Resolver-Funktion:

```yaml
- def:
    name: bundled_map_texture
    decorator: [{ uses_assets: [texture, "map/"] }]
    args: [[stem, string]]
    return: gl_texture
    body:
      - return: { call: [gl.tex, stem] }
```

"map/" ist relativ zum deklarierten Asset-Root assets. Beispiel muss mit aktuellem Compiler geprüft werden; nur tatsächlich ausgelieferte Stems. Für engere Sets kann das spec/74-Manifestformat (ein Stem je Zeile) verwendet werden. Der Decorator lädt keine Datei und registriert keine neue Runtime-Textur. Existenzprüfungen sind implementiert; unused diagnostics, Tree-Shake und Depfile-Hook laut Draft nicht vollständig implementiert. Kompilierte UI/Prefab-Texturfeldeinträge bleiben reine Stems; zur Laufzeit erzeugte Bilder werden dagegen mit dynamischem berechnetem Stem nach der tatsächlichen Registrierung gesetzt.

**Live-Textur registrieren:** Der AIML-Ausschnitt folgt den existierenden Aufrufen aus TileTextures.login, PlaceholderCache.ready und spec/44.7. Er setzt voraus, dass der autorisierte Manifest-Ref und die Bytes bereits vollständig geprüft wurden (Länge, SHA-256, erlaubtes Format, maximale Pixelgröße, erwartete Abmessungen). Keine eigene GPU-Cache-Map; nur Koordination laufender Requests je Stem. Die Funktion läuft auf dem Client mit gültigem GL-Kontext, außerhalb des synchronen Spielticks; WASM-Decode kann Asyncify/Browser-Decode nutzen.

```yaml
- def:
    name: register_verified_asset
    args: [[hash, string], [raw, buffer<u8>]]
    return: string
    body:
      - decl: [stem, string, "@art:${hash}"]
      - if: [{ eq: [{ call: [gl.has_texture, stem] }, 1] }, true]
        then:
          - return: stem
      - decl: [tex, gl_texture, { call: [gl.decode_texture, raw] }]
      - if: [{ pneq: [tex, null] }, true]
        then:
          - call: [tex.set_filter, gl.NEAREST, gl.NEAREST]
          - call: [gl.register_texture, stem, tex]
          - return: stem
      - return: ""
```

Der Rückgabestem wird an bestehende MapGraphics/SkillFx weitergegeben; z.B. gl.tex(stem) erst nach erfolgreicher Registrierung. Bei fehlendem Frame einen kompatiblen Bundle-/Placeholder-Stem ausgeben, nicht einen erfundenen oder ungeprüften @art-Stem. Das Cache-Hit-API bedeutet „bereits gecacht“, nicht „Bundle-Datei existiert“. Bundle-Stems auflösen über vorhandene Asset Registry, nicht aus gl.has_texture==0 auf Nichtexistenz schließen. Vermeide paralleles Decode/Overwrite desselben Hash-Stems: asset_runtime.cpp schreibt bei register_texture in g_tex_cache und disown-t die Textur, aber ersetzt keinen persistierten Blob und implementiert keine sichere Eviction alter Einträge. Keine wiederholte Registrierung mit neuem Handle, keine manuelle Freigabe registrierter Shared-Handles, keine Überschreibung von Bundle-/Placeholder-Stems. Der vorgeschlagene Single-Flight-Adapter schützt vor redundanten Dekodierungen/Registrierungen; er ist kein weiterer GPU-Cache. Null-/Decode-Fehler, Kontextverlust/Neustart und native/WASM-Lasttest separat prüfen.

**Wichtiger Grafiktest für den Feuerball.** [SkillVisual.kind_of](../src/client/world/skill_fx.aiml) wählt nach Heilung und Verlangsamung für `area` oder `group` pauschal `FxKind.acid`. Erst danach wird elementarer Schaden zum Feuerball. Ein Feuerball mit Flächenziel kann deshalb Säure zeigen. Das betrifft die Anzeige und beweist keinen Giftschaden. [test_skill_fx](../test/unit/test_skill_fx.aiml) enthält bereits Gift auf Fläche und Feuer auf Einzelziel. Ergänzen sollte man Feuer auf Fläche, Frost auf Einzelziel und Feuer ohne passendes Bild. Zuerst eine bestätigte VFX-Referenz der Skill-Version auswerten, sonst ursprüngliche Materie, Element und Wirkung gemeinsam mit der Zielform prüfen. Auch ein freigegebener Feuer-Effekt mit Gesteinsprojektil ist für diesen Skill unzulässig. Als Ersatz einen neutralen, räumlich korrekten Gefahrenbereich anzeigen. Eine größere Reichweite oder Fläche kommt ausschließlich aus der bestätigten Spielregel.

### 8.6 Asset-Manifest, Transport und Animation im MMO

- **Server/Import:** AionDB speichert versionsgebundene AssetFrameRefs, fachliche AssetRecord-/Spatial-/Socket-Daten, BinaryManifest und status; Dateien/Blobs hashadressiert (bestehende tilesets Base64 als kompatibler Übergang). Nach validierter Staging-Ausgabe persistieren, atomar Metadaten/Manifest zugänglich machen. Headless Server validiert Bilddaten mit AssetPrep/Image-Operationen, nie GPU-Texturen.
- **Client:** Zone-/Episode-/Skill-Version liefert schlanke Manifest-IDs für tatsächlich benötigte Frames. Autorisierte Blob-Endpunkte am bekannten Server/Static-Dienst, nicht beliebige KI-generierte URLs. Pakete limitiert, gleiche Byte-Hashes deduplizieren; Fetch, Hashprüfung, Decode und Engine-Register asynchron/gebündelt. Die Engine besitzt den Texturcache, optional ein begrenzter Disk-/Browsercache hält **kodierte** Bytes (kein GL-Handle). Wasm/Neustart: Texturcache ist flüchtig, aus geprüftem Blob wieder registrieren.
- **Wang-Tiles:** TileMap.sentence_layer und sentence_trunk bleiben im Legacy-Format; neue versionierte Zuordnung (tileset_version_id, mask) → FrameRef → Engine-Stem. Nicht denselben GPU-Handle unter zahlreichen Alias-Stems registrieren; idealer Resolver bildet trunk+mask auf den kanonischen Hash-Stem ab. Bestehende Zonen rekonstruieren über Plan+Seed+fixierte Asset-Versionen, nicht die jeweils neuesten Varianten.
- **Objekte:** RegistryGraphics erweitert die vorhandene MapGraphics-Familie und kennt Dimension, Render-Pivot, Source und Fallback. MapView instanziiert heute feste MapImage-Größen (settlement_prefabs.aiml); zunächst nur vorhandene kompatible Maße, später ein getesteter datengesteuerter generischer Sprite/Preset. Physische Fußfläche unabhängig von Breite/Höhe des Renders. Placer verwendet MapCollision/SpatialValidator, Renderer verwendet Manifest. Keine willkürlichen neuen Prefabs pro Asset vom LLM schreiben lassen.
- **NPCs/Monster/Form:** AnimationClip pro Version mit motion, facing, FrameRefs, Timing/Loop, Anker und Größe; Engine-Stems dynamisch über denselben Resolver. Vorhandene EnemyImages/NpcImages/FormImages als Fallback. Kultur/Völker-/Anatomie-Tags für Auswahl und Stil; Kollisionsdaten nicht aus visuellem Frame ableiten.
- **Skill-VFX:** SkillVariant referenziert VfxDefinitionVersion. Diese beschreibt Projectile-/Impact-/Aura-Clips, AttachPoint, Dauer/Frames und ggf. geprüfte Render-Skalierung. Beispiel: Feuerball-Bolt aus bestehendem FX-Satz reuse, erweiterte AoE bekommt ggf. neue Impact-Frames. VfxDefinition ist Darstellungsdaten, dauerhafte SkillEffectRow die Mechanik. SkillFxView übernimmt Abspielen; HitRoll/CombatSupplies bleibt autoritativ. Die vorhandenen FxKind-Ordinals und Bilder bleiben kompatibel, neue Kombinationen aus bekannten Visual-Bausteinen dynamisch per ID. Gleichmäßige Pivots, Effektgebiet und Telegraphs prüfen. Temporäre oder ungeprüfte VFX dürfen nicht als veröffentlichte Frame-Referenz einer Skill-Version gespeichert werden.
- **Cache-/Speicherbudget:** Engine-Spec markiert last_used, Eviction und Re-Load-/Pin-Verhalten als TODO. Kein unendliches Ansammeln einzigartiger Texturen im langen MMO-Client. Priorität sichtbare Zone und aktive Skills, begrenzte Prefetch-/Upload-Rate und Quoten je Szene/Sitzung; Wiederverwendung bestehender Hashes. Bei erreichtem Budget keine weitere unbeschränkte Registrierung (Fallback statt Absturz). Bevor unbegrenzte Realm-Reisen produktiv sind: Engine-Cache-Lifetime/Eviction über AIML selbst implementieren bzw. sicher nachweisen (pinned Prefabs/Materialien, GPU-Freigabe exakt einmal, erneutes Register nach Eviction). Nicht im Spiel manuell freigeben, solange Engine-Cache den Handle besitzt. Compile-time Asset hot reload wird nicht vorausgesetzt.

Die Render-Abhängigkeit ist auch im Fehlerfall rein visuell: ein fehlendes PNG darf eine gemeinsam veröffentlichte Kollision, Position, Belohnung oder Trefferwirkung nicht verändern. Bietet die Fallback-Grafik keinen korrekten Telegraph/Fußpunkt für eine neue Mechanik, dann diese nicht freigeben bzw. Zugriff bis korrekter Darstellung sperren. Spieler sehen dieselbe Asset-Version, selbst wenn lokale Render-Optionen (Placeholder/Image) unterschiedlich sind.

```mermaid
sequenceDiagram
    participant S as Server / Commit Coordinator
    participant D as AionDB + Blob-Ablage
    participant C as Client Asset-Adapter
    participant E as AIML Asset Engine
    participant V as MapView / SkillFxView
    S->>D: Version + FrameRef + Hash veröffentlichen
    S-->>C: Zone/Skill und Manifest-Referenz
    C->>C: Version und Zugriffsrecht prüfen
    C->>E: gl.has_texture(art-stem)
    alt Runtime-Stem bereits geladen
        E-->>C: Cache-Hit
    else Runtime-Textur fehlt
        C->>S: Blob per Frame-Referenz anfordern
        S->>D: Nach Autorisierung Bytes lesen
        D-->>S: Kodierte Bytes
        S-->>C: Kodierte Bytes
        C->>C: Hash, Länge, Format und Version prüfen
        opt Prüfung erfolgreich
            C->>E: gl.decode_texture
            opt Textur gültig
                C->>E: NEAREST und gl.register_texture
            end
        end
    end
    C-->>V: Gültiger Stem oder kompatibler Fallback
    V->>E: gl.tex mit aufgelöstem Stem
    E-->>V: Gemeinsamer Texturhandle
```

## 9. Welt, Gegner, Rätsel, individuelle Episoden

WorldFragment/ZonePlan bleiben Eingabegrenze der Weltgeneration; der Generator erhält semantische Orte/Bedarfe, nicht LLM-Tile-Koordinaten. RegionPlanner kennt Biome, Völker, Königreiche und deren Kapazitätsgrenzen. Königreiche sind begrenzte, zusammenhängende Gebiete mit politischen Beziehungen, nicht pro Spieler neue Reiche. Eine Welt hat versionierte Regionen und Portal-Endpunkte; ein Portal verknüpft freigegebene Welt/Zonen-IDs. Beidseitige bzw. gerichtete Übergänge, Spawn-Punktvalidierung und Berechtigungen prüfen; kein willkürliches Teleportieren.

**Zwei vorhandene Wege müssen zusammengeführt werden.** [ZoneTravel.new_build](../src/client/world/zone_travel.aiml) erzeugt ein Fragment lokal, setzt den Ausgang und kann die neue Zone direkt betreten. Im getrennten RPC-Pfad prüft [GameApiServer.fragment_submit](../src/server/api/game_api_server.aiml) zuerst, ob der Ausgang bereits vergeben ist. In diesem Fall liefert er die bereits bestehende Ziel-ID zurück. Ein lokaler Entwurf darf im MMO erst nach dem Abgleich spielwirksam werden. Auch der zweite Client lädt über `zone_get` die bestätigte Zone einschließlich Rückweg und verwirft widersprechende lokale Vorschläge. Fortschritt und Loot gehören zur bestätigten Version. Den Auftrag für teure Varianten erst nach der Reservierung auslösen.

Im aktuellen [Layers-Modell](../src/shared/world/layers.aiml) verbinden Portale Zonen derselben Ebene, Tore führen in eine andere Ebene. [Welten und Portale](spec/world_and_portals.md) entwirft zusätzlich Reisen zwischen Realms. Die Übergangsdaten sollten kenntlich machen, ob sich nur Zone, Ebene oder die zuständige Welt ändert. Eine andere Ebene im selben Realm braucht keine Übergabe des Inventars an einen zweiten Server.

Als Reservierung für einen offenen Ausgang bietet sich `(realm_id, from_zone_id, direction)` an. Der vorhandene [Zonenvertrag](../src/shared/world/zone.aiml) verwendet `realm_id`. Die Bezeichnung `world_id` in den vorgeschlagenen Tabellen meint denselben Weltbezug. Falls später mehrere Zugänge dieselbe Zielkoordinate erschließen, zusätzlich deren kanonische Ziel-ID gemeinsam prüfen. Bei gleichzeitiger Erkundung nur ein GenerationJob; andere Spieler warten oder nutzen den bestehenden Ort. Publizierte Weltinhalte sind grundsätzlich für alle berechtigten Spieler sichtbar, persönliche Questschritte und Entscheidungen sind nur für den jeweiligen Charakter wirksam. Konflikte um einmalige Weltzustände werden vom Server seriell entschieden und den persönlichen Episoden als aktueller Canon übergeben. Persönliches Rätsel kann in gemeinsamem Raum über individuelle Interaktionsflags oder klar abgegrenzte Instanz laufen; gemeinsame Rätsel haben atomaren gemeinsamen Zustand.

| Definitionsmodell (Vorschlag) | Inhalt | Verweise |
|---|---|---|
| World / Region / Kingdom / Portal | Welt, Kapazität, Biome, Politik, Übergänge | Zone, Culture, Relation |
| RealmTransfer | Vorgangs-ID, Charakter, Quelle, Ziel, Version, Übergabestatus | Inventar, Fähigkeiten, Guthaben |
| PlaceDefinition / PlaceInstance | semantischer Ort, Layout, Interaktionspunkte | ZonePlan, AssetVersion, Sockets |
| Culture / People | Volk, Ortsstil, Kleidung/Silhouetten, Sprache/Namen, Glaubens-/Geschichtsregeln | CanonFact, AssetStyle, Faction |
| Faction / Guild / Clan | Mitgliedschaft, Rechte, Beziehungen, geteilte Ziele | Character, Culture, Region |
| NpcDefinition / NpcState | Rolle, Volk, Motivation, Verfügbarkeit, Lebendstatus | Place, TeachingPath, Faction |
| MonsterDefinition / EnemyInstance | Grundtyp, Habitat, CombatSupplies, Behavior, Drop-Regeln | Enemy, AssetVersion, SkillVariant |
| BossPhase | Trigger, Phase, Aktionen, Grenzen, Telegraphs | MonsterDefinition, Puzzle, SkillRule |
| ItemDefinition / InventoryEntry | typisierte Eigenschaft, Wirkung, Herkunft, Menge | Recipe, Asset, Skill, Owner |
| Recipe / ResourceNode | Werkzeuge, Materialien, Technik, Bestand, Ertrag und Erneuerung | Progression, Place, Item |
| PuzzleDefinition / PuzzleState | Instanz-/Scope-Regel, Knoten/Transitions, Hint-Level, Cleanup | Place, Item, Skill, QuestStep |
| QuestDefinition / Episode / QuestState | Ziele, Prereqs, Verzweigungen, Rewards, persönlicher Fortschritt | Character, NPC, Place, allg. ContentNeed |

Bestehende gleichartige Models erweitern oder referenzieren statt redundant definieren. Völker/Kulturen sind keine monolithischen Charaktereigenschaften: Canon liefert konsistente Herkunft, Fraktionen, Stil und lokale Normen, NPCs bleiben individuell. Clan/Gilde ist Mitgliedschaft plus Rechte und Historie, kein Zwang zur Personalentwicklung. Fraktionswechsel/Austritt aktualisiert Beziehungen und Zugang, überschreibt nicht den bisher erlebten Canon.

**Verbindliche Weltregeln für den Server**

| Vorgang | Prüfung und Ergebnis im Entwurf |
|---|---|
| Weltfortschritt | Änderungen der gemeinsamen Geschichte auf bestätigte Spielerhandlungen zurückführen. Bei Abwesenheit eines Charakters wirken die Handlungen der anderen weiter. Ohne Mitwirkung entstehen keine neuen Weltereignisse. Beim Login Änderungen seit der letzten bekannten Version lesen. Keine Alterung simulieren. |
| Herrschaft und Gründung | Spieler dürfen nur Gilden gründen. Spieleraktionen zur Gründung von Religionen, Magieschulen, Clans und Königreichen oder zur dauerhaften Übernahme oder Zerstörung eines Reiches ablehnen. Auch indirekte Änderungen durch Agenten und Quests prüfen. Das Teilen eines Lehrpfads bleibt zulässig. |
| Dauerhafter NPC-Tod | Lebensstatus und Ereignis für dieselbe `npc_id` festschreiben. Betroffene Quests erhalten eine erreichbare Folge, Lehrerangebote werden aktualisiert. Alte Dialoge und RAG-Treffer bleiben historische Quellen. Ein Nachfolger erhält eine eigene ID. |
| Weltenwechsel | Alle Gegenstände samt Instanz-IDs und Mengen, alle Fähigkeiten mit Versionen, Übungsstand und Ultimate-Auswahl sowie sämtliche Währungen mit ihren Beträgen erhalten. Beim Wechsel der Zuständigkeit Quellstand gegen weitere Ausgaben sichern, Übergabe einmalig bestätigen und erst am Ziel wieder freigeben. Bei Verbindungsverlust denselben Vorgang fortsetzen. |

### 9.1 Rätsel als überprüfbare Grammatik

Aus vorhandenen Typen figure_eight, circle, sequence, braziers, hidden_step wird ein erweiterbares System. PuzzleCondition- und PuzzleAction-Cascades können die gleichen Regeln für Ausführung, Hinweiserzeugung und Solver verwenden: interact, press, trace_pattern, socket_match, order_is, count, switch_state, unlock, grant_clue, reset. Engine definiert Semantik, die KI wählt die Kombination und Hinweise aus Lore. Rätselzustand ist endlicher Automat mit Start, Akzeptanzzuständen und Rücksetzbarkeit. PuzzleSolver sucht über erreichbare Zustände/Inventare/Gegner-/Skillvoraussetzungen innerhalb einer Grenze; unlösbare oder nicht in begrenzter Zeit verifizierbare Vorschläge werden abgelehnt oder vereinfacht. Keine Fertigkeit verlangen, die aufgrund der individuellen Skill-Lotterie unerreichbar ist: alternative Methode, Quest-Werkzeug oder freier Zugang. Hinweise müssen in Welt/Lore vorhanden sein, nicht nur in LLM-internen Texten. Gemeinsame Interaktionen und Loot gegen paralleles Doppellösen absichern.

### 9.2 Einmaligkeit von Nicht-Standardquests

Eindeutige Episode bedeutet mehr als neue Namen oder zufällige IDs. Aktualisiere zwei voneinander getrennte Indizes:

1. Exaktes, kanonisches Struktur-Fingerprint über geordnete Ziele/Schritte, entscheidende Beziehungen, Voraussetzungen, Verzweigung, Konflikt, Kontextklassen; volatile generierte IDs/Prosa werden entfernt bzw. auf Rollen normalisiert. Reihenfolge von Schritten erhalten, nur tatsächlich ungeordnete Mengen sortieren. Hash algorithm_version + canonical encoding.
2. Ähnlichkeitssignatur (z.B. normalisierte Ziel-/Beziehungs-/Mechanik-Tags, später optional semantischer Vektor) erkennt minimale Umformulierungen trotz abweichendem Hash. Schwellwerte anhand Fixture-Korpus bestimmen, keine absolute semantische Garantie versprechen.

**Verbindliche Vergabe bei Annahme.** Für eine individuelle Quest darf der Server bei der Vorschau einen kurzlebigen Eintrag `offered` anlegen. Ablehnen oder Ablauf gibt eine solche Reservierung frei. Erst bei Annahme prüft der Server Angebot, Voraussetzungen, Weltstand und Fingerprint erneut. Er sichert den Übergang zu `accepted`, die eindeutige Vergabe und den persönlichen Fortschritt in einer dauerhaften Entscheidung gemäß Abschnitt 10.5. Wiederholungen derselben Annahme liefern dieselbe Episode. Ein späterer Abbruch gibt ihren Fingerprint nicht wieder frei.

Für die weltenübergreifende Prüfung bei Wechsel des Fingerprint-Verfahrens historische Abdrücke neu berechnen oder während der Umstellung beide Versionen vergleichen. Ein anderer Versionspräfix allein würde alte Quests erneut zulassen.

Wiederholbare Standardquest-Typen erhalten explizite Markierung und eigene Cooldown-/Reward-Regeln. Nur die bestätigte Annahme bindet die individuelle Episode dauerhaft. Andere Spieler dürfen den entstandenen Ort, Gegner oder freigeschaltete Handlungsoptionen erleben, aber nicht denselben individuellen Questablauf erhalten. Orte, Figuren und Gegner können wiederkehren. Die globale Prüfung erhält abstrahierte Fingerprints. Den persönlichen Verlauf sieht nur der berechtigte Spieler.

```mermaid
flowchart TD
    Player["Charakter tritt in Zone ein / Ereignis"] --> Z{"Zone vorhanden?"}
    Z -->|nein| Lock["Eindeutigen Zone-Key reservieren"]
    Lock --> Plan["ZonePlan und Asset Resolver"]
    Plan --> Shared["Publizierte gemeinsame Zone"]
    Z -->|ja| Shared
    Shared --> NPC["NPCs / Gegner / Rätsel / Orte"]
    NPC --> E["Persönlicher EpisodePlan"]
    E --> Can["Canon und Voraussetzungen"]
    Can --> Standard{"Standardquest?"}
    Standard -->|ja| Rules["Wiederholungsregeln"]
    Standard -->|nein| Finger["Globaler Fingerprint + Ähnlichkeitscheck"]
    Finger -->|Duplikat| Budget{"Weitere Variante im Budget?"}
    Budget -->|ja| E
    Budget -->|nein| Defer["Angebot vertagen oder explizite Standardquest"]
    Finger -->|neu| Offer["Unverbindliches Angebot"]
    Offer --> Decide{"Spieler nimmt an?"}
    Decide -->|Nein oder abgelaufen| Free["Etwaige Reservierung freigeben"]
    Decide -->|Ja| Check{"Noch gültig und eindeutig?"}
    Check -->|Nein| Budget
    Check -->|Ja| Commit["Vergabe und Episode gemeinsam speichern"]
    Rules -->|zulässig und angenommen| Personal["QuestState pro Charakter"]
    Commit --> Personal
    Personal -->|öffentliche Folge separat geprüft| WorldEvent["Freigegebene Weltänderung"]
    WorldEvent --> Shared
```

## 10. Datenbanken und Haltbarkeit

**Empfehlung für die erste Fassung.** Die vorhandenen JSON-KV-Sammlungen und typisierten Indizes eignen sich als Startpunkt für Kataloge und Suchdaten. Für dauerhafte gemeinsame Änderungen an Inventar, Questvergabe, Weltverbindungen oder Belohnungen ist die Speicherentscheidung offen. Schon ein einzelner Serverprozess kann zwischen zwei Schreibvorgängen abbrechen. Die bisherige Empfehlung, erst bei mehreren Servern einen transaktionalen Speicher zu prüfen, greift deshalb zu kurz.

| Bedarf | AIML-/Speicher-Technik | Einsatzentscheidung |
|---|---|---|
| Existierende Persistenz | `Kv<string:string>` im AionBackend | Beibehalten, kompatible API |
| Neue registrierte Definitionen | `Kv<string:Model>` + db_indexed | Schrittweise nutzen, bevorzugt native Server |
| Welt-/Beziehungsgraph | Indexed RelationRecord + begrenzte Adjazenzabfragen | Kein separates Neo4j erforderlich |
| Keyword-/Tag-RAG | KV, Indexfelder, vorhandener KeywordSieve | Standard |
| Semantische Ähnlichkeit | VecStore mit linearer Kosinussuche im geprüften Stand | Optional nach Messung, mit Embedding-Provider |
| Positions-/Kampfkomponenten | `Store<T>`, column/row, db.run_system | Optional für Hot Loop/ECS; Benchmark zuerst |
| Telemetrie/Replays | `TimeSeries<T>` | Optional, nicht Autorität für fachliche Commits |
| Grafiken | Bestehende AIML Asset Registry/Runtime für Bundles und GPU-Cache; content-addressed Bilddatei, Manifest in KV; später Objektstore/CDN | Bestehende tilesets Base64 kompatibel lassen; neue Binärdaten nicht in Prompts, GL-Handles nie in DB |
| Cache | Bestehende ai_cache + begrenzte In-Memory-Caches | Keine zusätzliche Redis-Instanz im MVP |
| Verbindliche Änderungen über mehrere Schlüssel | Transaktionsfähiger Speicher, z. B. PostgreSQL über einen noch zu prüfenden Adapter, oder nachweislich haltbares Journal mit Wiederanlauf | Vor Freigabe von dauerhafter Questvergabe und Besitzwechsel entscheiden, auch bei nur einem Server |

AionDB2 wird in spec/31 §11 separat beschrieben. Die Planung stützt sich auf das bestehende Backend. `db.reload_kv` kann persistierte Daten neu lesen. Für mehrere Realm-Prozesse bleiben die Schreibzuständigkeiten und der Konfliktschutz gesondert zu lösen. Jeder Realm braucht eine eindeutige Schreibzuständigkeit und spielweit eindeutige Episoden brauchen eine gemeinsame Vergabestelle.

### 10.1 Ist-Situation und Persistenzlücke

Der feste Verteiler in [AionBackend](../src/server/store/aion_backend.aiml) kennt sieben Namen. Das sind `characters`, `character_zones`, `quest_books`, `character_index`, `tilesets`, `ai_cache` und `world_zones`. Für einen unbekannten Namen liefert `slot` nach einer Fehlermeldung −1, `read` liefert einen leeren String und `write` sowie `remove` erreichen keinen Store. Vier weitere Namen werden im Spielcode tatsächlich verwendet.

| Fehlender Name | Aufrufer | Wirkung bei Nutzung dieses Adapters |
|---|---|---|
| `character_facts` | [CharacterRepository](../src/server/store/character_repository.aiml) | Fakten fehlen beim nächsten Lesen. Eine Migration aus einem alten Save kann die einzige Kopie entfernen. |
| `chronicles` | [ChronicleKeeper](../src/server/ai/chronicle_keeper.aiml) | Der RAG-Kontext verliert die bisherige Chronik. |
| `guilds` | [GuildKeeper](../src/server/guild/guild_keeper.aiml) | Änderungen am gemeinsamen Gildenstand überleben im betroffenen Speicherpfad keinen Neustart. |
| `ai_usage` | [TokenLedger](../src/server/ai/token_ledger.aiml) | Der Verbrauch je Auftragsart lässt sich über diesen Adapter nicht fortschreiben. |

**Kritischer Migrationspfad.** [GameApiServer.facts_move](../src/server/api/game_api_server.aiml#L165-L183) kann das ursprüngliche `state.facts` leeren und den Save schreiben, selbst wenn das Ziel fehlt, die Validierung fehlschlägt oder bereits abweichende Fakten existieren. Auch `character_save` leert die Liste. `facts_for` kann eine erfolgreiche Übergabe melden, obwohl der Adapter keine Speicherung bestätigt. Das ist ein Befund aus dem Quellcode. Welche Spielstände diesen Pfad bereits durchlaufen haben, ist unbekannt. Die aktuelle Remote-API stellt die meisten dieser Funktionen noch gar nicht bereit.

**Reihenfolge der Reparatur als Vorschlag**

1. Vor dem ersten migrierenden Laden eine wiederherstellbare Kopie anlegen. Alle elf Namen zentral erfassen und beim Start mit den Fähigkeiten des Backends vergleichen. Fehler, fehlender Schlüssel und leere Liste brauchen unterscheidbare Ergebnisse.
2. Quellversion mitführen, Eingabe prüfen und nur in ein leeres oder bereits inhaltsgleiches Ziel übernehmen. Bei Konflikt beide Fassungen behalten. Fehler über Repository und API an den Aufrufer weitergeben.
3. Am Ziel Inhalt und Version nach dauerhaft bestätigtem Schreiben überprüfen. Erst dann darf die alte Kopie in einem getrennten, wiederholbaren Schritt entfernt werden. Bis dahin gilt die alte Version, auch auf allen Save-Pfaden. Ein Read direkt nach Write im selben Prozess reicht als Haltbarkeitsnachweis nicht aus.
4. [test_server_storage](../test/unit/test_server_storage.aiml) prüft u. a. Tilesets und zwei ServerCore-Instanzen im selben Prozess. Ergänzend Prozess A schreiben und beenden, Prozess B auf demselben Datenpfad lesen lassen. Für jeden Namen Schreiben, Ändern, Löschen, Neustart sowie gescheiterte Übernahme prüfen. Der [Server-Smoke-Test](../src/server/server_main.aiml) mit positivem `TU_TICKS` benutzt den Arbeitsspeicher.

AionBackend bleibt nativer Host-Import; Client/WASM darf nicht davon abhängen. DataStore/KvBackend behalten ihren öffentlichen Vertrag. Ein RegistryStore als vorgeschlagener Fachadapter hält neue typisierte Handles, mit gleicher fachlicher Semantik im Memory-/Testadapter. Browser-/DeviceBackend dient lokalem/offline Prototyp, nicht als MMO-Serverautorität.

### 10.2 Collection-Schema (Zielbild)

Die Tabelle ist ein Katalog möglicher Datenmodelle für spätere Ausbaustufen. Zunächst nur die Daten für einen spielbaren Durchlauf anlegen. Das Präfix `tu_v2_` ist ein Vorschlag für neue AionDB-Sammlungen. Bestehende Namen und Typen zusammenhalten. Welche Daten nur eine wiederherstellbare Sicht sind, hängt von der Wahl des verbindlichen Speichers in Abschnitt 10.5 ab. Die Indexspalte nennt geplante Suchfelder. Erst nach Ergänzung eines Feldes und seiner `db_indexed`-Markierung im jeweiligen Model ist die Abfrage verfügbar. Schlüssel eindeutig kodieren.

| Suffix | KV-Key | Value | Wichtige sekundäre Indizes / Scope |
|---|---|---|---|
| definitions | definition_version_id | DefinitionHeader | definition_id, kind_key, visibility_key |
| asset_versions | asset_version_id | AssetRecord | asset_id, kind_key, style_id, tags |
| spatial | spatial_id | AssetSpatial | kind_key, policy_id |
| placements | instance_id | PlacementRecord | world_id, zone_id, asset_version_id |
| socket_links | edge_id | SocketCompatibility | from_family, to_family, from_version |
| placement_policies | policy_id / version | PlacementPolicy | source_class, target_class |
| skill_variants | variant_version_id | SkillVariant | base_skill_id, school_key, tags |
| enemy_defs | definition_version_id | MonsterDefinition | species_key, habitat_key, tags |
| boss_phases | phase_version_id | BossPhase | boss_version_id |
| item_defs | item_version_id | ItemDefinition | type_key, tags |
| recipes | recipe_version_id | Recipe | material_ids, craft_key |
| resources | resource_instance_id | ResourceNode | zone_id, resource_key |
| worlds | world_id | WorldRecord | realm_key |
| regions | region_id | RegionRecord | world_id, kingdom_id |
| zones | encoded world_id + coords | ZoneRecord | world_id, region_id |
| portals | portal_id | PortalRecord | source_world_id, target_world_id |
| places | instance_id | PlaceRecord | zone_id, kind_key |
| cultures | culture_id | CultureRecord | people_key, style_id |
| guilds | guild_id | GuildRecord | world_id, culture_id |
| memberships | membership_id | Membership | character_id, guild_id |
| relations | edge_id | RelationRecord | from_id, to_id, predicate_key, scope_key |
| npcs | npc_id | NpcRecord | world_id, zone_id, culture_id, faction_id |
| npc_knowledge | npc_id + scope_key + knowledge_id | NpcKnowledge | npc_id, scope_key, source_event_id |
| npc_threads | npc_id + scope_key + thread_id | NpcThread | npc_id, scope_key, state_key |
| npc_offers | offer_id | NpcOffer | character_id, npc_id, thread_id, state_key |
| preparation_queue | need_key | PreparationNeed | kind_key, state_key, rules_version |
| puzzles | puzzle_version_id | PuzzleDefinition | kind_key, tags |
| puzzle_states | puzzle_id + instance_scope | PuzzleState | scope_key |
| episodes | episode_id | Episode | character_id, zone_id |
| quest_fingerprints | algorithm_version + hash | QuestReservation | state_key, episode_id |
| realm_transfers | transfer_id | RealmTransfer | character_id, state_key |
| mastery | character_id + domain + base_id | MasteryRecord | character_id, base_definition_id |
| ultimate_selection | character_id | UltimateSelection | character_id |
| teaching_paths | path_id + version | TeachingPath | teacher_id, visibility_key |
| teaching_acceptance | learner_id + path_id | TeachingAcceptance | learner_id |
| canon | fact_id | CanonFact | scope_key, subject_id, predicate_key, tags |
| memory_summary | scope_key + period_id | MemorySummary | scope_key, tags |
| generation_jobs | job_id | GenerationJob | scope_key, state_key, idempotency_key |
| staging | draft_id | DraftRecord | job_id, stage_key |
| commits | commit_id | CommitManifest | state_key |
| events | scope_key + sequence | DomainEvent | entity_id, event_key, commit_id |
| outbox | message_id | OutboxRecord | commit_id, delivery_state |
| asset_manifest | binary_hash | BinaryManifest | media_key; persistente Blob-/Hash-Identität, kein Engine-Handle |
| asset_frames | asset_version_id + frame_key | AssetFrameRef | asset_version_id; Bundle-Revision/Stem oder Runtime-Hash, Maße und Pivot |

Definitions-Header und spezifische Model-Daten werden über CommitManifest konsistent gehalten; nicht zwei konkurrierende Datenwahrheiten schaffen. Registry-IDs an den Rändern auflösen, nicht tief verschachtelte Objektkopien in jedem Save. Welt-/Zonen- und Charakter-State-Migration erst nach Tests; bestehende Spieler nicht verlieren.

```mermaid
flowchart LR
    Services["Servergruppen"] --> R["RegistryStore / DataStore"]
    R --> Legacy[("tu_* JSON KV")]
    R --> Typed[("tu_v2_* typed KV")]
    Typed --> Idx[("db_indexed Sidecars")]
    Typed --> Facts[("Canon / Beziehungen / Ereignisse")]
    Facts --> RAG["ContextAssembler"]
    Vec[("optional VecStore")] -. Kandidaten-IDs .-> RAG
    Typed --> Manifest[("Asset Manifest")]
    Manifest --> Files[("Asset-Binaries")]
    Writer["Entscheidung aus 10.5"] --> Events["Bestätigte Ereignisse und Outbox"]
    Events -->|aktualisieren| Typed
    R --> ECS[("optionaler ECS-Speicher")]
    R --> TS[("optional TimeSeries Telemetrie")]
```

### 10.3 Typisierte Registry und Indexabfragen in AIML

Spec/31 §6 und spec/45 beschreiben genau diesen Ansatz. Illustrativer Ausschnitt der Methode des vorgeschlagenen RegistryStore, auf dem vorhandenen AssetRecord-Model. Die Öffnung passiert je physischem Store ausschließlich einmal am zentralen Owner; nicht bei jeder Anfrage.

```yaml
- class:
    name: RegistryStore
    members:
      - [asset_versions, Kv<string:AssetRecord>]
    methods:
      - def:
          name: open_assets
          access: public
          body:
            - set: [<.asset_versions, { call: [db.open_kv, "tu_v2_asset_versions", {persist: true}] }]
      - def:
          name: find_asset_kind
          access: public
          args: [[kind, string]]
          return: list<string>
          body:
            - return: { call: [<.asset_versions.findings_by, "kind_key", kind] }
      - def:
          name: find_asset_tag
          access: public
          args: [[tag, string]]
          return: list<string>
          body:
            - return: { call: [<.asset_versions.findings_by, "tags", tag] }
```

Query-Beispiel: Kandidatenlisten für kind_key = "fence", style_id = "forest_village", tags = "socket_x" schneiden, Sichtbarkeit und Freigabe prüfen, danach exakt räumliche Kompatibilität, Ranking und Top-K. Indexfeldnamen müssen Literale sein. db_indexed auf string, i32, i64, `list<string>` (letzteres Mitgliedschaft), lower-Modus für Suchbegriffe. Keine range-/complex-join-Annahme. Möglichst früh kleine Key-Listen bilden, dann nur benötigte Records abrufen, Borrow-Lebensdauer/Handle-Eigentum (spec/31, spec/61) beachten, keine Ref über Löschung/Reload/await. Get-copy nur für benötigte unabhängige Kopien. Für eine 1:1-Zuordnung steht finding_by mit unique:true zur Verfügung, aber der Index ist last-writer-wins: **kein Ersatz für Unique-Constraint oder atomare Reservierung**.

Beziehungen (Graph-RAG): RelationRecord enthält from_id/to_id, predicate_key, scope_key, Gültigkeitsintervall, Fact-ID, Provenienz und Version; Index by from_id und to_id. Für z.B. "dieser NPC ist Lehrer einer Gilde in Königreich X" zwei bis drei begrenzte Hops, filtriert nach Sichtbarkeit und Gültigkeit. Erreichbarkeit von Portalen und Rätseln über eigene deterministische Graphalgorithmen.

### 10.4 VecStore optional ohne externe Vektordatenbank

Die [Spezifikation zu AionDB](https://github.com/Pymann/aiml/blob/masterv2/spec/31_db_integration.md) beschreibt HNSW. In der geprüften [Runtime-Funktion aiml_db_vec_search](https://github.com/Pymann/aiml/blob/da1a2c88596b25deb9de69a4579de506672dd8fe/src/sys/db_runtime.cpp#L3247-L3271) hält die Suche den Mutex des Stores, berechnet für jeden Vektor eine Kosinusähnlichkeit und sortiert die besten Treffer mit `partial_sort`. Ein kleineres K reduziert die Ausgabe, der Aufwand für die Vergleiche wächst weiter mit Anzahl und Dimension aller Vektoren im Store. Separate, zugelassene Suchräume klein halten. Für die Spielwelt zunächst IDs, Tags, Fakten und begrenzte Beziehungsabfragen verwenden.

**Entscheidung anhand eines Vergleichs.** Für denselben Satz bekannter Quest-Dubletten und Lore-Fragen die Treffer unter den ersten K, fälschlich abgelehnte neue Episoden, Wartezeit am 95. Perzentil unter gleichzeitiger Last, Speicher und zusätzliche Kosten je veröffentlichter Episode messen. Nur bei nachweisbarem Mehrwert aktivieren. Vektoren aus verschiedenen Encodern und privaten Sichtbereichen trennen. Die folgende Dimensionszahl ist ein Beispiel. Die [Compilerregistrierung](https://github.com/Pymann/aiml/blob/da1a2c88596b25deb9de69a4579de506672dd8fe/src/core/builtin_registry.cpp#L6743-L6768) erwartet die Dimension als zweites Argument.

```yaml
# innerhalb einer nativen, zentralen Öffnungsmethode
- decl: [lore_index, VecStore]
- set: [lore_index, { call: [db.open_vec, "tu_lore_example_v1", 128] }]
# embed und query_vec: geprüfte list<f32> desselben Encoders
- call: [lore_index.set, "fact_42_v1", embed]
- decl: [candidates, list<VecResult>, { call: [lore_index.search, query_vec, 8] }]
```

Nur Kandidaten-IDs verwenden; danach Canon-Record laden, Autorisierung, Version und Relevanz prüfen. Öffentliche und private Indizes logisch oder physisch getrennt; keine globale unautorisierte Einbettung persönlicher Chronik, nicht auf Postfilter allein verlassen. Bei Löschung/Ablösung Index nachführen (Outbox/Rebuild), Embedding-Budget gesondert, Persistenz/Recovery und unterstützte APIs konkret testen. Kein semantischer Index als alleinige Faktenautorität oder absolute Duplikatsperre.

### 10.5 Transaktionen und Wiederanlauf

**Entscheidende Abweichung von spec/31 §5.** Im [Compiler auf da1a2c8](https://github.com/Pymann/aiml/blob/da1a2c88596b25deb9de69a4579de506672dd8fe/src/core/builtin_registry.cpp#L6810-L6826) zeigen `db.begin`, `db.commit` und `db.rollback` auf dieselbe Funktion, die lediglich 0 zurückgibt. `db.checkpoint` hat eine eigene Implementierung. Eine erfolgreiche Rückgabe der drei Platzhalter belegt keinerlei Rücknahme oder gemeinsame Haltbarkeit. Auch ein einzelner Schreiber, ein Lock oder `unique: true` allein schützt nicht vor einem Abbruch zwischen Schreibvorgängen.

**Konkretes Beispiel.** [WorldService.fragment_attach](../src/server/world_service.aiml) setzt beide Zonen im Speicher und ruft `persist` für das neue Ziel und danach für den Ursprung auf. `persist` pflegt zudem `world_zones/_index` separat. Nach einem Abbruch sind eine unsichtbare Zone oder eine Verbindung mit nur einem Ende denkbar. Der maßgebliche Schlüssel für den aktuellen Übergang ist die Ausgangskante aus `realm_id`, `from_zone_id` und `direction`. Zwei Anfragen können verschiedene neue Zonen-IDs vorschlagen und trotzdem um denselben Ausgang konkurrieren.

| Option | Eignung und verbleibende Arbeit |
|---|---|
| Ein Schreiber je Welt mit dauerhafter Folge geprüfter Entscheidungen | Jeder Eintrag enthält Vorgangs-ID, Sequenz, erwartete Versionen, Ergebnis und betroffene Änderungen. Bestätigung erst nach nachweislich haltbarem Eintrag. Inhalte und Indizes müssen sich daraus wiederherstellen lassen. Reihenfolge, unterbrochene Schreibvorgänge, Prüfsummen, Speicherfehler, Sicherung und Wiederanlauf sind Entwicklungsaufwand. Für globale Fingerprints und Transfers braucht es zusätzlich eine eindeutige Zuständigkeit über Weltgrenzen. |
| Transaktionsfähiger Speicher für verbindliche Änderungen | Zonenpaar, Versionen, Vergabe oder einzelne Belohnung sowie zugehörige ausstehende Ereignisse je Vorgang in einer Transaktion sichern. Integration, Rücknahme, Konkurrenz und Betrieb testen. AionDB kann abgeleitete Kataloge weiter bedienen. Eine zweite unabhängig beschreibbare Kopie derselben Fakten vermeiden. |

**Vorschlag für die Entscheidung.** Für eine verwerfbare Testwelt reicht zunächst ein Prozess mit einem Schreiber. Für persistente Welten die zweite Option bevorzugen, solange die erste keinen erfolgreichen Wiederanlauftest hat. Alternativ eine neue AIML-Version mit nachgewiesenen Transaktionen prüfen. In beiden Fällen darf nur die zuständige Instanz den maßgeblichen Zustand aktualisieren. Bei unklarem Ausgang nach Vorgangs-ID nachlesen und im Zweifel betroffene Änderungen pausieren.

```mermaid
sequenceDiagram
    participant C as Client
    participant S as Spielserver
    participant D as Dauerhafter Speicher
    participant P as Abgeleitete Sichten
    C->>S: Aktion mit request_id und erwarteter Version
    S->>D: Auftrag und vorhandenes Ergebnis prüfen
    alt Bereits entschieden und Eingabe identisch
        D-->>S: Gespeichertes Ergebnis
    else Neuer zulässiger Vorgang
        S->>D: Versionen prüfen und Änderung samt Ereignis sichern
        D-->>S: Bestätigtes Ergebnis oder Konflikt
    end
    S-->>C: Ergebnis oder erneuter Abruf mit derselben ID
    D-->>P: Bestätigte Ereignisse ab letzter Sequenz
    P->>P: Doppelte Ereignis-IDs überspringen
```

Die Vorgangs-ID gilt pro berechtigter Identität und Aktion. Dieselbe ID mit anderer Eingabe ist ein Fehler. Zusätzlich braucht jede einmalige Auszahlung einen fachlichen Schlüssel, etwa `(episode_id, step_id, recipient_id, reward_slot)`. Das verhindert auch die Doppelbelohnung durch einen neuen Request. Den Zugriff vor jeder Ergebnisausgabe erneut prüfen.

Vor der Entscheidung werden Bilddateien vollständig abgelegt und geprüft. Veröffentlichte Datensätze referenzieren nur verfügbare Versionen. Eine Bereinigung darf noch referenzierte Bilder nicht entfernen. Provideraufrufe laufen außerhalb der Schreibphase. Die Outbox enthält ausstehende Ereignisse derselben dauerhaften Entscheidung. Mehrfache Zustellung ist möglich. Suchindizes, Zusammenfassungen und Clients können zurückliegen und holen anhand der Sequenz auf. Fehlt ein bestätigter Eintrag, bleibt die betroffene Sicht bis zur Klärung gesperrt.

## 11. RAG: Canon, persönliche Geschichte und Tokens

Bestehender AI-Workflow setzt bereits auf Weltbibel, Fakten, MemoryRecall, KeywordSieve und ChronicleKeeper statt verpflichtender Vektoren. Die Chronik begrenzt laut aktueller Spezifikation den Textverlauf (150 Einträge, aggregierte Zähler bleiben). Erweiterung: Gedächtnis nicht nur Text, sondern strukturierte versionierte Fakten und freigegebene Zusammenfassungen. Globaler Canon, regionale Fakten, Volk/Kultur, Gilden/Rollen, NPC-Historie, CharacterMemory, Skill-/Craft-/Harvest-Lehrwege. Fakten mit source_event_id, confidence bzw. Verifikationsstatus, scope_key, valid_from/to; Konflikte auflösen anhand autoritativer Fakten/Scopes, nicht anhand LLM-Konfidenz allein. Historische Fakten nicht still überschreiben; private Gerüchte, Überzeugungen und gesicherte Ereignisse auseinanderhalten.

| Scope | RAG-Inhalt | Sichtbarkeit |
|---|---|---|
| global/world | Kosmologie, Geschichte, Krieg/Frieden, veröffentlichte Regeln | öffentlich nach Spielzugang |
| realm/region | Orte, Ereignisse, Königreich, Portale, Biome | Region-/Zugangsregeln |
| culture | Volksgeschichte, passender Stil, Glaube, Traditionen | öffentlich bzw. explizite Secrets |
| guild/clan | geteilter Canon und Ziele | Mitglied/Rolle |
| NPC | veröffentlichte Biographie, Lehrerpfade; ggf. private Motive nur für erlaubte Generationsrolle | explizit |
| player | persönliche Questentscheidungen, Mastery, Vorlieben, angenommene Lehre | eigener Charakter / minimale autorisierte Projektion |
| mechanics | feste Regeln, validierte Parametergrenzen | Engine-Regeln |

ContextAssembler arbeitet mit task-specific Projection: Kandidaten nach Berechtigung und harten Constraints filtern, ID-/Relationen zu relevanten Nachbarn, dann lexikalisches Ranking und optional semantische Kandidatensuche. Konflikt-/Versionenprüfungen, Max-Hops, Max-K, Tokenbudget; Fakten als knappe strukturierte Aussagen bzw. IDs mit notwendiger Kurzbeschreibung. System-/Schema-Prefix stabil halten; Wiederverwendung des bestehenden Cache- und TokenLedger-Mechanismus. Cache-Key umfasst Modell/Providerkonfiguration, task_kind, schema/ruleset_version, scope, relevante Faktversionen, Input/ID und ggf. seed; keine persönlichen Provider-Keys. Bestehende CRC32-Cache-Adressierung ist nicht Kollisionsnachweis für globale Einmaligkeit; für neue kanonische Identität SHA-256 oder geprüfter gleichwertiger Hash (Sprachspec/33.1 beachten), inklusive kanonischer Encoding-Version. Cache-Ergebnis niemals gleich neue Quest-Episode, Budget bei Treffer vermeiden, Eindeutigkeit beim Commit neu prüfen.

```mermaid
flowchart TD
    Ask["Task + autorisierte Scope-IDs"] --> F["Harte Filter und aktuelle Versionen"]
    F --> Canon["Canon-Fakten + Adjazenzabfragen"]
    F --> Mem["Persönliche Summary / Lehre"]
    F --> Cat["Registry-Kandidaten nach Tags"]
    Canon --> Rank["Ranking / Dedupe / Konflikte"]
    Mem --> Rank
    Cat --> Rank
    V["Optionaler scoped VecStore"] -.-> Rank
    Rank --> K["Top-K / Tokenbudget / kurze Projektion"]
    K --> Cache{"Berechtigter und aktueller Cachetreffer?"}
    Static["Stabiler System- und Schema-Prefix"] --> Prompt["Prompt mit kleinem Kontext"]
    Cache -->|ja| Out["Proposal oder bekannte Daten"]
    Cache -->|nein| Prompt
    Prompt --> LLM["Schema-gebundener LLM Call"]
    LLM --> Out
    Out --> Val["Rechte, Versionen und Inhalt prüfen"]
    Val -->|fachlich bestätigt| Events["Gesicherte Änderungen"]
    Val -->|veraltet| Drop["Entwurf verwerfen oder neu planen"]
    Events --> Canon
    Events --> Mem
```

**Konflikttest für das Gedächtnis.** Während Spielerin A ein Gespräch führt, verlässt sie die Gilde. Eine alte Zusammenfassung und ein bereits gestarteter Job enthalten noch die Position des Gildenlagers. Die Änderung der Mitgliedschaft macht die bisherige Berechtigungsfassung ungültig. Beim Abruf, vor der Modellausführung und vor der Auslieferung die benötigten Rechte und Faktversionen prüfen. Ein fertiges Ergebnis bei geändertem Zugriff verwerfen oder mit zulässigem Kontext neu bilden. Den Test mit und ohne Cache wiederholen. Keine geheimen Koordinaten in Ausgabe, öffentlichem Fakt oder geteilter Illustration.

Im aktuellen [AiService](../src/server/ai/ai_service.aiml) besteht `cache_name` aus Auftragsart, geliefertem Cache-Schlüssel und gegebenenfalls CRC32 des abgerufenen Gedächtnisses. Die Antwort wird erneut geprüft. Für den Mehrspielerbetrieb sollte der Server den vollständigen Schlüssel selbst bilden und öffentliche Bausteine von persönlichen Ergebnissen trennen. Auch bei leerem Gedächtnis muss die Grenze zwischen Charakteren erhalten bleiben. Ein privates Chatprotokoll gehört nicht in eine öffentliche Bildbeschreibung. Generierte Texte gelten beim späteren Abruf erneut als Daten.

### 11.1 Token- und Generierungskosten

**Kostenträger ist der Spieler, der die Generierung beauftragt.** Der Server bindet den Hauptauftrag und seine Unteraufträge an die autorisierte Identität und deren Budget. Der persönliche API-Schlüssel bleibt flüchtig. Weitere Spieler nutzen den veröffentlichten Inhalt ohne erneute Generierung. Eine Zahlung oder ein fertiger KI-Auftrag gewährt weder Erfahrung noch Besitz, Belohnung oder eine erlernte Fähigkeit. Alle spielerischen Voraussetzungen prüft der Server unabhängig vom bezahlten Aufwand.

Keine feste Modell-/Preisentscheidung. Pro AiKind bestehende Modelle/limits nutzen; root-job budget kapselt Input/Output-Tokens, Bild-Aufträge, Deadline, Retry und parallele Jobs. Beispiel **Startkonfiguration zur Messung, keine garantierten Werte**: 500–1500 dynamische Kontexttokens für kleine Skill-/Monster-Deltas, 1200–3000 für Episodenplanung; für komplexe Rätsel gezielt mehr nur bei validiertem Bedarf. Zusätzlich fixer Schema-/Systemanteil und Response-Budget. Messen statt pauschal Tokenzahlen anzunehmen.

- Keine LLM-Anfrage pro Treffer, Craft oder Harvest; erst Meilenstein, Storyübergang oder fehlt ein kreativer Baustein.
- Feste Grammatik und Tabellen lokal, nur Auswahl erlaubter Operationen an Modell.
- Bereits bekannte Asset-/Monster-/Skill-Versionen referenzieren.
- Semantische Planung und deterministische Platzierung trennen; keine Tile-Matrix in Prompt.
- Story über Canon-Fakten und knappe Summary, keine komplette Chat-Historie.
- Abhängige Vorschläge in einem typisierten Bundle, Parallelität nur für unabhängige Bedarfe.
- Provider-Cache soweit vorhandener Service unterstützt; Budget gegen tatsächliche Usage-Werte prüfen.
- Validierung lokal und zielgerichtete Korrektur; nach Limit robuste Fallbacks.
- PixelLab separat budgetieren; VFX-Bausteine komponieren und wiederverwenden.
- Metriken: input_tokens, output_tokens, cache_hit_rate, requests/episode, reuse_ratio, invalid_proposals, retry_rate, art_jobs/published_asset, latency, publication_conflicts, duplicates_detected und Kosten pro publiziertem Resultat. Kein Logging persönlicher Schlüssel oder nicht benötigter privater Promptdaten.

Die aktuelle Konfiguration `memory_chars` begrenzt Zeichen. Der tatsächliche Tokenverbrauch variiert mit Sprache, Modell und Schema. [TokenLedger](../src/server/ai/token_ledger.aiml) summiert heute je Auftragsart. Für ein Kostenlimit des Spielers zusätzlich ein Budget pro Hauptauftrag vor jedem Provideraufruf reservieren. Cache, abgelehnte Entwürfe, Wiederholungen und Bildkosten einbeziehen. Ein erfolgreiches Wiederverwenden ohne kreative Änderung sollte im Test **null externe Aufrufe** auslösen.

### 11.2 NPC-Geschichte und persönliche Questangebote

**Ein NPC, viele Begegnungen.** Der Server soll zu einer `npc_id` die gesamte belegte Geschichte rekonstruieren können. Für ein konkretes Gespräch lädt er die aktuell gültigen Fakten, die Sicht des NPCs und nur die relevanten, freigegebenen Erinnerungen. Derselbe NPC kann dadurch verschiedenen Spielern unterschiedliche Aufgaben anbieten. Die gemeinsame Biografie entwickelt sich über bestätigte Ereignisse weiter.

#### Vorhandene Bausteine und Lücken

- [NpcProfile](../src/shared/story/npc_profile.aiml) speichert unter anderem Sprachstil, Wissen, Geheimnis, Ziel, Quest-IDs und mögliche Lügen. [StoryValidator.profile_check](../src/shared/story/story_validator.aiml#L258-L289) lässt höchstens fünf Wissenseinträge zu. Das Profil eignet sich als Ausgangspunkt. Längere Entwicklungen gehören in gesonderte Datensätze.
- [Conversation.ai_profile_build](../src/client/story/conversation.aiml#L271-L316) filtert bekannte Quests aus der Vorlage und baut den Dialogkontext. [StoryValidator.action_check](../src/shared/story/story_validator.aiml#L291-L305) prüft `quest_offer` gegen `profile.quest_ids`. Für neue persönliche Quests benötigt jeder Dialog eine eigene geprüfte Liste erlaubter IDs. Ein Schreiben in das gemeinsame Profil würde anderen Spielern fremde Angebote zugänglich machen.
- [AiService.remember](../src/server/ai/ai_service.aiml#L294-L311) lädt die Charakterchronik. [MemoryRecall](../src/server/ai/memory_recall.aiml#L109-L132) gewichtet Fakten unter anderem nach Fokus-IDs und Zone. Eine hohe Gewichtung garantiert weder vollständiges Wissen noch eine Berechtigung. Der bisherige Charakterverlauf allein kann die gemeinsame NPC-Geschichte nicht abbilden.

#### Datenbankentwurf

Die in Abschnitt 10.2 vorgeschlagenen Sammlungen ergänzen die bestehenden Spielstände. Die folgenden IDs sind Beispiele. `npc_id` wird im Entwurf weltübergreifend eindeutig vergeben. Bei lokalen IDs gehört `world_id` zusätzlich in jeden NPC-Schlüssel. Das Profil bleibt eine gemeinsame Basis. Für Spieler entstehen nur die individuellen Beziehungen, Erlebnisse und Angebote, die sie tatsächlich betreffen.

```mermaid
erDiagram
    NPC ||--o{ NPC_KNOWLEDGE : kennt
    NPC ||--o{ NPC_THREAD : verfolgt
    NPC ||--o{ RELATION : hat
    CHARACTER ||--o{ RELATION : erlebt
    NPC_THREAD ||--o{ NPC_OFFER : begruendet
    CHARACTER ||--o{ NPC_OFFER : empfaengt
    NPC_OFFER ||--o| EPISODE : angenommen
    DOMAIN_EVENT ||--o{ NPC_KNOWLEDGE : vermittelt
    CANON_FACT o|--o{ NPC_KNOWLEDGE : betrifft
```

| Datensatz | Beispiel aus der Mine | Zweck beim Abruf |
|---|---|---|
| `npcs` | `N17` ist die Schichtleiterin, lebt, befindet sich am Schacht und trägt Profilversion 8. | Identität, Rolle, Volk, Motivation, aktueller Ort und Zustand exakt lesen. |
| `events` und `canon` | `E41` bestätigt die Rettung des Bergmanns. Der Fakt „vermisst“ endet. | Was tatsächlich geschah, einschließlich früherer Zustände und ihrer Quellen. |
| `npc_knowledge` | Erst `E42`, die Nachricht an `N17`, macht ihr die Rettung bekannt. | `knowledge_id`, optionaler `fact_id`, Quelle, Gültigkeit, Sichtbarkeit und Wissensart. Gerücht und Überzeugung dürfen von der Weltwahrheit abweichen. |
| `relations` | `N17` vertraut Charakter B eine Spur an. | Gerichtete Beziehung mit privatem Geltungsbereich für B. Die Beziehung zu A bleibt eigenständig. |
| `npc_threads` | `Rettung` ist erledigt. `Warnung untersuchen` ist noch offen. | Ziel, Zustand, beteiligte IDs, erlaubter Empfängerkreis, letzte Ereignis-ID und Revision. Ein gemeinsames Ziel kann mehrere unterschiedliche Episoden tragen. |
| `npc_offers` | A erhält eine Suche nach einem sicheren Zugang. B soll einen Zeugen im Tempel gewinnen. | Angebot mit `npc_id`, `character_id`, `thread_id`, Entwurfsreferenz, Quellversionen, Fingerprint und Status. Die Episode entsteht erst bei Annahme. |
| `memory_summary` | Stand je NPC und Sichtbarkeit bis zu einer bestimmten Ereignisfolge. | Kurzfassung und Quellen-IDs. Spätere Ereignisse ab dieser Folge ergänzen. Bei Lücken neu aufbauen. |

Für eine vollständige Ansicht berechtigte Fakten über `subject_id`, Beziehungen in beiden Richtungen und Ereignisse über die beteiligten IDs verbinden. Dazu im Entwurf einen umgekehrten Index von `scope_key + npc_id` auf beteiligte Ereignisse vorsehen. Der einzelne Hauptakteur eines Ereignisses reicht bei mehreren Zeugen nicht aus. Ein Eintrag im Index belegt für sich noch keine Kenntnis des NPCs. Zugang je Datensatz prüfen. Eine chronologische Ansicht kann seitenweise geladen werden.

#### Ablauf beim Gespräch

```mermaid
flowchart TD
    A["Bestätigte Interaktion mit NPC"] --> B["Identität, Rechte, Lebensstatus und offene Ziele"]
    B --> C["Wissen des NPCs und zulässige Chronik laden"]
    B --> D["Beziehung, Attribute, Skill-Fokus und verfügbare Fähigkeiten"]
    C & D --> E["Lösbare Varianten je Ziel prüfen und gewichten"]
    E --> F{"Passender gültiger Entwurf vorhanden?"}
    F -->|Ja| H["Quellen, Widersprüche, Empfänger und Eindeutigkeit prüfen"]
    F -->|Nein| G["KI schlägt Dialog und nächsten Handlungsschritt vor"]
    G --> H
    H -->|veraltet| B
    H -->|gültig| I["Persönliches Angebot anzeigen"]
    I -->|abgelehnt| J["Angebot beenden, keine Vergabe"]
    I -->|angenommen| K["Erneut prüfen und Episode einmalig vergeben"]
    K --> L["Tatsächlich gespielte Handlung bestätigen"]
    L --> M["Weltfakt, persönliche Folge und NPC-Wissen getrennt fortschreiben"]
    M --> N["Betroffene Kurzfassungen und Indizes aktualisieren"]
```

1. **Pflichtdaten zuerst.** Serverseitig Lebensstatus, Ort, gültige Zusagen und offene Questabhängigkeiten prüfen. Ein verstorbener NPC kann keinen Dialog beginnen. Bei unbekanntem Pflichtfakt die Quelle nachladen. Überholte Erinnerungen überschreiben keinen jüngeren Fakt.
2. **Drei Bedeutungen von Fokus unterscheiden.** [CharacterStats.focus](../src/shared/player/stats.aiml#L30-L44) ist ein einzelnes Attribut. [CharacterSkills.focus](../src/shared/skill/skill_state.aiml#L1-L22) enthält die sechs Schulgewichte. [AiJob.focus](../src/shared/api/ai_job.aiml#L34-L40) enthält Objekt-IDs für die Suche. Nur die Schulgewichte beschreiben die gewünschte Skillrichtung.
3. **Varianten auswählen.** Erst unlösbare, unzulässige und bereits verbrauchte Varianten aussortieren. Dann die übrigen nach passenden Attributen, Schulgewichten, Beziehung und bisherigen Entscheidungen ordnen. Hohe Intuition und Elementares begünstigen die Spur durch den Schacht. Charisma und Glaube begünstigen die Zeugensuche. Die Gewichte verleihen keine Fähigkeit. Fehlt Windmagie, kann ein Rauchfaden als Werkzeug dienen. Eine spätere Änderung des Fokus würfelt angenommene Quests nicht neu.
4. **Gezielt fortschreiben.** Der `ContextAssembler` gibt dem ausgewählten Modell eine kurze Rollenbeschreibung, aktuelle Ziele, freigegebene Quellen und zulässige Handlungsoptionen. Der Vorschlag enthält `thread_id`, `expected_revision`, `source_event_ids`, Dialog, optionalen Questentwurf und mögliche Folgen mit Auslösern. Ein Geheimnis gelangt nur in einen Auftrag, der es tatsächlich offenbaren darf. Der Server prüft auch vertrauliche Abhängigkeiten, die dem Modell fehlen. Ein offener Widerspruch beendet den Versuch nach dem vorgesehenen Budget.
5. **Verbindlich machen.** Der Server bindet freigegebene Angebots-IDs an den konkreten Charakter und NPC. Beim Annehmen Rechte, Bedingungen, Lösbarkeit und Versionen erneut prüfen. Abschnitt 9.2 regelt die Vergabe. Erst bestätigte Handlungen erzeugen Zustandsänderungen. Ein erzählter Rettungsplan ist noch keine Rettung. `E41` beendet weitere Rettungsangebote, auch wenn sie in einer alten Zusammenfassung stehen. Vor `E42` darf die Schichtleiterin ihre Ungewissheit äußern. Nach `E42` kann sie sich bedanken und die Ursache untersuchen lassen.
6. **Weiterverwenden.** Pro betroffener Sicht nur neue Ereignisse verarbeiten. Bei unveränderten Daten den geprüften Kontext wiederverwenden. Für einfache Zustandsfragen genügt lokales Nachschlagen. Die vollständige Historie bleibt gezielt abrufbar. Die Kurzfassung erhält getrennte Versionsstände für öffentliche, gildenbezogene und persönliche Daten.

**Abnahmetest.** A und B sprechen denselben NPC parallel an. A rettet den Bergmann, während für B noch ein Vorschlag entsteht. Der Server verwirft veraltete Rettungsziele und erhält die unabhängige Zeugensuche. Nur B sieht die vertrauliche Aussage. Ohne Freigabe darf sie weder in As Dialog noch in einem gemeinsamen Cache, in der öffentlichen Chronik oder in einer Bildbeschreibung stehen. Nach einem Neustart und einem Wechsel des Textanbieters bleibt der Wissensstand identisch.

### 11.3 Vorproduktion bei leerem Server

Der [Betriebsentwurf](agentic_mmorpg_server_resources.md#6-vorrat-an-skills-und-assets) ergänzt die vorhandenen Auftragsarten. `preparation_queue` enthält nur den Bedarf mit Regelversion, Zielbestand und Verweis auf einen vorhandenen oder neuen `generation_job`. Vorschläge gehen nach `staging`. Der Scheduler prüft vor jeder Bestellung Spielerzahl, verfügbare Kontingente und bereits laufende Aufträge für denselben Bedarf. Bei Rückkehr eines Spielers haben laufende Spielsitzungen Vorrang. Ein vorbereiteter Skill erfordert weiterhin die Lernprüfung. Ein vorbereitetes Asset muss die räumlichen Regeln des konkreten Einsatzorts erfüllen.

## 12. Migration, Projektstruktur, Tests

### 12.1 Zielverzeichnisse

Die folgenden Pfade sind Vorschläge. Bestehende Klassen und Datenverträge bleiben Ausgangspunkt. Die Dateigrenzen für AIML-Quellen stehen in [CLAUDE.md](../CLAUDE.md).

| Pfad (Vorschlag) | Inhalt |
|---|---|
| src/server/generation/ | Scheduler, Budget, ContextAssembler, PlanCoordinator, StageStore |
| src/server/assets/ | AssetResolver, SpatialValidator, Curator, RegistryPolicy |
| src/server/progression/ | ProgressionService, TeachingService, EvolutionValidator |
| src/server/store/ | bestehender DataStore, neuer RegistryStore, CommitCoordinator, Recovery |
| src/shared/registry/ | DefinitionHeader, AssetRecord, Sockets, Relationen; mehrere Dateien |
| src/shared/skill/ | bestehender Skill/Wire, SkillVariant, SkillRule, effect_cascades, codecs |
| src/shared/story/ und src/shared/puzzle/ | Episode, PuzzleRules, QuestFingerprint |
| src/shared/api/ | typisierte Job-/Manifest-/Teaching-/Episode-Verträge |
| data/schemas/ und exodus-schemas.json | Provider-Antwortschemas, generierte Models |
| test/unit/ und test/integration/ | kleine reproduzierbare Tests mit gespeicherten Beispieldaten und getrennten Prozessen |
| doc/spec/ | konkrete Wire-/Mechanikverträge nach Designentscheidung |

Neue GameApi-Funktionen (Namen Vorschläge): generation_status (nur eigener Job/öffentlich freigegeben), asset_manifest_get (immutable veröffentlichte IDs), episode_get/episode_choose, teaching_publish/teaching_accept, mastery_get/evolution_choose, ultimate_set, skill_forget. Keine generische DB-Query-API für Clients. GameServer/mirror und ServerLink auf gleiche Contract-Version, serverseitig authentifizierter Character-Scope; die bisherigen ai_submit/ai_poll vor der Fernfreigabe nach Abschnitt 5.2 an Aufträge und Identitäten binden. Auth/Session-/Realm-Ownership ist Voraussetzung für öffentliches MMO, nicht automatisch mit Classgroup vorhanden.

### 12.2 Erster gemeinsamer Spieltest

**Die Mine am Nordausgang.** Ein begrenzter Test verbindet die wichtigsten Systeme, bevor weitere Agenten dazukommen. Der bestehende [Test mit zwei Clients](../test/integration/test_join_zone_sync.aiml) ist der Ausgangspunkt für die Weltanbindung. Die zusätzlichen Schritte sind Abnahmekriterien für künftige Funktionalität.

| Schritt | Störung oder Entscheidung | Erwartbares Ergebnis |
|---|---|---|
| A und B betreten fast gleichzeitig denselben Ausgang. | Beide schlagen verschiedene Ziel-IDs vor. Der Server beendet sich nach dem ersten dauerhaften Schreibschritt. | Nach Neustart ist der Ausgang entweder noch frei oder vollständig mit genau einem Ziel und Rückweg verbunden. Eine Wiederholung beendet die Aktion eindeutig. |
| A liest ein Questangebot und lehnt ab. | Später treffen zwei Annahmen mit demselben Fingerprint ein. Der Gewinner verliert die Bestätigung. | Erst die Annahme verbraucht die Quest. Genau eine Vergabe überlebt den Neustart. Wiederholung liefert dieselbe Episode. |
| A und B lesen die Zone erneut. | Der Client von B hat kein Bild und keinen PixelLab-Schlüssel. | Beide erhalten dieselben freigegebenen Geometrie- und Asset-Versionen. B sieht einen zulässigen Ersatz. Der Besuch löst keine weitere bezahlte Bestellung aus. |
| A öffnet den öffentlichen Stollen. B untersucht die Herkunft des Erzes. | B löst das gemeinsame Rätsel zuerst. Ein benötigter NPC zieht um. | Beide erreichen eine Lösung. Für A zählt der bereits offene Zugang, ersatzweise führt ein Zeuge weiter. Private Ziele und Belohnungen bleiben getrennt. |
| A erhält die Belohnung. | Antwort geht verloren. A wiederholt die Anfrage einmal mit derselben, dann mit neuer Anfrage-ID. | Eine Auszahlung und eine Fortschrittsänderung. Das Ergebnis ist nach erneutem Start abrufbar. |
| A teilt die Feuerball-Lehre. B übernimmt eine Richtung und verlässt anschließend die Gilde. | Ein privater Auftrag läuft noch, ein altes Ergebnis liegt im Cache. | Erlaubte Entwicklung bleibt gemäß gewählter Lehrregel bestehen. Gesperrte Fakten erscheinen weder in Antworten noch im gemeinsamen Verlauf. Die Feuerfläche behält eine passende Darstellung. |

Zuerst mit fest vorgegebenen Providerantworten und kontrollierten Fehlern prüfen. Danach den gleichen Ablauf mit vertauschter Reihenfolge, unterbrochener Verbindung und Budget null wiederholen. Der Test darf keinen echten Spielstand und keinen persönlichen Schlüssel benötigen.

### 12.3 Implementierungsreihenfolge

| Stufe | Inhalt | Abnahmekriterium |
|---|---|---|
| 0 | Speicherpfade reparieren, Eigentümer klären und verbindliche Speicherung wählen | Migration scheitert ohne Datenverlust. Neustart und Wiederholungen sind geprüft. |
| 1 | Registry-Adapter, AssetRecord/SpatialPolicy, bestehende Assets importieren, read-only ContextAssembler | wiederverwendbare Zonen mit vorhandenen Assets und deterministischen Geometriefixtures |
| 2 | Aufträge pro Identität, Budget, Rechte, Veröffentlichung und Wiederanlauf | Zwei Clients können denselben Ort erschließen. Es gibt keine fremden Ergebnisse und keinen zweiten kostenpflichtigen Auftrag beim Wiederholen. |
| 3 | Episode/Quest-Fingerprint, Solver, Welt-/Portal-Kapazitäten, NPC/Monster | keine doppelten individuellen Quests; zwei Spieler teilen Zone, besitzen getrennten Fortschritt |
| 4 | Skill-Cascades, Mastery und Lehrer, Combat-Integration, VFX-Reuse | Fireball-Evolution ohne HP, valider Treffer-/Proc-Pfad; Lehrgewicht wirkt |
| 5 | AssetPrep, PixelLabGateway und TileTextures über das Manifest verbinden und die AIML Asset Engine nutzen | fehlendes Asset wird vorbereitet, freigegeben, ohne Rebuild per gl.register_texture auf zwei Clients korrekt sichtbar; alte Version unverändert, GPU-Budget/Fallback geprüft |
| 6 | Crafting/Harvesting und Spieler-Lehrpfade, Gilden/Kultur vertiefen | persönliche Progression, sichere Freigabe und Ressourcenökologie |
| 7 | Suchqualität und Last messen, bei Bedarf VecStore, ECS oder zusätzliche Server prüfen | Gemessene Verbesserung rechtfertigt den zusätzlichen Betrieb. |

Speichermigration: zunächst JSON-Baseline vollständig und Snapshot/Backup; neue Collection-Namen, Backfill aus alter Registry, Schema-/Referenz-/Index-Validierung, Schattenvergleich und Restore-Probe, kontrollierter Umschaltmarker; anschließend alte Namen nur noch Migration/Backup und keine dauerhaften divergierenden Doppel-Writes. Migration fehlerhaft → Rückkehr zum unveränderten alten Speicher. DB-Typ eines bestehenden Stores niemals bei gleicher Name-/Pfad-Kombination ändern. AionDB-Schema-Features für additive Felder gezielt testen, nicht als Freifahrtschein für jede Änderung nutzen.

```mermaid
flowchart LR
    Baseline["0 Baseline und Storage"] --> Registry["1 Registry + RAG"]
    Registry --> Jobs["2 Jobs + Commit"]
    Jobs --> World["3 Individuelle Episoden / Welt"]
    Jobs --> Skill["4 Skill/Cascade/Mastery"]
    World --> Art["5 PixelLab-Curator"]
    Skill --> Art
    Skill --> Craft["6 Craft/Harvest/Lehre"]
    Art --> Craft
    Craft --> Metrics["7 Skalierung nach Messung"]
```

### 12.4 Konkrete Tests (Vorschlag)

- Für das Spiel [run_tests.sh](../run_tests.sh) verwenden. Im Sprachrepository führt [run_all_tests.sh](https://github.com/Pymann/aiml/blob/masterv2/run_all_tests.sh) die AIML-Tests aus. Gezielte Compiler-Tests für `cascade.validate`, verschachtelte Zeilen, Vorschau und Classgroup-Ports hinzufügen. Compilerstand mit dem Ergebnis festhalten.
- Wire: Namens-/Ordinal-Roundtrip für SkillSchool; sechs Fokuswerte exakt in bestehender Ordnung; unknown Enum, unzulässige Grammatik, Zahlüberläufe und überlange Payloads ablehnen; Schema und generierte Models synchron.
- Kampf: normale/kritische/streifende Treffer, Miss, Flucht, vorhandener Finisher, Profildifferenzen A/B, status/Proc/cooldown/AoE-Grenzen, keine HP-Modelleinführung.
- Asset: Zaunecken mit korrekt gedrehter Richtung, unpassende Familien und Höhen, Krone-über-Wurzel zulässig, Grab auf Krone unzulässig, dahinter auf Ground zulässig, Pfaderreichbarkeit, Missing Asset, Quarantäne, zwei Clients Version-Hash.
- Native Asset Engine: vorhandene AIML-Tests test_asset_registry_basic/kinds/overlap, test_asset_register und uses_assets; eigene Fixtures für statische Stem-Auflösung, dynamische Registrierung, fehlendes oder kaputtes Bild, Bundle-Revision, echte Decode-Prüfung Native/WASM (vorhandener register-Test nutzt Fake-Handle, beweist keinen GPU-Decode), gleiche Blob-Hashes → ein registrierter Handle, parallele Downloads/Zone-Wechsel, kein Register-Overwrite, GL-Kontext-Recovery und langfristiges GPU-/RAM-Budget. Vollständiges Wang-Set (16 Masken, 32px), PrepReport-Import, Animationsanker, VFX-Mechanik und Fallback-Geometrie. Native und Web mit tatsächlichem GL-Kontext prüfen.
- Bei 24 kampfrelevanten Skills konkurrieren zwei Lernvorgänge um den letzten Platz. Genau einer gelingt. Bei 25 bleiben Angeln, Schwimmen, Crafting und Evolution möglich. Ein neuer Kampfskill aus einer anderen Schule würde Platz 26 benötigen. Einen Ultimate nur abwählen, dann komplett vergessen. Die Kampfbelegung sinkt erst beim Vergessen auf 24. Anschließend den Platz mit einer neuen Lern-ID besetzen.
- Einen trainierten Feuerball auf IV vollständig vergessen, den Server neu starten und dieselbe Basis-ID erneut lernen. Neue Lern-ID, Stufe 0, null Übung und Meisterschaftsrang 0 erwarten. Ein verspäteter Treffer und ein altes Evolutionsangebot bleiben wirkungslos. Die erste neue gültige Anwendung zählt wieder. Ein abgebrochener Tausch erhält den bisherigen Fortschritt.
- Skill-Evolution prüfen. Von III auf IV darf genau eine von zwei gleichzeitigen Entscheidungen wirksam werden. Ein erneuter Versuch mit derselben ID erzeugt kein zweites Lernereignis. Ohne Ultimate auf IV und mit Ultimate auf VI keine weitere Evolution anfordern. Stufensprünge ablehnen.
- Ultimate-Auswahl mit null bis drei Skills testen. Einen vierten, doppelte IDs und fremde Skills ohne Teiländerung ablehnen. Bei drei belegten Plätzen einen Tausch zulassen. Die beiden anderen Plätze behalten ihren Fortschritt.
- Abwahl auf V und VI führt zur bisherigen IV samt VFX. Auf III bleibt III erhalten. Nach sofortiger Wiederwahl und Neustart bleiben V und VI vergessen. Ein altes Angebot für V trotz identischer IV und ein verspätetes Ergebnis für VI bleiben wirkungslos. Beide Stufen müssen erneut einzeln erlernbar sein.
- Progression: valide Praxis, Online-Zeit-EXP in neun Hotbar-Slots, ein gemeinsamer Online-Trainingsslot, keine Offline-EXP oder doppelte Gutschrift, individuelle Evolution, freiwillig gewichtete Lehre, Vergessen und Ultimate-Abwahl, Crafting-Ressourcenbilanz/garantierte Tags, Harvest-Respawn und Bewegungszugänge.
- RAG: widersprechender/alter Canon, Facts mit Zugangsrechten, Gildenwechsel, privater Charakterkontext, Prompt-Injection als Daten, kompakte Context-Projektion, Kontext-/Versions-Cacheinvalidierung, optional VecStore-Rebuild.
- Puzzle: alle Mechaniktypen lösbar, Hinweise verfügbar, alternative Fähigkeiten, Reset/Softlock, gleichzeitige Interaktionen.
- Die Welt ohne Mitwirkung laden. Es gibt keine nachgeholte Geschichte und kein Altern. Danach löst B während der Abwesenheit von A den Tod eines wichtigen NPCs aus. A sieht die Folge und kann seine Quest fortsetzen. Das Königreich bleibt bestehen. Als Spieler nur eine Gilde gründen können.
- Einen Weltenwechsel mit Inventar, 25 kampfrelevanten Skills, drei Ultimates, mechanischen Fähigkeiten, Crafting und mehreren Währungen unterbrechen. Nach Neustart Bestände und Stufen mit der Quelle vergleichen. Genau eine Welt darf den Charakter bedienen.
- Die letzte Ressourceneinheit gleichzeitig abbauen. Einmal ernten, später erneut abbauen können. Vor einer Skill-Freigabe eine feurige Explosion zulassen und Säurebad sowie Komet abweisen. Verbreitete Varianten behalten ihre Wirkung. Ein erneuter KI-Auftrag verändert weder Lernstand noch Guthaben im Spiel.
- MMO: zwei Spieler über dieselbe bislang unerkundete Grenze gleichzeitig; genau eine Zone, keine doppelte Nicht-Standardquest, Standardquest zulässige Wiederholung, Königreichsgrenze und Portalzugang.
- Storage: alle Legacy-Collections in Memory/Device/AionBackend, typed KV Index Update/Delete/Restart, unique last-writer-wins nicht als Sperre, atomare Reservierung paralleler Jobs; Crash nach jedem Persistenzschritt, Wiederaufnahme/outbox, unreferenzierte Dateien, Snapshot/Restore, Reopen-Tests, keine DB-Imports in WASM.
- Provider: deterministische Fake-LLM/PixelLab-Antworten, falsches JSON, Timeouts, doppelte Responses, Budgetlimit und fehlende Credentials, kein Speichern oder Durchreichen fremder Keys. Live-Calls separat und explizit budgetiert.

## 13. Offene Designentscheidungen

1. Profil B der Trefferpools konkret definieren (Auswirkung je Trefferart, Finisher-Verhalten und Simulationsgrenzen). A bleibt bestehender Modus.
2. Was gilt spielweit als neue Quest? Fingerprint-Algorithmus und Ähnlichkeitsschwellen mit Beispielen aus der tatsächlichen Spielwelt kalibrieren. Keine absolute semantische Einmaligkeitsgarantie.
3. Welche Völker, Stilfamilien, Königreichs-/Regionkapazitäten und Geheimhaltungsregeln gelten? Bestehende Weltbibel als Ursprung, keine ungeprüften festen neuen Völker.
4. Vorhandene AIML Asset Engine über Manifest-Adapter für weitere Runtime-Texturen nutzen; genaue Z-/Maskeneinheiten, erlaubte Prefabgrößen, Cache-Eviction/Lifetime und Freigabe-/Fallback-Limits definieren. Kein Ersatz-Loader.
5. Für den vom Spieler bezahlten Hauptauftrag die Anzeige und die Durchsetzung des genehmigten Budgets für Text, PixelLab und Wiederholungen festlegen.
6. Vor dauerhafter Vergabe und Handel die Speicherentscheidung in Kapitel 10.5 treffen. Die geprüften Transaktionsaufrufe sind Platzhalter. Für Weltenwechsel klären, welcher Dienst die Übergabe aller Bestände und die globalen Episoden-IDs verbindlich verwaltet.
7. Mechanik-Code (Enums und Cascade-Grammatik) versionieren, gewünschte Trigger und Grenzwerte mit Balancing festlegen; Draft-Function-Cascades schrittweise nutzen.

## 14. Quellen und Referenzen

### the_unknown – Ist-Stand
- [Ursprüngliches Architekturkonzept](agentic_mmorpg_architecture.md)
- [Repository README](../README.md), [CLAUDE.md](../CLAUDE.md)
- [AI-Workflow](spec/ai_workflow.md), [Server Storage](spec/server_storage.md), [Skills](spec/skills.md), [RPC](spec/rpc.md), [Assets und Maps](spec/assets_and_maps.md), [Map Collision](spec/map_collision.md)
- [ServerCore](../src/server/server_core.aiml), [AionBackend](../src/server/store/aion_backend.aiml), [DataStore](../src/server/store/data_store.aiml), [KvBackend](../src/server/store/kv_backend.aiml)
- [SkillSchool/Vokabular](../src/shared/skill/skill_enums.aiml), [Skill Model](../src/shared/skill/skill.aiml), [SkillWire](../src/shared/skill/skill_wire.aiml), [AiJob](../src/shared/api/ai_job.aiml)

### Pymann/aiml – Sprachreferenz
- [14 Enums](https://github.com/Pymann/aiml/blob/masterv2/spec/14_enums.md), [15 Models](https://github.com/Pymann/aiml/blob/masterv2/spec/15_models.md), [16 Classes](https://github.com/Pymann/aiml/blob/masterv2/spec/16_classes.md)
- [31 AionDB](https://github.com/Pymann/aiml/blob/masterv2/spec/31_db_integration.md), [45 Secondary Indexes](https://github.com/Pymann/aiml/blob/masterv2/spec/45_db_indexed_fields.md), [47 Thread Safety](https://github.com/Pymann/aiml/blob/masterv2/spec/47_thread_safety.md), [33.1 Hash](https://github.com/Pymann/aiml/blob/masterv2/spec/33_1_hash.md)
- [44.7 Cascade Validate](https://github.com/Pymann/aiml/blob/masterv2/spec/44_7_cascade_validate.md), [57 Function Cascades](https://github.com/Pymann/aiml/blob/masterv2/spec/57_function_cascades.md), [58 Classgroups](https://github.com/Pymann/aiml/blob/masterv2/spec/58_classgroups.md)
- [44.7 Asset Registry](https://github.com/Pymann/aiml/blob/masterv2/spec/44_7_asset_registry.md), [74 Asset Use](https://github.com/Pymann/aiml/blob/masterv2/spec/74_asset_use.md), [68 Venv/Assetpakete](https://github.com/Pymann/aiml/blob/masterv2/spec/68_venv.md), [44.6 Prefabs](https://github.com/Pymann/aiml/blob/masterv2/spec/44_6_prefabs.md)
- [51 AI](https://github.com/Pymann/aiml/blob/masterv2/spec/51_ai_support.md), [62 Pipelines](https://github.com/Pymann/aiml/blob/masterv2/spec/62_pipelines.md), [66 Services](https://github.com/Pymann/aiml/blob/masterv2/spec/66_services.md), [77 Schemed Model](https://github.com/Pymann/aiml/blob/masterv2/spec/77_schemed_model.md), [78 Union](https://github.com/Pymann/aiml/blob/masterv2/spec/78_union.md)
- Ausführbare AIML-Tests im Sprachrepo: [Cascade Render](https://github.com/Pymann/aiml/blob/masterv2/tests/test_cascade_class_render.aiml), [Cascade Ability Text](https://github.com/Pymann/aiml/blob/masterv2/tests/test_cascade_class_ability_text.aiml), [Classgroup Match](https://github.com/Pymann/aiml/blob/masterv2/tests/test_classgroup_match_poc.aiml), [Classgroup Ports](https://github.com/Pymann/aiml/blob/masterv2/tests/test_classgroup_subgroup_port.aiml).

**Empfehlung.** Zuerst den gemeinsamen Minenbesuch aus Abschnitt 12.2 absichern. ServerCore, Skillregeln und AIML Asset Engine liefern dafür eine Grundlage. Priorität haben die haltbare Vergabe, voneinander getrennte Spieleraufträge und eine Welt, in der beide Episoden nach einem Konflikt lösbar bleiben.
