package dev.terraalpina.terrain;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

final class GlacialRanges implements HeightField.Area {
   private static final int CELL = 1536;
   private static final int MAX_REACH = 2050;
   private static final int RUGGED_REACH = 4400;
   private static final int WARP = 106;
   private static final int TILE = 32;
   private static final int SUB = 8;
   private static final int MAX_CACHED_CELLS = 65536;
   private static final int MAX_CACHED_RIDGES = 4096;
   private static final GlacialRanges.Ridge[] EMPTY_RIDGES = new GlacialRanges.Ridge[0];
   private static final ThreadLocal<GlacialRanges.TileScratch> TILE_SCRATCH = ThreadLocal.withInitial(GlacialRanges.TileScratch::new);
   private final long seed;
   private final GlacialValley valley;
   private final GlacialRanges.Ridge[] headwaters;
   private final boolean layered;
   private final boolean rugged;
   private final boolean broadMassifs;
   private final HeightField structuralMask;
   private final LakeShore homeShore;
   private final RegionCache<GlacialRanges.Ridge[]> cellCache;
   private final ConcurrentHashMap<Integer, RegionCache<float[]>> tileCaches = new ConcurrentHashMap<>();

   GlacialRanges(long var1, GlacialValley var3, boolean var4) {
      this(var1, var3, var4 ? 4 : 3);
   }

   GlacialRanges(long var1, GlacialValley var3, int var4) {
      this(var1,var3,var4,null);
   }

   GlacialRanges(long var1, GlacialValley var3, int var4, HeightField structuralMask) {
      this.structuralMask=structuralMask;
      this.seed = var1;
      this.valley = var3;
      this.layered = var4 >= 4;
      this.rugged = var4 >= 5;
      this.broadMassifs = var4 >= 6;
      this.homeShore = LakeShore.fromSeed(TerrainNoise.hash(var1, 555L, 19L));
      ArrayList<GlacialRanges.Ridge> var5 = new ArrayList<>();
      this.addValleySide(var5, -1);
      this.addValleySide(var5, 1);
      addRange(
         var5,
         var3.x(1525.0, 80.0),
         var3.z(1525.0, 80.0),
         new GlacialValley(-var3.uz(), var3.ux()),
         TerrainNoise.hash(var1, 45L, 22L),
         this.broadMassifs ? 1.12 : 0.97,
         this.rugged,
         this.broadMassifs,
         this.seed
      );
      this.headwaters = var5.toArray(GlacialRanges.Ridge[]::new);
      this.cellCache = new RegionCache<>(128, this::buildCell);
   }

   /** The base glacial trough is a catchment-scale constraint. Make its original relief
    * available to coarse drainage (not the finished block surface) to preserve connected
    * watersheds as local ridges are resolved. Construct once per network, never per column. */
   GlacialRanges watershedBasis() {
      return structuralMask==null?this:new GlacialRanges(seed,valley,17);
   }

   boolean usesAlpineErosion() {
      return this.broadMassifs;
   }

   private GlacialRanges.Ridge[] buildCell(int var1, int var2) {
      long var3 = TerrainNoise.hash(this.seed + 812L, var1, var2);
      double var5 = var1 * 1536 + TerrainNoise.lerp(175.0, 1361.0, TerrainNoise.unit(var3));
      double var7 = var2 * 1536 + TerrainNoise.lerp(175.0, 1361.0, TerrainNoise.unit(TerrainNoise.hash(var3, 1L, 0L)));
      boolean var9;
      if (this.broadMassifs) {
         double var10 = (this.valley.along(var5, var7) - 620.0) / 1460.0;
         double var12 = this.valley.across(var5, var7) / 1260.0;
         var9 = var10 * var10 + var12 * var12 < 1.0 || var5 * var5 + var7 * var7 < 1690000.0;
      } else {
         var9 = var5 * var5 + var7 * var7 < 3572100.0;
      }

      double var21 = this.broadMassifs ? 0.13 : 0.16;
      if (!var9 && !(TerrainNoise.unit(TerrainNoise.hash(var3, 1L, 1L)) < var21)) {
         double var22 = Math.PI * (TerrainNoise.sample(this.seed + 812L, var5, var7, 3620.0) + TerrainNoise.unit(TerrainNoise.hash(var3, 2L, 0L)));
         double var14 = this.broadMassifs ? 0.72 : 0.56;
         double var16 = this.broadMassifs ? 1.36 : 1.24;
         double var18 = TerrainNoise.lerp(var14, var16, TerrainNoise.smooth(-0.72, 0.75, TerrainNoise.sample(this.seed + 813L, var5, var7, 3530.0)));
         ArrayList<GlacialRanges.Ridge> var20 = new ArrayList<>(22);
         // Keep each ridge graph under one deterministic originating cell. Neighboring
         // regions evaluate the same continuous line; no independent tile-local ridge ends.
         double amount=structuralMask==null?0:structuralMask.elevation((int)Math.round(var5),(int)Math.round(var7));
         if(amount>0) {
            StructuralFabric.Sample fabric=new StructuralFabric.Sample();
            StructuralFabric.sample(seed,var5,var7,fabric);
            double rawX=StrictMath.cos(var22),rawZ=StrictMath.sin(var22);
            // An axis has no arrow: consistently choose the nearer sign, not an angle through pi.
            double sign=rawX*fabric.axisX+rawZ*fabric.axisZ<0?-1:1;
            double blend=amount*TerrainNoise.smooth(.08,.51,fabric.coherence)*.98;
            double x=TerrainNoise.lerp(rawX,sign*fabric.axisX,blend),z=TerrainNoise.lerp(rawZ,sign*fabric.axisZ,blend);
            var22=StrictMath.atan2(z,x);
         }
         addRange(var20, var5, var7, new GlacialValley(StrictMath.cos(var22), StrictMath.sin(var22)), var3, var18, this.rugged, this.broadMassifs, this.seed,amount);
         return var20.toArray(GlacialRanges.Ridge[]::new);
      } else {
         return EMPTY_RIDGES;
      }
   }

   private void addValleySide(List<GlacialRanges.Ridge> var1, int var2) {
      double[] var3 = new double[]{-520.0, -145.0, 270.0, 650.0, 1025.0, 1440.0, 1830.0};
      double[] var4 = this.broadMassifs
         ? new double[]{730.0, 625.0, 690.0, 710.0, 650.0, 690.0, 770.0}
         : new double[]{610.0, 470.0, 526.0, 542.0, 486.0, 528.0, 650.0};
      double[] var5 = new double[]{76.0, 247.0, 414.0, 517.0, 435.0, 538.0, 246.0};
      GlacialRanges.Node var6 = null;

      for (int var7 = 0; var7 < var3.length; var7++) {
         long var8 = TerrainNoise.hash(this.seed + 527L, var7, var2);
         double var10 = var3[var7] + TerrainNoise.lerp(-68.0, 68.0, TerrainNoise.unit(var8));
         double var12 = var2 * (var4[var7] + TerrainNoise.lerp(-62.0, 62.0, TerrainNoise.unit(TerrainNoise.hash(var8, 0L, 1L))));
         double var14 = var5[var7] + TerrainNoise.lerp(-26.0, 57.0, TerrainNoise.unit(TerrainNoise.hash(var8, 1L, 0L)));
         if (this.broadMassifs && var7 >= 1 && var7 <= 5) {
            double var16 = var7 != 3 && var7 != 5
               ? TerrainNoise.lerp(18.0, 48.0, TerrainNoise.unit(TerrainNoise.hash(var8, 26L, 17L)))
               : TerrainNoise.lerp(42.0, 82.0, TerrainNoise.unit(TerrainNoise.hash(var8, 26L, 17L)));
            var14 += var16;
         } else if (this.rugged && var7 >= 2 && var7 <= 5) {
            var14 += TerrainNoise.lerp(6.0, 24.0, TerrainNoise.unit(TerrainNoise.hash(var8, 26L, 17L)));
         }

         GlacialRanges.Node var31 = new GlacialRanges.Node(this.valley.x(var10, var12), this.valley.z(var10, var12), var14);
         if (var6 != null) {
            var1.add(new GlacialRanges.Ridge(var6, var31, var8, 1.0, this.seed, this.broadMassifs));
         }

         if (var7 >= 2 && var7 <= 5) {
            double var17 = var12 + var2 * TerrainNoise.lerp(175.0, 460.0, TerrainNoise.unit(TerrainNoise.hash(var8, 1L, 2L)));
            double var19 = var10 + TerrainNoise.lerp(-320.0, 135.0, TerrainNoise.unit(TerrainNoise.hash(var8, 2L, 1L)));
            double var21 = var14 * (this.broadMassifs ? TerrainNoise.lerp(0.64, 0.84, TerrainNoise.unit(TerrainNoise.hash(var8, 5L, 8L))) : 0.58);
            GlacialRanges.Node var23 = new GlacialRanges.Node(this.valley.x(var19, var17), this.valley.z(var19, var17), var21);
            var1.add(new GlacialRanges.Ridge(var31, var23, TerrainNoise.hash(var8, 9L, 7L), this.broadMassifs ? 0.9 : 0.76, this.seed, this.broadMassifs));
            if (this.rugged) {
               extendSpur(var1, this.valley, var23, var2, var8, this.broadMassifs, this.seed);
            }

            if (this.broadMassifs && (var2 < 0 && (var7 == 2 || var7 == 4) || var2 > 0 && (var7 == 3 || var7 == 5))) {
               double var24 = var2 * TerrainNoise.lerp(445.0, 535.0, TerrainNoise.unit(TerrainNoise.hash(var8, 18L, 3L)));
               double var26 = var10 + TerrainNoise.lerp(-170.0, 170.0, TerrainNoise.unit(TerrainNoise.hash(var8, 18L, 4L)));
               double var28 = var14 * TerrainNoise.lerp(0.42, 0.58, TerrainNoise.unit(TerrainNoise.hash(var8, 18L, 5L)));
               GlacialRanges.Node var30 = new GlacialRanges.Node(this.valley.x(var26, var24), this.valley.z(var26, var24), var28);
               var1.add(new GlacialRanges.Ridge(var31, var30, TerrainNoise.hash(var8, 18L, 6L), 0.65, this.seed, this.broadMassifs));
            }
         }

         var6 = var31;
      }
   }

