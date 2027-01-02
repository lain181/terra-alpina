package dev.terraalpina.terrain;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;

final class ExpandedLakes {
   private static final int DISTRICT = 4608;
   private static final int AXES = 8;
   private static final int[] WATER_LEVEL_STEPS = new int[]{12, 6, 0, -6, -12, -18, -25};
   private static final double[] ALONG_SAMPLES = new double[]{0.31, 0.6, 0.84};
   private static final int MAX_SCRATCH_LEN = 300000;
   private final long seed;
   private final HeightField.Area heights;
   private final int spacing;
   private final int passes;
   private final int homeX;
   private final int homeZ;
   private final boolean greatLakes, protectRivers;
   private final boolean megaEnabled;
   private final boolean naturalShore;
   private final boolean gradedShores;
   private final boolean coherentBasins;
   private final RegionCache<ExpandedLakes.Basin> megaLakes;
   private final RegionCache<ExpandedLakes.Basin> majorLakes;
   private final RegionCache<ExpandedLakes.Basin> riftLakes;
   private static final ThreadLocal<ExpandedLakes.FillScratch> FILL_SCRATCH = ThreadLocal.withInitial(ExpandedLakes.FillScratch::new);

   ExpandedLakes(long var1, HeightField.Area var3, WorldgenConfig var4, int var5, int var6) {
      this.seed = var1;
      this.heights = var3;
      this.spacing = var4.quality().spacing;
      this.passes = var4.quality().erosionPasses;
      this.homeX = var5;
      this.homeZ = var6;
      int var7 = var4.generation();
      this.protectRivers = var7 >= WorldgenConfig.DELTAS;
      this.greatLakes = var7 >= WorldgenConfig.GREAT_LAKES;
      this.megaEnabled = var7 >= 15;
      this.naturalShore = var7 >= 16;
      this.gradedShores = var7 >= 17;
      this.coherentBasins = var7 >= 22;
      this.megaLakes = new RegionCache<>(8, this::buildMega);
      this.majorLakes = new RegionCache<>(Math.min(24, var4.cacheRegions()), this::buildMajor);
      this.riftLakes = new RegionCache<>(var4.cacheRegions(), this::buildRift);
   }

   ExpandedLakes.Basin largeAt(int var1, int var2) {
      return this.majorLakes.get(var1, var2);
   }

   ExpandedLakes.Basin riftAt(int var1, int var2) {
      return this.riftLakes.get(var1, var2);
   }

   ExpandedLakes.Basin megaAt(int var1, int var2) {
      return this.megaEnabled ? this.megaLakes.get(var1, var2) : ExpandedLakes.Basin.EMPTY;
   }

   private ExpandedLakes.Basin buildMega(int var1, int var2) {
      long var3 = TerrainNoise.hash(this.seed ^ 439624800561L, var1 * 2L + 5L, var2 * 2L - 13L);
      return TerrainNoise.unit(var3) < (this.gradedShores ? 0.5 : 0.58)
         ? this.build(var1 * 4608 * 2, var2 * 4608 * 2, 9216, ExpandedLakes.Profile.MEGA, var3, GlacialLakes.Lake.EMPTY, GlacialLakes.Lake.EMPTY)
         : ExpandedLakes.Basin.EMPTY;
   }

   private ExpandedLakes.Basin buildMajor(int var1, int var2) {
      long var3 = TerrainNoise.hash(this.seed ^ 1888371232567L, var1 * 2L + 1L, var2 * 2L - 3L);
      double var5 = TerrainNoise.unit(var3);
      if (var5 >= 0.82) {
         return ExpandedLakes.Basin.EMPTY;
      } else {
         GlacialLakes.Lake var7 = this.megaAt(Math.floorDiv(var1, 2), Math.floorDiv(var2, 2)).lake();
         if (var5 < (this.gradedShores ? 0.23 : 0.26)) {
            ExpandedLakes.Basin var8 = this.build(var1 * 4608, var2 * 4608, 4608, ExpandedLakes.Profile.GIANT, var3, var7, GlacialLakes.Lake.EMPTY);
            if (var8.lake().width() > 0) {
               return var8;
            }
         }

         return this.build(var1 * 4608, var2 * 4608, 4608, ExpandedLakes.Profile.LARGE, var3, var7, GlacialLakes.Lake.EMPTY);
      }
   }

