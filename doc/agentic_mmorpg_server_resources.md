# Serverbedarf für The Unknown

Planungsstand 17.12.2026 · [Architektur](agentic_mmorpg_architecture.md) · [AIML und NPC-Datenbank](agentic_mmorpg_aiml_implementation.md#112-npc-geschichte-und-persönliche-questangebote) · [KI-Anbieter und Gratiskontingente](agentic_mmorpg_ai_providers.md)

**Für den ersten Test mit bis zu 100 gleichzeitig aktiven Spielern würde ich 4 vCPU, 8 GiB RAM und 40 GiB SSD als Ausgangspunkt wählen.** Die nächste Entscheidung sollte ein Lasttest liefern. Diese Größe enthält Reserven. Sie garantiert keine Spielerzahl. Der aktuelle Netzwerkserver stellt erst einen Teil der geplanten Spielfunktionen bereit.

**Claude einplanen, aber gezielt aufrufen.** Fakten, Kontostände, Zutritt, Skillgrenzen und die Lösbarkeit eines Rätsels prüft der Spielserver. Für neue Geschichten, Dialoge und Varianten kann er einen freigegebenen Textanbieter aufrufen. Eine ungeklärte Tatsachenfrage geht zurück an die Datenbank. Die Modellrechnung findet beim externen Dienst statt. Für diesen Aufbau ist keine lokale Inferenz-GPU vorgesehen.

## 1. Was der Code heute tatsächlich macht

Geprüfter [Spielstand dd8a755](https://github.com/Pymann/the_unknown/tree/dd8a7557be2865de2837189f880b038d04787806) und [AIML da1a2c8](https://github.com/Pymann/aiml/tree/da1a2c88596b25deb9de69a4579de506672dd8fe). Alle folgenden Lastwerte sind **Rechenbeispiele ohne Benchmark**. KiB, MiB und GiB verwenden 1.024 als Umrechnungsfaktor.

| Befund | Auswirkung auf die Planung |
|---|---|
| [ServerCore](../src/server/server_core.aiml) enthält AiService und PixelLabGateway. [GameServer.distribute](../src/server/game_server.aiml#L94-L111) behandelt über das Netz derzeit `join`, `zone_get` und `fragment_submit`. | Lokale und entfernte Ausführung getrennt testen. Für ein öffentliches MMO fehlen unter anderem die isolierte Auftragszuordnung und weitere RPCs. |
| [GameServer.walk](../src/server/game_server.aiml#L139-L150) schläft nach der Verarbeitung 16 ms pro Schleife. Die übergebene Zeit steigt je Durchlauf um 16 ms. | Die tatsächliche Durchlaufzeit enthält zusätzlich alle Arbeiten. Für Zeitlimits eine monotone Uhr messen. Die 16 ms garantieren keine feste Simulationsrate. |
| [WorldService.restore](../src/server/world_service.aiml#L58-L92) liest die Zonen aus dem Index in eine Map. | Weltgröße beeinflusst Startdauer und Speicher auch bei leerem Server. Später nur den Index und benötigte Zonen laden. |
| [AiService](../src/server/ai/ai_service.aiml#L394-L416) prüft Cache und Verfügbarkeit. [AiLine](../src/server/ai/ai_fetch.aiml#L1-L31) verarbeitet einen asynchronen Abruf je Leitung. [GameApiServer](../src/server/api/game_api_server.aiml#L515-L544) verwaltet einen gemeinsamen Zustand. | Der heutige Pfad bietet keine parallele Warteschlange pro Spieler. Mehrere Leitungen erfordern voneinander getrennte Aufträge, Ergebnisse, Schlüssel und Budgets. |
| [PixelLabGateway](../src/server/pixellab/pixellab_gateway.aiml#L102) verwendet für Bestellung und [Status](../src/server/pixellab/pixellab_gateway.aiml#L178) synchrone HTTP-Aufrufe. | Netzwerkwartezeiten aus dem Spieltakt auslagern. Im Leerlauf darf kein langsamer Abruf die nächste Anmeldung blockieren. |
| [AionBackend](../src/server/store/aion_backend.aiml#L27-L51) öffnet sieben KV-Sammlungen. [Kapitel 10](agentic_mmorpg_aiml_implementation.md#10-datenbanken-und-haltbarkeit) benennt Lücken bei Fakten, Chronik, Gilden und Verbrauchszählung. | Vor Verbrauchsabrechnung und dauerhafter Vergabe Neustart und Fehlerpfade prüfen. Die neuen Datensätze sind noch Planungsbedarf. |

## 2. Drei Lastprofile

`P` bezeichnet gleichzeitig aktive Spieler zur Hauptzeit. Im Tagesmittel sind es in diesem Beispiel 25 % davon, also `H = 6 × P` Spielerstunden pro Tag. `Z` sind alle gespeicherten Zonen, `A` die gleichzeitig simulierten Zonen. Die Anzahl gespeicherter Inhalte ist eine eigenständige Annahme. Eine alte Welt kann auch bei wenigen Spielern groß sein.

| Eingabe | Kleiner Test | Erste gemeinsame Welt | Größere Welt |
|---|---:|---:|---:|
| P gleichzeitig | 10 | 100 | 1.000 |
| H Spielerstunden täglich | 60 | 600 | 6.000 |
| Charaktere, `20 × P` | 200 | 2.000 | 20.000 |
| Z gespeicherte Zonen | 100 | 2.000 | 20.000 |
| A aktive Zonen, `P / 8` aufgerundet | 2 | 13 | 125 |
| NPCs, fünf je Zone | 500 | 10.000 | 100.000 |
| Bereits vorhandene eindeutige Bilddateien | 500 | 5.000 | 50.000 |

| Rechenergebnis | 10 | 100 | 1.000 |
|---|---:|---:|---:|
| CPU-Zeit in ausgelasteten Kernen | 0,22 | 0,66 | 5,17 |
| Rechenbedarf bei 60 % Zielauslastung, aufgerundet | 1 | 2 | 9 |
| RAM inklusive Modellreserven | 1,82 GiB | 2,85 GiB | 12,90 GiB |
| Live-Datenbank nach 30 Tagen | 0,21 GiB | 2,42 GiB | 24,14 GiB |
| Bilddateien nach 30 Tagen | 0,08 GiB | 0,63 GiB | 6,12 GiB |
| Datenvolumen mit Arbeitsreserve auf SSD | 0,50 GiB | 5,46 GiB | 54,41 GiB |
| Eine zusätzliche unkomprimierte Sicherung | 0,29 GiB | 3,04 GiB | 30,26 GiB |
| Spielverkehr ausgehend in der Hauptzeit, ohne Bilder | 0,33 Mbit/s | 3,28 Mbit/s | 32,77 Mbit/s |
| Spiel- und Bildverkehr ausgehend pro Tag | 0,94 GiB | 9,41 GiB | 94,12 GiB |
| Textabrufe am Tag, ohne Vorproduktion | 198 | 1.980 | 19.800 |

Bei 1.000 Spielern ist die Kernzahl nur eine Summe parallelisierbarer Arbeit. Ein einzelner serieller Spieltakt kann diese Leistung nicht ausschöpfen. Zonen, Datenzugriffe und Hintergrundaufgaben separat vermessen, bevor mehrere Prozesse oder Maschinen eingeplant werden.

## 3. CPU, RAM und Netz

**CPU.** Für das künftige Spielmodell unterstellen wir zehn Simulationsschritte je Sekunde, 0,25 ms CPU je Spieler und Schritt, weitere 2 ms je aktiver Zone und Schritt, 5 ms lokalen Aufwand für jede der zwölf Textentscheidungen je Spielerstunde sowie 0,15 Kerne Grundlast. Parallelisierung und aufwendige Rätsel- oder Platzierungssuchen müssen separat vermessen werden.

`Kerne = 0,15 + 10 × (0,25 × P + 2 × A) / 1.000 + 12 × P × 5 / 3.600.000`

Bei 100 Spielern ergeben sich 51 ms Simulationsarbeit je 100-ms-Schritt. Verteilen sich dieselben Spieler auf 100 aktive Zonen, steigt dieser Wert auf 225 ms. Bei dichtem Gedränge können Zielsuche und Nachrichtenverteilung einen anderen Engpass erzeugen. Beide Fälle testen.

**RAM.** Für die Rechnung gelten folgende Ansätze in MiB.

| Posten | Ansatz |
|---|---:|
| Laufzeit, Server, kleine Kataloge und feste Puffer | 512 |
| Sitzungen, Inventar und aktiver Charakterzustand | `2 × P` |
| Wiederhergestellte Zonentexte als konservativer Ansatz | `0,25 × Z` |
| Zusätzliche aktive Simulation und Navigation | `4 × A` |
| Gleichzeitig belegbare Textaufträge bei Spitzenlast gemäß Abschnitt 5 | 8 je Platz |
| Ein begrenzter Bildauftrag samt Arbeitskopien | 64 |
| Indexabschätzung | 256 Bytes je modelliertem Schlüssel |

Die Näherung für die Schlüsselzahl lautet `20P + 6Z + anfängliche Bildanzahl + 150 + 30 × (20H + Textabrufe pro Tag + 10)`. Das zählt je einen Schlüssel pro Charakter, Zone, NPC, Asset, Spielereignis, Textresultat und vorbereiteter Skillvariante. Weitere Beziehungen, Fakten und sekundäre Indizes müssen im Test gemessen werden. Eine Million zusätzliche Schlüssel zu je 256 Bytes benötigen rund 244 MiB. Auf die Summe kommen 30 % Reserve und 1 GiB für System und weitere Dienste. Das ergibt bei 100 Spielern `1.459 MiB × 1,30 / 1.024 + 1 = 2,85 GiB`. Die vorgeschlagenen 8 GiB lassen Platz für Dateicache, weitere Indizes, Lastspitzen und Messungen.

[AIML KV](https://github.com/Pymann/aiml/blob/da1a2c88596b25deb9de69a4579de506672dd8fe/spec/31_db_integration.md#L537-L563) bildet persistente Daten über `mmap` ab. Virtueller Adressraum, residente Seiten und tatsächliche Plattenbelegung getrennt messen. Prüfen, ob Zonentexte als weitere Kopie anfallen. Die GPU-Texturen der Spieler gehören zum Client. Serverrelevant sind Bilddateien, ihre Metadaten und zeitweise Dekodierpuffer.

**Netz.** Rechenannahme je Spieler sind 4 KiB/s ausgehend nach Verteilung an Empfänger, 1 KiB/s eingehend und 2 MiB neue Bilddaten je Spielerstunde. Bei 100 Spielern sind das zusätzlich 0,82 Mbit/s eingehend zur Hauptzeit. Ausgehend ergeben sich pro Tag `H × (4 × 3.600 / 1.024 + 2) / 1.024` GiB. Ein gleichzeitiger Abruf von 2 MiB je Spieler in zehn Sekunden erfordert bei 100 Spielern weitere 167,8 Mbit/s. HTTP- und Transportaufwand, externe APIs und Sicherungen separat erfassen. Identische Blobs anhand ihres Hashes wiederverwenden.

## 4. Dauerhafte Daten und Schreiblast

| Bestandteil | Rechenannahme |
|---|---|
| Ausgangsbestand | 512 KiB je Charakter, 256 KiB je Zone, 16 KiB je NPC inklusive Profil und Kurzfassung. Bilder separat. |
| Spielverlauf | 20 bleibende Ereignisse je Spielerstunde zu je 1 KiB, einschließlich Fakten- und Beziehungsänderungen im Mittel. |
| Neue Textdaten | 8 KiB je externem Textabruf als konservativer Ansatz für gespeicherte Ergebnisse und Metadaten. |
| Vorrat | Im Beispiel täglich zehn lokal vorbereitete Skillentwürfe zu je 8 KiB und fünf gespeicherte Bilddateien zu je 128 KiB. Das ist eine Speicherannahme und keine Zusage über Gratisgenerierungen. |
| SSD und Sicherung | Zweifacher Live-Datenbankbestand als erster Ansatz für Arbeitsdateien und Journal plus ein Bildbestand. Für eine separate Sicherung ein weiterer einfacher Live-Bestand inklusive Bilder. Betriebssystem, Logs, weitere Sicherungen und neue Welten zusätzlich. |

Bei 100 Spielern starten die strukturierten Daten bei 1.656,25 MiB. Pro Tag kommen `[600 × 20 + 1.980 × 8 + 10 × 8] / 1.024 = 27,27 MiB` hinzu. Nach 30 Tagen liegen rund 2,42 GiB strukturierte Daten und 0,63 GiB Bilder vor. Zehnmal mehr neue Assets oder große Animationen erhöhen den Bildanteil direkt. Werden PNGs wie bisher als Base64 in JSON gehalten, steigt ihre kodierte Länge um ungefähr ein Drittel. Der Tabellenwert setzt eine einfache Binärablage voraus.

**Schreibvolumen kann den Nettozuwachs deutlich übersteigen.** Würde pro aktiver Spielminute ein kompletter 512-KiB-Spielstand ersetzt, wären das bei 600 Spielerstunden täglich 17,58 GiB logische Schreibdaten. Dieser Wert ist ein Belastungsfall. Das [AIML-Journal](https://github.com/Pymann/aiml/blob/da1a2c88596b25deb9de69a4579de506672dd8fe/spec/31_db_integration.md#L864-L886) kann alte Versionen bis zur Verdichtung enthalten. Große Vollspeicherungen, temporäre Dateien, Verdichtungsdauer und tatsächlich belegte Blöcke messen. Kritische Entscheidungen sofort haltbar machen und wiederherstellbare Sichten gebündelt aktualisieren.

## 5. Wann der Server Claude oder einen anderen Textdienst braucht

| Situation | Entscheidung | Zusätzlicher externer Aufruf |
|---|---|---:|
| NPC verstorben, Zugangsrecht, vorhandene Ausrüstung, Trefferprüfung, Quest schon vergeben | Verbindliche Daten und Regeln prüfen | 0 |
| Zwei Einträge widersprechen sich oder ein Pflichtfakt fehlt | Gültigkeit und Quelle nachladen. Bei offenem Konflikt Angebot vertagen. | 0 |
| Bekannter Dialog oder gültiger Vorschlag im Cache | Rechte und Versionen erneut prüfen | 0 |
| Die Schichtleiterin soll auf eine bestätigte Rettung reagieren | Ein gemeinsamer Auftrag mit erlaubten Fakten, Motivation und relevanten Spielerwerten | 1 |
| Der konkrete Entwurf ist erzählerisch mehrdeutig | Falls die Regeln keine eindeutige Lösung liefern, höchstens eine gezielte Überarbeitung im genehmigten Budget. Nur der fragliche Ausschnitt geht erneut an das Modell. | 0 oder 1 |

**Lastannahme.** Von zwölf möglichen Textaufgaben je Spielerstunde lösen Regeln, Vorlagen und Wiederverwendung 75 % lokal. Drei gehen an einen Anbieter. Bei 10 % dieser drei Aufgaben wird ein zweiter Abruf erforderlich. Das ergibt `12 × 0,25 × 1,10 = 3,3` Abrufe je Spielerstunde. Die Zusatzquote ist ein Szenario, keine Vorgabe für einen selbstständig laufenden KI-Agenten. Transportwiederholungen, kostenpflichtige Bildaufträge und extern vorbereitete Skillvarianten sind separat zu zählen.

| Bedarf | 10 | 100 | 1.000 |
|---|---:|---:|---:|
| Primäre Textabrufe pro Tag | 180 | 1.800 | 18.000 |
| Zusätzliche Klärungen pro Tag | 18 | 180 | 1.800 |
| Eingabetokens bei 2.000 je Abruf | 396.000 | 3.960.000 | 39.600.000 |
| Ausgabetokens bei 400 je Abruf | 79.200 | 792.000 | 7.920.000 |
| Abrufe pro Stunde bei gleichzeitig aktiven P Spielern | 33 | 330 | 3.300 |
| Mittlere laufende Anfragen bei 6 s pro Abruf | 0,055 | 0,55 | 5,50 |
| Benötigte Plätze bei 60 % Zielauslastung | 1 | 1 | 10 |
| Bei dreifacher kurzfristiger Ankunftsrate | 1 | 3 | 28 |

Berechnung der Plätze durch Aufrunden von `Anfragen pro Stunde × Sekunden je Anfrage / 3.600 / 0,60`. Ein Platz ist ein gleichzeitig laufender externer Auftrag. Dafür ist kein eigener CPU-Kern erforderlich. Bei 100 Spielern und 20 s Antwortzeit ergeben sich bereits vier Plätze unter normaler Hauptlast. Eine einzelne Leitung schafft dann theoretisch nur 180 Abrufe pro Stunde bei 330 eingehenden. Ein Cache mit nur 50 % lokaler Erledigung verdoppelt bei gleicher Zusatzquote den Bedarf auf 3.960 Abrufe pro Tag.

Die [Weltbibel](../data/world/world_bible.yaml#L140-L157) konfiguriert 45 Sekunden Zeitgrenze, zwei Wiederholungen und je Auftragsart unterschiedliche Ausgabelimits. `memory_chars` begrenzt nur den Gedächtnistext in Zeichen. Die 2.000 Eingabetokens im Beispiel umfassen Regeln, Schema, Szene und Abfrage. Für Messwerte den [TokenLedger](../src/server/ai/token_ledger.aiml) je Anbieter und Modell erweitern. Tageskosten je Tarif aus uncached Eingabe, Cache-Schreiben, Cache-Lesen und Ausgabe in Millionen Tokens mal jeweiligem Preis berechnen. Abgelehnte und wiederholte Aufrufe mit gemeldeter Nutzung einbeziehen.

**Kostenfolge.** Die Beispielwelt mit 100 Spielern braucht rechnerisch 1.980 Abrufe pro Tag. Ein einzelnes kostenloses Kontingent für 50 oder 450 kurze Anfragen reicht dafür nicht. Die [Anbietertabelle](agentic_mmorpg_ai_providers.md#1-was-kostenlos-nutzbar-ist) trennt Freimengen von bezahlten Abo-Gutschriften. Ein persönlicher Auftrag bleibt beim Spieler. Ungeklärte Kosten führen zu einer Pause oder einer lokalen Vorlage.

## 6. Vorrat an Skills und Assets

**Optionaler Betrieb bei null Spielern.** Der Betreiber kann den Server gezielt Vorräte auffüllen lassen. Er erzeugt Entwürfe für spätere Abenteuer. Die Welt altert dabei nicht. NPCs sterben nicht durch den Leerlauf, Quests werden nicht verbraucht und kein Charakter erhält Training oder einen Skill.

```mermaid
flowchart TD
    T["Leerlauf prüfen"] --> I{"Aktiviert und niemand online?"}
    I -->|Nein| S["Vorratsarbeit pausieren"]
    I -->|Ja| Q["Fehlende Skillvarianten und Asset-Verbindungen priorisieren"]
    Q --> D{"Bedarf unter Sollbestand und noch frei?"}
    D -->|Nein| S
    D -->|Ja| R{"Lokal erzeugbar oder vorhandene Teile kombinierbar?"}
    R -->|Ja| V["Regeln, Duplikate und Nutzbarkeit prüfen"]
    R -->|Nein| B{"Separates Gratisbudget und Zugang bestätigt?"}
    B -->|Nein| S
    B -->|Ja| L["Auftrag und Einheiten reservieren"]
    L --> J["Textentwurf oder PixelLab-Auftrag ausführen"]
    J --> K["Ausgang und Verbrauch abgleichen"]
    K -->|unklar| S
    K -->|Ergebnis vorhanden| V
    V -->|zulässig| P[("Versionierter Vorrat")]
    V -->|fehlerhaft| X["Ablegen und Ursache prüfen"]
    P --> T
```

| Vorrat | Sinnvolle Vorarbeiten | Erst bei Nutzung entscheiden |
|---|---|---|
| Skills | Lücken in den sechs Schulen nach Rolle und Mechanik ermitteln. Aus vorhandenen Effektbausteinen Varianten bauen. Bei Bedarf KI für Beschreibung und neue Kombinationen nutzen. Materie, Trefferpools, Stärke und Ketten vorab prüfen. | Passung zu Attributen, Fokus, Lehrer und Nutzung, Lernquelle, 25er-Grenze und Ultimate-Auswahl. Eine vorbereitete Variante kann weiterhin individuell angepasst werden. |
| Assets | Fehlende Zaunecken mit passenden Anschlüssen, Kronenmasken, Monsteransichten oder Feuerball-VFX zuerst aus dem Katalog decken. PixelLab nur für echte Lücken einsetzen. Der Asset Curator ergänzt Herkunft, Stil, Maße, Anker, Z-Regeln, Überdeckung, Anschlussreferenzen und Prüfergebnis. | Begehbarkeit, Sichtbarkeit der Hinweise, Volk und Stil der konkreten Region, tatsächliche Trefferfläche und gültige Asset-Version prüfen. |

**Betriebsregeln als Vorschlag**

1. Standardmäßig externe Leerlaufaufträge deaktivieren. Nur ein gesondert für diesen Zweck freigegebenes Betreiberkontingent verwenden. Der Abruf setzt eine zulässige, flüchtige Autorisierung voraus, etwa in einem separaten Dienst. Die heutige Schlüsselregel erlaubt keine Hinterlegung früherer Spielerschlüssel. Ohne Betreiberzugang kann der Server lokal kombinieren, prüfen und indizieren.
2. Eigenes Limit für Text und Bilder setzen. Pro Dienst mit einem gleichzeitigen Hintergrundauftrag beginnen. Bei fünf bestätigten freien Bildeinheiten und einer zurückgehaltenen Einheit bleiben vier. Verbraucht eine Operation zwei Einheiten, können zwei Aufträge starten. Pro Auftrag Restbestand erneut prüfen. Eine Geldbelastung muss ausgeschlossen sein.
   - PixelLab: Ein REST-402 bei einem Rest unter einer vollen Generation kann trotz verfügbarer täglicher MCP-Generierungen auftreten. Für PixFlux den erprobten MCP-Transport bei bestätigtem Gratisbudget bevorzugen. Den Tagesbonus unabhängig vom REST-Saldo prüfen, bestätigte Kosten in Generierungseinheiten verbuchen und bei unklarem Auftragsstatus pausieren. Siehe [Praxistest und Adapterregeln](agentic_mmorpg_ai_providers.md#41-praxistest-rest-402-trotz-verfügbarer-mcp-generierung).
3. Bedarf nach fehlenden Anschlüssen, tatsächlicher Nachfrage und vorhandener Abdeckung sortieren. Einen Eintrag vorab über Typ, Regelversion und gewünschte Eigenschaften reservieren. Bestandsziel, Plattenreserve, CPU-Last, Anbieterlimit und maximale Versuche begrenzen. Keine privaten Gesprächsinhalte oder Spielerschlüssel als Material verwenden.
4. Bei Anmeldung keine neue Hintergrundarbeit starten. Bereits verschickte Aufträge zu Ende verfolgen und genau einmal verbuchen. Nach einem Neustart zuerst die bekannte externe Auftrags-ID prüfen. Bei unklarem Status weder erneut bestellen noch Guthaben vorschnell freigeben.
5. Nur geprüfte Vorlagen mit Versionsstand speichern. Beim späteren Einsatz erneut gegen aktuelle Regeln validieren. Die eigentliche Veröffentlichung und persönliche Vergabe laufen über den normalen Serverpfad. Verbrauchte Gratisanfragen und nutzbare Ergebnisse getrennt messen.

## 7. Messplan vor einer Hostingentscheidung

| Versuch | Messgrößen und Entscheidung |
|---|---|
| Kaltstart mit 100, 2.000 und 20.000 Zonen | Dauer bis zur ersten Verbindung, residente Speicherseiten, Heap, Indexgröße. Bei starkem Wachstum mit allen Zonen das bedarfsgesteuerte Laden zuerst umsetzen. |
| 10, 100 und 1.000 simulierte Verbindungen | Zuerst nur vorhandene RPCs, später vollständige Spielaktionen. Gleichmäßig verteilt, alle in einer Zone und je Spieler eine Zone testen. CPU je Kern, Taktzeit, Netzwerk und Wartezeiten am 50., 95. und 99. Perzentil protokollieren. |
| Langsame KI und Providerfehler | Mit festen Testantworten 6, 20 und 45 s, Rate-Limit, Timeout und Verbindungsabbruch nachstellen. Warteschlangenalter, maximale Parallelität, Fehlzuordnungen und doppelte Kosten erfassen. Der Spieltakt darf nicht auf externe Antworten warten. |
| 24 Stunden Schreiblast und Neustart | Tatsächlich belegte Bytes, Journal, Indexwachstum, Sicherung und Wiederanlauf messen. Nach Abbruch keine doppelte Quest, Belohnung oder Bestellung. |
| Leerlauf und Rückkehr | Null Nutzer, zwei Einheiten Restbudget, fehlender Schlüssel, volles Lager und Anmeldung während eines Bildauftrags. Erwartet werden null Geldkosten, keine Änderung der Spielgeschichte und Vorrang für die erste Spieleraktion. |

Zuerst ohne echte Anbieterzugriffe messen. Der [Rauchtest mit `TU_TICKS`](../src/server/server_main.aiml) nutzt den Speicherbetrieb. Für belastbare Schreib- und Wiederanlaufwerte ist ein getrennter Test mit persistenter Datenbank nötig. Erst danach mit ausdrücklich freigegebenem Budget echte Latenzen, Quoten und Kosten messen.