   private GlacialRanges.Ridge[] collectRidges(int var1, int var2, int var3, int var4) {
      double var5 = var1 - 106.0;
      double var7 = var2 - 106.0;
      double var9 = var3 + 106.0;
      double var11 = var4 + 106.0;
      ArrayList<GlacialRanges.Ridge> var13 = new ArrayList<>();

      for (GlacialRanges.Ridge var17 : this.headwaters) {
         if (var17.intersects(var1, var2, var3, var4, this.rugged) && segmentWithinBox(var17, var5, var7, var9, var11)) {
            var13.add(var17);
         }
      }

      int var26 = this.rugged ? 4400 : 2050;
      int var27 = Math.floorDiv(var2 - var26, 1536);
      int var28 = Math.floorDiv(var4 + var26, 1536);
      int var29 = Math.floorDiv(var1 - var26, 1536);
      int var18 = Math.floorDiv(var3 + var26, 1536);

      for (int var19 = var27; var19 <= var28; var19++) {
         for (int var20 = var29; var20 <= var18; var20++) {
            GlacialRanges.Ridge[] var21 = this.cellCache.get(var20, var19);

            for (GlacialRanges.Ridge var25 : var21) {
               if (var25.intersects(var1, var2, var3, var4, this.rugged) && segmentWithinBox(var25, var5, var7, var9, var11)) {
                  var13.add(var25);
               }
            }
         }
      }

      GlacialRanges.Ridge[] var30 = var13.toArray(GlacialRanges.Ridge[]::new);
      if (this.broadMassifs && var30.length > 1) {
         Arrays.sort(var30, (var0, var1x) -> Double.compare(var1x.maxHeight, var0.maxHeight));
      }

      return var30;
   }

   @Override
   public HeightField forArea(int var1, int var2, int var3, int var4) {
      GlacialRanges.Ridge[] var5 = this.collectRidges(var1, var2, var3, var4);
      if (var5.length > 24 && (var3 - var1 > 1024 || var4 - var2 > 1024)) {
         int var6 = var1 >> 9;
         int var7 = var3 >> 9;
         int var8 = var2 >> 9;
         int var9 = var4 >> 9;
         int var10 = var7 - var6 + 1;
         int var11 = var9 - var8 + 1;
         int var12 = var10 * var11;
         int[] var13 = new int[var12];
         int[] var14 = new int[var5.length];
         int[] var15 = new int[var5.length];
         int[] var16 = new int[var5.length];
         int[] var17 = new int[var5.length];
         double var18 = 106.0;

         for (int var20 = 0; var20 < var5.length; var20++) {
            GlacialRanges.Ridge var21 = var5[var20];
            double var22 = (this.rugged ? var21.leftPad : var21.left) - var18;
            double var24 = (this.rugged ? var21.rightPad : var21.right) + var18;
            double var26 = (this.rugged ? var21.northPad : var21.north) - var18;
            double var28 = (this.rugged ? var21.southPad : var21.south) + var18;
            int var30 = Math.max(var6, (int)Math.floor(var22) >> 9);
            int var31 = Math.min(var7, (int)Math.ceil(var24) >> 9);
            int var32 = Math.max(var8, (int)Math.floor(var26) >> 9);
            int var33 = Math.min(var9, (int)Math.ceil(var28) >> 9);
            var14[var20] = var30;
            var15[var20] = var31;
            var16[var20] = var32;
            var17[var20] = var33;

            for (int var34 = var32; var34 <= var33; var34++) {
               int var35 = (var34 - var8) * var10;

               for (int var36 = var30; var36 <= var31; var36++) {
                  var13[var35 + (var36 - var6)]++;
               }
            }
         }

         GlacialRanges.Ridge[][] var37 = new GlacialRanges.Ridge[var12][];

         for (int var38 = 0; var38 < var12; var38++) {
            var37[var38] = var13[var38] == 0 ? EMPTY_RIDGES : new GlacialRanges.Ridge[var13[var38]];
            var13[var38] = 0;
         }

         for (int var39 = 0; var39 < var5.length; var39++) {
            GlacialRanges.Ridge var40 = var5[var39];
            int var23 = var14[var39];
            int var41 = var15[var39];
            int var25 = var16[var39];
            int var42 = var17[var39];

            for (int var27 = var25; var27 <= var42; var27++) {
               int var43 = (var27 - var8) * var10;

               for (int var29 = var23; var29 <= var41; var29++) {
                  int var44 = var43 + (var29 - var6);
                  var37[var44][var13[var44]++] = var40;
               }
            }
         }

         return (var10x, var11x) -> var10x >= var1 && var10x <= var3 && var11x >= var2 && var11x <= var4
            ? this.elevation(var37[((var11x >> 9) - var8) * var10 + ((var10x >> 9) - var6)], var10x, var11x)
            : this.elevation(var5, var10x, var11x);
      } else {
         return (var2x, var3x) -> this.elevation(var5, var2x, var3x);
      }
   }

   void sampleGrid(int var1, int var2, int var3, int var4, float[] var5) {
      if (Math.floorMod(var1, var3) == 0 && Math.floorMod(var2, var3) == 0) {
         RegionCache var27 = this.tileCaches
            .computeIfAbsent(var3, var1x -> new RegionCache<>(var1x <= 8 ? 4096 : 1024, (var2x, var3x) -> this.buildTile(var2x, var3x, var1x)));
         int var28 = 32 * var3;
         int var29 = var1 + (var4 - 1) * var3;
         int var9 = var2 + (var4 - 1) * var3;
         int var10 = Math.floorDiv(var1, var28);
         int var11 = Math.floorDiv(var29, var28);
         int var12 = Math.floorDiv(var2, var28);
         int var13 = Math.floorDiv(var9, var28);

         for (int var14 = var12; var14 <= var13; var14++) {
            int var15 = var14 * var28;
            int var16 = Math.max(0, (var15 - var2) / var3);
            int var17 = Math.min(var4 - 1, (var15 + var28 - var2) / var3 - 1);
            if (var16 <= var17) {
               for (int var18 = var10; var18 <= var11; var18++) {
                  int var19 = var18 * var28;
                  int var20 = Math.max(0, (var19 - var1) / var3);
                  int var21 = Math.min(var4 - 1, (var19 + var28 - var1) / var3 - 1);
                  if (var20 <= var21) {
                     float[] var22 = (float[])var27.get(var18, var14);
                     int var23 = var21 - var20 + 1;
                     int var24 = (var1 + var20 * var3 - var19) / var3;
                     int var25 = (var2 + var16 * var3 - var15) / var3;

                     for (int var26 = 0; var26 <= var17 - var16; var26++) {
                        System.arraycopy(var22, (var25 + var26) * 32 + var24, var5, (var16 + var26) * var4 + var20, var23);
                     }
                  }
               }
            }
         }
      } else {
         int var6 = var1 + (var4 - 1) * var3;
         int var7 = var2 + (var4 - 1) * var3;
         GlacialRanges.Ridge[] var8 = this.collectRidges(var1, var2, var6, var7);
         this.sampleGridRect(var8, var1, var2, var3, var4, var4, var5);
      }
   }

   private float[] buildTile(int var1, int var2, int var3) {
      int var4 = var1 * 32 * var3;
      int var5 = var2 * 32 * var3;
      int var6 = var4 + 31 * var3;
      int var7 = var5 + 31 * var3;
      GlacialRanges.Ridge[] var8 = this.collectRidges(var4, var5, var6, var7);
      float[] var9 = new float[1024];
      this.sampleGridRect(var8, var4, var5, var3, 32, 32, var9);
      return var9;
   }

