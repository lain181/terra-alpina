package dev.terraalpina.terrain;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;

public final class KarstFormations {
   private static final int CELL = 104;
   private static final int REACH = 86;
   private static final int FUNGUS_CELL = 64;
   private static final int FUNGUS_REACH = 40;
   private static final long SALT = 6748461497854374247L;
   private static final long FUNGUS_SALT = 4732295299133274155L;
   private final long seed;
   private final KarstCaves caves;
   private final TerrainGenerator terrain;
   private final RegionCache<List<KarstFormations.Formation>> formations;
   private final RegionCache<List<KarstFormations.Formation>> fungalPatches;

   public KarstFormations(long var1, KarstCaves var3, TerrainGenerator var4) {
      this.seed = var1;
      this.caves = var3;
      this.terrain = var4;
      this.formations = new RegionCache<>(384, this::survey);
      this.fungalPatches = new RegionCache<>(512, this::surveyFungalPatch);
   }

   public List<KarstFormations.Formation> forChunk(int var1, int var2) {
      ArrayList var3 = new ArrayList(4);
      collect(var3, this.formations, 104, 86, var1, var2, var1 + 15, var2 + 15);
      collect(var3, this.fungalPatches, 64, 40, var1, var2, var1 + 15, var2 + 15);
      return var3;
   }

   private static void collect(
      List<KarstFormations.Formation> var0, RegionCache<List<KarstFormations.Formation>> var1, int var2, int var3, int var4, int var5, int var6, int var7
   ) {
      int var8 = Math.floorDiv(var5 - var3, var2);
      int var9 = Math.floorDiv(var7 + var3, var2);
      int var10 = Math.floorDiv(var4 - var3, var2);
      int var11 = Math.floorDiv(var6 + var3, var2);

      for (int var12 = var8; var12 <= var9; var12++) {
         for (int var13 = var10; var13 <= var11; var13++) {
            List var14 = (List)var1.get(var13, var12);
            int var15 = 0;

            for (int var16 = var14.size(); var15 < var16; var15++) {
               KarstFormations.Formation var17 = (KarstFormations.Formation)var14.get(var15);
               int var18 = var17.radius;
               int var19 = var17.x;
               int var20 = var17.z;
               if (var19 + var18 >= var4 && var19 - var18 <= var6 && var20 + var18 >= var5 && var20 - var18 <= var7) {
                  var0.add(var17);
               }
            }
         }
      }
   }

   private List<KarstFormations.Formation> survey(int var1, int var2) {
      SplittableRandom var3 = new SplittableRandom(TerrainNoise.hash(this.seed ^ 6748461497854374247L, var1, var2));
      int var4 = var1 * 104 + 52;
      int var5 = var2 * 104 + 52;
      boolean var6 = CaveEnvironment.macroTheme(this.seed, var4, var5) == 1;
      if (!var6 && !CaveEnvironment.landmarkCountry(this.seed, var4, var5)) {
         return List.of();
      } else {
         for (int var7 = 0; var7 < 6; var7++) {
            int var8 = var4 + var3.nextInt(-23, 24);
            int var9 = var5 + var3.nextInt(-23, 24);
            KarstFormations.Formation var10 = this.find(var8, var9, var3.split());
            if (var10 != null) {
               return List.of(var10);
            }
         }

         return List.of();
      }
   }

   private List<KarstFormations.Formation> surveyFungalPatch(int var1, int var2) {
      SplittableRandom var3 = new SplittableRandom(TerrainNoise.hash(this.seed ^ 4732295299133274155L, var1, var2));
      int var4 = var1 * 64 + 32;
      int var5 = var2 * 64 + 32;
      byte var6 = 55;
      double var7 = var3.nextDouble();
      HashMap var9 = new HashMap();
      HashMap var10 = new HashMap();
      ArrayList var11 = new ArrayList();
      boolean var12 = false;

      for (int var13 = 0; var13 < 7; var13++) {
         int var14 = var4 + var3.nextInt(-15, 16);
         int var15 = var5 + var3.nextInt(-15, 16);
         KarstFormations.CaveSpan var16 = this.fungalSite(var14, var15, var7, var9, var10);
         if (var16 != null) {
            if (!var12) {
               collect(var11, this.formations, 104, 86, var4 - var6, var5 - var6, var4 + var6, var5 + var6);
               var12 = true;
            }

            KarstFormations.Formation var17 = this.buildFungalPatch(var14, var15, var16, var3.split(), var9, var10);
            if (var17 != null && !overlapsLandmark(var17, var11)) {
               return List.of(var17);
            }
         }
      }

      return List.of();
   }

   private KarstFormations.CaveSpan fungalSite(int var1, int var2, double var3, Map<Long, KarstCaves.Plan> var5, Map<Long, KarstFormations.CaveColumn> var6) {
      if (CaveEnvironment.macroTheme(this.seed, var1, var2) == 1) {
         return null;
      } else {
         KarstFormations.CaveColumn var7 = this.fungusColumn(var1, var2, var5, var6);
         KarstCaves.Plan var8 = (KarstCaves.Plan)var5.get(chunkKey(var1 & -16, var2 & -16));
         KarstFormations.CaveSpan var9 = null;

         for (int var10 = 1; var10 < var7.types.length; var10++) {
            if (air(var7.types[var10])) {
               int var11 = var10;

               while (var10 + 1 < var7.types.length && air(var7.types[var10 + 1])) {
                  var10++;
               }

               int var12 = var7.bottom + var11;
               int var13 = var7.bottom + var10;
               byte var14 = var7.types[var11 - 1];
               if (var13 - var12 >= 8 && var7.surface - var12 >= 23 && var14 != 4 && var14 != 20) {
                  byte var15 = var8.themeForSpan(var1, var2, var12, var13, var7.types[var11], var14);
                  KarstFormations.FungusPalette var16 = fungusForTheme(var15);
                  if (var16 != null && var3 < 0.38 + 0.57 * var16.colonyChance) {
                     int var17 = Math.min(39, var13 - var12) + (var15 == 4 ? 12 : 0);
                     if (var8.inRoom(var1, (var12 + var13) / 2, var2)) {
                        var17 += 8;
                     }

                     if (var9 == null || var17 > var9.score) {
                        var9 = new KarstFormations.CaveSpan(var12, var13, var15, var17, false, false);
                     }
                  }
               }
            }
         }

         return var9;
      }
   }

   private static KarstFormations.FungusPalette fungusForTheme(byte var0) {
      return switch (var0) {
         case 2 -> KarstFormations.FungusPalette.MOSS;
         case 4 -> KarstFormations.FungusPalette.LAKE;
         case 11 -> KarstFormations.FungusPalette.GROTTO;
         default -> null;
      };
   }

