package dev.terraalpina.terrain;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;
import java.util.function.IntFunction;

final class CaveShapes {
   static final int MAX_REACH = 86;
   private static final int CELL_SHIFT = 3;
   private static final CaveShapes.BoundsExtractor<CaveShapes.ArchNode> ARCH_BOUNDS = new CaveShapes.BoundsExtractor<CaveShapes.ArchNode>() {
      public int minX(CaveShapes.ArchNode var1) {
         return var1.minX;
      }

      public int maxX(CaveShapes.ArchNode var1) {
         return var1.maxX;
      }

      public int minY(CaveShapes.ArchNode var1) {
         return var1.minY;
      }

      public int maxY(CaveShapes.ArchNode var1) {
         return var1.maxY;
      }

      public int minZ(CaveShapes.ArchNode var1) {
         return var1.minZ;
      }

      public int maxZ(CaveShapes.ArchNode var1) {
         return var1.maxZ;
      }
   };
   private static final CaveShapes.BoundsExtractor<CaveShapes.Hoodoo> HOODOO_BOUNDS = new CaveShapes.BoundsExtractor<CaveShapes.Hoodoo>() {
      public int minX(CaveShapes.Hoodoo var1) {
         return var1.minX;
      }

      public int maxX(CaveShapes.Hoodoo var1) {
         return var1.maxX;
      }

      public int minY(CaveShapes.Hoodoo var1) {
         return var1.minY;
      }

      public int maxY(CaveShapes.Hoodoo var1) {
         return var1.maxY;
      }

      public int minZ(CaveShapes.Hoodoo var1) {
         return var1.minZ;
      }

      public int maxZ(CaveShapes.Hoodoo var1) {
         return var1.maxZ;
      }
   };
   private static final CaveShapes.BoundsExtractor<CaveShapes.BasaltPrism> BASALT_BOUNDS = new CaveShapes.BoundsExtractor<CaveShapes.BasaltPrism>() {
      public int minX(CaveShapes.BasaltPrism var1) {
         return var1.minX;
      }

      public int maxX(CaveShapes.BasaltPrism var1) {
         return var1.maxX;
      }

      public int minY(CaveShapes.BasaltPrism var1) {
         return var1.minY;
      }

      public int maxY(CaveShapes.BasaltPrism var1) {
         return var1.maxY;
      }

      public int minZ(CaveShapes.BasaltPrism var1) {
         return var1.minZ;
      }

      public int maxZ(CaveShapes.BasaltPrism var1) {
         return var1.maxZ;
      }
   };
   private static final CaveShapes.BoundsExtractor<CaveShapes.Spire> SPIRE_BOUNDS = new CaveShapes.BoundsExtractor<CaveShapes.Spire>() {
      public int minX(CaveShapes.Spire var1) {
         return var1.minX;
      }

      public int maxX(CaveShapes.Spire var1) {
         return var1.maxX;
      }

      public int minY(CaveShapes.Spire var1) {
         return var1.minY;
      }

      public int maxY(CaveShapes.Spire var1) {
         return var1.maxY;
      }

      public int minZ(CaveShapes.Spire var1) {
         return var1.minZ;
      }

      public int maxZ(CaveShapes.Spire var1) {
         return var1.maxZ;
      }
   };
   private static final CaveShapes.BoundsExtractor<CaveShapes.VolcanicFang> VOLCANIC_BOUNDS = new CaveShapes.BoundsExtractor<CaveShapes.VolcanicFang>() {
      public int minX(CaveShapes.VolcanicFang var1) {
         return var1.minX;
      }

      public int maxX(CaveShapes.VolcanicFang var1) {
         return var1.maxX;
      }

      public int minY(CaveShapes.VolcanicFang var1) {
         return var1.minY;
      }

      public int maxY(CaveShapes.VolcanicFang var1) {
         return var1.maxY;
      }

      public int minZ(CaveShapes.VolcanicFang var1) {
         return var1.minZ;
      }

      public int maxZ(CaveShapes.VolcanicFang var1) {
         return var1.maxZ;
      }
   };

   private CaveShapes() {
   }

   static CaveShapes.Geometry roots(int var0, int var1, int var2, SplittableRandom var3) {
      int var4 = Math.min(164, var1 - var0 - 3);
      double var5 = var3.nextDouble(Math.PI * 2);
      int var7 = var3.nextInt(6, 9);
      ArrayList var8 = new ArrayList();
      var8.add(new CaveShapes.RootPath(0.0, 0.0, -3, Math.max(12, var4 / 3), var5, 5.0, 6.8, 1.4, 2.3));

      for (int var9 = 0; var9 < var7; var9++) {
         double var10 = var5 + (Math.PI * 2) * var9 / var7 + var3.nextDouble(-0.28, 0.28);
         int var12 = var9 == 0 ? var4 : (int)(var4 * var3.nextDouble(0.54, 0.96));
         double var13 = Math.min(42.0, var12 * var3.nextDouble(0.28, 0.7));
         if (var2 == 1) {
            var10 = var5 + var3.nextDouble(-1.5, 1.5);
         }

         CaveShapes.RootPath var15 = new CaveShapes.RootPath(0.0, 0.0, -2, var12, var10, var13, var3.nextDouble(3.0, 4.4), 0.78, var3.nextDouble(1.8, 4.7));
         var8.add(var15);
         int var16 = var9 < 4 ? 2 : 1;

         for (int var17 = 0; var17 < var16; var17++) {
            double var18 = var17 == 0 ? var3.nextDouble(0.24, 0.48) : var3.nextDouble(0.52, 0.7);
            int var20 = var15.start + (int)(var18 * var15.length);
            double var21 = (double)(var20 - var15.start) / var15.length;
            double var23 = var17 == 0 ? -1.0 : 1.0;
            int var25 = Math.min(var4 - var20, Math.max(6, (int)(var12 * var3.nextDouble(0.24, 0.58))));
            CaveShapes.RootPath var26 = new CaveShapes.RootPath(
               var15.xAt(var21),
               var15.zAt(var21),
               var20,
               var25,
               var10 + var23 * var3.nextDouble(0.65, 1.35),
               Math.min(20.0, var25 * var3.nextDouble(0.36, 0.76)),
               1.65,
               0.78,
               1.9
            );
            var8.add(var26);
            if (var25 > 15 && var9 < 4) {
               int var27 = var20 + var25 / 2;
               int var28 = Math.min(var4 - var27, var25 * 2 / 3);
               var8.add(
                  new CaveShapes.RootPath(var26.xAt(0.5), var26.zAt(0.5), var27, var28, var10 - var23 * 0.42, Math.min(8.0, var28 * 0.52), 0.88, 0.78, 0.9)
               );
            }
         }
      }

      return new CaveShapes.Roots(var1, var2, var8);
   }

   static CaveShapes.Geometry crystals(int var0, int var1, CaveShapes.Survey var2, boolean var3, SplittableRandom var4) {
      return crystals(var0, var1, var2, var3 ? 1 : 0, var4, false);
   }

   static CaveShapes.Geometry crystals(int var0, int var1, CaveShapes.Survey var2, int var3, SplittableRandom var4, boolean var5) {
      ArrayList var6 = new ArrayList();
      double var7 = var4.nextDouble(Math.PI * 2);
      if (!var5) {
         int var9 = Math.min(var1 - var0 - 5, var4.nextInt(60, 106));
         addCrystal(var6, var2, 0, 0, 1, var9, var4.nextDouble(4.6, 7.6), var7, 0.15, var3);

         for (int var10 = 0; var10 < 11; var10++) {
            double var11 = var7 + var10 * 2.39996 + var4.nextDouble(-0.26, 0.26);
            boolean var13 = var10 >= 6;
            double var14 = var13 ? var4.nextDouble(7.0, 16.0) : var4.nextDouble(4.5, 12.0);
            int var16 = var13 ? var4.nextInt(14, 29) : (int)(var9 * var4.nextDouble(0.45, 0.84));
            double var17 = var13 ? var4.nextDouble(1.8, 3.0) : var4.nextDouble(2.6, 4.8);
            double var19 = var13 ? var4.nextDouble(0.42, 0.72) : var4.nextDouble(0.24, 0.54);
            addCrystal(var6, var2, (int)Math.round(Math.cos(var11) * var14), (int)Math.round(Math.sin(var11) * var14), 1, var16, var17, var11, var19, var3);
         }

         if (var1 - var0 >= 50 && var4.nextDouble() < 0.62) {
            double var22 = var7 + 1.8;

            for (int var12 = 0; var12 < 4; var12++) {
               double var25 = var22 + 2.1 * var12;
               int var15 = var12 == 0 ? 12 : 17 + var12 * 2;
               int var28 = Math.min((var1 - var0) / 3, var12 == 0 ? var4.nextInt(30, 50) : var4.nextInt(18, 34));
               addCrystal(
                  var6,
                  var2,
                  (int)Math.round(Math.cos(var25) * var15),
                  (int)Math.round(Math.sin(var25) * var15),
                  -1,
                  var28,
                  var4.nextDouble(2.5, 4.4),
                  var25,
                  var4.nextDouble(0.12, 0.36),
                  var3
               );
            }
         }
      } else {
         int var21 = Math.min((var1 - var0) * 2 / 3, var4.nextInt(42, 76));
         addCrystal(var6, var2, 0, 0, -1, var21, var4.nextDouble(4.2, 6.5), var7, 0.14, var3);

         for (int var23 = 0; var23 < 6; var23++) {
            double var24 = var7 + var23 * 2.39996 + var4.nextDouble(-0.25, 0.25);
            double var26 = var4.nextDouble(5.0, 14.0);
            int var27 = (int)(var21 * var4.nextDouble(0.45, 0.85));
            addCrystal(
               var6,
               var2,
               (int)Math.round(Math.cos(var24) * var26),
               (int)Math.round(Math.sin(var24) * var26),
               -1,
               var27,
               var4.nextDouble(2.2, 4.2),
               var24,
               var4.nextDouble(0.22, 0.48),
               var3
            );
         }
      }

      return var6.isEmpty() ? null : new CaveShapes.Spires(var6, var4.nextLong());
   }

   private static void addCrystal(
      List<CaveShapes.Spire> var0, CaveShapes.Survey var1, int var2, int var3, int var4, int var5, double var6, double var8, double var10, int var12
   ) {
      int[] var13 = var1.span(var2, var3);
      if (var13 != null) {
         int var14 = var4 == 1 ? var13[0] : var13[1];
         int var15 = Math.min(var5, var13[1] - var13[0] - 3);
         double var16 = Math.cos(var8) * var10;
         double var18 = Math.sin(var8) * var10;
         addFittedSpire(var0, var1, new CaveShapes.Spire(var2, var3, var14, var4, var15, var6, var8, var16, var18, var12, true));
      }
   }

   static CaveShapes.Geometry dripstone(CaveShapes.Survey var0, SplittableRandom var1) {
      return dripstone(var0, var1, false);
   }

