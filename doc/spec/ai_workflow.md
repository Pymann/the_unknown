# KI-Workflow: sparsam, mit Gedaechtnis (Stand 15.12.2026)

Wie das Spiel Claude fuer seine Inhalte (NPC-Profile, Quests, Dialogzuege,
Zonenplaene, Skills) einsetzt: welche Schritte ein Auftrag durchlaeuft, was
Claude davon sieht, wie das bisherige Spielgeschehen hineinkommt und wie wir
dabei moeglichst wenige Tokens verbrauchen.

Kurzfassung der Entscheidungen:

1. **Workflow statt freiem Agenten.**  Jeder Auftrag ist eine feste Kette im
   Code (Plan, Erinnern, Zusammensetzen, Erzeugen, Pruefen, Festhalten,
   Abrechnen).  Claude ruft keine Werkzeuge in einer Schleife auf.  Ein
   einzelnes Nachschlage-Werkzeug ist fuer spaeter vorgesehen (Stufe 3), mit
   hartem Limit.
2. **Keine Vektordatenbank, keine Embeddings (vorerst).**  Das Gedaechtnis
   ist strukturiert: Fakten (`WorldFact`), eine Chronik je Charakter
   (`ChronicleEntry`) und Zaehler (`ChronicleTally`).  Abgerufen wird
   deterministisch ueber Schluessel (NPC, Zone, Quest, Item), Gewicht und
   Aktualitaet, mit festem Zeichenbudget je Art.  Wann sich das aendert:
   Abschnitt 6.
3. **Prompt-Caching, das wirklich greift.**  Ein stabiler Kanon (Regeln und
   Kataloge der Weltbibel) von mindestens 512 Tokens steht vorn und wird
   gecacht; bei Dialogen auch die Szene samt Gedaechtnis.  Was sich je Zug
   aendert (Gespraechsverlauf, Aufgabe, Spielereingabe), steht dahinter.
4. **Messen statt schaetzen.**  Jede Antwort bucht ihre Tokens (Eingabe,
   Cache-Schreiben, Cache-Lesen, Ausgabe) je Art in `ai_usage`.

## 1. Was Nikolai mit "Claude Code API" meinen koennte, und was passt

| Weg | Was es ist | Passt fuer das Spiel? |
| --- | --- | --- |
| Claude Messages API (`POST /v1/messages`) | eine Anfrage, eine Antwort; strukturierte Ausgabe, Caching | **ja, das nutzen wir**: kleinste Tokenmenge je Inhalt, ein Abruf je Auftrag, Schluessel des Spielers je Anfrage |
| Tool-Use-Schleife auf der Messages API | Claude ruft unsere Werkzeuge, wir antworten, Schleife | nur gezielt (Stufe 3): jede Runde schickt den ganzen Prompt erneut, Latenz waechst |
| Claude Agent SDK (Claude Code als Bibliothek) | Agent mit Dateien, Bash, Websuche | nein: fuer Code- und Datei-Arbeit gebaut, laeuft in Node/Python, nicht im AIML-Server und nicht im WASM-Client; viele Runden, viele Tokens |
| Managed Agents | Anthropic betreibt Schleife und Sandbox | nein: Laufzeit wird zusaetzlich abgerechnet, Sitzungen haengen an einem Konto, nicht am Schluessel des Spielers |
| Message Batches | asynchron, halber Preis | spaeter fuer Arbeit ohne Spieler vor dem Bildschirm (Abschnitt 8), nicht fuer Dialoge |

Ein Spielinhalt ist ein kleines, pruefbares Datenstueck.  Der Code weiss
vorher, was er braucht und wie er es prueft; ein Agent, der selbst plant,
wuerde nur Tokens fuer Entscheidungen ausgeben, die der Code billiger trifft.
"Agentisch" ist bei uns daher die Kette als Ganzes: der Server plant,
erinnert sich, laesst erzeugen, prueft, repariert und lernt aus dem Ergebnis.

## 2. Die Kette eines Auftrags

