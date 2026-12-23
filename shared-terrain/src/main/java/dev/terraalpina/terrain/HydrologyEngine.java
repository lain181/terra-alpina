package dev.terraalpina.terrain;

final class HydrologyEngine {
   private static final int BASIN_CELL = 1024;
   private static final int REACH = 200;
   private final long seed;
   private final MountainRangeGenerator mountains;

   HydrologyEngine(long seed, MountainRangeGenerator mountains) {
      this.seed = seed;
      this.mountains = mountains;
   }

   void carveLakes(int originX, int originZ, int spacing, int width, float[] heights, short[] water) {
      int endX = originX + (width - 1) * spacing;
      int endZ = originZ + (width - 1) * spacing;

      for (int cz = Math.floorDiv(originZ - 200, 1024); cz <= Math.floorDiv(endZ + 200, 1024); cz++) {
         for (int cx = Math.floorDiv(originX - 200, 1024); cx <= Math.floorDiv(endX + 200, 1024); cx++) {
            HydrologyEngine.Lake lake = this.lake(cx, cz);
            if (lake != null) {
               lake.carve(originX, originZ, spacing, width, heights, water);
            }
         }
      }
   }

   private HydrologyEngine.Lake lake(int cx, int cz) {
      long id = TerrainNoise.hash(this.seed + 266L, cx, cz);
      if (TerrainNoise.unit(id) < 0.24) {
         return null;
      } else {
         int bestX = 0;
         int bestZ = 0;
         double lowest = Double.POSITIVE_INFINITY;

         for (int z = 256; z <= 768; z += 128) {
            for (int x = 256; x <= 768; x += 128) {
               long jitter = TerrainNoise.hash(id, x, z);
               int wx = cx * 1024 + x + (int)(jitter & 31L) - 16;
               int wz = cz * 1024 + z + (int)(jitter >>> 8 & 31L) - 16;
               if ((long)wx * wx + (long)wz * wz >= 160000L) {
                  double elevation = this.mountains.elevation(wx, wz);
                  double score = elevation + 2.5 * TerrainNoise.unit(jitter);
                  if (score < lowest) {
                     lowest = score;
                     bestX = wx;
                     bestZ = wz;
                  }
               }
            }
         }

         if (lowest > 145.0) {
            return null;
         } else {
            int level = (int)Math.round(this.mountains.elevation(bestX, bestZ)) + 1;
            double radiusX = 68.0 + 44.0 * TerrainNoise.unit(TerrainNoise.hash(id, 1L, 0L));
            double radiusZ = 57.0 + 43.0 * TerrainNoise.unit(TerrainNoise.hash(id, 0L, 1L));
            return new HydrologyEngine.Lake(bestX, bestZ, radiusX, radiusZ, level, id);
         }
      }
   }

   private record Lake(int x, int z, double radiusX, double radiusZ, int level, long seed) {
      void carve(int originX, int originZ, int spacing, int width, float[] heights, short[] water) {
         int minX = Math.max(0, MathCompat.ceilDiv(this.x - 200 - originX, spacing));
         int minZ = Math.max(0, MathCompat.ceilDiv(this.z - 200 - originZ, spacing));
         int maxX = Math.min(width - 1, Math.floorDiv(this.x + 200 - originX, spacing));
         int maxZ = Math.min(width - 1, Math.floorDiv(this.z + 200 - originZ, spacing));

         for (int iz = minZ; iz <= maxZ; iz++) {
            int worldZ = originZ + iz * spacing;
            double dz = (worldZ - this.z) / this.radiusZ;

            for (int ix = minX; ix <= maxX; ix++) {
               int worldX = originX + ix * spacing;
               double dx = (worldX - this.x) / this.radiusX;
               double r2 = dx * dx + dz * dz;
               if (!(r2 >= 2.56)) {
                  int i = iz * width + ix;
                  double shoreline = 1.0 + 0.25 * TerrainNoise.sample(this.seed, worldX, worldZ, 46.0);
                  double bowl = this.level + Math.min(7.0, 23.0 * (r2 * shoreline - 0.54));
                  double rim = TerrainNoise.lerp(bowl, Math.max((float)(this.level + 4), heights[i]), TerrainNoise.smooth(0.79, 1.44, r2));
                  heights[i] = (float)TerrainNoise.lerp(rim, heights[i], TerrainNoise.smooth(1.69, 2.56, r2));
                  if (r2 < 0.78) {
                     water[i] = (short)this.level;
                  }
               }
            }
         }
      }
   }
}
