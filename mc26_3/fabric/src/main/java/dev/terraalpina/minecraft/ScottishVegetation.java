package dev.terraalpina.minecraft;

import dev.terraalpina.minecraft.tree.WoodlandTreeKeys;
import dev.terraalpina.terrain.BiomeClimate;
import dev.terraalpina.terrain.AtlanticHighlands;
import dev.terraalpina.terrain.AtlanticReliefProfile;
import dev.terraalpina.terrain.ClimateEngine;
import dev.terraalpina.terrain.OrographicClimate;
import dev.terraalpina.terrain.RegionMap;
import dev.terraalpina.terrain.TerrainNoise;
import dev.terraalpina.terrain.TreelineEcology;
import dev.terraalpina.terrain.WorldHeightField;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.PotentSulfurBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.SpeleothemBlock;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.PotentSulfurState;
import net.minecraft.world.level.block.state.properties.SpeleothemThickness;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * Refined Scottish Highlands & Fiordland vegetation and geological landmarks:
 * - Caledonian green groves in sheltered lower glens & loch edges; upper ridges stay panoramic & treeless
 * - Lush continuous emerald grass, ferns, and softly feathered sparse purple heather (zero yellow wheat / pink blotches)
 * - Grounded weathered scree boulders, Fingal's Cave basalt columns on steep loch headlands, and cliff waterfalls
 * - Unified continuous snow-layer feathering across the Alpine <-> Scotland border
 */
final class ScottishVegetation {
   private static final ResourceKey<Feature> CROWNED_PINE = feat("crowned_pine");
   private static final ResourceKey<Feature> OPEN_PINE = feat("open_pine");
   private static final ResourceKey<Feature> RIDGE_PINE = feat("ridge_pine");
   private static final ResourceKey<Feature> BENT_BIRCH = feat("bent_birch");
   private static final ResourceKey<Feature> VALLEY_BIRCH = feat("valley_birch");
   private static final ResourceKey<Feature> MEADOW_OAK = feat("meadow_oak");
   private static final ResourceKey<Feature> WINDSWEPT_CONIFER = feat("windswept_conifer");
   private static final ResourceKey<Feature> YOUNG_SPRUCE = feat("young_spruce");
   private static final ResourceKey<Feature> DENSE_SPRUCE = feat("dense_spruce");
   private static final ResourceKey<Feature> TOWER_SPRUCE = feat("tower_spruce");
   private static final ResourceKey<Feature> BRANCHED_SPRUCE = feat("branched_spruce");
   private static final ResourceKey<Feature> ALPINE_SPRUCE = feat("alpine_spruce");

   private ScottishVegetation() {
   }

   static void decorate(
      WorldGenLevel level,
      ChunkPos pos,
      AlpinaChunkGenerator gen,
      AlpinaBiomeSource.WorldTerrain world,
      RegionMap region,
      List<BoundingBox> buildings
   ) {
      long seed = world.seed();
      boolean ecosystems = world.terrain().ecosystems();
      plantHighlandTrees(level, pos, gen, world.climate(), seed, region, buildings, ecosystems, world.terrain().generation());
      plantHighlandShrubsAndBoulders(level, pos, world.climate(), seed, region, buildings, ecosystems);
      plantBasaltColumnsAndWaterfalls(level, pos, seed, region, buildings);
      plantUndergrowthAndSnow(level, pos, world.climate(), seed, region, buildings, ecosystems);
      plantGrandGeyserComplexes(level, pos, seed, region, buildings);
      plantLakeGeyserIslets(level, pos, seed, region, buildings);
      plantTerracedHotSprings(level, pos, seed, region, buildings);
   }

   private static void plantHighlandTrees(
      WorldGenLevel level,
      ChunkPos pos,
      AlpinaChunkGenerator gen,
      ClimateEngine climate,
      long seed,
      RegionMap region,
      List<BoundingBox> buildings,
      boolean ecosystems,
      int generation
   ) {
      int cell = 8;
      int cx0 = Math.floorDiv(pos.getMinBlockX(), cell);
      int cx1 = Math.floorDiv(pos.getMaxBlockX(), cell);
      int cz0 = Math.floorDiv(pos.getMinBlockZ(), cell);
      int cz1 = Math.floorDiv(pos.getMaxBlockZ(), cell);
      MutableBlockPos mpos = new MutableBlockPos();

      for (int cz = cz0; cz <= cz1; cz++) {
         for (int cx = cx0; cx <= cx1; cx++) {
            long h = TerrainNoise.hash(seed + 7201L, cx, cz);
            int x = cx * cell + 1 + (int)Long.remainderUnsigned(h, 6L);
            int z = cz * cell + 1 + (int)Long.remainderUnsigned(h >>> 16, 6L);
            if (x < pos.getMinBlockX() || x > pos.getMaxBlockX() || z < pos.getMinBlockZ() || z > pos.getMaxBlockZ()) {
               continue;
            }

            double sw = region.scottishWeightAt(x, z);
            double vw = region.volcanicWeightAt(x, z);
            boolean volcRim = vw > 0.45;
            if (!volcRim && (sw <= 0.08 || vw > 0.25)) {
               continue;
            }

            int y = SurfaceGenerator.rockTop(region, x, z) + 1;
            if (region.waterAt(x, z) >= y - 1) {
               continue;
            }
            double slope = region.slopeAt(x, z);
            if (slope > 0.74) {
               continue;
            }
            if (nearBuilding(buildings, x, y, z, 8, 30)) {
               continue;
            }

            if (volcRim) {
               double basin = WorldHeightField.geothermalBasinMask(seed, x, z);
               double unit1 = TerrainNoise.unit(TerrainNoise.hash(h, 1L, 0L));
               if (basin >= 0.06 && basin < 0.44 && y >= 82 && y <= 120 && slope < 0.46 && unit1 < 0.095) {
                  BlockPos base = new BlockPos(x, y, z);
                  if (level.ensureCanWrite(base) && isHighlandSoil(level.getBlockState(mpos.set(x, y - 1, z)))) {
                     double pick = TerrainNoise.unit(TerrainNoise.hash(h, 2L, 0L));
                     ResourceKey<Feature> treeKey = pick < 0.34 ? TOWER_SPRUCE : (pick < 0.64 ? YOUNG_SPRUCE : (pick < 0.86 ? WINDSWEPT_CONIFER : ALPINE_SPRUCE));
                     Feature f = level.registryAccess().lookupOrThrow(Registries.FEATURE)
                        .getOrThrow(WoodlandTreeKeys.forGeneration(treeKey, generation)).value();
                     f.place(level, gen, RandomSource.create(h), base);
                  }
               } else if (basin >= 0.28 && basin <= 0.64 && y >= 80 && y <= 93 && slope < 0.38
                  && unit1 >= 0.095 && unit1 < 0.133 && !nearActiveGeyser(seed, region, x, z, 9)) {
                  BlockPos base = new BlockPos(x, y, z);
                  if (level.ensureCanWrite(base)) {
                     BlockState soil = level.getBlockState(mpos.set(x, y - 1, z));
                     if (isHighlandSoil(soil) || soil.is(Blocks.CALCITE) || soil.is(Blocks.DYED_TERRACOTTA.white())
                        || soil.is(Blocks.TUFF) || soil.is(Blocks.DRIPSTONE_BLOCK)) {
                        placeDeadThermalSnag(level, base, h);
                     }
                  }
               }
               continue;
            }

            double grovePatch = 0.65 * TerrainNoise.sample(seed + 7211L, x, z, 210.0)
               + 0.35 * TerrainNoise.sample(seed + 7212L, x, z, 72.0);
            double snowLine = ScottishSurface.effectiveSnowLine(climate, x, z, sw);

            // Zone A: Rocky transitional forest on the Alpine <-> Scotland border (sw ~ 0.08..0.68)
            double transForest = TerrainNoise.smooth(0.08, 0.30, sw) * (1.0 - TerrainNoise.smooth(0.50, 0.68, sw));
            double transElevFade = 1.0 - TerrainNoise.smooth(snowLine - 58.0, snowLine - 18.0, y);
            double transSlopeFade = 1.0 - 0.55 * TerrainNoise.smooth(0.36, 0.67, slope);
            double transProb = transForest * transElevFade * transSlopeFade * (0.20 + 0.48 * TerrainNoise.smooth(-0.22, 0.36, grovePatch));

            // Zone B: Open deep Scottish rocky plains/moorlands with rare sheltered low-glen/loch trees (sw >= 0.60)
            double deepHighland = TerrainNoise.smooth(0.60, 0.78, sw);
            double deepElevFade = (y <= 118 && slope <= 0.35) ? (1.0 - TerrainNoise.smooth(86.0, 118.0, y)) : 0.0;
            int shoreLvl = region.shoreLevelAt(x, z);
            double shoreBonus = (shoreLvl > BiomeClimate.SEA_LEVEL && y <= shoreLvl + 8) ? 0.035 : 0.0;
            double deepProb = deepHighland * deepElevFade * (0.002 + 0.045 * TerrainNoise.smooth(0.45, 0.78, grovePatch) + shoreBonus);

            double sheltered = BiomeClimate.glenWoodland(seed, x, z, y, slope, snowLine);
            deepProb += 0.38 * deepHighland * sheltered;
            double seaW = region.coastalSeaWeightAt(x, z);
            if (seaW > 0.12 && seaW <= 0.50) {
               deepProb = 0.0;
            }

            double treeProb = transProb + deepProb;
            double atlasStand=0;
            if(region.atlanticRelief() && sw>.25 && vw<.28 && region.atlanticReliefWeight(x,z)>.20
                   && (shoreLvl==0 || y>shoreLvl+8) && !region.headwaterVicinityAt(x,z,2)) {
                atlasStand=AtlanticReliefProfile.woodland(seed,x,z,y,slope,region.curvatureAt(x,z),snowLine,seaW);
                treeProb=Math.max(treeProb,.62*atlasStand*TerrainNoise.smooth(.25,.68,sw));
            }
            TreelineEcology.Profile belt = null;
            boolean inland = seaW <= 0.12 && (shoreLvl == 0 || y > shoreLvl + 8);
            if (ecosystems && inland && y > snowLine - 170.0) {
               double localSnow = groundSnowLine(region, seed, x, z, snowLine);
               belt = TreelineEcology.sample(seed, x, z, y, region, localSnow);
               treeProb *= belt.treeDensity();
               // Soft groups of small trees in lee and glen openings; old exposed moors remain open.
               double brokenPatch = TerrainNoise.smooth(0.0, 0.44, grovePatch)
                  * (1.0 - TerrainNoise.smooth(0.34, 0.64, slope)) * (1.0 - 0.77 * belt.exposure());
               treeProb += 0.16 * belt.brokenStand() * brokenPatch * TerrainNoise.smooth(0.10, 0.56, sw);
            }
            boolean skerryPine = false;
            if (seaW > 0.50) {
               if(region.atlanticRelief() && atlasStand>.07 && y>=82 && y<=136 && slope<.49
                       && (shoreLvl==0 || y>shoreLvl+8)){
                  treeProb=.32*atlasStand;
                  skerryPine=true;
               } else if (y >= 67 && y <= 84 && slope < 0.42) {
                  treeProb = 0.028;
                  skerryPine = true;
               } else {
                  treeProb = 0.0;
               }
            }
            double regularRoll = TerrainNoise.unit(TerrainNoise.hash(h, 1L, 0L));
            boolean regularTree = treeProb > 0.0005 && regularRoll < treeProb;
            boolean shelfTree = false;
            if (!regularTree && region.gradedShores() && y > 105 && sw >= 0.60 && seaW <= 0.12 && slope <= 0.48) {
               double shelfRoll = TerrainNoise.unit(TerrainNoise.hash(h, 37L, 0L));
               if (shelfRoll < 0.25) {
                  double localSnow = snowLine - Math.clamp(-region.curvatureAt(x, z) * 28.0 - region.detailAt(x, z) * 6.0, -44.0, 82.0)
                     + region.aspectAt(x, z) * 22.0 + 7.0 * TerrainNoise.sample(seed + 617L, x, z, 37.0);
                  double shelfChance = MountainShelf.treeChance(region, climate, seed, x, z, y - 1, slope, localSnow);
                  shelfTree = shelfRoll < shelfChance * (belt == null ? 1.0 : belt.treeDensity());
               }
            }
            if (!regularTree && !shelfTree) {
               continue;
            }

            BlockPos base = new BlockPos(x, y, z);
            if (!level.ensureCanWrite(base)) {
               continue;
            }
            BlockState soil = level.getBlockState(mpos.set(x, y - 1, z));
            if (!isHighlandSoil(soil) || (shelfTree && !shelfRooted(level, mpos, x, y, z))) {
               continue;
            }

            double pick = TerrainNoise.unit(TerrainNoise.hash(h, 2L, 0L));
            ResourceKey<Feature> treeKey;
            if (belt != null && TerrainNoise.unit(TerrainNoise.hash(h, 1863L, 0L)) < belt.stunted()) {
               treeKey = pick < 0.58 ? YOUNG_SPRUCE : WINDSWEPT_CONIFER;
            } else if (shelfTree) {
               treeKey = pick < 0.65 ? YOUNG_SPRUCE : RIDGE_PINE;
            } else if (skerryPine) {
               treeKey = pick < 0.55 ? WINDSWEPT_CONIFER : RIDGE_PINE;
            } else if (transProb > deepProb) {
               // Boreal rocky transition forest: dark spruces & rugged pines
               if (y > 145 || slope > 0.44) {
                  if (pick < 0.28) treeKey = WINDSWEPT_CONIFER;
                  else if (pick < 0.54) treeKey = RIDGE_PINE;
                  else if (pick < 0.76) treeKey = TOWER_SPRUCE;
                  else if (pick < 0.90) treeKey = BRANCHED_SPRUCE;
                  else treeKey = BENT_BIRCH;
               } else {
                  if (pick < 0.28) treeKey = DENSE_SPRUCE;
                  else if (pick < 0.54) treeKey = TOWER_SPRUCE;
                  else if (pick < 0.74) treeKey = BRANCHED_SPRUCE;
                  else if (pick < 0.88) treeKey = CROWNED_PINE;
                  else treeKey = BENT_BIRCH;
               }
            } else if (y > 145 || slope > 0.42) {
               if (pick < 0.34) treeKey = WINDSWEPT_CONIFER;
               else if (pick < 0.62) treeKey = RIDGE_PINE;
               else if (pick < 0.80) treeKey = CROWNED_PINE;
               else if (pick < 0.90) treeKey = YOUNG_SPRUCE;
               else treeKey = BENT_BIRCH;
            } else if (y < 102 && slope < 0.30) {
               if (pick < 0.24) treeKey = MEADOW_OAK;
               else if (pick < 0.50) treeKey = BENT_BIRCH;
               else if (pick < 0.66) treeKey = VALLEY_BIRCH;
               else if (pick < 0.84) treeKey = CROWNED_PINE;
               else treeKey = OPEN_PINE;
            } else {
               if (pick < 0.36) treeKey = CROWNED_PINE;
               else if (pick < 0.66) treeKey = OPEN_PINE;
               else if (pick < 0.86) treeKey = BENT_BIRCH;
               else treeKey = YOUNG_SPRUCE;
            }

            Feature f = level.registryAccess().lookupOrThrow(Registries.FEATURE)
               .getOrThrow(WoodlandTreeKeys.forGeneration(treeKey, generation)).value();
            f.place(level, gen, RandomSource.create(h), base);
         }
      }
   }