```
Client                     Server (AiService)
------                     ------------------------------------------------------------
Szene beschreiben  ──job──▶ 1 Plan        Art, Modell, Budget aus ai.kinds (Weltbibel)
Fokus (npc, quest)          2 Erinnern    MemoryRecall: Fakten + Chronik + Zaehler, budgetiert
Verlauf (Dialog)            3 Cache?      ai_cache[art_key_digest] gueltig? -> fertig, 0 Tokens
                            4 Vorlage?    kein Schluessel / KI aus -> Vorlage, 0 Tokens
                            5 Zusammensetzen  Kanon | Szene+Gedaechtnis | Verlauf, Aufgabe, Eingabe
                            6 Erzeugen    ein Abruf, strukturierte Ausgabe (Schema der Art)
                            7 Pruefen     Validator der Art; Fehler -> eine Reparaturrunde
                            8 Festhalten  gueltig -> ai_cache; Ereignisse -> Chronik
                            9 Abrechnen   TokenLedger: Usage je Art -> ai_usage
```

Schritte 3 und 4 kosten nichts.  Schritt 7 ist hoechstens eine weitere Runde
(sie liest den Kanon aus dem Cache).  Danach gilt die Vorlage.

Die Chronik fuellt sich ausserhalb der KI-Auftraege: der Client meldet
Ereignisse mit `chronicle_note` (Quest erledigt, Gespraech beendet, Zone
entdeckt, Gegner besiegt ...), der Server prueft sie mit den
`ChronicleRules` und haengt sie an.  So kostet das Erinnern selbst keine
Tokens: niemand laesst Claude Zusammenfassungen schreiben.

## 3. Prompt-Schichten

Reihenfolge = Stabilitaet.  Caching ist ein Praefix-Vergleich: ein Byte
Unterschied macht alles dahinter ungueltig.

| Schicht | Inhalt | Ort im Request | Cache |
| --- | --- | --- | --- |
| K Kanon | Regeln (`data/world/ai_rules.txt`) + Kataloge der Weltbibel (Gegner, Sammelgut, Dinge, Items, Attribute, Faktarten) | `system[0]` | immer (`cache_control`), gleich fuer alle Arten eines Modells |
| S Szene + Gedaechtnis | was der Client beschreibt (NPC, Ort, Quests, Raum) + was der Server erinnert | `system[1]` | nur bei Arten mit mehreren Zuegen (`dialog_turn`): Zug 2..n lesen es |
| V Verlauf | bisheriger Dialog | `messages[0].content` | nein (waechst je Zug, klein) |
| A Aufgabe | was zu tun ist | `messages[0].content` | nein |
| E Eingabe | was der Spieler sagt, maskiert in `<player_input>` | `messages[0].content` | nein |

Das Schema der strukturierten Ausgabe (`output_config.format`) ist je Art fest.

**Befund vorher:** Der stabile Teil war nur `ai_rules.txt` (1,2 kB, rund 300
Tokens).  Opus 5.5 und Haiku 5.5 cachen erst ab 512 Tokens Praefix; darunter
wird `cache_control` stillschweigend ignoriert.  Es wurde also nie etwas
gecacht.  Ausserdem stand der Gespraechsverlauf im System-Teil und alle
weltweiten Fakten ungefiltert im Kontext, der damit mit dem Spiel wuchs.

**Jetzt:** Der Kanon enthaelt zusaetzlich die Kataloge (die bisher bei
`quest_generate` jedes Mal in der Aufgabe standen) und liegt deutlich ueber
512 Tokens (Test: mindestens 2400 Zeichen).  Er wird deterministisch gebaut
(feste Reihenfolge, kein Datum, keine Ids), sonst trifft der Cache nicht.

Grobe Rechnung fuer einen Dialog mit 6 Zuegen auf Haiku 5.5 (Schaetzung,
das Token-Buch misst es):

| | vorher | jetzt |
| --- | --- | --- |
| Kanon | 6 x 300 voll | 1 x ~900 Schreiben (1,25x) + 5 x ~900 Lesen (0,1x) |
| Szene + Fakten | 6 x (400 + alle Fakten) voll, waechst mit der Welt | 1 x ~700 Schreiben + 5 x ~700 Lesen, Fakten budgetiert |
| Verlauf | im System-Teil, voll | hinten, voll, aber nur er |

Bei Opus-Arten (Quest, Profil, Zone, Skill) gibt es meist einen Abruf je
Auftrag.  Dort zaehlt, dass der Kanon ueber Auftraege hinweg (5 Minuten)
geteilt wird und das Gedaechtnis budgetiert ist.

