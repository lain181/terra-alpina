package dev.terraalpina.terrain;

import java.util.Arrays;

final class GlacialLakes implements RegionalHydrology {
   static final int CELL = 2304;
   private static final int EXTENT = 704;
   private static final int HOME_LAKE = Integer.MIN_VALUE;
   private static final int MIN_CARVED_BED = -48;
   private final long seed;
   private final HeightField.Area heights;
   private final GlacialValley valley;
   private final RegionCache<GlacialLakes.Lake> basins;
   private final int spacing;
   private final int passes;
   private final int homeX;
   private final int homeZ;
   private final boolean layered;
   private final boolean deepBasins;
   private final boolean gradedShores;
   private final boolean coherentBasins;
   private final boolean greatLakes;
   private final ExpandedLakes expanded;
   private final LakeInfill infill;

   GlacialLakes(long var1, HeightField.Area var3, GlacialValley var4, WorldgenConfig var5) {
      this.seed = var1;
      this.heights = var3;
      this.valley = var4;
      this.layered = var5.generation() >= 4;
      this.deepBasins = var5.generation() >= 5;
      this.gradedShores = var5.generation() >= 17;
      this.greatLakes = var5.generation() >= WorldgenConfig.GREAT_LAKES;
      this.coherentBasins = var5.generation() >= 22;
      this.spacing = var5.quality().spacing;
      this.passes = var5.quality().erosionPasses;
      this.homeX = this.snap(var4.x(725.0, 0.0));
      this.homeZ = this.snap(var4.z(725.0, 0.0));
      this.basins = new RegionCache<>(var5.cacheRegions(), this::buildBasin);
      this.expanded = var5.generation() >= 14 ? new ExpandedLakes(var1, var3, var5, this.homeX, this.homeZ) : null;
      this.infill = var5.generation() >= WorldgenConfig.LAKE_DISTRICTS ? new LakeInfill(seed, this, expanded, basins, homeX, homeZ, heights) : null;
   }

   @Override
   public void carveLakes(int var1, int var2, int var3, int var4, float[] var5, short[] var6) {
      int var7 = var1 + (var4 - 1) * var3;
      int var8 = var2 + (var4 - 1) * var3;
      if (var1 <= this.homeX + 704 && var7 >= this.homeX - 704 && var2 <= this.homeZ + 704 && var8 >= this.homeZ - 704) {
         this.basins.get(Integer.MIN_VALUE, 0).copyTo(var1, var2, var3, var4, var5, var6);
      }

      for (int var9 = Math.floorDiv(var2, 2304); var9 <= Math.floorDiv(var8, 2304); var9++) {
         for (int var10 = Math.floorDiv(var1, 2304); var10 <= Math.floorDiv(var7, 2304); var10++) {
            GlacialLakes.Lake var11 = this.basins.get(var10, var9);
            if (this.touchesCustomHydro(var11)) {
               var11 = GlacialLakes.Lake.EMPTY;
            }
            if (this.expanded == null) {
               var11.copyTo(var1, var2, var3, var4, var5, var6);
            } else {
               GlacialLakes.Lake var12 = this.expanded.largeAt(Math.floorDiv(var10, 2), Math.floorDiv(var9, 2)).lake();
               if (this.touchesCustomHydro(var12)) {
                  var12 = GlacialLakes.Lake.EMPTY;
               }
               GlacialLakes.Lake var13 = this.expanded.riftAt(var10, var9).lake();
               if (this.touchesCustomHydro(var13)) {
                  var13 = GlacialLakes.Lake.EMPTY;
               }
               GlacialLakes.Lake var14 = this.expanded.megaAt(Math.floorDiv(var10, 4), Math.floorDiv(var9, 4)).lake();
               if (!greatLakes && this.touchesCustomHydro(var14)) {
                  var14 = GlacialLakes.Lake.EMPTY;
               }
               if (!var12.overlaps(var11, 56) && !var13.overlaps(var11, 48) && !var14.overlaps(var11, 80)) {
                  var11.copyTo(var1, var2, var3, var4, var5, var6);
               }

               if (greatLakes && var14.width > 0) {
                  // The same mega district can appear in four adjacent cell visits.
                  if (var10 == Math.max(Math.floorDiv(var1,2304),Math.floorDiv(var10,4)*4)
                     && var9 == Math.max(Math.floorDiv(var2,2304),Math.floorDiv(var9,4)*4))
                     placeMega(var14,var1,var2,var3,var4,var5,var6);
               } else var14.copyTo(var1, var2, var3, var4, var5, var6);
               var12.copyTo(var1, var2, var3, var4, var5, var6);
               var13.copyTo(var1, var2, var3, var4, var5, var6);
            }
         }
      }
      if (infill != null) infill.carve(var1,var2,var3,var4,var5,var6);
   }

