package dev.terraalpina.terrain;

public final class TerrainNoise {
   private static final long C1 = -7046029254386353131L;
   private static final long C2 = -2960836687051489901L;
   private static final long M1 = -4658895280553007687L;
   private static final long M2 = -7723592293110705685L;
   private static final double UNIT_SCALE = 1.110223E-16F;

   private TerrainNoise() {
   }

   public static long hash(long var0, long var2, long var4) {
      long var6 = var0 ^ var2 * -7046029254386353131L ^ var4 * -2960836687051489901L;
      var6 = (var6 ^ var6 >>> 30) * -4658895280553007687L;
      var6 = (var6 ^ var6 >>> 27) * -7723592293110705685L;
      return var6 ^ var6 >>> 31;
   }

   public static double unit(long var0) {
      return (var0 >>> 11) * 1.110223E-16F;
   }

   private static double valueFromSeedBase(long var0, long var2) {
      long var4 = var0 ^ var2;
      var4 = (var4 ^ var4 >>> 30) * -4658895280553007687L;
      var4 = (var4 ^ var4 >>> 27) * -7723592293110705685L;
      var4 ^= var4 >>> 31;
      return 2.0 * ((var4 >>> 11) * 1.110223E-16F) - 1.0;
   }

   private static double value(long var0, long var2, long var4) {
      return 2.0 * unit(hash(var0, var2, var4)) - 1.0;
   }

   public static double sample(long var0, double var2, double var4, double var6) {
      double var8 = var2 / var6;
      double var10 = var4 / var6;
      long var12 = (long)Math.floor(var8);
      long var14 = (long)Math.floor(var10);
      double var16 = var8 - var12;
      double var18 = var16 <= 0.0 ? 0.0 : (var16 >= 1.0 ? 1.0 : var16);
      double var20 = var10 - var14;
      double var22 = var20 <= 0.0 ? 0.0 : (var20 >= 1.0 ? 1.0 : var20);
      double var24 = var18 * var18 * (3.0 - 2.0 * var18);
      double var26 = var22 * var22 * (3.0 - 2.0 * var22);
      long var28 = var0 ^ var12 * -7046029254386353131L;
      long var30 = var0 ^ (var12 + 1L) * -7046029254386353131L;
      long var32 = var14 * -2960836687051489901L;
      long var34 = (var14 + 1L) * -2960836687051489901L;
      double var36 = lerp(valueFromSeedBase(var28, var32), valueFromSeedBase(var30, var32), var24);
      double var38 = lerp(valueFromSeedBase(var28, var34), valueFromSeedBase(var30, var34), var24);
      return lerp(var36, var38, var26);
   }

   public static double sample1D(long var0, double var2, double var4) {
      double var6 = var2 / var4;
      long var8 = (long)Math.floor(var6);
      double var10 = var6 - var8;
      double var12 = var10 <= 0.0 ? 0.0 : (var10 >= 1.0 ? 1.0 : var10);
      double var14 = var12 * var12 * (3.0 - 2.0 * var12);
      long var16 = var0 ^ var8 * -7046029254386353131L;
      long var18 = var0 ^ (var8 + 1L) * -7046029254386353131L;
      return lerp(valueFromSeedBase(var16, 0L), valueFromSeedBase(var18, 0L), var14);
   }

   public static double smooth(double var0, double var2, double var4) {
      double var6 = (var4 - var0) / (var2 - var0);
      double var8 = var6 <= 0.0 ? 0.0 : (var6 >= 1.0 ? 1.0 : var6);
      return var8 * var8 * (3.0 - 2.0 * var8);
   }

   public static double lerp(double var0, double var2, double var4) {
      return var0 + (var2 - var0) * var4;
   }

   static final class RowSampler {
      private long seed;
      private double scale;
      private long bz0;
      private long bz1;
      private double tz;
      private long lastXi;
      private boolean hasLast;
      private double v00;
      private double v10;
      private double v01;
      private double v11;
      private double d0;
      private double d1;

      void initRow(long var1, double var3, double var5) {
         this.seed = var1;
         this.scale = var5;
         double var7 = var3 / var5;
         long var9 = (long)Math.floor(var7);
         double var11 = var7 - var9;
         double var13 = var11 <= 0.0 ? 0.0 : (var11 >= 1.0 ? 1.0 : var11);
         this.tz = var13 * var13 * (3.0 - 2.0 * var13);
         this.bz0 = var9 * -2960836687051489901L;
         this.bz1 = (var9 + 1L) * -2960836687051489901L;
         this.hasLast = false;
      }

      double sampleX(double var1) {
         double var3 = var1 / this.scale;
         long var5 = (long)Math.floor(var3);
         if (!this.hasLast || var5 != this.lastXi) {
            if (this.hasLast && var5 == this.lastXi + 1L) {
               this.v00 = this.v10;
               this.v01 = this.v11;
               long var17 = this.seed ^ (var5 + 1L) * -7046029254386353131L;
               this.v10 = TerrainNoise.valueFromSeedBase(var17, this.bz0);
               this.v11 = TerrainNoise.valueFromSeedBase(var17, this.bz1);
            } else {
               long var7 = this.seed ^ var5 * -7046029254386353131L;
               long var9 = this.seed ^ (var5 + 1L) * -7046029254386353131L;
               this.v00 = TerrainNoise.valueFromSeedBase(var7, this.bz0);
               this.v10 = TerrainNoise.valueFromSeedBase(var9, this.bz0);
               this.v01 = TerrainNoise.valueFromSeedBase(var7, this.bz1);
               this.v11 = TerrainNoise.valueFromSeedBase(var9, this.bz1);
            }

            this.d0 = this.v10 - this.v00;
            this.d1 = this.v11 - this.v01;
            this.lastXi = var5;
            this.hasLast = true;
         }

         double var18 = var3 - var5;
         double var19 = var18 <= 0.0 ? 0.0 : (var18 >= 1.0 ? 1.0 : var18);
         double var11 = var19 * var19 * (3.0 - 2.0 * var19);
         double var13 = this.v00 + this.d0 * var11;
         double var15 = this.v01 + this.d1 * var11;
         return var13 + (var15 - var13) * this.tz;
      }
   }
}
