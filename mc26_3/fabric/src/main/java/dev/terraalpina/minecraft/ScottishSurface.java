package dev.terraalpina.minecraft;

import dev.terraalpina.terrain.BiomeClimate;
import dev.terraalpina.terrain.AtlanticHighlands;
import dev.terraalpina.terrain.AtlanticReliefProfile;
import dev.terraalpina.terrain.ClimateEngine;
import dev.terraalpina.terrain.RegionMap;
import dev.terraalpina.terrain.TerrainNoise;
import dev.terraalpina.terrain.WorldHeightField;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Overhauled per-block smoothly blended geology for Scottish Highlands:
 * - Unified continuous snowline across the Alpine <-> Scotland border (zero sharp snow cuts)
 * - Fine-grained, vertically weathered Highland basalt/tuff/andesite crags (zero camo blobs)
 * - Continuous emerald-olive Highland grass with dithered damp gully moss (zero podzol blisters)
 * - Authentic Loch Etive pebbly stone shores (no bright yellow sand)
 */
final class ScottishSurface {
   private static final BlockState GRASS = Blocks.GRASS_BLOCK.defaultBlockState();
   private static final BlockState PODZOL = Blocks.PODZOL.defaultBlockState();
   private static final BlockState MOSS = Blocks.MOSS_BLOCK.defaultBlockState();
   private static final BlockState COARSE_DIRT = Blocks.COARSE_DIRT.defaultBlockState();
   private static final BlockState DIRT = Blocks.DIRT.defaultBlockState();
   private static final BlockState ROOTED_DIRT = Blocks.ROOTED_DIRT.defaultBlockState();
   private static final BlockState SAND = Blocks.SAND.defaultBlockState();
   private static final BlockState GRAVEL = Blocks.GRAVEL.defaultBlockState();
   private static final BlockState CLAY = Blocks.CLAY.defaultBlockState();
   private static final BlockState STONE = Blocks.STONE.defaultBlockState();
   private static final BlockState ANDESITE = Blocks.ANDESITE.defaultBlockState();
   private static final BlockState COBBLESTONE = Blocks.COBBLESTONE.defaultBlockState();
   private static final BlockState MOSSY_COBBLESTONE = Blocks.MOSSY_COBBLESTONE.defaultBlockState();
   private static final BlockState TUFF = Blocks.TUFF.defaultBlockState();
   private static final BlockState DEEPSLATE = Blocks.DEEPSLATE.defaultBlockState();
   private static final BlockState COBBLED_DEEPSLATE = Blocks.COBBLED_DEEPSLATE.defaultBlockState();
   private static final BlockState BLACKSTONE = Blocks.BLACKSTONE.defaultBlockState();
   private static final BlockState BASALT = Blocks.BASALT.defaultBlockState();
   private static final BlockState TERRACOTTA = Blocks.TERRACOTTA.defaultBlockState();
   private static final BlockState YELLOW_TERRACOTTA = Blocks.DYED_TERRACOTTA.yellow().defaultBlockState();
   private static final BlockState ORANGE_TERRACOTTA = Blocks.DYED_TERRACOTTA.orange().defaultBlockState();
   private static final BlockState CYAN_TERRACOTTA = Blocks.DYED_TERRACOTTA.cyan().defaultBlockState();
   private static final BlockState LIGHT_BLUE_TERRACOTTA = Blocks.DYED_TERRACOTTA.lightBlue().defaultBlockState();
   private static final BlockState BLUE_TERRACOTTA = Blocks.DYED_TERRACOTTA.blue().defaultBlockState();
   private static final BlockState WHITE_TERRACOTTA = Blocks.DYED_TERRACOTTA.white().defaultBlockState();
   private static final BlockState PRISMARINE = Blocks.PRISMARINE.defaultBlockState();
   private static final BlockState DARK_PRISMARINE = Blocks.DARK_PRISMARINE.defaultBlockState();
   private static final BlockState DRIPSTONE_BLOCK = Blocks.DRIPSTONE_BLOCK.defaultBlockState();
   private static final BlockState BONE_BLOCK = Blocks.BONE_BLOCK.defaultBlockState();
   private static final BlockState SOUL_SAND = Blocks.SOUL_SAND.defaultBlockState();
   private static final BlockState CALCITE = Blocks.CALCITE.defaultBlockState();
   private static final BlockState SMOOTH_SANDSTONE = Blocks.SMOOTH_SANDSTONE.defaultBlockState();
   private static final BlockState SANDSTONE = Blocks.SANDSTONE.defaultBlockState();
   private static final BlockState RED_SANDSTONE = Blocks.RED_SANDSTONE.defaultBlockState();
   private static final BlockState MAGMA = Blocks.MAGMA_BLOCK.defaultBlockState();
   private static final BlockState SMOOTH_BASALT = Blocks.SMOOTH_BASALT.defaultBlockState();
   private static final BlockState SNOW = Blocks.SNOW_BLOCK.defaultBlockState();
   private static final BlockState BEDROCK = Blocks.BEDROCK.defaultBlockState();
   private static final BlockState SULFUR = Blocks.SULFUR.defaultBlockState();
   private static final BlockState POLISHED_SULFUR = Blocks.POLISHED_SULFUR.defaultBlockState();
   private static final BlockState PACKED_MUD = Blocks.PACKED_MUD.defaultBlockState();
   private static final BlockState MUD = Blocks.MUD.defaultBlockState();