## 4. Gedaechtnis

### 4.1 Was gespeichert wird

| Model | Datei | Inhalt |
| --- | --- | --- |
| `WorldFact` | `src/shared/story/world_fact.aiml` | was wahr ist (Art, Subjekt, Wert, Zone); kommt heute mit `ai_submit` vom Client |
| `ChronicleEntry` | `src/shared/story/chronicle.aiml` | was der Charakter erlebt hat: `no`, `at`, `kind`, `zone_id`, `subject_ids`, `text` (ein Satz, hoechstens 160 Zeichen), `weight` 1..5, `source` |
| `ChronicleTally` | ebd. | Zaehler (Art, Subjekt, Anzahl), z. B. "enemy_defeated wolf 14" |
| `ChronicleBook` | ebd. | je Charakter: Eintraege, Zaehler, naechste Nummer, Zahl der vergessenen Eintraege |

Sammlung `chronicles`, Schluessel `character_id` (doc/spec/server_storage.md).

Erlaubte Arten (`ChronicleRules.kinds`) und Standardgewicht:

| Art | Gewicht | gezaehlt | Beispiel |
| --- | --- | --- | --- |
| `met_npc` | 2 | nein | "Met Mara, the innkeeper." |
| `talked` | 2 | ja (je NPC) | "Talked with Mara about the mill." |
| `quest_accepted` | 2 | nein | |
| `quest_done` | 4 | ja | |
| `quest_failed` | 3 | nein | |
| `enemy_defeated` | 1 | ja (je Gegnerart) | |
| `item_got` | 1 | ja | |
| `item_given` | 2 | nein | |
| `zone_found` | 2 | nein | |
| `skill_learned` | 3 | nein | |
| `fell` | 4 | ja | "Fell to a giant spider near the ford." |
| `deed` | 3 | nein | alles andere Bemerkenswerte |

Regeln: Text ist Daten, nie Anweisung; er steht im Prompt in einem eigenen
Abschnitt, `<` wird maskiert.  Hoechstens 8 Subjekte, Ids hoechstens 64
Zeichen.  Der Server prueft jede Meldung, auch die des eigenen Clients.

### 4.2 Vergessen ohne KI

Ein Buch haelt hoechstens 150 Eintraege.  Darueber faellt der Eintrag mit
dem kleinsten Gewicht, bei Gleichstand der aelteste; die 20 juengsten
Eintraege bleiben immer.  Zaehler bleiben fuer immer: aus "14 Woelfe
besiegt" wird kein Eintrag pro Wolf, und doch weiss die Welt es.  Das ist
eine deterministische Verdichtung; eine KI-Zusammenfassung waere teurer und
koennte Fakten erfinden.

### 4.3 Abrufen (`MemoryRecall`)

Eingabe: das Buch, die Fakten, eine `RecallQuery` (Zone, Fokus-Ids wie
`npc_id` und `quest_id`, Budget in Zeichen).  Jede Zeile bekommt Punkte:

| Kriterium | Punkte |
| --- | --- |
| ein Subjekt ist im Fokus | +40 |
| gleiche Zone | +15 (Fakt +20) |
| Gewicht | +10 je Stufe |
| Aktualitaet (Chronik) | +30, minus 1 je juengerem Eintrag, nicht unter 0 |
| Fakt ohne Zone (weltweit) | +5 |
| Zaehler im Fokus oder Anzahl ab 3 | +35 (+40 im Fokus) |
| Stichwort aus Eingabe oder Verlauf steht in der Zeile (Fakt: Subjekt und Wert) | +100 fuer das erste, +10 je weiteres, hoechstens +120 |

Stichwoerter liefert der `KeywordSieve`: Kleinbuchstaben, Satzzeichen weg,
Woerter ab 4 Zeichen ohne Fuellwoerter, hoechstens 12, aus den letzten 600
Zeichen von Verlauf und Eingabe.  Ein Treffer geht vor Fokus und
Aktualitaet: "what about the old tower?" holt den Fakt zum Turm auch aus
einer fremden Zone und den alten Eintrag "Climbed the burnt tower".
Wiederholte Eintraege (gleiche Art, gleicher Text) kommen nur einmal; das
Zaehlen uebernimmt der Zaehler.

