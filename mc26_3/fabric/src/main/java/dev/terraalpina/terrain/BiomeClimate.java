package dev.terraalpina.terrain;

/**
 * Continuous, gap-free climate and macro-geography solver:
 * - Real continents and open oceans via continentalness(seed, x, z)
 * - Partition-of-unity across Alpine, Scotland, Boreal, and Volcanic so provinces
 *   arrange sequentially by temperature/moisture/continentalness with zero Alpine strips between neighbors
 * - Protected pure classic Terra Alpina continent core around spawn (r <= 1050)
 */
public final class BiomeClimate {
   public static final double SPAWN_CORE_RADIUS = 1050.0;
   public static final double SPAWN_BLEND_OUTER = 1600.0;
   public static final int SEA_LEVEL = 64;
   public static final int BOREAL_RIVER_WATER = 64;
   public static final int SULFUR_POOL_WATER = 78;

   // Shift the continuous continental field, not individual cells: open basins remain connected.
   private static final double CONTINENT_OFFSET = 0.20;

   private BiomeClimate() {
   }

   // The erosion, lake and bank passes repeatedly ask for climate at the same exact world
   // coordinate. Small thread-local cache, no interpolation, rounding, world references or locks.
   private static final ThreadLocal<ExactClimate> EXACT=ThreadLocal.withInitial(ExactClimate::new);
   private static final class ExactClimate {
      static final int N=512;
      final long[] seeds=new long[N],xs=new long[N],zs=new long[N];
      final int[] have=new int[N];
      final double[][] value=new double[4][N];
      int slot(long seed,double x,double z) {
         long xx=Double.doubleToRawLongBits(x),zz=Double.doubleToRawLongBits(z);
         int hx=(int)(xx^(xx>>>32)),hz=(int)(zz^(zz>>>32));
         int h=hx*0x85ebca6b ^ Integer.rotateLeft(hz*0xc2b2ae35,15);h=(h^(h>>>16))*0x7feb352d;
         int i=h>>>(32-9);
         if(xs[i]!=xx||zs[i]!=zz||seeds[i]!=seed){seeds[i]=seed;xs[i]=xx;zs[i]=zz;have[i]=0;}
         return i;
      }
   }

   public static double continentalness(long seed, double x, double z) {
      ExactClimate c=EXACT.get();int i=c.slot(seed,x,z);
      if((c.have[i]&1)==0){c.value[0][i]=continentalnessRaw(seed,x,z);c.have[i]|=1;}
      return c.value[0][i];
   }
   private static double continentalnessRaw(long seed, double x, double z) {
      double wx = x + 460.0 * TerrainNoise.sample(seed + 9011L, x, z, 3600.0)
         + 140.0 * TerrainNoise.sample(seed + 9012L, x, z, 1100.0);
      double wz = z + 460.0 * TerrainNoise.sample(seed + 9013L, x, z, 3600.0)
         + 140.0 * TerrainNoise.sample(seed + 9014L, x, z, 1100.0);
      double base = 0.66 * TerrainNoise.sample(seed + 9001L, wx, wz, 8600.0)
         + 0.24 * TerrainNoise.sample(seed + 9002L, wx, wz, 3400.0)
         + 0.10 * TerrainNoise.sample(seed + 9003L, wx, wz, 1300.0)
         + CONTINENT_OFFSET;
      double dist = Math.hypot(x, z);
      double spawnContinent = 1.05 * (1.0 - TerrainNoise.smooth(1600.0, 4600.0, dist));
      return Math.clamp(base + spawnContinent, -1.0, 1.0);
   }

   public static double macroContinentalness(long seed, double x, double z) {
      ExactClimate c=EXACT.get();int i=c.slot(seed,x,z);
      if((c.have[i]&2)==0){c.value[1][i]=macroContinentalnessRaw(seed,x,z);c.have[i]|=2;}
      return c.value[1][i];
   }
   private static double macroContinentalnessRaw(long seed, double x, double z) {
      double wx = x + 460.0 * TerrainNoise.sample(seed + 9011L, x, z, 3600.0);
      double wz = z + 460.0 * TerrainNoise.sample(seed + 9013L, x, z, 3600.0);
      double base = 0.78 * TerrainNoise.sample(seed + 9001L, wx, wz, 8600.0)
         + 0.22 * TerrainNoise.sample(seed + 9002L, wx, wz, 3400.0)
         + CONTINENT_OFFSET;
      double dist = Math.hypot(x, z);
      double spawnContinent = 1.05 * (1.0 - TerrainNoise.smooth(1600.0, 4600.0, dist));
      return Math.clamp(base + spawnContinent, -1.0, 1.0);
   }