   private KarstFormations.Formation buildFungalPatch(
      int var1, int var2, KarstFormations.CaveSpan var3, SplittableRandom var4, Map<Long, KarstCaves.Plan> var5, Map<Long, KarstFormations.CaveColumn> var6
   ) {
      KarstFormations.FungusPalette var7 = fungusForTheme(var3.theme);
      if (var7 == null) {
         return null;
      } else {
         int var8 = var7 != KarstFormations.FungusPalette.GROTTO && var7 != KarstFormations.FungusPalette.MOSS ? var4.nextInt(3, 6) : var4.nextInt(4, 7);
         ArrayList<KarstFormations.Mushroom> var9 = new ArrayList<>(var8);
         double var10 = var4.nextDouble(Math.PI * 2);
         double var12 = Math.PI * (3.0 - Math.sqrt(5.0));

         for (int var14 = 0; var14 < 14 && var9.size() < var8; var14++) {
            boolean var15 = var14 == 0;
            double var16 = var10 + var14 * var12;
            double var18 = var15 ? 0.0 : var4.nextDouble(6.5, 17.5);
            int var20 = (int)Math.round(Math.cos(var16) * var18);
            int var21 = (int)Math.round(Math.sin(var16) * var18);
            if (!collidesAny(var9, var20, var21, 4.8)) {
               int[] var22 = var15
                  ? new int[]{var3.low, var3.high}
                  : matchingSpan(this.fungusColumn(var1 + var20, var2 + var21, var5, var6), var3.low, var3.high, false);
               if (var22 != null && Math.abs(var22[0] - var3.low) <= 6) {
                  int var23 = var22[1] - var22[0];
                  KarstFormations.CapShape var24 = !var15 && var14 % 3 == 0 ? var7.shape.companion() : var7.shape;
                  boolean var25 = var23 <= 32 && var4.nextDouble() < 0.35;
                  int var26;
                  if (var25) {
                     var26 = var15 ? var4.nextInt(4, 7) : var4.nextInt(2, 5);
                  } else if (var15) {
                     int var27 = Math.max(4, Math.min(15, var23 / 3));
                     int var28 = Math.min(8, var27);
                     var26 = var4.nextInt(var28, var27 + 1);
                  } else {
                     int var36 = Math.max(3, Math.min(10, var23 / 4));
                     int var38 = Math.min(4, var36);
                     var26 = var4.nextInt(var38, var36 + 1);
                  }

                  int var37 = var25 ? var4.nextInt(var15 ? 8 : 5, var15 ? 16 : 11) : var4.nextInt(var15 ? 14 : 7, var15 ? 32 : 20);

                  for (int var39 = 0; var39 < 3; var39++) {
                     int var29 = Math.max(2, var26 - var39 * 2);
                     int var30 = var24.capHeight(var29);
                     int var31 = Math.min(Math.max(3, var37 - var39 * 3), var23 - var30 - 2);
                     if (var31 >= 3
                        && this.addMushroom(var9, var1, var2, var20, var21, var22[0], var31, var29, var30, var16, var15 ? 0.45 : 0.25, var24, var4, var5, var6)
                        )
                      {
                        break;
                     }
                  }
               }
            }
         }

         if (var9.size() < 2) {
            return null;
         } else {
            int var32 = Integer.MAX_VALUE;
            int var33 = Integer.MIN_VALUE;
            int var34 = 0;

            for (KarstFormations.Mushroom var35 : var9) {
               var32 = Math.min(var32, var35.baseY - 2);
               var33 = Math.max(var33, var35.baseY + var35.stemHeight + var35.capHeight + 3);
               double var19 = Math.max(Math.abs(var35.ox + var35.stemX(1.0)), Math.abs(var35.oz + var35.stemZ(1.0)));
               var34 = Math.max(var34, (int)Math.ceil(var19 + var35.capRadius * 1.29));
            }

            return new KarstFormations.Formation(
               KarstFormations.Kind.FUNGUS,
               var3.theme,
               var1,
               var32,
               var33,
               var2,
               Math.min(40, var34),
               var4.nextLong(),
               var10,
               var7.ordinal(),
               List.copyOf(var9),
               null
            );
         }
      }
   }

   private static boolean overlapsLandmark(KarstFormations.Formation var0, List<KarstFormations.Formation> var1) {
      int var2 = 0;

      for (int var3 = var1.size(); var2 < var3; var2++) {
         KarstFormations.Formation var4 = (KarstFormations.Formation)var1.get(var2);
         int var5 = var0.radius + var4.radius + 3;
         double var6 = var0.x - var4.x;
         double var8 = var0.z - var4.z;
         if (var0.low <= var4.high + 2 && var0.high >= var4.low - 2 && var6 * var6 + var8 * var8 <= var5 * var5) {
            return true;
         }
      }

      return false;
   }

   private KarstFormations.Formation find(int var1, int var2, SplittableRandom var3) {
      HashMap var4 = new HashMap();
      HashMap var5 = new HashMap();
      KarstFormations.CaveColumn var6 = this.fungusColumn(var1, var2, var4, var5);
      if (var6.types.length < 33) {
         return null;
      } else {
         KarstCaves.Plan var7 = (KarstCaves.Plan)var4.get(chunkKey(var1 & -16, var2 & -16));
         ArrayList<KarstFormations.CaveSpan> var8 = new ArrayList<>(3);

         for (int var9 = 1; var9 < var6.types.length; var9++) {
            if (air(var6.types[var9])) {
               int var10 = var9;

               while (var9 + 1 < var6.types.length && air(var6.types[var9 + 1])) {
                  var9++;
               }

               int var11 = var6.bottom + var10;
               int var12 = var6.bottom + var9;
               int var13 = (var11 + var12) / 2;
               byte var14 = var6.types[var10 - 1];
               boolean var15 = var14 == 20;
               boolean var16 = var14 == 4 || var15;
               if (var12 - var11 >= 20 && var7.inRoom(var1, var13, var2)) {
                  byte var17 = var7.themeForSpan(var1, var2, var11, var12, var6.types[var10], var14);
                  if (CaveEnvironment.macroTheme(this.seed, var1, var2) == 1) {
                     var17 = 1;
                  }

                  if ((var17 == 1 || var12 - var11 >= 32) && (var16 || var17 != 4 || !(var3.nextDouble() >= 0.68))) {
                     if (var16) {
                        int var18 = var17 == 1 ? 24 : 38;
                        double var19 = var17 == 1 ? 0.72 : 0.44;
                        if (var12 - var11 < var18 || var3.nextDouble() >= var19) {
                           continue;
                        }
                     } else if (var17 != 1 && CaveEnvironment.macroBiome(this.seed, var1, var2).margin() < 16.0) {
                        continue;
                     }

                     int var24 = var12 - var11;

                     byte var25 = switch (var17) {
                        case 1, 10 -> 34;
                        case 2 -> 32;
                        case 3, 11, 14 -> 36;
                        default -> 10;
                        case 12 -> 30;
                     };
                     var8.add(new KarstFormations.CaveSpan(var11, var12, var17, Math.min(145, var24) + var25, var16, var15));
                  }
               }
            }
         }

         var8.sort(Comparator.comparingInt(KarstFormations.CaveSpan::score).reversed());

         for (KarstFormations.CaveSpan var22 : var8) {
            KarstFormations.Formation var23 = this.buildLandmark(var1, var2, var22, var3, var4, var5);
            if (var23 != null) {
               return var23;
            }
         }

         return null;
      }
   }

