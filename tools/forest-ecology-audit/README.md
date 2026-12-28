# Woodland succession and deadwood audit (Fabric 26.3, generation 18)

Alpina's new forest layer is a still frame of succession, not a simulator: a seed-deterministic 97–245 block cohort field controls the age mix, small warped openings make groups of existing tree candidates disappear, regeneration favours young conifers around the edges, and wide-crowned elders reserve a local stem slot. It does not paint forests into an existing open field, replace a non-conifer palette, or push mature forests into the treeline. A small subset of accepted old conifer positions become bare, broken snags. Fallen stems are a single coherent axis-aligned line with at least three ground contacts, a stripped end and optional moss, tested as one local run before placement. They have no per-block lottery that could leave hanging fragments. Wet ground, shorelines, occupied block air, and structure margins are rejected. Living tree builders still have their own collision checks. Humid/sheltered clusters add moss, forest litter or ferns only on eligible forest floor, below treeline; no terrain mutation. `ecosystems()` gates this layer and new tree feature IDs; older worlds retain original feature choices and old decorative logs.

Ecological references (inspiration, not quantitative claims about Minecraft):

- Kuuluvainen & Aakala, [Natural forest dynamics in boreal Fennoscandia](https://silvafennica.fi/article/73/select): stand, cohort, patch and gap scales; gap dynamics common in spruce, cohort dynamics in pine.
- [Long-term old-growth Norway spruce observations](https://pmc.ncbi.nlm.nih.gov/articles/PMC5756830/): gap edges, storm-broken old trees and local coarse woody debris in a patchy forest.
- [NatureScot, Caledonian pinewood](https://www.nature.scot/landscapes-and-habitats/habitat-types/woodland-habitats/caledonian-pinewood): mixed canopies, old trees and dead wood.

## Tests

Compile both tests with JDK 25 and the integrated Fabric port, exact same server dependencies as the mod, and the compiled forest classes first on the classpath. Neither test launches a server or writes a game world.

```sh
# CP contains integrated mod classes/JAR and MC26.3 libraries for ForestPlacementCheck
javac -cp "$CP" -d /tmp/alpina-forest-check tools/forest-ecology-audit/*.java
java -cp "/tmp/alpina-forest-check:$CP" dev.terraalpina.minecraft.ForestEcologyCheck
java -cp "/tmp/alpina-forest-check:$CP" dev.terraalpina.minecraft.ForestPlacementCheck
```

`ForestEcologyCheck 1 1536 -512 /tmp/forest.csv` optionally samples the actual generation-17 height and water lattice while exercising the generation-18 stand selector. The CSV estimates potential tree stems under a simplified placement baseline; it is not vanilla/full decorated-world output and does not infer a game's material or realised tree counts. `ForestPlacementCheck` exercises actual Minecraft block states in a bounded in-memory level: a connected dry log, axis, moss, terminal weatherwood, exactly matching reversed neighbouring-chunk operations, water and structure exclusion, occupied-block checks and a connected broken snag. Forest-wide chunk order and realized density should also be checked in a full Fabric instance, since resources and tree collision/decor layers are not emulated.
