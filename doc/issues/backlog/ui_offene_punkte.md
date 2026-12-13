# UI: offene Punkte (11.12.2026)

- **Faehigkeiten**: das Aktionsfeld hat neun Plaetze (Tasten 1-9); Angriff und
  Trank sind fest belegt.  Woher Faehigkeiten kommen und wie man die sieben
  freien Felder belegt (Ziehen aus einer Liste?), ist offen.
- **Hit-Trace mit Hintergrund**: Fenster-Hintergruende sind `rect`-Kinder und
  tauchen im Hit-Trace auf, `expect_only_hit` passt deshalb nicht fuer Knoepfe
  auf Fenstern; die Tests pruefen `expect_hit` + `expect_no_hit`.
- **Kartenkuerzel**: Felder zeigen drei Buchstaben, gleich beginnende Namen
  sind erst beim Antippen unterscheidbar.  Spaeter Terrain-Symbole je Feld.
- **Gegnerbild** in der Kampfanzeige ist ein Platzhalter-Symbol; Figuren kommen
  mit der Spielwelt-Ansicht (Schritt 6).
- **WASM-Build**: `exodus-client.json` baut den Client nativ mit
  `asset_directories: [assets]`; ein wasm32-Ziel und der Test im Browser
  (zwei Tabs wie in The9Rooms) folgen mit Schritt 6.
