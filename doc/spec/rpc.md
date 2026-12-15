# RPCs zwischen Client und Server (Stand 11.12.2026)

Alle Aufrufe sind mirror-Requests (`send_and_await`); der Server antwortet mit
`reply_rpc(..., "set_result", ...)`.  Zustand pro Verbindung haengt an `peer_id`.

| RPC | Anfrage | Antwort | Regeln |
| --- | --- | --- | --- |
| `join` | `JoinReq {name, race}` | `JoinResp {success, notice, character, zone_json}` | Name 2 bis 24 Zeichen, Rasse aus `world_bible.yaml`; Start immer in `start_town`; Klasse bleibt leer |
| `zone_get` | `ZoneReq {zone_id}` | `ZoneResp {success, notice, zone_json}` | `zone_json` ist ein `WorldFragment` als JSON |
| `fragment_submit` | `FragmentReq {from_zone_id, direction, fragment}` | `FragmentResp {success, zone_id, error}` | nur nach `join`; siehe unten |

## fragment_submit

Der Client hat die Zone mit dem Schluessel des Spielers erzeugt.  Der Server:

1. Ist der Ausgang schon verbunden, gilt die bestehende Zone: `success = 0`,
   `zone_id` = bestehende Zone, `error` leer.  Der Client laedt sie mit `zone_get`.
2. Sonst prueft er: Ausgang existiert, `zone_id` ist neu, die neue Zone hat einen
   Ausgang in Gegenrichtung (north/south, east/west), und der Validator nimmt sie an.
   Fehler kommen als `error`-Liste zurueck; der Client gibt sie dem Modell als
   Tool-Ergebnis zur Reparatur.
3. Bei Erfolg traegt er beide Richtungen ein: Ausgang der alten Zone -> neue Zone,
   Gegenausgang der neuen Zone -> alte Zone.  Erstes gueltiges Fragment gewinnt.
