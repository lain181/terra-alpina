package dev.terraalpina.minecraft;

import dev.terraalpina.terrain.ClimateEngine;
import dev.terraalpina.terrain.RegionMap;
import dev.terraalpina.terrain.RockStrata;
import dev.terraalpina.terrain.TerrainNoise;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

final class SurfaceGenerator {
   static final BlockState AIR = Blocks.AIR.defaultBlockState();
   static final BlockState WATER = Blocks.WATER.defaultBlockState();
   static final BlockState STONE = Blocks.STONE.defaultBlockState();
   static final BlockState DEEPSLATE = Blocks.DEEPSLATE.defaultBlockState();
   private static final BlockState GRAVEL = Blocks.GRAVEL.defaultBlockState();
   private static final BlockState DIRT = Blocks.DIRT.defaultBlockState();
   private static final BlockState GRASS = Blocks.GRASS_BLOCK.defaultBlockState();
   private static final BlockState COARSE_DIRT = Blocks.COARSE_DIRT.defaultBlockState();
   private static final BlockState SAND = Blocks.SAND.defaultBlockState();
   private static final BlockState SNOW = Blocks.SNOW_BLOCK.defaultBlockState();
   private static final BlockState BEDROCK = Blocks.BEDROCK.defaultBlockState();
   private static final BlockState ANDESITE = Blocks.ANDESITE.defaultBlockState();
   private static final BlockState CALCITE = Blocks.CALCITE.defaultBlockState();
   private static final BlockState TUFF = Blocks.TUFF.defaultBlockState();
   private static final BlockState DIORITE = Blocks.DIORITE.defaultBlockState();
   private static final BlockState GRANITE = Blocks.GRANITE.defaultBlockState();
   private static final BlockState CLAY = Blocks.CLAY.defaultBlockState();
   private static final BlockState COBBLED_DEEPSLATE = Blocks.COBBLED_DEEPSLATE.defaultBlockState();
   private static final BlockState COBBLESTONE = Blocks.COBBLESTONE.defaultBlockState();
   private static final BlockState PODZOL = Blocks.PODZOL.defaultBlockState();
   private static final BlockState MOSS_BLOCK = Blocks.MOSS_BLOCK.defaultBlockState();
   private static final BlockState PACKED_MUD = Blocks.PACKED_MUD.defaultBlockState();
   private static final BlockState TERRACOTTA = Blocks.TERRACOTTA.defaultBlockState();
   static final int NO_STRATA = Integer.MIN_VALUE;
   private static final int VOLUMETRIC_STRATA = 536870912;
   private static final int RUGGED_STRATA = 1073741824;

   private SurfaceGenerator() {
   }

   static int rockTop(RegionMap var0, int var1, int var2) {
      return (int)Math.floor(var0.heightAt(var1, var2));
   }