   static CaveShapes.Geometry dripstone(CaveShapes.Survey var0, SplittableRandom var1, boolean var2) {
      int[] var3 = var0.span(0, 0);
      if (var3 == null) {
         return null;
      } else {
         ArrayList var4 = new ArrayList();
         double var5 = var1.nextDouble(Math.PI * 2);

         for (int var7 = 0; var7 < 5; var7++) {
            double var8 = var5 + var7 * 2.4;
            double var10 = var7 == 0 ? 0.0 : var1.nextDouble(9.0, 27.0);
            int var12 = (int)Math.round(Math.cos(var8) * var10);
            int var13 = (int)Math.round(Math.sin(var8) * var10);
            int[] var14 = var7 == 0 ? var3 : var0.span(var12, var13);
            if (var14 != null) {
               int var15 = var14[1] - var14[0];
               int var16 = Math.min((int)(var15 * 0.55), var7 == 0 ? var1.nextInt(48, 83) : var1.nextInt(18, 43));
               int var17 = Math.min((int)(var15 * 0.38), var7 == 0 ? var1.nextInt(25, 56) : var1.nextInt(12, 34));
               if (var7 == 0 || var1.nextDouble() < 0.74) {
                  addFittedSpire(
                     var4,
                     var0,
                     new CaveShapes.Spire(
                        var12,
                        var13,
                        var14[1],
                        -1,
                        var16,
                        1.2 + var16 * var1.nextDouble(0.13, 0.2),
                        var8,
                        0.065 * Math.cos(var8),
                        0.065 * Math.sin(var8),
                        0,
                        false
                     )
                  );
               }

               if (!var2 && (var7 == 0 || var1.nextDouble() < 0.57)) {
                  addFittedSpire(
                     var4,
                     var0,
                     new CaveShapes.Spire(
                        var12,
                        var13,
                        var14[0],
                        1,
                        var17,
                        1.4 + var17 * var1.nextDouble(0.18, 0.26),
                        var8 + 0.75,
                        -0.055 * Math.cos(var8),
                        -0.055 * Math.sin(var8),
                        0,
                        false
                     )
                  );
               }
            }
         }

         return var4.isEmpty() ? null : new CaveShapes.Spires(var4, var1.nextLong());
      }
   }

   static CaveShapes.Geometry cavernSpeleothems(CaveShapes.Survey var0, SplittableRandom var1, boolean var2) {
      int[] var3 = var0.span(0, 0);
      if (var3 == null) {
         return null;
      } else {
         ArrayList<CaveShapes.KarstColumn> var4 = new ArrayList<>();
         ArrayList<CaveShapes.Spire> var5 = new ArrayList<>();
         double var6 = var1.nextDouble(Math.PI * 2);
         if (!var2) {
            int var8 = var1.nextInt(2, 4);

            for (int var9 = 0; var9 < 14 && var4.size() < var8; var9++) {
               double var10 = var6 + var9 * 2.39996 + var1.nextDouble(-0.22, 0.22);
               double var12 = var9 == 0 ? var1.nextDouble(0.0, 5.5) : var1.nextDouble(12.0, 34.0);
               int var14 = (int)Math.round(Math.cos(var10) * var12);
               int var15 = (int)Math.round(Math.sin(var10) * var12);
               boolean var16 = false;

               for (CaveShapes.KarstColumn var18 : var4) {
                  if (Math.hypot(var18.cx - var14, var18.cz - var15) < 12.0) {
                     var16 = true;
                     break;
                  }
               }

               if (!var16) {
                  int[] var40 = var14 == 0 && var15 == 0 ? var3 : var0.span(var14, var15);
                  if (var40 != null) {
                     int var43 = var40[1] - var40[0];
                     if (var43 >= 18
                        && var43 <= 140
                        && groundedAnchor(var0, var14, var15, var40[0], 1)
                        && groundedAnchor(var0, var14, var15, var40[1], -1)
                        && hasClearance(var0, var14, (var40[0] + var40[1]) / 2, var15, 0)) {
                        double var19 = MathCompat.clamp(var43 / 52.0, 0.62, 1.32);
                        double var21 = var1.nextDouble(1.35, 2.25) * var19;
                        double var23 = var21 + var1.nextDouble(1.5, 2.7) * var19;
                        double var25 = var21 + var1.nextDouble(1.7, 2.9) * var19;
                        double var27 = var1.nextDouble(0.42, 0.58);
                        double var29 = var1.nextDouble(0.0, 1.4);
                        double var31 = var1.nextDouble(Math.PI * 2);
                        var4.add(
                           new CaveShapes.KarstColumn(
                              var14, var15, var40[0], var40[1], var23, var21, var25, var27, var10, Math.cos(var31) * var29, Math.sin(var31) * var29
                           )
                        );
                     }
                  }
               }
            }
         }

         byte var33 = 13;

         for (int var34 = 0; var34 < var33; var34++) {
            double var35 = var6 + 0.9 + var34 * 2.39996 + var1.nextDouble(-0.24, 0.24);
            double var36 = var34 == 0 && var4.isEmpty() ? 0.0 : var1.nextDouble(5.5, 40.0);
            int var37 = (int)Math.round(Math.cos(var35) * var36);
            int var38 = (int)Math.round(Math.sin(var35) * var36);
            boolean var39 = false;

            for (CaveShapes.KarstColumn var44 : var4) {
               if (Math.hypot(var44.cx - var37, var44.cz - var38) < Math.max(var44.rBase, var44.rTop) + 2.8) {
                  var39 = true;
                  break;
               }
            }

            if (!var39) {
               int[] var42 = var37 == 0 && var38 == 0 ? var3 : var0.span(var37, var38);
               if (var42 != null) {
                  int var45 = var42[1] - var42[0];
                  if (var45 >= 14) {
                     boolean var46 = var34 < 4;
                     int var20 = 0;
                     if (var46 || var1.nextDouble() < 0.78) {
                        int var47 = var46 ? var1.nextInt(32, 82) : var1.nextInt(15, 48);
                        var20 = Math.min((int)(var45 * (var46 ? 0.66 : 0.52)), var47);
                        if (var20 >= 7) {
                           double var22 = 1.05 + var20 * var1.nextDouble(0.085, 0.135);
                           addFittedSpire(
                              var5,
                              var0,
                              new CaveShapes.Spire(var37, var38, var42[1], -1, var20, var22, var35, 0.028 * Math.cos(var35), 0.028 * Math.sin(var35), 0, false)
                           );
                        }
                     }

                     if (!var2 && (var46 || var1.nextDouble() < 0.62)) {
                        int var48 = var46 ? var1.nextInt(24, 62) : var1.nextInt(12, 36);
                        int var49 = var20 > 0 ? Math.max(8, var45 - var20 - 4) : (int)(var45 * 0.52);
                        int var50 = Math.min(Math.min((int)(var45 * 0.52), var49), var48);
                        if (var50 >= 7) {
                           double var24 = 1.2 + var50 * var1.nextDouble(0.1, 0.155);
                           addFittedSpire(
                              var5,
                              var0,
                              new CaveShapes.Spire(
                                 var37, var38, var42[0], 1, var50, var24, var35 + 0.85, -0.024 * Math.cos(var35), -0.024 * Math.sin(var35), 0, false
                              )
                           );
                        }
                     }
                  }
               }
            }
         }

         return var4.isEmpty() && var5.isEmpty() ? null : new CaveShapes.SpeleothemHall(var4, var5, var1.nextLong());
      }
   }

   static CaveShapes.Geometry basaltColumns(int var0, int var1, CaveShapes.Survey var2, SplittableRandom var3, boolean var4) {
      return basaltColumns(var0, var1, var2, var3, var4, false);
   }

   static CaveShapes.Geometry basaltColumns(int var0, int var1, CaveShapes.Survey var2, SplittableRandom var3, boolean var4, boolean var5) {
      ArrayList var6 = new ArrayList();
      double var7 = var5 ? 2.65 : 2.4;
      int var9 = var5 ? 4 : 3;
      boolean var10 = var4 || var1 - var0 >= (var5 ? 46 : 56) && var3.nextDouble() < (var5 ? 0.78 : 0.68);

      for (int var11 = -var9; var11 <= var9; var11++) {
         for (int var12 = -var9; var12 <= var9; var12++) {
            int var13 = -var11 - var12;
            int var14 = Math.max(Math.abs(var11), Math.max(Math.abs(var12), Math.abs(var13)));
            if (var14 <= var9) {
               int var15 = (int)Math.round(var7 * Math.sqrt(3.0) * (var11 + var12 * 0.5));
               int var16 = (int)Math.round(var7 * 1.5 * var12);
               double var17 = Math.hypot(var15, var16);
               if (var14 >= 2) {
                  double var19 = var14 == 2 ? (var5 ? 0.24 : 0.34) : (var14 == 3 ? (var5 ? 0.45 : 0.62) : 0.68);
                  if (var3.nextDouble() < var19) {
                     continue;
                  }
               }

               int[] var26 = var2.span(var15, var16);
               if (var26 != null && var26[1] - var26[0] >= 16) {
                  int var20 = var26[1] - var26[0];
                  double var21 = var14 == 0 ? (var5 ? 2.75 : 2.45) : (var14 == 1 ? var3.nextDouble(2.2, 2.55) : var3.nextDouble(1.9, 2.35));
                  if (!var4 && groundedAnchor(var2, var15, var16, var26[0], 1)) {
                     int var23;
                     if (var5) {
                        var23 = var17 <= 6.0 ? var3.nextInt(34, 68) : (var17 <= 13.0 ? var3.nextInt(20, 44) : var3.nextInt(9, 26));
                     } else {
                        var23 = var17 <= 5.0 ? var3.nextInt(28, 54) : (var17 <= 11.0 ? var3.nextInt(16, 34) : var3.nextInt(6, 20));
                     }

                     int var24 = Math.min(var20 - 8, var23);
                     if (var24 >= 5) {
                        int var25 = var24 >= 14 && var3.nextDouble() < 0.22 ? var24 - var3.nextInt(3, 7) : -1;
                        var6.add(new CaveShapes.BasaltPrism(var15, var16, var26[0], 1, var24, var21, var3.nextInt(3), var25));
                     }
                  }

                  if (var10 && (var14 <= 2 || var3.nextDouble() < 0.48) && groundedAnchor(var2, var15, var16, var26[1], -1)) {
                     int var27;
                     if (var5) {
                        var27 = var17 <= 7.0 ? var3.nextInt(26, 46) : var3.nextInt(12, 30);
                     } else {
                        var27 = var17 <= 6.0 ? var3.nextInt(22, 38) : var3.nextInt(10, 26);
                     }

                     int var28 = Math.min((int)(var20 * 0.45), var27);
                     if (var28 >= 6) {
                        int var29 = var28 >= 14 && var3.nextDouble() < 0.2 ? var28 - var3.nextInt(3, 7) : -1;
                        var6.add(new CaveShapes.BasaltPrism(var15, var16, var26[1], -1, var28, var21, var3.nextInt(3), var29));
                     }
                  }
               }
            }
         }
      }

      return var6.isEmpty() ? null : new CaveShapes.BasaltCluster(var6);
   }

