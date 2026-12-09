#!/usr/bin/env bash
# Prints the port the web apps serve on locally: WEB_PORT from the environment, else from .env, else 8080.
set -euo pipefail
cd "$(dirname "$0")/.."
# Reads the one setting rather than sourcing .env, so the file is never run as a script.
port=${WEB_PORT:-$( (grep -E '^WEB_PORT=' .env 2>/dev/null || true) | tail -n 1 | cut -d= -f2- | tr -d '"'"'"' ')}
port=${port:-8080}
[[ "$port" =~ ^[0-9]+$ ]] || { echo "WEB_PORT must be a port number, not \"$port\"." >&2; exit 1; }
echo "$port"