   private ScottishSurface() {
   }

   static double effectiveSnowLine(ClimateEngine climate, int x, int z, double sw) {
      return climate.snowLine(x, z) + 58.0 * TerrainNoise.smooth(0.12, 0.88, sw);
   }

   private static double hashUnit(long seed, int x, int y, int z) {
      long h = TerrainNoise.hash(seed ^ (y * 341873128712L), x, z);
      return TerrainNoise.unit(h);
   }

   static BlockState skin(
      RegionMap region,
      ClimateEngine climate,
      long seed,
      int x,
      int z,
      int rockTop,
      int waterTop,
      double sw,
      double vw
   ) {
      double slope = region.slopeAt(x, z);
      double curvature = region.curvatureAt(x, z);
      double aspect = region.aspectAt(x, z);
      double detail = region.detailAt(x, z);
      double n1 = TerrainNoise.sample(seed + 617L, x, z, 37.0);
      double hMicro = hashUnit(seed + 7031L, x, rockTop, z);

      // 1. Shores: Terralith/Lithosphere sulfur hot springs, Reynisfjara black basalt sea beaches/cliffs + Loch Etive pebbly inland shores
      if (region.gradedShores()) {
         int shore = waterTop > 0 ? waterTop : region.shoreLevelAt(x, z);
         if (shore > 0 && rockTop <= shore + 4) {
            double seaW = region.coastalSeaWeightAt(x, z);
            boolean oceanCoast = shore == BiomeClimate.SEA_LEVEL && seaW > 0.16;
            boolean scotCoast = region.atlanticHighlands() && sw >= vw &&
               !AtlanticHighlands.staffa(seed,x,z,seaW,slope,shore);
            boolean sulfurShore = vw > 0.35
               && shore == BiomeClimate.SULFUR_POOL_WATER
               && WorldHeightField.geothermalBasinMask(seed, x, z) > 0.14
               && WorldHeightField.riverValleyMask(seed, x, z) <= 0.001;
            double shoreScot = sw + vw + 0.22 * TerrainNoise.sample(seed + 7015L, x, z, 18.0) + 0.14 * (hMicro - 0.5);
            if (!oceanCoast && !sulfurShore && shoreScot < 0.48) {
               return SurfaceGenerator.skin(region, climate, seed, x, z, rockTop, waterTop);
            }
            int depthBelow = shore - rockTop;
            if (sulfurShore) {
               double mineralNoise = 0.55 * TerrainNoise.sample(seed + 7055L, x, z, 11.0) + 0.45 * (hMicro - 0.5);
               if (depthBelow >= 5) {
                  if (hMicro < 0.06) return MAGMA;
                  if (hMicro < 0.10) return SOUL_SAND;
                  if (mineralNoise > 0.22) return BLUE_TERRACOTTA;
                  if (mineralNoise > -0.05) return CYAN_TERRACOTTA;
                  if (mineralNoise > -0.28) return DARK_PRISMARINE;
                  return PRISMARINE;
               }
               if (depthBelow >= 3) {
                  if (hMicro < 0.05) return MAGMA;
                  if (mineralNoise > 0.16) return PRISMARINE;
                  if (mineralNoise > -0.06) return DARK_PRISMARINE;
                  if (mineralNoise > -0.24) return SULFUR;
                  return TUFF;
               }
               if (depthBelow >= 1) {
                  if (mineralNoise > 0.12) return SULFUR;
                  if (mineralNoise > -0.14) return CALCITE;
                  if (mineralNoise > -0.32) return DRIPSTONE_BLOCK;
                  return TUFF;
               }
               if (depthBelow >= -1) {
                  if (mineralNoise > 0.14) return CALCITE;
                  if (mineralNoise > -0.12) return SULFUR;
                  if (mineralNoise > -0.28) return TUFF;
                  return PACKED_MUD;
               }
               double crustProb = TerrainNoise.smooth(4.5, 0.5, -depthBelow) * 0.86;
               if (hMicro < crustProb) {
                  if (mineralNoise > 0.14) return CALCITE;
                  if (mineralNoise > -0.08) return SULFUR;
                  if (mineralNoise > -0.26) return TUFF;
                  if (mineralNoise > -0.40) return DRIPSTONE_BLOCK;
                  return MUD;
               }
               return hMicro < 0.48 ? GRASS : MOSS;
            }
            if (oceanCoast) {
               if (depthBelow >= -2 && slope > 0.72) {
                  return scotCoast ? HighlandPalette.rock(seed,x,rockTop,z,slope,hMicro,region.atlanticRelief()&&region.atlanticReliefWeight(x,z)>.24)
                     : weatheredCragBlock(seed, x, rockTop, z, slope, hMicro);
               }
               if (depthBelow <= 0) {
                  double grassReach = Math.clamp(0.6 + 1.8 * TerrainNoise.sample(seed + 7016L, x, z, 26.0) + 0.5 * (hMicro - 0.5), -0.3, 2.8);
                  if (-depthBelow > grassReach) {
                     return (curvature < -0.05 || seaW > 0.50) && hMicro < 0.52 ? MOSS : GRASS;
                  }
                  return scotCoast ? HighlandPalette.pebbles(seed,x,rockTop,z,hMicro) : blackBeachBlock(seed, x, rockTop, z, hMicro);
               }
               if (depthBelow <= 5) {
                  return scotCoast ? HighlandPalette.pebbles(seed,x,rockTop,z,hMicro) : blackBeachBlock(seed, x, rockTop, z, hMicro);
               }
               return hMicro < 0.38 ? DEEPSLATE : (hMicro < 0.70 ? GRAVEL : (hMicro < 0.88 ? TUFF : CLAY));
            }
            if (depthBelow >= -1 && slope > 0.78) {
               return scotCoast ? HighlandPalette.rock(seed,x,rockTop,z,slope,hMicro,region.atlanticRelief()&&region.atlanticReliefWeight(x,z)>.24)
                  : weatheredCragBlock(seed, x, rockTop, z, slope, hMicro);
            }
            if (depthBelow <= 0) {
               double grassReach = Math.clamp(0.45 + 1.4 * TerrainNoise.sample(seed + 7016L, x, z, 26.0) + 0.4 * (hMicro - 0.5), -0.4, 2.4);
               if (-depthBelow > grassReach) {
                  return curvature < -0.10 && hMicro < 0.35 ? MOSS : GRASS;
               }
               return (vw > sw) ? volcanicAshBlock(seed, x, rockTop, z, hMicro) : pebblyShoreBlock(seed, x, rockTop, z, hMicro);
            }
            if (depthBelow <= 4) {
               return (vw > sw) ? volcanicAshBlock(seed, x, rockTop, z, hMicro) : pebblyShoreBlock(seed, x, rockTop, z, hMicro);
            }
            return hMicro < 0.35 ? CLAY : (hMicro < 0.72 ? GRAVEL : TUFF);
         }
      } else if (waterTop > rockTop) {
         return SurfaceGenerator.skin(region, climate, seed, x, z, rockTop, waterTop);
      }

      // 2. Unified continuous snow test across Alpine <-> Scotland <-> Volcanic boundaries
      double snowLine = effectiveSnowLine(climate, x, z, Math.min(1.0, sw + vw));
      double snowShift = Math.clamp(-curvature * 28.0 - detail * 6.0, -44.0, 82.0);
      double localSnow = snowLine - snowShift + aspect * 22.0 + 7.0 * n1;
      double snowMaxSlope = 1.36 + 0.16 * n1 + Math.clamp(-curvature * 0.38, -0.3, 0.52)
         + 0.62 * TerrainNoise.smooth(snowLine - 20.0, snowLine + 170.0, rockTop);
      double snowProb = TerrainNoise.smooth(localSnow - 7.0, localSnow + 5.0, rockTop);
      if (slope < snowMaxSlope && snowProb > 0.0) {
         double snowGrain = Math.clamp(
            0.5 + 0.5 * TerrainNoise.sample(seed + 629L, x, rockTop == 0 ? 1 : z, 11.0)
            + 0.12 * (hashUnit(seed + 629L, x, 0, z) - 0.5),
            0.0,
            1.0
         );
         if (rockTop >= localSnow + 5.0 || snowGrain < snowProb * 0.92) {
            return SNOW;
         }
      }

      // 3. Per-block organic transition across boundaries below snowline (zero Alpine strip between Scotland <-> Volcanic)
      double borderDither = 0.28 * TerrainNoise.sample(seed + 7001L, x, z, 28.0)
         + 0.16 * TerrainNoise.sample(seed + 7002L, x, z, 9.0)
         + 0.12 * (hMicro - 0.5);
      double svSum = sw + vw;
      double blend = svSum + borderDither;
      if (blend < 0.48) {
         BlockState alpineSkin = SurfaceGenerator.skin(region, climate, seed, x, z, rockTop, waterTop);
         if (alpineSkin.is(Blocks.PODZOL)) {
            double keep = (1.0 - TerrainNoise.smooth(0.0, 0.35, svSum)) * 0.48;
            return hMicro < keep ? PODZOL : GRASS;
         }
         return alpineSkin;
      }

      // 3b. Icelandic Volcanic Peaks, Brooding Dark Basalt Crags & Multi-Tier Terralith Yellowstone Calderas
      double volcShare = vw / Math.max(0.001, svSum);
      if (volcShare + borderDither * 0.45 >= 0.50) {
         double basin = WorldHeightField.geothermalBasinMask(seed, x, z);
         if (basin > 0.06) {
            double pf = WorldHeightField.sulfurPoolField(seed, x, z);
            if (basin > 0.22 && rockTop <= 84 && slope < 0.60 && pf > -0.36) {
               double terraceChance = TerrainNoise.smooth(0.22, 0.54, basin)
                  * TerrainNoise.smooth(-0.36, 0.04, pf)
                  * (1.0 - TerrainNoise.smooth(81.0, 84.5, rockTop))
                  * 0.88;
               if (hMicro < terraceChance) {
                  double mineralNoise = 0.55 * TerrainNoise.sample(seed + 7057L, x, z, 13.0) + 0.45 * (hMicro - 0.5);
                  if (mineralNoise > 0.16) return CALCITE;
                  if (mineralNoise > -0.04) return SULFUR;
                  if (mineralNoise > -0.22) return TUFF;
                  if (mineralNoise > -0.36) return DRIPSTONE_BLOCK;
                  return hMicro < 0.45 ? PACKED_MUD : MUD;
               }
            }
            if (rockTop <= 114 && slope < 0.58) {
               double rockOutcrop = 0.55 * TerrainNoise.sample(seed + 7064L, x, z, 18.0) + 0.45 * (hMicro - 0.5);
               if (basin > 0.18 && slope > 0.42 && rockOutcrop > 0.22) {
                  return rockOutcrop > 0.36 ? TUFF : DRIPSTONE_BLOCK;
               }
               double turfDither = 0.20 * TerrainNoise.sample(seed + 7067L, x, z, 24.0)
                  + 0.10 * TerrainNoise.sample(seed + 7072L, x, z, 8.5);
               double calderaTurfProb = TerrainNoise.smooth(0.06, 0.44, basin + turfDither)
                  * (1.0 - TerrainNoise.smooth(0.34, 0.58, slope))
                  * (1.0 - TerrainNoise.smooth(92.0, 114.0, rockTop));
               if (hMicro < calderaTurfProb) {
                  double peatDither = (0.5 + 0.5 * TerrainNoise.sample(seed + 7065L, x, z, 28.0)) * 0.26;
                  if (hMicro < peatDither * calderaTurfProb) {
                     return hMicro < peatDither * calderaTurfProb * 0.55 ? PODZOL : COARSE_DIRT;
                  }
                  double dampMoss = (-curvature * 1.2 + 0.3 * TerrainNoise.sample(seed + 7066L, x, z, 14.0)) * 0.48;
                  return hMicro < dampMoss ? MOSS : GRASS;
               }
            }
         }
         // Green Icelandic shoulder between genuinely bare basalt walls.
         // Do not alter thermal/mineral sites or add turf to near-vertical faces.
         if(region.atlanticRelief() && basin<=.035 && region.atlanticReliefWeight(x,z)>.26
                && rockTop>=82 && slope<.74 && rockTop<localSnow-28) {
            double ledge=AtlanticHighlands.meadow(seed,x,z,rockTop,slope,curvature,localSnow);
            double rib=AtlanticReliefProfile.ribs(seed,x,z,rockTop);
            double pioneer=.63*ledge*(1-.70*rib)*(1-TerrainNoise.smooth(.45,.73,slope));
            if(hMicro<pioneer)return curvature<-.05 || n1<.10?MOSS:GRASS;
         }
         boolean exposedVolcanicCrag = slope > 0.62;
         FoothillSurface.Cover volcanicEdge = FoothillSurface.Cover.UNCHANGED;
         if (region.gradedShores() && basin <= 0.06) {
            volcanicEdge = FoothillSurface.cover(seed, x, z, rockTop, localSnow, slope, 0.62, curvature, aspect, n1, false);
            if (volcanicEdge == FoothillSurface.Cover.CRAG) {
               exposedVolcanicCrag = true;
            } else if (volcanicEdge != FoothillSurface.Cover.UNCHANGED) {
               // Moss and thin soil recolonise cooler volcanic talus, not the mineral basins.
               return switch (volcanicEdge) {
                  case TURF -> volcanicAshBlock(seed, x, rockTop, z, hMicro);
                  case MOSS -> MOSS;
                  case THIN_SOIL -> COARSE_DIRT;
                  case TALUS -> hMicro < 0.58 ? COBBLED_DEEPSLATE : TUFF;
                  default -> throw new AssertionError(volcanicEdge);
               };
            }
         }
         if (exposedVolcanicCrag) {
            if (volcanicEdge == FoothillSurface.Cover.UNCHANGED && slope < 0.80 && curvature < -0.04 && rockTop < 195 && hMicro < 0.46) {
               return (curvature < -0.10 && hMicro < 0.28) ? MOSS : GRASS;
            }
            double strata = Math.sin((rockTop + 18.0 * TerrainNoise.sample(seed + 7068L, x, z, 64.0) + 6.0 * TerrainNoise.sample(seed + 7070L, x, z, 19.0)) * 0.26);
            double rockPatch = TerrainNoise.sample(seed + 7071L, x, z, 18.0);
            double microGrain = 0.58 * TerrainNoise.sample(seed + 7069L, x, z, 5.5) + 0.42 * (hMicro - 0.5);
            double score = 0.26 * strata + 0.38 * rockPatch + 0.36 * microGrain;
            if (score > 0.42) return TUFF;
            if (score > 0.08) return BASALT;
            if (score > -0.22) return DEEPSLATE;
            if (score > -0.48) return COBBLED_DEEPSLATE;
            return BLACKSTONE;
         }
         if (rockTop >= 92) {
            double rillNoise = 0.55 * TerrainNoise.sample(seed + 7061L, x, z, 16.0)
               + 0.45 * TerrainNoise.sample(seed + 7062L, x, z, 6.5);
            double mossRidgeProb = TerrainNoise.smooth(90.0, 134.0, rockTop) * 0.80
               * (1.0 - TerrainNoise.smooth(0.24, 0.72, slope * 0.48 - rillNoise * 0.35 - curvature * 0.45));
            if (hMicro < mossRidgeProb) {
               return rillNoise < 0.25 ? MOSS : GRASS;
            }
         }
         if (curvature < -0.14 && hMicro < 0.24) {
            return MOSS;
         }
         return volcanicAshBlock(seed, x, rockTop, z, hMicro);
      }

      if (region.atlanticHighlands()) {
         return HighlandPalette.skin(region,climate,seed,x,z,rockTop,slope,curvature,aspect,localSnow,hMicro);
      }

      // 4. Steep Highland crags: fine-grained weathered rock (no cow-spot camo blobs!)
      double cliffSlopeThresh = TerrainNoise.lerp(0.68, 0.54, TerrainNoise.smooth(110.0, 210.0, rockTop))
         + 0.08 * TerrainNoise.sample(seed + 7019L, x, z, 15.0)
         + 0.06 * (hMicro - 0.5);
      if (region.gradedShores()) {
         double shelfSoil = MountainShelf.soilChance(region, climate, x, z, rockTop, slope, localSnow);
         if (shelfSoil > 0.07 && 0.54 + 0.38 * n1 + 0.08 * (hMicro - 0.5) < shelfSoil) {
            return curvature < -0.07 && hMicro < 0.48 ? MOSS : GRASS;
         }
         FoothillSurface.Cover edge = FoothillSurface.cover(seed, x, z, rockTop, localSnow, slope, cliffSlopeThresh, curvature, aspect, n1, true);
         if (edge != FoothillSurface.Cover.UNCHANGED) {
            return switch (edge) {
               case TURF -> GRASS;
               case MOSS -> MOSS;
               case THIN_SOIL -> COARSE_DIRT;
               case TALUS -> hMicro < 0.68 ? COBBLESTONE : GRAVEL;
               case CRAG -> weatheredCragBlock(seed, x, rockTop, z, slope, hMicro);
               default -> throw new AssertionError(edge);
            };
         }
      }
      if (slope > cliffSlopeThresh) {
         // Mossy turf clinging to wet gorge walls & sheltered crag ledges
         if (slope < cliffSlopeThresh + 0.28 && curvature < -0.06 && rockTop < 185 && hMicro < 0.45) {
            return MOSS;
         }
         return weatheredCragBlock(seed, x, rockTop, z, slope, hMicro);
      }

      // 5. Continuous emerald-olive Highland turf with smoothly dithered damp moss & rocky highland slabs
      double mossScore = -curvature * 1.45
         + 0.38 * TerrainNoise.sample(seed + 7023L, x, z, 22.0)
         + 0.28 * TerrainNoise.sample(seed + 7024L, x, z, 7.0);
      double mossProb = TerrainNoise.smooth(0.42, 0.94, mossScore) * 0.64;
      if (hMicro < mossProb) {
         return MOSS;
      }

      if (!region.gradedShores() && sw >= 0.72 && rockTop >= 140 && slope > 0.24) {
         double slabNoise = 0.60 * TerrainNoise.sample(seed + 7035L, x, z, 28.0)
            + 0.40 * TerrainNoise.sample(seed + 7036L, x, z, 10.0);
         double slabProb = TerrainNoise.smooth(0.24, 0.78, slabNoise) * TerrainNoise.smooth(0.26, 0.60, slope) * 0.24;
         if (hMicro < slabProb) {
            return hMicro < slabProb * 0.55 ? ANDESITE : (hMicro < slabProb * 0.82 ? STONE : COBBLESTONE);
         }
      }

      // Subtle rocky scree specks ONLY right below steep cliffs
      if (slope > cliffSlopeThresh - 0.15) {
         double screeDither = TerrainNoise.smooth(cliffSlopeThresh - 0.15, cliffSlopeThresh, slope) * 0.65
            + 0.35 * (hMicro - 0.5);
         if (screeDither > 0.56) {
            return hMicro < 0.52 ? COARSE_DIRT : ANDESITE;
         }
      }

      // Arnarstapi-style golden amber peat weave along sheer sea-cliff tops
      double seaW = region.coastalSeaWeightAt(x, z);
      if (seaW > 0.06 && seaW < 0.34 && rockTop >= 74 && rockTop <= 118 && slope < 0.55) {
         double cliffAmber = TerrainNoise.smooth(0.06, 0.16, seaW) * (1.0 - TerrainNoise.smooth(0.26, 0.34, seaW)) * 0.38;
         if (hMicro < cliffAmber) {
            return hMicro < cliffAmber * 0.55 ? PODZOL : COARSE_DIRT;
         }
      }

      // Softly feathered, stochastically dithered Highland peat moorlands woven into green turf
      double moorWeight = moorWeight(seed, x, z, rockTop);
      if (moorWeight > 0.01) {
         double fineWarp = 0.5 + 0.5 * TerrainNoise.sample(seed + 7030L, x, z, 13.0);
         double peatChance = moorWeight * (0.24 + 0.26 * fineWarp);
         if (hMicro < peatChance) {
            return hMicro < peatChance * 0.56 ? PODZOL : COARSE_DIRT;
         }
      }

      return GRASS;
   }