   // Preserve existing wet channel beds through the graded shore. Only blend
   // stages close enough to meet without forming a steep artificial cascade.
   private void placeMega(Lake l,int x0,int z0,int step,int n,float[] h,short[] water) {
      int pad=192;
      if(x0+(n-1)*step<l.x-pad || x0>l.x+(l.width-1)*l.spacing+pad ||
         z0+(n-1)*step<l.z-pad || z0>l.z+(l.rows-1)*l.spacing+pad) return;
      float[] original=h.clone();
      l.copyTo(x0,z0,step,n,h,water);
      for(int i=0;i<h.length;i++) {
         if(water[i]!=0) continue;
         int x=x0+i%n*step,z=z0+i/n*step;
         int stage=WorldHeightField.riverWaterLevelAt(seed,x,z);
         if(stage<=0 || original[i]>=stage || Math.abs(stage-l.level)>16) continue;
         int u=Math.floorDiv(x-l.x,l.spacing),v=Math.floorDiv(z-l.z,l.spacing);
         int r=pad/l.spacing+1, best=pad*pad;
         for(int b=Math.max(0,v-r);b<=Math.min(l.rows-1,v+r);b++)
            for(int a=Math.max(0,u-r);a<=Math.min(l.width-1,u+r);a++)
               if(Float.isFinite(l.bed[b*l.width+a])) {
                  int dx=l.x+a*l.spacing-x,dz=l.z+b*l.spacing-z;
                  best=Math.min(best,dx*dx+dz*dz);
               }
         if(best>=pad*pad) continue;
         double t=TerrainNoise.smooth(24,pad,Math.sqrt(best));
         int level=(int)Math.round(TerrainNoise.lerp(l.level,stage,t));
         h[i]=original[i]+(level-stage);
         water[i]=(short)level;
      }
   }

   boolean touchesCustomHydro(GlacialLakes.Lake lake) {
      if (lake.width == 0) {
         return false;
      }
      int minX = lake.x - 128;
      int minZ = lake.z - 128;
      int maxX = lake.x + (lake.width - 1) * lake.spacing + 128;
      int maxZ = lake.z + (lake.rows - 1) * lake.spacing + 128;
      for (int iz = 0; iz <= 18; iz++) {
         double z = TerrainNoise.lerp(minZ, maxZ, iz / 18.0);
         for (int ix = 0; ix <= 18; ix++) {
            double x = TerrainNoise.lerp(minX, maxX, ix / 18.0);
            if (BiomeClimate.oceanWeight(this.seed, x, z) > 0.001
               || WorldHeightField.riverValleyMask(this.seed, x, z) > 0.02
               || BiomeClimate.borealPlainWeight(this.seed, x, z) > 0.32
               || BiomeClimate.volcanicHighlandWeight(this.seed, x, z) > 0.22) {
               return true;
            }
         }
      }
      return false;
   }