Die besten Zeilen kommen hinein, bis das Budget erreicht ist.  Ausgegeben
wird nach festen Regeln (Fakten nach Art und Subjekt, Chronik nach Nummer,
Zaehler nach Art und Subjekt), damit gleiche Lage = gleiche Bytes = Cache-Treffer.

Budgets je Art stehen in `ai.kinds` der Weltbibel (Spalte 6), dazu, ob die
Szene gecacht wird (Spalte 7).

### 4.4 Cache-Schluessel mit Gedaechtnis

`ai_cache` speichert gueltige Antworten.  Bisher hiess der Eintrag
`<art>_<key>`: derselbe Dialogzug fuer jeden Spieler, egal was er erlebt hat.
Jetzt haengt, sobald ein Gedaechtnis da ist, dessen Pruefsumme an
(`<art>_<key>_<crc32>`).  Gleiche Lage teilt die Antwort weiter (null
Tokens), eine andere Geschichte bekommt eine eigene.

## 5. Token-Buch (`TokenLedger`)

Je Art: Abrufe, Eingabe voll, Cache geschrieben, Cache gelesen, Ausgabe;
gespeichert in `ai_usage` (Schluessel = Art) und je Abruf als Logzeile
(`[ai] dialog_turn in 120 write 0 read 1650 out 210`).  Kein Schluessel,
keine Spielereingabe im Log.  Daran laesst sich jede Aenderung am Prompt
pruefen: steht `read` bei wiederholten Auftraegen auf 0, bricht etwas den
Praefix.

## 6. Warum keine Vektordatenbank, und wann doch

Gegen Embeddings jetzt:

- **Die Daten sind schon strukturiert.**  Jeder Eintrag nennt seine
  Subjekte (NPC, Zone, Quest, Item).  Die Frage "was weiss Mara ueber den
  Spieler" ist ein Schluessel-Treffer, keine Aehnlichkeitssuche.  Ein
  Schluessel-Treffer ist genau; ein Vektor-Treffer ist ungefaehr und kann
  das Wichtige verfehlen.
- **Die Mengen sind klein.**  150 Eintraege und einige hundert Fakten je
  Charakter durchsucht der Server in Mikrosekunden.
- **Ein weiterer Anbieter, ein weiterer Schluessel.**  Anthropic bietet
  keine Embeddings an; man braeuchte z. B. Voyage, also einen zweiten
  Schluessel des Spielers und eine weitere Leitung.  Jeder Eintrag kostet
  dann beim Schreiben, nicht nur beim Lesen.
- **Determinismus.**  Gleiche Lage muss gleiche Bytes liefern, sonst trifft
  der Prompt-Cache nicht.  Eine Rangfolge nach Fliesskomma-Aehnlichkeit ist
  dafuer empfindlicher.
- **WASM und AionDB.**  Der Server laeuft auch im Client (ServerLink);
  dort gibt es kein Vektor-Backend.

Wann es sich lohnt (dann als weiterer Punkte-Beitrag in `MemoryRecall`,
nicht als Ersatz):

- eine geteilte Weltchronik (Ideen-Dokument W07/W08) mit vielen tausend
  Eintraegen ueber alle Spieler;
- freie Texteingaben, die sich auf Vergangenes in anderen Worten beziehen
  ("der Kerl mit dem Hut"), und das Token-Buch zeigt, dass Antworten daran
  scheitern;
- ein Embedding-Anbieter, den der Server mit eigenem Schluessel nutzen darf.

Bis dahin deckt die Stichwort-Ueberlappung (Stufe 2, `KeywordSieve`) den
Grossteil solcher Faelle billiger ab.  Sie findet "Muehle" nicht ueber
"Mahlwerk"; genau solche Luecken waeren das Signal fuer Embeddings.

## 7. Schnittstellen