   static CaveShapes.Geometry desertArches(int var0, int var1, CaveShapes.Survey var2, SplittableRandom var3) {
      double var4 = var3.nextDouble(Math.PI * 2);
      double var6 = Math.cos(var4);
      double var8 = Math.sin(var4);
      List var10 = List.of();
      int var11 = Integer.MAX_VALUE;
      int var12 = Integer.MIN_VALUE;
      int var13 = 0;
      double var14 = var3.nextDouble(13.0, 20.0);
      int var16 = Math.min(var1 - var0 - 7, var3.nextInt(22, 42));

      for (int var17 = 0; var17 < 3 && var16 >= 14; var17++) {
         double var18 = var14 * (1.0 - 0.14 * var17);
         int var20 = (int)Math.round(-var18 * var6);
         int var21 = (int)Math.round(-var18 * var8);
         int var22 = (int)Math.round(var18 * var6);
         int var23 = (int)Math.round(var18 * var8);
         int[] var24 = var2.span(var20, var21);
         int[] var25 = var2.span(var22, var23);
         int[] var26 = var2.span(0, 0);
         if (var24 != null
            && var25 != null
            && var26 != null
            && Math.abs(var24[0] - var25[0]) <= 14
            && groundedAnchor(var2, var20, var21, var24[0], 1)
            && groundedAnchor(var2, var22, var23, var25[0], 1)) {
            int var27 = var24[0];
            int var28 = var25[0];
            int var29 = Math.min(var16, var26[1] - Math.max(var27, var28) - 4);
            if (var29 >= 13) {
               byte var30 = 64;
               ArrayList var31 = new ArrayList(var30 + 12);
               double var32 = var3.nextDouble(-3.8, 3.8);

               for (int var34 = 0; var34 <= var30; var34++) {
                  double var35 = -1.0 + 2.0 * var34 / var30;
                  double var37 = 0.5 * (var35 + 1.0);
                  double var39 = var32 * (1.0 - var35 * var35);
                  double var41 = TerrainNoise.lerp(var20, var22, var37) - var8 * var39;
                  double var43 = TerrainNoise.lerp(var21, var23, var37) + var6 * var39;
                  double var45 = TerrainNoise.lerp(var27, var28, var37) + var29 * (1.0 - var35 * var35) + 1.4 * Math.sin(var35 * Math.PI);
                  double var47 = TerrainNoise.lerp(2.7, 5.2, Math.pow(Math.abs(var35), 1.35));
                  double var49 = var47 * 1.28;
                  boolean var51 = Math.abs(var35) >= 0.56 && Math.abs(var35) <= 0.72;
                  var31.add(new CaveShapes.ArchNode(var41, var45, var43, var47, var49, var51));
                  var11 = Math.min(var11, (int)Math.floor(var45 - var49));
                  var12 = Math.max(var12, (int)Math.ceil(var45 + var49));
                  var13 = Math.max(var13, (int)Math.ceil(Math.max(Math.abs(var41), Math.abs(var43)) + var47 + 1.0));
               }

               for (int var63 = 0; var63 < 2; var63++) {
                  double var64 = var63 == 0 ? var20 : var22;
                  double var65 = var63 == 0 ? var21 : var23;
                  int var66 = var63 == 0 ? var27 : var28;

                  for (int var40 = 1; var40 <= 5; var40++) {
                     var31.add(new CaveShapes.ArchNode(var64, var66 - var40, var65, 5.4 - var40 * 0.2, 1.5, false));
                  }

                  var11 = Math.min(var11, var66 - 5);
               }

               var10 = List.copyOf(var31);
               break;
            }
         }
      }

      ArrayList<CaveShapes.Hoodoo> var52 = new ArrayList<>();
      int var53 = var10.isEmpty() ? var3.nextInt(4, 7) : var3.nextInt(2, 5);

      for (int var19 = 0; var19 < 12 && var52.size() < var53; var19++) {
         double var54 = var4 + (Math.PI / 2) + var19 * 2.39996 + var3.nextDouble(-0.25, 0.25);
         double var55 = var10.isEmpty() ? var3.nextDouble(0.0, 20.0) : var3.nextDouble(12.0, 26.0);
         int var56 = (int)Math.round(Math.cos(var54) * var55);
         int var57 = (int)Math.round(Math.sin(var54) * var55);
         boolean var58 = true;

         for (CaveShapes.Hoodoo var61 : var52) {
            if (Math.hypot(var61.cx - var56, var61.cz - var57) < 9.5) {
               var58 = false;
               break;
            }
         }

         if (var58) {
            int[] var60 = var2.span(var56, var57);
            if (var60 != null && var60[1] - var60[0] >= 18 && groundedAnchor(var2, var56, var57, var60[0], 1)) {
               int var62 = Math.min(var60[1] - var60[0] - 5, var19 == 0 && var10.isEmpty() ? var3.nextInt(24, 38) : var3.nextInt(14, 30));
               if (var62 >= 12) {
                  var52.add(
                     new CaveShapes.Hoodoo(
                        var56, var57, var60[0], var62, var3.nextDouble(3.6, 5.2), var3.nextDouble(1.8, 2.5), var3.nextDouble(4.0, 6.2), var54
                     )
                  );
               }
            }
         }
      }

      return var10.isEmpty() && var52.isEmpty() ? null : new CaveShapes.DesertMonument(var10, var11, var12, var13, var52);
   }

   static CaveShapes.Geometry volcanicSpires(int var0, int var1, CaveShapes.Survey var2, SplittableRandom var3, boolean var4) {
      ArrayList var5 = new ArrayList();
      double var6 = var3.nextDouble(Math.PI * 2);
      if (!var4) {
         int var8 = Math.min(var1 - var0 - 5, var3.nextInt(38, 72));
         addVolcanicFang(var5, var2, 0, 0, 1, var8, var3.nextDouble(4.4, 6.8), var6, var3.nextDouble(0.14, 0.26));
         int var9 = var3.nextInt(5, 8);

         for (int var10 = 0; var10 < var9; var10++) {
            double var11 = var6 + var10 * 2.39996 + var3.nextDouble(-0.28, 0.28);
            double var13 = var3.nextDouble(4.5, 13.5);
            int var15 = (int)(var8 * var3.nextDouble(0.4, 0.84));
            addVolcanicFang(
               var5,
               var2,
               (int)Math.round(Math.cos(var11) * var13),
               (int)Math.round(Math.sin(var11) * var13),
               1,
               var15,
               var3.nextDouble(2.4, 4.4),
               var11,
               var3.nextDouble(0.22, 0.46)
            );
         }

         if (var1 - var0 >= 48 && var3.nextDouble() < 0.65) {
            for (int var18 = 0; var18 < 3; var18++) {
               double var20 = var6 + 1.5 + var18 * 2.1;
               int var21 = 10 + var18 * 4;
               int var14 = Math.min((var1 - var0) / 3, var3.nextInt(20, 42));
               addVolcanicFang(
                  var5,
                  var2,
                  (int)Math.round(Math.cos(var20) * var21),
                  (int)Math.round(Math.sin(var20) * var21),
                  -1,
                  var14,
                  var3.nextDouble(2.4, 4.2),
                  var20,
                  var3.nextDouble(0.12, 0.3)
               );
            }
         }
      } else {
         int var16 = Math.min((var1 - var0) * 2 / 3, var3.nextInt(28, 56));
         addVolcanicFang(var5, var2, 0, 0, -1, var16, var3.nextDouble(3.8, 5.8), var6, var3.nextDouble(0.12, 0.22));

         for (int var17 = 0; var17 < 4; var17++) {
            double var19 = var6 + var17 * 2.39996 + var3.nextDouble(-0.25, 0.25);
            double var12 = var3.nextDouble(5.0, 12.0);
            int var22 = (int)(var16 * var3.nextDouble(0.45, 0.82));
            addVolcanicFang(
               var5,
               var2,
               (int)Math.round(Math.cos(var19) * var12),
               (int)Math.round(Math.sin(var19) * var12),
               -1,
               var22,
               var3.nextDouble(2.2, 3.8),
               var19,
               var3.nextDouble(0.16, 0.36)
            );
         }
      }

      return var5.isEmpty() ? null : new CaveShapes.VolcanicCluster(var5);
   }

   private static void addVolcanicFang(
      List<CaveShapes.VolcanicFang> var0, CaveShapes.Survey var1, int var2, int var3, int var4, int var5, double var6, double var8, double var10
   ) {
      int[] var12 = var1.span(var2, var3);
      if (var12 != null) {
         int var13 = var4 == 1 ? var12[0] : var12[1];
         int var14 = Math.min(var5, var12[1] - var12[0] - 3);
         double var15 = Math.cos(var8) * var10;
         double var17 = Math.sin(var8) * var10;

         for (int var19 = 0; var19 < 4; var19++) {
            int var20 = (int)Math.round(var14 * (1.0 - 0.14 * var19));
            double var21 = var6 * (1.0 - 0.12 * var19);
            if (var20 < 7) {
               return;
            }

            CaveShapes.VolcanicFang var23 = new CaveShapes.VolcanicFang(var2, var3, var13, var4, var20, var21, var8, var15, var17);
            if (fitsVolcanic(var23, var1)) {
               var0.add(var23);
               return;
            }
         }
      }
   }

   private static boolean fitsVolcanic(CaveShapes.VolcanicFang var0, CaveShapes.Survey var1) {
      for (int var2 = 1; var2 <= 5; var2++) {
         int var3 = Math.max(2, (int)Math.round(var2 / 5.0 * var0.height));
         int var4 = var0.base + var0.direction * var3;
         double var5 = var0.x + var0.dx * var3;
         double var7 = var0.z + var0.dz * var3;
         if (!hasClearance(var1, var5, var4, var7, 0)) {
            return false;
         }

         double var9 = var0.widthAt(var3) * 0.78;
         if (var9 >= 1.3) {
            int var11 = var2 == 1 ? 4 : 0;
            if (!hasClearance(var1, var5 + var9, var4, var7, var11)
               || !hasClearance(var1, var5 - var9, var4, var7, var11)
               || !hasClearance(var1, var5, var4, var7 + var9, var11)
               || !hasClearance(var1, var5, var4, var7 - var9, var11)) {
               return false;
            }
         }
      }

      return true;
   }

   private static boolean groundedAnchor(CaveShapes.Survey var0, int var1, int var2, int var3, int var4) {
      int[][] var5 = new int[][]{{2, 0}, {-2, 0}, {0, 2}, {0, -2}};

      for (int[] var9 : var5) {
         int[] var10 = var0.span(var1 + var9[0], var2 + var9[1]);
         if (var10 == null) {
            return false;
         }

         int var11 = var4 == 1 ? var10[0] : var10[1];
         if (var4 * (var3 - var11) > 5) {
            return false;
         }
      }

      return true;
   }

   private static void addFittedSpire(List<CaveShapes.Spire> var0, CaveShapes.Survey var1, CaveShapes.Spire var2) {
      for (int var3 = 0; var3 < 5; var3++) {
         int var4 = (int)Math.round(var2.height * (1.0 - 0.145 * Math.max(0, var3 - (var2.crystal ? 0 : 1))));
         double var5 = var2.radius * (1.0 - 0.125 * var3);
         if (var4 < 6) {
            return;
         }

         CaveShapes.Spire var7 = new CaveShapes.Spire(
            var2.x, var2.z, var2.base, var2.direction, var4, var5, var2.angle, var2.dx, var2.dz, var2.variant, var2.crystal
         );
         if (var7.crystal ? fitsCrystal(var7, var1) : fitsRock(var7, var1)) {
            var0.add(var7.crystal ? var7.withRidges() : var7);
            return;
         }
      }
   }

   private static boolean fitsCrystal(CaveShapes.Spire var0, CaveShapes.Survey var1) {
      for (int var2 = 1; var2 <= 6; var2++) {
         double var3 = var2 / 6.0;
         int var5 = Math.max(2, (int)Math.round(var3 * var0.height));
         int var6 = var0.base + var0.direction * var5;
         double var7 = var0.x + var0.dx * var5;
         double var9 = var0.z + var0.dz * var5;
         if (!hasClearance(var1, var7, var6, var9, 0)) {
            return false;
         }

         double var11 = var0.crystalWidth(var5) * 0.79;
         if (var11 >= 1.3) {
            int var13 = var2 == 1 ? 5 : 0;
            if (!hasClearance(var1, var7 + var11, var6, var9, var13)
               || !hasClearance(var1, var7 - var11, var6, var9, var13)
               || !hasClearance(var1, var7, var6, var9 + var11, var13)
               || !hasClearance(var1, var7, var6, var9 - var11, var13)) {
               return false;
            }
         }
      }

      return true;
   }