   private GlacialLakes.Lake buildBasin(int var1, int var2) {
      if (var1 == Integer.MIN_VALUE) {
         return this.fill(this.homeX, this.homeZ, this.valley, 509.0, 174.0, TerrainNoise.hash(this.seed, 555L, 19L));
      } else {
         long var3 = TerrainNoise.hash(this.seed + 555L, var1, var2);
         if (TerrainNoise.unit(var3) < 0.26) {
            return GlacialLakes.Lake.EMPTY;
         } else {
            int var5 = var1 * 2304;
            int var6 = var2 * 2304;
            HeightField var7 = this.heights.forArea(var5, var6, var5 + 2304, var6 + 2304);
            GlacialLakes.Site var8 = null;

            for (short var9 = 768; var9 <= 1536; var9 += 128) {
               for (short var10 = 768; var10 <= 1536; var10 += 128) {
                  long var11 = TerrainNoise.hash(var3, var10, var9);
                  int var13 = this.snap(var5 + var10 + (int)(var11 & 63L) - 32);
                  int var14 = this.snap(var6 + var9 + (int)(var11 >>> 8 & 63L) - 32);
                  if ((long)var13 * var13 + (long)var14 * var14 >= 4928400L) {
                     double var15 = var7.elevation(var13, var14);
                     if (!(var15 > 113.0)) {
                        for (int var17 = 0; var17 < 6; var17++) {
                           double var18 = (var17 + 0.25 * TerrainNoise.unit(var11)) * Math.PI / 6.0;
                           GlacialValley var20 = new GlacialValley(StrictMath.cos(var18), StrictMath.sin(var18));
                           double var21 = var7.elevation(var13 + (int)var20.x(183.0, 0.0), var14 + (int)var20.z(183.0, 0.0));
                           double var23 = var7.elevation(var13 - (int)var20.x(183.0, 0.0), var14 - (int)var20.z(183.0, 0.0));
                           double var25 = Math.min(var15, Math.min(var21, var23));
                           double var27 = Math.max(var15, Math.max(var21, var23));
                           if (!(var27 - var25 > 16.0)) {
                              double var29 = var7.elevation(var13 + (int)var20.x(0.0, 205.0), var14 + (int)var20.z(0.0, 205.0));
                              double var31 = var7.elevation(var13 - (int)var20.x(0.0, 205.0), var14 - (int)var20.z(0.0, 205.0));
                              double var33 = (var27 - var25) * 1.5
                                 + var15 * 0.34
                                 - 0.17 * Math.clamp((var29 + var31) * 0.5 - var15, -18.0, 63.0)
                                 + 3.0 * TerrainNoise.unit(TerrainNoise.hash(var11, var17, 13L));
                              if (var8 == null || var33 < var8.score) {
                                 var8 = new GlacialLakes.Site(var13, var14, var20, var33);
                              }
                           }
                        }
                     }
                  }
               }
            }

            return var8 == null
               ? GlacialLakes.Lake.EMPTY
               : this.fill(
                  var8.x,
                  var8.z,
                  var8.direction,
                  TerrainNoise.lerp(307.0, 520.0, TerrainNoise.unit(TerrainNoise.hash(var3, 1L, 2L))),
                  TerrainNoise.lerp(105.0, 219.0, TerrainNoise.unit(TerrainNoise.hash(var3, 2L, 1L))),
                  var3
               );
         }
      }
   }

