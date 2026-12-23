package dev.terraalpina.terrain;

import java.util.concurrent.atomic.AtomicLong;

public final class RegionMap {
   private static final AtomicLong NEXT_ID = new AtomicLong(1L);
   private static final ThreadLocal<RegionMap.HeightCache> HEIGHT_CACHE = ThreadLocal.withInitial(RegionMap.HeightCache::new);
   private final long id = NEXT_ID.getAndIncrement();
   private final int originX;
   private final int originZ;
   private final int spacing;
   private final int spacingShift;
   private final int spacingMask;
   private final double invSpacing;
   private final int width;
   private final float[] height;
   private final short[] water;
   private final long detailSeed;
   private final boolean alpineDetail;
   private final boolean gradedShores;
   private final int lowestLakeLevel;
   private final int highestLakeLevel;

   RegionMap(int var1, int var2, int var3, int var4, float[] var5, short[] var6) {
      this(var1, var2, var3, var4, var5, var6, 0L, false);
   }

   RegionMap(int var1, int var2, int var3, int var4, float[] var5, short[] var6, long var7, boolean var9) {
      this(var1, var2, var3, var4, var5, var6, var7, var9, false);
   }

   RegionMap(int var1, int var2, int var3, int var4, float[] var5, short[] var6, long var7, boolean var9, boolean var10) {
      this(var1, var2, var3, var4, var5, var6, var7, var9, var10, false);
   }

   RegionMap(int var1, int var2, int var3, int var4, float[] var5, short[] var6, long var7, boolean var9, boolean var10, boolean var11) {
      this.originX = var1;
      this.originZ = var2;
      this.spacing = var3;
      this.spacingShift = Integer.bitCount(var3) == 1 ? Integer.numberOfTrailingZeros(var3) : -1;
      this.spacingMask = var3 - 1;
      this.invSpacing = this.spacingShift >= 0 ? 1.0 / var3 : 0.0;
      this.width = var4;
      this.height = var5;
      this.water = var6;
      this.detailSeed = var7;
      this.alpineDetail = var9;
      this.gradedShores = var11;
      int var12 = Integer.MAX_VALUE;
      int var13 = 0;
      if (var10) {
         for (short var17 : var6) {
            if (var17 > 0) {
               var12 = Math.min(var12, var17);
               var13 = Math.max(var13, var17);
            }
         }
      }

      this.lowestLakeLevel = var12;
      this.highestLakeLevel = var13;
   }

   private double baseHeightAt(double var1, double var3) {
      double var5 = this.spacingShift >= 0 ? (var1 - this.originX) * this.invSpacing : (var1 - this.originX) / this.spacing;
      double var7 = this.spacingShift >= 0 ? (var3 - this.originZ) * this.invSpacing : (var3 - this.originZ) / this.spacing;
      int var9 = this.width - 2;
      int var10 = Math.clamp((long)Math.floor(var5), 0, var9);
      int var11 = Math.clamp((long)Math.floor(var7), 0, var9);
      double var12 = Math.clamp(var5 - var10, 0.0, 1.0);
      double var14 = Math.clamp(var7 - var11, 0.0, 1.0);
      int var16 = var11 * this.width + var10;
      double var17 = TerrainNoise.lerp(this.height[var16], this.height[var16 + 1], var12);
      double var19 = TerrainNoise.lerp(this.height[var16 + this.width], this.height[var16 + this.width + 1], var12);
      return TerrainNoise.lerp(var17, var19, var14);
   }

   /** Broad landform signals for ecology. Sample only the region halo, not an adjacent unloaded tile.
    * out = gradient magnitude, signed crown (hollow < 0), aspect toward prevailing exposure. */
   public void ecologicalShape(int x, int z, double[] out) {
      int r = Math.min(24, 2 * this.spacing);
      double west = baseHeightAt(x-r,z), east = baseHeightAt(x+r,z);
      double north = baseHeightAt(x,z-r), south = baseHeightAt(x,z+r);
      double dx = (east-west)/(2*r), dz = (south-north)/(2*r);
      double grade = Math.hypot(dx,dz);
      out[0] = grade;
      out[1] = baseHeightAt(x,z) - 0.25 * (west+east+north+south);
      out[2] = -(0.65*dx+0.76*dz) / Math.max(0.35,grade);
   }