   private static boolean fitsRock(CaveShapes.Spire var0, CaveShapes.Survey var1) {
      double[] var2 = new double[]{0.58, 0.88};

      for (int var3 = 0; var3 < 8; var3++) {
         double var4 = Math.PI * var3 / 4.0;
         double var6 = var0.angle + var4;
         double var8 = Math.cos(var6);
         double var10 = Math.sin(var6);
         double var12 = var0.rockWidth(0) / rockRadius(Math.cos(var4), Math.sin(var4));

         for (double var17 : var2) {
            double var19 = var12 * var17;
            int[] var21 = var1.span((int)Math.round(var0.x + var8 * var19), (int)Math.round(var0.z + var10 * var19));
            if (var21 == null) {
               return false;
            }

            int var22 = var0.direction == 1 ? var21[0] : var21[1];
            int var23 = var0.direction * (var0.base - var22);
            if (var23 > (var17 < 0.6 ? 4 : 7)) {
               return false;
            }
         }
      }

      int var24 = Math.max(4, (var0.height + 4) / 5);

      for (int var25 = 1; var25 <= var24; var25++) {
         int var5 = Math.max(1, (int)Math.round((double)var25 * var0.height / var24));
         double var26 = var0.x + var0.dx * var5;
         double var27 = var0.z + var0.dz * var5;
         int var28 = var0.base + var0.direction * var5;
         if (!hasClearance(var1, var26, var28, var27, 0)) {
            return false;
         }

         double var11 = var0.rockWidth(var5);
         if (var11 > 1.1) {
            for (int var13 = 0; var13 < 8; var13++) {
               double var29 = Math.PI * var13 / 4.0;
               double var30 = var0.angle + var29;
               double var18 = var11 * 0.94 / rockRadius(Math.cos(var29), Math.sin(var29));
               int var20 = var25 == 1 ? 3 : 0;
               if (!hasClearance(var1, var26 + var18 * Math.cos(var30), var28, var27 + var18 * Math.sin(var30), var20)) {
                  return false;
               }
            }
         }
      }

      return true;
   }

   private static boolean hasClearance(CaveShapes.Survey var0, double var1, int var3, double var4, int var6) {
      int[] var7 = var0.span((int)Math.round(var1), (int)Math.round(var4));
      return var7 != null && var3 >= var7[0] - var6 && var3 <= var7[1] + var6;
   }

   private static double rockRadius(double var0, double var2) {
      double var4 = Math.abs(var0);
      double var6 = Math.abs(var2);
      return 0.75 * Math.max(var4, var6) + 0.48 * Math.min(var4, var6);
   }

   private static final class ArchNode {
      final double x;
      final double y;
      final double z;
      final double r;
      final double ry;
      final boolean springLight;
      final int minX;
      final int maxX;
      final int minY;
      final int maxY;
      final int minZ;
      final int maxZ;

      ArchNode(double var1, double var3, double var5, double var7, double var9, boolean var11) {
         this.x = var1;
         this.y = var3;
         this.z = var5;
         this.r = var7;
         this.ry = var9;
         this.springLight = var11;
         this.minX = (int)Math.floor(var1 - var7) - 1;
         this.maxX = (int)Math.ceil(var1 + var7) + 1;
         this.minY = (int)Math.floor(var3 - var9) - 1;
         this.maxY = (int)Math.ceil(var3 + var9) + 1;
         this.minZ = (int)Math.floor(var5 - var7) - 1;
         this.maxZ = (int)Math.ceil(var5 + var7) + 1;
      }
   }

   private static final class BasaltCluster implements CaveShapes.Geometry {
      private final CaveShapes.SpatialGrid<CaveShapes.BasaltPrism> grid;
      private final int low;
      private final int high;
      private final int radius;

      BasaltCluster(List<CaveShapes.BasaltPrism> var1) {
         this.grid = CaveShapes.SpatialGrid.build(var1, CaveShapes.BASALT_BOUNDS, CaveShapes.BasaltPrism[]::new, CaveShapes.BasaltPrism[][]::new);
         int var2 = Integer.MAX_VALUE;
         int var3 = Integer.MIN_VALUE;
         int var4 = 0;

         for (CaveShapes.BasaltPrism var6 : var1) {
            int var7 = var6.base + var6.direction * var6.height;
            int var8 = var6.base - var6.direction * 4;
            var2 = Math.min(var2, Math.min(var7, var8));
            var3 = Math.max(var3, Math.max(var7, var8));
            var4 = Math.max(var4, (int)Math.ceil(Math.max(Math.abs(var6.cx), Math.abs(var6.cz)) + var6.radius + 1.0));
         }

         this.low = var2;
         this.high = var3;
         this.radius = var4;
      }

      @Override
      public int low() {
         return this.low;
      }

      @Override
      public int high() {
         return this.high;
      }

      @Override
      public int radius() {
         return this.radius;
      }

      @Override
      public KarstFormations.Part partAt(int var1, int var2, int var3) {
         CaveShapes.BasaltPrism[] var4 = this.grid != null ? this.grid.cell(var1, var2, var3) : null;
         if (var4 == null) {
            return null;
         } else {
            for (CaveShapes.BasaltPrism var8 : var4) {
               KarstFormations.Part var9 = var8.partAt(var1, var2, var3);
               if (var9 != null) {
                  return var9;
               }
            }

            return null;
         }
      }
   }

   private static final class BasaltPrism {
      private static final int SOCKET = 4;
      final int cx;
      final int cz;
      final int base;
      final int direction;
      final int height;
      final double radius;
      final int shade;
      final int lightStep;
      final int minX;
      final int maxX;
      final int minY;
      final int maxY;
      final int minZ;
      final int maxZ;

      BasaltPrism(int var1, int var2, int var3, int var4, int var5, double var6, int var8, int var9) {
         this.cx = var1;
         this.cz = var2;
         this.base = var3;
         this.direction = var4;
         this.height = var5;
         this.radius = var6;
         this.shade = var8;
         this.lightStep = var9;
         this.minX = var1 - 4;
         this.maxX = var1 + 4;
         this.minZ = var2 - 4;
         this.maxZ = var2 + 4;
         if (var4 != 0) {
            int var10 = var3 + var4 * -4;
            int var11 = var3 + var4 * var5;
            this.minY = Math.min(var10, var11);
            this.maxY = Math.max(var10, var11);
         } else {
            this.minY = Integer.MIN_VALUE;
            this.maxY = Integer.MAX_VALUE;
         }
      }

      KarstFormations.Part partAt(int var1, int var2, int var3) {
         if (var1 >= this.minX && var1 <= this.maxX && var2 >= this.minY && var2 <= this.maxY && var3 >= this.minZ && var3 <= this.maxZ) {
            int var4 = this.direction * (var2 - this.base);
            if (var4 >= -4 && var4 <= this.height) {
               int var5 = var1 - this.cx;
               int var6 = var3 - this.cz;
               if (Math.abs(var5) <= 4 && Math.abs(var6) <= 4) {
                  double var7 = CaveShapes.Spire.crystalFacet(var5, var6);
                  if (var7 > this.radius) {
                     return null;
                  } else if (var4 < 0) {
                     return KarstFormations.Part.BASALT_COL_DARK;
                  } else if (this.lightStep >= 0 && var4 == this.lightStep && var7 > this.radius * 0.65 && var5 + var6 > 0) {
                     return KarstFormations.Part.BASALT_COL_LIGHT;
                  } else if (var4 < this.height - 1 && var7 <= this.radius * 0.72) {
                     return var4 < 4 ? KarstFormations.Part.BASALT_COL_DARK : KarstFormations.Part.BASALT_COL;
                  } else {
                     return this.shade == 0 ? KarstFormations.Part.BASALT_COL_POLISHED : KarstFormations.Part.BASALT_COL;
                  }
               } else {
                  return null;
               }
            } else {
               return null;
            }
         } else {
            return null;
         }
      }
   }

   interface BoundsExtractor<T> {
      int minX(T var1);

      int maxX(T var1);

      int minY(T var1);

      int maxY(T var1);

      int minZ(T var1);

      int maxZ(T var1);
   }

   private static final class DesertMonument implements CaveShapes.Geometry {
      private final CaveShapes.SpatialGrid<CaveShapes.ArchNode> nodeGrid;
      private final CaveShapes.SpatialGrid<CaveShapes.Hoodoo> hoodooGrid;
      private final int low;
      private final int high;
      private final int radius;

      DesertMonument(List<CaveShapes.ArchNode> var1, int var2, int var3, int var4, List<CaveShapes.Hoodoo> var5) {
         this.nodeGrid = CaveShapes.SpatialGrid.build(var1, CaveShapes.ARCH_BOUNDS, CaveShapes.ArchNode[]::new, CaveShapes.ArchNode[][]::new);
         this.hoodooGrid = CaveShapes.SpatialGrid.build(var5, CaveShapes.HOODOO_BOUNDS, CaveShapes.Hoodoo[]::new, CaveShapes.Hoodoo[][]::new);
         int var6 = var1.isEmpty() ? Integer.MAX_VALUE : var2;
         int var7 = var1.isEmpty() ? Integer.MIN_VALUE : var3;
         int var8 = Math.min(86, var4);

         for (CaveShapes.Hoodoo var10 : var5) {
            var6 = Math.min(var6, var10.baseY - 5);
            var7 = Math.max(var7, var10.baseY + var10.height);
            var8 = Math.max(var8, (int)Math.ceil(Math.max(Math.abs(var10.cx), Math.abs(var10.cz)) + var10.capR + 2.0));
         }

         this.low = var6;
         this.high = var7;
         this.radius = Math.min(86, var8);
      }

      @Override
      public int low() {
         return this.low;
      }

      @Override
      public int high() {
         return this.high;
      }

      @Override
      public int radius() {
         return this.radius;
      }

      @Override
      public KarstFormations.Part partAt(int var1, int var2, int var3) {
         CaveShapes.ArchNode[] var4 = this.nodeGrid != null ? this.nodeGrid.cell(var1, var2, var3) : null;
         if (var4 != null) {
            for (CaveShapes.ArchNode var8 : var4) {
               if (var1 >= var8.minX && var1 <= var8.maxX && var2 >= var8.minY && var2 <= var8.maxY && var3 >= var8.minZ && var3 <= var8.maxZ) {
                  double var9 = (var2 - var8.y) / var8.ry;
                  if (!(Math.abs(var9) > 1.0)) {
                     double var11 = (var1 - var8.x) / var8.r;
                     double var13 = (var3 - var8.z) / var8.r;
                     double var15 = var11 * var11 + var9 * var9 + var13 * var13;
                     if (var15 <= 1.0) {
                        if (var8.springLight && var9 < -0.55 && var15 > 0.7 && Math.floorMod(var1 + var3, 5) == 0) {
                           return KarstFormations.Part.DESERT_LIGHT;
                        }

                        return CaveShapes.Hoodoo.strataPart(var1, var2, var3);
                     }
                  }
               }
            }
         }

         CaveShapes.Hoodoo[] var17 = this.hoodooGrid != null ? this.hoodooGrid.cell(var1, var2, var3) : null;
         if (var17 != null) {
            for (CaveShapes.Hoodoo var21 : var17) {
               KarstFormations.Part var10 = var21.partAt(var1, var2, var3);
               if (var10 != null) {
                  return var10;
               }
            }
         }

         return null;
      }
   }

   interface Geometry {
      int low();

      int high();

      int radius();

      KarstFormations.Part partAt(int var1, int var2, int var3);
   }