   private ExpandedLakes.Basin buildRift(int var1, int var2) {
      long var3 = TerrainNoise.hash(this.seed ^ 2526315194329L, var1 * 2L - 3L, var2 * 2L + 1L);
      if (TerrainNoise.unit(var3) >= 0.8) {
         return ExpandedLakes.Basin.EMPTY;
      } else {
         GlacialLakes.Lake var5 = this.largeAt(Math.floorDiv(var1, 2), Math.floorDiv(var2, 2)).lake();
         GlacialLakes.Lake var6 = this.megaAt(Math.floorDiv(var1, 4), Math.floorDiv(var2, 4)).lake();
         return this.build(var1 * 2304, var2 * 2304, 2304, ExpandedLakes.Profile.RIFT, var3, var5, var6);
      }
   }

   private ExpandedLakes.Basin build(int var1, int var2, int var3, ExpandedLakes.Profile var4, long var5, GlacialLakes.Lake var7, GlacialLakes.Lake var8) {
      return build(var1,var2,var3,var4,var5,var7,var8,null);
   }

   /** Same placement, sill, flood, banks, floor and size limits as legacy.
    * Additional candidates get an upstream river/coast prefilter and a final
    * original-footprint exclusion. Legacy calls use exactly their old checks. */
   GlacialLakes.Lake supplement(int cx,int cz,int span,Profile p,long salt,java.util.function.Predicate<GlacialLakes.Lake> accept) {
      return build(cx*span,cz*span,span,p,salt,GlacialLakes.Lake.EMPTY,GlacialLakes.Lake.EMPTY,accept).lake();
   }
   private ExpandedLakes.Basin build(int var1, int var2, int var3, ExpandedLakes.Profile var4, long var5, GlacialLakes.Lake var7, GlacialLakes.Lake var8, java.util.function.Predicate<GlacialLakes.Lake> extra) {
      double var9 = var4.length + var4.lengthSpread * roll(var5, 1L);
      double var11 = var4.breadth + var4.breadthSpread * roll(var5, 2L);
      if(extra!=null && var4==Profile.MEGA && roll(var5,191)<.67) {
         // Same minimum 3.65M wet-block area and depth/carve gate; some inland
         // basins fit a narrower valley instead of demanding an entire plateau.
         var9*=.81;var11*=.91;
      }
      int var13 = var4 == ExpandedLakes.Profile.MEGA ? Math.max(16, this.spacing) : this.spacing;
      int var14 = (int)Math.ceil((var9 * 1.23 + 56.0) / var13) * var13;
      int var15 = var4 == ExpandedLakes.Profile.RIFT ? 176 : (var4 == ExpandedLakes.Profile.MEGA ? 320 : 208);
      int var16 = var14 + 32 + (var4 == ExpandedLakes.Profile.MEGA ? var13 / 2 : 0);
      HeightField var17 = this.heights.forArea(var1, var2, var1 + var3, var2 + var3);
      ArrayList var18 = new ArrayList();
      int var19 = Math.max(0, (var3 - 2 * var16) % var15) / 2;

      for (int var20 = var16 + var19; var20 <= var3 - var16; var20 += var15) {
         for (int var21 = var16 + var19; var21 <= var3 - var16; var21 += var15) {
            long var22 = TerrainNoise.hash(var5, var21, var20);
            int var24 = snap(var1 + var21 + (int)Long.remainderUnsigned(var22, 47L) - 23, var13);
            int var25 = snap(var2 + var20 + (int)Long.remainderUnsigned(var22 >>> 17, 47L) - 23, var13);
            if (!(Math.hypot(var24 - this.homeX, var25 - this.homeZ) < var14 + 790)
               && !(Math.hypot(var24, var25) < var14 + 460)
               && !inside(var7, var24, var25)
               && !inside(var8, var24, var25)) {
               if (extra != null && !LakeInfill.site(seed,var24,var25)) continue;
               double var26 = var17.elevation(var24, var25);
               if (!(var26 < var4.siteMin) && !(var26 > (extra!=null && var4==Profile.MEGA?185:var4.siteMax))) {
                  ExpandedLakes.Site var28 = null;
                  double var29 = 0.48 * roll(var22, 1L);

                  for (int var31 = 0; var31 < 8; var31++) {
                     double var32 = (var31 + var29) * Math.PI / 8.0;
                     GlacialValley var34 = new GlacialValley(Math.cos(var32), Math.sin(var32));
                     if(extra!=null && var4==Profile.MEGA && !inlandAxis(var24,var25,var34,var9,var11)) continue;
                     double var35 = siteScore(var17, var24, var25, var26, var34, var9, var11, var4);
                     if (Double.isFinite(var35) && (var28 == null || var35 < var28.score())) {
                        var28 = new ExpandedLakes.Site(var24, var25, var34, var35);
                     }
                  }

                  if (var28 != null) {
                     var18.add(var28);
                  }
               }
            }
         }
      }

      var18.sort(Comparator.comparingDouble(ExpandedLakes.Site::score));
      if(extra != null && var4 == Profile.MEGA) {
         // The four best legacy probes often sample four variations of the
         // same unsuitable basin. Explore separated axes, with a fixed budget.
         ArrayList<Site> distinct=new ArrayList<>();
         for(Object value:var18){Site v=(Site)value;boolean close=false;
            for(Site other:distinct) if(Math.hypot(v.x()-other.x(),v.z()-other.z())<680){close=true;break;}
            if(!close)distinct.add(v);if(distinct.size()==6)break;
         }
         var18=distinct;
      }
      int var37 = Math.min(var18.size(), extra!=null&&var4==Profile.MEGA?6:var4 == ExpandedLakes.Profile.GIANT ? 3 : 4);

      for (int var38 = 0; var38 < var37; var38++) {
         ExpandedLakes.Site var39 = (ExpandedLakes.Site)var18.get(var38);
         long var23 = TerrainNoise.hash(var5, var39.x(), var39.z());
         GlacialLakes.Lake var40 = this.fill(var39, var4, var9, var11, var14, var13, var23);
         if (greatLakes && var4 == Profile.MEGA && var40.width() > 0 && !inland(var40)) continue;
         if (var40.width() > 0 && !var40.overlaps(var7, 80) && !var40.overlaps(var8, 80) && (extra == null || extra.test(var40))) {
            return new ExpandedLakes.Basin(var4, var40);
         }
      }

      return ExpandedLakes.Basin.EMPTY;
   }

