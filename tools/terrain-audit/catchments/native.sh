#!/bin/bash
set -euo pipefail
T="$(cd "$(dirname "$0")" && pwd)";W="$1";JAR="$2";S="$3";D="$4";CP=$(cat "$D/alpha8-classpath.txt");B="$D/jdk25/bin"
mkdir -p "$W/probe" "$W/mods"
"$B/javac" --release 25 -proc:none -cp "$CP:$JAR" -d "$W/probe" "$T/SurfaceProbe.java" "$T/WorldMixin.java"
cp "$T/probe.mixins.json" "$W/probe/"
echo '{"schemaVersion":1,"id":"alpina_catchment_probe","version":"1.0.0","entrypoints":{"main":["terraqa.SurfaceProbe"]},"mixins":["probe.mixins.json"],"depends":{"terra_alpina":"*"}}' > "$W/probe/fabric.mod.json"
P=data/minecraft/worldgen/world_preset/flat_all_dimensions.json
mkdir -p "$W/probe/$(dirname "$P")"
unzip -p "$JAR" data/terra_alpina/worldgen/world_preset/alpine.json > "$W/probe/$P"
"$B/jar" cf "$W/mods/qa.jar" -C "$W/probe" .
cp "$D/fabric-api.jar" "$D/gametest.jar" "$JAR" "$W/mods/"
L=$(echo "$CP"|tr : '\n'|grep -v -e 'fabric-api-unpacked' -e 'fabric-api.jar'|paste -sd:)
cd "$W"
timeout 480 "$B/java" -Dterra.test.seed="$S" -Xms210m -Xmx1400m -XX:ActiveProcessorCount=2 -Dfabric-api.gametest -cp "$L" net.fabricmc.loader.impl.launch.knot.KnotServer nogui > qa.log 2>&1
grep -F "ALPINA-CHECK SUCCESS native seed=$S AlpinaChunkGenerator 96 columns" qa.log
if grep -q 'ALPINA-CHECK ERROR' qa.log; then exit 1; fi