   private void sampleGridRect(GlacialRanges.Ridge[] var1, int var2, int var3, int var4, int var5, int var6, float[] var7) {
      int var8 = 8 * var5;
      GlacialRanges.TileScratch var9 = var8 <= 65536 && var1.length <= 4096 ? TILE_SCRATCH.get() : null;
      TerrainNoise.RowSampler var10 = var9 != null ? var9.rs31 : new TerrainNoise.RowSampler();
      TerrainNoise.RowSampler var11 = var9 != null ? var9.rs28 : new TerrainNoise.RowSampler();
      TerrainNoise.RowSampler var12 = var9 != null ? var9.rs29 : new TerrainNoise.RowSampler();
      TerrainNoise.RowSampler var13 = var9 != null ? var9.rs30 : new TerrainNoise.RowSampler();
      TerrainNoise.RowSampler var14 = var9 != null ? var9.rs54 : new TerrainNoise.RowSampler();
      TerrainNoise.RowSampler var15 = var9 != null ? var9.rs55 : new TerrainNoise.RowSampler();
      TerrainNoise.RowSampler var16 = var9 != null ? var9.rs56 : new TerrainNoise.RowSampler();
      TerrainNoise.RowSampler var17 = var9 != null ? var9.rs57 : new TerrainNoise.RowSampler();
      TerrainNoise.RowSampler var18 = var9 != null ? var9.rs64 : new TerrainNoise.RowSampler();
      double var19 = this.broadMassifs ? 66.0 : 73.0;
      double var21 = this.broadMassifs ? 18.0 : 29.0;
      double var23 = this.broadMassifs ? 720.0 : 640.0;
      double var25 = this.broadMassifs ? 335.0 : 260.0;
      double var27 = this.broadMassifs ? 615.0 : 590.0;
      double var29 = this.broadMassifs ? 65.0 : (this.rugged ? 68.0 : 89.0);
      double var31 = this.broadMassifs ? 66.0 : 95.0;
      if (var9 != null) {
         var9.ensureCells(var8);
         var9.ensureRidges(var1.length);
      }

      double[] var33 = var9 != null ? var9.pxBuf : new double[var8];
      double[] var34 = var9 != null ? var9.pzBuf : new double[var8];
      double[] var35 = var9 != null ? var9.fracBuf : new double[var8];
      double[] var36 = var9 != null ? var9.baseBuf : new double[var8];
      double[] var37 = var9 != null ? var9.n56Buf : new double[var8];
      double[] var38 = var9 != null ? var9.highBuf : (this.broadMassifs ? new double[var8] : null);
      double[] var39 = var9 != null ? var9.pastBuf : (this.broadMassifs ? new double[var8] : null);
      GlacialRanges.Ridge[] var40 = var9 != null ? var9.subRidges : new GlacialRanges.Ridge[var1.length];
      double[] var41 = var9 != null ? var9.subMaxH : new double[var1.length];

      for (byte var42 = 0; var42 < var6; var42 += 8) {
         int var43 = Math.min(8, var6 - var42);

         for (int var44 = 0; var44 < var43; var44++) {
            int var45 = var42 + var44;
            double var46 = var3 + var45 * var4;
            var10.initRow(this.seed + 31L, var46, 59.0);
            var11.initRow(this.seed + 28L, var46, 234.0);
            var12.initRow(this.seed + 29L, var46, 221.0);
            var13.initRow(this.seed + 30L, var46, 61.0);
            var14.initRow(this.seed + 54L, var46, 800.0);
            var15.initRow(this.seed + 55L, var46, 182.0);
            var16.initRow(this.seed + 56L, var46, 273.0);
            if (this.broadMassifs) {
               var17.initRow(this.seed + 57L, var46, 740.0);
               var18.initRow(this.seed + 64L, var46, 310.0);
            }

            int var48 = var44 * var5;

            for (int var49 = 0; var49 < var5; var49++) {
               double var50 = var2 + var49 * var4;
               double var52 = var10.sampleX(var50);
               int var54 = var48 + var49;
               var35[var54] = var52;
               var33[var54] = var50 + var19 * var11.sampleX(var50) + var21 * var52;
               var34[var54] = var46 + var19 * var12.sampleX(var50) + var21 * var13.sampleX(var50);
               var36[var54] = 76.0 + 11.0 * var14.sampleX(var50) + 5.4 * var15.sampleX(var50);
               var37[var54] = var16.sampleX(var50);
               if (this.broadMassifs) {
                  double var55 = TerrainNoise.smooth(-0.08, 0.62, var17.sampleX(var50));
                  var38[var54] = var55;
                  if (var55 > 0.0) {
                     var39[var54] = 20.0 * (0.5 + 0.5 * var18.sampleX(var50));
                  }
               }
            }
         }

         for (byte var121 = 0; var121 < var5; var121 += 8) {
            int var122 = Math.min(8, var5 - var121);
            double var123 = Double.POSITIVE_INFINITY;
            double var124 = Double.NEGATIVE_INFINITY;
            double var125 = Double.POSITIVE_INFINITY;
            double var126 = Double.NEGATIVE_INFINITY;

            for (int var127 = 0; var127 < var43; var127++) {
               int var129 = var127 * var5 + var121;

               for (int var56 = 0; var56 < var122; var56++) {
                  double var57 = var33[var129 + var56];
                  double var59 = var34[var129 + var56];
                  if (var57 < var123) {
                     var123 = var57;
                  }

                  if (var57 > var124) {
                     var124 = var57;
                  }

                  if (var59 < var125) {
                     var125 = var59;
                  }

                  if (var59 > var126) {
                     var126 = var59;
                  }
               }
            }

            int var128 = 0;
            if (this.broadMassifs) {
               for (int var131 = 0; var131 < var1.length; var131++) {
                  GlacialRanges.Ridge var135 = var1[var131];
                  if (!(var124 < var135.leftPad) && !(var123 > var135.rightPad) && !(var126 < var135.northPad) && !(var125 > var135.southPad)) {
                     double var138 = segmentToBoxDistSq(var135, var123, var125, var124, var126);
                     if (!(var138 >= var135.maxCutoffSq)) {
                        double var141 = ((var135.dx >= 0.0 ? var123 : var124) - var135.startX) * var135.dx
                           + ((var135.dz >= 0.0 ? var125 : var126) - var135.startZ) * var135.dz;
                        double var61 = ((var135.dx >= 0.0 ? var124 : var123) - var135.startX) * var135.dx
                           + ((var135.dz >= 0.0 ? var126 : var125) - var135.startZ) * var135.dz;
                        double var63 = var141 * var135.invLengthSquared;
                        double var65 = var63 <= 0.0 ? 0.0 : (var63 >= 1.0 ? 1.0 : var63);
                        double var67 = var61 * var135.invLengthSquared;
                        double var69 = var67 <= 0.0 ? 0.0 : (var67 >= 1.0 ? 1.0 : var67);
                        double var71 = (
                              ((var135.dz >= 0.0 ? var123 : var124) - var135.startX) * var135.dz
                                 - ((var135.dx >= 0.0 ? var126 : var125) - var135.startZ) * var135.dx
                           )
                           * var135.invLength;
                        double var73 = (
                              ((var135.dz >= 0.0 ? var124 : var123) - var135.startX) * var135.dz
                                 - ((var135.dx >= 0.0 ? var125 : var126) - var135.startZ) * var135.dx
                           )
                           * var135.invLength;
                        double var75 = var71 / 200.0;
                        double var77 = var75 <= -1.0 ? -1.0 : (var75 >= 1.0 ? 1.0 : var75);
                        double var79 = var73 / 200.0;
                        double var81 = var79 <= -1.0 ? -1.0 : (var79 >= 1.0 ? 1.0 : var79);
                        double var83 = var135.aspect * var77;
                        double var85 = var135.aspect * var81;
                        double var87 = 1.0 + 1.08 * (var83 > var85 ? var83 : var85);
                        double var89 = 4.0 * var65 * (1.0 - var65);
                        double var91 = 4.0 * var69 * (1.0 - var69);
                        double var93 = var65 <= 0.5 && var69 >= 0.5 ? 1.0 : (var89 > var91 ? var89 : var91);
                        double var95 = var89 < var91 ? var89 : var91;
                        double var97;
                        if (var65 <= 0.82 && var69 >= 0.18) {
                           var97 = 1.0;
                        } else {
                           double var99 = flankMaskOf(var65);
                           double var101 = flankMaskOf(var69);
                           var97 = var99 > var101 ? var99 : var101;
                        }

                        double var166;
                        if (var93 > 0.0) {
                           double var170 = var71 < 0.0 ? -var71 : var71;
                           double var103 = var73 < 0.0 ? -var73 : var73;
                           double var105 = var71 <= 0.0 && var73 >= 0.0 ? 0.0 : (var170 < var103 ? var170 : var103);
                           double var107 = var105 - 53.000001 * var93;
                           var166 = var107 > 0.0 ? var107 : 0.0;
                        } else {
                           var166 = var138 > 0.0 ? Math.sqrt(var138) : 0.0;
                        }

                        double var171 = var166 / var87;
                        double var174 = var135.reach * (2.02 + 0.34 * var97);
                        if (!(var171 >= var174 + 1.0E-6)) {
                           double var176 = var135.shoulder * (var135.shoulderMult + 0.48 * var97) + 54.0;
                           double var178 = var135.shoulder * (var135.upperMult + 0.36 * var97) + 30.0;
                           double var109 = var135.crest * (var135.crestMult + 0.28 * var97) + 22.0;
                           double var111 = TerrainNoise.lerp(var135.startH, var135.endH, var65);
                           double var113 = TerrainNoise.lerp(var135.startH, var135.endH, var69);
                           double var115 = var111 > var113 ? var111 : var113;
                           double var117 = var115 * (1.0 - 0.9 * var135.saddle * var95);
                           if (var93 > 0.0 && var171 < var176) {
                              double var119 = var135.dolomite > 0.0 && var171 < var135.spireW
                                 ? var135.dolomite * (1.0 - TerrainNoise.smooth(0.0, var135.spireW, var171)) * 43.4
                                 : 0.0;
                              var117 += var93 * (1.0 - TerrainNoise.smooth(0.0, var176, var171)) * (53.0 + var119);
                           }

                           if (!(var117 <= 0.0)) {
                              double var179 = var117 * GlacialRanges.Ridge.upperBoundProfile(var171, var174, var176, var178, var109, var97) * 1.0001 + 1.0E-6;
                              if (!(var179 <= 0.0)) {
                                 var40[var128] = var135;
                                 var41[var128] = var179;
                                 var128++;
                              }
                           }
                        }
                     }
                  }
               }

               for (int var132 = 1; var132 < var128; var132++) {
                  GlacialRanges.Ridge var136 = var40[var132];
                  double var139 = var41[var132];

                  int var142;
                  for (var142 = var132 - 1; var142 >= 0 && var41[var142] < var139; var142--) {
                     var40[var142 + 1] = var40[var142];
                     var41[var142 + 1] = var41[var142];
                  }

                  var40[var142 + 1] = var136;
                  var41[var142 + 1] = var139;
               }
            } else {
               for (int var130 = 0; var130 < var1.length; var130++) {
                  GlacialRanges.Ridge var134 = var1[var130];
                  if ((
                        this.rugged
                           ? !(var124 < var134.leftPad) && !(var123 > var134.rightPad) && !(var126 < var134.northPad) && !(var125 > var134.southPad)
                           : !(var124 < var134.left) && !(var123 > var134.right) && !(var126 < var134.north) && !(var125 > var134.south)
                     )
                     && segmentWithinBox(var134, var123, var125, var124, var126)) {
                     var40[var128++] = var134;
                  }
               }
            }

            for (int var133 = 0; var133 < var43; var133++) {
               int var137 = var42 + var133;
               int var140 = var3 + var137 * var4;
               double var58 = var140;
               int var60 = var137 * var5;
               int var143 = var133 * var5;

               for (int var62 = 0; var62 < var122; var62++) {
                  int var144 = var121 + var62;
                  int var64 = var2 + var144 * var4;
                  double var145 = var64;
                  int var146 = var143 + var144;
                  double var68 = var35[var146];
                  double var70 = var33[var146];
                  double var72 = var34[var146];
                  double var74 = 0.0;
                  double var76 = 0.0;
                  if (!this.broadMassifs) {
                     for (int var149 = 0; var149 < var128; var149++) {
                        double var153 = var40[var149].heightAtBounded(var70, var72, this.layered, this.rugged, false, var74);
                        if (var153 > var74) {
                           var74 = var153;
                        }
                     }
                  } else {
                     for (int var78 = 0; var78 < var128 && !(var41[var78] < var76); var78++) {
                        double var152 = var40[var78].heightAtBounded(var70, var72, this.layered, this.rugged, true, var76);
                        double var155 = var74 < var152 ? var74 : var152;
                        if (var155 > var76) {
                           var76 = var155;
                        }

                        if (var152 > var74) {
                           var74 = var152;
                        }
                     }

                     double var148 = 0.26 * (var74 + var76);
                     double var80 = var148 < 72.0 ? var148 : 72.0;
                     double var82 = var80 - (var74 - var76);
                     if (var82 > 0.0) {
                        var74 += var82 * var82 / (4.0 * var80);
                     }
                  }

                  double var150 = var36[var146];
                  double var154 = this.valley.along(var145, var58);
                  double var156 = this.valley.across(var145, var58);
                  double var84 = (var154 - 725.0) / var23;
                  double var86 = var156 / var25;
                  double var88;
                  if (this.broadMassifs) {
                     double var90 = var84 < 0.0 ? -var84 : var84;
                     double var92 = var86 < 0.0 ? -var86 : var86;
                     double var94 = var90 > 0.200001 ? var90 - 0.200001 : 0.0;
                     double var96 = var92 > 0.310001 ? var92 - 0.310001 : 0.0;
                     if (var94 * var94 + var96 * var96 >= 2.320001) {
                        var88 = 0.0;
                     } else {
                        double var98 = var84
                           + 0.14 * TerrainNoise.sample(this.seed + 59L, var145, var58, 285.0)
                           + 0.06 * TerrainNoise.sample(this.seed + 62L, var145, var58, 120.0);
                        double var100 = var86
                           + 0.22 * TerrainNoise.sample(this.seed + 60L, var145, var58, 235.0)
                           + 0.09 * TerrainNoise.sample(this.seed + 63L, var145, var58, 110.0);
                        var88 = 1.0 - TerrainNoise.smooth(0.24, 2.32, var98 * var98 + var100 * var100);
                     }
                  } else {
                     var88 = 1.0 - TerrainNoise.smooth(0.26, 1.37, var84 * var84 + var86 * var86);
                  }

                  var150 = TerrainNoise.lerp(var150, 72.0 + 2.2 * var37[var146], var88 * 0.87);
                  var74 *= 1.0 - (this.rugged ? 0.97 : 0.87) * var88;
                  double var157 = this.broadMassifs ? TerrainNoise.smooth(14.0, 145.0, var74) : TerrainNoise.smooth(35.0, 280.0, var74);
                  double var158 = 0.0;
                  if (var157 > 0.0) {
                     if (this.broadMassifs) {
                        double var159 = 1.0 - Math.abs(TerrainNoise.sample(this.seed + 35L, var70 * 0.92 + var72 * 0.39, var72 * 0.92 - var70 * 0.39, 185.0));
                        double var162 = var159 * 1.45;
                        double var164 = var162 <= 0.22 ? 0.22 : (var162 >= 1.0 ? 1.0 : var162);
                        double var167 = 1.0 - Math.abs(TerrainNoise.sample(this.seed + 36L, var70 * 0.78 - var72 * 0.62, var72 * 0.78 + var70 * 0.62, 86.0));
                        double var102 = var167 * 1.45;
                        double var104 = var102 <= 0.22 ? 0.22 : (var102 >= 1.0 ? 1.0 : var102);
                        double var106 = 1.0 - Math.abs(TerrainNoise.sample(this.seed + 37L, var70, var72, 42.0));
                        double var108 = (var159 * var159 - 0.34) * 44.0
                           + (var167 * var167 - 0.34) * 22.0 * var164
                           + (var106 * var106 - 0.34) * 10.0 * var164 * var104;
                        var158 = var108 + 5.5 * var68;
                     } else {
                        var158 = 18.0 * var68
                           + 10.0 * TerrainNoise.sample(this.seed + 32L, var145, var58, 26.0)
                           + 6.0 * TerrainNoise.sample(this.seed + 33L, var145, var58, 15.0);
                     }
                  }

                  if (this.layered) {
                     var150 += 18.0 * this.homeShore.headlands((var154 - 725.0) / 509.0, var156 / 174.0);
                     if (var74 > var31) {
                        double var160 = 1.0
                           - TerrainNoise.smooth(
                              this.broadMassifs ? 0.015 : 0.06,
                              this.broadMassifs ? 0.34 : 0.52,
                              Math.abs(
                                 TerrainNoise.sample(
                                    this.seed + 34L, this.broadMassifs ? var70 : var145, this.broadMassifs ? var72 : var58, this.broadMassifs ? 112.0 : 79.0
                                 )
                              )
                           );
                        var158 -= (this.broadMassifs ? 26.0 : 37.0) * var160 * TerrainNoise.smooth(var31, this.broadMassifs ? 225.0 : 260.0, var74);
                     }
                  }

                  double var161 = var145 * var145 + var58 * var58;
                  double var163;
                  if (this.broadMassifs) {
                     var163 = var161 <= 6084.0 ? 0.0 : (var161 >= 122500.0 ? 1.0 : TerrainNoise.smooth(78.0, 350.0, Math.sqrt(var161)));
                  } else {
                     var163 = TerrainNoise.smooth(4900.0, 60025.0, var161);
                  }

                  double var165 = 0.0;
                  if (this.broadMassifs && var88 < 0.999 && var163 > 0.0) {
                     double var168 = var38[var146];
                     if (var168 > 0.0) {
                        double var172 = var39[var146];
                        double var175 = 1.0 - Math.abs(TerrainNoise.sample(this.seed + 58L, var70, var72, 260.0));
                        double var177 = 1.0 - Math.abs(TerrainNoise.sample(this.seed + 61L, var70 * 0.6 - var72 * 0.8, var72 * 0.6 + var70 * 0.8, 130.0));
                        var165 = var168 * (var172 + 36.0 * var175 * var175 + 14.0 * var177 * var177 * var175) * (1.0 - var88) * var163;
                     }
                  }

                  double var169 = var150 + var165 + (var74 + var158 * var157) * var163;
                  double var173 = var169 <= var27 ? var169 : var27 + (var169 - var27) / (1.0 + (var169 - var27) / var29);
                  var7[var60 + var144] = (float)var173;
               }
            }
         }
      }
   }

