#!/usr/bin/env bash
# Writes an IntelliJ run configuration "<app> on WEB_PORT" for each web app in project.yaml, which serves it on the
# port scripts/web-port.sh gives (WEB_PORT from the environment or .env). They live in .idea/runConfigurations, which
# isn't committed, and IntelliJ reloads them while open. Run this again after changing WEB_PORT.
set -euo pipefail
cd "$(dirname "$0")/.."
port=$(scripts/web-port.sh)
mkdir -p .idea/runConfigurations
for module in $(grep -oE 'apps/[^/]+/[^/]+-(web|html)$' project.yaml | xargs -n 1 basename); do
    # The Kotlin Toolchain plugin keeps a configuration's command line, flags included, in its `command` option.
    cat > ".idea/runConfigurations/${module//-/_}_on_WEB_PORT.xml" <<CONFIGURATION
<component name="ProjectRunConfigurationManager">
  <configuration default="false" name="$module on WEB_PORT" type="Amper.Run">
    <option name="command" value="run --port $port" />
    <EXTENSION ID="amper.run.common">
      <option name="module" value="$module" />
    </EXTENSION>
    <method v="2" />
  </configuration>
</component>
CONFIGURATION
done
echo "In IntelliJ, run \"<app> on WEB_PORT\" to serve a web app on port $port."
