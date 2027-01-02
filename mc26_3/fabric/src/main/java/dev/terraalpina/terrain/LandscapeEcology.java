package dev.terraalpina.terrain;

/** Land-cover decision only. Does not change a single height, water level or cave.
 * Scores are local ecological suitability, not target shares. Enum names map to the
 * preset's actual Holder<Biome>s in AlpinaBiomeSource (LEGACY preserves alpine special sites). */
public final class LandscapeEcology {
   public enum Cover {LEGACY, LAKE, RIVER, SEA, DEEP_SEA, SHORE, MEADOW, FOREST, TAIGA, GROVE, ROCK, SNOW, SUMMIT, VOLCANIC, HEATH}
   private static final ThreadLocal<double[]> SHAPE = ThreadLocal.withInitial(() -> new double[3]);
   private static final ThreadLocal<double[]> PROVINCES = ThreadLocal.withInitial(() -> new double[4]);
   private LandscapeEcology() {}

   // Lookup the finished water/bed, never the biome resolver (no recursion). On a region edge
   // use the actual neighbouring owner rather than clamping a probe to the edge of this tile.
   private static RegionMap owner(TerrainGenerator t, RegionMap here, int x, int z, int qx, int qz) {
      return (x>>9)==(qx>>9) && (z>>9)==(qz>>9) ? here : t.regionAt(qx,qz);
   }
   private static boolean marineAt(long seed,TerrainGenerator t,RegionMap here,int x,int z,int qx,int qz) {
      RegionMap r=owner(t,here,x,z,qx,qz);
      return r.waterAt(qx,qz)==BiomeClimate.SEA_LEVEL && r.heightAt(qx,qz)<BiomeClimate.SEA_LEVEL
         && (BiomeClimate.oceanWeight(seed,qx,qz)>0.075 || t.inletAt(qx,qz)>.05) && CoastalHabitat.marine(t,qx,qz);
   }
   private static boolean coastNearby(long seed,TerrainGenerator t,RegionMap r,int x,int z) {
      // Fixed maximum physical width. Climate alone formerly produced a 'shore' 688 blocks inland.
      for(int d=16;d<=40;d+=24) for(int dz=-1;dz<=1;dz++) for(int dx=-1;dx<=1;dx++)
         if((dx!=0||dz!=0) && marineAt(seed,t,r,x,z,x+dx*d,z+dz*d))return true;
      return false;
   }
   private static double shelfDepth(TerrainGenerator t,RegionMap here,int x,int z) {
      // The deep-water registry labels the surrounding shelf, not an isolated deep sounding.
      // Keep local shallow columns shallow, but filter the habitat boundary on a 128-block footprint.
      // Cubic B-spline weights are continuous with a continuous first derivative across
      // world-grid boundaries. Do not scatter nine widely spaced copies of the original ripple.
      int ax=Math.floorDiv(x,48)*48, az=Math.floorDiv(z,48)*48;
      double fx=(x-ax)/48.0, fz=(z-az)/48.0, d=0;
      for(int j=0;j<4;j++)for(int i=0;i<4;i++){
         int qx=ax+48*(i-1),qz=az+48*(j-1);
         d+=spline(i,fx)*spline(j,fz)*CoastalHabitat.sounding(t,qx,qz);
      }
      return d;
   }

