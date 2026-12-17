# Spielmodi, Skill-Evolution und Herstellung

Ergänzung zur [Architektur](agentic_mmorpg_architecture.md), zum [AIML-Entwurf](agentic_mmorpg_aiml_implementation.md) und zu den [KI-Anbietern](agentic_mmorpg_ai_providers.md). Stand 17.12.2026. Beschreibt Spielregeln und Schnittstellen, keine neue ausführbare AIML-Syntax. Vorschläge und offene Entscheidungen sind ausdrücklich markiert.

## 1. Spielen mit und ohne API-Key

| Verfügbare Dienste | Spielmöglichkeiten |
| --- | --- |
| Kein autorisierter externer Dienst | Vorhandene Welt, vorbereitete Inhalte, Kampf, Handwerk, Bewegung, lokale Standardquests und vorhandene Skills |
| Nur Textanbieter (z. B. Claude, Gemini, OpenAI) | Zusätzlich individuelle Storyepisoden, NPC-Dialoge, Rätsel und Skill-Entwürfe auf Basis des vorhandenen Asset-Katalogs |
| Textanbieter und autorisierter Bildanbieter | Zusätzlich fehlende Grafiken und Animationen nach Bedarf und Budget |
| Autorisierter Serverdienst | Vorbereiten gemeinsamer Inhalte innerhalb des freigegebenen Kontingents, unabhängig von persönlichen Spielersitzungen |

Auch ein reiner Text-API-Key reicht zum Start einer individuellen Geschichte. Das Spiel darf keine PixelLab-Anmeldung voraussetzen. Der Textagent erhält eine gefilterte Auswahl vorhandener, semantisch und räumlich zulässiger Assets. Falls ein Entwurf neue Grafiken verlangen würde, wird er vor der Veröffentlichung angepasst oder zurückgestellt. Vorhandene Welten, akzeptierte Quests und kanonische Fakten bleiben gültig. Spätere Bildverbesserungen dürfen die Mechanik nicht verfälschen.

Ohne Textdienst erzeugt das regelbasierte System storyneutrale Standardquests. Sie verändern keine langfristigen Konflikte, wichtigen Figuren oder kanonischen Ereignisse. Generische NPCs dürfen von Monstern getötet werden. Ihre Angebote fallen weg, angenommene Quests schlagen fehl. Eine einmal angenommene einzigartige Quest bleibt als verbraucht registriert. Standardquests folgen ihrer Wiederholungsregel. Persönliche Skill-Fortschritte, gelernte Skills und bestehende Inhalte bleiben ohne Key spielbar.

**Schnittstellen.** Der vorhandene Entwurf des `TextProvider` sowie ein separater `AssetProvider` bilden die Grenze zu externen Diensten. Anbieteradapter vereinheitlichen Fähigkeiten, strukturierte Anfrage/Antwort, Fehler, Usage und Budget. Beim Bildanbieter kommen Auftrags-ID, Status und Ergebnisabfrage hinzu. PixelLab REST und MCP sind getrennte Adapter mit jeweils eigener Kontingentprüfung. Serverjobs benötigen eine explizite Berechtigung und eigene Budgetzuordnung. Persönliche Keys werden gemäß Projektvorgaben im Browser verwaltet und nicht im Spielstand, RAG oder Log abgelegt. Ohne autorisierte Credentials erfolgen keine kostenpflichtigen Aufrufe.

```mermaid
flowchart TD
    U[Spieleraktion oder freigegebener Serverjob] --> T{Textdienst verfügbar?}
    T -->|Nein| L[Vorhandene Inhalte und lokale Standardregeln]
    T -->|Ja| R[RAG und gefilterter Asset-Katalog]
    R --> P[Story- oder Skill-Entwurf]
    P --> A{Passende Assets vorhanden?}
    A -->|Ja| V[Spielregeln und Konsistenz prüfen]
    A -->|Nein| B{Bilddienst autorisiert?}
    B -->|Ja| G[Asset generieren und katalogisieren]
    B -->|Nein| F{Entwurf mit Bestand möglich?}
    G --> V
    F -->|Ja, angepasst| V
    F -->|Nein| J[Entwurf zurückstellen]
    L --> V
    V --> C[Validierte Inhalte veröffentlichen]
```

