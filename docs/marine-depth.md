# Natural World Alpha 7 (Fabric 26.3): submerged shelves and kelp

Inspired by the sill-separated basins of [Loch Etive](https://www.argyll-bute.gov.uk/sites/default/files/2023-10/Loch_Etive_ICZM_Plan_-_Introduction_Site_Description_Guide_to_using_Plan_0.pdf#page=14), and rocky shallow-water [kelp habitats](https://www.nature.scot/landscapes-and-habitats/habitat-types/coast-and-seas/marine-habitats/kelp-beds). These are shape and habitat references, not a reconstruction of a specific location or a tide model.

- New basins, lower bedding, skewed sills and short rocky backbones appear below the existing water surface. The fully submerged threshold remains passable. No new sea polygon, intertidal terrain, water stage, river bed or lake shape is made by this pass.
- Candidate geology is anchored to a jittered world cell and persistent world seed, never a region edge. It requires a continuous component of inherited sea-filled, non-hydrology cells plus a broad offshore witness. A pre-existing fjord can use its submerged, four-connected axis to reach that witness. If any dry threshold separates the axis from the sea, the fallback is rejected.
- The four corners of each eligible floor cell were originally sea-filled, not inland hydrology or a routed stream. They must already sit at least nine blocks below the original sea level. The overlay moves **only the queried bed**, after water has been assigned, and keeps it at least eight blocks underwater. It uses no write back into the water raster, and interpolated cliffs, banks and offshore area cannot turn from dry to wet or vice versa.
- Kelp grows in patchy stands on the validated rocky shelves and not in the deeper bowl. It starts only on actual sturdy natural rock below nine to twenty-six blocks of water, preflights source water in its own chunk, and leaves existing grass, seagrass, kelp, obstructions and structure-reference chunks alone. Vanilla kelp is unchanged. Kelp and stalks retain their original water fluid; they are not ordinary water blocks when comparing raw block IDs.
- The support search is intentionally conservative and bounded. It is not a world-scale proof that every coastal water cell is marine. A coastline without an accepted local witness retains its inherited floor. Presets below generation 18 do not use this overlay or marine flora.

## Reproducing the paired terrain checks

Compile Java 25 shared terrain plus Fabric overlay (using Fabric files instead of duplicate shared names), and `tools/terrain-audit/MarineDepthAudit.java`. In an **ocean-only** gen18 build based on the Alpha 6 height pipeline, this compares the exact same configured world against generation 17. On a combined Alpha 7 build, unrelated landform/river modules may independently change terrain; isolate the ocean code for the no-dry-change comparison.

```text
MarineDepthAudit square 1 3104 -2032 144 1 seed1.csv
MarineDepthAudit square 77777 4266 -1414 128 1 fjord.csv
MarineDepthAudit lake 77777 5090 1986
MarineDepthAudit lake 2026 -9302 -9382
MarineDepthAudit order 1 3040 -2032
MarineDepthAudit seams 1 3120 -1992
```

Prefix with `java -cp <compiled-classes> dev.terraalpina.terrain.` and append the command arguments. Both square windows check every block; every sample must preserve the water raster and original wet/dry status. The lake check walks each complete closed component and checks its boundary at one-block resolution; it is not merely a check of the lake centre.

Observed in ocean-only gen18:

| Seed | Window | Positive bed changes | Water raster/wet mask changes |
|---|---|---:|---:|
| 1 | (3104, −2032), 289 × 289 | 7,304 lowered, 6,244 raised | 0 / 83,521 |
| 77777 | (4266, −1414), 257 × 257 | 9,273 lowered, 5,981 raised | 0 / 66,049 |
| 77777 | Closed lake (5090, 1986) | 0 across 55,490 wet columns and 1,250 bank positions | 0 |
| 2026 | Closed lake (−9302, −9382) | 0 across 3,606 wet columns and 220 bank positions | 0 |

At seed 1 (3040, −2046), seabed Y48.44 → Y18.27 with water still at Y64. In seed 77777’s existing narrow inlet, (4273, −1420) Y52.61 → Y23.69. In the first window shallow ribs rise by up to 8.28 blocks but remain submerged. Gen18 reverse sampling order produced bit-identical heights and water at all 1,025 positions in a transect crossing region boundaries; 114 points actually sampled changed marine terrain. An explicit two-owner edge comparison found zero mismatch at all 770 points, including 258 changed seabed cells.

With the Minecraft 26.3 game/library classpath, compile and run `dev.terraalpina.minecraft.MarineFloraAudit 1 3120 -1992 152 true`. The real Minecraft BlockStates and production `getBaseColumn` supply pre-decoration substrates, under a narrow write fixture. The guard checks verified source fluid preservation, no overwrite of flowing water/seagrass/kelp, no clay planting and rollback after a rejected placement. The window had 546 eligible shelf candidates, 343 safe pre-decoration stems, and a 10-block example at (3047,45,−2135). This is not a saved game or an assertion that all these stems succeed after vanilla decorations. Test the integrated build in a fresh Fabric world for that.

For a real seed 1 comparison use basin (3040, −2032), reef kelp chunk (3080, −2088) or (3064, −2104), and for seed 77777 the wet inlet at (4266, −1414). Keep the Alpha 6 branch and Kelp's vanilla feature controls untouched.
