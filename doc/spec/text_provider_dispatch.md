# Provider dispatch through the existing AI workflow

Append provider choice (Claude=default/zero, OpenAI, Gemini) and provider_model to the existing AiSubmitReq and EpisodeSubmitReq models. Older clients remain Claude-compatible. No GameApi methods change. AiClient holds the selection in memory and copies it into both regular requests and personal episode requests. UI/provider-specific key storage is a follow-up.
AiService configures the selected adapter while idle, clears credentials from the prior one, and drives the existing async AiLine via additive requests_wire / collect_wire methods (the transport accepts encoded URL/header/body and returns raw status/body/retry data; dispatch chooses the concrete implementation of TextProvider). The Claude requests/collect path and existing retry/cache/validation behavior are retained. The non-Claude endpoint/model/key must validate before dispatch; an empty key still permits ordinary no-AI fallback. An invalid configured request must not silently call Claude with another provider's key. On release/collect, provider secrets are cleared. Provider overrides for test endpoints are trusted host-only and limited to loopback; there is no remote URL parameter.
Generated content still passes the same existing validator and cache. No model-specific cache split is needed for already validated reusable canonical responses; personal episodes keep their own identity. The actual live API services and client settings UI are not exercised by test fixtures. An HTTP mock integration test must prove output flows through the validator and normalized usage to the token ledger.

Implementation note: passing a class-owned provider pointer as a dynamic interface argument into the line produced an AIML 2.0.0.24 runtime crash. Moving that interface boundary to the codec/encoded wire data keeps the stable provider contract and avoids a compiler change. Both adapters passed the full local HTTP mock through the client, server validation and usage ledger.

## Im Spiel

Das Menue hat neben "AI KEY (DIALOGS)" einen Knopf mit dem Namen des Anbieters; Tippen wechselt Claude -> OpenAI -> Gemini -> Claude (`AiProviderChoice`, `src/client/net/ai_provider_choice.aiml`).

- Jeder Anbieter hat seinen eigenen Schluessel des Spielers, nur im Speicher des Geraets: `claude_key` (wie bisher), `openai_key`, `gemini_key`. Die Wahl steht unter `ai_provider`; ohne Wahl gilt Claude. Das Feld darunter speichert oder (leer + OK) entfernt den Schluessel des gewaehlten Anbieters.
- Das Modell fuer OpenAI und Gemini steht in `data/world/world_bible.yaml` unter `ai.providers` (Stand 18.12.2026: `gpt-6-luna`, `gemini-3.6-flash`, aus den Modell-Seiten der Anbieter). Claude nimmt weiter die Modelle je Art aus `ai.kinds`.
- `AiProviderChoice.apply` gibt Anbieter, Modell und Schluessel an den AiClient; jeder Auftrag (ai_submit, Episoden) traegt sie wie oben beschrieben. Server, Validator und Cache bleiben unveraendert.