**Offen:** Ob ohne Textanbieter neue Kombinationen aus bekannten Skillbausteinen lokal entworfen werden dürfen. Vorhandene beziehungsweise bereits vorbereitete Varianten sind grundsätzlich nutzbar. Neue Basisfähigkeiten ohne Textdienst sind ebenfalls noch nicht entschieden.

## 2. Kampfrelevante Skill-Evolution

### 2.1 Fortschritt

Ein Charakter lernt einen Skill in seiner Grundform (Stufe 0). Ein Skill behält seine Identität, Materie und fachliche Domäne über alle Evolutionen. Der Feuerball kann eine Explosion, mehr Fläche oder Brandschaden entwickeln, jedoch seine Materie nicht in Säure verwandeln oder zum Kometen werden.

Es gibt zwei Erfahrungsquellen:

- Praxis-EXP für serverseitig bestätigte Anwendungen bzw. relevante Auslösungen eines Skills.
- Langsamere Zeit-EXP, solange ein Skill in einem der neun Hotbar-Slots ausgewählt ist und der Charakter online im Spiel ist. Mehrere verschiedene ausgewählte Skills können parallel Zeit-EXP erhalten. Doppelte Belegung derselben Skill-ID multipliziert den Fortschritt nicht.

Basis für das Balancing sind die kumulativen Schwellen:

| Evolutionsstufe | Kumulative EXP | Status |
| --- | ---: | --- |
| 0 | 0 | Grundform |
| I | 100 | vereinbarter Ansatz |
| II | 1.000 | vereinbarter Ansatz |
| III | 10.000 | vereinbarter Ansatz |
| IV | 50.000 | normale Obergrenze |
| V | 100.000 | vorläufiger Balancing-Vorschlag, nur Ultimate |
| VI | 250.000 | vorläufiger Balancing-Vorschlag, nur Ultimate |

Bei einer Praxisbewertung von 1 EXP pro Nutzung und ohne Zeit-EXP entsprechen die ersten vier Schwellen den vorgeschlagenen 100, 1.000, 10.000 und 50.000 Nutzungen. Zeit-EXP können diese Zahl verringern. Die genaue Geschwindigkeit und EXP-Gewichte bleiben konfigurierbar und müssen getestet werden.

**Vorgeschlagene Bewertung:** Unterschiedliche Skilltypen haben unterschiedliche sinnvolle Praxisereignisse. Ein langsamer Beschwörungsskill muss bei vergleichbarer tatsächlicher Übung nicht schlechter abschneiden als ein schnell auslösbarer Angriff. Ein Flächentreffer oder eine Beschwörung erzeugt nicht automatisch eine Gutschrift pro Ziel und Tick. Passive Skills können über ihre relevanten Auslösungen lernen, auch wenn sie keinen Hotbar-Platz einnehmen. Verhindert werden doppelte Ereignisse und künstliche Triggerketten. Ob längere AFK-Zeiten eine zusätzliche Einschränkung erhalten sollen, bleibt offen.

### 2.2 Ultimate, Kapazität und Vergessen

- Höchstens 25 gleichzeitig beherrschte kampfrelevante Basis-Skills über die sechs Schulen. Eine Evolution zählt nicht als zusätzlicher gelernter Skill.
- Bis zu drei davon können frei als Ultimate gewählt werden. Nur diese erhalten Zugang zu V und VI.
- Bei Abwahl bleiben die eigene Stufe IV und deren Entwicklung erhalten (bzw. die niedrigere aktuell erreichte Stufe). Stufen V und VI samt entsprechendem Training werden vergessen.
- Für erneutes Erreichen von V und VI muss nach der erneuten Wahl neu trainiert werden. Vorschlag zur Umsetzung: reguläre EXP bei IV begrenzen und zusätzliche Ultimate-EXP nur unter gültiger Wahl nach IV sammeln. Bei den vorläufigen Schwellen entspräche dies 50.000 beziehungsweise 200.000 zusätzlichen EXP ab IV. Eine frühzeitige Ultimate-Wahl umgeht die Reihenfolge der Stufen nicht.
- Beim vollständigen Vergessen eines Skills gehen alle persönlichen Stufen, Übung und Zeit-EXP verloren. Ein späteres erneutes Lernen hat eine neue Lern-ID.
- Crafting-, Mechanik- und Bewegungsskills sind zahlenmäßig unbegrenzt. Die Obergrenzen IV/VI gelten hier nicht automatisch.

