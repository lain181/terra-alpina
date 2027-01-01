#!/usr/bin/env bash
# (deps with official 26.3 server + Fabric API/loader/GameTest + jdk25; tested candidate; fresh private directory)
set -euo pipefail
D="$(realpath "$1")"; M="$(realpath "$2")"; NEW="$(realpath -m "$3")"; DIR="$(cd "$(dirname "$0")"&&pwd)"
test ! -e "$NEW";mkdir -p "$NEW/classes" "$NEW/world/mods"
CP="$(cat "$D/alpha8-classpath.txt")";J="$D/jdk25/bin"
"$J/javac" --release 25 -proc:none -cp "$CP" -d "$NEW/classes" "$DIR/ForestProbe.java" "$DIR/BenchTrees.java"
"$J/jar" cf "$NEW/world/mods/forest-test-fixture.jar" -C "$NEW/classes" . -C "$DIR" fabric.mod.json
cp "$M" "$D/fabric-api.jar" "$D/gametest.jar" "$NEW/world/mods/"
L="$(echo "$CP"|tr ':' '\n'|grep -v -e fabric-api-unpacked -e fabric-api.jar|paste -sd:)"
cd "$NEW/world"
"$J/java" -Dforest.bench="${BENCH:-false}" -Dforest.baseline="${BASELINE:-false}" -Xms256m -Xmx1000m -XX:ActiveProcessorCount=2 -Dfabric-api.gametest -cp "$L" net.fabricmc.loader.impl.launch.knot.KnotServer nogui >qa.log 2>&1 || { grep -E 'FOREST PROBE|AssertionError|Game test server|ERROR' qa.log; exit 1; }
grep 'FOREST PROBE PASS native placements=' qa.log
