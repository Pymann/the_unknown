# Leinwand folgt dem Drehen des Telefons nicht (aiml)

`engine.prefab_scene_init` legt die Design-Groesse beim ersten Aufruf fest;
spaeter aendert nur `aiml_prefab_scene_resize` die Bildschirmgroesse, und die
Szene wird dann **ungleichmaessig** gestreckt (rsx != rsy).  Dreht der Spieler
das Telefon, waeren Pixel und Rahmen verzerrt.

UiLayout waehlt die Leinwand heute einmal beim Start (Hoch- oder Querformat).
Gebraucht wird in aiml ein Aufruf wie `engine.prefab_set_design(w, h)`, danach
stellt `Hud.platzieren` / `SpielUi` alles neu.  Bis dahin: Ausrichtung beim
Start festlegen (im App-Manifest bzw. per Seite fuer WASM).