   private KarstFormations.Formation buildLandmark(
      int var1, int var2, KarstFormations.CaveSpan var3, SplittableRandom var4, Map<Long, KarstCaves.Plan> var5, Map<Long, KarstFormations.CaveColumn> var6
   ) {
      int var7 = var3.low;
      int var8 = var3.high;
      byte var9 = var3.theme;
      if (var3.overLiquid) {
         CaveShapes.Survey var14 = (var7x, var8x) -> matchingSpan(this.fungusColumn(var1 + var7x, var2 + var8x, var5, var6), var7, var8, true);
         if (var3.overLava || var9 == 10) {
            CaveShapes.Geometry var27 = CaveShapes.volcanicSpires(var7, var8, var14, var4, true);
            return var27 == null ? null : new KarstFormations.Formation(KarstFormations.Kind.VOLCANIC_SPIRE, var9, var1, var2, var4.nextLong(), 0, var27);
         } else if (var9 == 3 || var9 == 12) {
            int var26 = var9 == 12 ? 1 : 0;
            CaveShapes.Geometry var29 = CaveShapes.crystals(var7, var8, var14, var26, var4, true);
            return var29 == null ? null : new KarstFormations.Formation(KarstFormations.Kind.CRYSTAL, var9, var1, var2, var4.nextLong(), var26, var29);
         } else if (var9 != 14 && (var9 != 4 || !(var4.nextDouble() < 0.35))) {
            if ((var9 == 2 || var9 == 4) && var4.nextDouble() < 0.58) {
               int var25 = var9 == 2 ? 3 : var4.nextInt(3);
               return new KarstFormations.Formation(
                  KarstFormations.Kind.ROOTS, var9, var1, var2, var4.nextLong(), var25, CaveShapes.roots(var7, var8, var25, var4)
               );
            } else if (var9 == 1) {
               CaveShapes.Geometry var24 = CaveShapes.cavernSpeleothems(var14, var4, true);
               return var24 == null ? null : new KarstFormations.Formation(KarstFormations.Kind.DRIPSTONE, var9, var1, var2, var4.nextLong(), 0, var24);
            } else {
               CaveShapes.Geometry var23 = CaveShapes.dripstone(var14, var4, true);
               return var23 == null ? null : new KarstFormations.Formation(KarstFormations.Kind.DRIPSTONE, var9, var1, var2, var4.nextLong(), 0, var23);
            }
         } else {
            CaveShapes.Geometry var22 = CaveShapes.basaltColumns(var7, var8, var14, var4, true, var9 == 14);
            return var22 == null ? null : new KarstFormations.Formation(KarstFormations.Kind.BASALT_COLUMNS, var9, var1, var2, var4.nextLong(), 0, var22);
         }
      } else {
         CaveShapes.Survey var10 = (var7x, var8x) -> matchingSpan(this.fungusColumn(var1 + var7x, var2 + var8x, var5, var6), var7, var8, false);
         if (var9 == 10) {
            CaveShapes.Geometry var21 = CaveShapes.volcanicSpires(var7, var8, var10, var4, false);
            return var21 == null ? null : new KarstFormations.Formation(KarstFormations.Kind.VOLCANIC_SPIRE, var9, var1, var2, var4.nextLong(), 0, var21);
         } else if (var9 == 1) {
            CaveShapes.Geometry var20 = CaveShapes.cavernSpeleothems(var10, var4, false);
            return var20 == null ? null : new KarstFormations.Formation(KarstFormations.Kind.DRIPSTONE, var9, var1, var2, var4.nextLong(), 0, var20);
         } else {
            if (var9 == 11 || var9 == 2 && var4.nextDouble() < 0.5) {
               KarstFormations.FungusPalette var11 = var9 == 2 ? KarstFormations.FungusPalette.MOSS : KarstFormations.FungusPalette.GROTTO;
               KarstFormations.Formation var12 = this.buildFungusCluster(var7, var8, var1, var2, var9, var11, var4, var5, var6);
               if (var12 != null || var9 == 11) {
                  return var12;
               }
            }

            if (var9 == 2) {
               return new KarstFormations.Formation(KarstFormations.Kind.ROOTS, var9, var1, var2, var4.nextLong(), 3, CaveShapes.roots(var7, var8, 3, var4));
            } else if (var9 == 14) {
               if (var4.nextDouble() < 0.7) {
                  CaveShapes.Geometry var19 = CaveShapes.basaltColumns(var7, var8, var10, var4, false, true);
                  return var19 == null ? null : new KarstFormations.Formation(KarstFormations.Kind.BASALT_COLUMNS, var9, var1, var2, var4.nextLong(), 0, var19);
               } else {
                  CaveShapes.Geometry var18 = CaveShapes.crystals(var7, var8, var10, 2, var4, false);
                  return var18 == null ? null : new KarstFormations.Formation(KarstFormations.Kind.CRYSTAL, var9, var1, var2, var4.nextLong(), 2, var18);
               }
            } else if (var9 == 3 || var9 == 12) {
               int var15 = var9 == 12 ? 1 : 0;
               CaveShapes.Geometry var28 = CaveShapes.crystals(var7, var8, var10, var15, var4, false);
               return var28 == null ? null : new KarstFormations.Formation(KarstFormations.Kind.CRYSTAL, var9, var1, var2, var4.nextLong(), var15, var28);
            } else if (var9 == 4) {
               double var17 = var4.nextDouble();
               if (var17 < 0.55) {
                  CaveShapes.Geometry var30 = CaveShapes.basaltColumns(var7, var8, var10, var4, false, false);
                  return var30 == null ? null : new KarstFormations.Formation(KarstFormations.Kind.BASALT_COLUMNS, var9, var1, var2, var4.nextLong(), 0, var30);
               } else if (var17 < 0.8) {
                  return new KarstFormations.Formation(KarstFormations.Kind.ROOTS, var9, var1, var2, var4.nextLong(), 3, CaveShapes.roots(var7, var8, 3, var4));
               } else {
                  CaveShapes.Geometry var13 = CaveShapes.crystals(var7, var8, var10, 1, var4, false);
                  return var13 == null ? null : new KarstFormations.Formation(KarstFormations.Kind.CRYSTAL, var9, var1, var2, var4.nextLong(), 1, var13);
               }
            } else {
               CaveShapes.Geometry var16 = CaveShapes.dripstone(var10, var4);
               return var16 == null ? null : new KarstFormations.Formation(KarstFormations.Kind.DRIPSTONE, var9, var1, var2, var4.nextLong(), 0, var16);
            }
         }
      }
   }

   private static int[] matchingSpan(KarstFormations.CaveColumn var0, int var1, int var2, boolean var3) {
      int[] var4 = null;
      int var5 = Integer.MIN_VALUE;

      for (int var6 = 1; var6 < var0.types.length; var6++) {
         if (air(var0.types[var6])) {
            int var7 = var6;

            while (var6 + 1 < var0.types.length && air(var0.types[var6 + 1])) {
               var6++;
            }

            int var8 = var0.bottom + var7;
            int var9 = var0.bottom + var6;
            int var10 = Math.min(var9, var2) - Math.max(var8, var1);
            byte var11 = var0.types[var7 - 1];
            if (var10 >= 8 && (var3 || var11 != 4 && var11 != 20)) {
               int var12 = 4 * var10 - Math.abs(var1 - var8) - Math.abs(var2 - var9);
               if (var12 > var5) {
                  var5 = var12;
                  var4 = new int[]{var8, var9};
               }
            }
         }
      }

      return var4;
   }

   private KarstFormations.Formation buildFungusCluster(
      int var1,
      int var2,
      int var3,
      int var4,
      byte var5,
      KarstFormations.FungusPalette var6,
      SplittableRandom var7,
      Map<Long, KarstCaves.Plan> var8,
      Map<Long, KarstFormations.CaveColumn> var9
   ) {
      double var10 = var7.nextDouble(Math.PI * 2);
      ArrayList<KarstFormations.Mushroom> var12 = new ArrayList<>(16);
      int var13 = var2 - var1;
      int var14 = Math.min(var7.nextInt(24, 38), Math.max(12, 9 + var13 / 3));
      int var15 = var6.shape.capHeight(var14);
      int var16 = Math.min(var13 - var15 - 4, var7.nextInt(58, 102));

      for (int var17 = 0; var17 < 6; var17++) {
         int var18 = Math.max(8, var14 - var17 * 3);
         int var19 = Math.max(12, var16 - var17 * 7);
         if (this.addMushroom(
            var12, var3, var4, 0, 0, var1, var19, var18, var6.shape.capHeight(var18), var10, 0.95 - 0.08 * var17, var6.shape, var7, var8, var9
         )) {
            break;
         }
      }

      if (var13 >= 30 && var7.nextDouble() < 0.84) {
         double var37 = var10 + Math.PI + var7.nextDouble(-0.65, 0.65);
         double var41 = var7.nextDouble(13.0, 25.0);
         int var21 = (int)Math.round(var3 + Math.cos(var37) * var41);
         int var22 = (int)Math.round(var4 + Math.sin(var37) * var41);
         int[] var23 = matchingSpan(this.fungusColumn(var21, var22, var8, var9), var1, var2, false);
         if (var23 != null && var23[1] - var23[0] >= 22) {
            int var24 = var23[1] - var23[0];
            int var25 = MathCompat.clamp(Math.round(var14 * var7.nextDouble(0.58, 0.78)), 11, 25);
            KarstFormations.CapShape var26 = var6.shape.companion();

            for (int var27 = 0; var27 < 3; var27++) {
               int var28 = Math.max(7, var25 - var27 * 3);
               int var29 = var26.capHeight(var28);
               int var30 = Math.min((int)Math.round(var16 * var7.nextDouble(0.6, 0.84)) - var27 * 5, var24 - var29 - 3);
               if (var30 >= 10
                  && this.addMushroom(var12, var3, var4, var21 - var3, var22 - var4, var23[0], var30, var28, var29, var37, 0.73, var26, var7, var8, var9)) {
                  break;
               }
            }
         }
      }

      int var38 = var7.nextInt(3, 6);

      for (int var39 = 0; var39 < 12 && var12.size() < 2 + var38; var39++) {
         double var42 = var10 + var39 * 1.45 + var7.nextDouble(-0.35, 0.35);
         double var45 = var7.nextDouble(11.0, 27.0);
         double var49 = Math.cos(var42) * var45;
         double var53 = Math.sin(var42) * var45;
         if (!collidesAny(var12, var49, var53, 6.2)) {
            int var56 = (int)Math.round(var3 + var49);
            int var58 = (int)Math.round(var4 + var53);
            int[] var59 = matchingSpan(this.fungusColumn(var56, var58, var8, var9), var1, var2, false);
            if (var59 != null) {
               KarstFormations.CapShape var61 = var7.nextBoolean() ? var6.shape : var6.shape.companion();
               int var31 = var7.nextInt(9, 16);
               int var32 = var61.capHeight(var31);
               int var33 = Math.min(var7.nextInt(22, 46), var59[1] - var59[0] - var32 - 3);
               if (var33 >= 10
                  && !this.addMushroom(var12, var3, var4, var56 - var3, var58 - var4, var59[0], var33, var31, var32, var42, 0.62, var61, var7, var8, var9)) {
                  int var34 = Math.max(5, var31 - 3);
                  int var35 = var61.capHeight(var34);
                  int var36 = Math.min(Math.max(8, var33 - 6), var59[1] - var59[0] - var35 - 3);
                  if (var36 >= 8) {
                     this.addMushroom(var12, var3, var4, var56 - var3, var58 - var4, var59[0], var36, var34, var35, var42, 0.52, var61, var7, var8, var9);
                  }
               }
            }
         }
      }

      int var40 = var7.nextInt(4, 8);
      int var43 = 0;

      for (int var20 = 0; var20 < 24 && var43 < var40; var20++) {
         double var46 = var10 + var20 * 0.95 + var7.nextDouble(-0.4, 0.4);
         double var50 = var7.nextDouble(6.0, 29.0);
         double var54 = Math.cos(var46) * var50;
         double var57 = Math.sin(var46) * var50;
         if (!collidesAny(var12, var54, var57, 4.0)) {
            int var60 = (int)Math.round(var3 + var54);
            int var62 = (int)Math.round(var4 + var57);
            int[] var63 = matchingSpan(this.fungusColumn(var60, var62, var8, var9), var1, var2, false);
            if (var63 != null) {
               int var64 = Math.min(var7.nextInt(8, 20), var63[1] - var63[0] - 5);
               int var65 = var7.nextInt(4, 9);
               int var66 = var6.shape.capHeight(var65);
               if (var64 >= 5
                  && var63[1] - var63[0] >= var64 + var66 + 2
                  && this.addMushroom(var12, var3, var4, var60 - var3, var62 - var4, var63[0], var64, var65, var66, var46, 0.24, var6.shape, var7, var8, var9)) {
                  var43++;
               }
            }
         }
      }

      if (var12.isEmpty()) {
         return null;
      } else {
         int var44 = Integer.MAX_VALUE;
         int var47 = Integer.MIN_VALUE;
         int var48 = 16;

         for (KarstFormations.Mushroom var52 : var12) {
            var44 = Math.min(var44, var52.baseY - 2);
            var47 = Math.max(var47, var52.baseY + var52.stemHeight + var52.capHeight + 3);
            int var55 = (int)Math.ceil(Math.max(Math.abs(var52.ox + var52.stemX(1.0)), Math.abs(var52.oz + var52.stemZ(1.0))) + var52.capRadius * 1.29);
            var48 = Math.max(var48, var55);
         }

         return new KarstFormations.Formation(
            KarstFormations.Kind.FUNGUS, var5, var3, var44, var47, var4, Math.min(86, var48), var7.nextLong(), var10, var6.ordinal(), List.copyOf(var12), null
         );
      }
   }