   // Reject axes that are already in the ocean or a routed river before
   // allocating/eroding a multi-million-block flood. The final wet-footprint
   // tests are authoritative; this is just a cheap candidate prefilter.
   private boolean inlandAxis(int x,int z,GlacialValley a,double len,double width){
      for(int i=-1;i<=1;i++)for(int j=-1;j<=1;j++){
          if(i==0&&j==0)continue;
          double u=i*.59*len,v=j*(i==0?.60:.37)*width;
          if(!LakeInfill.site(seed,x+(int)a.x(u,v),z+(int)a.z(u,v)))return false;
      }
      return true;
   }

   // Run once per basin candidate, before reserving space for smaller lakes.
   // Test the flooded footprint and a two-cell buffer, never empty box corners.
   private boolean inland(GlacialLakes.Lake l) {
      if (l.level() <= BiomeClimate.SEA_LEVEL) return false;
      int w=l.width(), h=l.rows(), step=l.spacing();
      boolean[] checked = new boolean[(w+4)*(h+4)];
      for (int i=0;i<w*h;i++) if (Float.isFinite(l.bed()[i])) {
         for (int dz=-2;dz<=2;dz++) for (int dx=-2;dx<=2;dx++) {
            int u=i%w+dx, v=i/w+dz, j=(v+2)*(w+4)+u+2;
            if (checked[j]) continue;
            checked[j]=true;
            int x=l.x()+step*u, z=l.z()+step*v;
            if (BiomeClimate.oceanWeight(seed,x,z)>.02) return false;
            if (protectRivers && WorldHeightField.riverValleyMask(seed,x,z)>.12) return false;
         }
      }
      return true;
   }

