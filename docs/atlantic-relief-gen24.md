# Gen24: Atlantic highlands

Alpha13 uses Gen24 on new Alpine presets. Gen23 and earlier saved worlds stay
on their existing code paths. The implementation is constrained to the inherited
Atlantic climate, namely the Scottish and ordinary volcanic highlands. It does
not add a province or touch arid generation. Source references supplied by the
world designer show broad green valleys, rounded fractured mountains, sloped
rock ribs, grassy shelves, wet forested glens and occasional snow at high
summits. These are shape/ecology references, not copied maps.

## Implementation and safeguards

- Reuse the Alpha12 region/hydrological geometry and then apply a smooth
  climate-weighted monotone elevation profile. It lifts broad shoulders,
  rounds the highest relief, and retains ridge axes; narrow inclined rock ribs
  add coherent sub-1.35 block modulation. No imposed circular island shapes.
- Preserve water masks, existing water levels and the height of staged wet
  columns; inherited near-water grades are guarded. Region-local field
  interpolation uses world coordinates, not seams.
- Use gray native rock bands and vegetated shelves, heterogeneous heather,
  meadow, forest and taiga stands. More forest is classified in sheltered
  Highland slopes rather than covering every open highland. Snow lines are
  moderated only in the Atlantic climate.
- Preserve wet sulfur beds and volcanic core cover; a few dry thermal-rim
  materials can change because the surrounding relief and slope change.
  Volcanic land remains recognizable.
- Per-thread column caches and immutable guard raster avoid repeatedly
  rebuilding the same local water geometry. Output order and deterministic
  field sampling are unchanged.

## Measurements

Three Highland seeds 1, 12345 and 77777 and the Icelandic edge 77777 were
sampled at 8-block spacing across 1024 x 1024 block windows (16,641 samples
each). Candidate relief max changes were 16.35, 23.35, 16.35 and 16.35 blocks,
respectively. All retained water masks/stages, zero adjacent water-spill
errors, zero seam difference vs inherited geometry, and zero newly deep
coarse dry pockets. Fine local priority flood sampled 372,490 single-block
cells across ten chosen windows: zero newly enclosed >4-block dry pockets
and zero new water/spill errors. This is a targeted validation, not a proof
over all procedural seeds.

Native (chunk-fill) selectors on three Scottish windows classified forest
checks 1→307, 0→89, 17→179 out of 625 cover samples each. Grass/moss cover
stayed extensive; gray rock remains. At seed12345 (-2432, -7040) native
snow samples fell 46→5. Native volcanic edge seed77777 (-4096,-3072)
forest checks increased 0→52, gray exposed rock 65→81 and dark rock 61→64.
Seed12345 protected thermal area (-5768,-4528) retained all 711 protected
thermal material samples and 150 wet sulfur columns. Seed77777
(-2048,-2816) retained all 96 wet sulfur beds and volcanic cover 395→395;
29 dry rim materials changed among 1653 thermal-mask columns.

Cache optimization yielded byte-identical complete seed12345 A/B CSV
versus the original candidate. A warmed synthetic terrain/slope/climate
workload on two CPU threads measured 47.19→59.30ms (+25.7%) in the Scottish
window, and 35.69→42.23ms (+18.3%) in a waterfall window, compared to Gen23.
This is not a game client FPS benchmark and excludes world generation's
other stages.

Reproducer: build_alpha13_atlantic.py, AtlanticReliefAudit.java,
AtlanticNativeAudit.java, AtlanticTrapAudit.java and AtlanticBench.java
in tools/terrain-audit. The before/after diagrams are derived from measured
height and native material samples, not screenshots or artist-authored
terrain. Native server saved-block verification is a separate integration
test.

Final compatibility checks on the exact cached candidate JAR: all 1215
old-generation samples (Gen17/22/23, three seeds/five targets) byte-identical
to stock Alpha12 for height, slope, curvature, water stages, surface material,
cover, snowline and moisture. Three pure-boreal Gen23/24 windows (seed1
-1664,-2688; seed12345 -10368,-12416; seed77777 -4736,-11904) matched all
243 corresponding sample rows exactly. This validates actual non-Atlantic
generation. The mod currently has no separate desert terrain province.

The integrated server test by the release maintainer used precisely this
cached candidate and Settlements 0.3.1. Seed12345 generated 36 targeted FULL
chunks, glen/rock/woodland columns and inherited working cascade flows, then
saved and stopped cleanly. The JAR was not rebuilt after validation.
