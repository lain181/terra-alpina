# Scottish montane ecotone — Fabric 26.3 Ecosystems preset

The forest's upper edge tracks local snow potential rather than a fixed world Y.
A broad convex ridge, prevailing wind and drier soil lower it; sheltered, concave
terrain can keep broken stands higher. Forest cover tapers into sparse spruce
or windswept conifers, then hand-sized dwarf birch/juniper analogues, mixed heath
and meadow, and finally exposed ground with existing snow. This is a static
worldgen model, not an elevation-based registry change or a seasonal tick system.

Sources for the design are [NatureScot's treeline woodlands][ns-scrub] and
[mountain heath mosaic][ns-heath], the [NPS alpine vegetation brief][nps] and
the [USGS study of wind and tree limit][usgs]. The Minecraft heights are design
parameters, not measurements copied from those ecosystems.

- The new cover only runs behind `TerrainGenerator.ecosystems()` (generation
  18+). Original preset IDs and generation 17 vegetation remain compatible.
- Existing marine/inland shore plants, snow rules, geology and bedrock stay
  intact. New montane scrub needs dry, rootable soil and open space, avoids
  steep slopes and nearby structure boxes, and stays within its owning chunk.
  A short wood skeleton carries naturally decaying, adjacent leaves.
- Broader forests and original tree feature geometry are distinct parts of
  Alpha 7. Scottish trees use the ecology feature variant only for the new preset.

## Audits

`tools/terrain-audit/TreelineAudit.java` takes an optional CSV output path. It
compares two matched-elevation synthetic profiles and samples actual terrain on
five 416-by-416-block windows, step 8. The headless audit runner compiles it with
shared terrain and the Fabric terrain overrides; run
`dev.terraalpina.terrain.TreelineAudit` on those classes. This measures
suitability and probability, not placed plants.

`tools/terrain-audit/MontaneScrubAudit.java` needs the Minecraft Java 25 server
classes/libraries, the mod runtime classes, and the composed Alpha 7 overrides.
It calls the real shrub decorator on vanilla BlockStates with a small in-memory
world using actual Scottish relief and soil. It checks legacy vs ecology wood,
rooted anchors, connected nonpersistent leaves, chunk ownership, physical
water, and structure exclusions. It is not a full Minecraft server test.

[ns-scrub]: https://www.nature.scot/landscapes-and-habitats/habitat-types/woodland-habitats/montane-scrub-and-treeline-woodlands
[ns-heath]: https://www.nature.scot/landscapes-and-habitats/habitat-types/mountains-heaths-and-bogs/mountain-heath-and-montane-scrub
[nps]: https://home.nps.gov/articles/000/alpine-vegetation-resource-brief.htm
[usgs]: https://pubs.usgs.gov/pp/1782/PP1782.pdf#page=13