   private static double siteScore(HeightField var0, int var1, int var2, double var3, GlacialValley var5, double var6, double var8, ExpandedLakes.Profile var10) {
      if (var10 == ExpandedLakes.Profile.RIFT) {
         double var21 = var8 + 115.0;
         double var22 = sample(var0, var1, var2, var5, 0.0, var21) - var3;
         double var25 = sample(var0, var1, var2, var5, 0.0, -var21) - var3;
         if (!(Math.min(var22, var25) < 25.0) && !((var22 + var25) * 0.5 < 50.0)) {
            double var26 = sample(var0, var1, var2, var5, var6 * 0.52, 0.0) - var3;
            double var27 = sample(var0, var1, var2, var5, -var6 * 0.52, 0.0) - var3;
            return !(Math.max(var26, var27) > 89.0) && !(Math.min(var26, var27) < -73.0)
               ? 0.36 * (Math.abs(var26) + Math.abs(var27)) - 0.24 * Math.min(var22, var25) + 0.1 * Math.abs(var3 - 173.0)
               : Double.POSITIVE_INFINITY;
         } else {
            return Double.POSITIVE_INFINITY;
         }
      } else {
         double var11 = 0.55 * Math.max(0.0, var3 - 85.0);

         for (byte var13 = -1; var13 <= 1; var13 += 2) {
            for (double var17 : ALONG_SAMPLES) {
               double var19 = sample(var0, var1, var2, var5, var13 * var6 * var17, 0.0) - var3;
               var11 += Math.max(0.0, var19 - 12.0) + 0.31 * Math.max(0.0, -var19 - 16.0);
            }

            for (int var23 = -1; var23 <= 1; var23++) {
               double var24 = sample(var0, var1, var2, var5, var23 * var6 * 0.43, var13 * var8 * 0.58) - var3;
               var11 += 0.72 * Math.max(0.0, var24 - 17.0);
            }
         }

         return var11;
      }
   }

   private static double sample(HeightField var0, int var1, int var2, GlacialValley var3, double var4, double var6) {
      return var0.elevation(var1 + (int)Math.round(var3.x(var4, var6)), var2 + (int)Math.round(var3.z(var4, var6)));
   }

   private static boolean inside(GlacialLakes.Lake var0, int var1, int var2) {
      return var0.width() > 0
         && var1 >= var0.x() - 96
         && var1 <= var0.x() + var0.width() * var0.spacing() + 96
         && var2 >= var0.z() - 96
         && var2 <= var0.z() + var0.rows() * var0.spacing() + 96;
   }