   private static boolean shelfRooted(WorldGenLevel level, MutableBlockPos probe, int x, int y, int z) {
      // Root depth must exist in the actual, possibly already carved chunk.
      if (!rootSoil(level.getBlockState(probe.set(x, y - 2, z))) || !rootSoil(level.getBlockState(probe.set(x, y - 3, z)))) {
         return false;
      }
      for (int dy = 0; dy < 6; dy++) {
         BlockState space = level.getBlockState(probe.set(x, y + dy, z));
         if (!space.getFluidState().isEmpty() || (!space.isAir() && !space.canBeReplaced())) return false;
      }
      // Keep the sheltered lee from being inside the upslope rock wall.
      for (Direction side : Direction.Plane.HORIZONTAL) {
         BlockState space = level.getBlockState(probe.set(x + 2 * side.getStepX(), y + 4, z + 2 * side.getStepZ()));
         if (!space.getFluidState().isEmpty() || (!space.isAir() && !space.canBeReplaced())) return false;
      }
      return true;
   }

   private static boolean rootSoil(BlockState state) {
      return state.is(Blocks.DIRT) || state.is(Blocks.ROOTED_DIRT) || state.is(Blocks.COARSE_DIRT)
         || state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.PODZOL);
   }

   private static void plantHighlandShrubsAndBoulders(
      WorldGenLevel level,
      ChunkPos pos,
      ClimateEngine climate,
      long seed,
      RegionMap region,
      List<BoundingBox> buildings,
      boolean ecosystems
   ) {
      int cell = 9;
      int cx0 = Math.floorDiv(pos.getMinBlockX(), cell);
      int cx1 = Math.floorDiv(pos.getMaxBlockX(), cell);
      int cz0 = Math.floorDiv(pos.getMinBlockZ(), cell);
      int cz1 = Math.floorDiv(pos.getMaxBlockZ(), cell);
      MutableBlockPos mpos = new MutableBlockPos();

      for (int cz = cz0; cz <= cz1; cz++) {
         for (int cx = cx0; cx <= cx1; cx++) {
            long h = TerrainNoise.hash(seed + 7301L, cx, cz);
            int x = cx * cell + 2 + (int)Long.remainderUnsigned(h, 5L);
            int z = cz * cell + 2 + (int)Long.remainderUnsigned(h >>> 16, 5L);
            if (x < pos.getMinBlockX() || x > pos.getMaxBlockX() || z < pos.getMinBlockZ() || z > pos.getMaxBlockZ()) {
               continue;
            }
            double sw = region.scottishWeightAt(x, z);
            if (sw < 0.30) {
               continue;
            }
            int y = SurfaceGenerator.rockTop(region, x, z) + 1;
            if (region.waterAt(x, z) >= y - 1 || nearBuilding(buildings, x, y, z, 4, 24)) {
               continue;
            }
            double slope = region.slopeAt(x, z);
            int shore = region.shoreLevelAt(x, z);
            boolean nearShoreOrTalus = (shore > 0 && y <= shore + 6) || slope > 0.56;
            double u = TerrainNoise.unit(TerrainNoise.hash(h, 3L, 0L));

            // Natural weathered boulders concentrated near pebbly loch shores, talus aprons & rocky plains
            double deepPlain = TerrainNoise.smooth(0.65, 0.88, sw);
            double boulderProb = (nearShoreOrTalus ? 0.22 : (0.045 + 0.045 * deepPlain)) * sw;
            if (slope < 0.70 && u < boulderProb) {
               BlockState rock = (h & 1L) == 0L ? Blocks.TUFF.defaultBlockState() : Blocks.ANDESITE.defaultBlockState();
               BlockState mossy = Blocks.MOSSY_COBBLESTONE.defaultBlockState();
               for (int dz = -1; dz <= 1; dz++) {
                  for (int dx = -1; dx <= 1; dx++) {
                     int d2 = dx * dx + dz * dz;
                     if (d2 <= 1 || TerrainNoise.unit(TerrainNoise.hash(h, dx + 7L, dz + 7L)) < 0.32) {
                        int bx = x + dx;
                        int bz = z + dz;
                        int by = SurfaceGenerator.rockTop(region, bx, bz);
                        if (Math.abs(by - (y - 1)) <= 2 && region.waterAt(bx, bz) <= by) {
                           int topH = d2 == 0 ? 1 : 0;
                           for (int dy = -1; dy <= topH; dy++) {
                              mpos.set(bx, by + dy, bz);
                              if (level.ensureCanWrite(mpos)) {
                                 BlockState cur = level.getBlockState(mpos);
                                 if (dy <= 0 || cur.isAir() || cur.canBeReplaced()) {
                                    level.setBlock(mpos, (dy == topH && (h & 2L) == 0L) ? mossy : rock, 2);
                                 }
                              }
                           }
                        }
                     }
                  }
               }
            } else if (ecosystems && !nearShoreOrTalus && (shore == 0 || y > shore + 8)
               && slope < 0.48 && region.coastalSeaWeightAt(x, z) <= 0.12
               && region.volcanicWeightAt(x, z) < 0.25
               && !nearBuilding(buildings, x, y, z, 5, 24)
               && tryMontaneScrub(level, pos, climate, seed, region, x, y, z, sw, h)) {
               continue;
            } else if (slope < 0.62 && y < 142 && u >= boulderProb && u < boulderProb + 0.06 * sw) {
               // Low windswept green/heather shrub in sheltered lower glens
               mpos.set(x, y - 1, z);
               if (level.ensureCanWrite(mpos) && isHighlandSoil(level.getBlockState(mpos))) {
                  mpos.set(x, y, z);
                  if (level.getBlockState(mpos).isAir()) {
                     Block leafBlk = (h & 1L) == 0L ? Blocks.AZALEA_LEAVES : Blocks.SPRUCE_LEAVES;
                     BlockState leaves = leafBlk.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
                     level.setBlock(mpos, leaves, 2);
                     for (Direction d : Direction.Plane.HORIZONTAL) {
                        if (TerrainNoise.unit(TerrainNoise.hash(h, d.ordinal(), 9L)) < 0.42) {
                           BlockPos adj = mpos.relative(d);
                           int ay = SurfaceGenerator.rockTop(region, adj.getX(), adj.getZ()) + 1;
                           if (Math.abs(ay - y) <= 1) {
                              BlockPos ap = new BlockPos(adj.getX(), ay, adj.getZ());
                              if (level.ensureCanWrite(ap) && level.getBlockState(ap).isAir()) {
                                 level.setBlock(ap, leaves, 2);
                              }
                           }
                        }
                     }
                  }
               }
            }
         }
      }
   }

   private static double groundSnowLine(RegionMap region, long seed, int x, int z, double snowLine) {
      return groundSnowLine(snowLine, region.curvatureAt(x, z), region.aspectAt(x, z),
         region.detailAt(x, z), TerrainNoise.sample(seed + 617L, x, z, 37.0));
   }

   private static double groundSnowLine(double snowLine, double curvature, double aspect, double detail, double noise) {
      return snowLine - Math.clamp(-curvature * 28.0 - detail * 6.0, -44.0, 82.0) + aspect * 22.0 + 7.0 * noise;
   }

   private static boolean tryMontaneScrub(
      WorldGenLevel level, ChunkPos chunk, ClimateEngine climate, long seed, RegionMap region,
      int x, int y, int z, double scottish, long hash
   ) {
      double snowLine = ScottishSurface.effectiveSnowLine(climate, x, z, scottish);
      if (y <= snowLine - 150.0 || y >= snowLine + 14.0) return false;
      double localSnow = groundSnowLine(region, seed, x, z, snowLine);
      if (y >= localSnow - 19.0) return false;
      TreelineEcology.Profile belt = TreelineEcology.sample(seed, x, z, y, region, localSnow);
      // A low closed patch is not repeated as regularly spaced shrubs under tall crowns.
      double probability = belt.scrub() * (1.0 - belt.treeDensity()) * 0.60
         * TerrainNoise.smooth(0.30, 0.60, scottish);
      if (TerrainNoise.unit(TerrainNoise.hash(hash, 1867L, 0L)) >= probability) return false;

      BlockPos base = new BlockPos(x, y, z);
      if (!scrubSpace(level, chunk, base) || !isHighlandSoil(level.getBlockState(base.below()))) return false;
      // Bent stems and low tufts trail with the same prevailing flow as the tree-line profile.
      double windX = OrographicClimate.windX(seed, x, z), windZ = OrographicClimate.windZ(seed, x, z);
      Direction alongX = windX >= 0.0 ? Direction.EAST : Direction.WEST;
      Direction alongZ = windZ >= 0.0 ? Direction.SOUTH : Direction.NORTH;
      double xBias = Math.abs(windX) / (Math.abs(windX) + Math.abs(windZ));
      Direction lean = TerrainNoise.unit(TerrainNoise.hash(hash, 1883L, 0L)) < xBias ? alongX : alongZ;
      boolean dwarfBirch = TerrainNoise.unit(TerrainNoise.hash(hash, 1869L, 0L)) < belt.moisture();
      Block log = dwarfBirch ? Blocks.BIRCH_LOG : Blocks.SPRUCE_LOG;
      Block leaf = dwarfBirch ? Blocks.BIRCH_LEAVES : Blocks.SPRUCE_LEAVES;
      BlockState root = log.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y);
      BlockState tuft = leaf.defaultBlockState().setValue(LeavesBlock.DISTANCE, 1);
      BlockPos shoulder = base.above();
      BlockPos branch = shoulder.relative(lean);
      if (!scrubSpace(level, chunk, branch)) {
         lean = lean == alongX ? alongZ : alongX;
         branch = shoulder.relative(lean);
      }
      BlockPos crown = branch.above();
      if (!scrubSpace(level, chunk, shoulder) || !scrubSpace(level, chunk, branch) || !scrubSpace(level, chunk, crown)) {
         // Small one-stem form at a cliff wall or chunk edge; never leave a leaf blob without a stem.
         if (!scrubSpace(level, chunk, shoulder)) return false;
         level.setBlock(base, root, 2);
         level.setBlock(shoulder, tuft, 2);
         return true;
      }
      level.setBlock(base, root, 2);
      level.setBlock(shoulder, root, 2);
      level.setBlock(branch, root.setValue(RotatedPillarBlock.AXIS, lean.getAxis()), 2);
      level.setBlock(crown, tuft, 2);
      BlockPos wing = branch.relative((hash & 4L) == 0L ? lean.getClockWise() : lean.getCounterClockWise());
      if (scrubSpace(level, chunk, wing)) level.setBlock(wing, tuft, 2);
      BlockPos tip = branch.relative(lean);
      if (!dwarfBirch && scrubSpace(level, chunk, tip)) level.setBlock(tip, tuft, 2);
      return true;
   }

   private static boolean scrubSpace(WorldGenLevel level, ChunkPos chunk, BlockPos p) {
      // The anchor owns its entire shrub. This never introduces a cross-chunk vegetation write.
      if (p.getX() < chunk.getMinBlockX() || p.getX() > chunk.getMaxBlockX()
         || p.getZ() < chunk.getMinBlockZ() || p.getZ() > chunk.getMaxBlockZ() || !level.ensureCanWrite(p)) return false;
      return level.getBlockState(p).isAir();
   }

   private static void placeMontaneGroundcover(
      WorldGenLevel level, BlockPos at, BlockState soil, TreelineEcology.Profile belt, double roll, double choice
   ) {
      // Coherent heath/open meadow mosaics, damp fern pockets and exposed fellfield rather than
      // lower-valley tall plants everywhere. Leave space between tufts as the snowline approaches.
      double meadow = belt.meadow();
      double heath = belt.heath();
      double green = 0.10 + 0.34 * meadow + 0.10 * heath;
      double fern = belt.moisture() * (1.0 - belt.exposure()) * (soil.is(Blocks.MOSS_BLOCK) ? 0.28 : 0.16);
      double shrubby = 0.19 * heath * (1.0 - 0.58 * belt.exposure());
      double color = 0.025 * meadow * (1.0 - 0.45 * belt.exposure());
      BlockState plant;
      if (roll < fern) {
         plant = Blocks.FERN.defaultBlockState();
      } else if (roll < fern + shrubby) {
         plant = choice < 0.60 ? Blocks.BUSH.defaultBlockState()
            : Blocks.SWEET_BERRY_BUSH.defaultBlockState().setValue(SweetBerryBushBlock.AGE, 1);
      } else if (roll < fern + shrubby + color) {
         plant = (choice < 0.55 ? Blocks.OXEYE_DAISY : Blocks.CORNFLOWER).defaultBlockState();
      } else if (roll < fern + shrubby + color + green) {
         plant = (choice < 0.34 + 0.38 * belt.exposure() ? Blocks.SHORT_DRY_GRASS : Blocks.SHORT_GRASS).defaultBlockState();
      } else {
         return;
      }
      if (plant.canSurvive(level, at)) level.setBlock(at, plant, 2);
   }

   private static void plantBasaltColumnsAndWaterfalls(
      WorldGenLevel level,
      ChunkPos pos,
      long seed,
      RegionMap region,
      List<BoundingBox> buildings
   ) {
      int midX = pos.getMinBlockX() + 8;
      int midZ = pos.getMinBlockZ() + 8;
      double sw = region.atlanticHighlands() ? region.scottishWeightBeforeAtlanticAt(midX,midZ) : region.scottishWeightAt(midX, midZ);
      if (sw < 0.50) {
         return;
      }
      long h = TerrainNoise.hash(seed + 7401L, pos.x(), pos.z());
      double u = TerrainNoise.unit(h);

      // Staffa / Studlagil / Svartifoss hexagonal basalt columns on steep loch, gorge & sea-cliff headlands
      if (u < 0.34) {
         int bx = pos.getMinBlockX() + 3 + (int)Long.remainderUnsigned(h, 10L);
         int bz = pos.getMinBlockZ() + 3 + (int)Long.remainderUnsigned(h >>> 8, 10L);
         int by = SurfaceGenerator.rockTop(region, bx, bz);
         int shore = region.shoreLevelAt(bx, bz);
         double slope = region.slopeAt(bx, bz);
         if (slope > 0.82 && ((shore > 0 && by >= shore - 1 && by <= shore + 14) || slope > 1.18)
            && (!region.atlanticHighlands() || (region.waterAt(bx,bz)<=by && AtlanticHighlands.staffa(seed,bx,bz,region.coastalSeaWeightAt(bx,bz),slope,shore)))
            && !nearBuilding(buildings, bx, by, bz, 5, 20)) {
            BlockState basalt = Blocks.BASALT.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y);
            BlockState smooth = Blocks.SMOOTH_BASALT.defaultBlockState();
            BlockState moss = Blocks.MOSS_BLOCK.defaultBlockState();
            for (int dz = -1; dz <= 1; dz++) {
               for (int dx = -1; dx <= 1; dx++) {
                  int colX = bx + dx;
                  int colZ = bz + dz;
                  if(region.headwaterVicinityAt(colX,colZ,1))continue;
                  int colBase = SurfaceGenerator.rockTop(region, colX, colZ);
                  if (Math.abs(colBase - by) <= 4) {
                     int colTop = 2 + (int)Long.remainderUnsigned(TerrainNoise.hash(h, dx + 11L, dz + 11L), 5L);
                     for (int dy = -3; dy <= colTop; dy++) {
                        BlockPos p = new BlockPos(colX, colBase + dy, colZ);
                        if (level.ensureCanWrite(p)) {
                           BlockState b = dy == colTop ? (((dx + dz) & 1) == 0 ? moss : smooth) : basalt;
                           level.setBlock(p, b, 2);
                        }
                     }
                  }
               }
            }
         }
      }

      // Local rock ledges with a feeder above them. Do not seed water on arbitrary dry cliff faces.
      if (u >= 0.34 && u < 0.48) {
         int wx = pos.getMinBlockX() + 3 + (int)Long.remainderUnsigned(h >>> 4, 10L);
         int wz = pos.getMinBlockZ() + 3 + (int)Long.remainderUnsigned(h >>> 12, 10L);
         int wy = SurfaceGenerator.rockTop(region, wx, wz);
         if (!region.headwaterVicinityAt(wx,wz,7) && wy >= 74 && wy <= 225 && region.slopeAt(wx, wz) > 0.9 && region.waterAt(wx, wz) <= wy
            && !nearBuilding(buildings, wx, wy, wz, 6, 20)) {
            BlockPos lip = new BlockPos(wx, wy, wz);
            if (level.ensureCanWrite(lip)) {
               for (Direction d : Direction.Plane.HORIZONTAL) {
                  BlockPos front = lip.relative(d);
                  if (hasFallFeeder(region, seed, wx, wz, wy, d)
                     && level.ensureCanWrite(front) && level.getBlockState(front).isAir() && level.getBlockState(front.below()).isAir()) {
                     level.setBlock(lip, Blocks.WATER.defaultBlockState(), 2);
                     level.scheduleTick(lip, Blocks.WATER, 1);
                     Direction perp = d.getClockWise();
                     for (int side : new int[]{-1, 1}) {
                        BlockPos sideLip = lip.relative(perp, side);
                        BlockPos sideFront = sideLip.relative(d);
                        if (level.ensureCanWrite(sideLip) && level.ensureCanWrite(sideFront)
                           && level.getBlockState(sideFront).isAir() && level.getBlockState(sideFront.below()).isAir()
                           && !level.getBlockState(sideLip).isAir()) {
                           level.setBlock(sideLip, Blocks.WATER.defaultBlockState(), 2);
                           level.scheduleTick(sideLip, Blocks.WATER, 1);
                        }
                     }
                     break;
                  }
               }
            }
         }
      }
   }

   private static boolean hasFallFeeder(RegionMap region, long seed, int x, int z, int y, Direction out) {
      int dx = out.getStepX(), dz = out.getStepZ();
      // Water must have somewhere lower to go, not just a one-block gap in vegetation.
      if (region.heightAt(x + 4 * dx, z + 4 * dz) > y - 2.5) return false;
      int ux = x - 5 * dx, uz = z - 5 * dz;
      double upstream = region.heightAt(ux, uz);
      if (upstream < y - 2.0) return false;
      int water = region.waterAt(ux, uz);
      if (water > upstream && water >= y - 1) return true;
      // A moist concave hollow can feed a spring even when an 8-block water grid misses it.
      double banks = 0.5 * (region.heightAt(ux - 4 * dz, uz + 4 * dx)
         + region.heightAt(ux + 4 * dz, uz - 4 * dx));
      return banks - upstream > 0.30 && upstream < y + 7.0
         && BiomeClimate.moisture(seed, ux, uz) > -0.10;
   }

   private static void placeDeadThermalSnag(WorldGenLevel level, BlockPos base, long h) {
      int height = 4 + (int)Long.remainderUnsigned(h >>> 6, 6L);
      boolean mostlyPale = TerrainNoise.unit(TerrainNoise.hash(h, 11L, 0L)) < 0.62;
      BlockState sinterCollar = (h & 4L) == 0L ? Blocks.CALCITE.defaultBlockState() : Blocks.STRIPPED_PALE_OAK_LOG.defaultBlockState();
      BlockState mainTrunk = mostlyPale ? Blocks.PALE_OAK_LOG.defaultBlockState() : Blocks.SPRUCE_LOG.defaultBlockState();
      BlockState upperTrunk = Blocks.STRIPPED_PALE_OAK_LOG.defaultBlockState();
      BlockState stubFence = mostlyPale ? Blocks.PALE_OAK_FENCE.defaultBlockState() : Blocks.SPRUCE_FENCE.defaultBlockState();

      for (int dy = 0; dy < height; dy++) {
         BlockPos p = base.above(dy);
         if (!level.ensureCanWrite(p)) {
            break;
         }
         BlockState cur = level.getBlockState(p);
         if (!cur.isAir() && !cur.canBeReplaced()) {
            break;
         }
         BlockState log;
         if (dy <= 1 && (dy == 0 || (h & 8L) != 0L)) {
            log = sinterCollar;
         } else if (dy >= height - 2) {
            log = upperTrunk;
         } else {
            log = mainTrunk;
         }
         level.setBlock(p, log, 2);

         if (dy >= 2 && dy <= height - 1) {
            for (Direction d : Direction.Plane.HORIZONTAL) {
               if (TerrainNoise.unit(TerrainNoise.hash(h, dy * 13L + d.ordinal(), 29L)) < 0.24) {
                  BlockPos branch = p.relative(d);
                  if (level.ensureCanWrite(branch) && level.getBlockState(branch).isAir()) {
                     boolean logStub = height >= 6 && dy <= height - 2
                        && TerrainNoise.unit(TerrainNoise.hash(h, dy, d.ordinal() + 41L)) < 0.45;
                     BlockState bState = logStub
                        ? mainTrunk.setValue(RotatedPillarBlock.AXIS, d.getAxis())
                        : stubFence;
                     level.setBlock(branch, bState, 2);
                  }
               }
            }
         }
      }
   }

   private static long geyserCandidateXZ(long seed, int gxCell, int gzCell) {
      long h = TerrainNoise.hash(seed + 7601L, gxCell, gzCell);
      int x = gxCell * 72 + 12 + (int)Long.remainderUnsigned(h, 48L);
      int z = gzCell * 72 + 12 + (int)Long.remainderUnsigned(h >>> 16, 48L);
      return ((long)x << 32) | (z & 0xffffffffL);
   }

   private static boolean isGeyserSiteValid(long seed, RegionMap region, int x, int z, long h) {
      if (WorldHeightField.riverValleyMask(seed, x, z) > 0.04 || BiomeClimate.oceanWeight(seed, x, z) > 0.005) {
         return false;
      }
      double basin = WorldHeightField.geothermalBasinMask(seed, x, z);
      double prob = basin >= 0.52 ? 0.45 : (basin >= 0.42 ? 0.20 : 0.0);
      if (prob <= 0.0 || TerrainNoise.unit(TerrainNoise.hash(h, 3L, 0L)) >= prob) {
         return false;
      }
      if (region.volcanicWeightAt(x, z) < 0.55) {
         return false;
      }
      int rockTop = SurfaceGenerator.rockTop(region, x, z);
      if (rockTop < 79 || rockTop > 87 || region.waterAt(x, z) > rockTop || region.slopeAt(x, z) >= 0.30) {
         return false;
      }
      for (int[] d : new int[][]{{5, 0}, {-5, 0}, {0, 5}, {0, -5}}) {
         int rx = x + d[0];
         int rz = z + d[1];
         int rTop = SurfaceGenerator.rockTop(region, rx, rz);
         if (Math.abs(rTop - rockTop) > 3 || region.waterAt(rx, rz) > rTop) {
            return false;
         }
      }
      return true;
   }

   private static boolean nearActiveGeyser(long seed, RegionMap region, int x, int z, int radius) {
      int rSq = radius * radius;
      int gx0 = Math.floorDiv(x - radius, 72);
      int gx1 = Math.floorDiv(x + radius, 72);
      int gz0 = Math.floorDiv(z - radius, 72);
      int gz1 = Math.floorDiv(z + radius, 72);
      for (int gzCell = gz0; gzCell <= gz1; gzCell++) {
         for (int gxCell = gx0; gxCell <= gx1; gxCell++) {
            long packed = geyserCandidateXZ(seed, gxCell, gzCell);
            int cx = (int)(packed >> 32);
            int cz = (int)packed;
            int dx = cx - x;
            int dz = cz - z;
            if (dx * dx + dz * dz <= rSq) {
               long h = TerrainNoise.hash(seed + 7601L, gxCell, gzCell);
               if (isGeyserSiteValid(seed, region, cx, cz, h)) {
                  return true;
               }
            }
         }
      }
      return false;
   }

   private static void plantGrandGeyserComplexes(
      WorldGenLevel level,
      ChunkPos pos,
      long seed,
      RegionMap region,
      List<BoundingBox> buildings
   ) {
      int cell = 72;
      int gx0 = Math.floorDiv(pos.getMinBlockX(), cell);
      int gx1 = Math.floorDiv(pos.getMaxBlockX(), cell);
      int gz0 = Math.floorDiv(pos.getMinBlockZ(), cell);
      int gz1 = Math.floorDiv(pos.getMaxBlockZ(), cell);

      for (int gzCell = gz0; gzCell <= gz1; gzCell++) {
         for (int gxCell = gx0; gxCell <= gx1; gxCell++) {
            long packed = geyserCandidateXZ(seed, gxCell, gzCell);
            int x = (int)(packed >> 32);
            int z = (int)packed;
            if (x < pos.getMinBlockX() || x > pos.getMaxBlockX() || z < pos.getMinBlockZ() || z > pos.getMaxBlockZ()) {
               continue;
            }
            long h = TerrainNoise.hash(seed + 7601L, gxCell, gzCell);
            if (!isGeyserSiteValid(seed, region, x, z, h)) {
               continue;
            }
            int centerY = SurfaceGenerator.rockTop(region, x, z);
            if (nearBuilding(buildings, x, centerY, z, 12, 24)) {
               continue;
            }
            buildDryGrandGeyserComplex(level, region, x, centerY, z, h);
         }
      }
   }

   private static void placeSulfurSpikeColumn(WorldGenLevel level, int x, int baseY, int z, int len, boolean waterlogged) {
      int height = Math.clamp(len, 1, 3);
      BlockPos supportPos = new BlockPos(x, baseY - 1, z);
      if (!level.ensureCanWrite(supportPos) || !level.getBlockState(supportPos).isSolid()) {
         return;
      }
      for (int dy = 0; dy < height; dy++) {
         BlockPos sp = new BlockPos(x, baseY + dy, z);
         if (!level.ensureCanWrite(sp)) {
            return;
         }
         BlockState cur = level.getBlockState(sp);
         if (waterlogged ? !cur.is(Blocks.WATER) : !cur.isAir()) {
            return;
         }
      }
      for (int dy = 0; dy < height; dy++) {
         SpeleothemThickness thick;
         if (height == 1) {
            thick = SpeleothemThickness.TIP;
         } else if (height == 2) {
            thick = (dy == 0) ? SpeleothemThickness.FRUSTUM : SpeleothemThickness.TIP;
         } else {
            thick = (dy == 0) ? SpeleothemThickness.BASE : (dy == 1 ? SpeleothemThickness.FRUSTUM : SpeleothemThickness.TIP);
         }
         BlockState spike = Blocks.SULFUR_SPIKE.defaultBlockState()
            .setValue(SpeleothemBlock.TIP_DIRECTION, Direction.UP)
            .setValue(SpeleothemBlock.THICKNESS, thick)
            .setValue(SpeleothemBlock.WATERLOGGED, waterlogged);
         level.setBlock(new BlockPos(x, baseY + dy, z), spike, 2);
      }
   }

   private static void placeNativeGeyserVent(WorldGenLevel level, int x, int ventY, int z, int waterDepth, boolean continuous) {
      int depth = Math.clamp(waterDepth, 1, 3);
      BlockState tuff = Blocks.TUFF.defaultBlockState();
      BlockState basalt = Blocks.BASALT.defaultBlockState();
      BlockState water = Blocks.WATER.defaultBlockState();
      BlockState air = Blocks.AIR.defaultBlockState();

      if (continuous) {
         BlockPos lavaFloor = new BlockPos(x, ventY - 2, z);
         if (level.ensureCanWrite(lavaFloor)) {
            level.setBlock(lavaFloor, basalt, 2);
         }
         for (int[] off : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
            BlockPos wall = new BlockPos(x + off[0], ventY - 1, z + off[1]);
            if (level.ensureCanWrite(wall)) {
               level.setBlock(wall, tuff, 2);
            }
         }
      }

      BlockPos belowVent = new BlockPos(x, ventY - 1, z);
      if (level.ensureCanWrite(belowVent)) {
         level.setBlock(belowVent, continuous ? Blocks.LAVA.defaultBlockState() : Blocks.MAGMA_BLOCK.defaultBlockState(), 2);
      }

      BlockPos ventPos = new BlockPos(x, ventY, z);
      if (level.ensureCanWrite(ventPos)) {
         PotentSulfurState state = continuous ? PotentSulfurState.CONTINUOUS : PotentSulfurState.DORMANT;
         level.setBlock(ventPos, Blocks.POTENT_SULFUR.defaultBlockState().setValue(PotentSulfurBlock.STATE, state), 2);
      }

      for (int dy = 1; dy <= depth; dy++) {
         BlockPos wp = new BlockPos(x, ventY + dy, z);
         if (level.ensureCanWrite(wp)) {
            level.setBlock(wp, water, 2);
         }
      }
      for (int dy = depth + 1; dy <= depth + 4; dy++) {
         BlockPos ap = new BlockPos(x, ventY + dy, z);
         if (level.ensureCanWrite(ap) && !level.getBlockState(ap).isAir()) {
            level.setBlock(ap, air, 2);
         }
      }
   }

   private static void buildDryGrandGeyserComplex(WorldGenLevel level, RegionMap region, int cx, int centerY, int cz, long h) {
      for (int dz = -9; dz <= 9; dz += 2) {
         for (int dx = -9; dx <= 9; dx += 2) {
            if (dx * dx + dz * dz > 85) {
               continue;
            }
            int wx = cx + dx;
            int wz = cz + dz;
            int wy = SurfaceGenerator.rockTop(region, wx, wz);
            if (Math.abs(wy - centerY) > 3 || region.waterAt(wx, wz) > wy) {
               return;
            }
            if (!level.ensureCanWrite(new BlockPos(wx, centerY + 3, wz)) || !level.ensureCanWrite(new BlockPos(wx, centerY - 3, wz))) {
               return;
            }
         }
      }

      BlockState sulfur = Blocks.SULFUR.defaultBlockState();
      BlockState sulfurSlab = Blocks.SULFUR_SLAB.defaultBlockState();
      BlockState tuff = Blocks.TUFF.defaultBlockState();
      BlockState tuffSlab = Blocks.TUFF_SLAB.defaultBlockState();
      BlockState calcite = Blocks.CALCITE.defaultBlockState();
      BlockState dripstone = Blocks.DRIPSTONE_BLOCK.defaultBlockState();
      BlockState wetSulfur = Blocks.POTENT_SULFUR.defaultBlockState().setValue(PotentSulfurBlock.STATE, PotentSulfurState.WET);
      BlockState water = Blocks.WATER.defaultBlockState();
      BlockState air = Blocks.AIR.defaultBlockState();

      double moundR = 6.2 + 2.6 * TerrainNoise.unit(TerrainNoise.hash(h, 11L, 1L));
      double rot = TerrainNoise.unit(TerrainNoise.hash(h, 12L, 1L)) * Math.PI * 2.0;
      int rim = Math.min(9, (int)Math.ceil(moundR));
      int poolWaterY = centerY + 1;
      double craterR = 2.4 + 0.5 * TerrainNoise.unit(TerrainNoise.hash(h, 13L, 1L));

      // 1. Softly graded sulfur-travertine crater mound & enclosed mineral bowl
      for (int dz = -rim; dz <= rim; dz++) {
         for (int dx = -rim; dx <= rim; dx++) {
            double dist = Math.hypot(dx, dz);
            double ang = Math.atan2(dz, dx);
            double lobe = 0.86 + 0.14 * Math.sin(3.0 * ang + rot) + 0.08 * Math.cos(5.0 * ang - rot * 1.2);
            double outerBound = moundR * lobe;
            if (dist > outerBound) {
               continue;
            }
            int wx = cx + dx;
            int wz = cz + dz;
            int wy = SurfaceGenerator.rockTop(region, wx, wz);
            double u = TerrainNoise.unit(TerrainNoise.hash(h, dx * 31L + dz, 41L));

            if (dist <= craterR) {
               int floorY = dist < 1.3 ? centerY - 2 : centerY - 1;
               int minBuild = Math.min(wy - 2, centerY - 3);
               for (int y = minBuild; y <= floorY; y++) {
                  BlockPos p = new BlockPos(wx, y, wz);
                  if (level.ensureCanWrite(p)) {
                     BlockState b = (y == floorY && dist >= 1.1 && u < 0.28) ? wetSulfur
                        : (u < 0.50 ? sulfur : (u < 0.78 ? tuff : calcite));
                     level.setBlock(p, b, 2);
                  }
               }
               for (int y = floorY + 1; y <= poolWaterY; y++) {
                  BlockPos wp = new BlockPos(wx, y, wz);
                  if (level.ensureCanWrite(wp)) {
                     level.setBlock(wp, water, 2);
                  }
               }
               for (int y = poolWaterY + 1; y <= poolWaterY + 5; y++) {
                  BlockPos ap = new BlockPos(wx, y, wz);
                  if (level.ensureCanWrite(ap) && !level.getBlockState(ap).isAir()) {
                     level.setBlock(ap, air, 2);
                  }
               }
               continue;
            }

            double t = (dist - craterR) / Math.max(1.0, outerBound - craterR);
            int topY = t < 0.30 ? centerY + 2 : (t < 0.76 ? centerY + 1 : centerY);
            int minBuild = Math.min(wy - 2, centerY - 3);
            for (int y = minBuild; y <= topY; y++) {
               BlockPos p = new BlockPos(wx, y, wz);
               if (!level.ensureCanWrite(p)) {
                  continue;
               }
               BlockState b;
               if (y == topY && t > 0.76) {
                  b = u < 0.55 ? sulfurSlab : tuffSlab;
               } else if (t < 0.38) {
                  b = u < 0.44 ? sulfur : (u < 0.72 ? calcite : (u < 0.88 ? dripstone : tuff));
               } else {
                  b = u < 0.42 ? tuff : (u < 0.70 ? sulfur : (u < 0.88 ? dripstone : calcite));
               }
               level.setBlock(p, b, 2);
            }
            for (int y = topY + 1; y <= topY + 4; y++) {
               BlockPos ap = new BlockPos(wx, y, wz);
               if (level.ensureCanWrite(ap) && !level.getBlockState(ap).isAir()) {
                  level.setBlock(ap, air, 2);
               }
            }
            if (t >= 0.10 && t <= 0.48 && u > 0.84) {
               int spikeLen = u > 0.94 ? 2 : 1;
               placeSulfurSpikeColumn(level, wx, topY + 1, wz, spikeLen, false);
            }
         }
      }

      // 2. Native MC 26.3 erupting Potent Sulfur geyser vents beneath 2..3 blocks of crater water
      boolean continuousMain = TerrainNoise.unit(TerrainNoise.hash(h, 19L, 2L)) < 0.25;
      placeNativeGeyserVent(level, cx, centerY - 2, cz, 3, continuousMain);
      if (TerrainNoise.unit(TerrainNoise.hash(h, 23L, 2L)) < 0.55) {
         double satAng = rot + 1.1;
         int sx = cx + (int)Math.round(Math.cos(satAng));
         int sz = cz + (int)Math.round(Math.sin(satAng));
         if (sx != cx || sz != cz) {
            placeNativeGeyserVent(level, sx, centerY - 1, sz, 2, false);
         }
      }
   }

   private static void plantLakeGeyserIslets(
      WorldGenLevel level,
      ChunkPos pos,
      long seed,
      RegionMap region,
      List<BoundingBox> buildings
   ) {
      int cell = 64;
      int lx0 = Math.floorDiv(pos.getMinBlockX(), cell);
      int lx1 = Math.floorDiv(pos.getMaxBlockX(), cell);
      int lz0 = Math.floorDiv(pos.getMinBlockZ(), cell);
      int lz1 = Math.floorDiv(pos.getMaxBlockZ(), cell);

      for (int lzCell = lz0; lzCell <= lz1; lzCell++) {
         for (int lxCell = lx0; lxCell <= lx1; lxCell++) {
            long h = TerrainNoise.hash(seed + 7651L, lxCell, lzCell);
            int x = lxCell * cell + 10 + (int)Long.remainderUnsigned(h, 44L);
            int z = lzCell * cell + 10 + (int)Long.remainderUnsigned(h >>> 16, 44L);
            if (x < pos.getMinBlockX() || x > pos.getMaxBlockX() || z < pos.getMinBlockZ() || z > pos.getMaxBlockZ()) {
               continue;
            }
            if (TerrainNoise.unit(TerrainNoise.hash(h, 3L, 0L)) >= 0.48) {
               continue;
            }
            if (WorldHeightField.riverValleyMask(seed, x, z) > 0.04 || BiomeClimate.oceanWeight(seed, x, z) > 0.005) {
               continue;
            }
            if (region.volcanicWeightAt(x, z) < 0.55 || WorldHeightField.geothermalBasinMask(seed, x, z) < 0.44) {
               continue;
            }
            int rockTop = SurfaceGenerator.rockTop(region, x, z);
            if (region.waterAt(x, z) != BiomeClimate.SULFUR_POOL_WATER || rockTop > 75) {
               continue;
            }
            if (nearBuilding(buildings, x, BiomeClimate.SULFUR_POOL_WATER, z, 10, 24)) {
               continue;
            }
            buildLakeGeyserIslet(level, region, x, z, h);
         }
      }
   }

   private static void buildLakeGeyserIslet(WorldGenLevel level, RegionMap region, int cx, int cz, long h) {
      int waterY = BiomeClimate.SULFUR_POOL_WATER;
      for (int dz = -7; dz <= 7; dz += 2) {
         for (int dx = -7; dx <= 7; dx += 2) {
            if (dx * dx + dz * dz > 52) {
               continue;
            }
            int wx = cx + dx;
            int wz = cz + dz;
            int wy = SurfaceGenerator.rockTop(region, wx, wz);
            if (wy > 79) {
               return;
            }
            if (!level.ensureCanWrite(new BlockPos(wx, waterY + 3, wz)) || !level.ensureCanWrite(new BlockPos(wx, wy - 2, wz))) {
               return;
            }
         }
      }

      BlockState sulfur = Blocks.SULFUR.defaultBlockState();
      BlockState tuff = Blocks.TUFF.defaultBlockState();
      BlockState calcite = Blocks.CALCITE.defaultBlockState();
      BlockState dripstone = Blocks.DRIPSTONE_BLOCK.defaultBlockState();
      BlockState wetSulfur = Blocks.POTENT_SULFUR.defaultBlockState().setValue(PotentSulfurBlock.STATE, PotentSulfurState.WET);
      BlockState water = Blocks.WATER.defaultBlockState();
      BlockState air = Blocks.AIR.defaultBlockState();

      double reefR = 4.0 + 2.0 * TerrainNoise.unit(TerrainNoise.hash(h, 11L, 4L));
      double rot = TerrainNoise.unit(TerrainNoise.hash(h, 12L, 4L)) * Math.PI * 2.0;
      int rim = Math.min(7, (int)Math.ceil(reefR) + 1);

      // 1. Low semi-submerged sulfur/tuff reef ring with open central 2..3-block deep lake vent pool
      for (int dz = -rim; dz <= rim; dz++) {
         for (int dx = -rim; dx <= rim; dx++) {
            double dist = Math.hypot(dx, dz);
            double ang = Math.atan2(dz, dx);
            double lobe = 0.85 + 0.16 * Math.sin(3.0 * ang + rot) + 0.09 * Math.cos(4.0 * ang - rot);
            double bound = reefR * lobe;
            if (dist > bound + 1.0) {
               continue;
            }
            int wx = cx + dx;
            int wz = cz + dz;
            int wy = SurfaceGenerator.rockTop(region, wx, wz);
            double u = TerrainNoise.unit(TerrainNoise.hash(h, dx * 29L + dz, 44L));

            if (dist <= 2.1) {
               int floorY = dist < 1.2 ? waterY - 3 : waterY - 2;
               for (int y = Math.min(wy, waterY - 4); y <= floorY; y++) {
                  BlockPos p = new BlockPos(wx, y, wz);
                  if (level.ensureCanWrite(p)) {
                     BlockState b = (y == floorY && dist >= 1.1 && u < 0.35) ? wetSulfur : (u < 0.55 ? sulfur : tuff);
                     level.setBlock(p, b, 2);
                  }
               }
               for (int y = floorY + 1; y <= waterY; y++) {
                  BlockPos wp = new BlockPos(wx, y, wz);
                  if (level.ensureCanWrite(wp)) {
                     level.setBlock(wp, water, 2);
                  }
               }
               continue;
            }

            if (dist > bound) {
               if (region.waterAt(wx, wz) == waterY && wy <= waterY - 1 && u < 0.25) {
                  placeSulfurSpikeColumn(level, wx, wy + 1, wz, 1, true);
               }
               continue;
            }

            double t = (dist - 2.1) / Math.max(0.8, bound - 2.1);
            int topY = t < 0.55 ? waterY + 1 : waterY;
            for (int y = Math.min(wy - 1, waterY - 3); y <= topY; y++) {
               BlockPos p = new BlockPos(wx, y, wz);
               if (!level.ensureCanWrite(p)) {
                  continue;
               }
               BlockState b = (y == topY && t > 0.65 && u < 0.32) ? wetSulfur
                  : (u < 0.45 ? sulfur : (u < 0.72 ? tuff : (u < 0.88 ? calcite : dripstone)));
               level.setBlock(p, b, 2);
            }
            for (int y = topY + 1; y <= topY + 4; y++) {
               BlockPos ap = new BlockPos(wx, y, wz);
               if (level.ensureCanWrite(ap) && !level.getBlockState(ap).isAir()) {
                  level.setBlock(ap, air, 2);
               }
            }
            if (topY == waterY + 1 && u > 0.82) {
               placeSulfurSpikeColumn(level, wx, topY + 1, wz, u > 0.93 ? 2 : 1, false);
            }
         }
      }

      // 2. Native MC 26.3 lake geyser vents erupting directly from the Y=78 lake surface
      placeNativeGeyserVent(level, cx, waterY - 3, cz, 3, TerrainNoise.unit(TerrainNoise.hash(h, 21L, 4L)) < 0.30);
      int satCount = 1 + (int)Long.remainderUnsigned(h >>> 17, 2L);
      for (int i = 0; i < satCount; i++) {
         double ang = rot + i * 2.4;
         int sx = cx + (int)Math.round(Math.cos(ang) * 1.4);
         int sz = cz + (int)Math.round(Math.sin(ang) * 1.4);
         if (sx != cx || sz != cz) {
            placeNativeGeyserVent(level, sx, waterY - 2, sz, 2, false);
         }
      }
   }

   private static void plantTerracedHotSprings(
      WorldGenLevel level,
      ChunkPos pos,
      long seed,
      RegionMap region,
      List<BoundingBox> buildings
   ) {
      int cell = 40;
      int tx0 = Math.floorDiv(pos.getMinBlockX(), cell);
      int tx1 = Math.floorDiv(pos.getMaxBlockX(), cell);
      int tz0 = Math.floorDiv(pos.getMinBlockZ(), cell);
      int tz1 = Math.floorDiv(pos.getMaxBlockZ(), cell);

      for (int tzCell = tz0; tzCell <= tz1; tzCell++) {
         for (int txCell = tx0; txCell <= tx1; txCell++) {
            long h = TerrainNoise.hash(seed + 7701L, txCell, tzCell);
            int x = txCell * cell + 8 + (int)Long.remainderUnsigned(h, 24L);
            int z = tzCell * cell + 8 + (int)Long.remainderUnsigned(h >>> 16, 24L);
            if (x < pos.getMinBlockX() || x > pos.getMaxBlockX() || z < pos.getMinBlockZ() || z > pos.getMaxBlockZ()) {
               continue;
            }
            if (TerrainNoise.unit(TerrainNoise.hash(h, 3L, 0L)) >= 0.40) {
               continue;
            }
            if (WorldHeightField.riverValleyMask(seed, x, z) > 0.04 || BiomeClimate.oceanWeight(seed, x, z) > 0.005) {
               continue;
            }
            if (region.volcanicWeightAt(x, z) < 0.55 || WorldHeightField.geothermalBasinMask(seed, x, z) < 0.36) {
               continue;
            }
            int rockTop = SurfaceGenerator.rockTop(region, x, z);
            double slope = region.slopeAt(x, z);
            if (rockTop < 79 || rockTop > 87 || region.waterAt(x, z) > rockTop || slope < 0.02 || slope > 0.34) {
               continue;
            }
            if (nearBuilding(buildings, x, rockTop, z, 10, 24) || nearActiveGeyser(seed, region, x, z, 15)) {
               continue;
            }

            double rx = 3.5 + 2.3 * TerrainNoise.unit(TerrainNoise.hash(h, 5L, 1L));
            double rz = 3.0 + 2.0 * TerrainNoise.unit(TerrainNoise.hash(h, 6L, 1L));
            double rot = TerrainNoise.unit(TerrainNoise.hash(h, 7L, 1L)) * Math.PI * 2.0;
            buildSingleTravertineRimPool(level, region, x, rockTop, z, rx, rz, rot, h);

            // ~45% of pools cascade into a smaller lower downhill travertine terrace basin
            if (TerrainNoise.unit(TerrainNoise.hash(h, 9L, 1L)) < 0.45) {
               double gX = region.heightAt(x + 3, z) - region.heightAt(x - 3, z);
               double gZ = region.heightAt(x, z + 3) - region.heightAt(x, z - 3);
               double gLen = Math.hypot(gX, gZ);
               if (gLen > 0.08) {
                  int dxStep = (int)Math.round((-gX / gLen) * 5.0);
                  int dzStep = (int)Math.round((-gZ / gLen) * 5.0);
                  int sx = x + dxStep;
                  int sz = z + dzStep;
                  int stepY = SurfaceGenerator.rockTop(region, sx, sz);
                  if (stepY >= 79 && stepY <= rockTop && stepY >= rockTop - 2 && region.waterAt(sx, sz) <= stepY
                     && !nearActiveGeyser(seed, region, sx, sz, 15)) {
                     buildSingleTravertineRimPool(level, region, sx, stepY, sz, 2.5 + 1.0 * TerrainNoise.unit(h), 2.3 + 0.9 * TerrainNoise.unit(h >>> 8), rot + 0.7, h ^ 0x9E3779B97F4A7C15L);
                  }
               }
            }
         }
      }
   }

   private static void buildSingleTravertineRimPool(
      WorldGenLevel level,
      RegionMap region,
      int cx,
      int poolY,
      int cz,
      double rx,
      double rz,
      double rot,
      long h
   ) {
      int rad = Math.min(8, (int)Math.ceil(Math.max(rx, rz)) + 2);
      for (int dz = -rad; dz <= rad; dz++) {
         for (int dx = -rad; dx <= rad; dx++) {
            int wx = cx + dx;
            int wz = cz + dz;
            int wy = SurfaceGenerator.rockTop(region, wx, wz);
            if (Math.abs(wy - poolY) > 2 || region.waterAt(wx, wz) > wy) {
               return;
            }
            if (!level.ensureCanWrite(new BlockPos(wx, poolY, wz)) || !level.ensureCanWrite(new BlockPos(wx, poolY - 3, wz))) {
               return;
            }
         }
      }

      int size = rad * 2 + 1;
      boolean[][] interior = new boolean[size][size];
      boolean[][] rim = new boolean[size][size];
      double cosR = Math.cos(rot);
      double sinR = Math.sin(rot);

      for (int dz = -rad; dz <= rad; dz++) {
         for (int dx = -rad; dx <= rad; dx++) {
            double ux = (dx * cosR + dz * sinR) / rx;
            double uz = (-dx * sinR + dz * cosR) / rz;
            double ang = Math.atan2(uz, ux);
            double wob = 0.88 + 0.16 * Math.sin(3.0 * ang + rot) + 0.08 * Math.cos(4.0 * ang - rot);
            double normDist = Math.hypot(ux, uz) / wob;
            int gx = dx + rad;
            int gz = dz + rad;
            if (normDist <= 0.78) {
               interior[gz][gx] = true;
            } else if (normDist <= 1.06) {
               rim[gz][gx] = true;
            }
         }
      }

      BlockState calcite = Blocks.CALCITE.defaultBlockState();
      BlockState sulfur = Blocks.SULFUR.defaultBlockState();
      BlockState tuff = Blocks.TUFF.defaultBlockState();
      BlockState dripstone = Blocks.DRIPSTONE_BLOCK.defaultBlockState();
      BlockState wetSulfur = Blocks.POTENT_SULFUR.defaultBlockState().setValue(PotentSulfurBlock.STATE, PotentSulfurState.WET);
      BlockState dormantGeyser = Blocks.POTENT_SULFUR.defaultBlockState().setValue(PotentSulfurBlock.STATE, PotentSulfurState.DORMANT);
      BlockState magma = Blocks.MAGMA_BLOCK.defaultBlockState();
      BlockState air = Blocks.AIR.defaultBlockState();

      // 1. Place watertight native sulfur/travertine rim walls first
      for (int dz = -rad; dz <= rad; dz++) {
         for (int dx = -rad; dx <= rad; dx++) {
            int gx = dx + rad;
            int gz = dz + rad;
            if (!rim[gz][gx]) {
               continue;
            }
            int wx = cx + dx;
            int wz = cz + dz;
            int wy = SurfaceGenerator.rockTop(region, wx, wz);
            double u = TerrainNoise.unit(TerrainNoise.hash(h, dx * 23L + dz, 71L));
            int minY = Math.min(wy - 2, poolY - 4);
            int lipTop = u < 0.28 ? poolY + 1 : poolY;
            for (int y = minY; y <= lipTop; y++) {
               BlockPos p = new BlockPos(wx, y, wz);
               if (level.ensureCanWrite(p)) {
                  BlockState b = y == lipTop
                     ? (u < 0.42 ? calcite : (u < 0.74 ? sulfur : tuff))
                     : (u < 0.40 ? sulfur : (u < 0.72 ? dripstone : calcite));
                  level.setBlock(p, b, 2);
               }
            }
            for (int y = lipTop + 1; y <= poolY + 3; y++) {
               BlockPos ap = new BlockPos(wx, y, wz);
               if (level.ensureCanWrite(ap) && !level.getBlockState(ap).isAir()) {
                  level.setBlock(ap, air, 2);
               }
            }
            if (u > 0.90) {
               placeSulfurSpikeColumn(level, wx, lipTop + 1, wz, u > 0.96 ? 2 : 1, false);
            }
         }
      }

      // 2. Excavate interior & fill WATER strictly only where all 4 horizontal neighbors are enclosed
      for (int dz = -rad; dz <= rad; dz++) {
         for (int dx = -rad; dx <= rad; dx++) {
            int gx = dx + rad;
            int gz = dz + rad;
            if (!interior[gz][gx]) {
               continue;
            }
            int wx = cx + dx;
            int wz = cz + dz;
            double centerDist = Math.hypot(dx, dz);
            int depth = centerDist < 1.3 ? 3 : 2;
            int floorY = poolY - depth;
            double u = TerrainNoise.unit(TerrainNoise.hash(h, dx * 43L + dz, 81L));

            boolean enclosed = true;
            for (int[] off : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
               int nx = gx + off[0];
               int nz = gz + off[1];
               if (nx < 0 || nx >= size || nz < 0 || nz >= size) {
                  enclosed = false;
                  break;
               }
               if (!interior[nz][nx]) {
                  if (!rim[nz][nx]) {
                     enclosed = false;
                     break;
                  }
                  for (int cy = floorY + 1; cy <= poolY; cy++) {
                     BlockPos rChk = new BlockPos(wx + off[0], cy, wz + off[1]);
                     if (!level.ensureCanWrite(rChk) || level.getBlockState(rChk).isAir()) {
                        enclosed = false;
                        break;
                     }
                  }
                  if (!enclosed) {
                     break;
                  }
               }
            }

            if (enclosed && dx == 0 && dz == 0 && TerrainNoise.unit(TerrainNoise.hash(h, 88L, 1L)) < 0.65) {
               BlockPos under = new BlockPos(wx, floorY - 1, wz);
               BlockPos fp = new BlockPos(wx, floorY, wz);
               if (level.ensureCanWrite(under)) level.setBlock(under, magma, 2);
               if (level.ensureCanWrite(fp)) level.setBlock(fp, dormantGeyser, 2);
            } else if (enclosed && centerDist < 1.8 && u < 0.34) {
               BlockPos under = new BlockPos(wx, floorY - 1, wz);
               BlockPos fp = new BlockPos(wx, floorY, wz);
               if (level.ensureCanWrite(under)) level.setBlock(under, sulfur, 2);
               if (level.ensureCanWrite(fp)) level.setBlock(fp, wetSulfur, 2);
            } else {
               BlockState floorBlock = u < 0.45 ? sulfur : (u < 0.72 ? tuff : (u < 0.90 ? calcite : dripstone));
               BlockPos fp = new BlockPos(wx, floorY, wz);
               if (level.ensureCanWrite(fp)) {
                  level.setBlock(fp, floorBlock, 2);
               }
            }

            if (enclosed) {
               for (int y = floorY + 1; y <= poolY; y++) {
                  BlockPos wp = new BlockPos(wx, y, wz);
                  if (level.ensureCanWrite(wp)) {
                     level.setBlock(wp, Blocks.WATER.defaultBlockState(), 2);
                  }
               }
            }
            for (int y = poolY + 1; y <= poolY + 3; y++) {
               BlockPos ap = new BlockPos(wx, y, wz);
               if (level.ensureCanWrite(ap) && !level.getBlockState(ap).isAir()) {
                  level.setBlock(ap, air, 2);
               }
            }
         }
      }
   }

   private static void plantUndergrowthAndSnow(
      WorldGenLevel level,
      ChunkPos pos,
      ClimateEngine climate,
      long seed,
      RegionMap region,
      List<BoundingBox> buildings,
      boolean ecosystems
   ) {
      MutableBlockPos mpos = new MutableBlockPos();
      MutableBlockPos belowPos = new MutableBlockPos();
      MutableBlockPos abovePos = new MutableBlockPos();

      for (int z = pos.getMinBlockZ(); z <= pos.getMaxBlockZ(); z++) {
         for (int x = pos.getMinBlockX(); x <= pos.getMaxBlockX(); x++) {
            double sw = region.scottishWeightAt(x, z);
            double vw = region.volcanicWeightAt(x, z);
            double combW = sw + vw;
            if (combW <= 0.05) {
               continue;
            }
            double dither = 0.14 * TerrainNoise.sample(seed + 7501L, x, z, 24.0);
            if (combW + dither < 0.45) {
               continue;
            }

            int rock = SurfaceGenerator.rockTop(region, x, z);
            int water = region.waterAt(x, z);
            int y = rock + 1;
            if (water > rock || nearBuilding(buildings, x, y, z, 1, 20)) {
               continue;
            }
            if (!level.ensureCanWrite(mpos.set(x, y, z)) || !level.getBlockState(mpos).isAir()) {
               continue;
            }

            BlockState floor = level.getBlockState(belowPos.set(x, rock, z));
            long h = TerrainNoise.hash(seed + 7511L, x, z);
            double u = TerrainNoise.unit(h);
            double v = TerrainNoise.unit(TerrainNoise.hash(h, 2L, 0L));

            // Unified smooth snow-layer dusting matching ScottishSurface.effectiveSnowLine
            double snowLine = ScottishSurface.effectiveSnowLine(climate, x, z, Math.min(1.0, sw + vw));
            double curv = region.curvatureAt(x, z);
            double aspect = region.aspectAt(x, z);
            double detail = region.detailAt(x, z);
            double n1 = TerrainNoise.sample(seed + 617L, x, z, 37.0);
            double localSnow = groundSnowLine(snowLine, curv, aspect, detail, n1);
            if (y >= localSnow - 18.0 && y <= localSnow + 8.0 && region.slopeAt(x, z) < 1.3 && isSnowHoldable(floor)) {
               double fade = TerrainNoise.smooth(localSnow - 18.0, localSnow + 1.0, y);
               double chance = fade * (curv < 0.0 ? 0.94 : 0.72);
               if (u < chance) {
                  int layers = Math.clamp((long)(1 + (int)Math.floor(fade * 5.0 * (0.55 + 0.45 * v))), 1, 6);
                  BlockState snowState = Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, layers);
                  if (snowState.canSurvive(level, mpos)) {
                     level.setBlock(mpos, snowState, 2);
                     continue;
                  }
               }
            }

            if (y >= localSnow - 1.0 || !isHighlandSoil(floor)) {
               continue;
            }

            if (ecosystems && sw >= 0.38 && vw < 0.25 && y > localSnow - 164.0
               && region.coastalSeaWeightAt(x, z) <= 0.12 && region.slopeAt(x, z) < 0.65) {
               int ecotoneShore = region.shoreLevelAt(x, z);
               if (ecotoneShore == 0 || rock > ecotoneShore + 8) {
                  TreelineEcology.Profile belt = TreelineEcology.sample(seed, x, z, y, region, localSnow);
                  if (TerrainNoise.unit(TerrainNoise.hash(h, 1871L, 0L)) < belt.groundMix()) {
                     placeMontaneGroundcover(level, mpos, floor, belt, u, v);
                     continue;
                  }
               }
            }

            // Scotland's rough grass glens and low heather moors: the same
            // spatial patch field controls the turf and plant community.
            int atlanticShore = region.atlanticHighlands() ? region.shoreLevelAt(x,z) : 0;
            if (region.atlanticHighlands() && sw>=.34 && sw>vw && y<localSnow-34
                  && region.slopeAt(x,z)<.69 && (atlanticShore==0 || rock>atlanticShore+6)
                  && !region.headwaterVicinityAt(x,z,1)) {
               placeAtlanticGroundcover(level,mpos,abovePos,seed,region,x,y,z,floor,localSnow,u,v);
               continue;
            }

            if (floor.is(Blocks.MOSS_BLOCK)) {
               if (u < 0.34) {
                  level.setBlock(mpos, Blocks.FERN.defaultBlockState(), 2);
               } else if (u < 0.46 && level.getBlockState(abovePos.set(x, y + 1, z)).isAir()) {
                  DoublePlantBlock.placeAt(level, Blocks.LARGE_FERN.defaultBlockState(), mpos, 2);
               } else if (u < 0.62) {
                  level.setBlock(mpos, Blocks.SHORT_GRASS.defaultBlockState(), 2);
               } else if (u < 0.66) {
                  level.setBlock(mpos, (v < 0.65 ? Blocks.BROWN_MUSHROOM : Blocks.RED_MUSHROOM).defaultBlockState(), 2);
               }
               continue;
            }

            if (vw > 0.45 && vw >= sw) {
               double basin = WorldHeightField.geothermalBasinMask(seed, x, z);
               if (basin > 0.14 && (floor.is(Blocks.GRASS_BLOCK) || floor.is(Blocks.MOSS_BLOCK) || floor.is(Blocks.PODZOL) || floor.is(Blocks.COARSE_DIRT))) {
                  if (u < 0.22) {
                     BlockState dry = Blocks.SHORT_DRY_GRASS.defaultBlockState();
                     if (dry.canSurvive(level, mpos)) level.setBlock(mpos, dry, 2);
                  } else if (u < 0.30) {
                     BlockState tallDry = Blocks.TALL_DRY_GRASS.defaultBlockState();
                     if (tallDry.canSurvive(level, mpos)) level.setBlock(mpos, tallDry, 2);
                  } else if (u < 0.48) {
                     level.setBlock(mpos, Blocks.SHORT_GRASS.defaultBlockState(), 2);
                  } else if (u < 0.56) {
                     level.setBlock(mpos, Blocks.FERN.defaultBlockState(), 2);
                  } else if (u < 0.59 && floor.is(Blocks.COARSE_DIRT)) {
                     level.setBlock(mpos, Blocks.SWEET_BERRY_BUSH.defaultBlockState().setValue(SweetBerryBushBlock.AGE, 2), 2);
                  } else if (u < 0.61) {
                     level.setBlock(mpos, Blocks.DANDELION.defaultBlockState(), 2);
                  }
               } else if (floor.is(Blocks.MOSS_BLOCK) || floor.is(Blocks.GRASS_BLOCK)) {
                  if (u < 0.18) {
                     BlockState tuft = (v < 0.58 ? Blocks.SHORT_DRY_GRASS : Blocks.SHORT_GRASS).defaultBlockState();
                     if (tuft.canSurvive(level, mpos)) {
                        level.setBlock(mpos, tuft, 2);
                     }
                  } else if (floor.is(Blocks.MOSS_BLOCK) && u < 0.24) {
                     level.setBlock(mpos, Blocks.FERN.defaultBlockState(), 2);
                  }
               }
               continue;
            }

            // Softly woven peat moorland + golden moor grass + Arnarstapi coastal amber + purple heather
            double seaW = region.coastalSeaWeightAt(x, z);
            double coastAmber = (seaW > 0.06 && seaW < 0.34 && rock >= 74 && rock <= 118)
               ? TerrainNoise.smooth(0.06, 0.16, seaW) * (1.0 - TerrainNoise.smooth(0.26, 0.34, seaW)) * 0.38
               : 0.0;
            double moorWeight = ScottishSurface.moorWeight(seed, x, z, rock);
            double peatSoilBoost = (floor.is(Blocks.PODZOL) || floor.is(Blocks.COARSE_DIRT)) ? 0.14 : 0.0;
            double dryProb = Math.min(0.48, moorWeight * 0.28 + peatSoilBoost + coastAmber);
            double heatherNoise = 0.65 * TerrainNoise.sample(seed + 7521L, x, z, 44.0)
               + 0.35 * TerrainNoise.sample(seed + 7522L, x, z, 16.0);
            double heatherProb = TerrainNoise.smooth(0.05, 0.55, heatherNoise) * (0.09 + 0.08 * moorWeight);
            int shoreLvl = region.shoreLevelAt(x, z);
            boolean nearLoch = shoreLvl != 0 && rock <= shoreLvl + 8;

            if (nearLoch) {
               if (shoreLvl == BiomeClimate.SEA_LEVEL && region.coastalSeaWeightAt(x, z) > 0.16) {
                  if (floor.is(Blocks.GRASS_BLOCK) || floor.is(Blocks.MOSS_BLOCK)) {
                     if (u < 0.22) {
                        level.setBlock(mpos, Blocks.SHORT_GRASS.defaultBlockState(), 2);
                     } else if (u < 0.34) {
                        level.setBlock(mpos, Blocks.FERN.defaultBlockState(), 2);
                     } else if (u < 0.40) {
                        BlockState dry = Blocks.SHORT_DRY_GRASS.defaultBlockState();
                        if (dry.canSurvive(level, mpos)) {
                           level.setBlock(mpos, dry, 2);
                        }
                     }
                  }
               } else {
                  if (u < 0.24) {
                     level.setBlock(mpos, Blocks.FERN.defaultBlockState(), 2);
                  } else if (u < 0.36 && level.getBlockState(abovePos.set(x, y + 1, z)).isAir()) {
                     DoublePlantBlock.placeAt(level, Blocks.TALL_GRASS.defaultBlockState(), mpos, 2);
                  } else if (u < 0.43) {
                     level.setBlock(mpos, (v < 0.65 ? Blocks.CORNFLOWER : Blocks.BLUE_ORCHID).defaultBlockState(), 2);
                  } else if (u < 0.46) {
                     level.setBlock(mpos, Blocks.DANDELION.defaultBlockState(), 2);
                  } else if (u < 0.72) {
                     level.setBlock(mpos, Blocks.SHORT_GRASS.defaultBlockState(), 2);
                  }
               }
               continue;
            }

            double heatherEnd = dryProb + heatherProb;
            double shortGrassSpan = moorWeight > 0.25 || floor.is(Blocks.PODZOL) ? 0.20 : 0.30;
            if (u < dryProb) {
               BlockState dry = (v < 0.70 ? Blocks.SHORT_DRY_GRASS : Blocks.TALL_DRY_GRASS).defaultBlockState();
               if (dry.canSurvive(level, mpos)) {
                  level.setBlock(mpos, dry, 2);
               }
            } else if (u < heatherEnd) {
               if (v < 0.85 || !level.getBlockState(abovePos.set(x, y + 1, z)).isAir()) {
                  level.setBlock(mpos, Blocks.ALLIUM.defaultBlockState(), 2);
               } else {
                  DoublePlantBlock.placeAt(level, Blocks.LILAC.defaultBlockState(), mpos, 2);
               }
            } else if (u < heatherEnd + 0.16) {
               level.setBlock(mpos, Blocks.FERN.defaultBlockState(), 2);
            } else if (u < heatherEnd + 0.21 && level.getBlockState(abovePos.set(x, y + 1, z)).isAir()) {
               DoublePlantBlock.placeAt(level, Blocks.LARGE_FERN.defaultBlockState(), mpos, 2);
            } else if (u < heatherEnd + 0.28 && level.getBlockState(abovePos.set(x, y + 1, z)).isAir()) {
               DoublePlantBlock.placeAt(level, Blocks.TALL_GRASS.defaultBlockState(), mpos, 2);
            } else if (u < heatherEnd + 0.31) {
               if (moorWeight > 0.20 || floor.is(Blocks.COARSE_DIRT)) {
                  level.setBlock(mpos, (v < 0.65
                     ? Blocks.SWEET_BERRY_BUSH.defaultBlockState().setValue(SweetBerryBushBlock.AGE, 2)
                     : Blocks.BUSH.defaultBlockState()), 2);
               } else {
                  level.setBlock(mpos, Blocks.BUSH.defaultBlockState(), 2);
               }
            } else if (u < heatherEnd + 0.31 + shortGrassSpan) {
               level.setBlock(mpos, Blocks.SHORT_GRASS.defaultBlockState(), 2);
            } else if (y > 158 && u < heatherEnd + 0.31 + shortGrassSpan + 0.04) {
               // Ultra-sparse wind-bent moorland wisps on high exposed ridges
               BlockState dry = Blocks.SHORT_DRY_GRASS.defaultBlockState();
               if (dry.canSurvive(level, mpos)) {
                  level.setBlock(mpos, dry, 2);
               }
            }
         }
      }
   }

   /** Low plants use stable subpatches rather than a blanket of pink/lilac
    * towers. Heather-like allium clusters, grasses and damp ferns vary together. */
   private static void placeAtlanticGroundcover(WorldGenLevel level,MutableBlockPos at,MutableBlockPos above,
         long seed,RegionMap region,int x,int y,int z,BlockState floor,double snow,double u,double v) {
      double curvature=region.curvatureAt(x,z);
      double meadow=AtlanticHighlands.meadow(seed,x,z,y,region.slopeAt(x,z),curvature,snow);
      double heath=ScottishSurface.moorWeight(seed,x,z,y)*(1-.70*meadow);
      double flowers=TerrainNoise.smooth(.06,.48,.68*TerrainNoise.sample(seed+80840L,x,z,44)
                       +.32*TerrainNoise.sample(seed+80841L,x,z,13));
      double heather=flowers*(.035+.15*heath);
      double damp=TerrainNoise.smooth(-.05,.40,-curvature*.65+.16*TerrainNoise.sample(seed+80842L,x,z,27));
      if (floor.is(Blocks.MOSS_BLOCK))damp=Math.max(damp,.65);
      double dry=heath*.13+(floor.is(Blocks.PODZOL)?.04:0);
      double tall=.06+.18*meadow;
      double fern=.06+.21*damp;
      double green=.32+.22*meadow;
      double shrubs=.02+.055*heath;
      BlockState plant=null;
      if(u<heather)plant=Blocks.ALLIUM.defaultBlockState();
      else if(u<heather+dry)plant=Blocks.SHORT_DRY_GRASS.defaultBlockState();
      else if(u<heather+dry+tall) {
         if(floor.is(Blocks.GRASS_BLOCK) && level.getBlockState(above.set(x,y+1,z)).isAir()
            && level.ensureCanWrite(above)) {
            DoublePlantBlock.placeAt(level,Blocks.TALL_GRASS.defaultBlockState(),at,2); return;
         }
         plant=Blocks.SHORT_GRASS.defaultBlockState();
      } else if(u<heather+dry+tall+fern)plant=Blocks.FERN.defaultBlockState();
      else if(u<heather+dry+tall+fern+shrubs)plant=Blocks.BUSH.defaultBlockState();
      else if(u<heather+dry+tall+fern+shrubs+green) {
         // Small yellow wildflower glades are occasional, not confetti.
         plant=meadow>.55 && flowers>.44 && v<.038?Blocks.DANDELION.defaultBlockState():Blocks.SHORT_GRASS.defaultBlockState();
      }
      if(plant!=null && plant.canSurvive(level,at))level.setBlock(at,plant,2);
   }

   private static boolean isHighlandSoil(BlockState state) {
      return state.is(Blocks.GRASS_BLOCK)
         || state.is(Blocks.PODZOL)
         || state.is(Blocks.MOSS_BLOCK)
         || state.is(Blocks.COARSE_DIRT)
         || state.is(Blocks.DIRT);
   }

   private static boolean isSnowHoldable(BlockState state) {
      return state.is(Blocks.GRASS_BLOCK)
         || state.is(Blocks.PODZOL)
         || state.is(Blocks.MOSS_BLOCK)
         || state.is(Blocks.COARSE_DIRT)
         || state.is(Blocks.STONE)
         || state.is(Blocks.ANDESITE)
         || state.is(Blocks.TUFF)
         || state.is(Blocks.DEEPSLATE)
         || state.is(Blocks.BASALT)
         || state.is(Blocks.SMOOTH_BASALT);
   }

   private static boolean nearBuilding(List<BoundingBox> boxes, int x, int y, int z, int padXZ, int padY) {
      for (BoundingBox b : boxes) {
         int dx = Math.max(0, Math.max(b.minX() - x, x - b.maxX()));
         int dz = Math.max(0, Math.max(b.minZ() - z, z - b.maxZ()));
         if (dx * dx + dz * dz <= padXZ * padXZ && y >= b.minY() - padY && y <= b.maxY() + 4) {
            return true;
         }
      }
      return false;
   }

   private static ResourceKey<Feature> feat(String name) {
      return ResourceKey.create(Registries.FEATURE, Identifier.fromNamespaceAndPath("terra_alpina", name));
   }
}
