# AIML: Auffaelligkeiten mit Interfaces (13.12.2026, aiml v2.0.0.16)

Gefunden beim Bau der austauschbaren Kartengrafik (`MapGraphics`,
src/client/world/map_graphics.aiml); im Code umgangen, gehoeren eigentlich
nach github.com/Pymann/aiml.

1. **bool-Argument ueber einen Interface-Aufruf.**  `[base, string, [[inside, bool]]]`
   und `call: [graphics.base, true]` mit `graphics: ptr<MapGraphics>`: das Modul
   besteht die LLVM-Pruefung nicht ("Call parameter type does not match
   function signature", i32 statt i8).  Umgehung: `i32` statt `bool`.
2. **Interface-Zeiger mit null vergleichen.**  `{ eq: [<.graphics, null] }` auf
   einem Feld `ptr<MapGraphics>` meldet "Cannot apply eq/neq to struct type
   without __eq__: AimlFatPtr_KartenGrafik" und stuerzt danach mit einer
   LLVM-Assertion (ICmp, verschiedene Typen) ab.  Umgehung: eigener Merker
   (`graphics_name` leer = noch keine Grafik).
3. **`set` auf eine lokale `ptr<Interface>`-Variable bindet nicht um.**
   `decl: [graphics, ptr<MapGraphics>, slot]`, spaeter `set: [graphics, images]`:
   die Aufrufe gingen weiter an das erste Objekt.  Umgehung: neue Variable.
4. **bool-Variable als `if`-Bedingung in verschachtelten Schleifen.**
   `if: [underlay, true]` (unterlegen: bool) innerhalb von zwei `while`
   brachte den Compiler zum Absturz (ICmp-Assertion), ohne Zeilenangabe.
   Umgehung: `i32` und `{ eq: [underlay, 1] }`.