   private static final class Hoodoo {
      final int cx;
      final int cz;
      final int baseY;
      final int height;
      final double baseR;
      final double waistR;
      final double capR;
      final double angle;
      final int capStep;
      final int minX;
      final int maxX;
      final int minY;
      final int maxY;
      final int minZ;
      final int maxZ;

      Hoodoo(int var1, int var2, int var3, int var4, double var5, double var7, double var9, double var11) {
         this.cx = var1;
         this.cz = var2;
         this.baseY = var3;
         this.height = var4;
         this.baseR = var5;
         this.waistR = var7;
         this.capR = var9;
         this.angle = var11;
         this.capStep = (int)Math.ceil(0.68 * var4);
         int var13 = (int)Math.ceil(var9 + 2.0) + 1;
         this.minX = var1 - var13;
         this.maxX = var1 + var13;
         this.minY = var3 - 5;
         this.maxY = var3 + var4;
         this.minZ = var2 - var13;
         this.maxZ = var2 + var13;
      }

      KarstFormations.Part partAt(int var1, int var2, int var3) {
         if (var1 >= this.minX && var1 <= this.maxX && var2 >= this.minY && var2 <= this.maxY && var3 >= this.minZ && var3 <= this.maxZ) {
            int var4 = var2 - this.baseY;
            if (var4 >= -5 && var4 <= this.height) {
               double var5 = var1 - this.cx;
               double var7 = var3 - this.cz;
               if (!(Math.abs(var5) > this.capR + 2.0) && !(Math.abs(var7) > this.capR + 2.0)) {
                  double var9 = Math.max(0.0, (double)var4 / this.height);
                  double var11;
                  if (var4 < 0) {
                     var11 = this.baseR * 0.95;
                  } else if (var9 < 0.25) {
                     var11 = TerrainNoise.lerp(this.baseR, this.waistR, var9 / 0.25);
                  } else if (var9 < 0.68) {
                     var11 = this.waistR * (0.92 + 0.14 * Math.sin(var4 * 0.85 + this.angle));
                  } else if (var9 < 0.9) {
                     var11 = TerrainNoise.lerp(this.waistR, this.capR, TerrainNoise.smooth(0.68, 0.8, var9));
                  } else {
                     var11 = this.capR * (1.0 - 0.55 * (var9 - 0.9) / 0.1);
                  }

                  double var13 = Math.atan2(var7, var5);
                  double var15 = Math.hypot(var5, var7) * (1.0 + 0.12 * Math.sin(3.0 * var13 + this.angle + var4 * 0.14));
                  if (var15 > var11) {
                     return null;
                  } else {
                     return var4 == this.capStep - 1 && var15 >= var11 * 0.72 && Math.floorMod(var1 + var3, 4) == 0
                        ? KarstFormations.Part.DESERT_LIGHT
                        : strataPart(var1, var2, var3);
                  }
               } else {
                  return null;
               }
            } else {
               return null;
            }
         } else {
            return null;
         }
      }

      static KarstFormations.Part strataPart(int var0, int var1, int var2) {
         int var3 = Math.floorMod(var1 + (int)Math.round(Math.sin(var0 * 0.15 + var2 * 0.12) * 2.0), 9);
         if (var3 <= 2 || var3 == 6 || var3 == 7) {
            return KarstFormations.Part.DESERT_SANDSTONE;
         } else if (var3 <= 4) {
            return KarstFormations.Part.DESERT_RED_SANDSTONE;
         } else {
            return var3 == 5 ? KarstFormations.Part.DESERT_TERRACOTTA : KarstFormations.Part.DESERT_TRIM;
         }
      }
   }

   private static final class KarstColumn {
      private static final int SOCKET = 6;
      final int cx;
      final int cz;
      final int floorY;
      final int ceilY;
      final int span;
      final double rBase;
      final double rWaist;
      final double rTop;
      final double waistT;
      final double angle;
      final double leanX;
      final double leanZ;
      final double bound;
      final double maxRadiusSq;
      final int minX;
      final int maxX;
      final int minY;
      final int maxY;
      final int minZ;
      final int maxZ;

      KarstColumn(int var1, int var2, int var3, int var4, double var5, double var7, double var9, double var11, double var13, double var15, double var17) {
         this.cx = var1;
         this.cz = var2;
         this.floorY = var3;
         this.ceilY = var4;
         this.span = Math.max(1, var4 - var3);
         this.rBase = var5;
         this.rWaist = var7;
         this.rTop = var9;
         this.waistT = var11;
         this.angle = var13;
         this.leanX = var15;
         this.leanZ = var17;
         double var19 = Math.max(var5, var9) * 1.28;
         this.bound = var19;
         double var21 = var11 >= 0.05 && var11 <= 0.95 ? Math.max(var5, Math.max(var7, var9)) * 1.25 : var19 * 1.25;
         this.maxRadiusSq = var21 * var21;
         this.minY = var3 - 6;
         this.maxY = var4 + 6;
         this.minX = (int)Math.floor(var1 + Math.min(0.0, var15) - var19) - 1;
         this.maxX = (int)Math.ceil(var1 + Math.max(0.0, var15) + var19) + 1;
         this.minZ = (int)Math.floor(var2 + Math.min(0.0, var17) - var19) - 1;
         this.maxZ = (int)Math.ceil(var2 + Math.max(0.0, var17) + var19) + 1;
      }

      KarstFormations.Part partAt(int var1, int var2, int var3) {
         if (var1 < this.minX || var1 > this.maxX || var2 < this.minY || var2 > this.maxY || var3 < this.minZ || var3 > this.maxZ) {
            return null;
         } else if (var2 >= this.floorY - 6 && var2 <= this.ceilY + 6) {
            double var4 = MathCompat.clamp((double)(var2 - this.floorY) / this.span, 0.0, 1.0);
            double var6 = Math.sin(var4 * Math.PI);
            double var8 = var1 - (this.cx + this.leanX * var6);
            double var10 = var3 - (this.cz + this.leanZ * var6);
            if (!(Math.abs(var8) > this.bound) && !(Math.abs(var10) > this.bound)) {
               double var12 = var8 * var8 + var10 * var10;
               if (var12 > this.maxRadiusSq) {
                  return null;
               } else {
                  double var14;
                  if (var2 < this.floorY) {
                     var14 = this.rBase * (1.0 - 0.35 * TerrainNoise.smooth(0.0, 6.0, this.floorY - var2));
                  } else if (var2 > this.ceilY) {
                     var14 = this.rTop * (1.0 - 0.35 * TerrainNoise.smooth(0.0, 6.0, var2 - this.ceilY));
                  } else {
                     double var16 = var4 < this.waistT ? Math.pow((this.waistT - var4) / Math.max(0.05, this.waistT), 1.75) : 0.0;
                     double var18 = var4 > this.waistT ? Math.pow((var4 - this.waistT) / Math.max(0.05, 1.0 - this.waistT), 1.75) : 0.0;
                     var14 = this.rWaist + (this.rBase - this.rWaist) * var16 + (this.rTop - this.rWaist) * var18;
                  }

                  double var32 = var14 * 1.25;
                  if (var12 > var32 * var32) {
                     return null;
                  } else {
                     double var33 = Math.atan2(var10, var8);
                     double var20 = Math.sin(5.0 * var33 + this.angle + var4 * 1.2);
                     double var22 = 1.0 + 0.13 * var20 + 0.06 * Math.cos(3.0 * var33 - this.angle) + 0.05 * Math.sin(var2 * 0.45 + this.angle);
                     double var24 = var14 * var22;
                     double var26 = Math.hypot(var8, var10);
                     if (var26 > var24) {
                        return null;
                     } else if (var2 >= this.floorY && var2 <= this.ceilY) {
                        boolean var28 = var26 >= Math.max(0.45, var24 - 1.05);
                        boolean var29 = var2 - this.floorY == 2 || this.ceilY - var2 == 2;
                        if (var28 && var29 && var20 < -0.15) {
                           return KarstFormations.Part.DRIPSTONE_LIGHT;
                        } else if (var28
                           && var2 > this.floorY + 6
                           && var2 < this.ceilY - 6
                           && Math.floorMod(var2 - this.floorY, 8) == 0
                           && var20 < -0.1
                           && Math.cos(2.0 * var33 + var2 * 0.16 + this.angle) > 0.35) {
                           return KarstFormations.Part.DRIPSTONE_SOFT_LIGHT;
                        } else {
                           double var30 = Math.sin(2.4 * var33 + var2 * 0.14 + this.angle);
                           return var30 > 0.72 && var26 > var24 * 0.66 ? KarstFormations.Part.DRIPSTONE_CALCITE : KarstFormations.Part.DRIPSTONE_ROCK;
                        }
                     } else {
                        return KarstFormations.Part.DRIPSTONE_SOCKET;
                     }
                  }
               }
            } else {
               return null;
            }
         } else {
            return null;
         }
      }
   }

   private record RootPath(double x, double z, int start, int length, double angle, double reach, double base, double tip, double bend) {
      double advance(double var1) {
         return this.reach * (1.0 - (1.0 - var1) * (1.0 - var1));
      }

      double sway(double var1) {
         return this.bend * Math.sin(var1 * Math.PI) * Math.sin(var1 * 9.2 + this.angle);
      }

      double xAt(double var1) {
         return this.x + Math.cos(this.angle) * this.advance(var1) - Math.sin(this.angle) * this.sway(var1);
      }

      double zAt(double var1) {
         return this.z + Math.sin(this.angle) * this.advance(var1) + Math.cos(this.angle) * this.sway(var1);
      }
   }

   private static final class RootSlice {
      final int x;
      final int z;
      final int priorX;
      final int priorZ;
      final double radiusSquared;
      final boolean fine;
      final int segDx;
      final int segDz;
      final int segLenSq;
      final int minX;
      final int maxX;
      final int minZ;
      final int maxZ;

      RootSlice(int var1, int var2, int var3, int var4, double var5, boolean var7) {
         this.x = var1;
         this.z = var2;
         this.priorX = var3;
         this.priorZ = var4;
         this.radiusSquared = var5;
         this.fine = var7;
         this.segDx = var1 - var3;
         this.segDz = var2 - var4;
         this.segLenSq = this.segDx * this.segDx + this.segDz * this.segDz;
         int var8 = (int)Math.ceil(Math.sqrt(var5)) + 1;
         this.minX = Math.min(var1, var3) - var8;
         this.maxX = Math.max(var1, var3) + var8;
         this.minZ = Math.min(var2, var4) - var8;
         this.maxZ = Math.max(var2, var4) + var8;
      }

      double distanceSquared(int var1, int var2) {
         int var3 = var1 - this.priorX;
         int var4 = var2 - this.priorZ;
         double var5 = this.segLenSq == 0 ? 0.0 : MathCompat.clamp((double)(var3 * this.segDx + var4 * this.segDz) / this.segLenSq, 0.0, 1.0);
         double var7 = var3 - this.segDx * var5;
         double var9 = var4 - this.segDz * var5;
         return var7 * var7 + var9 * var9;
      }
   }

   private static final class Roots implements CaveShapes.Geometry {
      private static final int[] EMPTY_BOUNDS = new int[0];
      private static final CaveShapes.RootSlice[] EMPTY_SLICES = new CaveShapes.RootSlice[0];
      private final int roof;
      private final int radius;
      private final int style;
      private final CaveShapes.RootSlice[][] layerSlices;
      private final int[][] layerBounds;
      private final int[] layerMinX;
      private final int[] layerMaxX;
      private final int[] layerMinZ;
      private final int[] layerMaxZ;

