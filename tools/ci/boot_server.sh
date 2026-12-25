#!/usr/bin/env bash
# Starts a real dedicated server with the built jar, runs a few commands and
# fails on a crash, a mixin error or a Lifepath error in the log.
# Usage: boot_server.sh <fabric|forge|neoforge> [loader version]
# (run from the repository root). NeoForge for 1.20.1 is the 47.1.x fork of
# Forge; the Forge jar runs on it.
# CLIENT_TEST=1 (fabric only) also joins with a real client: client_test.py.
set -euo pipefail
loader="$1"
prop() { grep -E "^$1=" gradle.properties | cut -d= -f2 | tr -d '[:space:]'; }
mc=$(prop minecraft_version)
build=$([ "$loader" = fabric ] && echo fabric || echo forge)
jar="$PWD/$build/build/libs/lifepath-$(prop version)+mc$mc-$build.jar"
repo="$PWD"
dir=$(mktemp -d)
mkdir "$dir/mods"
cp "$jar" "$dir/mods/"
fetch() { curl -fsSL --retry 4 --retry-all-errors -o "$1" "$2"; }
# Minecraft 1.20.1 is played on Java 17: use it where the runner has it.
java="${JAVA_HOME_17_X64:+$JAVA_HOME_17_X64/bin/}java"

if [ "$loader" = fabric ]; then
  maven=https://maven.fabricmc.net/net/fabricmc
  api=$(prop fabric_api_version)
  loader_version=${2:-$(prop loader_version)}
  fetch "$dir/installer.jar" "$maven/fabric-installer/1.0.1/fabric-installer-1.0.1.jar"
  fetch "$dir/mods/fabric-api.jar" "$maven/fabric-api/fabric-api/${api/+/%2B}/fabric-api-${api/+/%2B}.jar"
  (cd "$dir" && "$java" -jar installer.jar server -mcversion "$mc" \
    -loader "$loader_version" -downloadMinecraft)
  launch=("$java" -Xmx2G -jar fabric-server-launch.jar nogui)
else
  loader_version=${2:-$(prop forge_version)}
  case "$loader" in
    forge) maven=https://maven.minecraftforge.net group=minecraftforge ;;
    neoforge) maven=https://maven.neoforged.net/releases group=neoforged ;;
  esac
  full="$mc-$loader_version"
  fetch "$dir/installer.jar" "$maven/net/$group/forge/$full/forge-$full-installer.jar"
  (cd "$dir" && "$java" -jar installer.jar --installServer > install.log 2>&1) \
    || { tail -40 "$dir/install.log"; exit 1; }
  launch=("$java" -Xmx2G "@libraries/net/$group/forge/$full/unix_args.txt" nogui)
fi

cd "$dir"
echo "eula=true" > eula.txt
printf 'online-mode=false\nlevel-type=minecraft\\:flat\nserver-port=25599\nspawn-protection=0\nenable-rcon=true\nrcon.port=25598\nrcon.password=lifepath-test\n' > server.properties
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
  echo "::error::$loader $loader_version server never logged '$1'"
  tail -80 server.log
  kill "$pid" 2>/dev/null || true
  exit 1
}

wait_for 'Done (' 240
# Loads a mob and the player attributes on top of what the start covered.
echo 'summon zombie 0 -60 0' >&3
wait_for 'Summoned new Zombie' 30
echo 'lifepath reload' >&3
wait_for 'lifepath:engine_config' 30

if [ -n "${CLIENT_TEST:-}" ]; then
  mkdir client-test
  cd client-test
  export DISPLAY=:97 LIBGL_ALWAYS_SOFTWARE=1
  Xvfb "$DISPLAY" -screen 0 1280x720x24 > /dev/null 2>&1 &
  xvfb=$!
  for _ in $(seq 50); do [ -S "/tmp/.X11-unix/X${DISPLAY#:}" ] && break; sleep 0.2; done
  # A test display has no window manager to give the window focus.
  mkdir -p "$repo/fabric/run-prod-client"
  printf 'pauseOnLostFocus:false\nonboardAccessibility:false\nskipMultiplayerWarning:true\ntutorialStep:none\n' \
    > "$repo/fabric/run-prod-client/options.txt"
  # The jar as players run it, with the names Fabric uses, not a dev client.
  "$repo/gradlew" -p "$repo" :fabric:prodClient --console=plain > client.log 2>&1 &
  client=$!
  result=0
  /usr/bin/python3 "$repo/tools/ci/client_test.py" Fabi 25598 lifepath-test \
    lifepath:player.block_interaction_range,lifepath:player.entity_interaction_range,lifepath:generic.gravity \
    || result=$?
  # Before the client is stopped: its own shutdown is not part of the test.
  if grep -E '/(ERROR|FATAL)\]' client.log | grep -i 'lifepath\|mixin'; then result=1; fi
  kill "$client" 2>/dev/null || true
  wait "$client" 2>/dev/null || true
  kill "$xvfb"
  mkdir -p "$repo/build/client-test"
  find . -maxdepth 1 -name '*.png' -exec cp {} "$repo/build/client-test/" \;
  cp client.log "$repo/build/client-test/" || true
  if [ "$result" -ne 0 ]; then
    echo "::error::the $loader client test failed"
    tail -60 client.log
    kill "$pid"
    exit 1
  fi
  cd ..
fi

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
grep -qF 'loaded 536 ability definition(s)' server.log
echo "$loader $loader_version server started, reloaded and stopped cleanly"