   public double scottishWeightAt(int var1, int var2) {
      return BiomeClimate.scottishWeight(this.detailSeed, var1, var2);
   }

   public double coastalSeaWeightAt(int var1, int var2) {
      return BiomeClimate.coastalSeaWeight(this.detailSeed, var1, var2);
   }

   public double borealPlainWeightAt(int var1, int var2) {
      return BiomeClimate.borealPlainWeight(this.detailSeed, var1, var2);
   }

   public double volcanicWeightAt(int var1, int var2) {
      return BiomeClimate.volcanicHighlandWeight(this.detailSeed, var1, var2);
   }

   public double heightAt(double var1, double var3) {
      double var5 = this.baseHeightAt(var1, var3);
      if (this.alpineDetail && !(var5 <= 84.0)) {
         return this.heightAtDetailed(var1, var3, var5);
      } else if (!(var5 < this.lowestLakeLevel - 1) && !(var5 >= this.highestLakeLevel)) {
         int var7 = (int)var1;
         int var8 = (int)var3;
         return var7 != var1 || var8 != var3 || var7 == 0 && Double.doubleToRawLongBits(var1) != 0L || var8 == 0 && Double.doubleToRawLongBits(var3) != 0L
            ? var5
            : this.closeShallowLakeBank(var7, var8, var5);
      } else {
         return var5;
      }
   }

   private double heightAtDetailed(double var1, double var3, double var5) {
      int var7 = (int)var1;
      int var8 = (int)var3;
      if (var7 == var1 && var8 == var3 && (var7 != 0 || Double.doubleToRawLongBits(var1) == 0L) && (var8 != 0 || Double.doubleToRawLongBits(var3) == 0L)) {
         int var9 = var7 & 31 | (var8 & 7) << 5;
         long var10 = (long)var7 << 32 | var8 & 4294967295L;
         RegionMap.HeightCache var12 = HEIGHT_CACHE.get();
         if (var12.rid[var9] == this.id && var12.key[var9] == var10) {
            return var12.val[var9];
         } else {
            double var13 = this.detailedHeightAt(var1, var3, var5);
            if (!(var13 < this.lowestLakeLevel - 1) && !(var13 >= this.highestLakeLevel)) {
               var13 = this.closeShallowLakeBank(var7, var8, var13);
            }

            var12.rid[var9] = this.id;
            var12.key[var9] = var10;
            var12.val[var9] = var13;
            return var13;
         }
      } else {
         return this.detailedHeightAt(var1, var3, var5);
      }
   }

   private double closeShallowLakeBank(int var1, int var2, double var3) {
      int var5 = this.spacingShift >= 0 ? var1 - this.originX & this.spacingMask : Math.floorMod(var1 - this.originX, this.spacing);
      int var6 = this.spacingShift >= 0 ? var2 - this.originZ & this.spacingMask : Math.floorMod(var2 - this.originZ, this.spacing);
      boolean var7 = var5 == 0;
      boolean var8 = var5 == this.spacing - 1;
      boolean var9 = var6 == 0;
      boolean var10 = var6 == this.spacing - 1;
      if ((var7 || var8 || var9 || var10) && this.waterAt(var1, var2) == 0) {
         int var11 = (int)Math.floor(var3) + 1;
         boolean var12 = var7 && this.floodedAtLevel(var1 - 1, var2, var11)
            || var8 && this.floodedAtLevel(var1 + 1, var2, var11)
            || var9 && this.floodedAtLevel(var1, var2 - 1, var11)
            || var10 && this.floodedAtLevel(var1, var2 + 1, var11);
         return var12 ? var11 : var3;
      } else {
         return var3;
      }
   }

