package dev.terraalpina.minecraft;

import dev.terraalpina.terrain.MathCompat;
import dev.terraalpina.terrain.CaveEnvironment;
import dev.terraalpina.terrain.KarstCaves;
import dev.terraalpina.terrain.KarstFormations;
import dev.terraalpina.terrain.TerrainNoise;
import java.util.List;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CaveVines;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.PointedDripstoneBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DripstoneThickness;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.CarvingMask.Mask;

final class CaveDressing {
   private static final int STRIDE = 18;
   private static final int[] NEIGHBORS = new int[]{-1, 1, -18, 18};
   private static final int[] DIR_X = new int[]{-1, 1, 0, 0};
   private static final int[] DIR_Z = new int[]{0, 0, -1, 1};

   private CaveDressing() {
   }

   static int index(int var0, int var1) {
      return (var1 + 1) * 18 + var0 + 1;
   }

   static byte[][] decorate(
      ChunkAccess var0,
      KarstCaves var1,
      KarstCaves.Plan var2,
      TrialCover var3,
      Mask var4,
      long var5,
      int var7,
      int var8,
      int[] var9,
      byte[][] var10,
      List<KarstFormations.Formation> var11
   ) {
      ChunkPos var12 = var0.getPos();
      int var13 = var12.getMinBlockX();
      int var14 = var12.getMinBlockZ();
      byte[] var15 = new byte[var8 - var7 + 1];
      addEdges(var1, var7, var8, var10, var13, var14, var15);
      byte[][] var16 = new byte[var10.length][];

      for (int var17 = -1; var17 <= 16; var17++) {
         for (int var18 = -1; var18 <= 16; var18++) {
            int var19 = index(var18, var17);
            if (var10[var19] != null && var10[var19] != var15) {
               var16[var19] = var2.thematicColumn(var13 + var18, var14 + var17, var7, var10[var19]);
            }
         }
      }

      MutableBlockPos var47 = new MutableBlockPos();

      for (int var48 = 0; var48 < 16; var48++) {
         for (int var49 = 0; var49 < 16; var49++) {
            int var20 = var13 + var49;
            int var21 = var14 + var48;
            int var22 = var9[var48 * 16 + var49] - 18;
            int var23 = index(var49, var48);
            byte[] var24 = var10[var23];
            if (var24 == null) {
               var24 = var15;
            }

            byte[] var25 = var16[var23] == null ? var15 : var16[var23];
            double var26 = TerrainNoise.sample(var5 ^ 4032642400720360499L, var20, var21, 24.0);
            double var28 = CaveEnvironment.quietMask(var5, var20, var21);
            double var30 = CaveEnvironment.vaultVein(var5, var20, var21);
            int var32 = var2.nearestWaterLevel(var20, var21);
            CaveEnvironment.Accent var33 = CaveEnvironment.accent(var5, var20, var21, false);
            CaveEnvironment.Accent var34 = CaveEnvironment.accent(var5, var20, var21, true);
            int var35 = Math.min(var24.length - 2, var22 - var7);

            for (int var36 = 1; var36 <= var35; var36++) {
               byte var37 = var24[var36];
               if (isAir(var37)) {
                  int var51 = var36;

                  while (var36 < var35 && isAir(var24[var36 + 1])) {
                     var36++;
                  }

                  decorateAirSpan(
                     var0,
                     var47,
                     var2,
                     var3,
                     var4,
                     var5,
                     var13,
                     var14,
                     var20,
                     var21,
                     var7,
                     var23,
                     var10,
                     var24,
                     var25,
                     var51,
                     var36,
                     var26,
                     var28,
                     var30,
                     var32,
                     var33,
                     var34,
                     var11
                  );
               } else if (!isWater(var37)) {
                  if ((var37 == 0 || isBlendableBasinRock(var37, var36 + var7, var32)) && !isAir(var24[var36 - 1]) && !isAir(var24[var36 + 1])) {
                     int var50 = var36 + var7;

                     for (int var55 : NEIGHBORS) {
                        byte var43 = var16[var23 + var55] == null ? 0 : var16[var23 + var55][var36];
                        if (var43 != 0 && canWrite(var3, var4, var20, var50, var21) && naturalRock(var0.getBlockState(var47.set(var20, var50, var21)))) {
                           byte var44 = resolveSurfaceTheme(var5, var43, var20, var50, var21);
                           if (var44 != 0) {
                              if (CaveEnvironment.macroTheme(var5, var20, var21) == 1) {
                                 var44 = 1;
                              }
                              CavePalette var45 = CavePalette.forTheme(var44);
                              BlockState var46 = surfaceBlock(var0, var47, var44, var20, var50, var21, var26, var30, 0, var24, var36, var45);
                              var0.setBlockState(var47.set(var20, var50, var21), var46, false);
                           }
                           break;
                        }
                     }
                  }
               } else {
                  int var38 = var36 + var7;
                  if (isAir(var24[var36 + 1])
                     && var0.getBlockState(var47.set(var20, var38, var21)).is(Blocks.WATER)
                     && canWrite(var3, var4, var20, var38, var21)) {
                     boolean cavernWater = CaveEnvironment.macroTheme(var5, var20, var21) == 1;
                     if (isShoreline(var10, var23, var36)) {
                        BlockState var52 = (BlockState)((BlockState)Blocks.LIGHT.defaultBlockState().setValue(LightBlock.WATERLOGGED, true))
                           .setValue(LightBlock.LEVEL, cavernWater ? 9 : 13);
                        var0.setBlockState(var47, var52, false);
                     } else if (!cavernWater) {
                        int var39 = 1;

                        while (var39 <= 4 && var36 - var39 > 0 && isWater(var24[var36 - var39])) {
                           var39++;
                        }

                        double var40 = Math.sin(0.14 * var20 + 0.11 * var21 + 2.0 * var26);
                        if (var39 <= 4 && var40 > 0.78) {
                           BlockState var42 = (BlockState)((BlockState)Blocks.LIGHT.defaultBlockState().setValue(LightBlock.WATERLOGGED, true))
                              .setValue(LightBlock.LEVEL, 11);
                           var0.setBlockState(var47, var42, false);
                           if (var40 > 0.93 && var36 - var39 >= 0 && canWrite(var3, var4, var20, var38 - var39, var21)) {
                              var0.setBlockState(var47.set(var20, var38 - var39, var21), Blocks.SEA_LANTERN.defaultBlockState(), false);
                           }
                        }
                     }
                  }
               }
            }
         }
      }

      return var16;
   }