   private static double flankMaskOf(double var0) {
      return TerrainNoise.smooth(0.0, 0.18, var0) * (1.0 - TerrainNoise.smooth(0.82, 1.0, var0));
   }

   @Override
   public void finishGrid(int var1, int var2, int var3, int var4, float[] var5) {
      if (this.layered) {
         if (!this.rugged) {
            for (int var80 = 0; var80 < var4; var80++) {
               int var81 = var2 + var80 * var3;
               int var82 = var80 * var4;

               for (int var83 = 0; var83 < var4; var83++) {
                  int var84 = var82 + var83;
                  float var85 = var5[var84];
                  if (var85 > 123.0F) {
                     int var86 = var1 + var83 * var3;
                     var5[var84] = (float)RockStrata.shape(this.seed, var86, var81, var85);
                  }
               }
            }
         } else {
            GlacialRanges.TileScratch var6 = TILE_SCRATCH.get();
            TerrainNoise.RowSampler var7 = var6.rs741;
            TerrainNoise.RowSampler var8 = var6.rs742;
            TerrainNoise.RowSampler var9 = var6.rs732;
            TerrainNoise.RowSampler var10 = var6.rs733;
            TerrainNoise.RowSampler var11 = var6.rs734;
            TerrainNoise.RowSampler var12 = var6.rs738;
            TerrainNoise.RowSampler var13 = var6.rs739;
            TerrainNoise.RowSampler var14 = var6.rs743;
            TerrainNoise.RowSampler var15 = var6.rs302;
            TerrainNoise.RowSampler var16 = var6.rs306;
            TerrainNoise.RowSampler var17 = var6.rs305;
            TerrainNoise.RowSampler var18 = var6.rs304;
            double var19 = this.broadMassifs ? 195.0 : 204.0;
            double var21 = this.broadMassifs ? 395.0 : 450.0;
            double var23 = this.broadMassifs ? 96.0 : 82.0;
            double var25 = this.broadMassifs ? 138.0 : 121.0;

            for (int var27 = 0; var27 < var4; var27++) {
               int var28 = var27 * var4;
               float var29 = Float.NEGATIVE_INFINITY;

               for (int var30 = 0; var30 < var4; var30++) {
                  float var31 = var5[var28 + var30];
                  if (var31 > var29) {
                     var29 = var31;
                  }
               }

               if (!(var29 <= 155.0F)) {
                  int var87 = var2 + var27 * var3;
                  double var88 = var87;
                  var7.initRow(this.seed + 741L, var88, 290.0);
                  var8.initRow(this.seed + 742L, var88, 820.0);
                  var9.initRow(this.seed + 732L, var88, 890.0);
                  var10.initRow(this.seed + 733L, var88, 246.0);
                  var11.initRow(this.seed + 734L, var88, 62.0);
                  var12.initRow(this.seed + 738L, var88, 405.0);
                  var13.initRow(this.seed + 739L, var88, 111.0);
                  var14.initRow(this.seed + 743L, var88, 144.0);
                  boolean var33 = var29 > var19;
                  if (var33) {
                     var15.initRow(this.seed + 302L, var88, var23);
                     if (this.broadMassifs) {
                        var16.initRow(this.seed + 306L, var88, 104.0);
                     } else {
                        var18.initRow(this.seed + 304L, var88, 18.0);
                     }

                     var17.initRow(this.seed + 305L, var88, var25);
                  }

                  for (int var34 = 0; var34 < var4; var34++) {
                     int var35 = var28 + var34;
                     float var36 = var5[var35];
                     if (!(var36 <= 155.0F)) {
                        double var37 = var36;
                        double var39 = TerrainNoise.smooth(155.0, 302.0, var37);
                        if (var39 != 0.0) {
                           int var41 = var1 + var34 * var3;
                           double var42 = var41;
                           double var44 = TerrainNoise.smooth(-0.33, 0.65, var7.sampleX(var42));
                           double var46 = 56.0 + 19.0 * var8.sampleX(var42);
                           double var48 = 82.0 * var9.sampleX(var42)
                              + 20.0 * var10.sampleX(var42)
                              + 3.5 * var11.sampleX(var42)
                              + 47.0 * var12.sampleX(var42)
                              + 11.0 * var13.sampleX(var42);
                           double var50 = (var37 + var48) / var46;
                           double var52 = var50 - Math.floor(var50);
                           double var54 = TerrainNoise.smooth(0.29, 0.69, var52);
                           double var56 = var37
                              + (var54 - var52) * var39 * var44 * TerrainNoise.lerp(9.0, 25.0, TerrainNoise.smooth(-0.5, 0.65, var14.sampleX(var42)));
                           double var58 = TerrainNoise.smooth(var19, var21, var37);
                           if (this.broadMassifs) {
                              double var60 = TerrainNoise.lerp(var37, var56, 0.85);
                              if (var58 == 0.0) {
                                 var5[var35] = (float)var60;
                              } else {
                                 double var62 = var42 * 0.92 + var88 * 0.39;
                                 double var64 = var88 * 0.92 - var42 * 0.39;
                                 double var66 = 24.0 * var15.sampleX(var42);
                                 double var68 = 20.0 * var16.sampleX(var42);
                                 double var70 = TerrainNoise.sample(this.seed + 301L, var62 + var66, (var64 + var68) * 0.65, 58.0);
                                 double var72 = 1.0 - TerrainNoise.smooth(0.015, 0.34, Math.abs(var70));
                                 double var74 = 1.0 - Math.abs(TerrainNoise.sample(this.seed + 303L, (var62 + var66 * 0.4) * 0.72, var64, 48.0));
                                 double var76 = 11.0 * (var74 * var74 - 0.35);
                                 double var78 = TerrainNoise.smooth(-0.45, 0.55, var17.sampleX(var42));
                                 var5[var35] = (float)(var60 + var58 * (var76 - (12.0 + 9.0 * var78) * var72));
                              }
                           } else if (var58 == 0.0) {
                              var5[var35] = (float)var56;
                           } else {
                              double var89 = var42 * 0.92 + var88 * 0.39;
                              double var90 = var88 * 0.92 - var42 * 0.39;
                              double var91 = TerrainNoise.sample(this.seed + 301L, var89 + 30.0 * var15.sampleX(var42), var90 * 0.68, 39.0);
                              double var92 = 1.0 - TerrainNoise.smooth(0.01, 0.34, Math.abs(var91));
                              double var93 = TerrainNoise.sample(this.seed + 303L, var89 * 0.69, var90, 27.0);
                              double var94 = TerrainNoise.smooth(-0.52, 0.5, var17.sampleX(var42));
                              double var95 = 23.0 * (Math.abs(var93) - 0.32);
                              var5[var35] = (float)(var56 + var58 * (var95 - (16.0 + 23.0 * var94) * var92 + 11.0 * var18.sampleX(var42)));
                           }
                        }
                     }
                  }
               }
            }
         }
      }
   }

