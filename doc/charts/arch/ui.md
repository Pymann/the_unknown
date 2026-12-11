# UI-Aufbau (Stand 11.12.2026)

```mermaid
flowchart TB
  MAIN["client_main.aiml<br/>engine.run, TU_FRAMES"] --> SPIEL["SpielUi<br/>Zustand: Erstellung / Spiel"]
  DEMO["DemoDaten<br/>Weltbibel, startort.json"] --> SPIEL
  SPIEL --> START["UiStart + UiLayout<br/>Leinwand, Skala, Schriften"]
  SPIEL --> ERST["CharakterErstellung -> BeitrittReq"]
  SPIEL --> HUD["Hud: Status, Zone, Leiste, Skills, Meldung"]
  SPIEL --> INV["InventarAnsicht"] --> INVL["Inventar (shared)"]
  SPIEL --> BOGEN["Charakterbogen"]
  SPIEL --> DIALOG["DialogBox"]
  SPIEL --> KARTE["ZonenKarte"] --> RASTER["KartenRaster"]
  SPIEL --> KAMPF["KampfAnzeige"] --> KZ["KampfVorraete, AngriffsLadung (shared)"]
  MALER["RahmenMaler"] -.Texturen.-> ERST & HUD & INV & BOGEN & DIALOG & KARTE
  SYM["PixelSymbole<br/>assets/ui/symbole.yaml"] -.Texturen.-> HUD & INV & KAMPF
```

Spaeter ersetzt der Server die DemoDaten: `BeitrittReq` per RPC `beitreten`,
Zonen per Zonen-Sync (PR 2), Dialogtexte vom NPC-Dialog (Schritt 7).
