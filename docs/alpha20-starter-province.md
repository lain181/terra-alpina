# Alpha20: the alpine country at spawn

**Minecraft 26.3 / Fabric; generation 29.** Replace the old Alpina JAR rather than installing both. Select a Terra Alpina preset **when creating a new world**. Six Terra Alpina presets now encode generator 29. Older saves (including saved Gen28) keep their serialized generator, even for newly visited chunks; no old blocks, structures, trees, caves or builds are migrated or rewritten. Vanilla presets are intentionally unaffected.

## Why a disc appeared
* The old home-region boost used distance to the world origin: 100% inside radius 1050, then zero at 1600. Its 2.5-point climate bonus went into a winner-takes-most solver with just 0.14 units of crossfade, squeezing the actual transition into a thin contour on some seeds. Seed 654 naturally remains mostly Alpine there, so it is **not** a good example of the failure.
* A second, dry-ground-only annular foothill pass could round off the elevation but did not change the tree/biome boundary. Some near-spawn vegetation shortcuts also used the old radial mask.

## What's different
Gen29 measures distance to three overlapping valley arms with seed-dependent direction, lengths, side, width, and bend. Their smooth union is lightly warped at two scales. The compact influence is folded into the *finished* natural geographic weights instead of increasing a raw competition score. The core is Alpine, while natural Alpine terrain outside the patch can continue without any border. Maritime relief, terrain detail and ecological palettes read the same province model. Discrete biome IDs transition in blocks of woodland/meadow according to coherent stand noise, slope and canopy exposure. There is no compulsory biome switch at a prescribed distance.

Gen29 does not run the old second, dry-only foothill solve. It does not globally smooth the DEM or touch existing large-lake and river-routing code. Per-thread memoization is bounded and keyed by exact 64-bit seed and coordinates, not loaded chunks. No chunk tickets, live world reads, world scans or asynchronous jobs are introduced. The former stronghold *concentric rings* are unrelated and are untouched.

## Numbers
The input release was the exact Alpha19 JAR, SHA-256 `368aa3b2dd275ecef736c0475846a61e1db5aa464e8c65bf5e560bd6725003e3`. Source base: `1f4620b85e9940a06b5c628195d2f794eaa1bfa1`.

| Seed 1; 144 rays, step 8 | Alpha19 Gen28 | Alpha20 Gen29 |
|---|---:|---:|
| Closest and farthest 50% Alpine point (blocks from origin) | 1472–1512 | 912–2952 |
| Median width, 90% to 10% Alpine | 56 blocks | 776 blocks |
| Largest single-step province-weight change within 600–2600 blocks | 0.239 | 0.016 |
| Ground height at (0, 0) | 74.0733 | 74.0733 |
| Highest terrain sampled in the 6144 × 6144 map | 516.34 | 506.53 |

* Twelve seeds were exercised: 654, 88599380, 12345, 486, 42, 1, 11, 0, −989, 9982863, 9057 and 31415. Pure Alpine center checked per 4 blocks on [−96,96]². At every point the four climate weights sum to 1. Repeated cross-seed sampling checked deterministic retrieval. The reported threshold bounds for each seed include rays that reach 10% Alpine by radius 5000. All 144 reached it on seed 1.
* The paired 6144 × 6144 map uses the **actual final terrain** at 147456 grid points/side, spacing 16 blocks (not every block). Every baseline tile sampled directly from the original Alpha19 JAR was byte-for-byte identical to the Gen28 path in the new JAR: height, water stage, and the four rounded ecological weights. The climate colors are geographic weights, *not the literal Minecraft biome ID*. Water is the real wet footprint in those samples. It is a topographic map, not a client screenshot.
* Clean official Minecraft 26.3 + Fabric GameTest worlds ran to FULL in both exact JARs (seed 1, preset terra_alpina:alpine). Six chunk locations and 96 quart-column samples per build; stored heights, block states, registry biome IDs and persisted status. All sixteen origin-chunk rows match exactly. The old abrupt palette switches at X≈1408..1472, Z≈304..320 are now mixed stands; see raw surface TSVs. Vanilla biome IDs are categorical, never interpolated.
* Two pinned connected giant lakes retain **identical sampled wet coordinates, per-column double terrain heights, and water stage**, on original Alpha19 Gen28, updated JAR Gen28, and updated JAR Gen29. 16-block flood grid: seed 12345 X−5968 Z−6304, water Y140, 29404 wet samples (~7.53M blocks²); seed 654 X−13856 Z13088, water Y77, 36010 samples (~9.22M blocks²). That is a regression test at named locations, not a claim that every shore on every seed will be identical.
* Scope: the old arbitrary radial starter border. The tests do not certify Chunky, other mods, every seed, or all versions of Minecraft. No renderer textures, proprietary game files, caches, worlds, or downloaded schematics are redistributed in this update.