   private static void decorateAirSpan(
      ChunkAccess var0,
      MutableBlockPos var1,
      KarstCaves.Plan var2,
      TrialCover var3,
      Mask var4,
      long var5,
      int var7,
      int var8,
      int var9,
      int var10,
      int var11,
      int var12,
      byte[][] var13,
      byte[] var14,
      byte[] var15,
      int var16,
      int var17,
      double var18,
      double var20,
      double var22,
      int var24,
      CaveEnvironment.Accent var25,
      CaveEnvironment.Accent var26,
      List<KarstFormations.Formation> var27
   ) {
      int var28 = var16 + var11;
      int var29 = var17 + var11;
      int var30 = var17 - var16 + 1;
      int var31 = (var16 + var17) / 2;
      int var32 = var31 + var11;
      int var33 = -1;
      int var34 = 0;

      for (int var35 = 0; var35 < 4; var35++) {
         byte[] var36 = var13[var12 + NEIGHBORS[var35]];
         if (var36 != null && var36[var31] == 0 && var36[var31 - 1] == 0 && var36[var31 + 1] == 0 && wallRun(var36, var31) >= 14) {
            int var37 = var2.columnProminence(var9 + DIR_X[var35], var32, var10 + DIR_Z[var35], DIR_X[var35], DIR_Z[var35]);
            if (var37 > var34 || var33 < 0) {
               var34 = var37;
               var33 = var35;
            }
         }
      }

      CavePalette var45 = CavePalette.forTheme(var15[var16]);
      boolean macroCavern = CaveEnvironment.macroTheme(var5, var9, var10) == 1;
      boolean cavernFloor = var15[var16] == 1 || macroCavern;
      if (!isAir(var14[var16 - 1])) {
         paintBoundary(var0, var1, var3, var4, var5, var9, var28, var10, var15[var16], 1, var18, var22, var25, var14, var16, var27, var30);
         if (!isWater(var14[var16 - 1]) && !isLava(var14[var16 - 1])) {
            if (var20 > -0.32 && var30 >= 10 && isCliffEdge(var13, var12, var16)) {
               double var47 = Math.sin(0.065 * var9 - 0.055 * var10 + 2.4 * var18);
               if (cavernFloor) {
                  if (var30 >= 18 && var47 > 0.78) {
                     placeAirLight(var0, var1, var3, var4, var9, var28, var10, var45.lightAt(false, 9));
                  }
               } else if (var47 > 0.52) {
                  placeAirLight(var0, var1, var3, var4, var9, var28, var10, var45.lightAt(false, 11));
                  if (var47 > 0.88) {
                     embedGlow(var0, var1, var3, var4, var9, var28 - 1, var10, var45.glow());
                  }
               }
            } else if (!cavernFloor && var34 == 0 && var33 >= 0 && var30 >= 18 && var20 > -0.25) {
               double var46 = Math.sin(0.05 * var9 + 0.04 * var10 + 3.0 * var18);
               if (var46 > 0.74) {
                  placeAirLight(var0, var1, var3, var4, var9, var28, var10, var45.lightAt(false, 12));
                  if (var28 + 2 <= var29) {
                     placeAirLight(var0, var1, var3, var4, var9, var28 + 2, var10, var45.lightAt(false, 9));
                  }

                  if (var46 > 0.9) {
                     embedGlow(var0, var1, var3, var4, var9, var28 - 1, var10, var45.glow());
                  }
               }
            }
         }
      }

      CavePalette var48 = CavePalette.forTheme(var15[var17]);
      boolean cavernCeil = var15[var17] == 1 || macroCavern;
      if (!isAir(var14[var17 + 1])) {
         paintBoundary(var0, var1, var3, var4, var5, var9, var29, var10, var15[var17], -1, var18, var22, var26, var14, var17, var27, var30);
         if (!cavernCeil && var30 >= 22 && var26.light() == 2) {
            placeAirLight(var0, var1, var3, var4, var9, var29 - 1, var10, var48.lightAt(false, 12));
            if (var17 - 3 >= var16) {
               placeAirLight(var0, var1, var3, var4, var9, var29 - 3, var10, var48.lightAt(false, 9));
            }
         }

         if (!cavernCeil && var30 >= 24 && var20 > -0.34 && var22 > 0.925 && var14[var17 + 1] == 0) {
            embedGlow(var0, var1, var3, var4, var9, var29 + 1, var10, var48.glow());
            placeAirLight(var0, var1, var3, var4, var9, var29, var10, var48.lightAt(false, 13));
            if (var17 - 2 >= var16) {
               placeAirLight(var0, var1, var3, var4, var9, var29 - 2, var10, var48.lightAt(false, 10));
            }
         }
      }

      for (int var49 = var16; var49 <= var17; var49++) {
         int var38 = var49 + var11;
         CavePalette var39 = CavePalette.forTheme(var15[var49]);
         if (var15[var49] == 1 || macroCavern) {
            if (var24 != Integer.MIN_VALUE && var38 == var24 + 2 && Math.floorMod(var9 + var10, 6) == 0 && isBasinShoreWall(var13, var12, var49)) {
               placeAirLight(var0, var1, var3, var4, var9, var38, var10, var39.lightAt(false, 9));
            }
            continue;
         }
         if (var34 == 2) {
            int var40 = matchingWallDir(var13, var12, var49, var33);
            if (var40 >= 0) {
               int var41 = var9 + DIR_X[var40];
               int var42 = var10 + DIR_Z[var40];
               if (var38 == var28) {
                  placeAirLight(var0, var1, var3, var4, var9, var38, var10, var39.lightAt(false, Math.min(13, var39.level() + 1)));
                  if (Math.floorMod(var9 * 3 + var10 * 5, 11) == 0 && inChunk(var7, var8, var41, var42)) {
                     embedGlow(var0, var1, var3, var4, var41, var38, var42, var39.glow());
                  }
               } else if (var38 >= var28 + 6 && var38 <= var29 - 6) {
                  double var43 = Math.sin(0.22 * var9 - 0.19 * var10 + 0.09 * var38);
                  if (var43 > 0.25 && Math.floorMod(var38 + (int)(var18 * 5.0), 14) == 0) {
                     placeAirLight(var0, var1, var3, var4, var9, var38, var10, var39.lightAt(false, var39.level()));
                     if (var43 > 0.78 && inChunk(var7, var8, var41, var42)) {
                        embedGlow(var0, var1, var3, var4, var41, var38, var42, var39.glow());
                     }
                  }
               } else if (var38 == var29 - 3 && Math.sin(0.18 * var9 + 0.21 * var10) > -0.1) {
                  placeAirLight(var0, var1, var3, var4, var9, var38, var10, var39.lightAt(false, Math.max(10, var39.level() - 1)));
               }
               continue;
            }
         } else if (var34 == 1
            && var20 > -0.35
            && var38 >= var28 + 4
            && var38 <= var29 - 4
            && Math.sin(0.16 * var9 + 0.16 * var10) > 0.45
            && Math.floorMod(var38 + (int)(var18 * 3.0), 20) == 0
            && isWall(var13, var12, var49)) {
            placeAirLight(var0, var1, var3, var4, var9, var38, var10, var39.lightAt(false, 11));
            continue;
         }

         if (var24 != Integer.MIN_VALUE && var38 == var24 + 2 && Math.floorMod(var9 + var10, 5) == 0 && isBasinShoreWall(var13, var12, var49)) {
            placeAirLight(var0, var1, var3, var4, var9, var38, var10, var39.lightAt(false, 11));
         } else if ((var25.light() == 2 || var26.light() == 2) && Math.floorMod(var38 + (int)(var18 * 7.0), 31) == 0 && isWall(var13, var12, var49)) {
            placeAirLight(var0, var1, var3, var4, var9, var38, var10, var39.light(false, false));
         }
      }
   }

