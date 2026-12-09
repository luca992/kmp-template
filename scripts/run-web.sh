#!/usr/bin/env bash
# Runs a web app, std-html unless another module is named, on the port scripts/web-port.sh gives: WEB_PORT from the
# environment, else from .env, else 8080. Any further arguments go to `./kotlin run`.
#
#   scripts/run-web.sh                 # std-html
#   scripts/run-web.sh pro-cloud-web   # any other web app
set -euo pipefail
cd "$(dirname "$0")/.."
port=$(scripts/web-port.sh)
exec ./kotlin run -m "${1:-std-html}" --port "$port" "${@:2}"
