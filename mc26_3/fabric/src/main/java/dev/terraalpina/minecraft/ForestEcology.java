package dev.terraalpina.minecraft;

import dev.terraalpina.terrain.TerrainNoise;

/** A static snapshot of stand succession; no tick-time forest simulation or mutable cache. */
final class ForestEcology {
   private static final long AGE = 0x7aa387e58aa19a29L;
   private static final long GAP = 0x8ed54a70c6fe5ba1L;
   private static final long WARP = 0x4ab823cdeacb5801L;
   private static final long FLOOR = 0x6265da487c84bde3L;
   private static final long ELDER = 0x6481019471ad2ad3L;

   private ForestEcology() {
   }

   enum Stage { YOUNG, MATURE, ELDER }

   enum Floor { BASELINE, MOSS, FERN, LITTER }

   record Stand(double age, double gap, double shelter, double regeneration) {
      double density(double baseline) {
         double interior = TerrainNoise.lerp(1.13, 0.88, age);
         // The gap has an open centre; young trees are preferentially recruited at the edge.
         double mosaic = interior * (1.0 - 0.95 * gap) + 0.21 * regeneration;
         return Math.min(0.98, baseline * mosaic);
      }

      Stage stage(long stemSeed, boolean elderSite) {
         double roll = TerrainNoise.unit(TerrainNoise.hash(stemSeed, 169L, 19L));
         double juvenile = 0.10 + 0.62 * (1.0 - age) + 0.25 * regeneration;
         if (elderSite && age > 0.52 && gap < 0.14 && roll < 0.20 + 0.68 * age) {
            return Stage.ELDER;
         }
         return roll < juvenile ? Stage.YOUNG : Stage.MATURE;
      }

      double snagChance() {
         return TerrainNoise.smooth(0.56, 0.90, age) * (0.014 + 0.023 * regeneration) * (1.0 - gap);
      }

      double fallenWoodChance() {
         return TerrainNoise.smooth(0.38, 0.85, age) * (0.18 + 0.38 * gap + 0.10 * shelter);
      }

      Floor floor(long seed, int x, int z, double roll) {
         // Small coherent mats rather than peppering isolated decorations over a whole biome.
         double mat = TerrainNoise.smooth(0.07, 0.58, TerrainNoise.sample(seed ^ FLOOR, x, z, 13.0));
         double shade = TerrainNoise.smooth(0.34, 0.76, age) * (1.0 - gap);
         double moss = 0.62 * mat * shade * shelter;
         if (roll < moss) return Floor.MOSS;
         if (roll < moss + 0.25 * regeneration * shelter) return Floor.FERN;
         if (roll < moss + 0.25 * regeneration * shelter + 0.11 * mat * shade) return Floor.LITTER;
         return Floor.BASELINE;
      }
   }

   static Stand sample(long seed, int x, int z, double moisture, double curvature) {
      double wx = x + 23.0 * TerrainNoise.sample(seed ^ WARP, x, z, 74.0);
      double wz = z + 23.0 * TerrainNoise.sample(seed ^ ~WARP, x, z, 81.0);
      double broad = 0.68 * TerrainNoise.sample(seed ^ AGE, wx, wz, 245.0)
         + 0.32 * TerrainNoise.sample(seed ^ ~AGE, wx, wz, 97.0);
      double age = TerrainNoise.smooth(-0.49, 0.52, broad);
      double shelter = TerrainNoise.smooth(-0.32, 0.65, 0.72 * moisture
         - 0.25 * Math.max(-1.0, Math.min(1.0, curvature))
         + 0.23 * TerrainNoise.sample(seed ^ FLOOR, wx, wz, 47.0));
      double opening = 0.82 * TerrainNoise.sample(seed ^ GAP, wx, wz, 30.0)
         + 0.18 * TerrainNoise.sample(seed ^ ~GAP, wx, wz, 13.0);
      double gap = TerrainNoise.smooth(0.18, 0.61, opening) * TerrainNoise.smooth(0.22, 0.62, age);
      double regeneration = TerrainNoise.smooth(0.13, 0.37, gap) * (1.0 - TerrainNoise.smooth(0.59, 0.91, gap));
      return new Stand(age, gap, shelter, regeneration);
   }

   /** A wide-crowned elder has a locally reserved stem slot, not a trunk near every cell. */
   static boolean elderSite(long seed, int cellX, int cellZ) {
      long own = TerrainNoise.hash(seed ^ ELDER, cellX, cellZ);
      for (int dz = -1; dz <= 1; dz++) {
         for (int dx = -1; dx <= 1; dx++) {
            if ((dx != 0 || dz != 0)
               && Long.compareUnsigned(TerrainNoise.hash(seed ^ ELDER, cellX + dx, cellZ + dz), own) >= 0) {
               return false;
            }
         }
      }
      return true;
   }
}
