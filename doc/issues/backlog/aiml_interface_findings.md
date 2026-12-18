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
5. **Falscher Argumenttyp an einer freien Funktion wird nicht abgewiesen**
   (15.12.2026, v2.0.0.23).  `call: [deeds_until, winner, winner, "victory", 100]`
   mit erstem Parameter `ref<SkillKit>` und `winner: CharacterSkills` kompiliert
   und stuerzt zur Laufzeit mit SIGSEGV ab, statt beim Uebersetzen einen
   Typfehler zu melden.  Gefunden in test/unit/test_skill_rules.aiml.
6. **`if: [flag, true]` mit einer bool-Variablen** stuerzt weiterhin ab (wie 4.),
   auch ohne verschachtelte Schleife (SkillValidator, 15.12.2026, v2.0.0.23).
   Umgehung: `{ eq: [flag, true] }`.
7. **`list<bool>.contains`** bringt den Compiler zum Absturz (16.12.2026,
   v2.0.0.23, Raetsel).  Umgehung: Schleife.
8. **`{ at: [liste, { call: [math.min, ...] }] }`**: Index direkt aus `math.min`
   stuerzt den Compiler ab.  Umgehung: erst `decl: [i, i32, ...]`.
9. **`sys.serialize` eines Feldes hinter einem Zeiger** (`scene.fragment` mit
   `scene: ptr<WorldScene>`) lieferte 13 unsinnige Zeichen.  Umgehung: erst in
   eine lokale Variable kopieren, dann serialisieren.
10. **Eigenes Member als Interface-Argument** (18.12.2026, v2.0.0.24).  Eine
    Klasse gibt ihr Member `<.prov` (`ptr<Konkret>`) an eine Methode mit
    Parameter `ref<Iface>`: SIGSEGV (addr=nil) beim ersten Interface-Aufruf.
    Ursache im Compiler: `declaredTypeOfExpr` kennt `<.feld` nicht, der
    Methodenaufruf baut deshalb keinen Fat-Pointer {obj, vtable} und gibt den
    nackten Zeiger weiter.  Eine typisierte lokale Variable
    (`decl: [p, ref<Konkret>, <.prov]`), `obj.prov` von aussen oder ein Member
    vom Typ `ptr<Iface>` gehen.  Das ist der Absturz, den Codex im
    AiService/AiLine mit den Wire-Codecs umgangen hat
    (doc/spec/text_provider_dispatch.md).  Fix mit Regressionstest:
    https://github.com/Pymann/aiml/pull/172 (lokal nicht gebaut, CI prueft).