   private static double spline(int i,double f){
      double g=1.0-f;
      return switch(i){case 0->g*g*g/6.0;case 1->(4.0-6.0*f*f+3.0*f*f*f)/6.0;
         case 2->(4.0-6.0*g*g+3.0*g*g*g)/6.0;default->f*f*f/6.0;};
   }
   public static Cover cover(long seed, ClimateEngine climate, TerrainGenerator terrain, RegionMap region, int x, int z, double h, int water) {
      double sea = Math.max(BiomeClimate.oceanWeight(seed,x,z),.4*terrain.inletAt(x,z));
      if (water > h) {
         if (water == BiomeClimate.SEA_LEVEL && sea > 0.075 && CoastalHabitat.marine(terrain,x,z))
            return sea > 0.62 && water-h > 7.0 && shelfDepth(terrain,region,x,z)>22.0 ? Cover.DEEP_SEA : Cover.SEA;
         if (WorldHeightField.riverValleyMask(seed,x,z) > 0.56
             && Math.abs(water - WorldHeightField.routedRiverSurface(seed,x,z)) <= 1.5) return Cover.RIVER;
         return Cover.LAKE;
      }
      double[] shape=SHAPE.get(), p=PROVINCES.get();
      region.ecologicalShape(x,z,shape);
      double grade=shape[0], crown=shape[1], wind=shape[2];
      if (sea > 0.14 && h < 76.0 + 4.0*wind && (grade > 0.13 || sea>0.45) && coastNearby(seed,terrain,region,x,z)) return Cover.SHORE;
      boolean modern=terrain.generation()>=WorldgenConfig.ALPINE_CATCHMENT;
      if (!modern && BiomeClimate.spawnLock(x,z) > 0.95) return Cover.LEGACY;
      if (modern && SpawnProvince.alpineStand(seed,x,z,SpawnProvince.affinity(seed,x,z),grade,crown)) return Cover.LEGACY;
      terrain.vegetationProvinceWeights(region,x,z,h,p);
      double snow=climate.snowLine(x,z)+58.0*TerrainNoise.smooth(0.12,0.88,p[1]);
      // Preserve the established alpine summit/snowfield palette; do not make high summits into dark forest.
      if (h >= snow + 28.0 || (h>snow-3.0 && grade>1.0)) return Cover.SUMMIT;
      if (h >= snow - 9.0) return Cover.SNOW;
      double thermal = BiomeClimate.temperature(seed,x,z);
      double humidity = 0.65 * BiomeClimate.moisture(seed,x,z) + 0.35*climate.moisture(x,z);
      double nearRiver = WorldHeightField.riverValleyMask(seed,x,z);
      double waterHead = nearRiver>0.01 ? WorldHeightField.routedRiverSurface(seed,x,z) : 64.0;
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
      if (p[0]>.64 && floodplain<.42 && high<.55 && SpawnProvince.weight(seed,x,z,0,modern)>.64) return Cover.LEGACY; // rare birch/cherry/old-growth sites
      double patch = TerrainNoise.sample(seed+7241L,x,z,330.0);
      double wood=0.36*humidity+0.25*lee+0.16*hollow+0.29*floodplain
         +0.18*patch-0.52*sea-0.44*TerrainNoise.smooth(0.37,0.93,grade)-0.58*high;
      double forest=.14+wood+.26*p[0]+.29*p[2]+.16*p[1]-.12*p[3]+.12*thermal;
      double taiga=.15+wood+.45*p[2]+.12*p[0]-.22*thermal+.10*high;
      double heath=.22+.45*p[1]+.09*p[0]+.18*sea+.14*exposed-.16*hollow;
      double volcanic=.04+.86*p[3]+.22*exposed-.22*floodplain-.13*humidity;
      double meadow=.20+.54*floodplain+.09*humidity-.10*grade-.12*high-.12*patch;
      if(region.atlanticHighlands() && p[1]>.22 && p[1]>p[2] && p[1]>=p[3]) {
         // Grass-rich low glens and drained upland turf occur within the same
         // Scottish heath; do not turn gen20's boreal mountain stands to meadow.
         double open=AtlanticHighlands.meadow(seed,x,z,h,grade,crown,snow);
         double a=p[1]*open;
         meadow+=.55*a;
         heath-=.13*a;
         // Only compete strongly on open moderate slopes, not a closed wooded glen.
         if(wood>.40)meadow-=.25*a;
         if(region.atlanticRelief() && region.atlanticReliefWeight(x,z)>.20) {
            double stands=AtlanticReliefProfile.woodland(seed,x,z,h,grade,crown,snow,sea)*p[1];
            forest+=.68*stands;
            taiga+=.42*stands;
            heath-=.16*stands;
            meadow-=.17*stands;
         }
      }
      if (volcanic>=Math.max(Math.max(forest,taiga),Math.max(heath,meadow))) return Cover.VOLCANIC;
      if (meadow>=Math.max(Math.max(forest,taiga),heath)) return Cover.MEADOW;
      if (heath>=Math.max(forest,taiga)) return Cover.HEATH;
      return taiga>=forest ? Cover.TAIGA : Cover.FOREST;
   }
}
