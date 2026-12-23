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

## Natural alpha 6 — what to look for

For Fabric 26.3, generation 17, use the existing overlay packer with `--preview-label natural.alpha.6` and the verified original 0.15.21 binary. This is not a full source-only build or a new biome pack. Do not install alpha 5 and 6 together; use a separate fresh test world or fresh terrain. The earlier saved terrain is not repainted.

- **Scottish rock apron** (seed 77777): X −3104, Y272, Z7662 is andesite below the andesite face at −3108,280,7657. Nearby −3092,264,7666 is tuff below a different source. Only existing loose or stony top blocks are eligible. There is no new raised rock object.
- **Inside a river bend** (77777): 6903,66,−5681 changes sand to gravel. Its opposite bank at 6878,70,−5641 is unchanged. The deposit follows a finite curve; the upper edge leaves existing turf and flowers alone. It does not force outside banks to become dark rock.
- **Marine rock and shingle:** on the open platform 5718,65,2860 (77777) a small joint appears as a different solid stone. At 9757,64,512 (2026), a short gravel lens sits in the existing sheltered beach. No tide, new pool, cobble entity or water block is added by this pass.

The 13 windows in `micro-sites.txt` compare 31,477 column observations (including controls). Against alpha 5, 785 surface-state replacements and zero other state/height changes were observed across 24,174,336 pre-decoration positions. The unchanged floor of the grassy alpha-5 shelf and the sheltered lake remain explicit controls. This evidence is not a guarantee about every world or subsequent Minecraft ticks.
