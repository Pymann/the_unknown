# Startort bestimmt die KI, nach Volk (11.12.2026)

Wunsch von Nikolai: Wo ein neuer Character anfaengt, entscheidet die KI.
Naheliegend ist, dass Angehoerige desselben Volks in aehnlichen Gebieten oder
Doerfern anfangen.

- Die Charaktererstellung (src/client/ui/character_creation.aiml) schickt nur
  `JoinReq` (Name, Volk); sie zeigt und waehlt keinen Startort.
- Vorschlag: In der Weltbibel bekommt jedes Volk ein Heimat-Profil (bevorzugte
  Terrains, Place-Typen, Ton).  Beim ersten Beitritt eines Volks erzeugt die KI
  dessen Heimatzone als `WorldFragment` (durch den Validator); spaetere Spieler
  desselben Volks starten dort oder in einer Nachbarzone, die zum Profil passt.
- Betrifft: Server-Beitritt (PR 2, `join`), Generierungs-Pipeline
  (plan_vertical_slice Schritt 3/5), Weltbibel-Format.
- Offen: Was passiert, wenn die Heimatzone voll ist?  Treffen sich Voelker in
  Nebelfurt (Startort als gemeinsamer Knoten) oder erst spaeter?
