#!/usr/bin/env bash
# run_tests.sh — alle Unit-Tests per JIT und ein Rauchtest des Servers.
#
#   ./run_tests.sh            # erwartet `aiml` auf PATH (aiml venv: . <venv>/env)
#   AIML=/pfad/aiml ./run_tests.sh
#
# Kein Netz, kein KI-Schluessel noetig.  Live-Aufrufe an Claude/OpenAI
# laufen nur von Hand (siehe doc/spec/plan_durchstich.md, Schritt 3).
set -uo pipefail
cd "$(dirname "$0")"
AIML="${AIML:-aiml}"
fehler=0

for t in test/unit/test_*.aiml test/integration/test_*.aiml; do
  if out=$("$AIML" "$t" 2>&1); then
    echo "ok    $t"
  else
    echo "FAIL  $t"; echo "$out" | sed 's/^/      /'; fehler=$((fehler + 1))
  fi
done

# Rauchtest: Server laedt Weltbibel + Startort, oeffnet den Port, endet nach 10 Takten.
if ! out=$("$AIML" src/main.aiml 2>&1); then echo "FAIL  src/main.aiml"; echo "$out"; fehler=$((fehler + 1)); else echo "ok    src/main.aiml"; fi

if out=$(TU_TICKS=10 "$AIML" src/server/server_main.aiml 2>&1); then
  echo "ok    server (Rauchtest)"
else
  echo "FAIL  server (Rauchtest)"; echo "$out" | sed 's/^/      /'; fehler=$((fehler + 1))
fi

[ "$fehler" -eq 0 ] && echo "alle Tests gruen" || echo "$fehler Test(s) rot"
exit "$fehler"
