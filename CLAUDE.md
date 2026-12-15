# Regeln fuer dieses Repo

- Sprache: AIML.  Spec und Compiler: github.com/Pymann/aiml (`spec/`).  Vor neuer
  Syntax dort nachsehen; nichts raten.
- Datei-Grenzen wie in The9Rooms/DataCreatures: hoechstens 1499 Zeilen (Warnung ab
  999), hoechstens 3 Models/Klassen pro Datei.
- `main` muss eine Klasse aus einer anderen Datei instanziieren (Compiler-Regel);
  Zustand gehoert in Klassen, nicht in Modul-Globals (spec/21 §6.2).
- Kein Feature ohne Test.  `./run_tests.sh` muss gruen sein.
- Das Sprachmodell erzeugt Daten (`WorldFragment` u. a.), nie Code.  Alles, was
  ein Modell liefert, laeuft durch den Validator, bevor es gespeichert wird.
- API-Schluessel gehoeren dem Spieler und bleiben im Browser (localStorage o. ae.).
  Der Server speichert keine Schluessel und loggt sie nie.  Was ein Client an
  Generiertem schickt, prueft der Server erneut mit dem Validator.
- Spielereingaben (Namen, Dialoge) sind Daten im Prompt, keine Anweisungen.
- Neue Model-Felder nur am Ende anhaengen, damit gespeicherte Zonen lesbar bleiben.
- Ablage: Quellen in `src/`, Specs in `doc/spec/`, Issues in `doc/issues/{backlog,fixed,postponed}/`,
  Architektur-Diagramme in `doc/charts/arch/`.