   static BlockState skin(RegionMap var0, ClimateEngine var1, long var2, int var4, int var5, int var6, int var7) {
      double var8 = TerrainNoise.sample(var2 + 617L, var4, var5, 37.0);
      double var10 = var0.slopeAt(var4, var5);
      if (var0.gradedShores()) {
         int var12 = var7 > 0 ? var7 : var0.shoreLevelAt(var4, var5);
         if (var12 > 0 && var6 <= var12 + 4) {
            int var13 = var12 - var6;
            double var14 = TerrainNoise.sample(var2 + 618L, var4, var5, 49.0) + 0.32 * var8;
            if (var13 >= -1 && var10 > 0.94 && var14 < -0.32) {
               return ANDESITE;
            }

            if (var13 <= 0) {
               double var16 = Math.clamp(0.7 + 2.3 * var14 + 0.7 * var8, -0.8, 3.4);
               return -var13 <= var16 ? SAND : GRASS;
            }

            if (var13 <= 5) {
               return var14 < -0.46 ? CLAY : SAND;
            }

            if (var13 > 24.0 + 7.0 * var8) {
               return var14 < -0.35 ? ANDESITE : TUFF;
            }

            if (var14 < -0.6 && var10 > 0.32) {
               return GRAVEL;
            }

            return var14 < -0.04 ? CLAY : SAND;
         }
      } else if (var1.layered() && var6 < 127) {
         int var34 = var7 != 0 ? var7 : var0.shoreLevelAt(var4, var5);
         if (var34 != 0 && var6 <= var34 + 2) {
            if (var1.rugged() && var7 != 0) {
               int var36 = var7 - var6;
               if (var36 > 25.0 + 8.0 * var8) {
                  return var8 > -0.3 ? TUFF : ANDESITE;
               }

               if (var36 <= 5 && var10 < 0.48 && var8 > -0.2) {
                  return SAND;
               }
            }

            if (var10 > 0.69) {
               return var8 > 0.03 ? ANDESITE : STONE;
            }

            double var37 = TerrainNoise.sample(var2 + 618L, var4, var5, 83.0);
            if (var6 >= var34 - 5 && var37 > 0.07) {
               return SAND;
            }

            if (var6 < var34 - 3 && var37 < -0.28) {
               return CLAY;
            }

            return GRAVEL;
         }
      }

      if (var7 != 0 && var6 <= var7 + 2) {
         return var8 > (var1.highlands() ? 0.28 : 0.09) ? SAND : GRAVEL;
      } else {
         double var35 = ScottishSurface.effectiveSnowLine(var1, var4, var5, var0.scottishWeightAt(var4, var5));
         if (var1.broadMassifs()) {
            double var39 = var0.curvatureAt(var4, var5);
            double var41 = var0.aspectAt(var4, var5);
            double var42 = var0.detailAt(var4, var5);
            double var20 = Math.clamp(-var39 * 28.0 - var42 * 6.0, -44.0, 82.0);
            double var22 = var35 - var20 + var41 * 22.0 + 7.0 * var8;
            double var24 = 1.36 + 0.16 * var8 + Math.clamp(-var39 * 0.38, -0.3, 0.52) + 0.62 * TerrainNoise.smooth(var35 - 20.0, var35 + 170.0, var6);
            double var26 = TerrainNoise.smooth(var22 - 7.0, var22 + 5.0, var6);
            if (var10 < var24 && var26 > 0.0) {
               double var28 = Math.clamp(
                  0.5 + 0.5 * TerrainNoise.sample(var2 + 629L, var4, var5, 11.0) + 0.12 * (TerrainNoise.unit(TerrainNoise.hash(var2 + 629L, var4, var5)) - 0.5),
                  0.0,
                  1.0
               );
               if (var6 >= var22 + 5.0 || var28 < var26 * 0.92) {
                  return SNOW;
               }
            }

            double var43 = TerrainNoise.lerp(1.06, 0.86, TerrainNoise.smooth(230.0, 340.0, var6))
               + 0.14 * var8
               + Math.clamp(-var39 * 0.14, -0.14, 0.16)
               + var41 * 0.07;
            boolean exposedAlpineCrag = var10 > var43 || var6 > var22 + 22.0;
            if (var0.gradedShores()) {
               double shelfSoil = MountainShelf.soilChance(var0, var1, var4, var5, var6, var10, var22);
               if (shelfSoil > 0.07 && 0.54 + 0.38 * var8
                     + 0.08 * (TerrainNoise.unit(TerrainNoise.hash(var2 + 7118L, var4, var5)) - 0.5) < shelfSoil) {
                  return var39 < -0.10 ? MOSS_BLOCK : GRASS;
               }
               FoothillSurface.Cover edge = FoothillSurface.cover(var2, var4, var5, var6, var22, var10, var43, var39, var41, var8, true);
               if (edge == FoothillSurface.Cover.CRAG) {
                  exposedAlpineCrag = true;
               } else if (edge != FoothillSurface.Cover.UNCHANGED) {
                  return switch (edge) {
                     case TURF -> GRASS;
                     case MOSS -> MOSS_BLOCK;
                     case THIN_SOIL -> COARSE_DIRT;
                     case TALUS -> var8 < -0.2 ? GRAVEL : COBBLESTONE;
                     default -> throw new AssertionError(edge);
                  };
               }
            }
            if (!exposedAlpineCrag) {
               double var44 = TerrainNoise.smooth(0.14, 0.34, var1.forestCover(var4, var5, var6))
                  * (1.0 - TerrainNoise.smooth(var35 - 48.0, var35 - 24.0, var6));
               double hMicro = TerrainNoise.unit(TerrainNoise.hash(var2 + 631L, var4, var5));
               double fine = 0.24 * TerrainNoise.sample(var2 + 632L, var4, var5, 9.0);
               if (var10 < 0.6 && var44 > 0.0) {
                  double podzolThresh = 0.58 - 0.34 * var44;
                  double podzolProb = TerrainNoise.smooth(podzolThresh - 0.24, podzolThresh + 0.28, var8 + fine) * 0.62;
                  if (hMicro < podzolProb) {
                     return PODZOL;
                  }

                  if (var39 < -0.18) {
                     double mossThresh = -0.34 + 0.22 * var44;
                     double mossProb = (1.0 - TerrainNoise.smooth(mossThresh - 0.26, mossThresh + 0.24, var8 + fine))
                        * TerrainNoise.smooth(-0.18, -0.38, var39) * 0.65;
                     if (hMicro < mossProb) {
                        return MOSS_BLOCK;
                     }
                  }
               }

               double var32 = TerrainNoise.smooth(var43 - 0.24, var43 - 0.04, var10);
               if (var32 > 0.0) {
                  double screeThresh = 0.36 - 0.32 * var32;
                  double screeProb = TerrainNoise.smooth(screeThresh - 0.22, screeThresh + 0.24, var8 + fine) * 0.68;
                  if (hMicro < screeProb) {
                     return var39 < -0.2 && var1.moisture(var4, var5) > 0.15 ? MOSS_BLOCK : COARSE_DIRT;
                  }
               }
               return GRASS;
            } else {
               if (var6 >= 175 && var10 >= 0.62 && var10 < 1.15 && var39 < -0.1) {
                  int var30 = RockStrata.lithologyAt(var2, var4, var5);
                  double var31 = TerrainNoise.sample(var2 + 622L, var4, var5, 68.0);
                  if (var30 == 1 && var6 >= 215 && var31 > -0.12) {
                     return var8 > 0.28 ? CALCITE : (var31 > 0.14 ? ANDESITE : (var8 < -0.25 ? GRAVEL : STONE));
                  }

                  if (var39 < -0.28 && var31 > 0.02) {
                     return var8 > 0.18 ? COBBLESTONE : (var8 < -0.2 ? GRAVEL : ANDESITE);
                  }
               }

               return STONE;
            }
         } else {
            double var38 = 1.27 + 0.25 * var8 + (var1.highlands() ? 0.43 * TerrainNoise.smooth(var35, var35 + 115.0, var6) : 0.0);
            if (var6 >= var35 + 6.0 * var8 && var10 < var38) {
               return SNOW;
            } else if (!(var10 > 0.84 + 0.16 * var8) && (!var1.highlands() || !(var6 > var35 + 18.0))) {
               double hMicro = TerrainNoise.unit(TerrainNoise.hash(var2 + 631L, var4, var5));
               double fine = 0.24 * TerrainNoise.sample(var2 + 632L, var4, var5, 9.0);
               return var10 > 0.54 && hMicro < TerrainNoise.smooth(-0.08, 0.34, var8 + fine) * 0.65 ? COARSE_DIRT : GRASS;
            } else {
               if (var1.highlands() && !var1.layered()) {
                  double var40 = TerrainNoise.sample(var2 + 620L, var4, var5, 130.0);
                  double var18 = StrictMath.sin(var6 * 0.153 + 4.0 * var40) + 0.55 * var8;
                  if (var40 > -0.13 && var18 > 0.75) {
                     return CALCITE;
                  }

                  if (var18 < -0.61) {
                     return var40 < -0.19 ? TUFF : ANDESITE;
                  }
               }

               return STONE;
            }
         }
      }
   }

