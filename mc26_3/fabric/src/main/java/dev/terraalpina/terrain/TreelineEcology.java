package dev.terraalpina.terrain;

/**
 * A local mountain-forest ecotone, not a new biome boundary. Coordinates are absolute and
 * all landform samples lie in the region halo, so the profile needs no neighbor-chunk state.
 */
public final class TreelineEcology {
   private static final ThreadLocal<double[]> SHAPE = ThreadLocal.withInitial(() -> new double[3]);

   private TreelineEcology() {
   }

   public static Profile sample(long seed, int x, int z, int y, RegionMap region, double localSnow) {
      double[] shape = SHAPE.get();
      region.ecologicalShape(x, z, shape);
      double shelterPattern = TerrainNoise.sample(seed + 164921L, x, z, 156.0);
      // The same prevailing flow used by the regional rainfall model. Rising into
      // the flow is windward; behind the crest the signed gradient reverses.
      double dx = 8.0 * OrographicClimate.windX(seed, x, z), dz = 8.0 * OrographicClimate.windZ(seed, x, z);
      double windGrade = (region.heightAt(x + dx, z + dz) - region.heightAt(x - dx, z - dz)) / 16.0;
      double windward = Math.clamp(windGrade / Math.max(0.35, shape[0]), -1.0, 1.0);
      double exposure = Math.clamp(0.47 + 0.30 * windward
         + 0.18 * TerrainNoise.smooth(0.25, 2.8, shape[1])
         - 0.23 * TerrainNoise.smooth(0.25, 2.8, -shape[1]) + 0.14 * shelterPattern, 0.0, 1.0);
      double moisture = Math.clamp(0.48 + 0.33 * BiomeClimate.moisture(seed, x, z)
         + 0.21 * TerrainNoise.smooth(0.25, 2.8, -shape[1]) - 0.18 * exposure, 0.0, 1.0);
      double breaks = TerrainNoise.sample(seed + 164927L, x, z, 69.0);
      double scrubField = 0.68 * TerrainNoise.sample(seed + 164933L, x, z, 51.0)
         + 0.32 * TerrainNoise.sample(seed + 164939L, x, z, 18.0);
      return profile(y, localSnow, exposure, moisture, breaks, scrubField);
   }

   /** Pure formulation for auditing comparable windward and leeward transects. */
   public static Profile profile(int y, double localSnow, double exposure, double moisture, double breaks, double scrubField) {
      // A ragged boundary: hollow/lee sites can carry stems tens of blocks above a nearby crest.
      double treeLine = localSnow - 104.0 + (0.50 - exposure) * 55.0 + (moisture - 0.44) * 16.0 + 10.0 * breaks;
      double belt = y - treeLine;
      double forest = 1.0 - TerrainNoise.smooth(-17.0, 19.0, belt);
      double broken = TerrainNoise.smooth(-23.0, 10.0, belt)
         * (1.0 - TerrainNoise.smooth(18.0, 47.0, belt));
      double cold = 1.0 - TerrainNoise.smooth(localSnow - 37.0, localSnow - 15.0, y);
      double trees = Math.min(1.0, (forest + (0.45 - 0.23 * exposure) * broken) * cold);
      double scrubPatch = TerrainNoise.smooth(-0.25, 0.45, scrubField);
      double scrub = TerrainNoise.smooth(4.0, 26.0, belt) * cold * (0.24 + 0.76 * scrubPatch)
         * (0.55 + 0.45 * moisture);
      double meadow = TerrainNoise.smooth(20.0, 51.0, belt)
         * (1.0 - TerrainNoise.smooth(localSnow - 24.0, localSnow - 3.0, y));
      double heath = (0.34 + 0.66 * scrubPatch) * TerrainNoise.smooth(-14.0, 31.0, belt) * cold;
      double groundMix = TerrainNoise.smooth(-31.0, 36.0, belt);
      return new Profile(treeLine, exposure, moisture, trees, broken * cold, scrub, meadow, heath, groundMix);
   }

   public record Profile(double treeLine, double exposure, double moisture, double treeDensity,
                         double brokenStand, double scrub, double meadow, double heath, double groundMix) {
      public double stunted() {
         return Math.clamp(brokenStand * (0.62 + 0.46 * exposure), 0.0, 1.0);
      }
   }
}