   private boolean floodedAtLevel(int var1, int var2, int var3) {
      return this.waterAt(var1, var2) == var3 && this.detailedHeightAt(var1, var2) < var3;
   }

   private double detailedHeightAt(double var1, double var3) {
      return this.detailedHeightAt(var1, var3, this.baseHeightAt(var1, var3));
   }

   private double detailedHeightAt(double var1, double var3, double var5) {
      if (this.alpineDetail && !(var5 <= 84.0)) {
         double sw = BiomeClimate.scottishWeight(this.detailSeed, var1, var3);
         double bw = BiomeClimate.borealPlainWeight(this.detailSeed, var1, var3);
         double vw = BiomeClimate.volcanicHighlandWeight(this.detailSeed, var1, var3);
         double cragProvince = Math.min(1.0, sw + 0.55 * vw);
         if (cragProvince <= 0.001 && var5 <= 102.0) {
            return var5;
         }
         double var7 = (this.baseHeightAt(var1 + 3.0, var3) - this.baseHeightAt(var1 - 3.0, var3)) / 6.0;
         double var9 = (this.baseHeightAt(var1, var3 + 3.0) - this.baseHeightAt(var1, var3 - 3.0)) / 6.0;
         double var11 = Math.sqrt(var7 * var7 + var9 * var9);
         double elevMin = TerrainNoise.lerp(102.0, 84.0, cragProvince);
         double elevMax = TerrainNoise.lerp(185.0, 124.0, cragProvince);
         double var13 = TerrainNoise.smooth(elevMin, elevMax, var5);
         double slopeMin = TerrainNoise.lerp(0.32, 0.16, cragProvince);
         double slopeMax = TerrainNoise.lerp(0.90, 0.56, cragProvince);
         double var15 = TerrainNoise.smooth(slopeMin, slopeMax, var11);
         double var17 = var13 * var15;
         if (var17 <= 0.0) {
            return var5;
         } else {
            double var19 = 1.0 / Math.max(0.25, var11);
            double var21 = var7 * var19;
            double var23 = var9 * var19;
            double var25 = var1 + 6.5 * TerrainNoise.sample(this.detailSeed + 901L, var1, var3, 36.0);
            double var27 = var3 + 6.5 * TerrainNoise.sample(this.detailSeed + 902L, var1, var3, 36.0);
            double var29 = 15.0;
            double var31 = 1.0 - Math.abs(TerrainNoise.sample(this.detailSeed + 903L, var25, var27, 21.0));
            double var33 = 1.0 - Math.abs(TerrainNoise.sample(this.detailSeed + 903L, var25 + var21 * var29, var27 + var23 * var29, 21.0));
            double var35 = 1.0 - Math.abs(TerrainNoise.sample(this.detailSeed + 903L, var25 - var21 * var29, var27 - var23 * var29, 21.0));
            double var37 = 0.25 * var35 + 0.5 * var31 + 0.25 * var33;
            double var39 = (var37 * var37 - 0.36) * TerrainNoise.lerp(4.2, 2.5, cragProvince);
            double var41 = Math.clamp(0.35 + 1.05 * var37, 0.25, 1.0);
            double var43 = 7.5;
            double var45 = 1.0 - Math.abs(TerrainNoise.sample(this.detailSeed + 905L, var25, var27, 11.0));
            double var47 = 1.0 - Math.abs(TerrainNoise.sample(this.detailSeed + 905L, var25 + var21 * var43, var27 + var23 * var43, 11.0));
            double var49 = 1.0 - Math.abs(TerrainNoise.sample(this.detailSeed + 905L, var25 - var21 * var43, var27 - var23 * var43, 11.0));
            double var51 = 0.25 * var49 + 0.5 * var45 + 0.25 * var47;
            double var53 = (var51 * var51 - 0.36) * 3.0 * var41 * TerrainNoise.lerp(1.0, 1.08, cragProvince);
            double var55 = TerrainNoise.sample(this.detailSeed + 907L, var1, var3, 5.4) * TerrainNoise.lerp(1.10, 1.65, cragProvince) * var41;
            double cragMicro = 0.0;
            if (cragProvince > 0.001) {
               double cragF = 1.0 - Math.abs(TerrainNoise.sample(this.detailSeed + 909L, var25, var27, 4.0));
               cragMicro = (cragF * cragF - 0.35) * 1.85 * cragProvince * var41;
            }
            double strataElevMin = TerrainNoise.lerp(155.0, 108.0, cragProvince);
            double strataElevMax = TerrainNoise.lerp(295.0, 195.0, cragProvince);
            double strataSlopeMin = TerrainNoise.lerp(0.72, 0.45, cragProvince);
            double strataSlopeMax = TerrainNoise.lerp(1.38, 1.12, cragProvince);
            double var57 = TerrainNoise.smooth(strataElevMin, strataElevMax, var5) * TerrainNoise.smooth(strataSlopeMin, strataSlopeMax, var11);
            double var59 = 0.0;
            if (var57 > 0.0) {
               double var61 = 16.0 * TerrainNoise.sample(this.detailSeed + 908L, var1, var3, 125.0);
               double strataStep = TerrainNoise.lerp(14.0, 10.5, cragProvince);
               double var63 = (var5 + var61) / strataStep;
               double var65 = var63 - Math.floor(var63);
               var59 = (TerrainNoise.smooth(0.22, 0.76, var65) - var65) * TerrainNoise.lerp(3.6, 3.4, cragProvince) * var57;
            }

            double var67 = (var39 + var53 + var55 + cragMicro) * var17 + var59;
            if (sw > 0.0 || bw > 0.0 || vw > 0.0) {
               var67 *= TerrainNoise.lerp(1.0, 1.06, sw)
                  * TerrainNoise.lerp(1.0, 0.18, bw)
                  * TerrainNoise.lerp(1.0, 1.08, vw);
               if (vw > 0.35) {
                  double b = WorldHeightField.geothermalBasinMask(this.detailSeed, var1, var3);
                  var67 *= 1.0 - TerrainNoise.smooth(0.15, 0.45, b);
               }
            }
            if (var5 < 118.0) {
               var67 *= 1.0 - TerrainNoise.smooth(0.15, 0.55, WorldHeightField.riverValleyMask(this.detailSeed, var1, var3));
            }
            double var68 = var5 + var67;
            // Only already dry inland terrain can reveal a shelf. Keep the land near
            // the water lattice fixed, including high source lakes and river banks.
            if (gradedShores && var5>107 && var5<337 && var11>.28 && var11<2.10
                  && bw+vw<.91) {
                double ledge=BedrockBenches.sculpt(detailSeed,var1,var3,var68,var5,var11,sw,bw,vw);
                if(ledge!=var68)var68=Math.fma(dryShelfWeight(var1,var3),ledge-var68,var68);
            }
            return var68 <= 685.0 ? var68 : 685.0 + (var68 - 685.0) / (1.0 + (var68 - 685.0) / 14.0);
         }
      } else {
         return var5;
      }
   }