   private static int wallRun(byte[] var0, int var1) {
      int var2 = 1;

      for (int var3 = var1 - 1; var3 >= 0 && var0[var3] == 0 && var2 < 18; var3--) {
         var2++;
      }

      for (int var4 = var1 + 1; var4 < var0.length && var0[var4] == 0 && var2 < 18; var4++) {
         var2++;
      }

      return var2;
   }

   private static int matchingWallDir(byte[][] var0, int var1, int var2, int var3) {
      byte[] var4 = var0[var1 + NEIGHBORS[var3]];
      if (var4 != null && var4[var2] == 0) {
         return var3;
      } else {
         for (int var5 = 0; var5 < 4; var5++) {
            byte[] var6 = var0[var1 + NEIGHBORS[var5]];
            if (var6 != null && var6[var2] == 0 && var6[var2 - 1] == 0 && var6[var2 + 1] == 0) {
               return var5;
            }
         }

         return -1;
      }
   }

   private static boolean isCliffEdge(byte[][] var0, int var1, int var2) {
      if (var2 < 5) {
         return false;
      } else {
         for (int var6 : NEIGHBORS) {
            byte[] var7 = var0[var1 + var6];
            if (var7 != null && isAir(var7[var2 - 4])) {
               return true;
            }
         }

         return false;
      }
   }

