# Combat skill evolution rules

A learned combat skill (active or passive) has a base form at evolution 0. Evolutions I–IV are the four ordinary evolutions, V–VI are ultimate-only. This deliberately distinguishes evolution from the existing 1–5 Skill.tier (power budget). It interprets the proposed 100/1,000/10,000/50,000 usages as cumulative thresholds for I–IV. Ultimate thresholds are server configuration, not guessed: if absent V/VI cannot be granted. A committed usage is counted by the authoritative runtime, not by a client or LLM.
At most 25 active/passive combat skills and 3 concurrent ultimate selections. Crafting, harvesting and mechanical skills do not count and are not processed by these combat rules.
A character can deselect an ultimate at any time. Evolution V and VI are physically removed from its history and all usage above the IV threshold is discarded; reselecting does not restore them. A lower stage is not raised to IV when deselected. Forgetting a skill removes its entire track and releases its ultimate selection. A subsequent learn starts from scratch.
Each stage is a separately approved serialized Skill version; it keeps the base skill ID, school, use, element, role, summon creature and transformation form. A stable material/delivery signature additionally distinguishes a fire projectile from a comet, even if both use the same element. AI proposals must preserve that signature and pass the existing SkillValidator. Additional effects may be added within its current power budget, including area effects. This does not yet semantically verify arbitrary descriptive prose or artwork.
A pure state machine owns these rules, returning success/failure without contacting a model. The authoritative gameplay handler must later persist the returned state in the character save, route validated combat uses into it, and trigger model drafts/asset generation when ready. No combat gameplay or existing SkillBook APIs change in this increment.

Each proposal carries the exact expected evolution stage and optional immutable visual reference. A stale stage or an unchanged mechanical and visual form is rejected. Art references are trusted host inputs and still require asset registry verification at dispatch.

## Im Spiel

Der Kampf laeuft im Client; Stufen und Zaehler fuehrt allein der Server (`SkillEvolutionService`, Schnittstelle `EvolutionApi` neben `GameApi`, `src/shared/api/evolution_api.aiml`).

- **Zaehlen** (`SkillEvolutionPlay.count`): ein aktiver Skill zaehlt je Druck auf die Leiste, der wirklich ausgeloest hat (`SkillCombat.fired`; ein Druck in der Abklingzeit zaehlt nicht), jeder passive Skill je gewonnenem Kampf (`SkillPlay.after_victory`). Handwerk, Ernte und Mechanik zaehlen nicht.
- **Melden** (`evolution_use`): hoechstens alle 5 s, je Skill 1..20 Einsaetze. Der Server lernt einen neuen Skill beim ersten Einsatz (SkillValidator, hoechstens 25); die Signatur ist `element_<n>` / `use_<n>_role_<n>`. Er zaehlt hoechstens `1 + vergangene Zeit / Abklingzeit` (mindestens 1 s, erste Meldung 3, hoechstens 20) nach seiner eigenen Uhr; die Abklingzeit nimmt er aus der gespeicherten Fassung, nicht aus der Meldung.
- **Bereit**: erreicht ein Skill 100 / 1.000 / 10.000 / 50.000 Einsaetze, meldet die Antwort `ready`; das HUD sagt "<Name> is ready to grow ...".
- **Schreiben**: mit dem Schluessel des Spielers schreibt die KI die neue Fassung (AiJob `skill_generate`, `SkillEvolutionWriter.job`; der Kontext ist die bisherige Fassung als Text, der Server prueft die Antwort mit `skill_check`). Ohne Schluessel oder bei unbrauchbarer Antwort nimmt der Client die Vorlage (`SkillEvolutionWriter.fallback`): Name mit "+1".."+4", Wirkungen um etwa 10 % staerker, soweit Kanal-Hoechstwert und Budget der Stufe es zulassen, sonst eine kuerzere Abklingzeit.
- **Einreichen** (`evolution_commit`): Id, Schule, Art, Element, Rolle, Kreatur, Form und Stufe uebernimmt der Client aus dem Grundskill (`SkillEvolutionWriter.keep`); der Server prueft die Stufe und alles Uebrige mit `CombatEvolutionRules.evolve`. Lehnt er die KI-Fassung ab, reicht der Client die Vorlage ein.
- **Laden** (`evolution_get`): beim Uebernehmen eines Spielstands ersetzt der Client jeden Skill durch die gueltige Fassung des Servers.

Ultimates (V, VI) und das Vergessen sind noch nicht im Spiel.