      Roots(int var1, int var2, List<CaveShapes.RootPath> var3) {
         this.roof = var1;
         this.style = var2;
         int var4 = var3.stream().mapToInt(var0 -> var0.start + var0.length).max().orElseThrow();
         int var5 = var4 + 4;
         @SuppressWarnings("unchecked")
         List<CaveShapes.RootSlice>[] var6 = new List[var5];

         for (int var7 = -3; var7 <= var4; var7++) {
            var6[var7 + 3] = new ArrayList<>();
         }

         int var20 = 0;

         for (CaveShapes.RootPath var9 : var3) {
            int var10 = (int)Math.round(var9.x);
            int var11 = (int)Math.round(var9.z);

            for (int var12 = 0; var12 <= var9.length; var12++) {
               double var13 = (double)var12 / var9.length;
               int var15 = (int)Math.round(var9.xAt(var13));
               int var16 = (int)Math.round(var9.zAt(var13));
               double var17 = TerrainNoise.lerp(var9.tip, var9.base, (1.0 - var13) * (1.0 - 0.25 * var13));
               var6[var9.start + var12 + 3].add(new CaveShapes.RootSlice(var15, var16, var10, var11, var17 * var17, var17 < 1.12));
               var20 = Math.max(var20, (int)Math.ceil(Math.max(Math.abs(var15), Math.abs(var16)) + var17));
               var10 = var15;
               var11 = var16;
            }
         }

         this.radius = var20;
         this.layerSlices = new CaveShapes.RootSlice[var5][];
         this.layerBounds = new int[var5][];
         this.layerMinX = new int[var5];
         this.layerMaxX = new int[var5];
         this.layerMinZ = new int[var5];
         this.layerMaxZ = new int[var5];

         for (int var21 = 0; var21 < var5; var21++) {
            List<CaveShapes.RootSlice> var22 = var6[var21];
            int var23 = var22.size();
            if (var23 == 0) {
               this.layerSlices[var21] = EMPTY_SLICES;
               this.layerBounds[var21] = EMPTY_BOUNDS;
               this.layerMinX[var21] = Integer.MAX_VALUE;
               this.layerMaxX[var21] = Integer.MIN_VALUE;
               this.layerMinZ[var21] = Integer.MAX_VALUE;
               this.layerMaxZ[var21] = Integer.MIN_VALUE;
            } else {
               CaveShapes.RootSlice[] var24 = var22.toArray(new CaveShapes.RootSlice[var23]);
               int[] var25 = new int[var23 << 2];
               int var26 = Integer.MAX_VALUE;
               int var14 = Integer.MIN_VALUE;
               int var27 = Integer.MAX_VALUE;
               int var28 = Integer.MIN_VALUE;

               for (int var29 = 0; var29 < var23; var29++) {
                  CaveShapes.RootSlice var18 = var24[var29];
                  int var19 = var29 << 2;
                  var25[var19] = var18.minX;
                  var25[var19 + 1] = var18.maxX;
                  var25[var19 + 2] = var18.minZ;
                  var25[var19 + 3] = var18.maxZ;
                  if (var18.minX < var26) {
                     var26 = var18.minX;
                  }

                  if (var18.maxX > var14) {
                     var14 = var18.maxX;
                  }

                  if (var18.minZ < var27) {
                     var27 = var18.minZ;
                  }

                  if (var18.maxZ > var28) {
                     var28 = var18.maxZ;
                  }
               }

               this.layerSlices[var21] = var24;
               this.layerBounds[var21] = var25;
               this.layerMinX[var21] = var26;
               this.layerMaxX[var21] = var14;
               this.layerMinZ[var21] = var27;
               this.layerMaxZ[var21] = var28;
            }
         }
      }

      @Override
      public int low() {
         return this.high() - this.layerSlices.length + 1;
      }

      @Override
      public int high() {
         return this.roof + 3;
      }

      @Override
      public int radius() {
         return this.radius;
      }

      @Override
      public KarstFormations.Part partAt(int var1, int var2, int var3) {
         int var4 = this.roof - var2;
         int var5 = var4 + 3;
         if (var5 >= 0 && var5 < this.layerSlices.length) {
            if (var1 >= this.layerMinX[var5] && var1 <= this.layerMaxX[var5] && var3 >= this.layerMinZ[var5] && var3 <= this.layerMaxZ[var5]) {
               CaveShapes.RootSlice[] var6 = this.layerSlices[var5];
               int[] var7 = this.layerBounds[var5];
               KarstFormations.Part var8 = null;
               boolean var9 = false;
               double var10 = 0.0;
               boolean var12 = false;
               boolean var13 = false;
               int var14 = 0;
               byte var15 = 0;

               for (int var16 = var6.length; var14 < var16; var15 = (byte)(var15 + 4)) {
                  if (var1 >= var7[var15] && var1 <= var7[var15 + 1] && var3 >= var7[var15 + 2] && var3 <= var7[var15 + 3]) {
                     CaveShapes.RootSlice var17 = var6[var14];
                     double var18 = var17.distanceSquared(var1, var3);
                     if (var18 <= var17.radiusSquared) {
                        if (!var17.fine) {
                           if (var18 < var17.radiusSquared * 0.63) {
                              return this.style != 0 && this.style != 2 ? KarstFormations.Part.BARK : KarstFormations.Part.DARK_BARK;
                           }

                           if (!var9) {
                              var10 = Math.sin(0.6 * var1 - 0.54 * var3 + 0.2 * var4);
                              var9 = true;
                           }

                           if (!var12) {
                              int var20 = Math.abs(var1) + Math.abs(var3);
                              boolean var21 = var4 >= 4 && var4 <= 12 && var20 <= 10;
                              boolean var22 = var4 >= 20 && var4 <= 28 && var20 <= 20;
                              boolean var23 = var4 >= 38 && var4 <= 46 && var20 <= 26;
                              var13 = var21 || var22 || var23;
                              var12 = true;
                           }

                           if (var13 && (this.style == 3 && var10 > 0.66 || var10 > 0.74)) {
                              return KarstFormations.Part.ROOT_LIGHT;
                           }

                           if (this.style != 3 || (var4 >= 36 || !(var10 > 0.05)) && !(var10 > 0.45)) {
                              var8 = var10 > 0.38 ? KarstFormations.Part.BARK : KarstFormations.Part.DARK_BARK;
                           } else {
                              var8 = KarstFormations.Part.ROOT_MOSS;
                           }
                        } else {
                           var8 = KarstFormations.Part.ROOTS;
                        }
                     }
                  }

                  var14++;
               }

               return var8;
            } else {
               return null;
            }
         } else {
            return null;
         }
      }
   }

   private static final class SpatialGrid<T> {
      final int minX;
      final int maxX;
      final int minY;
      final int maxY;
      final int minZ;
      final int maxZ;
      final int minCellX;
      final int minCellZ;
      final int width;
      final T[][] cells;

      private SpatialGrid(int var1, int var2, int var3, int var4, int var5, int var6, int var7, int var8, int var9, T[][] var10) {
         this.minX = var1;
         this.maxX = var2;
         this.minY = var3;
         this.maxY = var4;
         this.minZ = var5;
         this.maxZ = var6;
         this.minCellX = var7;
         this.minCellZ = var8;
         this.width = var9;
         this.cells = (T[][])var10;
      }

      static <T> CaveShapes.SpatialGrid<T> build(List<T> var0, CaveShapes.BoundsExtractor<T> var1, IntFunction<T[]> var2, IntFunction<T[][]> var3) {
         if (var0.isEmpty()) {
            return null;
         } else {
            int var4 = Integer.MAX_VALUE;
            int var5 = Integer.MIN_VALUE;
            int var6 = Integer.MAX_VALUE;
            int var7 = Integer.MIN_VALUE;
            int var8 = Integer.MAX_VALUE;
            int var9 = Integer.MIN_VALUE;
            int var10 = var0.size();

            for (int var11 = 0; var11 < var10; var11++) {
               T var12 = var0.get(var11);
               int var13 = var1.minX(var12);
               int var14 = var1.maxX(var12);
               int var15 = var1.minY(var12);
               int var16 = var1.maxY(var12);
               int var17 = var1.minZ(var12);
               int var18 = var1.maxZ(var12);
               if (var13 < var4) {
                  var4 = var13;
               }

               if (var14 > var5) {
                  var5 = var14;
               }

               if (var15 < var6) {
                  var6 = var15;
               }

               if (var16 > var7) {
                  var7 = var16;
               }

               if (var17 < var8) {
                  var8 = var17;
               }

               if (var18 > var9) {
                  var9 = var18;
               }
            }

            if (var4 <= var5 && var6 <= var7 && var8 <= var9) {
               int var30 = var4 >> 3;
               int var31 = var5 >> 3;
               int var32 = var8 >> 3;
               int var33 = var9 >> 3;
               int var34 = var31 - var30 + 1;
               int var35 = var33 - var32 + 1;
               int var36 = var34 * var35;
               int[] var37 = new int[var36];

               for (int var19 = 0; var19 < var10; var19++) {
                  T var20 = var0.get(var19);
                  int var21 = (var1.minX(var20) >> 3) - var30;
                  int var22 = (var1.maxX(var20) >> 3) - var30;
                  int var23 = (var1.minZ(var20) >> 3) - var32;
                  int var24 = (var1.maxZ(var20) >> 3) - var32;

                  for (int var25 = var23; var25 <= var24; var25++) {
                     int var26 = var25 * var34;

                     for (int var27 = var21; var27 <= var22; var27++) {
                        var37[var26 + var27]++;
                     }
                  }
               }

               T[][] var38 = var3.apply(var36);

               for (int var39 = 0; var39 < var36; var39++) {
                  if (var37[var39] > 0) {
                     var38[var39] = var2.apply(var37[var39]);
                     var37[var39] = 0;
                  }
               }

               for (int var40 = 0; var40 < var10; var40++) {
                  T var41 = var0.get(var40);
                  int var42 = (var1.minX(var41) >> 3) - var30;
                  int var43 = (var1.maxX(var41) >> 3) - var30;
                  int var44 = (var1.minZ(var41) >> 3) - var32;
                  int var45 = (var1.maxZ(var41) >> 3) - var32;

                  for (int var46 = var44; var46 <= var45; var46++) {
                     int var47 = var46 * var34;

                     for (int var28 = var42; var28 <= var43; var28++) {
                        int var29 = var47 + var28;
                        var38[var29][var37[var29]++] = var41;
                     }
                  }
               }

               return new CaveShapes.SpatialGrid<>(var4, var5, var6, var7, var8, var9, var30, var32, var34, var38);
            } else {
               return null;
            }
         }
      }

      T[] cell(int var1, int var2, int var3) {
         if (var1 >= this.minX && var1 <= this.maxX && var2 >= this.minY && var2 <= this.maxY && var3 >= this.minZ && var3 <= this.maxZ) {
            int var4 = ((var3 >> 3) - this.minCellZ) * this.width + ((var1 >> 3) - this.minCellX);
            return this.cells[var4];
         } else {
            return null;
         }
      }
   }

   private static final class SpeleothemHall implements CaveShapes.Geometry {
      private final CaveShapes.KarstColumn[] columns;
      private final int colMinX;
      private final int colMaxX;
      private final int colMinY;
      private final int colMaxY;
      private final int colMinZ;
      private final int colMaxZ;
      private final CaveShapes.SpatialGrid<CaveShapes.Spire> spireGrid;
      private final int low;
      private final int high;
      private final int radius;
      private final long pattern;

