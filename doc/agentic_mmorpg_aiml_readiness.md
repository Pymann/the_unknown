# AIML-Fähigkeiten und offene Laufzeitaufgaben für The Unknown

Stand 17.12.2026. Geprüfte Revisionen: [AIML masterv2](https://github.com/Pymann/aiml/commit/da1a2c88596b25deb9de69a4579de506672dd8fe), [The Unknown main](https://github.com/Pymann/the_unknown/commit/cc21cf5f62497f24d3f04d2ab427dfd7f185278c) und [DataCreatures rezept-transformer](https://github.com/Pymann/datacreatures/commit/b8f5a2f62ac91f9ef9c24a28ead32020a55f1386). Die Prüfung umfasst Spezifikationen, ausgewählte Compiler-/Runtime-Quellen und vorhandene Testdateien. Es wurden keine Compiler-Builds, Lasttests, Absturztests, Modelltrainings oder kostenpflichtigen Anbieteraufrufe durchgeführt.

## 1. Ergebnis

AIML reicht funktional für den Aufbau des ersten spielbaren agentischen MMORPG aus. Für eine dauerhaft persistente öffentliche Welt besteht eine entscheidende offene Datenbankanforderung. Lang laufende Clients brauchen zusätzlich einen begrenzten Asset-Cache. Vektorsuche und Modellinferenz sind bereits nutzbar, müssen bei wachsender Last aber gemessen werden. Einige Spezifikationen sind hinter dem tatsächlichen Implementierungsstand zurück oder beschreiben noch nicht implementierte Zielbilder.

Ergänzung zu [AIML-Implementierung](agentic_mmorpg_aiml_implementation.md), [Architektur](agentic_mmorpg_architecture.md), [Serverbetrieb](agentic_mmorpg_server_resources.md) und [PixelLab-Erfahrungsbericht](agentic_mmorpg_ai_providers.md).

## 2. Abdeckung

| Anforderung | In AIML verfügbar | Restarbeit und Zuordnung |
|---|---|---|
| Agenten modular zusammensetzen | [Classgroups und Group Interfaces](https://github.com/Pymann/aiml/blob/da1a2c88596b25deb9de69a4579de506672dd8fe/spec/58_classgroups.md), Models, Enums, Interfaces, Unions | Rollen der Spielagenten und Anbieteradapter in The Unknown implementieren. |
| Typisierte generierte Effekte | [Cascades und strukturelle Validierung](https://github.com/Pymann/aiml/blob/da1a2c88596b25deb9de69a4579de506672dd8fe/spec/44_7_cascade_validate.md), [Function Cascades](https://github.com/Pymann/aiml/blob/da1a2c88596b25deb9de69a4579de506672dd8fe/spec/57_function_cascades.md) | Spielsemantik, zugelassene Effekte, Materie-Invariante und Balance im Spiel. Function Cascades zunächst mit gemeinsamen Carriern und begrenztem Kontext einsetzen. |
| JSON und API-Schemas | [JSON-Reader](https://github.com/Pymann/aiml/blob/da1a2c88596b25deb9de69a4579de506672dd8fe/spec/76_json.md), [schemed_model](https://github.com/Pymann/aiml/blob/da1a2c88596b25deb9de69a4579de506672dd8fe/spec/77_schemed_model.md), [JsonStyle und Serialisierung](https://github.com/Pymann/aiml/blob/da1a2c88596b25deb9de69a4579de506672dd8fe/spec/29_serialize.md) | Schema- und Inhaltsvalidatoren im Spiel. Generator wurde laut Spec mit PixelLab-OpenAPI und Anthropic-Schema getestet. JSON-Reader ist read-only, der Serializer kann Request-Models formen. |
| Externe LLMs und PixelLab | [HTTP/S und fetch_start](https://github.com/Pymann/aiml/blob/da1a2c88596b25deb9de69a4579de506672dd8fe/spec/32_2_network_http_s.md#2-http-client), [REST](https://github.com/Pymann/aiml/blob/da1a2c88596b25deb9de69a4579de506672dd8fe/spec/32_3_network_rest_api.md) | Gemini-, Claude-, OpenAI- und PixelLab-MCP-Adapter, Provider-Schema-Übersetzung, Kosten, Retry, Quoten und Job-Zustand im Spiel. Native HTTPS- und JSON-Bausteine reichen als Grundlage für JSON-RPC. MCP-Initialisierung, Session, Tool-Aufrufe und gegebenenfalls SSE als Adapter prüfen. |
| Multiplayer und Binärdaten | [WebSocket und WSS](https://github.com/Pymann/aiml/blob/da1a2c88596b25deb9de69a4579de506672dd8fe/spec/32_4_network_websockets.md), [TLS](https://github.com/Pymann/aiml/blob/da1a2c88596b25deb9de69a4579de506672dd8fe/spec/32_1_network_tls.md) | Autoritative Spiel-RPCs, Authentifizierung, Rechte, Reconnect, Auftragsverfolgung, Lasttest im Spiel. |
| Hintergrundaufträge | [Threads](https://github.com/Pymann/aiml/blob/da1a2c88596b25deb9de69a4579de506672dd8fe/spec/26_concurrency.md), [Channels](https://github.com/Pymann/aiml/blob/da1a2c88596b25deb9de69a4579de506672dd8fe/spec/27_channels.md), [Thread-Safety](https://github.com/Pymann/aiml/blob/da1a2c88596b25deb9de69a4579de506672dd8fe/spec/47_thread_safety.md) | Worker-Pool, persistente Job-Queue, Hintergrundbudget, Online-EXP und Scheduling im Spiel. |
| RAG und Lore | [AionDB](https://github.com/Pymann/aiml/blob/da1a2c88596b25deb9de69a4579de506672dd8fe/spec/31_db_integration.md), [Indexe](https://github.com/Pymann/aiml/blob/da1a2c88596b25deb9de69a4579de506672dd8fe/spec/45_db_indexed_fields.md), native Embedding-Operationen | Canon, NPC-Geschichte, individuelle Questangebote, Zugriffsschutz, Relevanz, Tokenbudget und Zusammenfassungen im Spiel. Eine externe Vektor-DB ist zunächst nicht erforderlich. |
| Vektorsuche | VecStore mit Persistenz und Cosine Top-K | Lineare Suche mit Mutex. HNSW und skalierbare Parallelabfragen sind optionale AIML-Erweiterungen nach Lastmessung. |
| Inventar, einzigartige Quests, Weltverbindungen | KV, Stores, WAL, Indexe | P0: Transaktionssemantik oder nachgewiesene alternative Persistenz. Uniqueness, Besitz, Questannahme und Weltenwechsel im Spiel absichern. |
| Crafting und Interaktionsmodell | [Tensor-Runtime](https://github.com/Pymann/aiml/blob/da1a2c88596b25deb9de69a4579de506672dd8fe/spec/50_tensor_runtime.md), [DataCreatures-RezeptTransformer](https://github.com/Pymann/datacreatures/blob/b8f5a2f62ac91f9ef9c24a28ead32020a55f1386/prophecy/sources/transformer.aiml), [Kampfcode](https://github.com/Pymann/datacreatures/blob/b8f5a2f62ac91f9ef9c24a28ead32020a55f1386/sources/server/combat.aiml) | Gewichte, Vokabulare, Inputs, garantierte Tags und Trefferpools für The Unknown entwickeln und prüfen. Keine generative LLM-Anfrage pro Craft oder Treffer. |
| Pixelgrafiken und VFX | [Asset Registry](https://github.com/Pymann/aiml/blob/da1a2c88596b25deb9de69a4579de506672dd8fe/spec/44_7_asset_registry.md), Runtime-Registrierung, Prefabs, animierte Darstellung | AssetPrep, Curator, Hash-Manifeste, Anschluss-/Überdeckungsregeln, Z und Kultur im Spiel. P1: Lebensdauer und Verdrängung dynamischer Engine-Assets. |
| Karten und Bewegung | [Physik und Kollisionsabfragen](https://github.com/Pymann/aiml/blob/da1a2c88596b25deb9de69a4579de506672dd8fe/spec/44_4_physics.md), bestehende Karten-/Tile-Engine des Spiels | Fachlicher Navigationsgraph, Schwimmen/Klettern, Zugangsvoraussetzungen, erreichbare Questziele und Rückwege im Spiel. Keine zwingende neue Sprachfunktion. |
| Craft-, mechanische und Bewegungsskills | Models, Zeitmessung, Persistenz und Serverevents | Rezepte mit rekursiven Materialien, Qualitätsstufen, genau ein gemeinsamer Trainingsslot für die drei Gruppen, EXP ausschließlich in Online-Zeit, Anwendung und Lehre. Alle fachlichen Regeln in The Unknown. |
| Automatisierte Tests | [Unit-Testing](https://github.com/Pymann/aiml/blob/da1a2c88596b25deb9de69a4579de506672dd8fe/spec/59_unit_testing.md) und vorhandene Compiler-/Runtime-Tests | Fachliche End-to-End-, Recovery-, Grenzfall- und Lasttests hinzufügen. |

## 3. Priorisierte AIML-TODOs

### P0 – atomare und dauerhaft haltbare AionDB-Änderungen

[Spec 31 §5](https://github.com/Pymann/aiml/blob/da1a2c88596b25deb9de69a4579de506672dd8fe/spec/31_db_integration.md#5-transactions) verspricht ACID. Der [Compiler](https://github.com/Pymann/aiml/blob/da1a2c88596b25deb9de69a4579de506672dd8fe/src/core/builtin_registry.cpp#L6810-L6826) registriert `db.begin`, `db.commit` und `db.rollback` jedoch als denselben Stub, der 0 zurückgibt. Nur `db.checkpoint` besitzt in diesem Ausschnitt eine echte Runtime-Anbindung. Ein Lock serialisiert konkurrierende Zugriffe im Prozess, stellt aber mehrere Änderungen bei einem Absturz nicht gemeinsam wieder her. UNIQUE-Index ist ebenfalls kein Ersatz für eine atomare Reservierung mit weiteren Schreiboperationen.

Folgen bei dauerhaftem Spielbetrieb können doppelte individuelle Quests, verlorene Zutaten, doppelte Craft-Outputs, fehlende Gegenbuchungen bei Handel, unvollständige Weltportale oder Belohnungen ohne Questabschluss sein.

**Empfehlung für AIML.** Echte, dokumentierte Transaktionen über mehrere KV-Keys und erforderliche Stores einschließlich dauerhaftem Commit, Rollback, Isolation und Crash-Recovery implementieren. Eine atomare bedingte Einfügung bzw. ein Compare-and-Set ist für die eindeutige Questreservierung ebenfalls nützlich. Solange das fehlt, Aufrufe als unimplementiert sichtbar machen oder ausdrücklich dokumentieren. Eine einzelne atomare Ereignisaufzeichnung mit Wiederaufbau der abgeleiteten Stores ist als alternative Anwendungsarchitektur möglich, wenn ihre Haltbarkeit nachgewiesen wird. Für mehrere Prozesse zusätzlich einen eindeutigen Eigentümer pro Schreibbereich oder nachweisbare prozessübergreifende Koordination vorsehen.

Abnahme:
- Zwei gleichzeitig akzeptierte individuelle Questangebote mit demselben Fingerprint ergeben genau eine verbindliche Annahme.
- Ein mehrteiliger Craft wird komplett verbucht oder komplett verworfen, einschließlich EXP und Output-Liste.
- Abbruch nach jedem Persistenzschritt, Prozessneustart, Wiederholung derselben Operation und erzwungener Speicherfehler simulieren.
- Nach Wiederanlauf stimmen Primärdaten und abgeleitete Indexe. Eine Erfolgsmeldung wird erst nach gesichertem Commit gesendet.

### P1 – Asset-Lebensdauer und Cache-Eviction

[Spec 44.7](https://github.com/Pymann/aiml/blob/da1a2c88596b25deb9de69a4579de506672dd8fe/spec/44_7_asset_registry.md#todo-access-timestamps-and-cache-eviction) enthält ein ausdrückliches TODO für last_used, Eviction und Pinning. Im [Asset-Runtime-Code](https://github.com/Pymann/aiml/blob/da1a2c88596b25deb9de69a4579de506672dd8fe/src/sys/asset_runtime.cpp#L18-L59) liegen Texturen in einem Stem-Cache. `register_texture` übernimmt den Handle und weist ihn dem Stem zu. Eine automatische Verdrängung ist dort nicht vorhanden. Auch die sichere Behandlung einer erneuten Registrierung mit demselben Stem muss gemeinsam mit den Handle-Eigentümern geprüft werden.

Ein MMO mit ständig generierten Orten, Animationen und VFX kann damit im Langzeitbetrieb unbegrenzt Texturen ansammeln. In AIML einen budgetgesteuerten, referenzsicheren Lebenszyklus für dynamische Texturen vorsehen (Last-used beim tatsächlichen Rendern, aktive Referenzen pinnen, Freigabe auf geeignetem Render-Thread, Nachladen über Manifest-ID). Eine reine LRU-Liste im Spiel kann den Engine-eigenen Speicher nicht alleine freigeben.

Abnahme: Weltreise über viele unterschiedliche Zonen, wiederkehrende Nutzung vorhandener Texturen, gleichzeitiger Zugriff aus Prefabs und Render-Handles, Wechsel alter zu neuer Asset-Version. GPU-/CPU-Speicher muss nach Warm-up bei begrenztem Arbeitsbestand ein Plateau erreichen. Keine defekten Referenzen, doppelten Freigaben oder falschen Bilder. Für kleinen Testbetrieb zunächst die Zahl eindeutiger registrierter Stems begrenzen.

### P1 bedingt – Vektorsuche skalieren

[Spec 31 §3.5](https://github.com/Pymann/aiml/blob/da1a2c88596b25deb9de69a4579de506672dd8fe/spec/31_db_integration.md#35-what-is-vecstore--vector-search-for-ai) beschreibt HNSW. Die [Runtime](https://github.com/Pymann/aiml/blob/da1a2c88596b25deb9de69a4579de506672dd8fe/src/sys/db_runtime.cpp#L3247-L3271) berechnet dagegen für jeden gespeicherten Vektor die Kosinusähnlichkeit unter einem Store-Mutex und sortiert die Top-K. Laufzeit für Vergleiche O(N × d), auch bei kleinem K. VecStore besitzt persistente Öffnung, Löschen und Checkpoint. Scope-/Rechtefilter und Ranking sind Fachaufgaben.

Beispiel mit 128 float32-Werten je Vektor: 100.000 Vektoren belegen rein für die Werte rund 51,2 MB, eine Million rund 512 MB; hinzu kommen IDs, Normen, Index- und Laufzeitspeicher. Eine Suche vergleicht 12,8 bzw. 128 Millionen Komponenten. Daraus allein lässt sich keine Latenz ableiten.

Zunächst den bestehenden Keyword-/Fakten-RAG und kleine, getrennte Vektorsuchräume nutzen. HNSW oder eine andere beschleunigte Suche erst einplanen, wenn Recall, parallele p95-/p99-Zeiten und Tokenersparnis den Aufwand rechtfertigen. Dann Persistenz, Update/Delete, Rebuild, Rechtefilterung und Recall gegen exakte Suche testen. Doku bis dahin auf den aktuellen linearen Algorithmus korrigieren.

### P1 bedingt – sichere parallele Modellinferenz

[Spec 50](https://github.com/Pymann/aiml/blob/da1a2c88596b25deb9de69a4579de506672dd8fe/spec/50_tensor_runtime.md#18-implementation-notes) bezeichnet den Autograd-Graphen als globalen Singleton. Der [aktuelle C++-Code](https://github.com/Pymann/aiml/blob/da1a2c88596b25deb9de69a4579de506672dd8fe/src/sys/tensor_runtime.cpp#L81-L110) verwendet bereits thread_local für Graph, no-grad-Flag, Tensorregister und MHA-Arbeitsbereiche. Das ist eine positive Abweichung. Daraus folgt jedoch nicht ohne Test, dass ein über Threads geteilter Satz Tensor-Handles und Gewichte sicher ist. [WASM-Stubs](https://github.com/Pymann/aiml/blob/da1a2c88596b25deb9de69a4579de506672dd8fe/src/sys/tensor_stub_wasm.cpp) belegen, dass die Tensor-Runtime dort derzeit nicht materialisiert wird. CPU/OpenBLAS ist für kleine native Modelle vorgesehen.

Für DataCreatures-artige Crafting-/Interaktionsmodelle zuerst native serverseitige Inferenz, pro Worker klarer Modellbesitz oder eine dedizierte Inferenzinstanz, keine Änderung der Gewichte im laufenden Request. Batch-Verarbeitung und BLAS-Threadzahl nach Messung wählen. GPU-Unterstützung, ONNX-Import oder WASM-Tensoren sind keine Voraussetzung, solange CPU-Inferenz die Latenzziele erreicht.

[Das ältere Multi-Head-BCE-Issue](https://github.com/Pymann/aiml/blob/da1a2c88596b25deb9de69a4579de506672dd8fe/doc/issues/2026-06-04_autodiff_bce_multihead_gradient_accumulation.md) dokumentiert instabile Trainingsläufe durch stale Gradients. Die heutige [Tensor-Spec](https://github.com/Pymann/aiml/blob/da1a2c88596b25deb9de69a4579de506672dd8fe/spec/50_tensor_runtime.md#14-autograd) enthält explizite zero_grad-Regeln. Das ist ein Anlass für einen Regressionstest mit den tatsächlichen Craft-/Combat-Heads und reproduzierbaren Modellversionen, kein Beleg für einen weiterhin vorhandenen Laufzeitfehler.

### P2 – Komfort, Skalierung und Dokumentationslücken

| Arbeit | Aktueller Befund | Wann erforderlich |
|---|---|---|
| Function Cascades | [Spec 57](https://github.com/Pymann/aiml/blob/da1a2c88596b25deb9de69a4579de506672dd8fe/spec/57_function_cascades.md) enthält ausführbare verschachtelte Dispatches, Beispieltests und die rekursive Dispatch-Strategie. Pool-Typ in Signaturen, typwechselnde Carrier und bestimmte Kontextmatches über Verschachtelungsgrenzen bleiben als Grenzen dokumentiert. | Wenn Skill-Auswertung oder Darstellung diese Formen tatsächlich benötigen. Andernfalls ein stabiler gemeinsamer Carrier und normale Interfaces. |
| Service-Deklarationen | [Spec 66](https://github.com/Pymann/aiml/blob/da1a2c88596b25deb9de69a4579de506672dd8fe/spec/66_services.md) ausdrücklich Design, nicht implementiert. | Optional für generierte RPC-/REST-/CLI-Verträge. Bestehende HTTP-, WebSocket- und Mirror-Bausteine reichen als Grundlage. |
| Channels | [Spec 27](https://github.com/Pymann/aiml/blob/da1a2c88596b25deb9de69a4579de506672dd8fe/spec/27_channels.md) implementiert und getestet. close, select, try_recv, recv-Timeout und Kapazitätsabfrage fehlen. | Falls der Scheduler solche Primitive benötigt. Vorerst Worker mit Sentinel-Job, Zustandsmodell und eigener begrenzter Queue. |
| AionDB-Abfragen | [Spec 45](https://github.com/Pymann/aiml/blob/da1a2c88596b25deb9de69a4579de506672dd8fe/spec/45_db_indexed_fields.md) bietet Sekundär-, Listen- und Unique-Indexe. Composite/Range-Indexe fehlen, skip_empty noch nicht verdrahtet; Spec 31 nennt Joins als offen. | Wenn zusammengesetzte Schlüssel und gezielte Nachschläge für Lore/Assets nicht mehr ausreichen. |
| Asset-use | [Spec 74](https://github.com/Pymann/aiml/blob/da1a2c88596b25deb9de69a4579de506672dd8fe/spec/74_asset_use.md) teilweise implementiert, Warnung für ungenutzte Assets, Tree-Shake-Hook und .d-Abhängigkeit noch offen. | Für Optimierung großer statischer Bundles; Live-Assets über Runtime-Registry benötigen diese Erweiterung nicht. |
| MCP-/SSE-Bibliothek | HTTP(S), Header, JSON, natives Streaming und async Fetch existieren. Keine separate vollständige MCP-Client-API im geprüften Stand nachgewiesen. | Wiederverwendbare AIML-Bibliothek bei mehreren MCP-Diensten; PixelLab-Adapter kann zunächst im Spiel liegen. Teste SSE getrennt, falls der Dienst es tatsächlich verlangt. |
| AI-Spec | [Spec 51](https://github.com/Pymann/aiml/blob/da1a2c88596b25deb9de69a4579de506672dd8fe/spec/51_ai_support.md) führt dense und triplet als geplant; [Runtime-Header](https://github.com/Pymann/aiml/blob/da1a2c88596b25deb9de69a4579de506672dd8fe/src/sys/ai_runtime.h) und [test_ai_dense](https://github.com/Pymann/aiml/blob/da1a2c88596b25deb9de69a4579de506672dd8fe/tests/test_ai_dense.aiml) enthalten bereits encode_dense, triplet_loss und triplet_grad. | Dokumentation aktualisieren, konkrete Funktionen vor Verwendung in der Zieltoolchain testen. |
| JSON-Schreiben und Schema-Begrenzungen | JSON-Reader read-only; JsonStyle-Serializer vorhanden; schemed_model ist Typgenerierung, keine vollständige semantische Weltvalidierung. | Dynamische JSON-Schreib-API oder zusätzliche Schemaformen sind nur bei konkret fehlender Abbildung erforderlich. |

## 4. Umsetzungsreihenfolge

```mermaid
flowchart TD
    A["AIML heute"] --> B["Spielbarer Prototyp"]
    A --> C["Persistenz absichern"]
    A --> D["Asset-Lebensdauer"]
    B --> E["RAG und ML messen"]
    C --> F["Persistenter Mehrspielerbetrieb"]
    D --> F
    E --> G{"CPU oder Suche zu langsam?"}
    G -->|Ja| H["Gezielt beschleunigen"]
    G -->|Nein| I["Bestehende Runtime"]
    H --> F
    I --> F
```

- Sofort mit Models, Classgroups, Cascades, AionDB-Katalogen, JSON, HTTPS, bestehenden Asset-Funktionen und nativen DataCreatures-artigen Modellen arbeiten. Verwerfbare Testwelten können einen einzelnen Schreiber verwenden.
- Parallel die Haltbarkeit gemeinsamer Zustandsänderungen entscheiden. Für einen dauerhaft persistenten MMO-Betrieb vor Freigabe echte Transaktionen oder eine getestete Alternative nachweisen.
- Als nächstes Engine-seitige Cache-Limits und Asset-Lebensdauer angehen. Der Testbetrieb braucht bis dahin einen begrenzten dynamischen Asset-Bestand.
- Erst nach reproduzierbaren Benchmarks weitere Arbeit an HNSW, GPU, Scheduler-Komfort oder automatisch generierten Services priorisieren.

Die Spielmechanik selbst (Craft-Skills, gemeinsame Online-Trainingszeit, Tag-Garantien, Trefferpools, Lehrer, NPC-Historien, Quest-Fingerprints, Volks-/Gildenregeln, begehbare Orte und kuratierte Assets) verbleibt im Spielrepository. Diese Prüfung schlägt keine Änderungen am AIML-Quellcode vor und bestätigt keine Produktionsreife.