   private static boolean collidesAny(List<KarstFormations.Mushroom> var0, double var1, double var3, double var5) {
      int var7 = 0;

      for (int var8 = var0.size(); var7 < var8; var7++) {
         KarstFormations.Mushroom var9 = (KarstFormations.Mushroom)var0.get(var7);
         if (Math.hypot(var9.ox - var1, var9.oz - var3) < var5) {
            return true;
         }
      }

      return false;
   }

   private boolean addMushroom(
      List<KarstFormations.Mushroom> var1,
      int var2,
      int var3,
      int var4,
      int var5,
      int var6,
      int var7,
      int var8,
      int var9,
      double var10,
      double var12,
      KarstFormations.CapShape var14,
      SplittableRandom var15,
      Map<Long, KarstCaves.Plan> var16,
      Map<Long, KarstFormations.CaveColumn> var17
   ) {
      KarstFormations.Mushroom var18 = new KarstFormations.Mushroom(
         (double)var4, (double)var5, var6, var7, var8, var9, var10, var12, var14, List.of(), List.of()
      );
      double var19 = var4 + var18.stemX(1.0);
      double var21 = var5 + var18.stemZ(1.0);
      int var23 = 0;

      for (int var24 = var1.size(); var23 < var24; var23++) {
         KarstFormations.Mushroom var25 = (KarstFormations.Mushroom)var1.get(var23);
         int var26 = var6 + var7;
         int var27 = var25.baseY + var25.stemHeight;
         double var28 = 0.94 * (var8 + var25.capRadius);
         if (var26 - 4 <= var27 + var25.capHeight
            && var27 - 4 <= var26 + var9
            && Math.hypot(var19 - var25.ox - var25.stemX(1.0), var21 - var25.oz - var25.stemZ(1.0)) < var28) {
            return false;
         }
      }

      if (!this.fitsCave(var18, var2 + var4, var3 + var5, var16, var17)) {
         return false;
      } else {
         var1.add(this.decorateMushroom(var18, var2 + var4, var3 + var5, var15, var16, var17));
         return true;
      }
   }

   private boolean fitsCave(KarstFormations.Mushroom var1, int var2, int var3, Map<Long, KarstCaves.Plan> var4, Map<Long, KarstFormations.CaveColumn> var5) {
      for (int var6 = 2; var6 <= var1.stemHeight; var6++) {
         double var7 = (double)var6 / var1.stemHeight;
         double var9 = var1.stemX(var7);
         double var11 = var1.stemZ(var7);
         double var13 = var1.stemMaxRadius(var7);
         double var15 = (double)(var6 - 1) / var1.stemHeight;
         int var17 = (int)Math.round(var1.stemX(var15));
         int var18 = (int)Math.round(var1.stemZ(var15));
         int var19 = Math.min(var18, (int)Math.ceil(var11 - var13));
         int var20 = Math.max(var18, (int)Math.floor(var11 + var13));
         int var21 = Math.min(var17, (int)Math.ceil(var9 - var13));
         int var22 = Math.max(var17, (int)Math.floor(var9 + var13));

         for (int var23 = var19; var23 <= var20; var23++) {
            for (int var24 = var21; var24 <= var22; var24++) {
               double var25 = var24 - var9;
               double var27 = var23 - var11;
               if ((var25 * var25 + var27 * var27 <= var13 * var13 || KarstFormations.Mushroom.inStemBridge(var24, var23, var9, var11, var17, var18))
                  && !this.fungusColumn(var2 + var24, var3 + var23, var4, var5).isAir(var1.baseY + var6)) {
                  return false;
               }
            }
         }
      }

      double var30 = var1.stemX(1.0);
      double var8 = var1.stemZ(1.0);
      double var10 = var1.capRadius * 1.29;
      int var12 = 0;
      int var31 = 0;
      int var14 = (int)Math.ceil(var8 - var10);
      int var32 = (int)Math.floor(var8 + var10);

      for (int var16 = var14; var16 <= var32; var16++) {
         int var33 = (int)Math.ceil(var30 - var10);
         int var34 = (int)Math.floor(var30 + var10);

         for (int var35 = var33; var35 <= var34; var35++) {
            double var36 = var35 - var30;
            double var37 = var16 - var8;
            double var38 = KarstFormations.Mushroom.capDistanceAt(var36, var37, var1.capRadius, var1.leanAngle);
            if (var38 < 1.0) {
               int var26 = (int)Math.ceil(var1.capRim(var36, var37, var38));
               int var39 = (int)Math.floor(var1.capTop(var36, var37, var38));
               KarstFormations.CaveColumn var28 = this.fungusColumn(var2 + var35, var3 + var16, var4, var5);
               if (var38 >= 0.72) {
                  var12++;

                  for (int var40 = var26; var40 <= var39; var40++) {
                     if (!var28.isAir(var1.baseY + var40)) {
                        var31++;
                        break;
                     }
                  }
               } else {
                  for (int var29 = var26; var29 <= var39; var29++) {
                     if (!var28.isAir(var1.baseY + var29)) {
                        return false;
                     }
                  }
               }
            }
         }
      }

      return var12 == 0 || var31 * 100 <= var12 * 14;
   }

