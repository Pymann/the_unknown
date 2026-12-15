#!/usr/bin/env bash
# run_tests.sh — all unit tests via JIT plus a server smoke test.
#
#   ./run_tests.sh            # expects `aiml` on PATH (aiml venv: . <venv>/env)
#   AIML=/path/aiml ./run_tests.sh
#
# UI tests (test/ui/) need a display: without $DISPLAY they run under
# xvfb-run (package xvfb); if both are missing they are skipped and reported.
# Screenshots end up in logs/ui/.
#
# No network and no AI key needed.  Live calls to Claude/OpenAI are only
# run by hand (see doc/spec/plan_vertical_slice.md, step 3).
set -uo pipefail
cd "$(dirname "$0")"
AIML="${AIML:-aiml}"
failures=0

ASSETS="--asset-roots=assets"

# Are the generated API models (src/generated/, doc/spec/api_schemas.md) up to
# date?  Regenerate into a temp directory and compare.  Needs a generator that
# knows `pointer` (aiml v2.0.0.22 or later); with an older one: skip.
gen="${AIML_SCHEMAGEN:-}"
if [ -z "$gen" ] && [ -n "${AIML_VENV:-}" ]; then gen="$AIML_VENV/lib/aiml-builtin/hooks/schemagen.aiml"; fi
if [ -z "$gen" ] || [ ! -f "$gen" ] || ! grep -q '"pointer"' "$gen"; then
  echo "skip  src/generated (generator without pointer, needs aiml v2.0.0.22+)"
else
  fresh=$(mktemp -d)
  mkdir -p "$fresh/data" "$fresh/src"
  cp -r data/api_schemas "$fresh/data/"; cp exodus-schemas.json "$fresh/"
  echo '- call: [sys.exit, 0]' > "$fresh/src/main.aiml"
  if out=$(cd "$fresh" && AIML_LINT_GLOBALS=0 "$AIML" build gen-hooks -c exodus-schemas.json 2>&1) \
     && out=$(diff -r src/generated "$fresh/src/generated" 2>&1); then
    echo "ok    src/generated (up to date)"
  else
    echo "FAIL  src/generated: regenerate with aiml build gen-hooks -c exodus-schemas.json"
    echo "$out" | grep -v WARNING | tail -10 | sed 's/^/      /'; failures=$((failures + 1))
  fi
  rm -rf "$fresh"
fi

for t in test/unit/test_*.aiml test/integration/test_*.aiml; do
  if out=$("$AIML" "$ASSETS" "$t" 2>&1); then
    echo "ok    $t"
  else
    echo "FAIL  $t"; echo "$out" | sed 's/^/      /'; failures=$((failures + 1))
  fi
done

# UI tests: real windows, clicks via input.post_* (aiml lib/ui_test, spec/44_9).
if [ -n "${DISPLAY:-}" ]; then DISPLAY_CMD=(); elif command -v xvfb-run >/dev/null; then
  DISPLAY_CMD=(xvfb-run -a -s "-screen 0 1920x1920x24"); else DISPLAY_CMD=(none); fi
if [ "${DISPLAY_CMD[0]:-}" = "none" ]; then
  echo "skip  test/ui (no display, no xvfb-run)"
else
  ui_run() {  # $1 = display name, $2 = environment (VAR=value or -), $3 = file
    local name="$1" envvar="$2" file="$3"
    [ "$envvar" = "-" ] && envvar="TU_UI=1"
    if out=$(env "$envvar" "${DISPLAY_CMD[@]}" "$AIML" "$ASSETS" "$file" 2>&1); then
      echo "ok    $name"
    else
      echo "FAIL  $name"; echo "$out" | grep -v WARNING | tail -20 | sed 's/^/      /'; failures=$((failures + 1))
    fi
  }
  for t in test/ui/test_*.aiml; do ui_run "$t" - "$t"; done
  ui_run "test/ui/test_game_ui.aiml (portrait)" TU_PORTRAIT=1 test/ui/test_game_ui.aiml
  ui_run "test/ui/test_world_walk.aiml (image files)" TU_GRAPHICS=images test/ui/test_world_walk.aiml
  ui_run "client (smoke test, 30 frames)" TU_FRAMES=30 src/client/client_main.aiml
fi

# Smoke test: the server loads the world bible + start town, opens the port, ends after 10 ticks.
if ! out=$("$AIML" src/main.aiml 2>&1); then echo "FAIL  src/main.aiml"; echo "$out"; failures=$((failures + 1)); else echo "ok    src/main.aiml"; fi

if out=$(TU_TICKS=10 "$AIML" src/server/server_main.aiml 2>&1); then
  echo "ok    server (smoke test)"
else
  echo "FAIL  server (smoke test)"; echo "$out" | sed 's/^/      /'; failures=$((failures + 1))
fi

[ "$failures" -eq 0 ] && echo "all tests green" || echo "$failures test(s) red"
exit "$failures"