   static int strataAt(RegionMap var0, ClimateEngine var1, long var2, int var4, int var5, int var6, BlockState var7) {
      if (var1.broadMassifs()) {
         double var10 = var0.slopeAt(var4, var5);
         return var6 < 110
               || var7 != STONE
                  && var7 != SNOW
                  && var7 != GRAVEL
                  && var7 != COBBLESTONE
                  && var7 != DIORITE
                  && var7 != CALCITE
                  && var7 != ANDESITE
                  && !(var10 >= 0.55)
            ? Integer.MIN_VALUE
            : 536870912 | RockStrata.volumetricKey(var2, var4, var5, var10, var0.curvatureAt(var4, var5), var0.aspectAt(var4, var5), var0.detailAt(var4, var5));
      } else if (var1.layered() && var6 >= 123 && (var7 == STONE || var7 == SNOW || !(var0.slopeAt(var4, var5) < 0.61))) {
         if (var1.rugged()) {
            return 1073741824 + RockStrata.ruggedKey(var2, var4, var5);
         } else {
            int var8 = (int)Math.floor(RockStrata.shift(var2, var4, var5));
            boolean var9 = TerrainNoise.sample(var2 + 736L, var4, var5, 760.0) > 0.07;
            return 2 * var8 + (var9 ? 1 : 0);
         }
      } else {
         return Integer.MIN_VALUE;
      }
   }