   private double finishRock(int var1, int var2, double var3) {
      double var5 = RockStrata.shapeRugged(this.seed, var1, var2, var3);
      if (this.broadMassifs) {
         double var29 = TerrainNoise.lerp(var3, var5, 0.85);
         double var30 = TerrainNoise.smooth(195.0, 395.0, var3);
         if (var30 == 0.0) {
            return var29;
         } else {
            double var31 = var1 * 0.92 + var2 * 0.39;
            double var32 = var2 * 0.92 - var1 * 0.39;
            double var33 = 24.0 * TerrainNoise.sample(this.seed + 302L, var1, var2, 96.0);
            double var34 = 20.0 * TerrainNoise.sample(this.seed + 306L, var1, var2, 104.0);
            double var35 = TerrainNoise.sample(this.seed + 301L, var31 + var33, (var32 + var34) * 0.65, 58.0);
            double var36 = 1.0 - TerrainNoise.smooth(0.015, 0.34, Math.abs(var35));
            double var23 = 1.0 - Math.abs(TerrainNoise.sample(this.seed + 303L, (var31 + var33 * 0.4) * 0.72, var32, 48.0));
            double var25 = 11.0 * (var23 * var23 - 0.35);
            double var27 = TerrainNoise.smooth(-0.45, 0.55, TerrainNoise.sample(this.seed + 305L, var1, var2, 138.0));
            return var29 + var30 * (var25 - (12.0 + 9.0 * var27) * var36);
         }
      } else {
         double var7 = TerrainNoise.smooth(204.0, 450.0, var3);
         if (var7 == 0.0) {
            return var5;
         } else {
            double var9 = var1 * 0.92 + var2 * 0.39;
            double var11 = var2 * 0.92 - var1 * 0.39;
            double var13 = TerrainNoise.sample(this.seed + 301L, var9 + 30.0 * TerrainNoise.sample(this.seed + 302L, var1, var2, 82.0), var11 * 0.68, 39.0);
            double var15 = 1.0 - TerrainNoise.smooth(0.01, 0.34, Math.abs(var13));
            double var17 = TerrainNoise.sample(this.seed + 303L, var9 * 0.69, var11, 27.0);
            double var19 = TerrainNoise.smooth(-0.52, 0.5, TerrainNoise.sample(this.seed + 305L, var1, var2, 121.0));
            double var21 = 23.0 * (Math.abs(var17) - 0.32);
            return var5 + var7 * (var21 - (16.0 + 23.0 * var19) * var15 + 11.0 * TerrainNoise.sample(this.seed + 304L, var1, var2, 18.0));
         }
      }
   }

   private static void addRange(
      List<GlacialRanges.Ridge> var0, double var1, double var3, GlacialValley var5, long var6, double var8, boolean var10, boolean var11, long var12
   ) {
      addRange(var0,var1,var3,var5,var6,var8,var10,var11,var12,0);
   }

   private static void addRange(
      List<GlacialRanges.Ridge> var0,double var1,double var3,GlacialValley var5,long var6,double var8,boolean var10,boolean var11,long var12,double fabric
   ) {
      GlacialRanges.Node var14 = null;
      // Preserve source-cell ownership and count of expensive segments. A few lesser ranges
      // terminate sooner, otherwise long neighboring massifs would erase every intermediate valley.
      double primary=TerrainNoise.smooth(.14,.43,TerrainNoise.unit(TerrainNoise.hash(var6,73,4)));
      double stride=328+fabric*(90+primary*292);
      double bend=TerrainNoise.lerp(94,235,TerrainNoise.unit(TerrainNoise.hash(var6,72,8)));
      int var15 = 2 + (int)(TerrainNoise.hash(var6, 15L, 9L) & 1L);

      for (int var16 = 0; var16 < 6; var16++) {
         long var17 = TerrainNoise.hash(var6, var16, 17L);
         double var19 = (var16 - 2.5) * 328.0 + TerrainNoise.lerp(-65.0, 65.0, TerrainNoise.unit(var17));
         double var21 = TerrainNoise.lerp(-173.0, 173.0, TerrainNoise.unit(TerrainNoise.hash(var17, 9L, 1L)));
         if(fabric>0) {
            var19+=(var16-2.5)*(stride-328);
            double swoop=bend*TerrainNoise.sample1D(var6+211,var19,1040);
            var21=TerrainNoise.lerp(var21,swoop+.22*var21,fabric);
         }
         double var23 = var8 * TerrainNoise.lerp(244.0, 533.0, TerrainNoise.unit(TerrainNoise.hash(var17, 3L, 0L)));
         if(fabric>0) {
            double along=TerrainNoise.sample1D(var6+872,var19,840);
            double regional=var8*(375+103*along)*(.64+.36*primary);
            var23=TerrainNoise.lerp(var23,regional,.75*fabric);
         }
         if (var11 && var16 == var15) {
            var23 = Math.max(var23, var8 * TerrainNoise.lerp(530.0, 620.0, TerrainNoise.unit(TerrainNoise.hash(var17, 6L, 10L))));
         } else if (var10 && var16 == var15) {
            var23 = Math.max(var23, var8 * TerrainNoise.lerp(470.0, 555.0, TerrainNoise.unit(TerrainNoise.hash(var17, 6L, 10L))));
         }

         if (var16 == 0 || var16 == 5) {
            var23 *= 0.58;
         }

         GlacialRanges.Node var25 = new GlacialRanges.Node(var1 + var5.x(var19, var21), var3 + var5.z(var19, var21), var23);
         if (var14 != null) {
            // Preserve valleys between elongated ridges rather than widening a blanket of uplift.
            var0.add(new GlacialRanges.Ridge(var14, var25, var17, 1-.17*fabric, var12, var11));
         }

         if (var16 >= 1 && var16 <= 4) {
            int var26 = var16 % 2 == 0 ? 1 : -1;
            double var27 = var21 + var26 * TerrainNoise.lerp(320.0, 650.0, TerrainNoise.unit(TerrainNoise.hash(var17, 7L, 9L)));
            double var29 = var19 + TerrainNoise.lerp(-260.0, 225.0, TerrainNoise.unit(TerrainNoise.hash(var17, 1L, 6L)));
            // Spurs descend obliquely as a family, with unequal extent; keep the saddle/foot.
            var29+=fabric*TerrainNoise.lerp(120,310,TerrainNoise.unit(TerrainNoise.hash(var17,21,6)))
                       *(TerrainNoise.unit(TerrainNoise.hash(var6,33,1))>.5?1:-1);
            double var31 = var11 ? TerrainNoise.lerp(0.58, 0.8, TerrainNoise.unit(TerrainNoise.hash(var17, 7L, 11L))) : 0.59;
            GlacialRanges.Node var33 = new GlacialRanges.Node(var1 + var5.x(var29, var27), var3 + var5.z(var29, var27), var23 * var31);
            var0.add(new GlacialRanges.Ridge(var25, var33, TerrainNoise.hash(var17, 6L, 7L), var11 ? 0.9 : 0.79, var12, var11));
            if (var10 && TerrainNoise.unit(TerrainNoise.hash(var17, 6L, 8L)) > (var11 ? 0.2 : 0.28)) {
               extendSpur(var0, var5, var33, var26, var17, var11, var12);
            }

            if (var11) {
               int var34 = -var26;
               boolean var35 = var16 == 2 || var16 == 3;
               double var36 = var21
                  + var34 * TerrainNoise.lerp(var35 ? 265.0 : 195.0, var35 ? 495.0 : 350.0, TerrainNoise.unit(TerrainNoise.hash(var17, 19L, 2L)));
               double var38 = var19 + TerrainNoise.lerp(-220.0, 220.0, TerrainNoise.unit(TerrainNoise.hash(var17, 19L, 3L)));
               double var40 = var23 * TerrainNoise.lerp(var35 ? 0.56 : 0.44, var35 ? 0.78 : 0.62, TerrainNoise.unit(TerrainNoise.hash(var17, 19L, 4L)));
               GlacialRanges.Node var42 = new GlacialRanges.Node(var1 + var5.x(var38, var36), var3 + var5.z(var38, var36), var40);
               var0.add(new GlacialRanges.Ridge(var25, var42, TerrainNoise.hash(var17, 19L, 5L), var35 ? 0.82 : 0.68, var12, var11));
            }
         }

         var14 = var25;
      }
   }

   private static void extendSpur(List<GlacialRanges.Ridge> var0, GlacialValley var1, GlacialRanges.Node var2, int var3, long var4, boolean var6, long var7) {
      double var9 = TerrainNoise.lerp(-435.0, 275.0, TerrainNoise.unit(TerrainNoise.hash(var4, 12L, 3L)));
      double var11 = var3 * TerrainNoise.lerp(260.0, 485.0, TerrainNoise.unit(TerrainNoise.hash(var4, 12L, 4L)));
      double var13 = var6
         ? TerrainNoise.lerp(0.3, 0.5, TerrainNoise.unit(TerrainNoise.hash(var4, 12L, 5L)))
         : TerrainNoise.lerp(0.18, 0.36, TerrainNoise.unit(TerrainNoise.hash(var4, 12L, 5L)));
      GlacialRanges.Node var15 = new GlacialRanges.Node(var2.x + var1.x(var9, var11), var2.z + var1.z(var9, var11), var2.height * var13);
      var0.add(new GlacialRanges.Ridge(var2, var15, TerrainNoise.hash(var4, 12L, 6L), var6 ? 0.74 : 0.63, var7, var6));
   }

