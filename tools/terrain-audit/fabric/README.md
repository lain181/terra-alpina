# Fabric 26.3 micro-material regression

Capture runs on the real Minecraft registry and the mod’s public `getBaseColumn` / `getBaseHeight` methods. No server, personal save or downloads are needed for this particular check. It captures the full pre-decoration vertical range (Y -64…703) and block states, not screen pixels. It does not resolve a real biome registry, carve caves or run features: those require a separate fresh Fabric server test. Do not equate grass/tree height with the mineral floor.

With JDK 25 as `JAVA_HOME`, supply a UTF-8 text file containing the complete local MC 26.3 Java runtime classpath (platform path separator). Use the same classpath for both mod versions:

```text
python capture_micro_columns.py --jar alpha5.jar --runtime-classpath runtime-cp.txt --sites sites.txt --out before
python capture_micro_columns.py --jar alpha6.jar --runtime-classpath runtime-cp.txt --sites sites.txt --out after
python compare_micro_columns.py before after --csv blocks.csv
```

Site lines: `label seed minimum_X minimum_Z square_width samples_step`. Labels starting with `control-` must have no changed top blocks. Other sites are measured, not presumed positive; inspect the reported number of replacements. `--reverse` reverses the order of the columns within each square. `--generation 16` allows a compatibility run; use `compare_micro_columns.py --identical` for two permutations or an older-generation A/B. The aggregate size is count × 768 and includes air above the terrain. Separate release smoke tests deserialize the actual world settings, force the affected chunks to FULL and compare saved blocks and biome IDs.

Contour regression: `python turf_edges.py blocks.csv --site river --check-case` compares the specific inner-bend lawn edge at seed 77777 (X6847…6947, Z−5728…−5628). It detects repeated long eight-block-lattice aligned segments, not all straight features in nature. The underlying mineral height and actual water line are checked separately.
