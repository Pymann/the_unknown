# AIML in WASM: Auffaelligkeiten beim Zonen-Erzeuger (11.12.2026)

Gefunden beim Bau des Zonenwechsels; im Code umgangen, gehoeren eigentlich
nach github.com/Pymann/aiml.

1. **Map-Literal wird in wasm32 falsch freigegeben.**
   `decl: [seiten, map<string:i32>, {nord: 0, ost: 1, ...}]` als lokale
   Variable in `KartenValidator.erreichbarkeit_pruefen`: nach einigen Aufrufen
   `RuntimeError: memory access out of bounds` in `aiml_map_free`
   (`aiml_map_handle_release`).  Nativ unauffaellig.  Im Browser stuerzte
   der Tab ohne Meldung ab.  Umgehung: Liste + `index_of`.
2. **i64 rechnet in wasm32 anders als nativ.**  Ein LCG mit
   `{ "%": [x, 4294967296] }` auf einem i64-Feld lieferte ab 2^31 negative
   Werte (nativ positiv) → negativer Listenindex.  Umgehung: Zufall ganz in
   i32 (Park/Miller mit Schrage-Zerlegung).
3. **String-Argument zeigt auf das Feld.**  Im UI-Test wurde
   `spiel.welt.fragment.zone.zone_id` direkt als `string`-Argument
   uebergeben; nach dem Zonenwechsel sah die Funktion den neuen Wert.
   Umgehung: vorher mit `"${...}"` kopieren.
