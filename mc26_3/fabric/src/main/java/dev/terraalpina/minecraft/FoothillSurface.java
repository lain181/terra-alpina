package dev.terraalpina.minecraft;

import dev.terraalpina.terrain.TerrainNoise;

/** Below the snow line, exposed slabs emerge from turf through pockets of soil and talus. */
final class FoothillSurface {
   enum Cover { UNCHANGED, TURF, MOSS, THIN_SOIL, TALUS, CRAG }

   private FoothillSurface() {
   }

   static Cover cover(long seed, int x, int z, int y, double localSnow, double slope,
                      double oldCliffSlope, double curvature, double aspect, double broadPatch, boolean softerTurf) {
      double excess = slope - oldCliffSlope;
      if (excess < -0.19 || excess > 0.43 || y >= localSnow - 14.0) {
         return Cover.UNCHANGED;
      }

      // Concave hollows retain soil; convex crests and exposed slopes shed it.
      // Shared world-space noise makes irregular patches, not a random column checkerboard.
      double smallPatch = TerrainNoise.sample(seed + 7113L, x, z, 10.0);
      double ledge = Math.clamp(-curvature * 0.30 - aspect * 0.035, -0.10, 0.13);
      double altitude = TerrainNoise.smooth(localSnow - 120.0, localSnow - 20.0, y);
            double exposure = excess - ledge + altitude * 0.055 + broadPatch * 0.11 + smallPatch * 0.10;
      // Widen the foothill mosaic mostly uphill, without converting the meadow to loose rock.
      if (softerTurf) exposure += Math.min(-0.02, broadPatch * 0.055 - 0.045);
      if (exposure < -0.11) {
         return excess <= 0.0 ? Cover.UNCHANGED : Cover.TURF;
      }
      double cragEnd = softerTurf ? 0.32 : 0.29;
      if (exposure > cragEnd) {
         return Cover.CRAG;
      }

      double wear = TerrainNoise.smooth(-0.11, cragEnd, exposure);
      double grain = TerrainNoise.unit(TerrainNoise.hash(seed + 7114L, x, z));
      // Talus / soil come first. Use just a trace of point noise so the patch is still contiguous.
      if (wear + (grain - 0.5) * 0.12 > 0.83) {
         return Cover.CRAG;
      }
      if (wear + smallPatch * 0.16 + (grain - 0.5) * 0.08 > 0.48) {
         return Cover.TALUS;
      }
      if (-curvature + smallPatch * 0.20 > 0.04 && wear > 0.08) {
         return Cover.MOSS;
      }
      if (wear + broadPatch * 0.20 + (grain - 0.5) * 0.10 > 0.19) {
         return Cover.THIN_SOIL;
      }
      // The first pioneers at the crag edge are thin soil and moss. Continuous turf
      // is still retained in the sheltered pockets and on genuinely seated benches.
      if (softerTurf && excess > 0.0 && exposure > -0.07) {
         return -curvature + smallPatch * 0.15 > 0.0 ? Cover.MOSS : Cover.THIN_SOIL;
      }
      return excess <= 0.0 ? Cover.UNCHANGED : Cover.TURF;
   }
}