   private static boolean isBasinShoreWall(byte[][] var0, int var1, int var2) {
      for (int var6 : NEIGHBORS) {
         byte[] var7 = var0[var1 + var6];
         if (var7 != null) {
            byte var8 = var7[var2];
            if (var8 == 18 || var8 == 19 || var8 == 6) {
               return true;
            }
         }
      }

      return false;
   }

   private static boolean isBlendableBasinRock(byte var0, int var1, int var2) {
      return var0 == 6 && (var2 == Integer.MIN_VALUE || var1 < var2 - 3);
   }

   private static boolean inChunk(int var0, int var1, int var2, int var3) {
      return (var2 & -16) == var0 && (var3 & -16) == var1;
   }

   private static void placeAirLight(ChunkAccess var0, MutableBlockPos var1, TrialCover var2, Mask var3, int var4, int var5, int var6, BlockState var7) {
      if (var5 >= var0.getMinBuildHeight() && var5 <= var0.getMaxBuildHeight() - 1 && canWrite(var2, var3, var4, var5, var6) && var0.getBlockState(var1.set(var4, var5, var6)).isAir()) {
         var0.setBlockState(var1, var7, false);
      }
   }

   private static void embedGlow(ChunkAccess var0, MutableBlockPos var1, TrialCover var2, Mask var3, int var4, int var5, int var6, BlockState var7) {
      if (var5 >= var0.getMinBuildHeight()
         && var5 <= var0.getMaxBuildHeight() - 1
         && canWrite(var2, var3, var4, var5, var6)
         && naturalRock(var0.getBlockState(var1.set(var4, var5, var6)))) {
         var0.setBlockState(var1, var7, false);
      }
   }

   private static boolean isShoreline(byte[][] var0, int var1, int var2) {
      for (int var6 : NEIGHBORS) {
         byte[] var7 = var0[var1 + var6];
         if (var7 != null && (!isWater(var7[var2]) || !isAir(var7[var2 + 1]))) {
            return true;
         }
      }

      return false;
   }

   private static boolean isWall(byte[][] var0, int var1, int var2) {
      for (int var6 : NEIGHBORS) {
         byte[] var7 = var0[var1 + var6];
         if (var7 != null && var7[var2] == 0 && var7[var2 - 1] == 0 && var7[var2 + 1] == 0) {
            return true;
         }
      }

      return false;
   }

   private static void addEdges(KarstCaves var0, int var1, int var2, byte[][] var3, int var4, int var5, byte[] var6) {
      KarstCaves.Plan var7 = var0.plan(var4, var5 - 16);
      KarstCaves.Plan var8 = var0.plan(var4, var5 + 16);
      KarstCaves.Plan var9 = var0.plan(var4 - 16, var5);
      KarstCaves.Plan var10 = var0.plan(var4 + 16, var5);

      for (int var11 = 0; var11 < 16; var11++) {
         var3[index(var11, -1)] = sample(var0, var7, var4 + var11, var5 - 1, var1, var2, var6);
         var3[index(var11, 16)] = sample(var0, var8, var4 + var11, var5 + 16, var1, var2, var6);
         var3[index(-1, var11)] = sample(var0, var9, var4 - 1, var5 + var11, var1, var2, var6);
         var3[index(16, var11)] = sample(var0, var10, var4 + 16, var5 + var11, var1, var2, var6);
      }
   }

