# Freie KI-Anbieterwahl und kostenlose Kontingente

Stand 17.12.2026 · [Spielkonzept](agentic_mmorpg_architecture.md) · [AIML-Entwurf](agentic_mmorpg_aiml_implementation.md) · [Serverbedarf und Vorrat](agentic_mmorpg_server_resources.md)

**Empfehlung für The Unknown.** Spieler wählen einen freigegebenen Textanbieter. Ein Spielserver verwaltet die NPC-Geschichte und entscheidet nach denselben Spielregeln über jedes Ergebnis. Ein Anbieterwechsel darf mitten in einer Episode möglich sein. PixelLab bleibt ein eigener Bilderdienst mit eigenem Kontingent. Ein Text-API-Key allein reicht zum Start einer individuellen Story mit vorhandenen Assets. Ohne autorisierten Textdienst bleiben storyneutrale Standardquests und vorhandene Inhalte spielbar (siehe [Spielmodi und Progression](agentic_mmorpg_play_modes_and_progression.md)).

**Stand im Repo.** [ServerCore](../src/server/server_core.aiml) bindet aktuell den [Claude-Pfad](../src/server/ai/claude_client.aiml) und das [PixelLabGateway](../src/server/pixellab/pixellab_gateway.aiml) ein. Die folgenden Adapter, die Kontoanbindung und der Hintergrundbetrieb sind Entwürfe. Die Kompatibilität der Spielschemas wurde strukturell geprüft. Es gab keine kostenpflichtigen Tests oder Abrufe bei Spielerkonten.

## 1. Was kostenlos nutzbar ist

Die Tabelle ist eine Momentaufnahme. Für den Betrieb zählen die im jeweiligen Konto sichtbaren Grenzen und die Freigabe des gewählten Modells. Die Größen Anfragen, Tokens, Recheneinheiten und Bildgenerierungen sind getrennt zu führen.