   public static double oceanWeight(long seed, double x, double z) {
      if (x * x + z * z <= 1400.0 * 1400.0) {
         return 0.0;
      }
      double c = continentalness(seed, x, z);
      return TerrainNoise.smooth(0.05, -0.22, c);
   }

   public static double coastalSeaWeight(long seed, double x, double z) {
      return oceanWeight(seed, x, z);
   }

   public static double temperature(long seed, double x, double z) {
      ExactClimate c=EXACT.get();int i=c.slot(seed,x,z);
      if((c.have[i]&4)==0){c.value[2][i]=temperatureRaw(seed,x,z);c.have[i]|=4;}
      return c.value[2][i];
   }
   private static double temperatureRaw(long seed, double x, double z) {
      double wx = x + 420.0 * TerrainNoise.sample(seed + 9101L, x, z, 2800.0);
      double wz = z + 420.0 * TerrainNoise.sample(seed + 9103L, x, z, 2800.0);
      double raw = 0.70 * TerrainNoise.sample(seed + 9201L, wx, wz, 6800.0)
         + 0.30 * TerrainNoise.sample(seed + 9202L, wx, wz, 2900.0);
      double dx = x + 950.0 * TerrainNoise.sample(seed + 9121L, x, z, 3600.0);
      double dz = z + 950.0 * TerrainNoise.sample(seed + 9122L, x, z, 3600.0);
      double dWarp = Math.hypot(dx, dz);
      double spawnTemp = 0.36 * (1.0 - TerrainNoise.smooth(1200.0, 4800.0, dWarp));
      return Math.clamp(raw + spawnTemp, -1.0, 1.0);
   }

   public static double moisture(long seed, double x, double z) {
      ExactClimate c=EXACT.get();int i=c.slot(seed,x,z);
      if((c.have[i]&8)==0){c.value[3][i]=moistureRaw(seed,x,z);c.have[i]|=8;}
      return c.value[3][i];
   }
   private static double moistureRaw(long seed, double x, double z) {
      double wx = x + 380.0 * TerrainNoise.sample(seed + 9105L, x, z, 2600.0);
      double wz = z + 380.0 * TerrainNoise.sample(seed + 9107L, x, z, 2600.0);
      double raw = 0.70 * TerrainNoise.sample(seed + 9203L, wx, wz, 6400.0)
         + 0.30 * TerrainNoise.sample(seed + 9204L, wx, wz, 2700.0);
      return Math.clamp(raw, -1.0, 1.0);
   }

   /** Sheltered glens and mountain woods fade into moor, exposed rock and the local tree line. */
   public static double glenWoodland(long seed, double x, double z, double height, double slope, double snowLine) {
      double shelter = 0.72 * TerrainNoise.sample(seed + 7231L, x, z, 395.0)
         + 0.28 * TerrainNoise.sample(seed + 7232L, x, z, 135.0);
      return TerrainNoise.smooth(0.10, 0.50, shelter)
         * (1.0 - TerrainNoise.smooth(0.30, 0.74, slope))
         * (1.0 - TerrainNoise.smooth(snowLine - 78.0, snowLine - 24.0, height));
   }

   public static double spawnLock(double x, double z) {
      double distSq = x * x + z * z;
      if (distSq <= SPAWN_CORE_RADIUS * SPAWN_CORE_RADIUS) {
         return 1.0;
      }
      if (distSq >= SPAWN_BLEND_OUTER * SPAWN_BLEND_OUTER) {
         return 0.0;
      }
      return 1.0 - TerrainNoise.smooth(SPAWN_CORE_RADIUS, SPAWN_BLEND_OUTER, Math.sqrt(distSq));
   }