   private GlacialLakes.Lake fill(ExpandedLakes.Site var1, ExpandedLakes.Profile var2, double var3, double var5, int var7, int var8, long var9) {
      int var11 = var7 / var8;
      int var12 = var11 * 2 + 1;
      int var13 = var1.x() - var7;
      int var14 = var1.z() - var7;
      float[] var15 = TerrainGenerator.erodedGrid(this.heights, var13, var14, var8, var12, this.passes);
      int var16 = var15.length;
      int var17 = var11 * var12 + var11;
      int var18 = (int)Math.floor(var15[var17]);
      double var19 = (roll(var9, 3L) - 0.5) * (var2 == ExpandedLakes.Profile.RIFT ? 0.9 : 0.53);
      double var21 = 0.68 + 0.22 * roll(var9, 4L);
      double var23 = roll(var9, 5L) < (var2 != ExpandedLakes.Profile.GIANT && var2 != ExpandedLakes.Profile.MEGA ? 0.37 : 0.78) ? 1.0 : 0.0;
      double var25 = -0.3 + 0.52 * roll(var9, 6L);
      double var27 = var2.depth + var2.depthSpread * roll(var9, 7L);
      ExpandedLakes.FillScratch var29 = null;
      float[] var30;
      float[] var31;
      int[] var32;
      int[] var33;
      double[] var34;
      int[] var35;
      if (var16 <= 300000) {
         var29 = FILL_SCRATCH.get();
         var29.ensure(var16);
         var30 = var29.cut;
         var31 = var29.carved;
         var32 = var29.queue;
         var33 = var29.activeIdx;
         var34 = var29.baseCutLimit;
         var35 = var29.visitedStamp;
         Arrays.fill(var30, 0, var16, 0.0F);
      } else {
         var30 = new float[var16];
         var31 = new float[var16];
         var32 = new int[var16];
         var33 = new int[var16];
         var34 = new double[var16];
         var35 = new int[var16];
      }

      TerrainNoise.RowSampler var36 = new TerrainNoise.RowSampler();
      TerrainNoise.RowSampler var37 = new TerrainNoise.RowSampler();
      TerrainNoise.RowSampler var38 = new TerrainNoise.RowSampler();
      double var39 = var2 == ExpandedLakes.Profile.RIFT ? 54.0 : 137.0;
      double var41 = var5 * 0.55;
      double var43 = var2 == ExpandedLakes.Profile.RIFT ? 0.14 : 0.29;
      double var45 = var2 == ExpandedLakes.Profile.RIFT ? 0.2 : 0.14;
      GlacialValley var47 = var1.direction();
      int var48 = 0;

      for (int var49 = 2; var49 < var12 - 2; var49++) {
         int var50 = (var49 - var11) * var8;
         int var51 = var14 + var49 * var8;
         var36.initRow(var9 ^ 173L, var51, var39);
         var37.initRow(var9 ^ 193L, var51, 43.0);
         var38.initRow(var9 ^ 216L, var51, var41);
         int var52 = var49 * var12;

         for (int var53 = 2; var53 < var12 - 2; var53++) {
            int var54 = (var53 - var11) * var8;
            double var55 = var47.along(var54, var50) / var3;
            double var57 = Math.abs(var55);
            if (!(var57 > 1.17)) {
               double var59 = var47.across(var54, var50) / var5;
               if (!(Math.abs(var59) > 1.62)) {
                  double var61 = var59 - var19 * var55 * Math.abs(var55);
                  double var63 = var45 * TerrainNoise.sample1D(var9 ^ 31L, var55 * var3, 155.0);
                  var61 -= var63;

                  double var65 = switch (var2) {
                     case RIFT -> Math.pow(var57, 3.2) + square(var61 / (var21 + 0.18 * TerrainNoise.sample1D(var9 ^ 95L, var55 * var3, 83.0)));
                     case LARGE -> Math.min(oval(var55, var61, -0.28, -0.12, 0.73, 0.96), oval(var55, var61, 0.39, 0.23, 0.61, 0.71));
                     case GIANT -> Math.min(
                        Math.min(oval(var55, var61, -0.46, 0.1, 0.58, 0.86), oval(var55, var61, 0.43, -0.14, 0.61, 0.95)),
                        oval(var55, var61, -0.02, 0.56, 0.59, 0.6)
                     );
                     case MEGA -> Math.min(
                        Math.min(oval(var55, var61, -0.49, 0.13, 0.6, 0.94), oval(var55, var61, 0.44, -0.16, 0.64, 0.96)),
                        Math.min(oval(var55, var61, 0.14, 0.64, 0.51, 0.69), oval(var55, var61, -0.37, -0.6, 0.42, 0.65))
                     );
                  };
                  int var67 = var13 + var53 * var8;
                  var65 += 0.2 * var36.sampleX(var67);
                  var65 += 0.075 * var37.sampleX(var67);
                  if (var2 != ExpandedLakes.Profile.RIFT) {
                     double var68 = 1.0 - TerrainNoise.smooth(0.1, 1.0, oval(var55, var61, -0.09, -0.92, 0.21, 0.46));
                     double var70 = 1.0 - TerrainNoise.smooth(0.12, 1.0, oval(var55, var61, var25, 0.1, 0.13, 0.19));
                     var65 += 0.76 * var68 + var23 * 1.15 * var70;
                     if (var2 == ExpandedLakes.Profile.MEGA) {
                        double var72 = 1.0 - TerrainNoise.smooth(0.14, 1.0, oval(var55, var61, 0.31, 0.49, 0.3, 0.12));
                        var65 += 1.21 * var72;
                     }
                  }

                  if (var65 < 1.0) {
                     double var96 = 0.81 + 0.19 * var38.sampleX(var67);
                     double var97 = 1.0 - TerrainNoise.smooth(var43, 1.0, var65);
                     float var98 = (float)(var27 * var96 * var97);
                     int var73 = var52 + var53;
                     var30[var73] = var98;
                     if (var98 > 0.05F) {
                        var33[var48] = var73;
                        var34[var48] = this.megaEnabled ? var2.cutLimit * TerrainNoise.smooth(0.0, 0.78 * var27, var98) : var2.cutLimit;
                        var48++;
                     }
                  }
               }
            }
         }
      }

      System.arraycopy(var15, 0, var31, 0, var16);
      LevelProbe probe = new LevelProbe(var15, var31, var30, var32, var33, var34, var35, var48, var12, var17,
         var29 == null ? 0 : var29.stamp, this.megaEnabled, this.naturalShore,
         var2 == ExpandedLakes.Profile.RIFT ? 24.0 : 20.0);
      Integer previousOverflow = null;

      for (int step : WATER_LEVEL_STEPS) {
         int level = var18 + step;
         if (level < var2.siteMin - 12) {
            break;
         }

         int count = probe.flood(level);
         if (!probe.accepts(var2, var8)) {
            previousOverflow = count == OVERFLOW ? level : null;
            continue;
         }

         // A drain at the immediately preceding test height gives a bounded physical
         // bracket, not an arbitrary higher target. The wet set is monotone: the
         // cut allowance grows with level and each actively carved cell lies below
         // level whenever its lower cut bound does. Flood therefore has a sill.
         if (this.gradedShores && previousOverflow != null && previousOverflow - level > 1) {
            int refined = highestClosedLevel(level, previousOverflow, h -> probe.flood(h) == OVERFLOW);
            if (probe.level != refined) {
               probe.flood(refined);
            }
            if (probe.accepts(var2, var8)) {
               level = refined;
            } else {
               // A higher, enclosed bowl can still violate the area/depth budget.
               probe.flood(level);
            }
            count = probe.count;
         }

         if (var29 != null) {
            var29.stamp = probe.stamp;
         }

         float[] carved = var31.length == var16 ? var31 : Arrays.copyOf(var31, var16);
         if (!this.megaEnabled && !this.gradedShores) {
            return GlacialLakes.Lake.trim(var13, var14, var8, var12, (short)level, carved, var32, count);
         }

         boolean[] wet = new boolean[var16];
         for (int cell = 0; cell < count; cell++) {
            wet[var32[cell]] = true;
         }

         if (this.gradedShores) {
            return this.coherentBasins
               ? BasinLakeMargins.trim(var9, var13, var14, var8, var12, (short)level, var15, carved, var32, wet)
               : LakeMargins.trim(var9, var13, var14, var8, var12, (short)level, var15, carved, var32, wet);
         }

         float[] bank = smoothShore(level, var15, carved, var32, count, wet, var12, var8, this.naturalShore);
         return GlacialLakes.Lake.trim(var13, var14, var8, var12, (short)level, carved, var32, count, bank, this.naturalShore);
      }

      if (var29 != null) {
         var29.stamp = probe.stamp;
      }

      return GlacialLakes.Lake.EMPTY;
   }

