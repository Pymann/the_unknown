# Machbarkeit (Kurzfassung, 11.12.2026)

Die ausfuehrliche Analyse liegt als Dokument im Claude-Projekt
„Machbarkeit: KI-generiertes 2D-MMORPG“
(https://claude.ai/artifact/HSeEFx1eAGA69h92hFTq9C).

- **Machbar** auf dem vorhandenen Stack: aiml hat HTTPS-Client, WebSockets,
  `mirror` (Delta-Sync, RPCs, `peer_id`), 2D-Prefabs, WASM-Ziel, AionDB.
- **Wiederverwendet** wird das Weltmodell aus DataCreatures (Realm, Zone, Place,
  NPC, Zonenuebergang) und das Muster Server / WASM-Client / Static-Host.
- **Es fehlt** (in aiml): JSON Schema aus AIML-Models, ein LLM-Client fuer die
  Anthropic Messages API (und OpenAI), spaeter ein SSE-Parser fuer Streaming und
  Interest Management in `mirror`.  Schlichtes JSON schreibt `sys.serialize`
  bereits mit `JsonStyle.bare = 1` (spec/29 §5.2a).
- **Es fehlt** (hier): Tool-Use-Schleife, Generierungs-Pipeline mit Validator
  und Reparatur, Kanon/Faktenspeicher, Assets, Kostenbudget.
- **MCP**: fuer das Spiel nicht noetig; direkter Tool Use ueber die API.  Ein
  MCP-Adapter lohnt sich spaeter als Spielleiter-Konsole.
- **Bilder** erzeugt Claude nicht; dafuer OpenAI, zuerst nur Portraets und Icons.
  Die Karte nutzt anfangs ein festes Tileset.
