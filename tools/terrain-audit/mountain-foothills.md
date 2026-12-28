# Gen19 starter massif geometry repair

The old starter terrain was preserved as pure Alpine within 1050 blocks, then given +2.5 score priority `spawnLock` over a 1050–1600 block radial band. The narrow, winner-takes-most `wBand=0.14` province crossfade cut off the already-existing glacial ridge graph within tens of blocks when the other province was lowland. Seed 1 exposed an approximately circular mountain wall. This was a real height-field defect, not simply a snow/biome boundary.

Gen19 retains the original climate/routing and the existing glacial ridge graph. Only geometric province weights in an alternate erosion solve hold on to the alpine massifs through the old cut, then taper over seed-dependent, directional foothill bands with support limited to about 3.55 km from spawn. The original, unchanged water raster remains authoritative. Subtract the baseline eroded relief from the alternate eroded relief and apply the dry-land difference subject to a conservative distance-to-water envelope. Original lake rasters, potential channel stages, coastal water and geothermal pools are included in a 640-block distance stencil. Without that envelope, raising new terrain beside a small sulfur pool created a new cliff, despite identical water masks. The envelope caps additional absolute correction by physical distance to the old wet support, smoothly starting at the bank toe. Every lattice node including the halo receives the same world-coordinate rule. High terrain receives a continuous altitude-weighted ecological province change, while native lowlands retain their climate. Existing versions through gen18 retain their old terrain.

## Reproducible checks

`MountainFoothillAudit SEED STANDARD OUTDIR all` uses real Fabric 26.3 terrain-core classes and performs a 24-block grid across ±2500 coordinates, 16 radial bearings at 1-block spacing to radius 3800, and shared-owner samples across X and Z region boundaries. The test rejects water stage, actual wet-state, wet-bed-height or added shared-owner seam differences.

Standard grid A/B results (three seeds, total 131,043 actual sampled columns):
- Water stage and wet state identical; old wet ground unchanged. Existing spawn basin unchanged.
- Seed 1, original circle annulus r1050–1800: grid-axis grade 99th percentile 3.18 → 1.84; edges with grade >2, 791 → 162; max 6.09 → 4.66. Outside old circle, new relief follows real ridges rather than a relocated circular boundary. In the 64-block sampled wet belt, max grade remained 3.63 and >2 grade edge count remained 12.
- Seed 77777: r1050–1800 max grade 3.22 unchanged, >2 edges 123 → 110. Wet belt max grade 2.00 unchanged, >2 count remains 1.
- Seed 12345: already naturally mountainous, inner and outer existing steep terrain and wet-belt grade distributions effectively unchanged.
- Seed 1 both-axis seam audit: 27,528 shared-owner comparisons, max extra difference 0.0000000; 1198 wet-stage controls, no mismatch. Grid and ray audit: 104,497 samples, 61,281 changed, 3409 wet, 0 errors.

These are terrain sampler outputs, not Minecraft client screenshots. The gen19 gate is intentional; a new world is the correct comparison.
