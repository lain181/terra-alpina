# Woodland architecture audit

The Alpha 7 Fabric features are additive `terra_alpina:*_ecology` IDs. The old Alpha 6 IDs and four existing trunk/foliage codecs retain their names and shape definitions. The same Minecraft blocks are used; no texture asset or build schematic is imported. A center trunk carries real, face-attached limbs and secondary branches. Spruce and larch use tapering, uneven tiers; pines carry open crown lobes on upturned limbs; birch has offset leaders and hanging leaf tips. The foliage placer follows each surviving limb anchor and limits leaves to six face-adjacent steps from wood. Root flares appear only above suitable dry substrate.

## Visual reference notes

- [Poh's spruce and pine studies](https://www.planetminecraft.com/project/poh-s-spruce-and-pine-pack/) and [TomOnMars's survival-friendly pines](https://www.planetminecraft.com/project/custom-spruce-pine-tree-asset-pack-survival-friendly/) informed trunk visibility, separate branch-pad silhouettes and use of vanilla materials. [Grian's tree-building demonstration](https://www.youtube.com/watch?v=3cOliXW3nYs) illustrates starting with the branch framework rather than an uninterrupted leaf shell. The geometry is original; no builds were downloaded or voxel-copied.
- The [USDA Forest Service Scots pine profile](https://research.fs.usda.gov/feis/species-reviews/pinsyl) informed the irregular, more open crown and bare stem of mature pines. The [USDA Forest Service Engelmann spruce profile](https://research.fs.usda.gov/feis/species-reviews/piceng) informed the tapered spruce silhouette. [NatureScot's birchwoods](https://www.nature.scot/landscapes-and-habitats/habitat-types/woodland-habitats/birchwood) and [treeline woodlands](https://www.nature.scot/landscapes-and-habitats/habitat-types/woodland-habitats/montane-scrub-and-treeline-woodlands) inform birch and windswept upland forms.

## Repeat the standalone geometry checks

Use JDK 21 or later (JDK 25 for the runtime mod classes). From repository root:

```sh
classes=$(mktemp -d)
javac -d "$classes" \
  mc26_3/fabric/src/main/java/dev/terraalpina/minecraft/tree/WoodlandShape.java \
  tools/woodland-audit/ShapeAudit.java
java -cp "$classes" dev.terraalpina.minecraft.tree.ShapeAudit
```

This tests deterministic shapes, root-to-wood connectivity, rank/height and width bounds, variation among instances, and six-step foliage support for 1,440 shapes across all nine forms. It does not substitute for the Fabric test in a saved world.

`compile-access.py <alpha6-mod.jar> <official-inner-server.jar> <compile-only-output-dir>` replays exactly the two constructor visibility changes listed in the base port's access widener. Put that directory before the official game on `javac`'s class path. Never package it into the mod. Fabric still applies its bundled access widener at runtime.

## Inspect the actual blocks

In a fresh flat test world on Fabric 26.3, place the following six features on separate grass platforms with the shown origins. Use `/save-all flush` (dedicated) or save and quit (client). Dry, flat test platforms remove interactions with snow, slope, neighboring crowns and structures from the geometry comparison. A zero random tick speed captures the initial foliage placement, before leaves can decay.

| Feature, prefixed `terra_alpina:` | Alpha 6 origin | Alpha 7 `_ecology` origin |
|---|---|---|
| `tower_spruce` | `16 65 16` | `16 65 48` |
| `open_pine` | `48 65 16` | `48 65 48` |
| `valley_birch` | `80 65 16` | `80 65 48` |

Using Python 3 and Pillow:

```sh
python3 tools/woodland-audit/plot.py \
  --region /path/to/level/dimensions/minecraft/overworld/region \
  --out /path/to/audit-render
```

For Minecraft saves using the older layout, point to the directory that directly contains the `.mca` terrain region files. The script outputs eye-level, side, and under-canopy comparisons with the same camera for each species pair, and `metrics.json` for actual logs, leaf distances and tree bounds. These are voxel renders of the saved game content, not client screenshots. The comparison uses one randomized specimen of each species/version; do not infer typical relative height or crown density from these six samples. `/place feature` validates loaded feature definitions, not ecological site frequency in a naturally generated world.

## Alpha 11 botanical geometry

Generation 22 selects `*_botanic`. Generations 18–21 continue using `*_ecology` and earlier generations retain their original features. Adult spruce profiles retain a narrow pyramidal shape and recurved lower limbs, pines retain a raised irregular crown, birch has a slender stem and dangling fine sprays, and mature oak has a broad spreading crown on a stout tapering stem. New growth uses solid wood at the load-bearing fork and foliage anchors, thinner vanilla species-matched fence rails on distal segments, and actual connected face states only on surviving branches. At cliffs roots that cannot touch safe terrain and their dependent side ribs are omitted. No fence is a leaf anchor. New foliage variants are appended to (not replacing) the existing codec token enum.

References for proportion/silhouette: [US Forest Service Engelmann spruce](https://research.fs.usda.gov/feis/species-reviews/piceng) gives mature heights 14–40 m and trunk diameters 38–76 cm; [Woodland Trust Scots pine](https://www.woodlandtrust.org.uk/trees-woods-and-wildlife/british-trees/a-z-of-british-trees/scots-pine) describes mature heights up to 35 m; [silver birch](https://www.woodlandtrust.org.uk/trees-woods-and-wildlife/british-trees/a-z-of-british-trees/silver-birch) describes up to 30 m and a light drooping canopy; [English oak](https://www.woodlandtrust.org.uk/trees-woods-and-wildlife/british-trees/a-z-of-british-trees/english-oak) describes 20–40 m and a broad branch-supported crown. The cubic grid limits literal diameter resolution; thicker log bundles are reserved for adult specimens and fence posts/rails approximate narrow branches, not imported meshes or exact botanical scale.

Compile `BotanicAudit.java` alongside `WoodlandShape.java` and run `dev.terraalpina.minecraft.tree.BotanicAudit`, which validates deterministic rooted geometry, leaf support without using fences, crown bounds, taper, and simulated terrain pruning. Use an isolated flat Fabric 26.3 plot and place both `*_ecology` and `*_botanic` feature keys for actual saved block comparisons.

For an actual-block Alpha 10/11 comparison, use row z16 for `_ecology` and row z48 for `_botanic`. Place tower spruce, open pine, valley birch and meadow oak at x16,48,80,112 respectively and y65; for the edge test put a `tower_spruce_botanic` at `(160,65,16)` on a grass platform beginning at x160 so one side is unsupported. Save the world and run:

```sh
python3 tools/woodland-audit/botanic_plot.py \
  --region /path/to/level/dimensions/minecraft/overworld/region \
  --out /path/to/botanic-render
```

This reconstructs the saved fence state using a narrow post and explicit model rails, verifies their horizontal connections, counts physical wood connectivity through fences, excludes fences from leaf support calculations, and renders from eye height. The randomized old/new specimens differ in height; the camera and scale for each pair are identical. These colored renders show Minecraft's actual saved blocks, not client textures.

## Alpha15 Classic Trees correction
The user's in-game close-up inspection rejected the Alpha11 botanical silhouettes. Natural placement of the eighteen modeled tree types now resolves to the same ecology feature IDs used in Alpha10 for every ecosystem generation (18+). No height field, forest stand distribution, biome choice, water, or preset generation was changed. Existing blocks in saved worlds are not rewritten; the change applies to new vegetation placement. Explicit botanic feature IDs remain available for compatibility.

Exact Alpha15 V3 overlay modifies only WoodlandTreeKeys.class and fabric.mod.json. The 365 other JAR entries are byte-identical. ClassicTreeRoutingAudit checks 494 ResourceKey cases using the real 26.3 API. ShapeAudit validates 1440 ecology shapes; ClassicShapeDigest produces identical digest on the Alpha10 source parent's and the retained Alpha15 non-botanic planner, 2810fcd2c941be4e110e79dfc890699db29469c64a4a62209aca52b217a63e72 across 1440 seeded shapes. Native Fabric 26.3 flat fresh world seed 12345 manually placed all four species on grass, ecology and botanic (8 total), saved and exited cleanly. The four restored specimens had zero fence branches, full trunk connectivity and all leaves within support range. This is placement and mapping evidence, not a full native Alpina world terrain test. The comparison image is a reconstructed rendering of the saved game blocks, not a client screenshot.
