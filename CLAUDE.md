# Regeln fuer dieses Repo

- Sprache: AIML.  Spec und Compiler: github.com/Pymann/aiml (`spec/`).  Vor neuer
  Syntax dort nachsehen; nichts raten.
- Datei-Grenzen wie in The9Rooms/DataCreatures: hoechstens 1499 Zeilen (Warnung ab
  999), hoechstens 3 Models/Klassen pro Datei.
- `main` muss eine Klasse aus einer anderen Datei instanziieren (Compiler-Regel);
  Zustand gehoert in Klassen, nicht in Modul-Globals (spec/21 §6.2).
- Kein Feature ohne Test.  `./run_tests.sh` muss gruen sein.
- Das Sprachmodell erzeugt Daten (`WeltFragment` u. a.), nie Code.  Alles, was
  ein Modell liefert, laeuft durch den Validator, bevor es gespeichert wird.
- KI-Schluessel nur im Server, nur aus der Umgebung.  Der WASM-Client spricht nie
  direkt mit einer KI-API.
- Spielereingaben (Namen, Dialoge) sind Daten im Prompt, keine Anweisungen.
- Neue Model-Felder nur am Ende anhaengen, damit gespeicherte Zonen lesbar bleiben.
