# Startort bestimmt die KI, nach Volk (11.12.2026)

Wunsch von Nikolai: Wo ein neuer Charakter anfaengt, entscheidet die KI.
Naheliegend ist, dass Angehoerige desselben Volks in aehnlichen Gebieten oder
Doerfern anfangen.

- Die Charaktererstellung (src/client/ui/charakter_erstellung.aiml) schickt nur
  `BeitrittReq` (Name, Volk); sie zeigt und waehlt keinen Startort.
- Vorschlag: In der Weltbibel bekommt jedes Volk ein Heimat-Profil (bevorzugte
  Terrains, Ort-Typen, Ton).  Beim ersten Beitritt eines Volks erzeugt die KI
  dessen Heimatzone als `WeltFragment` (durch den Validator); spaetere Spieler
  desselben Volks starten dort oder in einer Nachbarzone, die zum Profil passt.
- Betrifft: Server-Beitritt (PR 2, `beitreten`), Generierungs-Pipeline
  (plan_durchstich Schritt 3/5), Weltbibel-Format.
- Offen: Was passiert, wenn die Heimatzone voll ist?  Treffen sich Voelker in
  Nebelfurt (Startort als gemeinsamer Knoten) oder erst spaeter?
