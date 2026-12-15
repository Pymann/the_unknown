# Architektur (Stand 11.12.2026)

Jeder Spieler hinterlegt nach der Account-Anlage seinen eigenen API-Schluessel.
Der Schluessel bleibt im Browser; der Server speichert ihn nicht.  Der Server
ist trotzdem noetig: er entscheidet, welche Version einer neuen Zone gilt, und
speichert die gemeinsame Welt.

```mermaid
flowchart TB
  subgraph Browser["Browser des Spielers (WASM)"]
    UI["2D-Prefabs, Tileset, Dialog-UI"]
    KEY["eigener API-Schluessel<br/>(nur lokal)"]
    LLM["LLM-Client"]
    VAL_C["Validator (geteilt)"]
  end
  CLAUDE["Claude API<br/>(direkt aus dem Browser,<br/>anthropic-dangerous-direct-browser-access)"]
  subgraph Server["Spielserver (AIML, autoritativ)"]
    SYNC["Welt-Sync und Praesenz (mirror)"]
    VAL_S["Validator"]
    WELT["WorldService: erstes gueltiges Fragment gewinnt"]
  end
  DB[("AionDB: Zonen, Kanon, Spieler")]
  OPENAI["OpenAI API (Bilder)<br/>ueber den Server durchgereicht,<br/>Schluessel nicht gespeichert"]

  KEY --> LLM --> CLAUDE
  LLM --> VAL_C -->|"WorldFragment per RPC"| SYNC
  SYNC --> VAL_S --> WELT --> DB
  WELT -->|"gueltige Zone an alle"| SYNC --> UI
  Server -.-> OPENAI
```

Offen: OpenAI-Aufrufe direkt aus dem Browser sind laut Berichten im OpenAI-Forum
nicht verlaesslich (CORS); deshalb laufen sie ueber den Server.
