#!/usr/bin/env bash
# build_web.sh — baut den Client als WASM fuer den Browser (out/client_web/).
#
#   ./build_web.sh            # erwartet `aiml` auf PATH (aiml venv: . <venv>/env)
#   ./build_web.sh --serve    # danach http://localhost:8811/client_web.html
#
# Die WASM-Runtime (libaiml_wasm.a) kommt mit dem aiml-Release im venv
# (lib/wasm32); emsdk holt `aiml build` selbst nach __exodus_cache/.
set -euo pipefail
cd "$(dirname "$0")"
aiml build -c exodus-web.json
if [ "${1:-}" = "--serve" ]; then
  cd out/client_web && exec python3 -m http.server 8811
fi