   static double moorWeight(long seed, int x, int z, int rockTop) {
      double moorBase = 0.65 * TerrainNoise.sample(seed + 7028L, x, z, 130.0)
         + 0.35 * TerrainNoise.sample(seed + 7029L, x, z, 38.0);
      return TerrainNoise.smooth(-0.08, 0.52, moorBase)
         * TerrainNoise.smooth(95.0, 135.0, rockTop)
         * (1.0 - TerrainNoise.smooth(205.0, 248.0, rockTop));
   }

   private static BlockState pebblyShoreBlock(long seed, int x, int y, int z, double hMicro) {
      double g = 0.50 * TerrainNoise.sample(seed + 7041L, x, z, 9.0) + 0.50 * (hMicro - 0.5);
      if (g > 0.26) return COBBLESTONE;
      if (g > 0.04) return GRAVEL;
      if (g > -0.18) return ANDESITE;
      if (g > -0.34) return MOSSY_COBBLESTONE;
      return TUFF;
   }

   private static BlockState volcanicAshBlock(long seed, int x, int y, int z, double hMicro) {
      double g = 0.45 * TerrainNoise.sample(seed + 7042L, x, z, 14.0)
         + 0.25 * TerrainNoise.sample(seed + 7043L, x, z, 5.2)
         + 0.30 * (hMicro - 0.5);
      if (g > 0.08) return BLACKSTONE;
      if (g > -0.12) return BASALT;
      if (g > -0.28) return COBBLED_DEEPSLATE;
      if (g > -0.40) return TUFF;
      return DEEPSLATE;
   }