      SpeleothemHall(List<CaveShapes.KarstColumn> var1, List<CaveShapes.Spire> var2, long var3) {
         this.columns = var1.toArray(CaveShapes.KarstColumn[]::new);
         this.spireGrid = CaveShapes.SpatialGrid.build(var2, CaveShapes.SPIRE_BOUNDS, CaveShapes.Spire[]::new, CaveShapes.Spire[][]::new);
         this.pattern = var3;
         int var5 = Integer.MAX_VALUE;
         int var6 = Integer.MIN_VALUE;
         int var7 = 0;
         int var8 = Integer.MAX_VALUE;
         int var9 = Integer.MIN_VALUE;
         int var10 = Integer.MAX_VALUE;
         int var11 = Integer.MIN_VALUE;
         int var12 = Integer.MAX_VALUE;
         int var13 = Integer.MIN_VALUE;

         for (CaveShapes.KarstColumn var15 : var1) {
            var5 = Math.min(var5, var15.floorY - 6);
            var6 = Math.max(var6, var15.ceilY + 6);
            double var16 = Math.max(Math.abs(var15.cx) + Math.abs(var15.leanX), Math.abs(var15.cz) + Math.abs(var15.leanZ));
            var7 = Math.max(var7, (int)Math.ceil(var16 + Math.max(var15.rBase, var15.rTop) * 1.3 + 2.0));
            if (var15.minX < var8) {
               var8 = var15.minX;
            }

            if (var15.maxX > var9) {
               var9 = var15.maxX;
            }

            if (var15.minY < var10) {
               var10 = var15.minY;
            }

            if (var15.maxY > var11) {
               var11 = var15.maxY;
            }

            if (var15.minZ < var12) {
               var12 = var15.minZ;
            }

            if (var15.maxZ > var13) {
               var13 = var15.maxZ;
            }
         }

         this.colMinX = var8;
         this.colMaxX = var9;
         this.colMinY = var10;
         this.colMaxY = var11;
         this.colMinZ = var12;
         this.colMaxZ = var13;

         for (CaveShapes.Spire var25 : var2) {
            int var26 = var25.base + var25.direction * var25.height;
            int var17 = var25.base - var25.direction * var25.socketDepth();
            var5 = Math.min(var5, Math.min(var26, var17));
            var6 = Math.max(var6, Math.max(var26, var17));
            double var18 = var25.x + var25.dx * var25.height;
            double var20 = var25.z + var25.dz * var25.height;
            double var22 = Math.max(Math.max(Math.abs(var18), (double)Math.abs(var25.x)), Math.max(Math.abs(var20), (double)Math.abs(var25.z)));
            var7 = Math.max(var7, (int)Math.ceil(var22 + var25.radius * 1.8));
         }

         this.low = var5;
         this.high = var6;
         this.radius = Math.min(86, var7);
      }

      @Override
      public int low() {
         return this.low;
      }

      @Override
      public int high() {
         return this.high;
      }

      @Override
      public int radius() {
         return this.radius;
      }

      @Override
      public KarstFormations.Part partAt(int var1, int var2, int var3) {
         if (var1 >= this.colMinX && var1 <= this.colMaxX && var2 >= this.colMinY && var2 <= this.colMaxY && var3 >= this.colMinZ && var3 <= this.colMaxZ) {
            for (CaveShapes.KarstColumn var7 : this.columns) {
               KarstFormations.Part var8 = var7.partAt(var1, var2, var3);
               if (var8 != null) {
                  return var8;
               }
            }
         }

         CaveShapes.Spire[] var10 = this.spireGrid != null ? this.spireGrid.cell(var1, var2, var3) : null;
         if (var10 != null) {
            for (CaveShapes.Spire var14 : var10) {
               KarstFormations.Part var9 = var14.partAt(var1, var2, var3, this.pattern);
               if (var9 != null) {
                  return var9;
               }
            }
         }

         return null;
      }
   }

   private static final class Spire {
      private static final int ROCK_SOCKET_DEPTH = 8;
      private static final long NO_RIDGE = Long.MIN_VALUE;
      final int x;
      final int z;
      final int base;
      final int direction;
      final int height;
      final int variant;
      final double radius;
      final double angle;
      final double dx;
      final double dz;
      final double cos;
      final double sin;
      final double crystalSplit;
      final boolean crystal;
      final long[] firstRidge;
      final long[] secondRidge;
      final long[] thirdRidge;
      final int minX;
      final int maxX;
      final int minY;
      final int maxY;
      final int minZ;
      final int maxZ;

      Spire(int var1, int var2, int var3, int var4, int var5, double var6, double var8, double var10, double var12, int var14, boolean var15) {
         this(var1, var2, var3, var4, var5, var6, var8, var10, var12, var14, var15, null, null, null);
      }

      private Spire(
         int var1,
         int var2,
         int var3,
         int var4,
         int var5,
         double var6,
         double var8,
         double var10,
         double var12,
         int var14,
         boolean var15,
         long[] var16,
         long[] var17,
         long[] var18
      ) {
         this.x = var1;
         this.z = var2;
         this.base = var3;
         this.direction = var4;
         this.height = var5;
         this.radius = var6;
         this.angle = var8;
         this.dx = var10;
         this.dz = var12;
         this.variant = var14;
         this.crystal = var15;
         this.cos = Math.cos(var8);
         this.sin = Math.sin(var8);
         this.crystalSplit = 0.71 + 0.06 * this.sin;
         this.firstRidge = var16;
         this.secondRidge = var17;
         this.thirdRidge = var18;
         int var19 = this.socketDepth();
         if (var4 != 0) {
            int var20 = var3 + var4 * -var19;
            int var21 = var3 + var4 * var5;
            this.minY = Math.min(var20, var21);
            this.maxY = Math.max(var20, var21);
         } else {
            this.minY = Integer.MIN_VALUE;
            this.maxY = Integer.MAX_VALUE;
         }

         double var24 = Math.max(0, var5);
         double var22 = var6 * 1.8;
         this.minX = (int)Math.floor(var1 + Math.min(0.0, var10 * var24) - var22) - 1;
         this.maxX = (int)Math.ceil(var1 + Math.max(0.0, var10 * var24) + var22) + 1;
         this.minZ = (int)Math.floor(var2 + Math.min(0.0, var12 * var24) - var22) - 1;
         this.maxZ = (int)Math.ceil(var2 + Math.max(0.0, var12 * var24) + var22) + 1;
      }

      int socketDepth() {
         return this.crystal ? 3 : 8;
      }

      CaveShapes.Spire withRidges() {
         long[] var1 = new long[this.height + 1];
         long[] var2 = this.radius >= 1.9 ? new long[this.height + 1] : null;
         long[] var3 = this.radius >= 3.0 ? new long[this.height + 1] : null;

         for (int var4 = 3; var4 <= this.height; var4++) {
            var1[var4] = this.ridgeAt(var4, this.angle + (Math.PI / 6));
            if (var2 != null) {
               var2[var4] = this.ridgeAt(var4, this.angle + (Math.PI * 5.0 / 6.0));
            }

            if (var3 != null) {
               var3[var4] = this.ridgeAt(var4, this.angle + (Math.PI * 3.0 / 2.0));
            }
         }

         return new CaveShapes.Spire(
            this.x, this.z, this.base, this.direction, this.height, this.radius, this.angle, this.dx, this.dz, this.variant, this.crystal, var1, var2, var3
         );
      }

      private long ridgeAt(int var1, double var2) {
         double var4 = this.crystalWidth(var1);
         double var6 = this.x + this.dx * var1;
         double var8 = this.z + this.dz * var1;
         double var10 = Math.cos(var2);
         double var12 = Math.sin(var2);
         double var14 = var4 * 2.0 / Math.sqrt(3.0);
         double var16 = var6 + var14 * var10;
         double var18 = var8 + var14 * var12;
         int var20 = var10 >= 0.0 ? 1 : -1;
         int var21 = var12 >= 0.0 ? 1 : -1;
         int var22 = (int)Math.round(var16);
         int var23 = (int)Math.round(var18);
         double var24 = Double.POSITIVE_INFINITY;
         long var26 = Long.MIN_VALUE;

         for (int var28 = var23 - 2; var28 <= var23 + 2; var28++) {
            for (int var29 = var22 - 2; var29 <= var22 + 2; var29++) {
               double var30 = var29 - var6;
               double var32 = var28 - var8;
               if (this.crystalRadius(var30, var32) <= var4
                  && (this.crystalRadius(var30 + var20, var32) > var4 || this.crystalRadius(var30, var32 + var21) > var4)) {
                  double var34 = (var29 - var16) * (var29 - var16) + (var28 - var18) * (var28 - var18);
                  if (var34 < var24) {
                     var24 = var34;
                     var26 = pack(var29, var28);
                  }
               }
            }
         }

         return var26;
      }

      private double crystalRadius(double var1, double var3) {
         return crystalFacet(var1 * this.cos + var3 * this.sin, var3 * this.cos - var1 * this.sin);
      }

      static double crystalFacet(double var0, double var2) {
         return Math.max(Math.abs(var0), Math.max(Math.abs(0.5 * var0 + 0.866 * var2), Math.abs(0.5 * var0 - 0.866 * var2)));
      }

      private static long pack(int var0, int var1) {
         return (long)var0 << 32 | var1 & 4294967295L;
      }

      double crystalWidth(int var1) {
         double var2 = Math.max(0.0, (double)var1 / this.height);
         double var4 = var2 < this.crystalSplit ? 1.0 - 0.13 * var2 : 0.9 * (1.0 - var2) / (1.0 - this.crystalSplit);
         double var6 = Math.max(0.82, this.radius * var4);
         return var1 < 2 ? var6 * (1.0 + (2 - var1) * 0.1) : var6;
      }

      double rockWidth(int var1) {
         if (var1 < 0) {
            double var8 = TerrainNoise.smooth(0.0, 8.0, -var1);
            return this.radius * (1.0 - 0.79 * var8);
         } else {
            double var2 = (double)var1 / this.height;
            double var4 = Math.pow(1.0 - var2, this.direction < 0 ? 0.86 : 0.67);
            double var6 = 1.0 + 0.105 * Math.sin(var1 * 0.63 + this.angle) + 0.035 * Math.cos(var1 * 1.02);
            return Math.max(0.72, this.radius * var4 * var6);
         }
      }

      KarstFormations.Part partAt(int var1, int var2, int var3, long var4) {
         if (var1 >= this.minX && var1 <= this.maxX && var2 >= this.minY && var2 <= this.maxY && var3 >= this.minZ && var3 <= this.maxZ) {
            int var6 = this.direction * (var2 - this.base);
            if (var6 >= -this.socketDepth() && var6 <= this.height) {
               double var7 = Math.max(0, var6);
               double var9 = var1 - this.x - this.dx * var7;
               double var11 = var3 - this.z - this.dz * var7;
               if (!(Math.abs(var9) > this.radius * 1.8) && !(Math.abs(var11) > this.radius * 1.8)) {
                  double var13 = var9 * this.cos + var11 * this.sin;
                  double var15 = var11 * this.cos - var9 * this.sin;
                  double var17 = Math.max(0.0, (double)var6 / this.height);
                  if (this.crystal) {
                     return this.crystalAt(var13, var15, var6, var4, var1, var2, var3);
                  } else {
                     double var19 = CaveShapes.rockRadius(var13, var15);
                     double var21 = this.rockWidth(var6);
                     if (var19 > var21) {
                        return null;
                     } else if (var6 < 0) {
                        return KarstFormations.Part.DRIPSTONE_SOCKET;
                     } else {
                        boolean var23 = var19 >= Math.max(0.35, var21 - 1.05);
                        if (var23) {
                           boolean var24 = this.height >= 10 && var6 == 2;
                           boolean var25 = this.height >= 18 && (var6 == this.height / 2 || this.height >= 34 && var6 == this.height * 3 / 4);
                           if (var24 || var25) {
                              double var26 = Math.sin(4.0 * Math.atan2(var15, var13) + this.angle);
                              if (var24 && var26 < -0.18) {
                                 return KarstFormations.Part.DRIPSTONE_LIGHT;
                              }

                              if (var25 && var26 < -0.1) {
                                 return KarstFormations.Part.DRIPSTONE_SOFT_LIGHT;
                              }
                           }
                        }

                        double var28 = Math.sin(2.1 * var13 + var15 + var6 * 0.16);
                        return var28 > 0.71 && var19 > var21 * 0.68 ? KarstFormations.Part.DRIPSTONE_CALCITE : KarstFormations.Part.DRIPSTONE_ROCK;
                     }
                  }
               } else {
                  return null;
               }
            } else {
               return null;
            }
         } else {
            return null;
         }
      }