   private double dryShelfWeight(double x,double z) {
      // Continuous attenuation rather than a hard switch at a sampled water-cell
      // edge. Two-node margin fits inside the existing three-node region halo.
      double px=(x-originX)/spacing,pz=(z-originZ)/spacing;
      int gx=Math.clamp((long)Math.floor(px),0,width-1),gz=Math.clamp((long)Math.floor(pz),0,width-1);
      double min=4.0;
      for(int j=Math.max(0,gz-2);j<=Math.min(width-1,gz+2);j++)
         for(int i=Math.max(0,gx-2);i<=Math.min(width-1,gx+2);i++)if(water[j*width+i]!=0) {
            double a=px-i,b=pz-j;min=Math.min(min,a*a+b*b);
         }
      return TerrainNoise.smooth(.90,4.0,min);
   }

   public double detailAt(int var1, int var2) {
      double var3 = this.baseHeightAt(var1, var2);
      if (this.alpineDetail && !(var3 <= 84.0)) {
         return this.heightAtDetailed(var1, var2, var3) - var3;
      } else {
         return !(var3 < this.lowestLakeLevel - 1) && !(var3 >= this.highestLakeLevel) ? this.closeShallowLakeBank(var1, var2, var3) - var3 : 0.0;
      }
   }

   public double curvatureAt(int var1, int var2) {
      double var3 = this.baseHeightAt(var1, var2);
      double var5 = 0.25
         * (this.baseHeightAt(var1 + 4, var2) + this.baseHeightAt(var1 - 4, var2) + this.baseHeightAt(var1, var2 + 4) + this.baseHeightAt(var1, var2 - 4));
      double var7 = 0.25
         * (this.baseHeightAt(var1 + 10, var2) + this.baseHeightAt(var1 - 10, var2) + this.baseHeightAt(var1, var2 + 10) + this.baseHeightAt(var1, var2 - 10));
      double var9 = this.heightAt(var1, var2);
      double var11 = 0.25 * (this.heightAt(var1 + 2, var2) + this.heightAt(var1 - 2, var2) + this.heightAt(var1, var2 + 2) + this.heightAt(var1, var2 - 2));
      return (var3 - var5) * 0.45 + (var3 - var7) * 0.16 + (var9 - var11) * 0.55;
   }