## Build and reproduce
JDK 25 and Python 3:
```sh
python3 tools/build_alpha20.py /path/to/Terra-Alpina-Alpha19-Fabric-26.3.jar Alpha20.jar --javac "$JAVA_HOME/bin/javac"
```
The portable source snapshot does not contain a complete independent Fabric 26.3 Gradle project. The release builder therefore compiles new terrain sources against the SHA-256-pinned original release; stretches a single checked Gen28→29 inlined codec constant in its exact existing bytecode (matching the source edit), and updates the six verified preset resources and version. 388 untouched JAR entries are identical. Two independent runs produced the same JAR: 833117 bytes, SHA-256 `d135e9dd27b4894c2ddfff043804c0008ce95c5bbc36190f6fd682556fbbc06e`.

Pure-Java tests (`$NEW` and `$OLD` are absolute paths to the respective JARs):
```sh
T=tools/terrain-audit/catchments
mkdir -p qa/classes qa/actual28 qa/actual29 qa/actual19
"$JAVA_HOME/bin/javac" --release 25 -proc:none -cp "$NEW" -d qa/classes "$T/CatchmentAudit.java" "$T/TerrainTransect.java" "$T/WaterAndLegacy.java"
F=dev.terraalpina.terrain
"$JAVA_HOME/bin/java" -cp "$NEW:qa/classes" "$F.CatchmentAudit" qa > qa/climate.txt
"$JAVA_HOME/bin/java" -cp "$OLD:qa/classes" "$F.TerrainTransect" 28 1 3072 16 qa/actual19 STANDARD
"$JAVA_HOME/bin/java" -cp "$NEW:qa/classes" "$F.TerrainTransect" 28 1 3072 16 qa/actual28 STANDARD
"$JAVA_HOME/bin/java" -cp "$NEW:qa/classes" "$F.TerrainTransect" 29 1 3072 16 qa/actual29 STANDARD
diff -qr qa/actual19 qa/actual28
python3 "$T/compare_maps.py" qa seed1-before-after.jpg
"$JAVA_HOME/bin/java" -cp "$OLD:qa/classes" "$F.WaterAndLegacy" 28
"$JAVA_HOME/bin/java" -cp "$NEW:qa/classes" "$F.WaterAndLegacy" 28
"$JAVA_HOME/bin/java" -cp "$NEW:qa/classes" "$F.WaterAndLegacy" 29
```
Rendering requires Python Pillow, NumPy, SciPy and DejaVu Sans. For native probes use `bash tools/terrain-audit/catchments/native.sh ABS_CLEAN_DIR ABS_MOD_JAR 1 ABS_DEPS_DIR`. The dependency directory uses the archive bootstrap layout: JDK binaries in jdk25/bin, fabric-api.jar, gametest.jar, and an absolute colon-separated server/loader/API classpath in alpha8-classpath.txt (see existing terrain-audit utilities). The game test fixture overrides the usual flat preset with the Alpine data and checks that the server is actually using AlpinaChunkGenerator. It does not modify the finished mod or any player's save.
