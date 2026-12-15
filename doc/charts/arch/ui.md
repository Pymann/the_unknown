# UI-Aufbau (Stand 11.12.2026)

```mermaid
flowchart TB
  MAIN["client_main.aiml<br/>engine.run, TU_FRAMES"] --> SPIEL["GameUi<br/>Zustand: Erstellung / Spiel"]
  DEMO["DemoData<br/>Weltbibel, startort.json"] --> SPIEL
  SPIEL --> START["UiStart + UiLayout<br/>Leinwand, Skala, Schriften"]
  SPIEL --> ERST["CharacterCreation -> JoinReq"]
  SPIEL --> HUD["Hud: Status, Zone, Leiste, Skills, Meldung"]
  SPIEL --> INV["InventoryView"] --> INVL["Inventory (shared)"]
  SPIEL --> BOGEN["CharacterSheet"]
  SPIEL --> DIALOG["DialogBox"]
  SPIEL --> KARTE["ZoneMap"] --> RASTER["MapGrid"]
  SPIEL --> KAMPF["CombatDisplay"] --> KZ["CombatSupplies, AttackCharge (shared)"]
  MALER["FramePainter"] -.Texturen.-> ERST & HUD & INV & BOGEN & DIALOG & KARTE
  SYM["PixelSymbols<br/>assets/ui/symbols.yaml"] -.Texturen.-> HUD & INV & KAMPF
```

Spaeter ersetzt der Server die DemoData: `JoinReq` per RPC `join`,
Zonen per Zonen-Sync (PR 2), Dialogtexte vom NPC-Dialog (Schritt 7).