   private GlacialLakes.Lake fill(int var1, int var2, GlacialValley var3, double var4, double var6, long var8) {
      int var10 = 704 / this.spacing;
      int var11 = var10 * 2 + 1;
      int var12 = var10 * var11 + var10;
      float[] var13 = TerrainGenerator.erodedGrid(this.heights, var1 - 704, var2 - 704, this.spacing, var11, this.passes);
      float[] var14 = new float[var13.length];
      float[] var15 = new float[var13.length];
      float[] var16 = this.deepBasins ? new float[var13.length] : null;
      int[] var17 = new int[var13.length];
      boolean[] var18 = new boolean[var13.length];
      double var19 = TerrainNoise.lerp(-72.0, 72.0, TerrainNoise.unit(TerrainNoise.hash(var8, 4L, 0L)));
      double var21 = TerrainNoise.lerp(-0.29, 0.29, TerrainNoise.unit(TerrainNoise.hash(var8, 5L, 0L)));
      double var23 = TerrainNoise.lerp(26.0, 42.0, TerrainNoise.unit(TerrainNoise.hash(var8, 6L, 0L)));
      double var25 = TerrainNoise.lerp(-0.25, 0.23, TerrainNoise.unit(TerrainNoise.hash(var8, 7L, 0L)));
      double var27 = TerrainNoise.lerp(-0.29, 0.29, TerrainNoise.unit(TerrainNoise.hash(var8, 8L, 0L)));
      double var29 = TerrainNoise.lerp(49.0, 67.0, TerrainNoise.unit(TerrainNoise.hash(var8, 9L, 0L)));
      LakeShore var31 = LakeShore.fromSeed(var8);

      for (int var32 = 0; var32 < var11; var32++) {
         for (int var33 = 0; var33 < var11; var33++) {
            int var34 = (var33 - var10) * this.spacing;
            int var35 = (var32 - var10) * this.spacing;
            double var36 = var3.along(var34, var35) / var4;
            double var38 = var3.across(var34, var35);
            double var40 = var38 - var19 * var36 * var36 - 32.0 * TerrainNoise.sample(var8 + 31L, var36 * 350.0, 0.0, 143.0);
            double var42 = 1.0 + var21 * var36 + 0.23 * TerrainNoise.sample(var8 + 21L, var36 * 410.0, var40 * 0.22, 136.0);
            double var44 = var40 / (var6 * Math.max(0.48, var42));
            double var46 = var36 * var36 + var44 * var44 + 0.24 * TerrainNoise.sample(var8 + 29L, var1 + var34, var2 + var35, 75.0);
            if (this.layered) {
               var46 += 0.84 * var31.headlands(var36, var38 / var6) - 0.62 * var31.bay(var36, var38 / var6);
               var46 += 0.086 * TerrainNoise.sample(var8 + 34L, var1 + var34, var2 + var35, 42.0);
            }

            double var48 = this.layered ? TerrainNoise.smooth(0.41, 0.98, var46) : 0.0;
            double var50 = 9.0 - (var23 + 9.0) * (1.0 - TerrainNoise.smooth(0.06, 1.31, var46));
            int var52 = var32 * var11 + var33;
            var15[var52] = (float)TerrainNoise.lerp(var50, Math.max(-4.5, var50), 0.62 * var48);
            if (var16 != null && var15[var52] < 0.0F) {
               double var53 = var36 - var25;
               double var55 = var44 - var27 - 0.15 * var53;
               double var57 = (1.0 - TerrainNoise.smooth(0.06, 0.74, Math.abs(var53))) * (1.0 - TerrainNoise.smooth(0.12, 0.79, Math.abs(var55)));
               var16[var52] = (float)(var29 * var57);
            }
         }
      }

      int var59 = (int)Math.floor(var13[var12]) - 1;

      for (int var60 = var59; var60 >= var59 - 22; var60 -= 3) {
         for (int var61 = 0; var61 < var13.length; var61++) {
            if (this.gradedShores && var15[var61] < 0.0F) {
               double var63 = (1.0 - TerrainNoise.smooth(4.0, 30.0, var13[var61] - var60)) * TerrainNoise.smooth(0.0, 9.0, -var15[var61]);
               var14[var61] = (float)Math.min((double)var13[var61], Math.max(var13[var61] - 49.0 * var63, (double)(var60 + var15[var61])));
            } else {
               var14[var61] = var13[var61] <= var60 + 27 && var15[var61] < 0.0F
                  ? Math.min(var13[var61], Math.max(var13[var61] - 49.0F, var60 + var15[var61]))
                  : var13[var61];
            }
         }

         Arrays.fill(var18, false);
         int var62 = ValleyLakes.flood(var14, var17, var18, var11, var12, var60);
         int var64 = var62 * this.spacing * this.spacing;
         if (var60 > 20 && var64 >= 30000 && var64 <= 480000) {
            if (var16 != null) {
               shapeFloodedBed(var60, var13, var14, var16, var17, var62, var18, var11);
            }

            if (this.gradedShores) {
               return this.coherentBasins
                   ? BasinLakeMargins.trim(var8, var1 - 704, var2 - 704, this.spacing, var11, (short)var60, var13, var14, var17, var18)
                   : LakeMargins.trim(var8, var1 - 704, var2 - 704, this.spacing, var11, (short)var60, var13, var14, var17, var18);
            }

            return GlacialLakes.Lake.trim(var1 - 704, var2 - 704, this.spacing, var11, (short)var60, var14, var17, var62);
         }
      }

      return GlacialLakes.Lake.EMPTY;
   }

   private static void shapeFloodedBed(int var0, float[] var1, float[] var2, float[] var3, int[] var4, int var5, boolean[] var6, int var7) {
      for (int var8 = 0; var8 < var5; var8++) {
         int var9 = var4[var8];
         if (surroundedByWater(var6, var9, var7)) {
            double var10 = var0 - var2[var9];
            double var12 = 6.0 * TerrainNoise.smooth(1.0, 10.0, var10) * (1.0 - TerrainNoise.smooth(12.0, 25.0, var10));
            double var14 = var3[var9] * TerrainNoise.smooth(5.0, 23.0, var10);
            var2[var9] = (float)Math.min((double)var1[var9], Math.max(-48.0, var0 - (var10 - var12 + var14)));
         }
      }
   }