| Wo | Was |
| --- | --- |
| `AiSubmitReq.character_id` (neu, am Ende) | wessen Chronik erinnert wird; leer = ohne Gedaechtnis |
| `AiSubmitReq.facts` | Faktenstand; leer bei bekannter `character_id` = der Server nimmt den gespeicherten (`character_facts`) |
| `QuestCheckReq.character_id` (neu, am Ende) | wie bei `ai_submit`: leere `facts` = Stand des Servers |
| GameApi `facts_load` | `CharacterRef` -> `FactList` |
| `AiStatusResp.facts_stored` (neu, am Ende) | der Server hat den geschickten Stand gespeichert; der Client schickt ihn erst wieder, wenn sich seine Pruefsumme aendert |
| `AiJob.focus` (neu, am Ende) | Fokus-Ids (npc_id, quest_id ...) fuer `MemoryRecall` |
| `AiJob.history` (neu, am Ende) | Gespraechsverlauf, landet hinter der Szene |
| `AiKind.memory_chars`, `AiKind.scene_cache` (neu, am Ende) | Budget und Szenen-Cache je Art |
| GameApi `chronicle_note` | `ChronicleNoteReq {character_id, entry}` -> `CheckResp {error}` |
| GameApi `chronicle_load` | `CharacterRef` -> `ChronicleResp {book}` (fuer eine spaetere Chronik-Ansicht) |
| `character_erase` | loescht auch die Chronik |

## 8. Stufen

| Stufe | Inhalt | Stand |
| --- | --- | --- |
| 1 | Kanon ueber 512 Tokens, Szenen-Cache fuer Dialoge, Verlauf nach hinten, Chronik + Zaehler, `MemoryRecall` mit Budget, Cache-Schluessel mit Pruefsumme, Token-Buch, Client meldet Quest-Abschluss, Gespraechsende, neue Zonen | **diese Umsetzung** |
| 2 | Stichwort-Ueberlappung von Eingabe und Verlauf mit Chronik und Fakten (`KeywordSieve`); Fakten des Charakters auf dem Server (`character_facts`, geprueft mit `fact_list_check`), der Client schickt sie nur noch bei Aenderung | **umgesetzt** |
| 2b | Fakten auf dem Server fortschreiben: `quest_check` mit `character_id` nutzt den Server-Stand und uebernimmt bei Erfolg die neuen Claims der Quest; abgeholte Dialogzuege und NPC-Profile (`ai_poll` take) bringen ihre neuen Claims in `character_facts`; `facts_load` liefert den Stand. Der Client uebernimmt Claims weiter selbst (Vorlagen, offline) und gleicht sich ueber die Pruefsumme an | **umgesetzt** |
| 2c | Fakten liegen nur noch auf dem Server: der Client liest sie mit `facts_load` beim Laden und schreibt sie mit `facts_save` (geprueft mit `fact_list_check`) zusammen mit dem SaveState; `SaveState.facts` bleibt als Feld, ist aber immer leer. Ein alter Stand mit Fakten zieht bei `character_load` oder `character_save` nach `character_facts` um | **umgesetzt** (Nikolai, 16.12.2026) |
| 3 | Nachschlage-Werkzeug `recall_more(subject_id)` fuer Opus-Arten: Claude darf einmal je Auftrag mehr Gedaechtnis anfordern (tool_choice auto, hoechstens 1 Runde) | wenn das Token-Buch zeigt, dass Budgets zu knapp sind |
| 4 | Weltchronik und Legenden (Ideen-Dokument W07/W08) als Batch-Auftrag mit halbem Preis, sobald der Server einen eigenen Schluessel hat | spaeter |

Weitere Stellschrauben, die erst gemessen werden sollten:

- Haiku 5.5 erlaubt `thinking: disabled` (bei effort bis high).  Denken
  zaehlt als Ausgabe; fuer `dialog_turn` koennte das Ausgabetokens sparen.
  Erst mit dem Token-Buch vergleichen, ob die Zuege gleich gut bleiben.
- Modelle (Nikolai, 16.12.2026): `quest_generate` und `zone_plan` laufen
  auf Sonnet 5.5 (halber Preis von Opus, Fallback "default"),
  `npc_profile` und `skill_generate` bleiben auf Opus 5.5, `dialog_turn` auf
  Haiku 5.5.  Ob die Quests gut bleiben, zeigt das Spiel; die Kosten zeigt
  `ai_usage`.
- Der Kanon ist je Modell ein eigener Cache-Eintrag (jetzt drei: Opus,
  Sonnet, Haiku).  Weniger verschiedene Modelle = mehr Treffer.
