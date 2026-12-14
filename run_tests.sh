#!/usr/bin/env bash
# run_tests.sh — alle Unit-Tests per JIT und ein Rauchtest des Servers.
#
#   ./run_tests.sh            # erwartet `aiml` auf PATH (aiml venv: . <venv>/env)
#   AIML=/pfad/aiml ./run_tests.sh
#
# UI-Tests (test/ui/) brauchen ein Display: ohne $DISPLAY laufen sie unter
# xvfb-run (Paket xvfb); fehlt beides, werden sie uebersprungen und gemeldet.
# Bildschirmfotos landen in logs/ui/.
#
# Kein Netz, kein KI-Schluessel noetig.  Live-Aufrufe an Claude/OpenAI
# laufen nur von Hand (siehe doc/spec/plan_durchstich.md, Schritt 3).
set -uo pipefail
cd "$(dirname "$0")"
AIML="${AIML:-aiml}"
fehler=0

ASSETS="--asset-roots=assets"

# Generierte API-Models (src/generated/, doc/spec/api_schemas.md) aktuell?  Neu
# erzeugen in ein Temp-Verzeichnis und vergleichen.  Braucht einen Generator,
# der `pointer` kennt (aiml nach v2.0.0.20); mit einem aelteren: skip.
gen="${AIML_SCHEMAGEN:-}"
if [ -z "$gen" ] && [ -n "${AIML_VENV:-}" ]; then gen="$AIML_VENV/lib/aiml-builtin/hooks/schemagen.aiml"; fi
if [ -z "$gen" ] || [ ! -f "$gen" ] || ! grep -q '"pointer"' "$gen"; then
  echo "skip  src/generated (Generator ohne pointer, aiml > v2.0.0.20 noetig)"
else
  neu=$(mktemp -d)
  mkdir -p "$neu/data" "$neu/src"
  cp -r data/api_schemas "$neu/data/"; cp exodus-schemas.json "$neu/"
  echo '- call: [sys.exit, 0]' > "$neu/src/main.aiml"
  if out=$(cd "$neu" && AIML_SCHEMAGEN="$gen" AIML_LINT_GLOBALS=0 "$AIML" build gen-hooks -c exodus-schemas.json 2>&1) \
     && out=$(diff -r src/generated "$neu/src/generated" 2>&1); then
    echo "ok    src/generated (aktuell)"
  else
    echo "FAIL  src/generated: neu erzeugen mit aiml build gen-hooks -c exodus-schemas.json"
    echo "$out" | grep -v WARNING | tail -10 | sed 's/^/      /'; fehler=$((fehler + 1))
  fi
  rm -rf "$neu"
fi

for t in test/unit/test_*.aiml test/integration/test_*.aiml; do
  if out=$("$AIML" "$ASSETS" "$t" 2>&1); then
    echo "ok    $t"
  else
    echo "FAIL  $t"; echo "$out" | sed 's/^/      /'; fehler=$((fehler + 1))
  fi
done

# UI-Tests: echte Fenster, Klicks per input.post_* (aiml lib/ui_test, spec/44_9).
if [ -n "${DISPLAY:-}" ]; then ANZEIGE=(); elif command -v xvfb-run >/dev/null; then
  ANZEIGE=(xvfb-run -a -s "-screen 0 1920x1920x24"); else ANZEIGE=(keins); fi
if [ "${ANZEIGE[0]:-}" = "keins" ]; then
  echo "skip  test/ui (kein Display, kein xvfb-run)"
else
  ui_lauf() {  # $1 = Anzeigename, $2 = Umgebung (VAR=wert oder -), $3 = Datei
    local name="$1" umg="$2" datei="$3"
    [ "$umg" = "-" ] && umg="TU_UI=1"
    if out=$(env "$umg" "${ANZEIGE[@]}" "$AIML" "$ASSETS" "$datei" 2>&1); then
      echo "ok    $name"
    else
      echo "FAIL  $name"; echo "$out" | grep -v WARNING | tail -20 | sed 's/^/      /'; fehler=$((fehler + 1))
    fi
  }
  for t in test/ui/test_*.aiml; do ui_lauf "$t" - "$t"; done
  ui_lauf "test/ui/test_spiel_ui.aiml (Hochformat)" TU_HOCHFORMAT=1 test/ui/test_spiel_ui.aiml
  ui_lauf "test/ui/test_welt_laufen.aiml (Bilddateien)" TU_GRAFIK=bilder test/ui/test_welt_laufen.aiml
  ui_lauf "client (Rauchtest, 30 Bilder)" TU_FRAMES=30 src/client/client_main.aiml
fi

# Rauchtest: Server laedt Weltbibel + Startort, oeffnet den Port, endet nach 10 Takten.
if ! out=$("$AIML" src/main.aiml 2>&1); then echo "FAIL  src/main.aiml"; echo "$out"; fehler=$((fehler + 1)); else echo "ok    src/main.aiml"; fi

if out=$(TU_TICKS=10 "$AIML" src/server/server_main.aiml 2>&1); then
  echo "ok    server (Rauchtest)"
else
  echo "FAIL  server (Rauchtest)"; echo "$out" | sed 's/^/      /'; fehler=$((fehler + 1))
fi

[ "$fehler" -eq 0 ] && echo "alle Tests gruen" || echo "$fehler Test(s) rot"
exit "$fehler"
