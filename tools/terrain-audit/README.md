# Scottish Highlands: terrain preview for Fabric 26.3

Use a **new world** with a Terra Alpina generation-17 preset to compare. Updating the generator in an old save leaves previously generated chunks alone but newly generated terrain may not line up with them. No biome IDs or save schemas have been removed. The older 1.20/1.21/NeoForge paths have not been retuned by this branch.

## What changed

- Continentalness was shifted as a continuous field rather than forcing each region to meet a land quota. Multiscale temperature, moisture and coast proximity still choose provinces. The spawn core remains alpine. Sheltered glens use existing forest/grove biome holders and open out toward the treeline. These are **terrain provinces**, not four new registered biomes.
- Low Scottish forelands combine smooth shallow outwash with windy rock swells. Mountain spines keep their existing large-scale structure. On sea shelves, long bedrock bands break into islands and skerries with different silhouettes. Deep sea and wide estuaries are not filled with islands.
- Cross-valley shoulder width now grows with the relief removed by a channel. Late, broad, low reaches can accumulate a bar; where ground supports it, a separate curved distributary reaches the water rather than cutting a canal through a headland. This is a geometric approximation, not a time-evolving sediment model.
- Decorative waterfalls favour a wet upstream lip or a damp convergent hollow with a real downslope drop; they do not justify adding a wall along an entire river. Their final appearance and fluid updates require an in-game check.

## Measurements and interpretation

Run offline with Python 3 and JDK 25 on PATH or in JAVA_HOME:

```text
python tools/terrain-audit/run.py --out ../alpina-survey
python tools/terrain-audit/run.py --full --out ../alpina-survey
```

The runner compiles the Fabric terrain source overrides and the remaining shared Java classes in a temporary directory, with no external dependencies. For the old map, pass `--source-root <baseline-checkout> --no-gates` to the same runner. The full audit is CPU-intensive and takes several minutes. PNGs are data visualizations, not Minecraft screenshots.

Fixed window: five seeds, coordinates from в€’18,432 to +18,432, step 192, 186,245 cells, identical before/after. Marine climate share: **32.53% в†’ 21.99%**. Among remaining cells, the dominant alpine / Scottish / boreal / volcanic provinces were **49.13 / 21.95 / 17.68 / 11.24% в†’ 29.62 / 28.09 / 21.02 / 21.28%**. Same-province adjacency over one grid step stayed **96.22% в†’ 96.04%**. These are sample statistics, not spawn probabilities, exact water cover, or global quotas.

Across 45 controlled bank transects (matching terrain relief and river widths), p95 of the steepest cross-bank rise/run fell from **6.38 to 1.48**. This measures the carving profile, not every slope in a generated world. In three fixed terrain surveys, overlapping adjacent region samples differed by less than 0.0001 block. One 1,536 Г— 1,536 block shelf window around X в€’8704 Z в€’7680, seed 2026, went from submerged to 14 enclosed land patches of at least four 12-block cells; not an estimate of worldwide island frequency. Mainstem paths in three В±7,500 windows: 16 after vs 27 before, median sinuosity 1.185 vs 1.294. Fewer routed rivers here is a tradeoff of the changed coastline; smooth bends alone do not prove hydrological realism. Four additional distributaries intersected the windows after the change; the sampled outlet on each of three seeds was wet.