   private KarstFormations.CaveColumn fungusColumn(int var1, int var2, Map<Long, KarstCaves.Plan> var3, Map<Long, KarstFormations.CaveColumn> var4) {
      return var4.computeIfAbsent(chunkKey(var1, var2), var4x -> {
         RegionMap var5 = this.terrain.regionAt(var1, var2);
         int var6 = (int)Math.floor(var5.heightAt(var1, var2));
         int var7 = var5.waterAt(var1, var2);
         int var8 = var1 & -16;
         int var9 = var2 & -16;
         KarstCaves.Plan var10 = var3.computeIfAbsent(chunkKey(var8, var9), var3xx -> this.caves.plan(var8, var9));
         int var11 = Math.min(var10.top(), var6 - (var7 > 0 && var7 >= var6 - 3 ? 28 : 15));
         int var12 = var10.bottom();
         if (!var10.isEmpty() && var11 >= var12) {
            byte[] var13 = new byte[var11 - var12 + 1];
            var10.column(var1, var2, var11, var11, var12, var11, var13);
            return new KarstFormations.CaveColumn(var6, var12, var13);
         } else {
            return new KarstFormations.CaveColumn(var6, var12, new byte[0]);
         }
      });
   }

   private KarstFormations.Mushroom decorateMushroom(
      KarstFormations.Mushroom var1, int var2, int var3, SplittableRandom var4, Map<Long, KarstCaves.Plan> var5, Map<Long, KarstFormations.CaveColumn> var6
   ) {
      ArrayList var7 = new ArrayList();
      ArrayList var8 = new ArrayList();
      if (var1.capRadius >= 4) {
         int var9 = var1.capRadius + 4;
         double var10 = Math.PI * (3.0 - Math.sqrt(5.0));

         for (int var12 = 0; var12 < var9; var12++) {
            double var13 = var1.leanAngle + var12 * var10 + var4.nextDouble(-0.24, 0.24);
            double var15 = var1.capRadius * 0.79 * Math.sqrt((var12 + 0.5) / var9);
            double var17 = var4.nextDouble(0.75, Math.max(1.05, var1.capRadius * 0.2));
            var7.add(new KarstFormations.Spot(Math.cos(var13) * var15, Math.sin(var13) * var15, var17));
         }
      }

      if (var1.capRadius >= 6 && (var1.shape != KarstFormations.CapShape.PARASOL || var1.capRadius >= 14)) {
         double var31 = var1.stemX(1.0);
         double var11 = var1.stemZ(1.0);
         int var32 = var4.nextInt(6, 13);

         for (int var14 = 0; var14 < var32; var14++) {
            double var33 = var1.leanAngle + var14 * ((Math.PI * 2) / var32) + var4.nextDouble(-0.18, 0.18);
            double var34 = var1.capRadius * var4.nextDouble(0.62, 0.9);
            int var19 = (int)Math.round(var31 + Math.cos(var33) * var34);
            int var20 = (int)Math.round(var11 + Math.sin(var33) * var34);
            double var21 = var19 - var31;
            double var23 = var20 - var11;
            double var25 = KarstFormations.Mushroom.capDistanceAt(var21, var23, var1.capRadius, var1.leanAngle);
            int var27 = (int)Math.ceil(var1.capRim(var21, var23, var25));
            if (var25 < 1.0 && var27 <= var1.capTop(var21, var23, var25)) {
               int var28 = Math.min(Math.max(6, var1.stemHeight / 2), var4.nextInt(4, 18));
               KarstFormations.CaveColumn var29 = this.fungusColumn(var2 + var19, var3 + var20, var5, var6);
               int var30 = 0;

               while (var30 < var28 && var29.isAir(var1.baseY + var27 - var30 - 1)) {
                  var30++;
               }

               if (var30 >= 2) {
                  var8.add(new KarstFormations.Tendril(var19, var20, var27, var30, 2));
               }
            }
         }
      }

      return new KarstFormations.Mushroom(
         var1.ox,
         var1.oz,
         var1.baseY,
         var1.stemHeight,
         var1.capRadius,
         var1.capHeight,
         var1.leanAngle,
         var1.leanScale,
         var1.shape,
         List.copyOf(var7),
         List.copyOf(var8)
      );
   }

   private static long chunkKey(int var0, int var1) {
      return (long)var0 << 32 | var1 & 4294967295L;
   }

   private static boolean air(byte var0) {
      return var0 >= 1 && var0 <= 3;
   }

   static enum CapShape {
      PARASOL,
      BELL,
      DOME;

      KarstFormations.CapShape companion() {
         return this == PARASOL ? DOME : PARASOL;
      }

      int capHeight(int var1) {
         return switch (this) {
            case PARASOL -> Math.max(2, (var1 + 1) / 3);
            case BELL -> Math.max(3, (2 * var1 + 2) / 3);
            case DOME -> Math.max(3, (var1 + 1) / 2);
         };
      }
   }

   private record CaveColumn(int surface, int bottom, byte[] types) {
      byte at(int var1) {
         int var2 = var1 - this.bottom;
         return var2 >= 0 && var2 < this.types.length ? this.types[var2] : 0;
      }

      boolean isAir(int var1) {
         return KarstFormations.air(this.at(var1));
      }
   }

   private record CaveSpan(int low, int high, byte theme, int score, boolean overLiquid, boolean overLava) {
   }

   public static final class Formation {
      private final KarstFormations.Kind kind;
      private final byte theme;
      private final int x;
      private final int z;
      private final int low;
      private final int high;
      private final int radius;
      private final int style;
      private final long pattern;
      private final List<KarstFormations.Mushroom> mushrooms;
      private final KarstFormations.Mushroom[] mushroomArray;
      private final CaveShapes.Geometry geometry;

      private Formation(
         KarstFormations.Kind var1,
         byte var2,
         int var3,
         int var4,
         int var5,
         int var6,
         int var7,
         long var8,
         double var10,
         int var12,
         List<KarstFormations.Mushroom> var13,
         CaveShapes.Geometry var14
      ) {
         this.kind = var1;
         this.theme = var2;
         this.x = var3;
         this.z = var6;
         this.low = var4;
         this.high = var5;
         this.radius = var7;
         this.pattern = var8;
         this.style = var12;
         this.mushrooms = var13;
         this.mushroomArray = var13.isEmpty() ? null : var13.toArray(KarstFormations.Mushroom[]::new);
         this.geometry = var14;
      }

      private Formation(KarstFormations.Kind var1, byte var2, int var3, int var4, long var5, int var7, CaveShapes.Geometry var8) {
         this(var1, var2, var3, var8.low(), var8.high(), var4, var8.radius(), var5, 0.0, var7, List.of(), var8);
      }

      public KarstFormations.Kind kind() {
         return this.kind;
      }

      public byte theme() {
         return this.theme;
      }

      public int x() {
         return this.x;
      }

      public int z() {
         return this.z;
      }

      public int low() {
         return this.low;
      }

      public int high() {
         return this.high;
      }

      public int radius() {
         return this.radius;
      }

      public int style() {
         return this.style;
      }

      public KarstFormations.FungusPalette fungusPalette() {
         return KarstFormations.FungusPalette.PALETTES[this.style];
      }

      public int clusterCount() {
         return this.mushrooms.size();
      }

      public KarstFormations.Part partAt(int var1, int var2, int var3) {
         int var4 = var1 - this.x;
         int var5 = var3 - this.z;
         if (Math.abs(var4) <= this.radius && Math.abs(var5) <= this.radius && var2 >= this.low && var2 <= this.high) {
            return this.kind == KarstFormations.Kind.FUNGUS ? this.fungus(var4, var5, var2) : this.geometry.partAt(var4, var2, var5);
         } else {
            return null;
         }
      }

      private KarstFormations.Part fungus(int var1, int var2, int var3) {
         KarstFormations.Mushroom[] var4 = this.mushroomArray;
         if (var4 == null) {
            return null;
         } else {
            for (int var5 = 0; var5 < var4.length; var5++) {
               KarstFormations.Part var6 = var4[var5].partAt(var1, var3, var2, this.pattern);
               if (var6 != null) {
                  return var6;
               }
            }

            return null;
         }
      }
   }

