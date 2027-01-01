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
mkdir -p server/mods dist
JAR=build/libs/sandmaw-1.3.0.jar
cp $JAR dist/ && cp $JAR server/mods/
fetch -o server/mods/fabric-api.jar "https://maven.fabricmc.net/net/fabricmc/fabric-api/fabric-api/$FAPI/fabric-api-$FAPI.jar"
fetch -o server/launch.jar "https://meta.fabricmc.net/v2/versions/loader/1.21.11/$LOADER/$INSTALLER/server/jar"
cd server
echo eula=true > eula.txt
printf 'online-mode=false\nmax-tick-time=-1\n' > server.properties
timeout -k 30 420 java -Xmx3G -Dsandmaw.test=true -jar launch.jar nogui > ../logs/with-mod.log 2>&1
rm mods/sandmaw-1.3.0.jar
(sleep 120; echo stop) | timeout -k 30 300 java -Xmx3G -jar launch.jar nogui > ../logs/without-mod.log 2>&1
cd ..
# If world loading hangs, record what every thread was doing, then try again.
watch() {
  while sleep 5; do
    if [ "$(grep -c 'World loading finished' logs/client.log 2>/dev/null)" -gt 500 ]; then
      for pid in $(pgrep -f devlaunchinjector); do echo "== pid $pid"; jcmd "$pid" Thread.print -l; done > "logs/threads-$1.txt" 2>&1
      return
    fi
  done
}
for attempt in 1 2 3 4 5 6; do
  watch $attempt & watcher=$!
  timeout -k 30 1200 xvfb-run -a -s "-screen 0 1600x900x24" gradle runClientGameTest --no-daemon \
    -Ploader_version="$LOADER" -Pfabric_version="$FAPI" > logs/client.log 2>&1
  client=$?
  kill $watcher 2>/dev/null
  grep -qE 'Timeout loading world|Network synchronizer in invalid state' logs/client.log || break
  cp logs/client.log "logs/client-hung-$attempt.log"
  echo "attempt $attempt stopped by the test harness" >> logs/versions.txt
done
mkdir -p shots && find build -path '*screenshots*' -name '*.png' -exec cp {} shots/ \;
echo "client=$client" | tee logs/client-result.txt
fail=0
[ $client = 0 ] || fail=1
grep -q 'SELFTEST FAIL' logs/client.log && fail=1
grep -qE 'Missing textures|Unable to (load|bake) model|Exception loading blockstate' logs/client.log && fail=1
grep -q 'SELFTEST DONE' logs/with-mod.log || fail=1
grep -q 'SELFTEST FAIL' logs/with-mod.log && fail=1
grep -qE '/ERROR\]|Command failed|Exception' logs/with-mod.log && fail=1
grep -q 'Done (' logs/without-mod.log || fail=1
echo "result=$fail" | tee logs/result.txt
exit $fail