      private KarstFormations.Part crystalAt(double var1, double var3, int var5, long var6, int var8, int var9, int var10) {
         double var11 = crystalFacet(var1, var3);
         double var13 = this.crystalWidth(var5);
         if (var11 > var13) {
            return null;
         } else {
            double var15 = TerrainNoise.unit(TerrainNoise.hash(var6 ^ -7046029254386353131L * var9, var8, var10));
            if (var5 >= 0 && (var5 > 2 || var11 <= this.radius * 0.86)) {
               long var17 = pack(var8, var10);
               if (var5 >= this.height - 2 && var11 <= var13 * 0.8) {
                  return KarstFormations.Part.CRYSTAL_LIGHT;
               } else if (var5 >= 3 && var5 <= Math.min(7, this.height / 5) && var11 <= var13 * 0.45) {
                  return KarstFormations.Part.CRYSTAL_LIGHT;
               } else if (var5 < 3
                  || this.firstRidge[var5] != var17
                     && (this.secondRidge == null || this.secondRidge[var5] != var17)
                     && (this.thirdRidge == null || this.thirdRidge[var5] != var17)) {
                  if (var5 >= 3 && var11 > var13 * 0.72 && var1 - 0.35 * var3 > var13 * 0.36) {
                     return KarstFormations.Part.CRYSTAL_GLASS;
                  } else if (this.variant == 1) {
                     return var1 + 0.45 * var3 < -var13 * 0.47 ? KarstFormations.Part.CRYSTAL_BLUE : KarstFormations.Part.CRYSTAL_FROST;
                  } else if (this.variant == 2) {
                     return var1 + 0.42 * var3 < -var13 * 0.48 ? KarstFormations.Part.CRYSTAL_RED_DARK : KarstFormations.Part.CRYSTAL_RED;
                  } else if (var1 + 0.38 * var3 < -var13 * 0.54) {
                     return KarstFormations.Part.CRYSTAL_SHADE;
                  } else {
                     return var15 < 0.028 ? KarstFormations.Part.BUDDING_CRYSTAL : KarstFormations.Part.CRYSTAL;
                  }
               } else {
                  return KarstFormations.Part.CRYSTAL_LIGHT;
               }
            } else {
               return var15 < 0.34 ? KarstFormations.Part.CALCITE : KarstFormations.Part.CRYSTAL_BASE;
            }
         }
      }
   }

   private static final class Spires implements CaveShapes.Geometry {
      private final CaveShapes.SpatialGrid<CaveShapes.Spire> grid;
      private final int low;
      private final int high;
      private final int radius;
      private final long pattern;

      Spires(List<CaveShapes.Spire> var1, long var2) {
         this.grid = CaveShapes.SpatialGrid.build(var1, CaveShapes.SPIRE_BOUNDS, CaveShapes.Spire[]::new, CaveShapes.Spire[][]::new);
         this.pattern = var2;
         int var4 = Integer.MAX_VALUE;
         int var5 = Integer.MIN_VALUE;
         int var6 = 0;

         for (CaveShapes.Spire var8 : var1) {
            int var9 = var8.base + var8.direction * var8.height;
            int var10 = var8.base - var8.direction * var8.socketDepth();
            var4 = Math.min(var4, Math.min(var9, var10));
            var5 = Math.max(var5, Math.max(var9, var10));
            double var11 = var8.x + var8.dx * var8.height;
            double var13 = var8.z + var8.dz * var8.height;
            double var15 = Math.max(Math.max(Math.abs(var11), (double)Math.abs(var8.x)), Math.max(Math.abs(var13), (double)Math.abs(var8.z)));
            var6 = Math.max(var6, (int)Math.ceil(var15 + var8.radius * 1.8));
         }

         this.low = var4;
         this.high = var5;
         this.radius = var6;
      }

      @Override
      public int low() {
         return this.low;
      }

      @Override
      public int high() {
         return this.high;
      }

      @Override
      public int radius() {
         return this.radius;
      }

      @Override
      public KarstFormations.Part partAt(int var1, int var2, int var3) {
         CaveShapes.Spire[] var4 = this.grid != null ? this.grid.cell(var1, var2, var3) : null;
         if (var4 == null) {
            return null;
         } else {
            KarstFormations.Part var5 = null;

            for (CaveShapes.Spire var9 : var4) {
               KarstFormations.Part var10 = var9.partAt(var1, var2, var3, this.pattern);
               if (var10 != null) {
                  if (var10 != KarstFormations.Part.CRYSTAL_BASE && var10 != KarstFormations.Part.CALCITE) {
                     return var10;
                  }

                  var5 = var10;
               }
            }

            return var5;
         }
      }
   }

   @FunctionalInterface
   interface Survey {
      int[] span(int var1, int var2);
   }

   private static final class VolcanicCluster implements CaveShapes.Geometry {
      private final CaveShapes.SpatialGrid<CaveShapes.VolcanicFang> grid;
      private final int low;
      private final int high;
      private final int radius;

      VolcanicCluster(List<CaveShapes.VolcanicFang> var1) {
         this.grid = CaveShapes.SpatialGrid.build(var1, CaveShapes.VOLCANIC_BOUNDS, CaveShapes.VolcanicFang[]::new, CaveShapes.VolcanicFang[][]::new);
         int var2 = Integer.MAX_VALUE;
         int var3 = Integer.MIN_VALUE;
         int var4 = 0;

         for (CaveShapes.VolcanicFang var6 : var1) {
            int var7 = var6.base + var6.direction * var6.height;
            int var8 = var6.base - var6.direction * 5;
            var2 = Math.min(var2, Math.min(var7, var8));
            var3 = Math.max(var3, Math.max(var7, var8));
            double var9 = var6.x + var6.dx * var6.height;
            double var11 = var6.z + var6.dz * var6.height;
            double var13 = Math.max(Math.max(Math.abs(var9), (double)Math.abs(var6.x)), Math.max(Math.abs(var11), (double)Math.abs(var6.z)));
            var4 = Math.max(var4, (int)Math.ceil(var13 + var6.radius * 1.8));
         }

         this.low = var2;
         this.high = var3;
         this.radius = Math.min(86, var4);
      }

      @Override
      public int low() {
         return this.low;
      }

      @Override
      public int high() {
         return this.high;
      }

      @Override
      public int radius() {
         return this.radius;
      }

      @Override
      public KarstFormations.Part partAt(int var1, int var2, int var3) {
         CaveShapes.VolcanicFang[] var4 = this.grid != null ? this.grid.cell(var1, var2, var3) : null;
         if (var4 == null) {
            return null;
         } else {
            for (CaveShapes.VolcanicFang var8 : var4) {
               KarstFormations.Part var9 = var8.partAt(var1, var2, var3);
               if (var9 != null) {
                  return var9;
               }
            }

            return null;
         }
      }
   }

   private static final class VolcanicFang {
      final int x;
      final int z;
      final int base;
      final int direction;
      final int height;
      final double radius;
      final double angle;
      final double dx;
      final double dz;
      final double cos;
      final double sin;
      final int minX;
      final int maxX;
      final int minY;
      final int maxY;
      final int minZ;
      final int maxZ;

      VolcanicFang(int var1, int var2, int var3, int var4, int var5, double var6, double var8, double var10, double var12) {
         this.x = var1;
         this.z = var2;
         this.base = var3;
         this.direction = var4;
         this.height = var5;
         this.radius = var6;
         this.angle = var8;
         this.dx = var10;
         this.dz = var12;
         this.cos = Math.cos(var8);
         this.sin = Math.sin(var8);
         if (var4 != 0) {
            int var14 = var3 + var4 * -5;
            int var15 = var3 + var4 * var5;
            this.minY = Math.min(var14, var15);
            this.maxY = Math.max(var14, var15);
         } else {
            this.minY = Integer.MIN_VALUE;
            this.maxY = Integer.MAX_VALUE;
         }

         double var18 = Math.max(0, var5);
         double var16 = var6 * 1.8;
         this.minX = (int)Math.floor(var1 + Math.min(0.0, var10 * var18) - var16) - 1;
         this.maxX = (int)Math.ceil(var1 + Math.max(0.0, var10 * var18) + var16) + 1;
         this.minZ = (int)Math.floor(var2 + Math.min(0.0, var12 * var18) - var16) - 1;
         this.maxZ = (int)Math.ceil(var2 + Math.max(0.0, var12 * var18) + var16) + 1;
      }

      double widthAt(int var1) {
         if (var1 < 0) {
            double var6 = TerrainNoise.smooth(0.0, 5.0, -var1);
            return this.radius * (1.0 - 0.68 * var6);
         } else {
            double var2 = (double)var1 / this.height;
            double var4 = Math.pow(1.0 - var2, this.direction < 0 ? 0.8 : 0.68);
            return Math.max(0.75, this.radius * var4 * (1.0 + 0.08 * Math.sin(var1 * 0.45 + this.angle)));
         }
      }

      KarstFormations.Part partAt(int var1, int var2, int var3) {
         if (var1 >= this.minX && var1 <= this.maxX && var2 >= this.minY && var2 <= this.maxY && var3 >= this.minZ && var3 <= this.maxZ) {
            int var4 = this.direction * (var2 - this.base);
            if (var4 >= -5 && var4 <= this.height) {
               double var5 = Math.max(0, var4);
               double var7 = var1 - this.x - this.dx * var5;
               double var9 = var3 - this.z - this.dz * var5;
               if (!(Math.abs(var7) > this.radius * 1.8) && !(Math.abs(var9) > this.radius * 1.8)) {
                  double var11 = var7 * this.cos + var9 * this.sin;
                  double var13 = var9 * this.cos - var7 * this.sin;
                  double var15 = Math.atan2(var13, var11);
                  double var17 = this.widthAt(var4) * (1.0 + 0.14 * Math.sin(5.0 * var15 + var4 * 0.11));
                  double var19 = CaveShapes.rockRadius(var11, var13);
                  if (var19 > var17) {
                     return null;
                  } else if (var4 < 0) {
                     return KarstFormations.Part.VOLCANIC_ROCK;
                  } else if (var4 >= 2 && var4 <= this.height - 3 && Math.abs(var11) < var17 * 0.3 && var13 > var17 * 0.56) {
                     return Math.floorMod(var4, 9) == 4 ? KarstFormations.Part.VOLCANIC_LIGHT : KarstFormations.Part.VOLCANIC_MAGMA;
                  } else {
                     return var11 + 0.4 * var13 >= -var17 * 0.2 && var19 <= var17 * 0.78
                        ? KarstFormations.Part.VOLCANIC_ROCK
                        : KarstFormations.Part.VOLCANIC_OBSIDIAN;
                  }
               } else {
                  return null;
               }
            } else {
               return null;
            }
         } else {
            return null;
         }
      }
   }
}