References for form, not imported maps: NASA Earth Observatory, [IcelandвЂ™s Raging Rivers](https://science.nasa.gov/earth/earth-observatory/icelands-raging-rivers-145408/); Scottish Geology Trust, [Eshaness](https://www.scottishgeologytrust.org/geology/51-best-places/eshaness-coast-shetland/); JNCC, [Caledonian forest](https://sac.jncc.gov.uk/habitat/H91C0/); [Copernicus GLO-30](https://registry.opendata.aws/copernicus-dem/). The 30 m reference windows distinguish broad low-gradient outwash (e.g. SkeiГ°arГЎrsandur median/p90 about 0.32В°/0.62В°) from cliffs on relief-dominated islands (St Kilda about 26В°/47В°). A DSM slope measured at 30 m is not a one-block slope target.

## Building the local test mod

This checkout does not contain all original Fabric 26.3 sources or a standalone Gradle recipe. `build_fabric_preview.py` is a local overlay builder, not a source-only release build. It requires the exact original 0.15.21 Scottish Highlands Fabric 26.3 JAR and the archived compiler classpath (including the locally installed game/loader libraries). It recompiles only changed project sources and replaces their associated class families, preserving the unrelated archive entries. Give it a new output file; it will not overwrite the original.

```text
python tools/terrain-audit/build_fabric_preview.py --base-jar <original.jar> --javac-args <original-compiler-args.txt> --output <new-preview.jar>
```

A successful build verifies the ZIP entry set, unchanged bytes, new classes/resources and declared Fabric entrypoints. That is not equivalent to loading a world in Minecraft. Never put this preview and the baseline JAR in the same mods directory: both have the same mod ID. No build products belong in Git.

For the second private preview add `--preview-label natural.alpha.2`. Fabric then reports `0.15.21+natural.alpha.2`; the mod ID, loader, game requirement and entrypoints stay unchanged.

### Structural coast pilot (Fabric 26.3, generation 17)

CoastalTroughs ranks coastal candidates on a 4,096-block owner grid, checks an offshore
continental run, flanking glacial relief and regional lithology, then steers a finite
trough between nearby shoulders. A site may be empty; its owner does not clip the
geometry. New shelf bedrock follows local structural fabric. Existing hard islands that already break the surface retain their roots; deeper remnants do not set the new strike.
This is a finite procedural model, not terrain erosion, measured bathymetry, or complete
world-ocean connectivity. Two adjacent cells may drain to the same basin. Earlier
generation numbers retain their former coast.

With the offline survey classes compiled, run `TroughSurvey 4 > sites.csv` in the
`dev.terraalpina.terrain` package; `TroughWaterCheck sites.csv` reads final STANDARD
region heights and water along those same finite routes. To compare a previous JAR, put
it before the survey classes on the classpath and reuse the exact same sites.csv.
`-Dterrain.trough.gates=true` checks the inundated share in the three example seeds.
`ReliefSurvey seed centerX centerZ samples step output.bin` writes actual water and
bed heights to the terrain atlas format; its marker is not a resolved biome ID.

For lake sills, `LakeSillCheck` sends known post-erosion elevation fixtures through the
actual basin builder. On a confirmed spill it narrows the bracket to the highest
closed integer surface, then rechecks the affected area/depth; an oversized basin
falls back to its original level. This does not cut arbitrary channels or guarantee
that two lakes are connected. `ShelteredWaterRegression` traverses both fixed
sea-level inland bodies, counts physically wet columns/depth, and rejects ocean labels.
A generated pre-existing alpha2 chunk is never retroactively regenerated by this mod;
use a new world when comparing two terrain versions.


### Alpha 4: tidal basins and their dry upper valleys

The bedrock trough solver measures both sides of each section independently and compares
local bed elevation to neighboring sections of the same valley. A rock spur can narrow
the open water; a lateral depression can open a pocket. The extended, rising upper
floor remains dry where it meets the adjoining valley or plain. This is relief-driven
procedural geometry, not an ice-flow, sea-current, or sediment-budget simulation.

Run `InletProfileAudit` with `-Dterrain.alpha4.gates=true` on the alpha4 JAR to
inspect exact widths on 17 common meridional sections, five dry upper cross-sections
and both axes of cache-region boundaries in the changed area. Compare alpha3 without
that flag, otherwise the new morphology check intentionally fails. Additional protected
lakes and wet/dry continuity are covered by the existing independent tests above.

For the Fabric block-palette check, compile FoothillSurfaceAudit.java against the preview
JAR and the original Minecraft/Fabric classpath, rather than the offline height-only
runner. Its arguments are seed, generation, CSV file, followed by any number of
centerX centerZ halfWidth spacing windows. Compare integer rock top, water, slope,
and selected top block in matching columns; the offline height color is not a block ID.

For a packaged local preview built with the verified baseline, pass
`--preview-label natural.alpha.4`. Its mod ID stays terra_alpina, so replace (do
not load alongside) the previous preview and compare in a new world. Already saved
chunks retain the terrain and blocks they were generated with.

Reference seed 77777: inspect the constriction near (4800, -1555), walk inland
past (4131, -1137) to the dry valley, or visit the shallow embayment at (5354, 3390).
The two coast types use different models; the latter does not claim to simulate
wave transport or to replace the substrate with sand. Seed 12345: compare the
pool at (6277, -6509) to the shallower reach at (6490, -6520). On a Scottish
slope near (-2688, 7296), seed 77777, inspect the rock/soil/grass transition itself,
not the elevation color of an atlas. High crags, snow, shores and sulfur basins
are deliberately outside the foothill mixing rule. No new biome ID is required.


TroughWaterCheck compares physical sea-connected distance with the planned centerline
below Y64 (interpolated at the first dry threshold). It requires at least 1,100 blocks
of open water and 90% of the planned tidal reach in at least 80% of these six fixed
transects. Dry upper extensions are not tidal targets. The dry-head sections have
their own InletProfileAudit assertion.


### Alpha 5: mountain ledges (Fabric 26.3, generation 17)

`python tools/terrain-audit/run.py --mountain-benches` compiles the headless terrain sources and checks five dry sites on two seeds: the 25-column footing, a short walk across a tread, its lower rock face, and overlapping samples on two region boundaries. `--no-gates` reports the preceding version without expecting it to contain the new benches. These diagnostic coordinates are not part of the production placement algorithm. For the Minecraft block/vegetation checks, run `MountainShelfAudit` with the actual game classes on the classpath; a selected tree attempt is not evidence that a trunk was placed. Inspect a fresh saved FULL chunk for that.

The preview overlays the original compatible 26.3 Fabric binary using `--preview-label natural.alpha.5`. It changes only newly generated mountain terrain and its surface in the current generation; explore a fresh world when comparing versions. It does not globally terrace heights, add vegetation to every ledge, or change the river network/cave presets. A short local ledge normally ends on the same flank rather than encircling the mountain. Orientation, dip and exposure vary between outcrops.

Reference transects (STANDARD, seed 77777): X −2686 Z 7672 and X −2532 Z 7394, around Y155 and Y138. The first 5×5 footing previously spanned 5.08 blocks of continuous height; it now spans 0.20, with a 14.5-block descent sampled further downhill. At the second, the span is 4.38 → 0.33. A fixed five-seed coastal sample is separate from these targeted mountain samples: the latter cannot infer global shelf or forest coverage.