   private static boolean surroundedByWater(boolean[] var0, int var1, int var2) {
      for (int var3 = var1 - var2; var3 <= var1 + var2; var3 += var2) {
         if (!var0[var3 - 1] || !var0[var3] || !var0[var3 + 1]) {
            return false;
         }
      }

      return true;
   }

   private int snap(double var1) {
      return (int)Math.round(var1 / this.spacing) * this.spacing;
   }

   record Lake(int x, int z, int width, int rows, short level, float[] bed, float[] rim, int spacing, boolean naturalShore) {
      static final GlacialLakes.Lake EMPTY = new GlacialLakes.Lake(0, 0, 0, 0, (short)0, new float[0], null, 1, false);

      boolean overlaps(GlacialLakes.Lake var1, int var2) {
         return this.width > 0
            && var1.width > 0
            && this.x <= var1.x + (var1.width - 1) * var1.spacing + var2
            && var1.x <= this.x + (this.width - 1) * this.spacing + var2
            && this.z <= var1.z + (var1.rows - 1) * var1.spacing + var2
            && var1.z <= this.z + (this.rows - 1) * this.spacing + var2;
      }

      static GlacialLakes.Lake trim(int var0, int var1, int var2, int var3, short var4, float[] var5, int[] var6, int var7) {
         return trim(var0, var1, var2, var3, var4, var5, var6, var7, null, false);
      }

      static GlacialLakes.Lake trim(int var0, int var1, int var2, int var3, short var4, float[] var5, int[] var6, int var7, float[] var8, boolean var9) {
         int var10 = var3;
         int var11 = var3;
         int var12 = 0;
         int var13 = 0;

         for (int var14 = 0; var14 < var7; var14++) {
            int var15 = var6[var14] % var3;
            int var16 = var6[var14] / var3;
            var10 = Math.min(var10, var15);
            var11 = Math.min(var11, var16);
            var12 = Math.max(var12, var15);
            var13 = Math.max(var13, var16);
         }

         if (var8 != null) {
            for (int var19 = 0; var19 < var8.length; var19++) {
               if (!Float.isNaN(var8[var19])) {
                  var10 = Math.min(var10, var19 % var3);
                  var11 = Math.min(var11, var19 / var3);
                  var12 = Math.max(var12, var19 % var3);
                  var13 = Math.max(var13, var19 / var3);
               }
            }
         }

         int var20 = var12 - var10 + 1;
         int var21 = var13 - var11 + 1;
         float[] var22 = new float[var20 * var21];
         Arrays.fill(var22, Float.NaN);

         for (int var17 = 0; var17 < var7; var17++) {
            var22[(var6[var17] / var3 - var11) * var20 + var6[var17] % var3 - var10] = var5[var6[var17]];
         }

         float[] var23 = var8 == null ? null : new float[var22.length];
         if (var23 != null) {
            for (int var18 = 0; var18 < var21; var18++) {
               System.arraycopy(var8, (var11 + var18) * var3 + var10, var23, var18 * var20, var20);
            }
         }

         return new GlacialLakes.Lake(var0 + var10 * var2, var1 + var11 * var2, var20, var21, var4, var22, var23, var2, var9);
      }

      void copyTo(int var1, int var2, int var3, int var4, float[] var5, short[] var6) {
         if (this.width != 0) {
            if (this.spacing != var3) {
               this.copyResampled(var1, var2, var3, var4, var5, var6);
            } else {
               int var7 = (this.x - var1) / var3;
               int var8 = (this.z - var2) / var3;

               for (int var9 = Math.max(0, -var8); var9 < Math.min(this.rows, var4 - var8); var9++) {
                  for (int var10 = Math.max(0, -var7); var10 < Math.min(this.width, var4 - var7); var10++) {
                     int var11 = var9 * this.width + var10;
                     int var12 = (var9 + var8) * var4 + var10 + var7;
                     float var13 = this.bed[var11];
                     if (!Float.isNaN(var13)) {
                        var5[var12] = var13;
                        var6[var12] = this.level;
                     } else if (this.rim != null && !Float.isNaN(this.rim[var11])) {
                        var5[var12] = this.naturalShore ? this.rim[var11] : Math.min(var5[var12], this.rim[var11]);
                     }
                  }
               }
            }
         }
      }

