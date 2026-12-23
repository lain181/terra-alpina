package dev.terraalpina.terrain;

public final class CaveEnvironment {
   public static final byte MAGMA = 1;
   public static final byte FUNGAL = 2;
   public static final byte ICE = 3;
   public static final byte BASALT = 4;
   private static final int MACRO_CELL = 768;
   private static final byte[] MACRO_THEMES = new byte[]{1, 12, 10, 2, 3, 14, 11};

   private CaveEnvironment() {
   }

   public static double moisture(long var0, int var2, int var3) {
      return TerrainNoise.sample(var0 ^ 7874316913711493847L, var2, var3, 88.0);
   }

   public static CaveEnvironment.MacroBiome macroBiome(long var0, int var2, int var3) {
      double var4 = var2
         + 76.0 * TerrainNoise.sample(var0 ^ 5345645341017617665L, var2, var3, 420.0)
         + 16.0 * TerrainNoise.sample(var0 ^ -7933174694079310305L, var2, var3, 140.0);
      double var6 = var3
         + 76.0 * TerrainNoise.sample(var0 ^ 8958173028958643059L, var2, var3, 420.0)
         + 16.0 * TerrainNoise.sample(var0 ^ 4288818578624996519L, var2, var3, 140.0);
      int var8 = Math.floorDiv((int)Math.floor(var4), 768);
      int var9 = Math.floorDiv((int)Math.floor(var6), 768);
      double var10 = Double.POSITIVE_INFINITY;
      byte var12 = 2;
      double var13 = Double.POSITIVE_INFINITY;
      byte var15 = 2;
      boolean var16 = false;

      for (int var17 = -1; var17 <= 1; var17++) {
         int var18 = var9 + var17;

         for (int var19 = -1; var19 <= 1; var19++) {
            int var20 = var8 + var19;
            long var21 = TerrainNoise.hash(var0 ^ 2656994236355910663L, var20, var18);
            long var23 = TerrainNoise.hash(var0 ^ 7727788921643892011L, var20, var18);
            double var25 = (var20 + 0.22 + 0.56 * TerrainNoise.unit(var21)) * 768.0;
            double var27 = (var18 + 0.22 + 0.56 * TerrainNoise.unit(var23)) * 768.0;
            double var29 = var4 - var25;
            double var31 = var6 - var27;
            double var33 = var29 * var29 + var31 * var31;
            byte var35 = MACRO_THEMES[Math.floorMod(var20 * 3 + var18 * 5 + (int)(var21 >>> 4 & 1L), MACRO_THEMES.length)];
            if (!var16) {
               var10 = var33;
               var12 = var35;
               var16 = true;
            } else if (var33 < var10) {
               if (var35 != var12) {
                  var13 = var10;
                  var15 = var12;
               }

               var10 = var33;
               var12 = var35;
            } else if (var35 != var12 && var33 < var13) {
               var13 = var33;
               var15 = var35;
            }
         }
      }

      double var36;
      if (var13 == Double.POSITIVE_INFINITY) {
         var15 = var12;
         var36 = 384.0;
      } else {
         var36 = Math.max(0.0, Math.sqrt(var13) - Math.sqrt(var10));
      }

      return new CaveEnvironment.MacroBiome(var12, var15, var36);
   }

   public static byte macroTheme(long var0, int var2, int var3) {
      double var4 = var2
         + 76.0 * TerrainNoise.sample(var0 ^ 5345645341017617665L, var2, var3, 420.0)
         + 16.0 * TerrainNoise.sample(var0 ^ -7933174694079310305L, var2, var3, 140.0);
      double var6 = var3
         + 76.0 * TerrainNoise.sample(var0 ^ 8958173028958643059L, var2, var3, 420.0)
         + 16.0 * TerrainNoise.sample(var0 ^ 4288818578624996519L, var2, var3, 140.0);
      int var8 = Math.floorDiv((int)Math.floor(var4), 768);
      int var9 = Math.floorDiv((int)Math.floor(var6), 768);
      double var10 = Double.POSITIVE_INFINITY;
      byte var12 = 2;

      for (int var13 = -1; var13 <= 1; var13++) {
         int var14 = var9 + var13;

         for (int var15 = -1; var15 <= 1; var15++) {
            int var16 = var8 + var15;
            long var17 = TerrainNoise.hash(var0 ^ 2656994236355910663L, var16, var14);
            long var19 = TerrainNoise.hash(var0 ^ 7727788921643892011L, var16, var14);
            double var21 = (var16 + 0.22 + 0.56 * TerrainNoise.unit(var17)) * 768.0;
            double var23 = (var14 + 0.22 + 0.56 * TerrainNoise.unit(var19)) * 768.0;
            double var25 = var4 - var21;
            double var27 = var6 - var23;
            double var29 = var25 * var25 + var27 * var27;
            if (var29 < var10) {
               var10 = var29;
               var12 = MACRO_THEMES[Math.floorMod(var16 * 3 + var14 * 5 + (int)(var17 >>> 4 & 1L), MACRO_THEMES.length)];
            }
         }
      }

      return var12;
   }

