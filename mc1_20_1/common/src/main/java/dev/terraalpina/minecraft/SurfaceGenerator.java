package dev.terraalpina.minecraft;

import dev.terraalpina.terrain.MathCompat;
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
   private static final int VOLUMETRIC_STRATA = 1 << 29;
   private static final int RUGGED_STRATA = 1073741824;

   private SurfaceGenerator() {
   }

   static int rockTop(RegionMap region, int x, int z) {
      return (int)Math.floor(region.heightAt(x, z));
   }

   static BlockState skin(RegionMap map, ClimateEngine climate, long seed, int x, int z, int y, int water) {
      double variation = TerrainNoise.sample(seed + 617L, x, z, 37.0);
      double slope = map.slopeAt(x, z);
      if (map.gradedShores()) {
         int level = water > 0 ? water : map.shoreLevelAt(x, z);
         if (level > 0 && y <= level + 4) {
            int depth = level - y;
            double sediment = TerrainNoise.sample(seed + 618L, x, z, 49) + 0.32 * variation;
            if (depth >= -1 && slope > 0.94 && sediment < -0.32) return ANDESITE;
            if (depth <= 0) {
               double beachHeight = MathCompat.clamp(0.7 + 2.3 * sediment + 0.7 * variation, -0.8, 3.4);
               return -depth <= beachHeight ? SAND : GRASS;
            }
            if (depth <= 5) return sediment < -0.46 ? CLAY : SAND;
            if (depth > 24 + 7 * variation) return sediment < -0.35 ? ANDESITE : TUFF;
            if (sediment < -0.60 && slope > 0.32) return GRAVEL;
            return sediment < -0.04 ? CLAY : SAND;
         }
      } else if (climate.layered() && y < 127) {
         int shore = water != 0 ? water : map.shoreLevelAt(x, z);
         if (shore != 0 && y <= shore + 2) {
            if (climate.rugged() && water != 0) {
               int depth = water - y;
               if (depth > 25.0 + 8.0 * variation) {
                  return variation > -0.3 ? TUFF : ANDESITE;
               }

               if (depth <= 5 && slope < 0.48 && variation > -0.2) {
                  return SAND;
               }
            }

            if (slope > 0.69) {
               return variation > 0.03 ? ANDESITE : STONE;
            }

            double sediment = TerrainNoise.sample(seed + 618L, x, z, 83.0);
            if (y >= shore - 5 && sediment > 0.07) {
               return SAND;
            }

            if (y < shore - 3 && sediment < -0.28) {
               return CLAY;
            }

            return GRAVEL;
         }
      }

      if (water != 0 && y <= water + 2) {
         return variation > (climate.highlands() ? 0.28 : 0.09) ? SAND : GRAVEL;
      } else {
         double snow = climate.snowLine(x, z);
         if (climate.broadMassifs()) {
            double curvature = map.curvatureAt(x, z);
            double aspect = map.aspectAt(x, z);
            double detail = map.detailAt(x, z);

            // Realistic snow tongues filling gullies/couloirs while wind-scoured convex rock arêtes pierce through
            double gullySnowDrop = MathCompat.clamp(-curvature * 28.0 - detail * 6.0, -44.0, 82.0);
            double effectiveSnow = snow - gullySnowDrop + aspect * 22.0 + 7.0 * variation;
            double maxSnowSlope = 1.36 + 0.16 * variation
                  + MathCompat.clamp(-curvature * 0.38, -0.30, 0.52)
                  + 0.62 * TerrainNoise.smooth(snow - 20.0, snow + 170.0, y);
            double snowBlend = TerrainNoise.smooth(effectiveSnow - 7.0, effectiveSnow + 5.0, y);
            if (slope < maxSnowSlope && snowBlend > 0.0) {
               double snowDither = MathCompat.clamp(0.5 + 0.5 * TerrainNoise.sample(seed + 629L, x, z, 11.0) + 0.12 * (TerrainNoise.unit(TerrainNoise.hash(seed + 629L, x, z)) - 0.5), 0.0, 1.0);
               if (y >= effectiveSnow + 5.0 || snowDither < snowBlend * 0.92) {
                  return SNOW;
               }
            }

            double grassLimit = TerrainNoise.lerp(1.06, 0.86, TerrainNoise.smooth(230.0, 340.0, y))
                  + 0.14 * variation
                  + MathCompat.clamp(-curvature * 0.14, -0.14, 0.16)
                  + aspect * 0.07;
            if (slope > grassLimit || y > effectiveSnow + 22.0) {
               // Cohesive talus & scree aprons fanning into concave cliff bases
               if (y >= 175 && slope >= 0.62 && slope < 1.15 && curvature < -0.10) {
                  int lithology = RockStrata.lithologyAt(seed, x, z);
                  double scree = TerrainNoise.sample(seed + 622L, x, z, 68.0);
                  if (lithology == 1 && y >= 215 && scree > -0.12) {
                     return variation > 0.28 ? CALCITE : (scree > 0.14 ? ANDESITE : (variation < -0.25 ? GRAVEL : STONE));
                  }
                  if (curvature < -0.28 && scree > 0.02) {
                     return variation > 0.18 ? COBBLESTONE : (variation < -0.20 ? GRAVEL : ANDESITE);
                  }
               }
               return STONE;
            }

            double forestFloor = TerrainNoise.smooth(0.14, 0.34, climate.forestCover(x, z, y))
                  * (1.0 - TerrainNoise.smooth(snow - 48.0, snow - 24.0, y));
            if (slope < 0.60 && forestFloor > 0.0) {
               if (variation > 0.58 - 0.34 * forestFloor) {
                  return PODZOL;
               }
               if (curvature < -0.22 && variation < -0.34 + 0.22 * forestFloor) {
                  return MOSS_BLOCK;
               }
            }
            double rockyEdge = TerrainNoise.smooth(grassLimit - 0.24, grassLimit - 0.04, slope);
            if (rockyEdge > 0.0 && variation > 0.36 - 0.32 * rockyEdge) {
               return curvature < -0.20 && climate.moisture(x, z) > 0.15 ? MOSS_BLOCK : COARSE_DIRT;
            }
            return GRASS;
         }

         double snowSlope = 1.27 + 0.25 * variation + (climate.highlands() ? 0.43 * TerrainNoise.smooth(snow, snow + 115.0, y) : 0.0);
         if (y >= snow + 6.0 * variation && slope < snowSlope) {
            return SNOW;
         } else if (slope > 0.84 + 0.16 * variation || climate.highlands() && y > snow + 18.0) {
            if (climate.highlands() && !climate.layered()) {
               double rock = TerrainNoise.sample(seed + 620L, x, z, 130.0);
               double bed = StrictMath.sin(y * 0.153 + 4.0 * rock) + 0.55 * variation;
               if (rock > -0.13 && bed > 0.75) {
                  return CALCITE;
               }

               if (bed < -0.61) {
                  return rock < -0.19 ? TUFF : ANDESITE;
               }
            }

            return STONE;
         } else {
            return slope > 0.58 && variation > 0.13 ? COARSE_DIRT : GRASS;
         }
      }
   }

   static int strataAt(RegionMap map, ClimateEngine climate, long seed, int x, int z, int top, BlockState skin) {
      if (climate.broadMassifs()) {
         double slope = map.slopeAt(x, z);
         if (top >= 110 && (skin == STONE || skin == SNOW || skin == GRAVEL || skin == COBBLESTONE
               || skin == DIORITE || skin == CALCITE || skin == ANDESITE || slope >= 0.55)) {
            return VOLUMETRIC_STRATA | RockStrata.volumetricKey(seed, x, z, slope,
                  map.curvatureAt(x, z), map.aspectAt(x, z), map.detailAt(x, z));
         }
         return NO_STRATA;
      }
      if (climate.layered() && top >= 123 && (skin == STONE || skin == SNOW || !(map.slopeAt(x, z) < 0.61))) {
         if (climate.rugged()) {
            return 1073741824 + RockStrata.ruggedKey(seed, x, z);
         } else {
            int offset = (int)Math.floor(RockStrata.shift(seed, x, z));
            boolean warm = TerrainNoise.sample(seed + 736L, x, z, 760.0) > 0.07;
            return 2 * offset + (warm ? 1 : 0);
         }
      } else {
         return Integer.MIN_VALUE;
      }
   }

   static BlockState ground(BlockState skin, int depth, int y, int bedrockDepth, int minY, int strata) {
      if (y < minY + bedrockDepth) {
         return BEDROCK;
      } else if (depth == 0) {
         return skin == STONE && strata != Integer.MIN_VALUE ? rock(y, strata) : skin;
      } else if (depth > 3 || skin != GRASS && skin != COARSE_DIRT && skin != PODZOL && skin != MOSS_BLOCK) {
         if (depth <= 1 && skin == SNOW) {
            return SNOW;
         } else if (depth <= 2 && skin == SAND) {
            return SAND;
         } else if (depth <= 2 && (skin == GRAVEL || skin == COBBLESTONE)) {
            return skin;
         } else if (depth > 4 || skin != ANDESITE && skin != CALCITE && skin != TUFF && skin != DIORITE) {
            if (depth <= 3 && skin == CLAY) {
               return CLAY;
            } else if (strata != Integer.MIN_VALUE && depth <= 24) {
               return rock(y, strata);
            } else {
               return y < 0 ? DEEPSLATE : STONE;
            }
         } else {
            return skin;
         }
      } else {
         return DIRT;
      }
   }

   private static BlockState rock(int y, int strata) {
      RockStrata.Material material;
      if (strata >= VOLUMETRIC_STRATA && strata < RUGGED_STRATA) {
         material = RockStrata.volumetricMaterial(y, strata & ~VOLUMETRIC_STRATA);
      } else if (strata >= RUGGED_STRATA) {
         material = RockStrata.ruggedMaterial(y, strata - RUGGED_STRATA);
      } else {
         material = RockStrata.material(y, Math.floorDiv(strata, 2), (strata & 1) != 0);
      }

      return switch (material) {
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

   static int bedrockDepth(long seed, int x, int z) {
      return 1 + (int)Long.remainderUnsigned(TerrainNoise.hash(seed + 62L, x, z), 5L);
   }
}
