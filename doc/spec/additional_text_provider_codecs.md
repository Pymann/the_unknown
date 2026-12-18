# Additional text provider codecs

The existing TextProvider interface and Claude job/result compatibility DTOs remain unchanged. The new OpenAI Responses and Gemini generateContent adapters are selectable by a trusted host; their own explicitly configured model ID replaces the Claude-specific model field from the world bible. No default provider model or free quota is assumed.
Each adapter constructs separate stable instructions and transient user text (history and player input remain marked data); requests include structured JSON schema and the existing output-token cap. OpenAI uses Responses /v1/responses with text.format json_schema and store:false; Gemini uses /v1beta/models/{model}:generateContent with systemInstruction, generationConfig.responseMimeType and responseJsonSchema. API keys appear only in the provider-specific credential header. The model ID is restricted to ASCII letters/digits/dot/underscore/hyphen, and keys with control characters are rejected.
For OpenAI, only completed assistant message output_text is accepted; refusal, incomplete token cap and failed/unknown status map to existing non-success states. For Gemini, exactly one STOP candidate is required, ignoring thought parts; safety-blocked responses and max tokens map to non-success. Both use common 429/5xx bounded exponential retry, 401/403 key failure and sanitized generic errors. Usage is normalized to the existing ledger convention: uncached input plus cached input, output including reported thinking tokens where available.
The codecs do not send HTTP requests themselves. No real API key is needed for wire fixture tests. Exact JSON schema compatibility depends on selected model and provider-supported schema subset. No live provider requests or UI model selection are part of this increment; connection to the actual asynchronous job line is a separate step.

References:
- https://developers.openai.com/api/reference/resources/responses/methods/create
- https://developers.openai.com/api/docs/guides/structured-outputs
- https://ai.google.dev/api/generate-content
- https://ai.google.dev/gemini-api/docs/structured-output