   public static enum FungusPalette {
      GROTTO(KarstFormations.CapShape.BELL, 1.0),
      MOSS(KarstFormations.CapShape.PARASOL, 0.88),
      LAKE(KarstFormations.CapShape.PARASOL, 0.22);

      private static final KarstFormations.FungusPalette[] PALETTES = values();
      private final KarstFormations.CapShape shape;
      private final double colonyChance;

      private FungusPalette(KarstFormations.CapShape nullxx, double nullxxx) {
         this.shape = nullxx;
         this.colonyChance = nullxxx;
      }
   }

   public static enum Kind {
      FUNGUS,
      ROOTS,
      CRYSTAL,
      DRIPSTONE,
      BASALT_COLUMNS,
      DESERT_ARCH,
      VOLCANIC_SPIRE;
   }

   static final class Mushroom {
      final double ox;
      final double oz;
      final int baseY;
      final int stemHeight;
      final int capRadius;
      final int capHeight;
      final double leanAngle;
      final double leanScale;
      final KarstFormations.CapShape shape;
      final List<KarstFormations.Spot> spots;
      final List<KarstFormations.Tendril> tendrils;
      private final double cosLean;
      private final double sinLean;
      private final double topStemX;
      private final double topStemZ;
      private final double capRimDrop;
      private final int maxDy;
      private final double[] stemXs;
      private final double[] stemZs;
      private final double[] stemBaseRads;
      private final double[] stemMaxRadSqs;
      private final double[] stemFluteFactors;
      private final double stemBridgeLimit;
      private final boolean hasBrackets;
      private final int bracketY0;
      private final int bracketY1;
      private final double bracketCx0;
      private final double bracketCz0;
      private final double bracketCx1;
      private final double bracketCz1;
      private final double bracketR;
      private final double bracketRSqPad;
      private final double bracketRimR;
      private final double capMaxDx;
      private final double capMaxDz;
      private final int capMinDy;
      private final int capMaxDy;
      private final double[] spotX;
      private final double[] spotZ;
      private final double[] spotRadSq;
      private final int[] tendrilX;
      private final int[] tendrilZ;
      private final int[] tendrilAnchor;
      private final int[] tendrilLen;
      private final int tMinX;
      private final int tMaxX;
      private final int tMinZ;
      private final int tMaxZ;
      private final int tMinDy;
      private final int tMaxDy;
      private final int minRx;
      private final int maxRx;
      private final int minRz;
      private final int maxRz;

      private Mushroom(
         double var1,
         double var3,
         int var5,
         int var6,
         int var7,
         int var8,
         double var9,
         double var11,
         KarstFormations.CapShape var13,
         List<KarstFormations.Spot> var14,
         List<KarstFormations.Tendril> var15
      ) {
         this.ox = var1;
         this.oz = var3;
         this.baseY = var5;
         this.stemHeight = var6;
         this.capRadius = var7;
         this.capHeight = var8;
         this.leanAngle = var9;
         this.leanScale = var11;
         this.shape = var13;
         this.spots = var14;
         this.tendrils = var15;
         this.cosLean = Math.cos(var9);
         this.sinLean = Math.sin(var9);
         this.topStemX = this.computeStemX(1.0);
         this.topStemZ = this.computeStemZ(1.0);
         this.capRimDrop = var13 == KarstFormations.CapShape.BELL ? 1.6 + 0.34 * var8 : 0.7 + 0.15 * var8;
         this.maxDy = var6 + var8 + 3;
         this.stemBridgeLimit = 0.5 + var11 * 18.223007675795092 / var6;
         int var16 = Integer.MAX_VALUE;
         int var17 = Integer.MIN_VALUE;
         int var18 = Integer.MAX_VALUE;
         int var19 = Integer.MIN_VALUE;
         int var20 = Math.max(0, var6) + 1;
         this.stemXs = new double[var20];
         this.stemZs = new double[var20];
         this.stemBaseRads = new double[var20];
         this.stemMaxRadSqs = new double[var20];
         this.stemFluteFactors = new double[var20];

         for (int var21 = 0; var21 < var20; var21++) {
            double var22 = (double)var21 / var6;
            double var24 = this.computeStemX(var22);
            double var26 = this.computeStemZ(var22);
            double var28 = this.stemBaseRadius(var22);
            double var30 = var7 >= 8 && var22 < 0.28 ? 0.24 * (1.0 - TerrainNoise.smooth(0.0, 0.28, var22)) : 0.0;
            double var32 = var28 * (1.0 + var30);
            this.stemXs[var21] = var24;
            this.stemZs[var21] = var26;
            this.stemBaseRads[var21] = var28;
            this.stemMaxRadSqs[var21] = var32 * var32 + 1.0E-9;
            this.stemFluteFactors[var21] = var30;
            double var34 = Math.max(var32, this.stemBridgeLimit) + 1.5;
            var16 = Math.min(var16, (int)Math.floor(var24 - var34));
            var17 = Math.max(var17, (int)Math.ceil(var24 + var34));
            var18 = Math.min(var18, (int)Math.floor(var26 - var34));
            var19 = Math.max(var19, (int)Math.ceil(var26 + var34));
         }

         this.hasBrackets = var6 >= 28 && var7 >= 12;
         if (this.hasBrackets) {
            double var43 = Math.min(6.0, var7 * 0.22);
            double var23 = var43 * 0.68;
            this.bracketR = var23;
            this.bracketRSqPad = (var23 + 1.0E-6) * (var23 + 1.0E-6);
            this.bracketRimR = var23 * 0.72;
            double var25 = 0.38;
            this.bracketY0 = (int)Math.round(var25 * var6);
            double var27 = var9 + 0.8;
            double var29 = this.stemBaseRadius(var25) + var43 * 0.42;
            this.bracketCx0 = this.computeStemX(var25) + Math.cos(var27) * var29;
            this.bracketCz0 = this.computeStemZ(var25) + Math.sin(var27) * var29;
            double var31 = 0.62;
            this.bracketY1 = (int)Math.round(var31 * var6);
            double var33 = var9 + 0.8 + Math.PI;
            double var35 = this.stemBaseRadius(var31) + var43 * 0.42;
            this.bracketCx1 = this.computeStemX(var31) + Math.cos(var33) * var35;
            this.bracketCz1 = this.computeStemZ(var31) + Math.sin(var33) * var35;
            int var37 = (int)Math.ceil(var23) + 1;
            var16 = Math.min(var16, (int)Math.floor(Math.min(this.bracketCx0, this.bracketCx1)) - var37);
            var17 = Math.max(var17, (int)Math.ceil(Math.max(this.bracketCx0, this.bracketCx1)) + var37);
            var18 = Math.min(var18, (int)Math.floor(Math.min(this.bracketCz0, this.bracketCz1)) - var37);
            var19 = Math.max(var19, (int)Math.ceil(Math.max(this.bracketCz0, this.bracketCz1)) + var37);
         } else {
            this.bracketY0 = Integer.MIN_VALUE;
            this.bracketY1 = Integer.MIN_VALUE;
            this.bracketCx0 = 0.0;
            this.bracketCz0 = 0.0;
            this.bracketCx1 = 0.0;
            this.bracketCz1 = 0.0;
            this.bracketR = 0.0;
            this.bracketRSqPad = -1.0;
            this.bracketRimR = 0.0;
         }

         double var44 = var7 * 1.1800001;
         this.capMaxDx = var44 / 0.92 + 1.0E-6;
         this.capMaxDz = var44 / 1.08 + 1.0E-6;
         double var45 = 0.1 * (Math.abs(this.cosLean) * this.capMaxDx + Math.abs(this.sinLean) * this.capMaxDz);
         this.capMinDy = Math.max(1, (int)Math.floor(var6 - 1.3 - var45 - this.capRimDrop - 0.5) - 1);
         this.capMaxDy = (int)Math.ceil((double)var6 + var8 + var45) + 1;
         int var46 = (int)Math.ceil(this.capMaxDx) + 1;
         int var47 = (int)Math.ceil(this.capMaxDz) + 1;
         var16 = Math.min(var16, (int)Math.floor(this.topStemX) - var46);
         var17 = Math.max(var17, (int)Math.ceil(this.topStemX) + var46);
         var18 = Math.min(var18, (int)Math.floor(this.topStemZ) - var47);
         var19 = Math.max(var19, (int)Math.ceil(this.topStemZ) + var47);
         int var48 = var14.size();
         this.spotX = new double[var48];
         this.spotZ = new double[var48];
         this.spotRadSq = new double[var48];

         for (int var49 = 0; var49 < var48; var49++) {
            KarstFormations.Spot var51 = (KarstFormations.Spot)var14.get(var49);
            this.spotX[var49] = var51.x;
            this.spotZ[var49] = var51.z;
            this.spotRadSq[var49] = var51.radius * var51.radius;
         }

         int var50 = var15.size();
         this.tendrilX = new int[var50];
         this.tendrilZ = new int[var50];
         this.tendrilAnchor = new int[var50];
         this.tendrilLen = new int[var50];
         int var52 = Integer.MAX_VALUE;
         int var53 = Integer.MIN_VALUE;
         int var54 = Integer.MAX_VALUE;
         int var55 = Integer.MIN_VALUE;
         int var56 = Integer.MAX_VALUE;
         int var57 = Integer.MIN_VALUE;

         for (int var58 = 0; var58 < var50; var58++) {
            KarstFormations.Tendril var36 = (KarstFormations.Tendril)var15.get(var58);
            this.tendrilX[var58] = var36.x;
            this.tendrilZ[var58] = var36.z;
            this.tendrilAnchor[var58] = var36.anchor;
            this.tendrilLen[var58] = var36.length;
            if (var36.x < var52) {
               var52 = var36.x;
            }

            if (var36.x > var53) {
               var53 = var36.x;
            }

            if (var36.z < var54) {
               var54 = var36.z;
            }

            if (var36.z > var55) {
               var55 = var36.z;
            }

            int var59 = var36.anchor - var36.length;
            int var38 = var36.anchor - 1;
            if (var59 < var56) {
               var56 = var59;
            }

            if (var38 > var57) {
               var57 = var38;
            }
         }

         this.tMinX = var52;
         this.tMaxX = var53;
         this.tMinZ = var54;
         this.tMaxZ = var55;
         this.tMinDy = var56;
         this.tMaxDy = var57;
         if (var50 > 0) {
            var16 = Math.min(var16, var52);
            var17 = Math.max(var17, var53);
            var18 = Math.min(var18, var54);
            var19 = Math.max(var19, var55);
         }

         this.minRx = var16;
         this.maxRx = var17;
         this.minRz = var18;
         this.maxRz = var19;
      }

