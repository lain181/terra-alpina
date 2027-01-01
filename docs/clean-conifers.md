# Clean conifers • Fabric 26.3

Current (generation >= 22) spruce choices now grow with a single living leader and **no side logs or fence branches**. The understory silhouette is one or two upright spruce-fence posts, a column of vertical spruce logs hidden by foliage, and a 2–4 block, entirely leaf-made terminal shoot. The crown uses real spruce leaves, never permanent leaves: felling the tree still lets it decay.

* Seven feature IDs: alpine_spruce_clean, branched_spruce_clean, dense_spruce_clean, young_spruce_clean, tower_spruce_clean, windswept_conifer_clean, and slope_conifer_clean.
* Existing stand selection, relative density and age, terrain heights, water, biome noise, and player-built or already generated trees are untouched. Natural replacements appear only where new chunks are decorated.
* Ridge/open/crowned **pine**, as well as birches, larches and broadleaves, keep the accepted classic forms; everything before generation 22 keeps its original route. Old configured features continue to resolve.
* Seven styles use 13 hand-shaped foliage masks including a second juvenile scale of one design, not an oversized noise cone. Rotations, reflections, native heights and donor shapes vary by stand; regular forest spruces favor broad lower whorls. A six-face flood from placed wood samples only permitted voxels; blocked solid blocks are not traversed, and no leaf is set persistent.

## Attribution and reproducibility

The original 12 author builds come from [MineHackers' Orchard](https://github.com/genkii/orchard/tree/2da5eaa20a601ca17eeb28868d8953c1ef111cea/orchard-config/nbt) and [sijmen_v_b's WorldPainter Trees](https://github.com/sijmenvb/worldpainter-trees/tree/9c3a6f54cc488c58d08ffc2fc84a95777c6cc3a4/spruce). The converter takes actual leaf occupancy, removes the original wood/decorations, scales broad specimens, shortens pendant lower layers and repairs minimal internal foliage bridges. The 13th mask is a second scale, **not** a thirteenth distinct original. Both complete MIT license notices, copyrights and references are included in third_party/clean_conifers/ inside the mod. Minecraft assets are not redistributed.

Regenerate the static CleanConiferTemplates.java with tools/woodland-audit/clean_templates.py ORCHARD_REPO WORLDPAINTER_REPO OUTPUT_JAVA. The utility checks each source revision.

To build the standalone correction, use the exact classic fixture (SHA-256 1049be7bec03ef00d6602662e0fcbca6d21f1d9ccd416503cd9a83dae8647757), JDK 25, official 26.3 dependencies, and the generated compile-only headers as documented in tools/woodland-audit/compile-access.py:

    python tools/woodland-audit/build_clean_conifers.py --base-jar CLASSIC.jar --classpath-file classpath.txt --javac jdk25/bin/javac --access-headers build/headers --output CleanConifers.jar

The overlay is reproducible (fixed timestamps for overrides). For this standalone revision two separate runs produced identical bytes: 347b7def99f24a50c16fc59c792bee8a9f74b0cfabc1979bd5ccafe47d238047. An integrated build including later cave changes will have a different manifest/hash.

## Checks

* CleanConiferAudit.java: 1,344 seeded profiles across all 7 kinds and heights 7–48, 2,932 distinct transformed slice encodings, 44,015 individual leaf voxels; no disconnected leaf tips.
* Native key routing: 494 checks in real 26.3 source types, every documented spruce/pine generation boundary. The historic shape fixture still returns 2810fcd2c941be4e110e79dfc890699db29469c64a4a62209aca52b217a63e72 for the original 1,440 classic shapes.
* CombinedEcosystemTerrainProbe 1 26 returned byte-identical height-bit-pattern/water measurements across 24,709 columns (forest, corrie, river, sea, coast) on the baseline and new jars. SHA-256 of both CSVs: b9bbe0e79020d7d9f0bdb740c23ec131fc4f3c42afadd30fb654865b476a17fb.
* clean_native.py uses real 26.3 + Fabric Loader/API to place 27 separated specimens/controls and 8 neighboring specimens in a flat world. Every configured feature placed, saved and exited cleanly. clean_saved.py independently read saved blockstates for the 14 isolated new trees: 3,617 leaves, all naturally supported, no distance-7 states, no lateral wood, no fence rails, no floating wood, 0 uncovered side faces on full-sized log blocks. Use /place feature terra_alpina:dense_spruce_clean to place another. The field sheets are player-eye **reconstructions of saved blocks**, not screenshots from a running graphical client.
* clean_showcase.py NATIVE_RUN gallery.zip packages only the freshly generated test save; opening it leads to a creative spawn facing the eight-tree grove at X103 Y65 Z138. No player files, tools or game binaries are part of that archive.