   /**
    * Partition-of-unity province weights summing to 1.0:
    * out[0] = Alpine, out[1] = Scotland & Westfjords, out[2] = Boreal Plains, out[3] = Volcanic & Sulfur Calderas.
    */
   public static void provinceWeights(long seed, double x, double z, double[] out) {
      if (x * x + z * z <= SPAWN_CORE_RADIUS * SPAWN_CORE_RADIUS) {
         out[0] = 1.0;
         out[1] = 0.0;
         out[2] = 0.0;
         out[3] = 0.0;
         return;
      }
      scoreWeights(seed,x,z,spawnLock(x,z),out);
   }

   static void scoreWeights(long seed,double x,double z,double lock,double[] out){
      double c = continentalness(seed, x, z);
      double cLand = c - (0.25 + CONTINENT_OFFSET - 0.08);
      double t = temperature(seed, x, z);
      double m = moisture(seed, x, z);


      // Climate slopes choose coherent provinces; modest intercepts offset skew on dry land.
      // No region checks or quotas: each seed can still have extensive local dominance.
      double sAlpine   =  0.34 * cLand + 0.42 * t - 0.08 * m + 0.09 + 2.5 * lock;
      double sScotland = -0.42 * cLand + 0.14 * t + 0.62 * m + 0.08;
      double sBoreal   =  0.16 * cLand - 0.42 * t - 0.50 * m + 0.07;
      double sVolcanic = -0.14 * cLand - 0.64 * t + 0.34 * m + 0.08;

      double maxS = Math.max(Math.max(sAlpine, sScotland), Math.max(sBoreal, sVolcanic));
      double wBand = 0.14;
      double r0 = TerrainNoise.smooth(maxS - wBand, maxS + 0.0001, sAlpine);
      double r1 = TerrainNoise.smooth(maxS - wBand, maxS + 0.0001, sScotland);
      double r2 = TerrainNoise.smooth(maxS - wBand, maxS + 0.0001, sBoreal);
      double r3 = TerrainNoise.smooth(maxS - wBand, maxS + 0.0001, sVolcanic);
      double inv = 1.0 / (r0 + r1 + r2 + r3);
      out[0] = r0 * inv;
      out[1] = r1 * inv;
      out[2] = r2 * inv;
      out[3] = r3 * inv;
   }

   public static double alpineWeight(long seed, double x, double z) {
      double[] w = new double[4];
      provinceWeights(seed, x, z, w);
      return w[0];
   }

   public static double scottishWeight(long seed, double x, double z) {
      double[] w = new double[4];
      provinceWeights(seed, x, z, w);
      return w[1];
   }

   public static double borealPlainWeight(long seed, double x, double z) {
      double[] w = new double[4];
      provinceWeights(seed, x, z, w);
      return w[2];
   }

   public static double volcanicHighlandWeight(long seed, double x, double z) {
      double[] w = new double[4];
      provinceWeights(seed, x, z, w);
      return w[3];
   }

   public static boolean isPureAlpineBox(long seed, int minX, int minZ, int maxX, int maxZ) {
      long maxAbsX = Math.max(Math.abs((long)minX), Math.abs((long)maxX));
      long maxAbsZ = Math.max(Math.abs((long)minZ), Math.abs((long)maxZ));
      if (maxAbsX * maxAbsX + maxAbsZ * maxAbsZ <= (long)(SPAWN_CORE_RADIUS * SPAWN_CORE_RADIUS)) {
         return true;
      }
      int midX = (minX + maxX) >> 1;
      int midZ = (minZ + maxZ) >> 1;
      for (int iz = 0; iz <= 2; iz++) {
         int z = iz == 0 ? minZ : (iz == 1 ? midZ : maxZ);
         for (int ix = 0; ix <= 2; ix++) {
            int x = ix == 0 ? minX : (ix == 1 ? midX : maxX);
            if (alpineWeight(seed, x, z) <= 0.9995
               || oceanWeight(seed, x, z) >= 0.0005
               || WorldHeightField.riverInfluenceMask(seed, x, z) >= 0.0005
               || WorldHeightField.riverSurfaceRaw(seed, x, z) > (double)SEA_LEVEL + 0.0005) {
               return false;
            }
         }
      }
      return true;
   }
}
