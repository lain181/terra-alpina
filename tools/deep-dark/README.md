# Deep Dark in Terra Alpina (Fabric, Minecraft Java 26.3)

This is the real **`minecraft:deep_dark`**, not a custom look-alike nor a scattered
carpet of sculk blocks. The old underground palette could not return that biome.
Five new-world presets opt in at `biome_source.regions.underground.deep_dark`.
Alpine Caves Off deliberately does not. An old world whose saved generator omits
this optional key retains its earlier underground palette, even in new chunks.
No chunk regeneration, retrogen or conversion is performed.

* Seeded two-scale noise plus land height defines broad connected geological lenses.
  The cross-section tapers vertically, favouring hills and mountain roots. Deep
  Dark can be sampled only at quart centres from Y -52 to -10, under at least
  48 blocks of cover, never in shallow coast/seabed or above water. As in vanilla,
  biomes describe a volume of air **and rock**; a biome locator alone does not
  promise a walkable cave at the coordinate.
* The biome is registered in the cached chunk and point/structure query paths.
  Ground blocks, carvers, terrain height, lakes and fluids are untouched.
  Reduced and Vanilla retain *their own* carvers: no extra cave is forced.
  Native biome features plant veins, spread sculk and grow the functioning
  blocks that belong to a Deep Dark; the mod does not place a warden by command.
* The actual vanilla biome matches `#minecraft:has_structure/ancient_city` and
  the default `-27` start-height range overlaps it. Vanilla decides whether an
  ancient city fits its independent placement grid. Not every pocket has a city.
* Intended for the **Fabric 26.3** branch only. No claim about NeoForge/older loaders.

## Build
This recovered repo is not a self-contained Gradle project. Work from its
documented immutable Alpha15 ClassicTrees base (SHA-256
`1049be7bec03ef00d6602662e0fcbca6d21f1d9ccd416503cd9a83dae8647757`)
and locally supplied official 26.3 libraries/JDK25. Do not feed a different JAR:
that would silently risk an older tree/terrain patch being repackaged.

    python tools/deep-dark/build.py --base-jar BASE.jar --deps DEPS --output TEST.jar --overlay-dir OVERLAY

`OVERLAY` has three changed/new runtime classes and five edited preset JSONs.
The standalone preview updates `fabric.mod.json`; the overlay deliberately omits
that file for a combined release. Every unrelated baseline ZIP entry is verified
byte-for-byte untouched.

## Tests
* `verify_data.py TEST.jar SERVER-INNER-26.3.jar`: vanilla biome features,
  eligible structure tag and all six release presets.
* `ProvinceAudit.java`: compile into an empty class directory with the preview
  on the class path; run `dev.terraalpina.minecraft.ProvinceAudit 12345`.
  Covers the Y caps, water veto, determinism and sample coverage across both
  axes in a 4096×4096-block area. Optional `12345 1600 1` also samples real
  terrain and karst to print one *candidate* cave coordinate, not a decoration proof.
* `native_resolvers.py TEST.jar DEPS WORK`: a separate, test-only Fabric mod
  checks all decoded official presets, forces the native feature sorter, tests that the actual Alpina feature filter keeps both sculk placed features, and compares chunk/point selection. Its
  classes are **not** bundled in gameplay builds.
* `native_probe.py TEST.jar DEPS WORK X Y Z --seed SEED --radius 16`:
  launch a real Minecraft/Fabric server isolated on loopback. Only force-load,
  query, save and stop; never `/fill`, `/setblock` or `/place`.
  `--no-structures` rules out ancient-city template blocks as a source.
  Optional `--fixture DISPOSABLE_LEVEL_DAT` avoids repeatedly finding a spawn by
  reusing a throwaway world's initialized metadata; terrain, saved chunks and
  biome palettes still start completely empty, and the exact packaged preset is used.
* `inspect_world.py WORK/test-world X Y Z` counts *encoded block indices* of full
  chunks, not appearances of a word in a block palette. It reports a dry standing
  spot with two blocks of headroom when one exists; coordinates of the nearest
  observed patch, sensors and natural shriekers are listed separately.

### What has been verified

On the official running Fabric server the **real Alpina biome source**, through both
lookup paths, gives `minecraft:deep_dark` at seed **12345**, **150 -35 102**;
at **150 84 102** it gives plains. The Off preset does not generate the deep-dark
identity at the same location. Treat these as **biome probes**, not a guaranteed
safe teleport. The vanilla-decoration control is explicitly separate: on an
independent fixed deep-dark world it counted real sculk, veins, catalysts,
sensors and naturally summoning shriekers (structures disabled, no block/feature
placement commands). The initial flat control only decorated the upper surface,
not the negative-Y void below. `evidence.json` has both the actual totals and
the state of natural Terra cave validation. Do not claim a verified ancient
city or a walkable sculk-covered Terra cave from the resolver test alone.

A second control placed the **floor of the sealed test cavern at Y=16**, under a
solid stone/deepslate roof, within the vanilla flat generator's feature range.
The untouched game populated the floor, veins, sensors, catalysts and shriekers
in that **enclosed cave**, separate from the top surface. Reproduce with
`native_probe.py TEST.jar DEPS WORK 32 17 32 --radius 16 --flat-cave-fixture
--elevated-control` and `inspect_world.py WORK/test-world 32 17 32 --flat-control
--cave-cutoff 28`. These particular control coordinates are not Alpina coordinates.
