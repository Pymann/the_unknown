# APK-Update statt Neuinstallation

Android spielt eine neue APK nur dann ueber die installierte App, wenn

1. die applicationId gleich bleibt (`de.theunknown.client`),
2. sie mit demselben Schluessel signiert ist (`android/debug.keystore`,
   SHA-256 `f923b3d0…c364`), und
3. ihr versionCode nicht kleiner ist als der installierte.

Befund (2026-12-16): Alle zehn APKs in den Projektdateien (Lauf 23 bis 102)
hatten Punkt 1 und 2 erfuellt und steigende versionCodes.  Schwachstelle war
der versionCode aus `GITHUB_RUN_NUMBER`: ausserhalb von GitHub Actions (Bau in
einer lokalen Umgebung) war er immer 1, und eine solche APK haette sich nie
ueber eine CI-APK installieren lassen.  Ausserdem tragen die Dateinamen nur den
Commit, sodass man eine aeltere APK leicht fuer die neuere haelt (Downgrade wird
abgelehnt).

Behebung:

- Der pre_compilation-Hook `tools/hooks/build_version.aiml` in
  `exodus-web.json` schreibt bei jedem WASM-Bau `data/build/version.txt`:
  versionCode = Commit-Zeit von HEAD in Minuten seit 2026-01-01 (mindestens
  1000), Name `v<version aus exodus-web.json> build <code> (<commit>)`
  (Rechnung: `src/shared/build/build_version.aiml`, Test
  `test/unit/test_build_version.aiml`).
- Gradle nimmt versionCode und versionName aus dieser Datei (ohne Datei
  dieselbe Rechnung aus git); das Spielmenue zeigt den Namen unten an.
- `apk.yml` bricht ab, wenn Schluessel, applicationId oder versionCode (> 102)
  nicht stimmen.
- APKs in den Projektdateien heissen `the_unknown_<versionCode>_<commit>.apk`.
