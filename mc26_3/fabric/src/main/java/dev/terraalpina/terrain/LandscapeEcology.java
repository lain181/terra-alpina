package dev.terraalpina.terrain;

/** Land-cover decision only. Does not change a single height, water level or cave.
 * Scores are local ecological suitability, not target shares. Enum names map to the
 * preset's actual Holder<Biome>s in AlpinaBiomeSource (LEGACY preserves alpine special sites). */
public final class LandscapeEcology {
   public enum Cover {LEGACY, LAKE, RIVER, SEA, DEEP_SEA, SHORE, MEADOW, FOREST, TAIGA, GROVE, ROCK, SNOW, SUMMIT, VOLCANIC, HEATH}
   private static final ThreadLocal<double[]> SHAPE = ThreadLocal.withInitial(() -> new double[3]);
   private static final ThreadLocal<double[]> PROVINCES = ThreadLocal.withInitial(() -> new double[4]);
   private LandscapeEcology() {}

   public static Cover cover(long seed, ClimateEngine climate, RegionMap region, int x, int z, double h, int water) {
      double sea = BiomeClimate.oceanWeight(seed,x,z);
      if (water > h) {
         if (water == BiomeClimate.SEA_LEVEL && sea > 0.075)
            return sea > 0.62 && water-h > 22.0 ? Cover.DEEP_SEA : Cover.SEA;
         if (WorldHeightField.riverValleyMask(seed,x,z) > 0.56
             && Math.abs(water - WorldHeightField.riverSurfaceRaw(seed,x,z)) <= 1.5) return Cover.RIVER;
         return Cover.LAKE;
      }
      double[] shape=SHAPE.get(), p=PROVINCES.get();
      region.ecologicalShape(x,z,shape);
      double grade=shape[0], crown=shape[1], wind=shape[2];
      if (sea > 0.14 && h < 76.0 + 4.0*wind && (grade > 0.13 || sea>0.45)) return Cover.SHORE;
      if (BiomeClimate.spawnLock(x,z) > 0.95) return Cover.LEGACY;
      BiomeClimate.provinceWeights(seed,x,z,p);
      double snow=climate.snowLine(x,z)+58.0*TerrainNoise.smooth(0.12,0.88,p[1]);
      // Preserve the established alpine summit/snowfield palette; do not make high summits into dark forest.
      if (h >= snow + 28.0 || (h>snow-3.0 && grade>1.0)) return Cover.SUMMIT;
      if (h >= snow - 9.0) return Cover.SNOW;
      double thermal = BiomeClimate.temperature(seed,x,z);
      double humidity = 0.65 * BiomeClimate.moisture(seed,x,z) + 0.35*climate.moisture(x,z);
      double nearRiver = WorldHeightField.riverValleyMask(seed,x,z);
      double waterHead = nearRiver>0.01 ? WorldHeightField.riverSurfaceRaw(seed,x,z) : 64.0;
      double floodplain = nearRiver*(1.0-TerrainNoise.smooth(3.0,24.0,h-waterHead))
         *(1.0-TerrainNoise.smooth(0.12,0.46,grade));
      double lee = -wind*TerrainNoise.smooth(0.04,0.32,grade);
      double hollow = -Math.clamp(crown/4.0,-1.0,1.0);
      // A downhill, leeward slope can support woods above a neighbouring exposed slope.
      double treeline=snow-77.0+13.0*lee+9.0*humidity;
      double high=TerrainNoise.smooth(treeline-30.0,treeline+16.0,h);
      double exposed=TerrainNoise.smooth(0.38,1.12,grade)+0.40*sea+0.12*wind-0.09*hollow;
      if (h>110.0 && grade>0.84 && exposed>0.85) return Cover.ROCK;
      if (high>0.78) return Cover.GROVE;
      if (p[0]>.64 && floodplain<.42 && high<.55) return Cover.LEGACY; // rare birch/cherry/old-growth sites
      double patch = TerrainNoise.sample(seed+7241L,x,z,330.0);
      double wood=0.36*humidity+0.25*lee+0.16*hollow+0.29*floodplain
         +0.18*patch-0.52*sea-0.44*TerrainNoise.smooth(0.37,0.93,grade)-0.58*high;
      double forest=.14+wood+.26*p[0]+.29*p[2]+.16*p[1]-.12*p[3]+.12*thermal;
      double taiga=.15+wood+.45*p[2]+.12*p[0]-.22*thermal+.10*high;
      double heath=.22+.45*p[1]+.09*p[0]+.18*sea+.14*exposed-.16*hollow;
      double volcanic=.04+.86*p[3]+.22*exposed-.22*floodplain-.13*humidity;
      double meadow=.20+.54*floodplain+.09*humidity-.10*grade-.12*high-.12*patch;
      if (volcanic>=Math.max(Math.max(forest,taiga),Math.max(heath,meadow))) return Cover.VOLCANIC;
      if (meadow>=Math.max(Math.max(forest,taiga),heath)) return Cover.MEADOW;
      if (heath>=Math.max(forest,taiga)) return Cover.HEATH;
      return taiga>=forest ? Cover.TAIGA : Cover.FOREST;
   }
}