   private static BlockState blackBeachBlock(long seed, int x, int y, int z, double hMicro) {
      return volcanicAshBlock(seed, x, y, z, hMicro);
   }

   private static BlockState weatheredCragBlock(long seed, int x, int y, int z, double slope, double hMicro) {
      // Fine-grained mottled dark volcanic stone with organic weathering (no periodic grid / checkerboard!)
      double fine = 0.46 * TerrainNoise.sample(seed + 7021L, x, z, 15.0)
         + 0.28 * TerrainNoise.sample(seed + 7022L, x, z, 5.5)
         + 0.26 * (hMicro - 0.5);
      double v = fine + 0.14 * TerrainNoise.sample(seed + 7025L, x + y * 0.35, z - y * 0.35, 19.0);

      if (v > 0.26) return SMOOTH_BASALT;
      if (v > 0.02) return TUFF;
      if (v > -0.22) return DEEPSLATE;
      if (v > -0.42) return ANDESITE;
      return hMicro < 0.35 && slope < 1.10 ? MOSSY_COBBLESTONE : STONE;
   }

   static BlockState ground(
      BlockState skin,
      int depth,
      int y,
      int rockTop,
      long seed,
      int x,
      int z,
      int bedrockDepth,
      int minY,
      int alpineStrata,
      double sw,
      double vw
   ) {
      return ground(skin,depth,y,rockTop,seed,x,z,bedrockDepth,minY,alpineStrata,sw,vw,false);
   }

