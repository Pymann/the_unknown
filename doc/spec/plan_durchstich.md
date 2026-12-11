# Plan: der kleinste vertikale Durchstich

Architektur-Entscheidung (11.12.2026): eigener API-Schluessel pro Spieler, im
Browser gespeichert; der WASM-Client ruft Claude direkt, der Server bleibt
autoritativ fuer die gemeinsame Welt (doc/charts/arch/architektur.md).  Der
LLM-Client aus Schritt 2 laeuft deshalb im Client; Schritt 3 bleibt als
Headless-Werkzeug fuer Tests und Messungen.

Ziel: Zwei Browser verbinden sich, jeder benennt seinen Charakter und waehlt eine
Rasse, beide erscheinen in Nebelfurt und sehen sich.  Einer geht durch einen
Ausgang, und die Nachbarzone entsteht in diesem Moment per Claude.  Der andere
folgt und sieht dieselbe Zone.  Jeder Schritt endet mit einem Test.

- [x] **0. Grundgeruest.**  Weltmodell, Weltbibel, Startort, Validator mit Test,
      Server lauscht, Static-Host, `run_tests.sh`.
- [ ] **1. Model → JSON Schema** (in aiml).  Ein Aufruf liefert das Schema eines
      Models mit `required` und `additionalProperties: false` (Strict Tool Use).
      Abnahme: Schema fuer `WeltFragment` gleich einem eingefrorenen Erwartungswert.
      Schreiben des Request-JSON: `sys.serialize` mit `JsonStyle.bare = 1`;
      Felder mit Namen unter drei Zeichen (`id`) ueber Aliase (spec/15).
- [ ] **2. LLM-Client, nicht streamend.**  `llm.anthropic(request) -> response`
      ueber `rest`, Schluessel vom Spieler (im Client) bzw. aus der Umgebung (Headless-Werkzeug), Header `anthropic-dangerous-direct-browser-access: true` im Browser, Retry mit `retry-after` bei
      429/5xx, `stop_reason` inkl. `refusal` pruefen.  In der CI gegen einen
      AIML-Mock-Server; ein Live-Rauchtest von Hand.  OpenAI als zweiter Adapter.
- [ ] **3. Headless-Generator `worldgen`.**  `worldgen zone --from startort --exit nord`:
      Kontext (Weltbibel, Nachbarzone) → strukturierte Ausgabe `WeltFragment` →
      Validator → einmal reparieren (Fehler als Tool-Ergebnis) → AionDB.
      Hier messen: Latenz, Kosten, Qualitaet pro Zone.
- [ ] **4. Persistenz.**  WeltDienst speichert Zonen in AionDB statt im Speicher;
      Generierungs-Log mit Modell, Prompt-Hash, Zeit, Kosten.
- [~] **5. Server-Ablauf.**  Erledigt: `beitreten`, `zone_holen`, `fragment_einreichen`
      (Zonen im Speicher, Integrationstest mit zwei Clients).  Offen: Push an
      alle Spieler bei neuer Zone, Positionen/Praesenz, Speichern (Schritt 4).
      Urspruenglich:  Join mit Name und Rasse (`BeitrittReq`); unbekannter
      Ausgang → Auftrag in Warteschlange (Sperre pro Zone), `spawn`-Thread
      generiert, Wartende bekommen die Zone per RPC.  Nachbarn vorausgenerieren.
- [ ] **6. 2D-WASM-Client.**  Kachelraster aus festem Tileset je Terrain, Spieler
      als Sprites, Beschreibung und Ausgaenge im UI.  Headless-E2E mit zwei Tabs
      wie in The9Rooms.
- [ ] **7. NPC-Dialog** als erster echter Tool-Use: Haiku antwortet, darf nur
      `give_quest(type, target)` und `offer_item(item_id)` aus dem Regelkatalog rufen.

Danach: Bilder fuer Portraets und Icons (OpenAI, asynchron, zwischengespeichert),
Spielleiter-Agent fuer Handlungsboegen, Klassen aus dem Spielverhalten, Interest
Management in `mirror`, MCP-Adapter fuer eine Spielleiter-Konsole.

Offen: Valgrind-Lauf der Tests braucht AOT-Build oder die Unterdrueckungen aus
aiml (der JIT selbst meldet LLVM-Lecks).