      KarstFormations.Part partAt(int var1, int var2, int var3, long var4) {
         int var6 = var2 - this.baseY;
         if (var6 >= -2 && var6 <= this.maxDy) {
            int var7 = (int)Math.round(var1 - this.ox);
            int var8 = (int)Math.round(var3 - this.oz);
            if (var7 >= this.minRx && var7 <= this.maxRx && var8 >= this.minRz && var8 <= this.maxRz) {
               if (var6 <= this.stemHeight) {
                  int var9 = Math.max(0, var6);
                  double var10 = (double)var9 / this.stemHeight;
                  double var12 = var7 - this.stemXs[var9];
                  double var14 = var8 - this.stemZs[var9];
                  double var16 = var12 * var12 + var14 * var14;
                  boolean var18 = false;
                  double var19 = 0.0;
                  double var21 = 0.0;
                  if (var16 <= this.stemMaxRadSqs[var9]) {
                     var19 = Math.atan2(var14, var12);
                     double var23 = this.stemFluteFactors[var9];
                     var21 = var23 > 0.0 ? this.stemBaseRads[var9] * (1.0 + var23 * Math.cos(5.0 * var19 + this.leanAngle)) : this.stemBaseRads[var9];
                     if (var16 <= var21 * var21) {
                        var18 = true;
                     }
                  }

                  if (!var18 && var6 > 0 && Math.abs(var12) <= this.stemBridgeLimit && Math.abs(var14) <= this.stemBridgeLimit) {
                     double var39 = (double)(var6 - 1) / this.stemHeight;
                     if (inStemBridge(
                        var7, var8, var7 - var12, var8 - var14, (int)Math.round(this.computeStemX(var39)), (int)Math.round(this.computeStemZ(var39))
                     )) {
                        var18 = true;
                        var19 = Math.atan2(var14, var12);
                        double var25 = this.stemFluteFactors[var9];
                        var21 = var25 > 0.0 ? this.stemBaseRads[var9] * (1.0 + var25 * Math.cos(5.0 * var19 + this.leanAngle)) : this.stemBaseRads[var9];
                     }
                  }

                  if (var18) {
                     if (var6 <= 1) {
                        return KarstFormations.Part.STEM_BASE;
                     }

                     if (var16 > var21 * var21 * 0.4) {
                        if (this.capRadius >= 5 && Math.abs(var10 - 0.72) < 0.045) {
                           return KarstFormations.Part.STEM_COLLAR;
                        }

                        if (Math.sin(5.0 * var19 + this.leanAngle + 0.11 * var6) > 0.34) {
                           return KarstFormations.Part.STEM_RIDGE;
                        }
                     }

                     return KarstFormations.Part.STEM;
                  }

                  if (this.hasBrackets) {
                     if (var6 >= this.bracketY0 - 1 && var6 <= this.bracketY0 + 1) {
                        KarstFormations.Part var40 = this.checkBracket(var7, var8, var6, this.bracketY0, this.bracketCx0, this.bracketCz0);
                        if (var40 != null) {
                           return var40;
                        }
                     }

                     if (var6 >= this.bracketY1 - 1 && var6 <= this.bracketY1 + 1) {
                        KarstFormations.Part var41 = this.checkBracket(var7, var8, var6, this.bracketY1, this.bracketCx1, this.bracketCz1);
                        if (var41 != null) {
                           return var41;
                        }
                     }
                  }
               }

               if (var6 >= this.capMinDy && var6 <= this.capMaxDy) {
                  double var34 = var7 - this.topStemX;
                  double var11 = var8 - this.topStemZ;
                  if (Math.abs(var34) <= this.capMaxDx && Math.abs(var11) <= this.capMaxDz) {
                     double var13 = Math.atan2(var11, var34);
                     double var15 = 1.0 + 0.11 * Math.sin(3.0 * var13 + this.leanAngle) + 0.07 * Math.cos(5.0 * var13 - this.leanAngle);
                     double var17 = Math.hypot(var34 * 0.92, var11 * 1.08) / (this.capRadius * var15);
                     if (var17 < 1.0) {
                        double var37 = (this.cosLean * var34 + this.sinLean * var11) * 0.1;
                        double var38 = 0.5 * Math.sin(6.0 * var13 + this.leanAngle);
                        double var42 = Math.max(1.0, this.stemHeight - 1.3 + var37 - (this.capRimDrop + var38) * TerrainNoise.smooth(0.48, 1.0, var17));
                        if (var6 >= var42) {
                           double var43 = this.capTopFromTilt(var17, var37);
                           if (var6 <= var43) {
                              if (var6 < var42 + 1.2) {
                                 double var45 = Math.cos(Math.max(5, this.capRadius + 2) * var13 + 1.4 * var17 + this.leanAngle);
                                 if (this.capRadius >= 4
                                    && var45 > 0.8
                                    && var17 > 0.42
                                    && var17 < 0.92
                                    && TerrainNoise.unit(TerrainNoise.hash(var4 ^ -7046029254386353131L * var2, var1, var3)) < 0.6) {
                                    return KarstFormations.Part.FUNGUS_LIGHT;
                                 }

                                 return var45 > 0.46 ? KarstFormations.Part.FUNGUS_GILL_RIB : KarstFormations.Part.FUNGUS_GILL;
                              }

                              if (var6 >= var43 - 1.0 && var17 < 0.87 && this.spotX.length > 0) {
                                 double var27 = 0.9 + 0.16 * Math.sin(var34 + var11);

                                 for (int var29 = 0; var29 < this.spotX.length; var29++) {
                                    double var30 = var34 - this.spotX[var29];
                                    double var32 = var11 - this.spotZ[var29];
                                    if (var30 * var30 + var32 * var32 < this.spotRadSq[var29] * var27) {
                                       return KarstFormations.Part.CAP_SPOT;
                                    }
                                 }
                              }

                              double var44 = Math.sin(10.0 * var13 + 3.0 * var17 + this.leanAngle);
                              if (var17 > 0.78 && (var6 < var42 + 2.25 || var44 > 0.55)) {
                                 return KarstFormations.Part.FUNGUS_RIM;
                              }

                              return KarstFormations.Part.FUNGUS_CAP;
                           }
                        }
                     }
                  }
               }

               if (this.tendrilX.length > 0
                  && var7 >= this.tMinX
                  && var7 <= this.tMaxX
                  && var8 >= this.tMinZ
                  && var8 <= this.tMaxZ
                  && var6 >= this.tMinDy
                  && var6 <= this.tMaxDy) {
                  for (int var35 = 0; var35 < this.tendrilX.length; var35++) {
                     if (var7 == this.tendrilX[var35] && var8 == this.tendrilZ[var35]) {
                        int var36 = this.tendrilAnchor[var35] - var6;
                        if (var36 >= 1 && var36 <= this.tendrilLen[var35]) {
                           return var36 == this.tendrilLen[var35] ? KarstFormations.Part.GLOW_VINE_TIP : KarstFormations.Part.GLOW_VINE;
                        }
                     }
                  }
               }

               return null;
            } else {
               return null;
            }
         } else {
            return null;
         }
      }