   static byte roomTheme(long var0, int var2, int var3, int var4) {
      return macroTheme(var0, var2 * 768 + 384, var3 * 768 + 384);
   }

   static byte baseMaterial(byte var0) {
      return switch (var0) {
         case 2, 11 -> 2;
         case 3 -> 3;
         default -> 1;
      };
   }

   static boolean landmarkCountry(long var0, int var2, int var3) {
      return quietMask(var0, var2, var3) > -0.23;
   }

   public static double quietMask(long var0, int var2, int var3) {
      return TerrainNoise.sample(var0 ^ 2145538494449979146L, var2, var3, 190.0);
   }

   public static double vaultVein(long var0, int var2, int var3) {
      double var4 = 18.0 * TerrainNoise.sample(var0 ^ 3423218284768165137L, var2, var3, 118.0);
      double var6 = 18.0 * TerrainNoise.sample(var0 ^ 8333006293327802403L, var2, var3, 118.0);
      return 1.0 - Math.abs(TerrainNoise.sample(var0 ^ 5884449788061208975L, var2 + (int)Math.round(var4), var3 + (int)Math.round(var6), 46.0));
   }

   public static CaveEnvironment.Accent accent(long var0, int var2, int var3, boolean var4) {
      byte var5 = 54;
      int var6 = Math.floorDiv(var2, var5);
      int var7 = Math.floorDiv(var3, var5);
      long var8 = TerrainNoise.hash(var0 ^ 1597287691857968461L, var6, var7);
      int var10 = var6 * var5 + 17 + (int)(var8 >>> 7 & 15L);
      int var11 = var7 * var5 + 17 + (int)(var8 >>> 19 & 15L);
      if (var4) {
         var10 += (int)(var8 >>> 27 & 7L) - 3;
         var11 += (int)(var8 >>> 36 & 7L) - 3;
      }

      int var12 = var2 - var10;
      int var13 = var3 - var11;
      if (Math.abs(var12) <= 15 && Math.abs(var13) <= 15) {
         double var14 = quietMask(var0, var10, var11);
         if (var14 < -0.39) {
            return CaveEnvironment.Accent.NONE;
         } else {
            int var16 = var12 * var12 + var13 * var13;
            int var17 = var16 <= (var4 ? 4 : 3) ? 2 : (var16 <= (var4 ? 24 : 16) ? 1 : 0);
            if (!(var14 < -0.2) && var16 <= 212) {
               double var18 = (var8 >>> 50 & 63L) * (Math.PI * 2) / 64.0;
               double var20 = Math.cos(var18);
               double var22 = Math.sin(var18);
               double var24 = var12 * var20 + var13 * var22;
               double var26 = var13 * var20 - var12 * var22;
               double var28 = square((var24 - 7.5) / 4.8) + square(var26 / 3.2);
               double var30 = square((var24 - 5.3) / 3.1) + square((var26 + 3.5) / 2.0);
               double var32 = Math.max(1.0 - var28, 0.62 * (1.0 - var30));
               int var34 = var32 <= 0.0 ? 0 : (int)Math.ceil((var4 ? 9.0 : 6.0) * var32);
               return var17 == 0 && var34 == 0 ? CaveEnvironment.Accent.NONE : new CaveEnvironment.Accent(var17, var34);
            } else {
               return var17 == 0 ? CaveEnvironment.Accent.NONE : new CaveEnvironment.Accent(var17, 0);
            }
         }
      } else {
         return CaveEnvironment.Accent.NONE;
      }
   }

   private static double square(double var0) {
      return var0 * var0;
   }

   public static byte material(byte var0, int var1, int var2, double var3, boolean var5, boolean var6) {
      if (var6 && var0 != 4 && var0 != 20 && var2 > 39) {
         if (var1 > 213.0 + 33.0 * var3) {
            return 12;
         }

         if (var0 == 2 && var3 > 0.08 && var2 > 57 && var1 < 120) {
            return 11;
         }

         if (var0 == 1 && var2 > 52) {
            if (var1 < -8.0 + 10.0 * var3 && var3 < 0.04) {
               return 10;
            }

            if (var1 >= -8.0 + 10.0 * var3 && var1 < 48 && var3 < -0.05) {
               return 14;
            }
         }
      }

      if (var0 != 3 && var0 != 4 && var0 != 20) {
         return !(var2 < 49.0 + 12.0 * var3) && (var0 != 2 || !(var3 < -0.22)) ? var0 : 2;
      } else {
         return var0;
      }
   }

   public record Accent(int light, int relief) {
      static final CaveEnvironment.Accent NONE = new CaveEnvironment.Accent(0, 0);
   }

   public record MacroBiome(byte primary, byte secondary, double margin) {
   }
}
