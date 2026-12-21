#!/usr/bin/env bash
# Starts a real dedicated server with the built jar, runs a few commands and
# fails on a crash, a mixin error or a Lifepath error in the log.
# Usage: boot_server.sh <fabric|neoforge>   (run from the repository root)
set -euo pipefail
loader="$1"
prop() { grep -E "^$1=" gradle.properties | cut -d= -f2 | tr -d '[:space:]'; }
mc=$(prop minecraft_version)
jar="$PWD/$loader/build/libs/lifepath-$(prop version)-$loader.jar"
dir=$(mktemp -d)
mkdir "$dir/mods"
cp "$jar" "$dir/mods/"
fetch() { curl -fsSL --retry 4 --retry-all-errors -o "$1" "$2"; }

if [ "$loader" = fabric ]; then
  maven=https://maven.fabricmc.net/net/fabricmc
  api=$(prop fabric_api_version)
  loader_version=$(prop loader_version)
  fetch "$dir/installer.jar" "$maven/fabric-installer/1.0.1/fabric-installer-1.0.1.jar"
  fetch "$dir/mods/fabric-api.jar" "$maven/fabric-api/fabric-api/${api/+/%2B}/fabric-api-${api/+/%2B}.jar"
  (cd "$dir" && java -jar installer.jar server -mcversion "$mc" \
    -loader "$loader_version" -downloadMinecraft)
  launch=(java -Xmx2G -jar fabric-server-launch.jar nogui)
else
  nf=$(prop neoforge_version)
  fetch "$dir/installer.jar" \
    "https://maven.neoforged.net/releases/net/neoforged/neoforge/$nf/neoforge-$nf-installer.jar"
  (cd "$dir" && java -jar installer.jar --install-server > install.log 2>&1) \
    || { tail -40 "$dir/install.log"; exit 1; }
  launch=(java -Xmx2G "@libraries/net/neoforged/neoforge/$nf/unix_args.txt" nogui)
fi

cd "$dir"
echo "eula=true" > eula.txt
printf 'online-mode=false\nlevel-type=minecraft\\:flat\nserver-port=25599\n' > server.properties
mkfifo stdin
"${launch[@]}" < stdin > server.log 2>&1 &
pid=$!
exec 3> stdin

wait_for() { # <text> <seconds>
  for _ in $(seq "$2"); do
    grep -qF "$1" server.log && return 0
    kill -0 "$pid" 2>/dev/null || break
    sleep 1
  done
  echo "::error::$loader server never logged '$1'"
  tail -80 server.log
  kill "$pid" 2>/dev/null || true
  exit 1
}

wait_for 'Done (' 240
echo 'lifepath reload' >&3
wait_for 'lifepath:engine_config' 30
echo 'stop' >&3
exec 3>&-
status=0
wait "$pid" || status=$?

grep -i 'lifepath' server.log | head -40 || true
if [ "$status" -ne 0 ] || compgen -G 'crash-reports/*' > /dev/null \
    || grep -E '/(ERROR|FATAL)\]' server.log | grep -i 'lifepath\|mixin'; then
  echo "::error::$loader server failed (exit $status)"
  tail -60 server.log
  exit 1
fi
test -f config/lifepath/general.toml
grep -qF 'profile = "standard"' config/lifepath/general.toml
echo "$loader server started, reloaded and stopped cleanly"