   private static byte[] sample(KarstCaves var0, KarstCaves.Plan var1, int var2, int var3, int var4, int var5, byte[] var6) {
      if (var1.isEmpty()) {
         return var6;
      } else {
         byte[] var7 = new byte[var6.length];
         var0.edgeColumn(var1, var2, var3, var4, var5, var7);
         return var7;
      }
   }

   private static byte resolveSurfaceTheme(long var0, byte var2, int var3, int var4, int var5) {
      if (var2 != 0 && var2 != 4 && var2 != 20 && var2 != 21) {
         CaveEnvironment.MacroBiome var6 = CaveEnvironment.macroBiome(var0, var3, var5);
         if (var6.margin() >= 44.0) {
            return var2;
         } else {
            double var7 = TerrainNoise.sample(var0 ^ 5436655761378595457L, var3 + (var4 >> 2) * 3, var5 - (var4 >> 2) * 3, 22.0);
            double var9 = var6.margin() / 44.0 + 0.36 * var7;
            return var9 < 0.28 ? 0 : var2;
         }
      } else {
         return var2;
      }
   }

   private static void paintBoundary(
      ChunkAccess var0,
      MutableBlockPos var1,
      TrialCover var2,
      Mask var3,
      long var4,
      int var6,
      int var7,
      int var8,
      byte var9,
      int var10,
      double var11,
      double var13,
      CaveEnvironment.Accent var15,
      byte[] var16,
      int var17,
      List<KarstFormations.Formation> var18,
      int var19
   ) {
      int var20 = var7 - var10;
      if (canWrite(var2, var3, var6, var20, var8) && naturalRock(var0.getBlockState(var1.set(var6, var20, var8)))) {
         byte var21 = resolveSurfaceTheme(var4, var9, var6, var20, var8);
         boolean macroCavern = CaveEnvironment.macroTheme(var4, var6, var8) == 1;
         if (macroCavern && var21 != 0) {
            var21 = 1;
         }
         if (var21 != 0) {
            CavePalette var22 = CavePalette.forTheme(var21);
            boolean var23 = !macroCavern && var15.light() == 2;
            BlockState var24 = var23
               ? (var10 < 0 && var19 >= 22 ? var22.glow() : var22.fixture())
               : surfaceBlock(var0, var1, var21, var6, var20, var8, var11, var13, var10, var16, var17, var22);
            var0.setBlockState(var1.set(var6, var20, var8), var24, false);
            if (var21 != 1 && var15.light() != 0 && canWrite(var2, var3, var6, var7, var8) && var0.getBlockState(var1.set(var6, var7, var8)).isAir()) {
               var0.setBlockState(var1, var22.light(false, var23), false);
            } else if (var21 == 1) {
               // Pure Karst Cavern (replaces Sunken Dunes): long pointed stalactites & stalagmites everywhere (pillars overwrite cleanly!)
               if (var19 >= 7) {
                  placeCavernSpeleothem(var0, var1, var2, var3, var4, var6, var7, var8, var10, var19, var16, var17);
               }
            } else if (var21 == 2
               && !nearLandmark(var18, var6, var7, var8)
               && canWrite(var2, var3, var6, var7, var8)
               && var0.getBlockState(var1.set(var6, var7, var8)).isAir()) {
               long var25 = TerrainNoise.hash(var4 ^ -7046029254386353131L * var7, var6, var8);
               double var27 = TerrainNoise.unit(var25);
               boolean var29 = var24.is(Blocks.MOSS_BLOCK) || var24.is(Blocks.ROOTED_DIRT) || var24.is(Blocks.MUDDY_MANGROVE_ROOTS);
               if (var10 > 0) {
                  if (var29 && var27 < 0.045) {
                     var0.setBlockState(var1, (var27 < 0.015 ? Blocks.FLOWERING_AZALEA : Blocks.AZALEA).defaultBlockState(), false);
                  } else if (var29 && var27 < 0.14) {
                     var0.setBlockState(var1, (var27 < 0.085 ? Blocks.GRASS : Blocks.FERN).defaultBlockState(), false);
                  } else if (var29 && var27 < 0.3) {
                     var0.setBlockState(var1, Blocks.MOSS_CARPET.defaultBlockState(), false);
                  } else if (var15.relief() > 0 && !isWater(var21) && !isLava(var21)) {
                     placeRelief(var0, var1, var2, var3, var6, var7, var8, var10, var22, var15.relief(), var16, var17);
                  }
               } else if (var19 >= 8) {
                  if (var27 < 0.045) {
                     int var30 = Math.min(var19 - 3, 2 + (int)(var25 >>> 16 & 5L));
                     placeVines(var0, var1, var2, var3, var6, var7, var8, var16, var17, var30, var25);
                  } else if (var27 < 0.16) {
                     var0.setBlockState(var1, Blocks.HANGING_ROOTS.defaultBlockState(), false);
                  } else if (var15.relief() > 0) {
                     placeRelief(var0, var1, var2, var3, var6, var7, var8, var10, var22, var15.relief(), var16, var17);
                  }
               }
            } else if (var10 > 0
               && var21 == 11
               && var24.is(Blocks.MYCELIUM)
               && !nearLandmark(var18, var6, var7, var8)
               && (TerrainNoise.hash(var6 * 19L ^ var8, var7, 15143L) & 31L) == 0L
               && canWrite(var2, var3, var6, var7, var8)
               && var0.getBlockState(var1.set(var6, var7, var8)).isAir()) {
               var0.setBlockState(var1, ((var6 ^ var8) & 3) == 0 ? Blocks.WARPED_FUNGUS.defaultBlockState() : Blocks.BROWN_MUSHROOM.defaultBlockState(), false);
            } else if (var15.relief() > 0 && !isWater(var21) && !isLava(var21) && !nearLandmark(var18, var6, var7, var8)) {
               placeRelief(var0, var1, var2, var3, var6, var7, var8, var10, var22, var15.relief(), var16, var17);
            }
         }
      }
   }