### 2.3 Evolution als ereignisgesteuerter Workflow

```mermaid
flowchart TD
    P[Bestätigte Praxis] --> E[EXP verbuchen]
    H[Onlinezeit in Hotbar] --> E
    E --> S{Nächste Stufe erreicht und erlaubt?}
    S -->|Nein| W[Weiter üben]
    S -->|Ja| R[RAG: eigene Historie und Lehrpfade]
    R --> C[Vorhandene passende Variante suchen]
    C --> V{Validierte Variante vorhanden?}
    V -->|Ja| K[Stufe verbindlich speichern]
    V -->|Nein| D{Textdienst autorisiert?}
    D -->|Nein| F[Anspruch bleibt offen]
    D -->|Ja| A[Entwurf mit autorisiertem Textdienst]
    A --> B[Materie, Effekte, Budget und vorhandene Assets prüfen]
    B -->|Zulässig| K
    B -->|Fehlt oder nicht zulässig| F
```

RAG wird an einer Evolutionsschwelle oder bei expliziter Lehrentscheidung benötigt, nicht für jede Anwendung. Relevante Historie umfasst aktuelle Variante, tatsächliche Verwendung, gewählte Lehrerpfade und deren freiwillige Gewichtung, Charakterentwicklung und gegebenenfalls relevante Storyereignisse. Die Progression bleibt serverautoritativ. KI, Lehrer und Spieler können Richtungen anbieten, aber keine Schwellen oder Obergrenzen überschreiben.

Bei fehlendem Dienst bleibt die erarbeitete nächste Evolution offen, soweit keine vorbereitete zulässige Variante verfügbar ist. Gesammelter Fortschritt wird nicht wegen fehlender Grafiken oder API-Budget verworfen. Mehrere überschrittene Schwellen werden in Reihenfolge verarbeitet, jeweils mit eigener validierter Stufe. Die aktive Variante wird erst nach atomarer Bestätigung geändert. Doppelte Jobs dürfen dieselbe Stufe nicht zweimal auslösen.

## 3. Crafting nach dem DataCreatures-Prinzip

### 3.1 Datenmodell

| Fachliches Objekt | Wesentliche Daten |
| --- | --- |
| Elementares Material | Name, Qualität, Tags. Keine Materialbestandteile. Technische ID und Inventarmenge außerhalb der fachlichen Beschreibung. |
| Hergestelltes Item | Name, Qualität, konkrete Materialzusammensetzung (rekursiv), Tags und Referenz auf Herstellung/Provenienz |
| Rezept | Liste benötigter Items samt Mengen und Liste erzeugter Items samt Mengen |
| Craft-Skill | Identität, persönliche Qualitätsstufe, garantierte Tags pro Stufe, Erfahrung, Lehrpfade |
| Craft-Ergebnis | Verwendete Materialien und Mengen, Modellversion, tatsächlich erzeugte Tags, garantierte Tags und Qualität |

Die Qualitätsstufe des Craft-Skills legt fest, welche Tags garantiert werden. Mit höherer Stufe nimmt die Zahl garantierter Tags zu. Der Modelloutput berücksichtigt diese Garantien zwingend. Insbesondere müssen Garantien auch bei Modellfehlern beziehungsweise unzulässigen Vorschlägen validiert werden. Offen sind die konkrete Auswahl und kumulative Vererbung garantierter Tags, die Ausgabepositionen bei mehreren Outputs und die Formel der Gegenstandsqualität.

### 3.2 Selbst trainierte Modelle

In Anlehnung an DataCreatures kommen zwei fachlich getrennte Modelle zum Einsatz.

1. Das Herstellungsmodell bestimmt die Gesamt-Tagliste des Outputs anhand von Rezept, konkreten Materialien, Qualität und garantierten Craft-Skill-Tags.
2. Das Interaktionsmodell bestimmt, welche Tags gegen ein konkretes Monster oder eine konkrete Ausrüstung günstig, neutral oder ungünstig wirken. Es berücksichtigt das Treffer- und Fluchtmodell des Spiels mit normalen, kritischen und Streiftreffern.