   private double elevation(GlacialRanges.Ridge[] var1, int var2, int var3) {
      double var4 = var2;
      double var6 = var3;
      double var8 = TerrainNoise.sample(this.seed + 31L, var4, var6, 59.0);
      double var10 = this.broadMassifs ? 66.0 : 73.0;
      double var12 = this.broadMassifs ? 18.0 : 29.0;
      double var14 = var4 + var10 * TerrainNoise.sample(this.seed + 28L, var4, var6, 234.0) + var12 * var8;
      double var16 = var6 + var10 * TerrainNoise.sample(this.seed + 29L, var4, var6, 221.0) + var12 * TerrainNoise.sample(this.seed + 30L, var4, var6, 61.0);
      double var18 = 0.0;
      double var20 = 0.0;
      if (this.broadMassifs) {
         for (GlacialRanges.Ridge var25 : var1) {
            if (var25.maxHeight < var20) {
               break;
            }

            double var26 = var25.heightAtBounded(var14, var16, this.layered, this.rugged, true, var20);
            var20 = Math.max(var20, Math.min(var18, var26));
            var18 = Math.max(var18, var26);
         }

         double var53 = Math.min(72.0, 0.26 * (var18 + var20));
         double var58 = var53 - (var18 - var20);
         if (var58 > 0.0) {
            var18 += var58 * var58 / (4.0 * var53);
         }
      } else {
         for (GlacialRanges.Ridge var61 : var1) {
            double var62 = var61.heightAtBounded(var14, var16, this.layered, this.rugged, false, var18);
            var18 = Math.max(var18, var62);
         }
      }

      double var55 = 76.0 + 11.0 * TerrainNoise.sample(this.seed + 54L, var4, var6, 800.0) + 5.4 * TerrainNoise.sample(this.seed + 55L, var4, var6, 182.0);
      double var60 = this.valley.along(var4, var6);
      double var63 = this.valley.across(var4, var6);
      double var28 = (var60 - 725.0) / (this.broadMassifs ? 720.0 : 640.0);
      double var30 = var63 / (this.broadMassifs ? 335.0 : 260.0);
      double var32;
      if (this.broadMassifs) {
         double var34 = Math.max(0.0, Math.abs(var28) - 0.200001);
         double var36 = Math.max(0.0, Math.abs(var30) - 0.310001);
         if (var34 * var34 + var36 * var36 >= 2.320001) {
            var32 = 0.0;
         } else {
            double var38 = var28
               + 0.14 * TerrainNoise.sample(this.seed + 59L, var4, var6, 285.0)
               + 0.06 * TerrainNoise.sample(this.seed + 62L, var4, var6, 120.0);
            double var40 = var30
               + 0.22 * TerrainNoise.sample(this.seed + 60L, var4, var6, 235.0)
               + 0.09 * TerrainNoise.sample(this.seed + 63L, var4, var6, 110.0);
            var32 = 1.0 - TerrainNoise.smooth(0.24, 2.32, var38 * var38 + var40 * var40);
         }
      } else {
         var32 = 1.0 - TerrainNoise.smooth(0.26, 1.37, var28 * var28 + var30 * var30);
      }

      var55 = TerrainNoise.lerp(var55, 72.0 + 2.2 * TerrainNoise.sample(this.seed + 56L, var4, var6, 273.0), var32 * 0.87);
      var18 *= 1.0 - (this.rugged ? 0.97 : 0.87) * var32;
      double var64 = this.broadMassifs ? TerrainNoise.smooth(14.0, 145.0, var18) : TerrainNoise.smooth(35.0, 280.0, var18);
      double var65 = 0.0;
      if (var64 > 0.0) {
         if (this.broadMassifs) {
            double var66 = 1.0 - Math.abs(TerrainNoise.sample(this.seed + 35L, var14 * 0.92 + var16 * 0.39, var16 * 0.92 - var14 * 0.39, 185.0));
            double var69 = MathCompat.clamp(var66 * 1.45, 0.22, 1.0);
            double var42 = 1.0 - Math.abs(TerrainNoise.sample(this.seed + 36L, var14 * 0.78 - var16 * 0.62, var16 * 0.78 + var14 * 0.62, 86.0));
            double var44 = MathCompat.clamp(var42 * 1.45, 0.22, 1.0);
            double var46 = 1.0 - Math.abs(TerrainNoise.sample(this.seed + 37L, var14, var16, 42.0));
            double var48 = (var66 * var66 - 0.34) * 44.0 + (var42 * var42 - 0.34) * 22.0 * var69 + (var46 * var46 - 0.34) * 10.0 * var69 * var44;
            var65 = var48 + 5.5 * var8;
         } else {
            var65 = 18.0 * var8 + 10.0 * TerrainNoise.sample(this.seed + 32L, var4, var6, 26.0) + 6.0 * TerrainNoise.sample(this.seed + 33L, var4, var6, 15.0);
         }
      }

      if (this.layered) {
         var55 += 18.0 * this.homeShore.headlands((var60 - 725.0) / 509.0, var63 / 174.0);
         if (var18 > cleftMinThreshold(this.broadMassifs)) {
            double var67 = 1.0
               - TerrainNoise.smooth(
                  this.broadMassifs ? 0.015 : 0.06,
                  this.broadMassifs ? 0.34 : 0.52,
                  Math.abs(
                     TerrainNoise.sample(this.seed + 34L, this.broadMassifs ? var14 : var4, this.broadMassifs ? var16 : var6, this.broadMassifs ? 112.0 : 79.0)
                  )
               );
            var65 -= (this.broadMassifs ? 26.0 : 37.0)
               * var67
               * TerrainNoise.smooth(cleftMinThreshold(this.broadMassifs), this.broadMassifs ? 225.0 : 260.0, var18);
         }
      }

      double var68 = var4 * var4 + var6 * var6;
      double var70;
      if (this.broadMassifs) {
         var70 = var68 <= 6084.0 ? 0.0 : (var68 >= 122500.0 ? 1.0 : TerrainNoise.smooth(78.0, 350.0, Math.sqrt(var68)));
      } else {
         var70 = TerrainNoise.smooth(4900.0, 60025.0, var68);
      }

      double var71 = 0.0;
      if (this.broadMassifs && var32 < 0.999 && var70 > 0.0) {
         double var72 = TerrainNoise.smooth(-0.08, 0.62, TerrainNoise.sample(this.seed + 57L, var4, var6, 740.0));
         if (var72 > 0.0) {
            double var74 = 20.0 * (0.5 + 0.5 * TerrainNoise.sample(this.seed + 64L, var4, var6, 310.0));
            double var76 = 1.0 - Math.abs(TerrainNoise.sample(this.seed + 58L, var14, var16, 260.0));
            double var50 = 1.0 - Math.abs(TerrainNoise.sample(this.seed + 61L, var14 * 0.6 - var16 * 0.8, var16 * 0.6 + var14 * 0.8, 130.0));
            var71 = var72 * (var74 + 36.0 * var76 * var76 + 14.0 * var50 * var50 * var76) * (1.0 - var32) * var70;
         }
      }

      double var73 = var55 + var71 + (var18 + var65 * var64) * var70;
      double var75 = this.broadMassifs ? 615.0 : 590.0;
      double var77 = this.broadMassifs ? 65.0 : (this.rugged ? 68.0 : 89.0);
      return var73 <= var75 ? var73 : var75 + (var73 - var75) / (1.0 + (var73 - var75) / var77);
   }

   private static double cleftMinThreshold(boolean var0) {
      return var0 ? 66.0 : 95.0;
   }

   private static boolean segmentWithinBox(GlacialRanges.Ridge var0, double var1, double var3, double var5, double var7) {
      return segmentToBoxDistSq(var0, var1, var3, var5, var7) < var0.maxCutoffSq;
   }

   private static double segmentToBoxDistSq(GlacialRanges.Ridge var0, double var1, double var3, double var5, double var7) {
      double var9 = var0.startX;
      double var11 = var0.startZ;
      double var13 = var0.endX;
      double var15 = var0.endZ;
      if ((!(var9 >= var1) || !(var9 <= var5) || !(var11 >= var3) || !(var11 <= var7))
         && (!(var13 >= var1) || !(var13 <= var5) || !(var15 >= var3) || !(var15 <= var7))) {
         if (segmentIntersectsBox(var9, var11, var0.dx, var0.dz, var0.invDx, var0.invDz, var1, var3, var5, var7)) {
            return 0.0;
         } else {
            double var17 = Math.min(pointToBoxSq(var9, var11, var1, var3, var5, var7), pointToBoxSq(var13, var15, var1, var3, var5, var7));
            var17 = Math.min(var17, pointToSegSq(var1, var3, var9, var11, var0.dx, var0.dz, var0.invLengthSquared));
            var17 = Math.min(var17, pointToSegSq(var5, var3, var9, var11, var0.dx, var0.dz, var0.invLengthSquared));
            var17 = Math.min(var17, pointToSegSq(var1, var7, var9, var11, var0.dx, var0.dz, var0.invLengthSquared));
            return Math.min(var17, pointToSegSq(var5, var7, var9, var11, var0.dx, var0.dz, var0.invLengthSquared));
         }
      } else {
         return 0.0;
      }
   }

   private static boolean segmentIntersectsBox(
      double var0, double var2, double var4, double var6, double var8, double var10, double var12, double var14, double var16, double var18
   ) {
      double var20 = 0.0;
      double var22 = 1.0;
      if (var4 == 0.0) {
         if (var0 < var12 || var0 > var16) {
            return false;
         }
      } else {
         double var24 = (var12 - var0) * var8;
         double var26 = (var16 - var0) * var8;
         if (var24 > var26) {
            double var28 = var24;
            var24 = var26;
            var26 = var28;
         }

         if (var24 > var20) {
            var20 = var24;
         }

         if (var26 < var22) {
            var22 = var26;
         }

         if (var20 > var22) {
            return false;
         }
      }

      if (var6 != 0.0) {
         double var30 = (var14 - var2) * var10;
         double var31 = (var18 - var2) * var10;
         if (var30 > var31) {
            double var32 = var30;
            var30 = var31;
            var31 = var32;
         }

         if (var30 > var20) {
            var20 = var30;
         }

         if (var31 < var22) {
            var22 = var31;
         }

         return var20 <= var22;
      } else {
         return var2 >= var14 && var2 <= var18;
      }
   }

   private static double pointToBoxSq(double var0, double var2, double var4, double var6, double var8, double var10) {
      double var12 = var0 < var4 ? var4 - var0 : (var0 > var8 ? var0 - var8 : 0.0);
      double var14 = var2 < var6 ? var6 - var2 : (var2 > var10 ? var2 - var10 : 0.0);
      return var12 * var12 + var14 * var14;
   }

   private static double pointToSegSq(double var0, double var2, double var4, double var6, double var8, double var10, double var12) {
      double var14 = var0 - var4;
      double var16 = var2 - var6;
      double var18 = (var14 * var8 + var16 * var10) * var12;
      double var20 = var18 <= 0.0 ? 0.0 : (var18 >= 1.0 ? 1.0 : var18);
      double var22 = var14 - var20 * var8;
      double var24 = var16 - var20 * var10;
      return var22 * var22 + var24 * var24;
   }

   private record Node(double x, double z, double height) {
   }

   static final class Ridge {
      final GlacialRanges.Node start;
      final GlacialRanges.Node end;
      final double dx;
      final double dz;
      final double invDx;
      final double invDz;
      final double invLengthSquared;
      final double invLength;
      final double reach;
      final double ruggedPad;
      final double shoulder;
      final double crest;
      final double saddle;
      final double aspect;
      final double dolomite;
      final double left;
      final double right;
      final double north;
      final double south;
      final long id;
      final double startX;
      final double startZ;
      final double endX;
      final double endZ;
      final double startH;
      final double endH;
      final double leftPad;
      final double rightPad;
      final double northPad;
      final double southPad;
      final double shoulderMult;
      final double upperMult;
      final double crestMult;
      final double maxHeight;
      final double maxCutoffSq;
      final double maxWidthBroad;
      final double footReachMax1;
      final double maxShoulderW1;
      final double maxFaceW1;
      final double maxCrestW1;
      final double spireW;

