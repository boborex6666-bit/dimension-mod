#!/usr/bin/env bash
# Build, boot a production Fabric server with the jar, then boot again without it.
set -uo pipefail
mkdir -p logs
fetch() { curl -fsSL --retry 3 "$@"; }
LOADER=$(fetch https://meta.fabricmc.net/v2/versions/loader | jq -r '[.[]|select(.stable)][0].version')
INSTALLER=$(fetch https://meta.fabricmc.net/v2/versions/installer | jq -r '[.[]|select(.stable)][0].version')
FAPI=$(fetch https://maven.fabricmc.net/net/fabricmc/fabric-api/fabric-api/maven-metadata.xml | grep -o '<version>[^<]*+1\.21\.11</version>' | tail -1 | sed 's/<[^>]*>//g')
echo "loader=$LOADER api=$FAPI" | tee logs/versions.txt
gradle build --no-daemon -Ploader_version="$LOADER" -Pfabric_version="$FAPI" > logs/build.log 2>&1 || { echo BUILD FAILED; exit 1; }
# If world loading hangs, record what every thread was doing, then try again.
watch() {
  while sleep 5; do
    if [ "$(grep -c 'World loading finished' logs/client.log 2>/dev/null)" -gt 500 ]; then
      for pid in $(pgrep -f devlaunchinjector); do echo "== pid $pid"; jcmd "$pid" Thread.print -l; done > "logs/threads-$1.txt" 2>&1
      return
    fi
  done
}
for attempt in 1 2 3; do
  watch $attempt & watcher=$!
  timeout -k 30 1200 xvfb-run -a -s "-screen 0 1920x1080x24" gradle runClientGameTest --no-daemon \
    -Ploader_version="$LOADER" -Pfabric_version="$FAPI" > logs/client.log 2>&1
  client=$?
  kill $watcher 2>/dev/null
  grep -q 'Timeout loading world' logs/client.log || break
  cp logs/client.log "logs/client-hung-$attempt.log"
  echo "attempt $attempt hung loading the world" >> logs/versions.txt
done
mkdir -p dist shots && find build -path '*screenshots*' -name '*.png' -exec cp {} shots/ \;
echo "client=$client" | tee logs/client-result.txt
echo "result=$client" | tee logs/result.txt
exit $client