   public double aspectAt(int var1, int var2) {
      double var3 = (this.baseHeightAt(var1 + 3, var2) - this.baseHeightAt(var1 - 3, var2)) / 6.0;
      double var5 = (this.baseHeightAt(var1, var2 + 3) - this.baseHeightAt(var1, var2 - 3)) / 6.0;
      double var7 = Math.sqrt(var3 * var3 + var5 * var5);
      return var7 < 0.04 ? 0.0 : -(var3 * 0.65 + var5 * 0.76) / Math.max(0.35, var7);
   }

   public int waterAt(int var1, int var2) {
      int var3 = this.width - 2;
      int var4 = this.spacingShift >= 0
         ? Math.clamp((long)(var1 - this.originX >> this.spacingShift), 0, var3)
         : Math.clamp((long)Math.floorDiv(var1 - this.originX, this.spacing), 0, var3);
      int var5 = this.spacingShift >= 0
         ? Math.clamp((long)(var2 - this.originZ >> this.spacingShift), 0, var3)
         : Math.clamp((long)Math.floorDiv(var2 - this.originZ, this.spacing), 0, var3);
      int var6 = var5 * this.width + var4;
      return Math.max(Math.max(this.water[var6], this.water[var6 + 1]), Math.max(this.water[var6 + this.width], this.water[var6 + this.width + 1]));
   }

   public int shoreLevelAt(int var1, int var2) {
      if (this.gradedShores && this.highestLakeLevel == 0) {
         return 0;
      } else {
         int var3 = this.floodedLevelAt(var1 + 5, var2);
         int var4 = this.floodedLevelAt(var1 - 5, var2);
         int var5 = this.floodedLevelAt(var1, var2 - 5);
         int var6 = this.floodedLevelAt(var1, var2 + 5);
         return Math.max(Math.max(var3, var4), Math.max(var5, var6));
      }
   }

   private int floodedLevelAt(int var1, int var2) {
      int var3 = this.waterAt(var1, var2);
      return var3 > 0 && this.heightAt(var1, var2) < var3 ? var3 : 0;
   }

   public boolean gradedShores() {
      return this.gradedShores;
   }

   public double slopeAt(int var1, int var2) {
      double var3 = (this.heightAt(var1 + 2, var2) - this.heightAt(var1 - 2, var2)) / 4.0;
      double var5 = (this.heightAt(var1, var2 + 2) - this.heightAt(var1, var2 - 2)) / 4.0;
      return Math.sqrt(var3 * var3 + var5 * var5);
   }

   private static final class HeightCache {
      final long[] rid = new long[256];
      final long[] key = new long[256];
      final double[] val = new double[256];
   }
}