   private static void placeCavernSpeleothem(
      ChunkAccess chunk,
      MutableBlockPos cursor,
      TrialCover cover,
      Mask filter,
      long seed,
      int x,
      int airY,
      int z,
      int stepDir,
      int spanHeight,
      byte[] column,
      int spanIdx
   ) {
      boolean ceiling = stepDir < 0;
      double cluster = TerrainNoise.sample(seed ^ (ceiling ? 0x5B91A2E3L : 0x7A24D19BL), x, z, 9.5);
      long h = TerrainNoise.hash(seed ^ (ceiling ? 0x2F4C81D7L : 0x6E13B509L) ^ (airY * 131L), x, z);
      double roll = TerrainNoise.unit(h);
      boolean spawn = ceiling
         ? ((cluster > -0.05 && roll < 0.30) || roll < 0.08)
         : ((cluster > 0.0 && roll < 0.20) || roll < 0.05);
      if (!spawn) {
         return;
      }

      int cap = ceiling ? Math.min(20, Math.max(2, spanHeight / 2 - 1)) : Math.min(15, Math.max(2, spanHeight / 2 - 2));
      if (cap < 2) {
         return;
      }
      double lenRoll = TerrainNoise.unit(h >>> 12);
      double scale = cluster > 0.24 ? 1.0 : 0.68;
      int want = MathCompat.clamp((int)Math.round((0.32 + 0.68 * lenRoll) * cap * scale), 2, cap);

      int actual = 0;
      for (int i = 0; i < want; i++) {
         int idx = spanIdx + stepDir * i;
         int y = airY + stepDir * i;
         if (idx < 1 || idx >= column.length - 1 || !isAir(column[idx]) || !canWrite(cover, filter, x, y, z)) {
            break;
         }
         BlockState cur = chunk.getBlockState(cursor.set(x, y, z));
         if (!cur.isAir()) {
            break;
         }
         actual = i + 1;
      }
      if (actual < 2) {
         return;
      }

      // Root support rock right behind the dripstone needle in dripstone_block
      int rootY = airY - stepDir;
      if (canWrite(cover, filter, x, rootY, z)) {
         chunk.setBlockState(cursor.set(x, rootY, z), Blocks.DRIPSTONE_BLOCK.defaultBlockState(), false);
      }

      Direction facing = ceiling ? Direction.DOWN : Direction.UP;
      BlockState baseTip = Blocks.POINTED_DRIPSTONE.defaultBlockState().setValue(PointedDripstoneBlock.TIP_DIRECTION, facing);
      for (int i = 0; i < actual; i++) {
         DripstoneThickness thick;
         if (i == actual - 1) {
            thick = DripstoneThickness.TIP;
         } else if (i == actual - 2) {
            thick = DripstoneThickness.FRUSTUM;
         } else {
            thick = i == 0 ? DripstoneThickness.BASE : DripstoneThickness.MIDDLE;
         }
         chunk.setBlockState(cursor.set(x, airY + stepDir * i, z), baseTip.setValue(PointedDripstoneBlock.THICKNESS, thick), false);
      }

      if (cluster > 0.16 && ((ceiling && actual >= 7) || (!ceiling && actual >= 6)) && ((h >>> 24) & 3L) == 0L) {
         int dir = (int)((h >>> 28) & 3L);
         int nx = x + DIR_X[dir];
         int nz = z + DIR_Z[dir];
         if ((nx & -16) == (x & -16) && (nz & -16) == (z & -16)) {
            placeAirLight(chunk, cursor, cover, filter, nx, airY + stepDir, nz, CavePalette.DESERT.lightAt(false, 10));
            if (actual >= 10) {
               placeAirLight(chunk, cursor, cover, filter, nx, airY + stepDir * (actual - 2), nz, CavePalette.DESERT.lightAt(false, 8));
            }
         }
      }
   }