   /** The closed and overflowing endpoints have already been observed. */
   static int highestClosedLevel(int closed, int overflowing, java.util.function.IntPredicate overflows) {
      while (overflowing - closed > 1) {
         int test = closed + (overflowing - closed) / 2;
         if (overflows.test(test)) {
            overflowing = test;
         } else {
            closed = test;
         }
      }
      return closed;
   }

   private static final class LevelProbe {
      private final float[] original, carved, cut;
      private final int[] queue, active, visited;
      private final double[] limits;
      private final int activeCount, width, center;
      private final boolean depthFloor, naturalShore;
      private final double bankFade;
      private int stamp, level, count;

      LevelProbe(float[] original, float[] carved, float[] cut, int[] queue, int[] active, double[] limits,
                 int[] visited, int activeCount, int width, int center, int stamp,
                 boolean depthFloor, boolean naturalShore, double bankFade) {
         this.original = original;
         this.carved = carved;
         this.cut = cut;
         this.queue = queue;
         this.active = active;
         this.limits = limits;
         this.visited = visited;
         this.activeCount = activeCount;
         this.width = width;
         this.center = center;
         this.stamp = stamp;
         this.depthFloor = depthFloor;
         this.naturalShore = naturalShore;
         this.bankFade = bankFade;
      }

