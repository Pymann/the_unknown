# Architektur (Stand 15.12.2026)

Client und Server stehen getrennt im selben Code.  Der Client spricht den
Server nur ueber die `GameApi` an (doc/spec/rpc.md); heute ruft der
`ServerLink` den Server im selben Prozess auf und serialisiert dabei jede
Anfrage und Antwort, spaeter ersetzt ihn ein RPC-Link.  Der Server ist die
Classgroup `ServerCore`; er spricht mit Claude und PixelLab und haelt alle
Daten (doc/spec/server_storage.md).  Die API-Schluessel gehoeren dem Spieler,
liegen im Client und gehen nur mit dem jeweiligen Auftrag an den Server.

```mermaid
flowchart TB
  subgraph Client["Client (nativ / WASM)"]
    UI["GameUi, Szenen, Dialog-UI"]
    KEY["API-Schluessel des Spielers<br/>(nur lokal, storage.*)"]
    STORY["GameStory: Conversation, QuestBook,<br/>AiClient, Faktenstand"]
    STORE["GameStorage, ZoneTravel, TileTextures"]
    LINK["ServerLink (Stub)<br/>implements GameApi<br/>JSON hin und zurueck"]
  end
  subgraph Server["ServerCore (Classgroup)"]
    API["GameApiServer<br/>implements GameApi"]
    WORLD["WorldService + WorldValidator"]
    VAL["StoryValidator, Kataloge, Fakten"]
    AI["AiService (Claude)"]
    PIX["PixelLabGateway"]
    CHAR["CharacterRepository"]
    DATA["DataStore"]
  end
  BACK[("KvBackend:<br/>Memory | Geraet | AionDB")]
  CLAUDE["Claude API"]
  PIXL["PixelLab API"]
  MIRROR["GameServer (mirror, ws)"]

  UI --> STORY --> LINK
  UI --> STORE --> LINK
  KEY -. "nur mit dem Auftrag" .-> LINK
  LINK -->|"GameApi (heute in-process)"| API
  MIRROR -->|"join, zone_get, fragment_submit"| API
  API --> WORLD & VAL & AI & PIX & CHAR
  AI --> VAL
  AI --> CLAUDE
  PIX --> PIXL
  WORLD & AI & PIX & CHAR --> DATA --> BACK
```

Naechste Schritte: RPC-Link statt Stub (alle GameApi-Methoden ueber den
`GameServer`), Sitzungen je Verbindung, Fakten auf dem Server, Zonen-Sync
der geteilten Welt.
