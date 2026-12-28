# Floodplains: older channels under today's forest

Only the Fabric 26.3 ecosystem generation (generation 18) uses the new pass.
The routed river and its water surface are left alone. On the sheltered inside
of a low-gradient, unconfined bend, the existing dry floodplain can preserve a
shallow curved depression from an earlier river course. An occasional second
swale is offset farther into the bend. These are dry relics and damp hollows,
not extra flowing channels or new oxbow lakes. Main channels, salt water,
highland tarns, geothermal basins and steep sides are not targeted.

The pass runs **after** the original lake and river water masks. It cuts at
most four blocks from the height lattice and never cuts below Y68 or local
river stage plus 3.6. A two-node guard around all wet nodes keeps water-bearing
interpolation cells untouched. Reads for slope/guards use the original grid;
a preceding mutation cannot alter another node's eligibility. Region halo
checks ensure the overlapping reconstruction does not introduce edges.

The decoration pass places small, coherent pockets of grasses, ferns, and moss
only on low dry soil in the same kind of bends. It leaves out protected
structure boxes and never overwrites an occupied block, wet cell, or ground
block. This is a static analogue of floodplain succession, not a water or
vegetation simulation at runtime.

### Where to look

- Seed `12345`, around X `6301`, Z `-6461`, and X `2651`, Z `-3911`.
- Seed `77777`, around X `7095`, Z `-5545`.

`tools/terrain-audit/FloodplainMosaicAudit.java` compares actual generated
Fabric terrain columns in generation 17 and a generation-18 build with only
the floodplain pass changed. Run it with a seed (`12345`, `77777`, `2026`) and
quality (`STANDARD` or `HIGH`) on the compiled terrain classpath. It checks dry
relief, exact water stages and beds, protected coastal/closed-lake controls,
and paired region-edge coordinates. In a combined generation-18 build the
independent ocean-depth pilot is expected to change sea beds; audit that
separately rather than counting a deep-ocean pilot as a floodplain mutation.

### Reference landforms

- [NatureScot, how rivers and burns work](https://www.nature.scot/landforms-and-geology/scotlands-rocks-landforms-and-soils/landforms/rivers/how-rivers-and-burns-work): outer-bend erosion, deposits on low floodplains, and bars/pools by reach type.
- [NatureScot, Glen Feshie protected-site fluvial citation](https://www.nature.scot/sites/default/files/site-special-scientific-interest/1361/sssi-citation.pdf): active floodplain and periodically occupied channels in a Scottish glen.
- [South Carolina DNR, Lynches River guide, geomorphology](https://www.dnr.sc.gov/assets/maps/LynchesRiverGuideLowRes.pdf#page=22): curved scroll ridges and swales from inward point-bar growth. The geometry is the reference, not its plant species.
- [NatureScot, Cairngorms conservation advice](https://www.nature.scot/sites/default/files/special-area-conservation/8274/conservation-advice-package.pdf#page=5): Scots floodplain woods and open earlier-successional wetland mosaics.

True inundated cut-offs and steep cascade reaches need a separate hydraulic
pass (and routing tests). They are not emulated with disconnected water pools.
