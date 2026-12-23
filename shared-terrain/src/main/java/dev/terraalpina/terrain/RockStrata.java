package dev.terraalpina.terrain;

public final class RockStrata {
   private static final int BED_HEIGHT = 41;

   private RockStrata() {
   }

   public static double shift(long seed, int x, int z) {
      return 82.0 * TerrainNoise.sample(seed + 732L, x, z, 890.0)
         + 20.0 * TerrainNoise.sample(seed + 733L, x, z, 246.0)
         + 3.5 * TerrainNoise.sample(seed + 734L, x, z, 62.0);
   }

   static double shape(long seed, int x, int z, double height) {
      double shift = shift(seed, x, z);
      double layer = (height + shift) / 41.0;
      double whole = Math.floor(layer);
      double fraction = layer - whole;
      double scarp = 0.64 * TerrainNoise.smooth(0.17, 0.75, fraction) + 0.36 * fraction;
      double relief = TerrainNoise.smooth(123.0, 258.0, height);
      double strength = TerrainNoise.lerp(0.61, 1.12, TerrainNoise.smooth(-0.5, 0.6, TerrainNoise.sample(seed + 735L, x, z, 340.0)));
      return height + (scarp - fraction) * 41.0 * relief * strength;
   }

   public static RockStrata.Material material(int y, int shift, boolean warm) {
      int band = Math.floorDiv(y + shift, 41);
      int position = Math.floorMod(y + shift, 41);
      int formation = Math.floorMod(band, 5);
      if (position < 5) {
         return formation == 2 ? RockStrata.Material.TUFF : RockStrata.Material.ANDESITE;
      } else if (formation == 1 && position < 27) {
         return warm ? RockStrata.Material.GRANITE : RockStrata.Material.DIORITE;
      } else if (formation == 3 && position < 23) {
         return RockStrata.Material.TUFF;
      } else if (position < 29 || formation != 0 && formation != 3) {
         return formation == 4 ? RockStrata.Material.ANDESITE : RockStrata.Material.STONE;
      } else {
         return warm ? RockStrata.Material.DIORITE : RockStrata.Material.CALCITE;
      }
   }

   public static int ruggedKey(long seed, int x, int z) {
      double fold = shift(seed, x, z) + 47.0 * TerrainNoise.sample(seed + 738L, x, z, 405.0) + 11.0 * TerrainNoise.sample(seed + 739L, x, z, 111.0);
      int offset = MathCompat.clamp((long)((int)Math.floor(fold) + 512), 0, 1023);
      int facies = stratumBin(TerrainNoise.sample(seed + 740L, x, z, 580.0));
      int exposure = stratumBin(TerrainNoise.sample(seed + 741L, x, z, 290.0));
      int spacing = stratumBin(TerrainNoise.sample(seed + 742L, x, z, 820.0));
      return offset | facies << 10 | exposure << 12 | spacing << 14;
   }

   public static int massifKey(long seed, int x, int z) {
      double faultBelt = 0.72 * TerrainNoise.sample(seed + 761L, x, z, 302.0) + 0.28 * TerrainNoise.sample(seed + 762L, x, z, 102.0);
      int slateThickness = MathCompat.clamp((long)((int)((faultBelt - 0.07) * 43.0)), 0, 31);
      int key = ruggedKey(seed, x, z);
      if (slateThickness == 0) {
         return key;
      } else {
         int fold = (key & 1023) - 512;
         int slateLevel = (int)(
            286.0 - 0.85 * fold + 94.0 * TerrainNoise.sample(seed + 763L, x, z, 250.0) + 27.0 * TerrainNoise.sample(seed + 764L, x, z, 82.0)
         );
         return key | MathCompat.clamp((long)slateLevel, 0, 511) << 16 | slateThickness << 25;
      }
   }

   static double shapeRugged(long seed, int x, int z, double height) {
      double relief = TerrainNoise.smooth(155.0, 302.0, height);
      if (relief == 0.0) {
         return height;
      } else {
         double exposure = TerrainNoise.smooth(-0.33, 0.65, TerrainNoise.sample(seed + 741L, x, z, 290.0));
         double bedHeight = 56.0 + 19.0 * TerrainNoise.sample(seed + 742L, x, z, 820.0);
         double fold = shift(seed, x, z) + 47.0 * TerrainNoise.sample(seed + 738L, x, z, 405.0) + 11.0 * TerrainNoise.sample(seed + 739L, x, z, 111.0);
         double layer = (height + fold) / bedHeight;
         double fraction = layer - Math.floor(layer);
         double scarp = TerrainNoise.smooth(0.29, 0.69, fraction);
         return height
            + (scarp - fraction)
               * relief
               * exposure
               * TerrainNoise.lerp(9.0, 25.0, TerrainNoise.smooth(-0.5, 0.65, TerrainNoise.sample(seed + 743L, x, z, 144.0)));
      }
   }

   public static RockStrata.Material ruggedMaterial(int y, int key) {
      int offset = (key & 1023) - 512;
      int facies = key >>> 10 & 3;
      int exposure = key >>> 12 & 3;
      int bedHeight = 42 + 9 * (key >>> 14 & 3);
      int bed = Math.floorDiv(y + offset, bedHeight);
      int position = Math.floorMod(y + offset, bedHeight);
      int slateThickness = key >>> 25;
      int slateLevel = key >>> 16 & 511;
      if (slateThickness > 0 && Math.abs(y - slateLevel) <= slateThickness) {
         return RockStrata.Material.DEEPSLATE;
      } else {
         int formation = (int)(TerrainNoise.hash(736L, bed, facies) & 7L);
         if ((formation == 0 || formation == 4) && exposure >= 2 && position < exposure * 3) {
            return facies >= 2 ? RockStrata.Material.GRANITE : RockStrata.Material.DIORITE;
         } else if (formation == 1 && exposure >= 2 && position >= bedHeight - exposure * 4) {
            return RockStrata.Material.TUFF;
         } else {
            return position >= 9 + exposure * 2 && (formation != 2 || position >= bedHeight / 2) ? RockStrata.Material.STONE : RockStrata.Material.ANDESITE;
         }
      }
   }