      int flood(int level) {
         this.level = level;
         for (int n = 0; n < this.activeCount; n++) {
            int cell = this.active[n];
            float ground = this.original[cell];
            double cutLimit = this.limits[n];
            if (this.naturalShore) {
               cutLimit *= 1.0 - TerrainNoise.smooth(3.0, this.bankFade, ground - level);
            }
            double bottom = this.depthFloor ? Math.max(-46.0F, level - this.cut[cell]) : level - this.cut[cell];
            this.carved[cell] = (float)Math.min((double)ground, Math.max(ground - cutLimit, bottom));
         }
         if (this.stamp == Integer.MAX_VALUE) {
            Arrays.fill(this.visited, 0, this.original.length, 0);
            this.stamp = 0;
         }
         return this.count = floodStamped(this.carved, this.queue, this.visited, ++this.stamp, this.width, this.center, level);
      }

      boolean accepts(Profile profile, int spacing) {
         int area = this.count * spacing * spacing;
         if (area < profile.minArea || area > profile.maxArea) {
            return false;
         }
         int carvedCells = 0;
         int deepCells = 0;
         for (int n = 0; n < this.count; n++) {
            int cell = this.queue[n];
            if (this.cut[cell] > 0.05) {
               carvedCells++;
            }
            if (this.level - this.carved[cell] >= 10.0F) {
               deepCells++;
            }
         }
         return carvedCells * 5 >= this.count * 3 && deepCells * 5 >= this.count;
      }
   }

   static final int OVERFLOW = -1;

   static int floodStamped(float[] var0, int[] var1, int[] var2, int var3, int var4, int var5, int var6) {
      float var7 = var6;
      if (var0[var5] >= var7) {
         return 0;
      } else {
         int var8 = 1;
         var1[0] = var5;
         var2[var5] = var3;
         int var9 = var4 - 2;

         for (int var10 = 0; var10 < var8; var10++) {
            int var11 = var1[var10];
            int var12 = var11 % var4;
            int var13 = var11 / var4;
            if (var12 < 2 || var13 < 2 || var12 >= var9 || var13 >= var9) {
               return OVERFLOW;
            }

            for (int var14 = -1; var14 <= 1; var14++) {
               int var15 = var11 + var14 * var4;

               for (int var16 = -1; var16 <= 1; var16++) {
                  int var17 = var15 + var16;
                  if (var2[var17] != var3 && var0[var17] < var7) {
                     var2[var17] = var3;
                     var1[var8++] = var17;
                  }
               }
            }
         }

         return var8;
      }
   }

   private static float[] smoothShore(int var0, float[] var1, float[] var2, int[] var3, int var4, boolean[] var5, int var6, int var7, boolean var8) {
      int var9 = var5.length;
      int[] var10 = new int[var9];
      byte[] var11 = new byte[var9];
      int var12 = 0;

      for (int var13 = 0; var13 < var4; var13++) {
         int var14 = var3[var13];
         if (!var5[var14 - 1] || !var5[var14 + 1] || !var5[var14 - var6] || !var5[var14 + var6]) {
            var11[var14] = 1;
            var10[var12++] = var14;
         }
      }

      float[] var27 = new float[var9];
      Arrays.fill(var27, Float.NaN);
      int var28 = (int)Math.ceil(128.0 / (1.45 * var7));
      int[] var15 = new int[]{-1, 1, -var6, var6};

      for (int var16 = 0; var16 < var12; var16++) {
         int var17 = var10[var16];
         int var18 = var11[var17] - 1;
         if (var5[var17]) {
            var2[var17] = Math.max(var2[var17], (float)(var0 - 4.5 - var18 * var7 * 1.45));
         } else if (var1[var17] > var0 + 2) {
            double var19 = var18 * var7;
            double var21 = var0 + 3.0 + 1.42 * var19;
            double var23 = Math.min(var1[var17] - var21, 58.0 * (1.0 - TerrainNoise.smooth(10.0, 43.0, var19)));
            if (var8) {
               double var25 = Math.min(var23, 9.0 * (1.0 - TerrainNoise.smooth(8.0, 43.0, var19)));
               if (var18 <= 2 || var25 > 0.2) {
                  var27[var17] = (float)Math.max(var0 + 1.0, var1[var17] - Math.max(0.0, var25));
               }
            } else if (var23 > 0.2) {
               var27[var17] = (float)(var1[var17] - var23);
            }
         } else if (var8 && var18 <= 2) {
            var27[var17] = var0 + 1;
         }

         int var29 = var17 % var6;
         if (var29 != 0 && var29 != var6 - 1 && var17 >= var6 && var17 < var9 - var6) {
            for (int var31 : var15) {
               int var24 = var17 + var31;
               if (var11[var24] == 0) {
                  boolean var32;
                  if (!var5[var24]) {
                     var32 = var18 * var7 < 43;
                  } else {
                     var32 = var18 < var28 && var5[var17];
                  }

                  if (var32) {
                     var11[var24] = (byte)(var18 + 2);
                     var10[var12++] = var24;
                  }
               }
            }
         }
      }

      return var27;
   }