      private void copyResampled(int var1, int var2, int var3, int var4, float[] var5, short[] var6) {
         int var7 = this.x + (this.width - 1) * this.spacing;
         int var8 = this.z + (this.rows - 1) * this.spacing;
         if (var1 <= var7 && var2 <= var8 && var1 + (var4 - 1) * var3 >= this.x && var2 + (var4 - 1) * var3 >= this.z) {
            for (int var9 = 0; var9 < var4; var9++) {
               double var10 = (double)(var2 + var9 * var3 - this.z) / this.spacing;
               if (!(var10 < 0.0) && !(var10 > this.rows - 1)) {
                  int var12 = Math.min((int)var10, this.rows - 2);
                  double var13 = var10 - var12;

                  for (int var15 = 0; var15 < var4; var15++) {
                     double var16 = (double)(var1 + var15 * var3 - this.x) / this.spacing;
                     if (!(var16 < 0.0) && !(var16 > this.width - 1)) {
                        int var18 = Math.min((int)var16, this.width - 2);
                        double var19 = var16 - var18;
                        int var21 = var12 * this.width + var18;
                        double var22 = (1.0 - var19) * (1.0 - var13);
                        double var24 = var19 * (1.0 - var13);
                        double var26 = (1.0 - var19) * var13;
                        double var28 = var19 * var13;
                        double var30 = wetWeight(this.bed[var21], var22)
                           + wetWeight(this.bed[var21 + 1], var24)
                           + wetWeight(this.bed[var21 + this.width], var26)
                           + wetWeight(this.bed[var21 + this.width + 1], var28);
                        int var32 = var9 * var4 + var15;
                        if (this.naturalShore && var30 > 0.0) {
                           double var39 = this.signedHeight(var21) * var22
                              + this.signedHeight(var21 + 1) * var24
                              + this.signedHeight(var21 + this.width) * var26
                              + this.signedHeight(var21 + this.width + 1) * var28;
                           var5[var32] = (float)var39;
                           if (var39 < this.level) {
                              var6[var32] = this.level;
                           }
                        } else if (var30 < 0.5) {
                           if (this.rim != null) {
                              double var33 = wetWeight(this.rim[var21], var22)
                                 + wetWeight(this.rim[var21 + 1], var24)
                                 + wetWeight(this.rim[var21 + this.width], var26)
                                 + wetWeight(this.rim[var21 + this.width + 1], var28);
                              if (var33 > 0.0) {
                                 double var35 = weightedHeight(this.rim[var21], var22)
                                    + weightedHeight(this.rim[var21 + 1], var24)
                                    + weightedHeight(this.rim[var21 + this.width], var26)
                                    + weightedHeight(this.rim[var21 + this.width + 1], var28);
                                 float var37 = (float)TerrainNoise.lerp(var5[var32], var35 / var33, TerrainNoise.smooth(0.02, 0.9, var33));
                                 if (this.naturalShore && var33 >= 0.5) {
                                    var5[var32] = Math.max(this.level + 1.0F, var37);
                                 } else {
                                    var5[var32] = Math.min(var5[var32], var37);
                                 }
                              }
                           }
                        } else {
                           double var38 = this.wetDepth(this.bed[var21], var22)
                              + this.wetDepth(this.bed[var21 + 1], var24)
                              + this.wetDepth(this.bed[var21 + this.width], var26)
                              + this.wetDepth(this.bed[var21 + this.width + 1], var28);
                           float var40 = (float)(this.level - Math.max(0.5, var38 / var30 * TerrainNoise.smooth(0.48, 0.98, var30)));
                           var5[var32] = var40;
                           var6[var32] = this.level;
                        }
                     }
                  }
               }
            }
         }
      }

      private float signedHeight(int var1) {
         if (!Float.isNaN(this.bed[var1])) {
            return this.bed[var1];
         } else {
            return Float.isNaN(this.rim[var1]) ? this.level + 1 : this.rim[var1];
         }
      }

      private static double wetWeight(float var0, double var1) {
         return Float.isNaN(var0) ? 0.0 : var1;
      }

      private static double weightedHeight(float var0, double var1) {
         return Float.isNaN(var0) ? 0.0 : var0 * var1;
      }

      private double wetDepth(float var1, double var2) {
         return Float.isNaN(var1) ? 0.0 : (this.level - var1) * var2;
      }
   }

   private record Site(int x, int z, GlacialValley direction, double score) {
   }
}