| Dienst | Verfügbarer Rahmen | Konsequenz für das Spiel |
|---|---|---|
| [Cloudflare Workers AI](https://developers.cloudflare.com/workers-ai/platform/pricing/) | 10.000 Neurons täglich. Einige Modelle setzen einen bezahlten Zugang voraus. | Gut für einen Lastversuch mit kurzen Texten. Modelle, Schemas und Kosten pro gültigem Ergebnis prüfen. |
| [OpenRouter](https://openrouter.ai/docs/api_reference/limits) | Für `:free`-Modelle ohne Guthabenkauf regulär 50 Aufrufe täglich und 20 pro Minute. Der Zähler gilt modellübergreifend für das Konto. | Geeignet für einzelne Spieler im Test. Nur ausdrücklich gewählte, verfügbare Modelle mit passendem [Schema-Support](https://openrouter.ai/docs/guides/features/structured-outputs) zulassen. |
| [Groq](https://console.groq.com/docs/billing-faqs) | Kostenloser Tarif mit [modell- und organisationsabhängigen Grenzen](https://console.groq.com/docs/rate-limits). | Anfragen und Tokens pro Minute und Tag prüfen. [Strikte JSON-Ausgabe](https://console.groq.com/docs/structured-outputs) hängt vom Modell ab. |
| [Cohere](https://docs.cohere.com/v2/docs/rate-limits) | Testschlüssel mit 1.000 Aufrufen im Monat. | Für Evaluation einplanen. Vor öffentlichem Betrieb passenden Produktionszugang klären. |
| [Gemini](https://ai.google.dev/gemini-api/docs/pricing) | Gratisnutzung bestimmter Modelle. Aktive [Limits](https://ai.google.dev/gemini-api/docs/rate-limits) je Projekt in AI Studio. | Bei Bereitstellung im EWR, in der Schweiz oder im Vereinigten Königreich nur bezahlte Dienste. Weitere Einschränkungen in Abschnitt 3. |
| [Claude](https://platform.claude.com/docs/en/about-claude/pricing) | Kein allgemeines kostenloses API-Kontingent. Bestimmte [bezahlte Abos](https://platform.claude.com/docs/en/about-claude/api-credits-for-subscribers) können API-Guthaben enthalten. | Den bestehenden Weg beibehalten. Verfügbares API-Budget pro Auftrag prüfen. |
| [OpenAI](https://help.openai.com/en/articles/9039756-managing-billing-for-the-api-platform) | Eigene API-Abrechnung. [Berechtigte bezahlte ChatGPT-Abos](https://help.openai.com/en/articles/20001626-api-credits-benefit-for-eligible-chatgpt-subscriptions) können Guthaben für eine verknüpfte API-Organisation enthalten. | Ohne bestätigtes Kontingent mit null freien Aufrufen planen. |
| [Mistral](https://docs.mistral.ai/admin/billing-usage/usage-limits) | Der beschriebene Free-Modus umfasst keine API-Nutzung. | Kein Gratisbudget für die Planung. |

**Beispiel für einen NPC-Aufruf.** Für `@cf/meta/llama-3.1-8b-instruct-fp8-fast` nennt Cloudflare 4.119 Neurons je Million Eingabe- und 34.868 je Million Ausgabetokens. 2.000 Eingabetokens und 400 Ausgabetokens kosten rechnerisch `0,002 × 4.119 + 0,0004 × 34.868 = 22,1852` Neurons. Das ergibt maximal 450 solche Abrufe pro Tag bei alleiniger Nutzung des Kontingents. Zusätzliche Aufrufe, längere Antworten und verworfene Entwürfe senken die Zahl spielbarer Ergebnisse. Die [Serverrechnung](agentic_mmorpg_server_resources.md) verwendet dieselbe angenommene Textlänge.

## 2. Ein Spielvertrag für mehrere APIs

| Adapter | Beispiel für den nativen HTTP-Aufruf | Wo das JSON-Schema steht |
|---|---|---|
| [Anthropic Messages](https://platform.claude.com/docs/en/build-with-claude/structured-outputs) | `POST /v1/messages`, im bestehenden Pfad `x-api-key` und `anthropic-version` | `output_config.format`, Typ `json_schema` |
| [OpenAI Responses](https://developers.openai.com/api/docs/guides/structured-outputs) | `POST /v1/responses`, `Authorization: Bearer …` | `text.format` mit Name, `json_schema`, `strict` und Schema |
| [Gemini Interactions](https://ai.google.dev/gemini-api/docs/structured-output) | Beispiel der Dokumentation mit `POST /v1beta/interactions`, `x-goog-api-key` und `Api-Revision` | `response_format` mit Typ `text`, `mime_type` für JSON und `schema` |

Das ist jeweils eine mögliche API-Variante. Für jedes freigegebene Paar aus Anbieter und Modell eine getestete API-Version hinterlegen. [Anthropics](https://platform.claude.com/docs/en/api/openai-sdk) und [Googles](https://ai.google.dev/gemini-api/docs/openai) OpenAI-Kompatibilität kann Tests erleichtern. Die unterstützten Felder unterscheiden sich. Ein bloßer Austausch der Basis-URL kann dazu führen, dass Felder ignoriert werden oder ein Schema scheitert.

```mermaid
flowchart TD
    S["Spieler wählt Anbieter und Budget"] --> R["Server prüft Rechte, Modell und Kontingent"]
    R --> C["NPC-Wissen und persönliche Questziele laden"]
    C --> H{"Geprüftes Ergebnis wiederverwendbar?"}
    H -->|Ja| V["Spielregeln und aktuelle Versionen prüfen"]
    H -->|Nein| A{"Gewählter Adapter verfügbar?"}
    A -->|Nein| F["Vorlage, warten oder Spieler neu wählen lassen"]
    A -->|Ja| P["Genau einen autorisierten Dienst aufrufen"]
    P --> D["Antwort, Status und Verbrauch vereinheitlichen"]
    D -->|vollständig| V
    D -->|Fehler oder Limit| F
    V -->|zulässig| O["Persönliches Angebot anzeigen"]
    V -->|veraltet oder ungültig| F
    O -->|bei Annahme erneut prüfen| Q["Episode verbindlich vergeben"]
```

### Vorschlag für AIML

- **`GenerationRuntime`** hält genau einen fachlichen Auftrag mit `job_id`, Charakter, Zweck, Sichtbarkeit, Modellwahl, Kostenlimit und erwarteten Versionen. [AiJob](../src/shared/api/ai_job.aiml) liefert bereits Aufgabe, Szene, Profil und Fokus-IDs. Zugangsdaten gehören in einen kurzlebigen, isolierten Ausführungskontext.
- **`TextProvider`** bietet `capabilities`, `submit` und `poll`. Die jeweilige Implementierung übersetzt Systemregeln, Szene, Nutzereingabe, Schema und Ausgabelimit. Ein gemeinsames Ergebnis enthält Status, strukturierten Entwurf, Anbieterkennung, Modellversion, Anfrage-ID, Verbrauch und gegebenenfalls eine Wartezeit. Fehlende Verbrauchsdaten bleiben als unbekannt markiert.
- **`DraftValidator`** prüft das ursprüngliche Spielschema, zulässige IDs, Materie eines Skills, Trefferregeln, Quest-Einmaligkeit, Sichtbarkeit und Lösbarkeit. Ein strukturell gültiges Ergebnis kann fachlich unzulässig sein. Nur eine bestätigte Spielaktion darf dauerhaften Fortschritt auslösen.
- **`TokenLedger`** um Anbieter, Modell, Auftrag und Kostenträger ergänzen. Eingabe, Cache-Lesen, Cache-Schreiben, Ausgabe und weitere verrechnete Kategorien gemäß Anbieter auswerten. Enthaltene Teilmengen nicht doppelt zählen. Den vollständigen Cache-Schlüssel auch an Faktenversionen, NPC, Charakter, Rechte und Regelstand binden.

Im geprüften [Schema-Verzeichnis](../data/schemas/) enthalten die sechs Dateien für NPC-Profil, Quest, Dialog, Skill, Rätsel und Zone zusammen 19 Objektdefinitionen. Alle deklarierten Eigenschaften sind Pflichtfelder, jedes Objekt schließt Zusatzfelder aus. Das erleichtert die Übertragung. Vor Freigabe je Modell alle sechs Schemas mit gültigen, abgebrochenen, abgelehnten und fachlich widersprüchlichen Antworten testen. Bei unbekannten Feldern das letzte freigegebene Ergebnis behalten.

## 3. Zugang und Abrechnung

**Spielerauftrag.** Der Auftraggeber trägt den Aufwand. Bereits freigegebene Ergebnisse dürfen andere ohne erneute Bestellung erleben. Auch ein bezahlter Auftrag verleiht keinen Skill. Die bisherige [Schlüsselregel](../CLAUDE.md) belässt persönliche Schlüssel beim Spieler und untersagt Speicherung und Protokollierung durch den Server. Der lokale [ServerLink](../README.md) und die öffentliche Netzwerkgrenze müssen getrennt betrachtet werden.

| Situation | Vorgehen vor einer Freigabe |
|---|---|
| Direkter OpenAI-Zugang | Keine persönlichen OpenAI-Schlüssel von Spielern entgegennehmen. [Schlüsselsicherheit](https://help.openai.com/en/articles/5112595-best-practices-for-api-key-safety) und [Nutzungsvereinbarung § 3](https://openai.com/policies/services-agreement/) beachten. Eine betreibereigene Integration mit separater Abrechnung wäre eine eigene Projektentscheidung. |
| Spieler möchte ein eigenes Konto nutzen | Als Option [OpenRouter OAuth mit PKCE](https://openrouter.ai/docs/guides/overview/auth/oauth) testen. Der Austausch liefert einen Schlüssel zum Nutzerkonto. Berechtigungen, HTTPS-Rückleitung, Widerruf, Modell und Budget prüfen. Der Vermittler ist ein weiterer Datenempfänger. |
| Gemini im öffentlichen Spiel | Laut [Gemini-API-Bedingungen](https://ai.google.dev/gemini-api/terms) sind Anwendungen ausgeschlossen, die sich an unter 18-Jährige richten oder wahrscheinlich von ihnen genutzt werden. Die Vorgaben zu kostenpflichtigen Diensten in Abschnitt 1 gelten zusätzlich. Solange diese Voraussetzungen ungeklärt sind, Gemini für den öffentlichen Betrieb deaktiviert lassen. |
| Verbindung zum Spielserver | Der [Netzwerkstart](../src/server/server_main.aiml) verwendet zurzeit `ws://`. Vor einer Übertragung von Zugangsdaten eine authentifizierte, geschützte Verbindung und eine vom jeweiligen Anbieter zulässige Autorisierung einrichten. Keine Schlüssel in Spielständen, Prompt, Logs, Cache oder Warteschlange. |

Bei ausgelastetem Dienst, fehlendem Zugriff oder erschöpftem Budget auf Vorlagen zurückgreifen oder den Auftrag zurückstellen. Einen anderen Anbieter oder eine kostenpflichtige Fortsetzung nur nach ausdrücklicher Wahl verwenden. Bei unklarer Abrechnung zuerst den früheren Auftrag abgleichen. Ein unsicheres Ergebnis löst keine automatische zweite Bestellung aus.

## 4. PixelLab für den Asset-Vorrat

**Praxiserfahrung im Projekt.** Der Projektinhaber hat die kostenlose Nutzung der PixelLab-API bereits erfolgreich ausprobiert und nennt 40 schnelle Generierungen pro Monat sowie fünf weitere pro Tag. Die öffentliche [Tarifbeschreibung](https://www.pixellab.ai/) führt 40 schnelle Generierungen als Testkontingent und danach fünf langsamere täglich mit bis zu 20 angesparten Generierungen auf. Eine monatliche Erneuerung der 40 ist dort nicht zugesichert. Für das verwendete Konto den tatsächlichen Reset und die für den jeweiligen Auftrag verfügbaren Einheiten verwenden.

1. Das [mitgelieferte OpenAPI-Schema](../data/api_schemas/pixellab_openapi.json) und die [API-Referenz](https://api.pixellab.ai/v2/docs) sehen `GET /v2/balance` vor. `subscription.status`, `subscription.generations`, `subscription.total` und `credits.usd` getrennt behandeln. Der Saldo allein belegt keine kostenlose Ausführung einer bestimmten Operation.
2. Start- und Tageskontingente nur nach tatsächlicher Gutschrift addieren. Bei fünf täglich verfügbaren und jeweils verbrauchten Einheiten sind in 30 Tagen rechnerisch 150 langsame Generierungen möglich. Das Ansparlimit begrenzt ungenutzten Vorrat. Mögliche weitere 40 erst nach bestätigter Gutschrift berücksichtigen.
3. [Kosten je Operation](https://www.pixellab.ai/pixellab-api) vorab prüfen. Generierung, HTTP-Aufruf, Bild und fertiges Tileset sind verschiedene Zähleinheiten. Das vorhandene [Gateway](../src/server/pixellab/pixellab_gateway.aiml) deckt Tilesets ab. Weitere Auftragsarten für Icons, Monster oder VFX benötigen eigene Tests.
4. Im optionalen Leerlaufbetrieb nur ein gesondert autorisiertes Kontingent mit sicher ausgeschlossener Geldbelastung verwenden. Keine bezahlten Credits als Ersatz. Bei unbekanntem Preis oder fehlender Zugriffsmöglichkeit nur lokale Arbeiten durchführen. Details im [Betriebsentwurf](agentic_mmorpg_server_resources.md#6-vorrat-an-skills-und-assets).

### 4.1 Praxistest: REST-402 trotz verfügbarer MCP-Generierung

**Beobachtung vom 17.12.2026 (Bericht des Projektinhabers).** Derselbe PixFlux-Bildbedarf für einen fliegenden Drachen (128 × 128, Seitenansicht nach Osten, transparenter Hintergrund) wurde über zwei Schnittstellen ausprobiert. REST lehnte ab, MCP nahm den Auftrag an. Die Beispiele enthalten gekürzte Beschreibungen und keine echten Zugangsdaten.

**REST – abgelehnt**

```http
POST https://api.pixellab.ai/v2/create-image-pixflux
Authorization: Bearer pixl_…
Content-Type: application/json
```

```json
{
  "description": "...dragon flying, side view",
  "image_size": {"width": 128, "height": 128},
  "view": "side",
  "direction": "east",
  "no_background": true
}
```

Antwort: `402 Insufficient generations and credits. Generations: 39.2/40.0`. Vom Testkontingent waren rechnerisch 0,8 Einheiten übrig.

**MCP über HTTP / JSON-RPC – angenommen**

```http
POST https://api.pixellab.ai/mcp
Authorization: Bearer pixl_…
Content-Type: application/json
```

```json
{
  "jsonrpc": "2.0",
  "method": "tools/call",
  "params": {
    "name": "create_image_pixflux",
    "arguments": {
      "description": "...dragon flying, side view",
      "width": 128,
      "height": 128,
      "view": "side",
      "direction": "east",
      "no_background": true
    }
  }
}
```

Gemeldete Antwort: `job_id …`, `cost: 1 generation`. Das Beispiel zeigt den gemeldeten Ausschnitt des Tool-Aufrufs; die konkrete MCP-Session, Request-ID, Header und Antwortstruktur sind bei der Adapterintegration zu prüfen. Laut Bericht befindet sich der neue Drache mit Flügelschlag bereits im PR, die Bilder sind am zugehörigen Thread angehängt. Zum Berichtszeitpunkt waren noch zwei von fünf Tagesgenerierungen verfügbar. Diese Angabe ist eine Momentaufnahme.

**Erklärung laut PixelLab, wie vom Projektinhaber wiedergegeben.** Der Tagesbonus wird erst verwendet, wenn das Testkontingent auf null steht. Im beobachteten Grenzfall rechnet REST nur mit den verbleibenden 0,8 Einheiten und lehnt den Auftrag ab. MCP berücksichtigt zusätzlich den Tagesbonus und nimmt ihn an. Das ist ein beobachteter Unterschied zwischen den Schnittstellen; daraus folgt keine generelle Zusicherung für alle Konten, Modelle, Kosten oder Auftragsarten. Das genaue Verhalten der Bruchteile und die täglich tatsächlich verfügbaren Einheiten bleiben dynamisch. Der Bericht wurde dokumentiert, ohne einen weiteren Live-Auftrag auszulösen.

### 4.2 Folgen für den PixelLab-Adapter

- Restkontingent als Dezimalwert modellieren. Testkontingent, Tagesbonus und bezahltes Guthaben getrennt erfassen. Unbekannte Werte ausdrücklich kennzeichnen; REST- und MCP-Verfügbarkeit gegebenenfalls unterschiedlich behandeln.
- REST-402 bedeutet in diesem Fall eine Ablehnung auf dem REST-Pfad. Er darf nicht automatisch als vollständige Erschöpfung sämtlicher Gratisgenerierungen interpretiert werden.
- REST und MCP als konfigurierbare Transportadapter unter demselben `PixelLabGateway` vorsehen. Für PixFlux bei bestätigtem Gratisbudget den erprobten MCP-Pfad bevorzugen, insbesondere im Hintergrundbetrieb. Das bestehende REST-Tileset-Verfahren weiter unterstützen, bis eine entsprechende MCP-Operation separat erprobt ist.
- Bei endgültiger REST-402-Ablehnung kann derselbe interne Asset-Auftrag über MCP versucht werden, sofern die kostenlose Ausführung dort bestätigt und kein früherer Auftrag angenommen wurde. Bei Timeout oder unklarem Auftragsstatus zunächst abgleichen. Keine automatische Verwendung bezahlter Credits.
- Transport, Operation, reservierte Einheiten, Anbieter-Job-ID, Ergebnis und tatsächliche Abrechnung dem internen Auftrag zuordnen. Bei bekanntem `job_id` Status verfolgen; eine Annahme ist noch kein fertiges Asset. Nach Download den normalen AssetPrep-, Curator-, Validator- und Veröffentlichungsprozess nutzen.

```mermaid
flowchart TD
    Q[Asset-Bedarf] --> B{Gratisbudget bestätigt?}
    B -->|Nein| W[Auftrag zurückstellen]
    B -->|Ja| R{Transport wählen}
    R -->|REST| S[REST-Auftrag]
    R -->|MCP| M[MCP-Auftrag]
    S -->|Endgültige 402| C{MCP gratis und kein Job?}
    C -->|Ja| M
    C -->|Nein| W
    S -->|Angenommen| J[Job-ID und Status]
    M -->|Angenommen| J
    M -->|Abgelehnt| W
    S -->|Unklar| U[Auftrag abgleichen]
    M -->|Unklar| U
    J --> F[Download und Asset-Prüfung]
```

**Regressionstest ohne externe Generierung.** REST-Rest 0,8, Auftragskosten 1, verfügbarer Tagesbonus 2: simulierte REST-Antwort 402 und angenommener MCP-Auftrag mit Kosten 1. Genau einen angenommenen Auftrag und nach bestätigter Abrechnung eine verbleibende Bonuseinheit erwarten (sofern laut Test-Fixture vollständig dem Bonus zugerechnet). Zusätzlich Bonus erschöpft, Bonus unbekannt, unklarer REST-Timeout, MCP-Ablehnung, bereits bekannte Job-ID und Neustart während des Pollings simulieren. Kein Auftrag darf versehentlich doppelt ausgelöst oder aus bezahltem Guthaben finanziert werden.

## 5. Freigabetest für die Anbieterwahl

Einen identischen NPC mit denselben Fakten und identischem Spielerprofil über jeden vorgesehenen Adapter testen. Danach bei unverändertem NPC nur den Spieler wechseln. Kontrollieren, dass die Perspektiven getrennt bleiben, eine abgelehnte Quest frei bleibt und ein Wechsel nach Annahme dieselbe Episode fortsetzt. Pro Modell Anteil fachlich gültiger Erstversuche, Laufzeit, Verbrauch und Kosten je verwendbarem Ergebnis erfassen. Nur tatsächlich bestandene Kombinationen anbieten.