   private static void placeVines(
      ChunkAccess var0, MutableBlockPos var1, TrialCover var2, Mask var3, int var4, int var5, int var6, byte[] var7, int var8, int var9, long var10
   ) {
      int var12 = 0;

      for (int var13 = 0;
         var13 < var9
            && var8 - var13 >= 1
            && isAir(var7[var8 - var13])
            && canWrite(var2, var3, var4, var5 - var13, var6)
            && var0.getBlockState(var1.set(var4, var5 - var13, var6)).isAir();
         var13++
      ) {
         var12 = var13 + 1;
      }

      for (int var16 = 0; var16 < var12; var16++) {
         boolean var14 = var16 == var12 - 1;
         BlockState var15 = (BlockState)(var14 ? Blocks.CAVE_VINES : Blocks.CAVE_VINES_PLANT)
            .defaultBlockState()
            .setValue(CaveVines.BERRIES, var14 || (var10 >>> var16 & 3L) == 0L);
         var0.setBlockState(var1.set(var4, var5 - var16, var6), var15, false);
      }
   }

   private static BlockState surfaceBlock(
      ChunkAccess var0,
      MutableBlockPos var1,
      byte var2,
      int var3,
      int var4,
      int var5,
      double var6,
      double var8,
      int var10,
      byte[] var11,
      int var12,
      CavePalette var13
   ) {
      if (var2 == 14) {
         long var22 = KarstCaves.hexAxial(var3, var5, 2.85);
         int var16 = (int)(var22 >> 32);
         int var17 = (int)var22;
         long var18 = TerrainNoise.hash(7801052708191314001L, var16, var17);
         if (var10 > 0) {
            if ((var18 & 15L) == 0L) {
               return Blocks.GILDED_BLACKSTONE.defaultBlockState();
            } else {
               return Math.floorMod(var18, 3) == 0 ? Blocks.BASALT.defaultBlockState() : Blocks.POLISHED_BASALT.defaultBlockState();
            }
         } else if (Math.floorMod(var4 + (int)(var18 & 3L), 6) == 0) {
            return Blocks.POLISHED_BASALT.defaultBlockState();
         } else {
            return switch (Math.floorMod(var18, 4)) {
               case 0 -> Blocks.BASALT.defaultBlockState();
               case 1 -> Blocks.POLISHED_BASALT.defaultBlockState();
               case 2 -> Blocks.SMOOTH_BASALT.defaultBlockState();
               default -> Blocks.BLACKSTONE.defaultBlockState();
            };
         }
      } else if (var2 == 1) {
         // Pure Karst Cavern natural rock (stone / deepslate / tuff / dripstone patches — ZERO sandstone/sand/terracotta!)
         if (var6 > 0.22) {
            return Blocks.DRIPSTONE_BLOCK.defaultBlockState();
         } else if (var6 < -0.24) {
            return Blocks.TUFF.defaultBlockState();
         } else {
            return (var4 < 0 ? Blocks.DEEPSLATE : Blocks.STONE).defaultBlockState();
         }
      } else if (var2 == 10) {
         if (var10 > 0 && var8 > 0.8) {
            return Blocks.MAGMA_BLOCK.defaultBlockState();
         } else if (var6 > 0.3) {
            return Blocks.OBSIDIAN.defaultBlockState();
         } else {
            return var6 < -0.35 && (var3 + var4 + var5 & 7) == 0 ? Blocks.CRYING_OBSIDIAN.defaultBlockState() : Blocks.BLACKSTONE.defaultBlockState();
         }
      } else if (var2 == 2) {
         if (var10 > 0) {
            if (var8 > 0.95 && (TerrainNoise.hash(var3 * 13L ^ var5, var4, 11585L) & 15L) == 0L) {
               return Blocks.VERDANT_FROGLIGHT.defaultBlockState();
            } else if (var6 < -0.34) {
               return Blocks.ROOTED_DIRT.defaultBlockState();
            } else {
               return var6 < -0.18 ? Blocks.MUDDY_MANGROVE_ROOTS.defaultBlockState() : Blocks.MOSS_BLOCK.defaultBlockState();
            }
         } else if (var8 > 0.95 && var10 < 0 && (TerrainNoise.hash(var3 * 13L ^ var5, var4, 11585L) & 15L) == 0L) {
            return Blocks.VERDANT_FROGLIGHT.defaultBlockState();
         } else if (var6 < -0.32) {
            return Blocks.ROOTED_DIRT.defaultBlockState();
         } else {
            return var6 > 0.22 ? Blocks.MOSSY_COBBLESTONE.defaultBlockState() : Blocks.MOSS_BLOCK.defaultBlockState();
         }
      } else if (var2 == 11) {
         if (var10 > 0) {
            if (var8 > 0.95 && (TerrainNoise.hash(var3 * 17L ^ var5, var4, 28441L) & 15L) == 0L) {
               return Blocks.SEA_LANTERN.defaultBlockState();
            } else if (var8 > 0.87) {
               return Blocks.LAPIS_BLOCK.defaultBlockState();
            } else {
               return var6 > -0.22 ? Blocks.MYCELIUM.defaultBlockState() : Blocks.MUD.defaultBlockState();
            }
         } else if (var8 > 0.95 && (TerrainNoise.hash(var3 * 17L ^ var5, var4, 28441L) & 15L) == 0L) {
            return Blocks.SEA_LANTERN.defaultBlockState();
         } else if (var8 > 0.87) {
            return Blocks.LAPIS_BLOCK.defaultBlockState();
         } else {
            int var14 = Math.floorMod(var4 + (int)Math.round(var6 * 3.0), 7);
            if (var14 <= 1) {
               return Blocks.BLUE_TERRACOTTA.defaultBlockState();
            } else {
               return var14 == 2 ? Blocks.CYAN_TERRACOTTA.defaultBlockState() : Blocks.MUD.defaultBlockState();
            }
         }
      } else {
         return var13.shell(var6 + (var10 == 0 ? 0.32 * Math.sin(0.24 * var4 + 4.0 * var6) : 0.0), var10 > 0);
      }
   }