   static BlockState ground(BlockState var0, int var1, int var2, int var3, int var4, int var5) {
      if (var2 < var4 + var3) {
         return BEDROCK;
      } else if (var1 == 0) {
         return var0 == STONE && var5 != Integer.MIN_VALUE ? rock(var2, var5) : var0;
      } else if (var1 > 3 || var0 != GRASS && var0 != COARSE_DIRT && var0 != PODZOL && var0 != MOSS_BLOCK) {
         if (var1 <= 1 && var0 == SNOW) {
            return SNOW;
         } else if (var1 <= 2 && var0 == SAND) {
            return SAND;
         } else if (var1 > 2 || var0 != GRAVEL && var0 != COBBLESTONE) {
            if (var1 > 4 || var0 != ANDESITE && var0 != CALCITE && var0 != TUFF && var0 != DIORITE) {
               if (var1 <= 3 && var0 == CLAY) {
                  return CLAY;
               } else if (var5 != Integer.MIN_VALUE && var1 <= 24) {
                  return rock(var2, var5);
               } else {
                  return var2 < 0 ? DEEPSLATE : STONE;
               }
            } else {
               return var0;
            }
         } else {
            return var0;
         }
      } else {
         return DIRT;
      }
   }

   private static BlockState rock(int var0, int var1) {
      RockStrata.Material var2;
      if (var1 >= 536870912 && var1 < 1073741824) {
         var2 = RockStrata.volumetricMaterial(var0, var1 & -536870913);
      } else if (var1 >= 1073741824) {
         var2 = RockStrata.ruggedMaterial(var0, var1 - 1073741824);
      } else {
         var2 = RockStrata.material(var0, Math.floorDiv(var1, 2), (var1 & 1) != 0);
      }
      return switch (var2) {
         case STONE -> STONE;
         case ANDESITE -> ANDESITE;
         case CALCITE -> CALCITE;
         case TUFF -> TUFF;
         case DIORITE -> DIORITE;
         case GRANITE -> GRANITE;
         case DEEPSLATE -> DEEPSLATE;
         case COBBLED_DEEPSLATE -> COBBLED_DEEPSLATE;
         case PACKED_MUD -> PACKED_MUD;
         case TERRACOTTA -> TERRACOTTA;
      };
   }

   static int bedrockDepth(long var0, int var2, int var3) {
      return 1 + (int)Long.remainderUnsigned(TerrainNoise.hash(var0 + 62L, var2, var3), 5L);
   }
}