   private static double oval(double var0, double var2, double var4, double var6, double var8, double var10) {
      return square((var0 - var4) / var8) + square((var2 - var6) / var10);
   }

   private static double square(double var0) {
      return var0 * var0;
   }

   private static double roll(long var0, long var2) {
      return TerrainNoise.unit(TerrainNoise.hash(var0, var2, 3L));
   }

   private static int snap(int var0, int var1) {
      return Math.floorDiv(var0 + var1 / 2, var1) * var1;
   }

   record Basin(ExpandedLakes.Profile profile, GlacialLakes.Lake lake) {
      static final ExpandedLakes.Basin EMPTY = new ExpandedLakes.Basin(null, GlacialLakes.Lake.EMPTY);
   }

   private static final class FillScratch {
      float[] cut;
      float[] carved;
      int[] queue;
      int[] activeIdx;
      double[] baseCutLimit;
      int[] visitedStamp;
      int stamp;

      void ensure(int var1) {
         if (this.cut == null || this.cut.length < var1) {
            this.cut = new float[var1];
            this.carved = new float[var1];
            this.queue = new int[var1];
            this.activeIdx = new int[var1];
            this.baseCutLimit = new double[var1];
            this.visitedStamp = new int[var1];
            this.stamp = 0;
         }
      }
   }

   static enum Profile {
      RIFT(255.0, 181.0, 50.0, 77.0, 41.0, 28.0, 16100, 177000, 112, 315, 66),
      LARGE(735.0, 205.0, 340.0, 161.0, 45.0, 37.0, 275000, 1150000, 63, 153, 88),
      GIANT(1140.0, 238.0, 545.0, 222.0, 62.0, 48.0, 770000, 2440000, 62, 151, 98),
      MEGA(2480.0, 460.0, 1050.0, 430.0, 78.0, 55.0, 3650000, 10500000, 62, 153, 114);

      final double length;
      final double lengthSpread;
      final double breadth;
      final double breadthSpread;
      final double depth;
      final double depthSpread;
      final int minArea;
      final int maxArea;
      final int siteMin;
      final int siteMax;
      final int cutLimit;

      private Profile(
         double nullxx,
         double nullxxx,
         double nullxxxx,
         double nullxxxxx,
         double nullxxxxxx,
         double nullxxxxxxx,
         int nullxxxxxxxx,
         int nullxxxxxxxxx,
         int nullxxxxxxxxxx,
         int nullxxxxxxxxxxx,
         int nullxxxxxxxxxxxx
      ) {
         this.length = nullxx;
         this.lengthSpread = nullxxx;
         this.breadth = nullxxxx;
         this.breadthSpread = nullxxxxx;
         this.depth = nullxxxxxx;
         this.depthSpread = nullxxxxxxx;
         this.minArea = nullxxxxxxxx;
         this.maxArea = nullxxxxxxxxx;
         this.siteMin = nullxxxxxxxxxx;
         this.siteMax = nullxxxxxxxxxxx;
         this.cutLimit = nullxxxxxxxxxxxx;
      }
   }

   private record Site(int x, int z, GlacialValley direction, double score) {
   }
}