      private KarstFormations.Part checkBracket(int var1, int var2, int var3, int var4, double var5, double var7) {
         double var9 = var1 - var5;
         double var11 = var2 - var7;
         if (var9 * var9 + var11 * var11 > this.bracketRSqPad) {
            return null;
         } else {
            double var13 = Math.hypot(var9, var11);
            if (var13 <= this.bracketR) {
               if (var3 == var4 - 1) {
                  return (var1 + var2 & 3) == 0 ? KarstFormations.Part.FUNGUS_LIGHT : KarstFormations.Part.FUNGUS_GILL;
               } else {
                  return var13 > this.bracketRimR ? KarstFormations.Part.FUNGUS_RIM : KarstFormations.Part.FUNGUS_CAP;
               }
            } else {
               return null;
            }
         }
      }

      private double stemCurve(double var1) {
         return this.leanScale * (2.4 * Math.sin(Math.PI * var1) + 2.2 * var1 * var1);
      }

      private double computeStemX(double var1) {
         return this.cosLean * this.stemCurve(var1) - this.sinLean * this.leanScale * Math.sin((Math.PI * 2) * var1);
      }

      private double computeStemZ(double var1) {
         return this.sinLean * this.stemCurve(var1) + this.cosLean * this.leanScale * Math.sin((Math.PI * 2) * var1);
      }

      double stemX(double var1) {
         return this.computeStemX(var1);
      }

      double stemZ(double var1) {
         return this.computeStemZ(var1);
      }

      private double stemBaseRadius(double var1) {
         double var3;
         if (this.capRadius >= 18) {
            var3 = 1.35 + (this.capRadius - 18) * 0.065;
         } else if (this.capRadius >= 7) {
            var3 = 0.95 + (this.capRadius - 7) * 0.036;
         } else {
            var3 = this.capRadius >= 4 ? 0.7 : 0.5;
         }

         double var5 = 1.65 * (1.0 - TerrainNoise.smooth(0.0, 0.26, var1));
         double var7 = 0.95 * TerrainNoise.smooth(0.84, 1.0, var1);
         double var9 = this.capRadius < 5 ? 0.0 : 1.05 * (1.0 - TerrainNoise.smooth(0.018, 0.064, Math.abs(var1 - 0.72)));
         return Math.max(0.75, var3 * (1.23 + var5 + var7 + var9));
      }

      double stemRadius(double var1, double var3) {
         double var5 = this.stemBaseRadius(var1);
         if (this.capRadius >= 8 && var1 < 0.28) {
            double var7 = 1.0 + 0.24 * (1.0 - TerrainNoise.smooth(0.0, 0.28, var1)) * Math.cos(5.0 * var3 + this.leanAngle);
            return var5 * var7;
         } else {
            return var5;
         }
      }

      double stemMaxRadius(double var1) {
         double var3 = this.stemBaseRadius(var1);
         return this.capRadius >= 8 && var1 < 0.28 ? var3 * (1.0 + 0.24 * (1.0 - TerrainNoise.smooth(0.0, 0.28, var1))) : var3;
      }

      private static boolean inStemBridge(int var0, int var1, double var2, double var4, int var6, int var7) {
         int var8 = (int)Math.round(var2);
         int var9 = (int)Math.round(var4);
         return var0 == var8 && between(var1, var7, var9) || var1 == var9 && between(var0, var6, var8);
      }

      private static boolean between(int var0, int var1, int var2) {
         return var0 >= Math.min(var1, var2) && var0 <= Math.max(var1, var2);
      }

      private double capTopFromTilt(double var1, double var3) {
         double var5 = Math.max(0.0, 1.0 - var1 * var1);

         double var7 = switch (this.shape) {
            case PARASOL -> 0.63 * Math.sqrt(var5) + 0.37 * (1.0 - TerrainNoise.smooth(0.0, 0.38, var1));
            case BELL -> Math.pow(var5, 1.1) - 0.25 * TerrainNoise.smooth(0.53, 1.0, var1);
            case DOME -> Math.pow(var5, 0.46);
         };
         return this.stemHeight + this.capHeight * var7 + var3;
      }

      double capTop(double var1, double var3, double var5) {
         return this.capTopFromTilt(var5, (this.cosLean * var1 + this.sinLean * var3) * 0.1);
      }

      static double capDistanceAt(double var0, double var2, int var4, double var5) {
         double var7 = Math.atan2(var2, var0);
         double var9 = 1.0 + 0.11 * Math.sin(3.0 * var7 + var5) + 0.07 * Math.cos(5.0 * var7 - var5);
         return Math.hypot(var0 * 0.92, var2 * 1.08) / (var4 * var9);
      }

      double capRim(double var1, double var3, double var5) {
         double var7 = 0.5 * Math.sin(6.0 * Math.atan2(var3, var1) + this.leanAngle);
         return Math.max(
            1.0, this.stemHeight - 1.3 + (this.cosLean * var1 + this.sinLean * var3) * 0.1 - (this.capRimDrop + var7) * TerrainNoise.smooth(0.48, 1.0, var5)
         );
      }
   }

   public static enum Part {
      STEM,
      STEM_BASE,
      STEM_RIDGE,
      BROWN_STEM_RIDGE,
      RED_CAP,
      DARK_CAP,
      CAP_SPOT,
      BROWN_CAP,
      BROWN_CAP_DARK,
      BROWN_CAP_MOSS,
      BROWN_GILL,
      GLOW_VINE,
      GLOW_VINE_TIP,
      FUNGUS_LIGHT,
      MOSS_LIGHT,
      BARK,
      DARK_BARK,
      ROOTS,
      MUDDY_ROOTS,
      ROOT_MOSS,
      ROOT_HANG,
      CRYSTAL,
      BUDDING_CRYSTAL,
      CALCITE,
      CRYSTAL_BASE,
      CRYSTAL_LIGHT,
      CRYSTAL_GLASS,
      CRYSTAL_RED,
      CRYSTAL_RED_DARK,
      RED_GILL,
      PURPLE_CAP,
      PURPLE_CAP_DARK,
      PURPLE_CAP_LIGHT,
      STEM_COLLAR,
      FUNGUS_CAP,
      FUNGUS_RIM,
      FUNGUS_GILL,
      FUNGUS_GILL_RIB,
      CRYSTAL_SHADE,
      CRYSTAL_BLUE,
      CRYSTAL_FROST,
      DRIPSTONE_ROCK,
      DRIPSTONE_SOCKET,
      DRIPSTONE_CALCITE,
      ROOT_LIGHT,
      DRIPSTONE_LIGHT,
      DRIPSTONE_SOFT_LIGHT,
      BASALT_COL,
      BASALT_COL_POLISHED,
      BASALT_COL_DARK,
      BASALT_COL_LIGHT,
      DESERT_SANDSTONE,
      DESERT_RED_SANDSTONE,
      DESERT_TERRACOTTA,
      DESERT_TRIM,
      DESERT_LIGHT,
      VOLCANIC_ROCK,
      VOLCANIC_OBSIDIAN,
      VOLCANIC_MAGMA,
      VOLCANIC_LIGHT;
   }

   private record Spot(double x, double z, double radius) {
   }

   private record Tendril(int x, int z, int anchor, int length, int interval) {
   }
}