Mehr garantierte Tags müssen daher keinen universell stärkeren Gegenstand ergeben. Eine zusätzliche Eigenschaft kann im nächsten Kontext sogar ungünstig sein. Die Modelle werden serverseitig bereitgestellt, versioniert und getestet. Kein bezahlter LLM-Aufruf pro Herstellung oder Treffer. Die Übernahme vorhandener DataCreatures-Architektur bzw. Modellgewichte ist auf Daten-, Tag- und Schema-Kompatibilität zu prüfen.

```mermaid
flowchart TD
    R[Rezept und konkrete Materialien] --> M[Trainiertes Herstellungsmodell]
    S[Craft-Skill und garantierte Tags] --> M
    M --> V[Tags, Garantien und Rezept prüfen]
    V --> I[Item mit Materialliste, Qualität und Tags]
    I --> K[Trainiertes Interaktionsmodell]
    O[Monster oder Ausrüstung im Kontext] --> K
    K --> E[Kontextabhängige Wirkung]
```

Herstellung verbucht Materialverbrauch und Output atomar. Eine Wiederholung derselben Transaktion darf weder weitere Items erzeugen noch zusätzliche EXP geben. Für Reproduzierbarkeit sind Modellversion und relevante Inputs zu referenzieren.

## 4. Mechanik, Bewegung und ein gemeinsamer Trainingsslot

| Domäne | Beispiele | Fortschrittsquellen |
| --- | --- | --- |
| Crafting | Schmieden, Weben, Kochen | Verwendung, Lehren, aktives Training |
| Mechanik | Angeln, Landwirtschaft, Tierzucht, Holzfällen, Harvesting | Verwendung, Lehren, aktives Training |
| Bewegung | Klettern, Schwimmen | Verwendung, Lehren, aktives Training |

Es gibt pro Charakter **genau einen gemeinsamen aktiven Trainingsslot** für diese drei Domänen. Der Spieler wählt eine Fähigkeit für diesen Slot. Sie erhält auch ohne zusätzliche Aktion EXP, solange der Charakter online im Spiel ist. Ein Wechsel ist möglich und beendet den Zeitfortschritt der vorherigen Auswahl. Offline gibt es keine Trainings-EXP. Die neun Kampf-Hotbar-Slots sind hiervon getrennt. Es handelt sich nicht um neun zusätzliche freie Craft-Trainingsslots.

NPCs und Spieler können individuelle Entwicklungspfade anbieten. Schüler entscheiden freiwillig, in welchem Umfang sie dem jeweiligen Pfad folgen. Die Lehrentscheidung und der Pfad werden in der persönlichen Historie gespeichert. Lehren selbst kann zur Übung des Lehrenden beitragen. Die genauen Raten und der Fortschritt durch Lehren sind zu balancieren.

### 4.1 Bewegungsfähigkeiten bei der Weltgenerierung

Der Karten- und Asset-Validator berücksichtigt neben Kollision, Überdeckung, X/Y/Z und Anschlüssen auch Bewegungsanforderungen und Zugangspunkte. Wasserflächen können Schwimmen voraussetzen, Kletterpassagen Klettern. Ein Ort darf bewusst nur mit einer bestimmten Fähigkeit erreichbar sein. Dafür müssen ein gültiger Zugang und ein plausibler Rückweg existieren. Persönliche Quests berücksichtigen erlernte Fähigkeiten oder einen vorgesehenen Lernweg, bevor ein solcher Zugang zwingend wird. Der gemeinsame Weltzustand ändert sich durch individuelle Skill-Anforderungen nicht.

## 5. Persistenz und Ressourcen

Die folgende Liste ist ein fachlicher Datenentwurf, keine AIML-Implementierung.

| Daten | Persistenz / Zweck |
| --- | --- |
| Skill-Mastery | Charakter, Basis-Skill, Lern-ID, konkrete Variante, Stufe, Praxis- und Zeit-EXP |
| Hotbar | Neun Plätze, Auswahlzeitpunkt, eindeutige Skill-Referenzen zur Zeitberechnung |
| Ultimate-Auswahl | Maximal drei Basis-IDs, Auswahlgeneration, zusätzlicher Fortschritt ab IV |
| Trainingsslot | Eine gewählte nicht kampfrelevante Fähigkeit, Lern-ID, Abrechnungszeitpunkt |
| Spielersitzung | Serverbestätigte Onlineintervalle mit eindeutiger Sitzungs-ID |
| Praxis- und Evolutionsereignisse | Eindeutige IDs für idempotente Verarbeitung und RAG-relevante Historie |
| Lehrpfade | Versionierte Pfade, Lehrer-Referenzen, freiwilliges Gewicht und persönliche Entscheidungen |
| Skill- und Item-Katalog | Wiederverwendbare Definitionen, Varianten, Tags, Assets und Modellreferenzen |