      Ridge(GlacialRanges.Node var1, GlacialRanges.Node var2, long var3, double var5, long var7, boolean var9) {
         this(
            var1,
            var2,
            var3,
            var5,
            TerrainNoise.lerp(494.0, 682.0, TerrainNoise.unit(var3)) * var5,
            1.0 / squared(var2.x - var1.x, var2.z - var1.z),
            var7,
            var9
         );
      }

      private Ridge(GlacialRanges.Node var1, GlacialRanges.Node var2, long var3, double var5, double var7, double var9, long var11, boolean var13) {
         this(
            var1,
            var2,
            var2.x - var1.x,
            var2.z - var1.z,
            var9,
            Math.sqrt(var9),
            var7,
            1.95 * var7 + 92.0,
            TerrainNoise.lerp(205.0, 337.0, TerrainNoise.unit(TerrainNoise.hash(var3, 1L, 0L))) * var5,
            TerrainNoise.lerp(53.0, 117.0, TerrainNoise.unit(TerrainNoise.hash(var3, 0L, 1L))) * var5,
            TerrainNoise.lerp(0.17, 0.41, TerrainNoise.unit(TerrainNoise.hash(var3, 1L, 1L))),
            TerrainNoise.lerp(-0.29, 0.29, TerrainNoise.unit(TerrainNoise.hash(var3, 2L, 0L))),
            var13 ? TerrainNoise.smooth(0.18, 0.52, TerrainNoise.sample(var11 + 771L, 0.5 * (var1.x + var2.x), 0.5 * (var1.z + var2.z), 1850.0)) : 0.0,
            Math.min(var1.x, var2.x) - var7 * 1.3,
            Math.max(var1.x, var2.x) + var7 * 1.3,
            Math.min(var1.z, var2.z) - var7 * 1.3,
            Math.max(var1.z, var2.z) + var7 * 1.3,
            var3,
            var13
         );
      }

      private Ridge(
         GlacialRanges.Node var1,
         GlacialRanges.Node var2,
         double var3,
         double var5,
         double var7,
         double var9,
         double var11,
         double var13,
         double var15,
         double var17,
         double var19,
         double var21,
         double var23,
         double var25,
         double var27,
         double var29,
         double var31,
         long var33,
         boolean var35
      ) {
         this.start = var1;
         this.end = var2;
         this.dx = var3;
         this.dz = var5;
         this.invDx = var3 != 0.0 ? 1.0 / var3 : 0.0;
         this.invDz = var5 != 0.0 ? 1.0 / var5 : 0.0;
         this.invLengthSquared = var7;
         this.invLength = var9;
         this.reach = var11;
         this.ruggedPad = var13;
         this.shoulder = var15;
         this.crest = var17;
         this.saddle = var19;
         this.aspect = var21;
         this.dolomite = var23;
         this.left = var25;
         this.right = var27;
         this.north = var29;
         this.south = var31;
         this.id = var33;
         this.startX = var1.x;
         this.startZ = var1.z;
         this.endX = var2.x;
         this.endZ = var2.z;
         this.startH = var1.height;
         this.endH = var2.height;
         this.leftPad = var25 - var13;
         this.rightPad = var27 + var13;
         this.northPad = var29 - var13;
         this.southPad = var31 + var13;
         this.shoulderMult = TerrainNoise.lerp(1.86, 1.54, var23);
         this.upperMult = TerrainNoise.lerp(1.22, 0.94, var23);
         this.crestMult = TerrainNoise.lerp(1.5, 1.12, var23);
         double var36 = 1.0 + 1.08 * Math.abs(var21);
         double var38 = 1.0 + Math.abs(var21);
         double var40 = Math.max(var11 * 2.38 * var36 + 56.0, var11 * 1.62 * var38 + 61.0) + 4.0;
         this.maxCutoffSq = var40 * var40;
         this.maxWidthBroad = var36;
         this.footReachMax1 = var11 * 2.36;
         this.maxShoulderW1 = var15 * (this.shoulderMult + 0.48) + 54.0;
         this.maxFaceW1 = var15 * (this.upperMult + 0.36) + 30.0;
         this.maxCrestW1 = var17 * (this.crestMult + 0.28) + 22.0;
         this.spireW = var17 * 1.65;
         if (var35) {
            double var42 = Math.max(this.startH, this.endH) + 53.0 + Math.max(0.0, var23) * 43.4;
            this.maxHeight = var42 * 1.13 + 1.0;
         } else {
            this.maxHeight = Double.POSITIVE_INFINITY;
         }
      }

      boolean intersects(int var1, int var2, int var3, int var4, boolean var5) {
         double var6 = 106.0 + (var5 ? this.ruggedPad : 0.0);
         return this.left <= var3 + var6 && this.right >= var1 - var6 && this.north <= var4 + var6 && this.south >= var2 - var6;
      }

      double heightAt(double var1, double var3, boolean var5, boolean var6, boolean var7) {
         return this.heightAtBounded(var1, var3, var5, var6, var7, -1.0);
      }

      double heightAtBounded(double var1, double var3, boolean var5, boolean var6, boolean var7, double var8) {
         if (var6) {
            if (var1 < this.leftPad || var1 > this.rightPad || var3 < this.northPad || var3 > this.southPad) {
               return 0.0;
            }
         } else if (var1 < this.left || var1 > this.right || var3 < this.north || var3 > this.south) {
            return 0.0;
         }

         double var10 = var1 - this.startX;
         double var12 = var3 - this.startZ;
         double var14 = (var10 * this.dx + var12 * this.dz) * this.invLengthSquared;
         double var16 = var14 <= 0.0 ? 0.0 : (var14 >= 1.0 ? 1.0 : var14);
         double var18 = var10 - var16 * this.dx;
         double var20 = var12 - var16 * this.dz;
         double var22 = this.invLength;
         double var24 = (var18 * this.dz - var20 * this.dx) * var22;
         double var26 = var24 / 200.0;
         double var28 = var26 <= -1.0 ? -1.0 : (var26 >= 1.0 ? 1.0 : var26);
         if (var7) {
            return this.massifProfileBounded(var16, var18, var20, var24, var28, var22, var8);
         } else if (var6) {
            return this.ruggedProfile(var16, var18, var20, var24, var28, var22);
         } else {
            double var30 = Math.sqrt(var18 * var18 + var20 * var20) / (1.0 + this.aspect * var28);
            if (var5) {
               double var44 = 1.0 + 0.14 * Math.sin(var16 * 28.0 + this.aspect * 14.0) * (1.0 - TerrainNoise.smooth(0.26, 0.5, Math.abs(var16 - 0.5)));
               double var45 = 0.34 * (1.0 - TerrainNoise.smooth(0.0, this.reach, var30));
               double var46 = 0.39 * (1.0 - TerrainNoise.smooth(26.0, this.shoulder * var44, var30));
               double var47 = 0.27 * Math.max(0.0, 1.0 - var30 / (this.crest * 0.81));
               double var40 = 4.0 * var16 * (1.0 - var16);
               double var42 = TerrainNoise.lerp(this.startH, this.endH, var16) * (1.0 - this.saddle * var40 * (1.18 - 0.18 * var40));
               return var42 * (var45 + var46 + var47);
            } else {
               double var32 = 0.28 * (1.0 - TerrainNoise.smooth(0.0, this.reach, var30));
               double var34 = 0.53 * (1.0 - TerrainNoise.smooth(28.0, this.shoulder, var30));
               double var36 = 0.19 * Math.max(0.0, 1.0 - var30 / this.crest);
               double var38 = TerrainNoise.lerp(this.startH, this.endH, var16) * (1.0 - this.saddle * 4.0 * var16 * (1.0 - var16));
               return var38 * (var32 + var34 + var36);
            }
         }
      }

