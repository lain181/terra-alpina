# Alpha 18 · Fabric 26.3

Build with JDK 21 and Python 3 using tools/build_alpha18.py, the pinned Alpha17 jar and the desired output path. Presets use generation 28. Earlier serialized generations still take their previous code paths. Do not downgrade a generation 28 world.

* Remove the short MountainHeadwaters overlays in generation 28. Ordinary tributaries and spring tarns remain. Widen narrow channel cores where the valley permits.
* Drop the main river stage in steps of three blocks, lowering beds with it. RegionMap detects wet downhill lips for the existing Minecraft fluid tick scheduler. The step height is a target before other relief and coastal passes.
* Apply a branching fan with sediment islands at low ocean outlets. Near each outlet use the last roughly 440 blocks of route to determine the seaward axis. Retain steep terrain and existing lake nodes. A wet connection to the sea is intended.
* Reject candidate mega lakes overlapping the routed river valley on the flooded grid plus two surrounding rings. The earlier ocean check remains. This is a sampled exclusion, not a formal guarantee for every seed or an algorithm to route new tributaries into lakes.

## Tests

Compile tools/terrain-audit/Atlas.java and FallsAudit.java alongside the terrain source set used by the build script. Atlas writes one binary tile per region (big endian float ground, short water, byte marine passage, byte river classification). Create the output directories before running.

    Atlas 12345 -9216 -8192 16 16 8 la
    Atlas 654 -18432 9216 16 16 8 lb
    Atlas 12345 -2560 -8192 3 4 2 da
    Atlas 654 -17920 6656 3 3 2 db
    Atlas 12345 -2560 -4096 3 4 2 ca

FallsAudit scans seven 97×97 windows on seed 12345. Look for positive lip counts and drops of three blocks. Terrain tests do not simulate Minecraft fluid ticks or validate in-game rendering. For Java 21 runtime tests only, a temporary copy of pre-existing newer terrain classes was read with Java 21 class headers. The distribution retains the unchanged base class headers.

Run python tools/terrain-audit/deltas/finalcheck.py in the directory with all five tile sets. Use plots.py there for the contact sheet. The Python checks use NumPy, SciPy and Matplotlib. Island counts include only closed dry components above 4000 square blocks adjacent to the largest open water component in each delta sample. Lake connectivity includes diagonals. The river test uses 4-neighbor connectivity.
