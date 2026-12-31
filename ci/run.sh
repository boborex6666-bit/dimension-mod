#!/usr/bin/env bash
# Takes the project page screenshots: the client test with Iris, Sodium and a shader pack.
set -uo pipefail
mkdir -p logs shots
fetch() { curl -fsSLg --retry 3 -A 'sandmaw-ci' "$@"; }
LOADER=$(fetch https://meta.fabricmc.net/v2/versions/loader | jq -r '[.[]|select(.stable)][0].version')
FAPI=$(fetch https://maven.fabricmc.net/net/fabricmc/fabric-api/fabric-api/maven-metadata.xml | grep -o '<version>[^<]*+1\.21\.11</version>' | tail -1 | sed 's/<[^>]*>//g')
API=https://api.modrinth.com/v2
Q='loaders=%5B%22fabric%22%5D&game_versions=%5B%221.21.11%22%5D'
IRIS_JSON=$(fetch "$API/project/iris/version?$Q" | jq '.[0]')
IRIS=$(echo "$IRIS_JSON" | jq -r .id)
SODIUM=$(echo "$IRIS_JSON" | jq -r '[.dependencies[]|select(.project_id=="AANobbMI" and .version_id!=null)][0].version_id // empty')
[ -n "$SODIUM" ] || SODIUM=$(fetch "$API/project/sodium/version?$Q" | jq -r '[.[]|select(.version_type=="release")][0].id')
PACK_JSON=$(fetch "$API/project/complementary-reimagined/version" | jq '[.[]|select(.date_published<"2026-03-20")][0].files[0]')
PACK=$(echo "$PACK_JSON" | jq -r .filename)
fetch -o /tmp/iris.jar "$(echo "$IRIS_JSON" | jq -r '[.files[]|select(.primary)][0].url')"
mkdir -p iris-libs && unzip -o -j /tmp/iris.jar 'META-INF/jars/*' -d iris-libs > /dev/null
rm -f iris-libs/fabric-*   # already provided, and in the wrong names for a dev run
ls iris-libs | tee logs/iris-libs.txt
RUN=build/run/clientGameTest
mkdir -p $RUN/shaderpacks $RUN/config
fetch -o "$RUN/shaderpacks/$PACK" "$(echo "$PACK_JSON" | jq -r .url)"
printf 'enableShaders=false\nshaderPack=%s\n' "$PACK" > $RUN/config/iris.properties
echo "loader=$LOADER api=$FAPI iris=$(echo "$IRIS_JSON" | jq -r .version_number) sodium=$SODIUM pack=$PACK" | tee logs/versions.txt
args=(-Ploader_version="$LOADER" -Pfabric_version="$FAPI" -Piris_version="$IRIS" -Psodium_version="$SODIUM")

# publish what there is every few minutes, so a slow render can be watched
publish() {
  rm -rf /tmp/out && mkdir -p /tmp/out && cp -r logs shots /tmp/out/ 2>/dev/null
  find build -path '*screenshots*' -name '*.png' -exec cp {} /tmp/out/shots/ \;
  (cd /tmp/out && git init -q -b ci-results-gallery && git config user.name ci && git config user.email ci@users.noreply.github.com &&
    git add -A && git commit -qm "Results for $GITHUB_SHA${1:-}" &&
    git push -qf "https://x-access-token:$TOKEN@github.com/$GITHUB_REPOSITORY" ci-results-gallery)
}
( while sleep 240; do publish " (running)"; done ) & publisher=$!

for attempt in 1 2 3; do
  timeout -k 30 9000 xvfb-run -a -s "-screen 0 1920x1080x24" gradle runClientGameTest --no-daemon "${args[@]}" > logs/client.log 2>&1
  client=$?
  grep -q 'Timeout loading world' logs/client.log || break
  echo "attempt $attempt hung loading the world" >> logs/versions.txt
done
kill $publisher 2>/dev/null
echo "client=$client" | tee logs/result.txt
publish
exit $client