      private double massifProfileBounded(double var1, double var3, double var5, double var7, double var9, double var11, double var13) {
         double var15 = 4.0 * var1 * (1.0 - var1);
         double var17 = 1.0 + 1.08 * this.aspect * var9;
         double var19 = this.reach * 2.38;
         double var21 = var3 * var3 + var5 * var5;
         double var23 = var19 * var17 + 56.0 * var15;
         if (var21 >= var23 * var23) {
            return 0.0;
         } else {
            double var25 = TerrainNoise.smooth(0.0, 0.18, var1) * (1.0 - TerrainNoise.smooth(0.82, 1.0, var1));
            double var27 = this.reach * (2.02 + 0.34 * var25);
            double var29 = this.shoulder * (this.shoulderMult + 0.48 * var25) + 54.0;
            double var31 = this.shoulder * (this.upperMult + 0.36 * var25) + 30.0;
            double var33 = this.crest * (this.crestMult + 0.28 * var25) + 22.0;
            double var35 = (var15 > 0.0 ? Math.max(0.0, Math.abs(var7) - 53.000001 * var15) : Math.sqrt(var21)) / var17;
            if (var35 >= var27 + 1.0E-9) {
               return 0.0;
            } else {
               double var37 = TerrainNoise.lerp(this.startH, this.endH, var1) * (1.0 - 0.9 * this.saddle * var15);
               double var39 = this.crest * 1.65;
               if (var13 >= 0.0) {
                  double var41 = var37;
                  if (var15 > 0.0 && var35 < var29) {
                     double var43 = this.dolomite > 0.0 && var35 < var39 ? this.dolomite * (1.0 - TerrainNoise.smooth(0.0, var39, var35)) * 43.4 : 0.0;
                     var41 = var37 + var15 * (1.0 - TerrainNoise.smooth(0.0, var29, var35)) * (53.0 + var43);
                  }

                  if (var41 <= 0.0) {
                     if (var13 > 0.0 || var41 <= -1.0E-6) {
                        return 0.0;
                     }
                  } else if (var13 > 0.0) {
                     double var74 = upperBoundProfile(var35, var27, var29, var31, var33, var25);
                     if (var41 * var74 * 1.000001 < var13) {
                        return 0.0;
                     }
                  }
               }

               double var73 = var1 / var11;
               double var75;
               if (var15 > 0.0) {
                  double var45 = var15 * (38.0 * TerrainNoise.sample1D(this.id + 21L, var73, 165.0) + 15.0 * TerrainNoise.sample1D(this.id + 22L, var73, 62.0));
                  var75 = Math.abs(var7 - var45) / var17;
                  if (var75 >= var27 + 1.0E-9) {
                     return 0.0;
                  }

                  if (var13 > 0.0) {
                     double var47 = var37;
                     if (var75 < var29) {
                        double var49 = this.dolomite > 0.0 && var75 < var39 ? this.dolomite * (1.0 - TerrainNoise.smooth(0.0, var39, var75)) * 43.4 : 0.0;
                        var47 = var37 + var15 * (1.0 - TerrainNoise.smooth(0.0, var29, var75)) * (53.0 + var49);
                     }

                     if (var47 <= 0.0) {
                        return 0.0;
                     }

                     double var78 = upperBoundProfile(var75, var27, var29, var31, var33, var25);
                     if (var47 * var78 * 1.000001 < var13) {
                        return 0.0;
                     }
                  }
               } else {
                  var75 = Math.sqrt(var21) / var17;
                  if (var75 >= var27 + 1.0E-9) {
                     return 0.0;
                  }
               }

               double var76 = this.dolomite;
               double var77 = 0.0;
               double var79 = 0.0;
               if (var25 > 0.0) {
                  double var51 = TerrainNoise.sample(this.id + 29L, var73, 195.0 * var9, 172.0);
                  double var53 = TerrainNoise.sample(this.id + 31L, var73, 250.0 * var9, 78.0);
                  double var55 = 1.0 - 2.0 * Math.abs(var51);
                  double var57 = 1.0 - 2.0 * Math.abs(var53);
                  double var59 = 0.68 * var55 + 0.32 * var57;
                  var77 = Math.max(0.0, var59);
                  var79 = Math.max(0.0, -var59);
               }

               double var80 = this.reach * (2.02 + 0.34 * var25 * var77 - 0.14 * var25 * var79);
               if (var75 >= var80) {
                  return 0.0;
               } else {
                  double var81 = 1.0 - var75 / var80;
                  double var82 = 0.31 * var81 * var81;
                  double var83 = this.shoulder * (this.shoulderMult + 0.48 * var25 * var77 - 0.24 * var25 * var79) + 54.0;
                  if (var75 < var83) {
                     double var84 = 1.0 - var75 / var83;
                     var82 += 0.38 * var84 * Math.sqrt(var84);
                     double var61 = this.shoulder * (this.upperMult + 0.36 * var25 * var77 - 0.3 * var25 * var79) + 30.0;
                     if (var75 < var61) {
                        double var63 = 1.0 - var75 / var61;
                        var82 += 0.18 * var63 * Math.sqrt(Math.sqrt(var63));
                     }

                     double var89 = this.crest * (this.crestMult + 0.28 * var25 * var77 - 0.22 * var25 * var79) + 22.0;
                     if (var75 < var89) {
                        double var65 = 1.0 - var75 / var89;
                        var82 += 0.13 * var65;
                     }

                     if (var79 > 0.0) {
                        double var92 = TerrainNoise.smooth(18.0, 102.0, var75) * (1.0 - TerrainNoise.smooth(165.0, var83, var75));
                        var82 -= 0.13 * var79 * var25 * var92;
                     }
                  }

                  double var85 = var83 * 1.34;
                  if (var77 > 0.0 && var75 < var85) {
                     double var86 = TerrainNoise.smooth(10.0, 76.0, var75) * (1.0 - TerrainNoise.smooth(150.0, var85, var75));
                     var82 += 0.13 * var77 * var25 * var86;
                  }

                  if (var82 <= 0.0 && var13 >= 0.0) {
                     return 0.0;
                  } else {
                     if (var13 > 0.0) {
                        double var87 = var37;
                        if (var15 > 0.0 && var75 < var83) {
                           double var90 = var76 > 0.0 && var75 < var39 ? var76 * (1.0 - TerrainNoise.smooth(0.0, var39, var75)) * 43.4 : 0.0;
                           var87 = var37 + var15 * (1.0 - TerrainNoise.smooth(0.0, var83, var75)) * (53.0 + var90);
                        }

                        if (var87 <= 0.0 || var87 * var82 * 1.000001 < var13) {
                           return 0.0;
                        }
                     }

                     double var88 = var37;
                     if (var15 > 0.0 && var75 < var83) {
                        double var91 = 1.0 - 2.0 * Math.abs(TerrainNoise.sample1D(this.id + 33L, var73, 142.0));
                        double var93 = TerrainNoise.sample1D(this.id + 34L, var73, 58.0);
                        double var67 = 38.0 * var91 + 15.0 * var93;
                        if (var76 > 0.0) {
                           double var69 = 1.0 - Math.abs(TerrainNoise.sample1D(this.id + 42L, var73, 68.0));
                           double var71 = 1.0 - TerrainNoise.smooth(0.0, var39, var75);
                           var67 += var76 * var71 * (var69 * var69 - 0.3) * 62.0;
                        }

                        var88 = var37 + var15 * (1.0 - TerrainNoise.smooth(0.0, var83, var75)) * var67;
                     }

                     return var88 * Math.max(0.0, var82);
                  }
               }
            }
         }
      }

      private static double upperBoundProfile(double var0, double var2, double var4, double var6, double var8, double var10) {
         if (var0 >= var2) {
            return 0.0;
         } else {
            double var12 = 1.0 - var0 / var2;
            double var14 = 0.31 * var12 * var12;
            if (var0 < var4) {
               double var16 = 1.0 - var0 / var4;
               var14 += 0.38 * var16 * (0.5 + 0.5 * var16);
               if (var0 < var6) {
                  double var18 = 1.0 - var0 / var6;
                  var14 += 0.18 * var18 * (0.75 + 0.25 * var18);
               }

               if (var0 < var8) {
                  var14 += 0.13 * (1.0 - var0 / var8);
               }
            }

            double var20 = var4 * 1.34;
            if (var10 > 0.0 && var0 < var20) {
               var14 += 0.13 * var10 * (1.0 - TerrainNoise.smooth(150.0, var20, var0));
            }

            return var14;
         }
      }

      private double ruggedProfile(double var1, double var3, double var5, double var7, double var9, double var11) {
         double var13 = var1 / var11;
         double var15 = 4.0 * var1 * (1.0 - var1);
         double var17 = 1.0 + this.aspect * var9;
         double var19 = this.reach * 1.62;
         double var21 = Math.sqrt(var3 * var3 + var5 * var5);
         if (var21 >= var19 * var17 + 61.0 * var15) {
            return 0.0;
         } else {
            double var23 = var21 / var17;
            if (var15 > 0.0) {
               double var25 = var15 * (41.0 * TerrainNoise.sample1D(this.id + 21L, var13, 144.0) + 20.0 * TerrainNoise.sample1D(this.id + 22L, var13, 51.0));
               var23 = Math.abs(var7 - var25) / var17;
            }

            double var43 = 0.25 * (1.0 - TerrainNoise.smooth(23.0, var19, var23));
            double var27 = 0.11 * (1.0 - TerrainNoise.smooth(15.0, this.reach * 0.84, var23));
            double var29 = TerrainNoise.lerp(this.startH, this.endH, var1) * (1.0 - 1.15 * this.saddle * var15);
            double var31 = this.shoulder * 0.94;
            if (var23 >= var31) {
               return var29 * (var43 + var27);
            } else {
               double var33 = var15 * TerrainNoise.smooth(-0.12, 0.69, TerrainNoise.sample(this.id + 29L, var13, 132.0 * var9, 109.0));
               double var35 = var31 - this.shoulder * 0.52 * var33;
               double var37 = 0.3 * (1.0 - TerrainNoise.smooth(12.0, var35, var23));
               double var39 = 0.34 * Math.max(0.0, 1.0 - var23 / (this.crest * (0.83 - 0.31 * var33)));
               double var41 = var15
                  * (1.0 - TerrainNoise.smooth(0.0, var31, var23))
                  * (29.0 * TerrainNoise.sample1D(this.id + 33L, var13, 105.0) + 12.0 * TerrainNoise.sample1D(this.id + 34L, var13, 42.0));
               return (var29 + var41) * (var43 + var27 + var37 + var39);
            }
         }
      }

      private static double squared(double var0, double var2) {
         return var0 * var0 + var2 * var2;
      }
   }

   private static final class TileScratch {
      final TerrainNoise.RowSampler rs31 = new TerrainNoise.RowSampler();
      final TerrainNoise.RowSampler rs28 = new TerrainNoise.RowSampler();
      final TerrainNoise.RowSampler rs29 = new TerrainNoise.RowSampler();
      final TerrainNoise.RowSampler rs30 = new TerrainNoise.RowSampler();
      final TerrainNoise.RowSampler rs54 = new TerrainNoise.RowSampler();
      final TerrainNoise.RowSampler rs55 = new TerrainNoise.RowSampler();
      final TerrainNoise.RowSampler rs56 = new TerrainNoise.RowSampler();
      final TerrainNoise.RowSampler rs57 = new TerrainNoise.RowSampler();
      final TerrainNoise.RowSampler rs64 = new TerrainNoise.RowSampler();
      final TerrainNoise.RowSampler rs741 = new TerrainNoise.RowSampler();
      final TerrainNoise.RowSampler rs742 = new TerrainNoise.RowSampler();
      final TerrainNoise.RowSampler rs732 = new TerrainNoise.RowSampler();
      final TerrainNoise.RowSampler rs733 = new TerrainNoise.RowSampler();
      final TerrainNoise.RowSampler rs734 = new TerrainNoise.RowSampler();
      final TerrainNoise.RowSampler rs738 = new TerrainNoise.RowSampler();
      final TerrainNoise.RowSampler rs739 = new TerrainNoise.RowSampler();
      final TerrainNoise.RowSampler rs743 = new TerrainNoise.RowSampler();
      final TerrainNoise.RowSampler rs302 = new TerrainNoise.RowSampler();
      final TerrainNoise.RowSampler rs306 = new TerrainNoise.RowSampler();
      final TerrainNoise.RowSampler rs305 = new TerrainNoise.RowSampler();
      final TerrainNoise.RowSampler rs304 = new TerrainNoise.RowSampler();
      double[] pxBuf = new double[256];
      double[] pzBuf = new double[256];
      double[] fracBuf = new double[256];
      double[] baseBuf = new double[256];
      double[] n56Buf = new double[256];
      double[] highBuf = new double[256];
      double[] pastBuf = new double[256];
      GlacialRanges.Ridge[] subRidges = new GlacialRanges.Ridge[64];
      double[] subMaxH = new double[64];

      void ensureCells(int var1) {
         if (this.pxBuf.length < var1) {
            this.pxBuf = new double[var1];
            this.pzBuf = new double[var1];
            this.fracBuf = new double[var1];
            this.baseBuf = new double[var1];
            this.n56Buf = new double[var1];
            this.highBuf = new double[var1];
            this.pastBuf = new double[var1];
         }
      }

      void ensureRidges(int var1) {
         if (this.subRidges.length < var1) {
            this.subRidges = new GlacialRanges.Ridge[var1];
            this.subMaxH = new double[var1];
         }
      }
   }
}