   private static int stratumBin(double value) {
      return MathCompat.clamp((long)((int)((value + 1.0) * 2.0)), 0, 3);
   }

   public static int lithologyAt(long seed, int x, int z) {
      double macro = TerrainNoise.sample(seed + 771L, x, z, 1850.0);
      if (macro > 0.34) {
         return 1;
      } else {
         return macro < -0.52 ? 2 : 0;
      }
   }

   public static int volumetricKey(long seed, int x, int z, double slope, double curvature, double aspect, double detail) {
      double fold = shift(seed, x, z) + 38.0 * TerrainNoise.sample(seed + 738L, x, z, 460.0) + 9.0 * TerrainNoise.sample(seed + 739L, x, z, 130.0);
      int offset = MathCompat.clamp((long)((int)Math.floor(fold) + 512), 0, 1023);
      int lithology = lithologyAt(seed, x, z);
      double tone = MathCompat.clamp(curvature * 0.56 + detail * 0.16 + aspect * 0.34 + 0.06 * TerrainNoise.sample(seed + 773L, x, z, 95.0), -1.0, 1.0);
      int toneBin = MathCompat.clamp((long)((int)Math.round((tone + 1.0) * 15.5)), 0, 31);
      int slopeBin = MathCompat.clamp((long)((int)Math.round(slope * 5.0)), 0, 15);
      double strataStrength = TerrainNoise.smooth(-0.4, 0.7, TerrainNoise.sample(seed + 774L, x, z, 360.0));
      int strataBin = MathCompat.clamp((long)((int)Math.round(strataStrength * 15.0)), 0, 15);
      return offset | lithology << 10 | toneBin << 12 | slopeBin << 17 | strataBin << 21;
   }

   public static RockStrata.Material volumetricMaterial(int y, int key) {
      int offset = (key & 1023) - 512;
      int lithology = key >>> 10 & 3;
      double tone = (key >>> 12 & 31) / 15.5 - 1.0;
      double slope = (key >>> 17 & 15) / 5.0;
      double strata = (key >>> 21 & 15) / 15.0;
      double phase = (y + offset) / 28.0;
      double frac = phase - Math.floor(phase);
      double seam = 1.0 - TerrainNoise.smooth(0.0, 0.16, Math.min(frac, 1.0 - frac));
      double bedWave = Math.sin(phase * 2.0 * Math.PI) * 0.65 + Math.cos(phase * 5.0 * Math.PI) * 0.35;
      double steepCliff = TerrainNoise.smooth(1.05, 1.85, slope);
      double value = tone + steepCliff * strata * (bedWave * 0.28 - seam * 0.45);
      if (lithology == 1) {
         if (value < -0.34) {
            return value < -0.68 ? RockStrata.Material.DEEPSLATE : RockStrata.Material.TUFF;
         } else if (value < 0.06) {
            return RockStrata.Material.STONE;
         } else if (!(value < 0.45) && y >= 235) {
            return !(value > 0.72) && (!(seam < 0.15) || !(bedWave > 0.5) || y <= 260) ? RockStrata.Material.ANDESITE : RockStrata.Material.CALCITE;
         } else {
            return RockStrata.Material.ANDESITE;
         }
      } else if (lithology == 2) {
         if (y < 225 && slope > 1.25) {
            if (value < -0.48 || seam > 0.55 && value < 0.4) {
               return value < -0.78 ? RockStrata.Material.DEEPSLATE : RockStrata.Material.TUFF;
            } else if (bedWave > 0.58 && strata > 0.45) {
               return bedWave > 0.8 ? RockStrata.Material.TERRACOTTA : RockStrata.Material.PACKED_MUD;
            } else if (bedWave < -0.68 && strata > 0.55 && value > 0.05) {
               return RockStrata.Material.CALCITE;
            } else {
               return value > 0.22 ? RockStrata.Material.ANDESITE : RockStrata.Material.STONE;
            }
         } else if (value < -0.5 || seam > 0.55 && slope > 1.45 && value < -0.1) {
            return value < -0.78 ? RockStrata.Material.DEEPSLATE : RockStrata.Material.TUFF;
         } else if (bedWave < -0.7 && strata > 0.55 && slope > 1.35 && value > 0.1) {
            return RockStrata.Material.CALCITE;
         } else if (value < -0.15) {
            return RockStrata.Material.TUFF;
         } else {
            return value >= 0.28 ? RockStrata.Material.ANDESITE : RockStrata.Material.STONE;
         }
      } else if (value < -0.48 || seam > 0.62 && slope > 1.5 && value < -0.18) {
         if (value < -0.78) {
            return RockStrata.Material.COBBLED_DEEPSLATE;
         } else {
            return y >= 235 && !(value < -0.66) ? RockStrata.Material.TUFF : RockStrata.Material.DEEPSLATE;
         }
      } else if (value < -0.14) {
         return RockStrata.Material.TUFF;
      } else if (value < 0.24) {
         return RockStrata.Material.STONE;
      } else {
         return y > 430 && value > 0.82 ? RockStrata.Material.CALCITE : RockStrata.Material.ANDESITE;
      }
   }

   public static enum Material {
      STONE,
      ANDESITE,
      TUFF,
      CALCITE,
      DIORITE,
      GRANITE,
      DEEPSLATE,
      COBBLED_DEEPSLATE,
      PACKED_MUD,
      TERRACOTTA;
   }
}