   static BlockState ground(BlockState skin,int depth,int y,int rockTop,long seed,int x,int z,
      int bedrockDepth,int minY,int alpineStrata,double sw,double vw,boolean atlantic) {
      return ground(skin,depth,y,rockTop,seed,x,z,bedrockDepth,minY,alpineStrata,sw,vw,atlantic,false);
   }

   static BlockState ground(BlockState skin,int depth,int y,int rockTop,long seed,int x,int z,
      int bedrockDepth,int minY,int alpineStrata,double sw,double vw,boolean atlantic,boolean fractured) {
      double hMicro = hashUnit(seed + 7033L, x, y, z);
      double dither = 0.20 * TerrainNoise.sample(seed + 7007L, x, z, 26.0) + 0.12 * (hMicro - 0.5);
      double svSum = sw + vw;
      if (svSum + dither < 0.48) {
         return SurfaceGenerator.ground(skin, depth, y, bedrockDepth, minY, alpineStrata);
      }

      if (y < minY + bedrockDepth) {
         return BEDROCK;
      }
      if (depth == 0) {
         return skin;
      }

      if (depth <= 3 && (skin == GRASS || skin == PODZOL || skin == MOSS || skin == COARSE_DIRT)) {
         return depth == 1 && skin == MOSS ? ROOTED_DIRT : DIRT;
      }
      if (depth <= 1 && skin == SNOW) {
         return SNOW;
      }
      if (depth <= 2 && (skin == SAND || skin == GRAVEL || skin == COBBLESTONE || skin == MOSSY_COBBLESTONE || skin == BLACKSTONE || skin == BASALT || skin == SMOOTH_BASALT || skin == COBBLED_DEEPSLATE)) {
         return skin;
      }
      if (depth <= 3 && (skin == CLAY || skin == TERRACOTTA || skin == CALCITE || skin == YELLOW_TERRACOTTA || skin == ORANGE_TERRACOTTA || skin == CYAN_TERRACOTTA || skin == LIGHT_BLUE_TERRACOTTA || skin == BLUE_TERRACOTTA || skin == WHITE_TERRACOTTA || skin == SMOOTH_SANDSTONE || skin == SANDSTONE || skin == RED_SANDSTONE || skin == MAGMA || skin == PRISMARINE || skin == DARK_PRISMARINE || skin == DRIPSTONE_BLOCK || skin == BONE_BLOCK || skin == SOUL_SAND)) {
         return skin;
      }

      double volcShare = vw / Math.max(0.001, svSum);
      if (volcShare + dither * 0.45 >= 0.50 && depth <= 20) {
         return hMicro < 0.38 ? BLACKSTONE : (hMicro < 0.64 ? COBBLED_DEEPSLATE : (hMicro < 0.84 ? BASALT : DEEPSLATE));
      }

      if (depth <= 20 && rockTop >= 88) {
         return atlantic ? HighlandPalette.rock(seed,x,y,z,1.15,hMicro,fractured)
            : weatheredCragBlock(seed, x, y, z, 1.15, hMicro);
      }

      return y < 0 ? DEEPSLATE : STONE;
   }
}