   private static boolean nearLandmark(List<KarstFormations.Formation> var0, int var1, int var2, int var3) {
      for (KarstFormations.Formation var5 : var0) {
         int var6 = var5.radius() + 3;
         if (Math.abs(var5.x() - var1) <= var6 && Math.abs(var5.z() - var3) <= var6 && var2 >= var5.low() - 8 && var2 <= var5.high() + 8) {
            return true;
         }
      }

      return false;
   }

   private static void placeRelief(
      ChunkAccess var0,
      MutableBlockPos var1,
      TrialCover var2,
      Mask var3,
      int var4,
      int var5,
      int var6,
      int var7,
      CavePalette var8,
      int var9,
      byte[] var10,
      int var11
   ) {
      int var12 = var11 + var7 * (var9 + 7);
      if (var12 >= 0 && var12 < var10.length) {
         for (int var13 = 1; var13 <= var9 + 7; var13++) {
            if (!isAir(var10[var11 + var7 * var13])) {
               return;
            }
         }

         for (int var15 = 0; var15 < var9; var15++) {
            int var14 = var5 + var7 * var15;
            if (!canWrite(var2, var3, var4, var14, var6) || !var0.getBlockState(var1.set(var4, var14, var6)).isAir()) {
               break;
            }

            var0.setBlockState(var1, var8.relief(var15, var9, var7 < 0), false);
         }
      }
   }

   static boolean canWrite(TrialCover var0, Mask var1, int var2, int var3, int var4) {
      return !var0.covers(var2, var3, var4) && (var1 == null || var1.test(var2 & 15, var3, var4 & 15));
   }

   private static boolean naturalRock(BlockState var0) {
      return var0.is(Blocks.STONE)
         || var0.is(Blocks.DEEPSLATE)
         || var0.is(Blocks.TUFF)
         || var0.is(Blocks.ANDESITE)
         || var0.is(Blocks.CALCITE)
         || var0.is(Blocks.CLAY)
         || var0.is(Blocks.GRAVEL)
         || var0.is(Blocks.SMOOTH_BASALT)
         || var0.is(Blocks.BASALT)
         || var0.is(Blocks.POLISHED_BASALT);
   }

   private static boolean isAir(byte var0) {
      return var0 >= 1 && var0 <= 3;
   }

   private static boolean isWater(byte var0) {
      return var0 == 4;
   }

   private static boolean isLava(byte var0) {
      return var0 == 20 || var0 == 21;
   }
}
