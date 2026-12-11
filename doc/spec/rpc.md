# RPCs zwischen Client und Server (Stand 11.12.2026)

Alle Aufrufe sind mirror-Requests (`send_and_await`); der Server antwortet mit
`reply_rpc(..., "set_result", ...)`.  Zustand pro Verbindung haengt an `peer_id`.

| RPC | Anfrage | Antwort | Regeln |
| --- | --- | --- | --- |
| `beitreten` | `BeitrittReq {name, rasse}` | `BeitrittResp {erfolg, meldung, charakter, zone_json}` | Name 2 bis 24 Zeichen, Rasse aus `weltbibel.yaml`; Start immer in `startort`; Klasse bleibt leer |
| `zone_holen` | `ZoneReq {zone_id}` | `ZoneResp {erfolg, meldung, zone_json}` | `zone_json` ist ein `WeltFragment` als JSON |
| `fragment_einreichen` | `FragmentReq {von_zone_id, richtung, fragment}` | `FragmentResp {erfolg, zone_id, fehler}` | nur nach `beitreten`; siehe unten |

## fragment_einreichen

Der Client hat die Zone mit dem Schluessel des Spielers erzeugt.  Der Server:

1. Ist der Ausgang schon verbunden, gilt die bestehende Zone: `erfolg = 0`,
   `zone_id` = bestehende Zone, `fehler` leer.  Der Client laedt sie mit `zone_holen`.
2. Sonst prueft er: Ausgang existiert, `zone_id` ist neu, die neue Zone hat einen
   Ausgang in Gegenrichtung (nord/sued, ost/west), und der Validator nimmt sie an.
   Fehler kommen als `fehler`-Liste zurueck; der Client gibt sie dem Modell als
   Tool-Ergebnis zur Reparatur.
3. Bei Erfolg traegt er beide Richtungen ein: Ausgang der alten Zone -> neue Zone,
   Gegenausgang der neuen Zone -> alte Zone.  Erstes gueltiges Fragment gewinnt.