Zeit-EXP können ohne permanenten Tick pro Skill berechnet werden. Der Server bilanziert bestätigte Zeitintervalle beim Slotwechsel, an Schwellen, bei Checkpoints und am Sitzungsende. Überlappende oder wiederholte Sessions dürfen nicht doppelt zählen. Brüche bei Verbindungsverlust werden anhand des serverseitig bestätigten Intervalls behandelt. Zeitpunkt und Rate sind beim Fortschritt nachvollziehbar. AI-Generierung im Serverleerlauf kann neue Kandidaten vorbereiten, erzeugt aber keine persönliche Offline-Übung.

## 6. Prüffälle für die spätere Implementierung

- Ohne Text- und Bilddienst bleibt das Grundspiel verwendbar. Standardquests können keine bindenden kanonischen Storyereignisse erzeugen.
- Nur Textdienst vorhanden: individuelle Episode startet mit vorhandenen Assets. Kein PixelLab-Aufruf. Fehlende Assets führen zu validierter Anpassung oder offenem Entwurf.
- Tod eines generischen NPC beendet seine offenen Angebote; akzeptierte Quests schlagen fehl, einzigartige Quest-ID bleibt verbraucht.
- Evolutionsschwellen I–IV werden jeweils genau einmal verarbeitet. Unterschiedliche Skilltypen können eigene Praxisgewichte verwenden.
- Neun verschiedene Hotbar-Skills können parallel Zeit-EXP erhalten, derselbe Skill nicht mehrfach.
- Drei Ultimates können unabhängig trainieren, ein vierter gleichzeitig gewählter Ultimate wird abgewiesen. Abwahl verwirft V/VI und ihren Fortschritt. Rewahl erlaubt kein sofortiges Wiederherstellen.
- Beim 26. kampfrelevanten Basis-Skill muss vorher ein anderer vergessen werden. Vergessen entfernt Fortschritt vollständig; veraltete Ereignisse bleiben wirkungslos.
- Ein gemeinsamer Trainingsslot kann zwischen Crafting, Mechanik und Bewegung wechseln. Disconnect, Wiederanmeldung und Offline-Zeit führen nicht zu zusätzlicher Übung.
- Craft-Modell bewahrt garantierte Tags pro Qualitätsstufe und verhindert Duplikation von Output. Interaktionsmodell kann dasselbe Tag unterschiedlich beurteilen.
- Kartengenerator prüft bewegungsabhängige Zugänge, Rückwege und Quest-Voraussetzungen.
- Lehrpfade beeinflussen Evolutionen nur nach gewählter Gewichtung; das Modell kann keine Spielgrenzen aufheben.
- Provider-Adapter liefern bei fehlenden Keys, erschöpftem Budget und wiederholten Antworten einheitliche kontrollierte Zustände.

## 7. Offene Balancing- und Implementierungsentscheidungen

- Praxisgewicht je Skilltyp, Zeit-EXP je Minute und Umgang mit langen AFK-Zeiten.
- Endgültige V/VI-Schwellen und verbleibende Übungsmöglichkeiten bei erreichter Obergrenze.
- Grenzen neuer lokaler Skillkombinationen ohne Textdienst.
- Qualitätsstufen, EXP-Kurven und Garantie-Tag-Verteilung für Crafting, Mechanik und Bewegung.
- Umfang paralleler Lehre, Schutz vor künstlicher Lehre und genaue EXP-Rate für Lehrer.
- Kompatibilität der bestehenden DataCreatures-Modelle und Trainingskorpora mit den The-Unknown-Tags.
- AIML-Modelle, Enums und Interfaces müssen im späteren Implementierungs-PR durch den tatsächlichen AIML-Compiler und automatisierte Tests geprüft werden.
