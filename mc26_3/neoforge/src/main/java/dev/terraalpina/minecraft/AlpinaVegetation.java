package dev.terraalpina.minecraft;

import dev.terraalpina.terrain.RegionMap;
import dev.terraalpina.terrain.TerrainNoise;
import it.unimi.dsi.fastutil.longs.LongSet;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.core.Direction.Axis;
import net.minecraft.core.Direction.Plane;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.FlowerBedBlock;
import net.minecraft.world.level.block.LeafLitterBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SegmentableBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.GenerationStep.Decoration;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructureStart;

final class AlpinaVegetation {
   private static final int TREE_CELL = 11;
   private static final int ALPINE_TREE_CELL = 6;
   private static final ResourceKey<Feature> SPRUCE = tree("alpine_spruce");
   private static final ResourceKey<Feature> PINE = tree("ridge_pine");
   private static final ResourceKey<Feature> BIRCH = tree("valley_birch");
   private static final ResourceKey<Feature> BRANCHED_SPRUCE = tree("branched_spruce");
   private static final ResourceKey<Feature> OPEN_PINE = tree("open_pine");
   private static final ResourceKey<Feature> DENSE_SPRUCE = tree("dense_spruce");
   private static final ResourceKey<Feature> CROWNED_PINE = tree("crowned_pine");
   private static final ResourceKey<Feature> BENT_BIRCH = tree("bent_birch");
   private static final ResourceKey<Feature> MEADOW_OAK = tree("meadow_oak");
   private static final ResourceKey<Feature> VALLEY_ASPEN = tree("valley_aspen");
   private static final ResourceKey<Feature> AUTUMN_MAPLE = tree("autumn_maple");
   private static final ResourceKey<Feature> YOUNG_SPRUCE = tree("young_spruce");
   private static final ResourceKey<Feature> TOWER_SPRUCE = tree("tower_spruce");
   private static final ResourceKey<Feature> AUTUMN_LARCH = tree("autumn_larch");
   private static final ResourceKey<Feature> GOLDEN_LARCH = tree("golden_larch");
   private static final ResourceKey<Feature> GOLDEN_POPLAR = tree("golden_poplar");
   private static final ResourceKey<Feature> MOUNTAIN_CHERRY = tree("mountain_cherry");
   private static final int CHERRY_CELL = 16;
   private static final int CHERRY_CLEARANCE = 15;
   private static final int CHERRY_FOREST_BUFFER = 9;

   private AlpinaVegetation() {
   }

   static void decorate(WorldGenLevel level, ChunkPos chunk, StructureManager structures, AlpinaChunkGenerator generator, AlpinaBiomeSource.WorldTerrain world) {
      AlpinaBiomeSource biomes = (AlpinaBiomeSource) generator.getBiomeSource();
      boolean customCherries = biomes.windingKarst();
      int clearance = customCherries ? CHERRY_CLEARANCE : 10;
      List<BoundingBox> buildings = buildingsNear(level, chunk, structures, clearance);
      RegionMap map = world.terrain().regionAt(chunk.getMinBlockX(), chunk.getMinBlockZ());
      plantTrees(level, chunk, generator, world, map, buildings, customCherries ? biomes : null);
      if (customCherries) {
         plantCherries(level, chunk, generator, world, map, buildings);
      }
      if (world.climate().broadMassifs()) {
         plantSurfaceDetails(level, chunk, world, map, buildings);
      }

      plantUndergrowth(level, chunk, world, map, buildings);
      if (world.climate().broadMassifs()) {
         dustCanopies(level, chunk, world, map);
      }
      VillageTrees.decorate(level, chunk, structures, generator);
   }

   private static void plantTrees(
      WorldGenLevel level,
      ChunkPos chunk,
      AlpinaChunkGenerator generator,
      AlpinaBiomeSource.WorldTerrain world,
      RegionMap map,
      List<BoundingBox> buildings,
      AlpinaBiomeSource cherryBiomes
   ) {
      boolean highlands = world.climate().highlands();
      boolean layered = world.climate().layered();
      boolean broadMassifs = world.climate().broadMassifs();
      int cell = broadMassifs ? 6 : 11;
      int jitter = broadMassifs ? 3 : 5;
      int margin = broadMassifs ? 1 : 3;
      double maxSlope = broadMassifs ? 0.84 : 0.72;
      int cellX = Math.floorDiv(chunk.getMinBlockX(), cell);
      int cellZ = Math.floorDiv(chunk.getMinBlockZ(), cell);

      for (int z = cellZ; z <= Math.floorDiv(chunk.getMaxBlockZ(), cell); z++) {
         for (int x = cellX; x <= Math.floorDiv(chunk.getMaxBlockX(), cell); x++) {
            long id = TerrainNoise.hash(world.seed() + 1643L, x, z);
            int wx = x * cell + margin + (int)Long.remainderUnsigned(id, jitter);
            int wz = z * cell + margin + (int)Long.remainderUnsigned(id >>> 16, jitter);
            if (wx >= chunk.getMinBlockX() && wx <= chunk.getMaxBlockX() && wz >= chunk.getMinBlockZ() && wz <= chunk.getMaxBlockZ()) {
               int y = SurfaceGenerator.rockTop(map, wx, wz) + 1;
               double cover = world.climate().forestCover(wx, wz, y);
               // Zero low-cover baseline floor so naturally open meadows & valleys stay genuinely treeless!
               double chance = broadMassifs ? 0.96 * TerrainNoise.smooth(-0.02, 0.30, cover) : 0.04 + 0.95 * TerrainNoise.smooth(-0.23, 0.25, cover);
               boolean inMacroGrove = false;
               if (broadMassifs && cherryBiomes != null) {
                  AlpinaBiomeSource.MacroResult macro = cherryBiomes.macroGroveAt(world, wx, wz);
                  if (macro.kind() == AlpinaBiomeSource.MacroKind.BIRCH && macro.zone() > 0) {
                     chance = Math.max(chance, macro.zone() == 2 ? 0.58 : 0.46);
                     inMacroGrove = true;
                  } else if (macro.kind() == AlpinaBiomeSource.MacroKind.PINE && macro.zone() > 0) {
                     chance = Math.max(chance, 0.48);
                     inMacroGrove = true;
                  } else if (macro.zone() == -1) {
                     chance *= 0.06;
                  }
               }
               double slope = map.slopeAt(wx, wz);
               if (broadMassifs && !inMacroGrove) {
                  int band = world.climate().elevationBand(y);
                  if (band < 146 && slope < 0.54) {
                     double field = AlpinaBiomeSource.openField(world.seed(), wx, wz);
                     if (field > 0.25) {
                        // Pure open treeless sunlit field!
                        chance = 0.0;
                     } else if (field > 0.10) {
                        // Soft parkland feathering from forest edge into open field
                        chance *= 1.0 - TerrainNoise.smooth(0.10, 0.25, field);
                     }
                  }
               }
               double treeline = world.climate().snowLine(wx, wz) - (broadMassifs ? 28 : (highlands ? 64 : 31));
               chance *= 1.0 - TerrainNoise.smooth(treeline - 24.0, treeline + 6.0, y);
               int clearance = highlands ? 7 + (int) Long.remainderUnsigned(id >>> 32, 4) : 7;
               if ((long)wx * wx + (long)wz * wz >= 6400L
                  && map.waterAt(wx, wz) < y - 1
                  && TerrainNoise.unit(TerrainNoise.hash(id, 1L, 0L)) < chance
                  && slope <= maxSlope
                  && !nearBuilding(buildings, wx, y, wz, clearance, highlands ? 46 : 25)
                  && (cherryBiomes == null || !nearCherryStem(cherryBiomes, world, wx, wz))) {
                  BlockPos root = new BlockPos(wx, y, wz);
                  BlockState below = level.getBlockState(root.below());
                  if (isTreeSoil(below, broadMassifs)) {
                     double species = TerrainNoise.unit(TerrainNoise.hash(id, 2L, 0L));
                     Holder<Biome> biome = level.getNoiseBiome(QuartPos.fromBlock(wx), QuartPos.fromBlock(y), QuartPos.fromBlock(wz));
                     if (cherryBiomes != null && biome.is(Biomes.CHERRY_GROVE)) {
                        continue;
                     }
                     ResourceKey<Feature> tree;
                     if (layered) {
                        tree = composedTree(world, biome, wx, y, wz, species, slope, treeline, cover);
                     } else if (highlands) {
                        tree = y < 151 && species < 0.12
                           ? BIRCH
                           : (!(y >= treeline - 33.0) && (!(slope > 0.46) || !(species < 0.32)) ? (species < 0.52 ? OPEN_PINE : BRANCHED_SPRUCE) : YOUNG_SPRUCE);
                     } else {
                        tree = y < 111 && species < 0.22 ? BIRCH : (species < 0.56 ? PINE : SPRUCE);
                     }

                     ((Feature)level.registryAccess().lookupOrThrow(Registries.FEATURE).getOrThrow(tree).value())
                        .place(level, generator, RandomSource.create(id), root);
                  }
               }
            }
         }
      }
   }

   private static void plantCherries(
      WorldGenLevel level, ChunkPos chunk, AlpinaChunkGenerator generator, AlpinaBiomeSource.WorldTerrain world,
      RegionMap map, List<BoundingBox> buildings
   ) {
      int lastCellX = Math.floorDiv(chunk.getMaxBlockX(), CHERRY_CELL);
      int lastCellZ = Math.floorDiv(chunk.getMaxBlockZ(), CHERRY_CELL);
      for (int cellZ = Math.floorDiv(chunk.getMinBlockZ(), CHERRY_CELL); cellZ <= lastCellZ; cellZ++) {
         for (int cellX = Math.floorDiv(chunk.getMinBlockX(), CHERRY_CELL); cellX <= lastCellX; cellX++) {
            long seed = cherrySeed(world, cellX, cellZ);
            int x = cherryCoordinate(cellX, seed);
            int z = cherryCoordinate(cellZ, seed >>> 16);
            if (x < chunk.getMinBlockX() || x > chunk.getMaxBlockX()
               || z < chunk.getMinBlockZ() || z > chunk.getMaxBlockZ()) {
               continue;
            }
            int y = SurfaceGenerator.rockTop(map, x, z) + 1;
            if (map.waterAt(x, z) >= y - 1 || map.slopeAt(x, z) > 0.64
               || nearBuilding(buildings, x, y, z, CHERRY_CLEARANCE, 28) || !isCherryGrove(level, x, y, z)) {
               continue;
            }
            BlockPos root = new BlockPos(x, y, z);
            if (isTreeSoil(level.getBlockState(root.below()), true)) {
               level.registryAccess().lookupOrThrow(Registries.FEATURE).getOrThrow(MOUNTAIN_CHERRY).value()
                  .place(level, generator, RandomSource.create(seed), root);
            }
         }
      }
   }

   private static boolean nearCherryStem(AlpinaBiomeSource biomes, AlpinaBiomeSource.WorldTerrain world, int x, int z) {
      int distance = CHERRY_FOREST_BUFFER;
      for (int cellZ = Math.floorDiv(z - distance, CHERRY_CELL); cellZ <= Math.floorDiv(z + distance, CHERRY_CELL); cellZ++) {
         for (int cellX = Math.floorDiv(x - distance, CHERRY_CELL); cellX <= Math.floorDiv(x + distance, CHERRY_CELL); cellX++) {
            long seed = cherrySeed(world, cellX, cellZ);
            int cherryX = cherryCoordinate(cellX, seed);
            int cherryZ = cherryCoordinate(cellZ, seed >>> 16);
            int dx = cherryX - x;
            int dz = cherryZ - z;
            if (dx * dx + dz * dz <= distance * distance
               && biomes.resolve(world, (cherryX & -4) + 2, (cherryZ & -4) + 2).is(Biomes.CHERRY_GROVE)) {
               return true;
            }
         }
      }
      return false;
   }

   private static long cherrySeed(AlpinaBiomeSource.WorldTerrain world, int cellX, int cellZ) {
      return TerrainNoise.hash(world.seed() + 2869L, cellX, cellZ);
   }

   private static int cherryCoordinate(int cell, long jitter) {
      return cell * CHERRY_CELL + 4 + (int) Long.remainderUnsigned(jitter, 7);
   }

   private static boolean isCherryGrove(WorldGenLevel level, int x, int y, int z) {
      return level.getNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(y), QuartPos.fromBlock(z)).is(Biomes.CHERRY_GROVE);
   }

   private static boolean isTreeSoil(BlockState state, boolean broadMassifs) {
      return state.is(Blocks.GRASS_BLOCK) ? true : broadMassifs && (state.is(Blocks.PODZOL) || state.is(Blocks.MOSS_BLOCK));
   }

   private static ResourceKey<Feature> composedTree(
      AlpinaBiomeSource.WorldTerrain world, Holder<Biome> biome, int x, int y, int z, double roll, double slope, double treeline, double cover
   ) {
      boolean broadMassifs = world.climate().broadMassifs();
      if (broadMassifs) {
         double highBelt = TerrainNoise.smooth(treeline - 46.0, treeline - 10.0, y);

         // 1. Dedicated Birch Groves (birch_forest & old_growth_birch_forest ONLY!)
         if (biome.is(Biomes.OLD_GROWTH_BIRCH_FOREST)) {
            return roll < 0.88 ? BENT_BIRCH : BIRCH;
         }
         if (biome.is(Biomes.BIRCH_FOREST)) {
            return roll < 0.62 ? BENT_BIRCH : BIRCH;
         }

         // 2. Dedicated Pine Groves (old_growth_pine_taiga ONLY — kept pure & iconic!)
         if (biome.is(Biomes.OLD_GROWTH_PINE_TAIGA)) {
            if (highBelt > 0.45 && roll < 0.35 + 0.50 * highBelt) {
               return roll < 0.48 ? YOUNG_SPRUCE : PINE;
            }
            if (slope > 0.48 && roll < 0.45) {
               return PINE;
            }
            if (roll < 0.52) {
               return CROWNED_PINE;
            }
            if (roll < 0.78) {
               return OPEN_PINE;
            }
            if (roll < 0.90) {
               return PINE;
            }
            return YOUNG_SPRUCE;
         }

         // 3. Dedicated Autumn Larch & Poplar Belts (domain-warped organic contours, mid-elevation alpine slopes)
         double autumn = AlpinaBiomeSource.autumnField(world.seed(), x, z);
         int band = world.climate().elevationBand(y);
         double elevBelt = TerrainNoise.smooth(86.0, 104.0, band) * (1.0 - TerrainNoise.smooth(142.0, 164.0, band));
         double autumnWeight = TerrainNoise.smooth(0.22, 0.50, autumn) * elevBelt;
         double autumnRoll = TerrainNoise.unit(TerrainNoise.hash(world.seed() + 1753L, x, z));
         if (autumnWeight > 0.0 && autumnRoll < autumnWeight) {
            double poplarBelt = 1.0 - TerrainNoise.smooth(130.0, 156.0, y);
            if (poplarBelt > 0.0 && roll < 0.40 * poplarBelt) {
               if (roll < 0.18 * poplarBelt) {
                  return GOLDEN_POPLAR;
               }
               return roll < 0.29 * poplarBelt ? AUTUMN_MAPLE : VALLEY_ASPEN;
            }
            if (highBelt > 0.45 && roll < 0.40 + 0.45 * highBelt) {
               return roll < 0.55 ? YOUNG_SPRUCE : GOLDEN_LARCH;
            }
            return roll < 0.54 ? AUTUMN_LARCH : (roll < 0.86 ? GOLDEN_LARCH : DENSE_SPRUCE);
         }

         // 4. Lower Valley Woodland (forest) — 5% spreading Oaks, 10% Aspens, 8% Maples, rest Alpine Spruces
         if (biome.is(Biomes.FOREST)) {
            if (y < 134 && slope < 0.26 && roll < 0.05) {
               return MEADOW_OAK;
            }
            if (y < 148 && slope < 0.36 && roll >= 0.05 && roll < 0.15) {
               return VALLEY_ASPEN;
            }
            if (y < 142 && slope < 0.32 && roll >= 0.15 && roll < 0.23) {
               return AUTUMN_MAPLE;
            }
            if (cover > 0.24 && roll > 0.84) {
               return TOWER_SPRUCE;
            }
            return roll < 0.72 ? DENSE_SPRUCE : YOUNG_SPRUCE;
         }

         // 5. Open Meadows / Flower Forests / Plains (parkland edges outside pure treeless fields)
         // 5% landmark Oaks, 9% Aspens, 7% Maples, remainder crisp Alpine Spruces
         if (biome.is(Biomes.MEADOW) || biome.is(Biomes.FLOWER_FOREST) || biome.is(Biomes.PLAINS)) {
            if (y < 134 && slope < 0.24 && roll < 0.05) {
               return MEADOW_OAK;
            }
            if (y < 146 && slope < 0.34 && roll >= 0.05 && roll < 0.14) {
               return VALLEY_ASPEN;
            }
            if (y < 140 && slope < 0.30 && roll >= 0.14 && roll < 0.21) {
               return AUTUMN_MAPLE;
            }
            if (highBelt > 0.40 && roll < 0.55) {
               return YOUNG_SPRUCE;
            }
            return roll < 0.68 ? YOUNG_SPRUCE : DENSE_SPRUCE;
         }

         // 6. Alpine Spruce Forests (taiga, grove, windswept_forest) — Pure Crisp Alpine Spruces!
         if (highBelt > 0.35 && roll < 0.30 + 0.60 * highBelt || slope > 0.50 && roll < 0.44) {
            return roll < 0.58 ? YOUNG_SPRUCE : SPRUCE;
         } else if (roll < 0.22) {
            return YOUNG_SPRUCE;
         } else if (cover > 0.28 && roll > 0.76) {
            return TOWER_SPRUCE;
         } else {
            return DENSE_SPRUCE;
         }
      } else {
         if (biome.is(Biomes.BIRCH_FOREST) || biome.is(Biomes.OLD_GROWTH_BIRCH_FOREST)) {
            return roll < 0.65 ? BENT_BIRCH : BIRCH;
         }
         if (biome.is(Biomes.OLD_GROWTH_PINE_TAIGA)) {
            return roll < 0.75 ? CROWNED_PINE : PINE;
         }
         if (biome.is(Biomes.FOREST) && slope < 0.38 && roll < 0.45) {
            return MEADOW_OAK;
         }
         if (!(y >= treeline - 34.0) && (!(slope > 0.56) || !(roll < 0.42))) {
            return DENSE_SPRUCE;
         } else {
            return YOUNG_SPRUCE;
         }
      }
   }

   private static void plantSurfaceDetails(
      WorldGenLevel level, ChunkPos chunk, AlpinaBiomeSource.WorldTerrain world, RegionMap map, List<BoundingBox> buildings
   ) {
      plantBushes(level, chunk, world, map, buildings);
      plantBoulders(level, chunk, world, map, buildings);
      plantFallenLogs(level, chunk, world, map, buildings);
   }

   private static void plantBushes(WorldGenLevel level, ChunkPos chunk, AlpinaBiomeSource.WorldTerrain world, RegionMap map, List<BoundingBox> buildings) {
      int cell = 6;
      int minCX = Math.floorDiv(chunk.getMinBlockX(), cell);
      int maxCX = Math.floorDiv(chunk.getMaxBlockX(), cell);
      int minCZ = Math.floorDiv(chunk.getMinBlockZ(), cell);
      int maxCZ = Math.floorDiv(chunk.getMaxBlockZ(), cell);
      MutableBlockPos pos = new MutableBlockPos();

      for (int cz = minCZ; cz <= maxCZ; cz++) {
         for (int cx = minCX; cx <= maxCX; cx++) {
            long id = TerrainNoise.hash(world.seed() + 1811L, cx, cz);
            int wx = cx * cell + 1 + (int)Long.remainderUnsigned(id, 4L);
            int wz = cz * cell + 1 + (int)Long.remainderUnsigned(id >>> 16, 4L);
            if (wx >= chunk.getMinBlockX()
               && wx <= chunk.getMaxBlockX()
               && wz >= chunk.getMinBlockZ()
               && wz <= chunk.getMaxBlockZ()
               && (long)wx * wx + (long)wz * wz >= 6400L) {
               int y = SurfaceGenerator.rockTop(map, wx, wz) + 1;
               if (map.waterAt(wx, wz) < y - 1 && !nearBuilding(buildings, wx, y, wz, 4, 25)) {
                  double snowLine = world.climate().snowLine(wx, wz);
                  double treeline = snowLine - 28.0;
                  double slope = map.slopeAt(wx, wz);
                  double cover = world.climate().forestCover(wx, wz, y);
                  double roll = TerrainNoise.unit(TerrainNoise.hash(id, 1L, 0L));
                  boolean krummholz = y >= treeline - 16.0 && y <= treeline + 24.0;
                  double chance = krummholz ? 0.14 : (cover > -0.15 && cover < 0.38 ? 0.085 : 0.035);
                  if (!krummholz && AlpinaBiomeSource.openField(world.seed(), wx, wz) > 0.25) {
                     // Keep pure open treeless fields clean & sunlit without scattered woody bushes
                     chance = 0.0;
                  }
                  if (!(slope > (krummholz ? 0.9 : 0.72)) && !(roll >= chance)) {
                     BlockState ground = level.getBlockState(pos.set(wx, y - 1, wz));
                     if ((isTreeSoil(ground, true) || ground.is(Blocks.COARSE_DIRT)) && level.getBlockState(pos.setY(y)).isAir()) {
                        double kind = TerrainNoise.unit(TerrainNoise.hash(id, 2L, 0L));
                        Block log = Blocks.SPRUCE_LOG;
                        Block leaf;
                        if (krummholz) {
                           leaf = Blocks.SPRUCE_LEAVES;
                        } else if (y < 170 && cover < 0.16 && kind < 0.45) {
                           leaf = kind < 0.14 ? Blocks.FLOWERING_AZALEA_LEAVES : (kind < 0.3 ? Blocks.AZALEA_LEAVES : Blocks.OAK_LEAVES);
                           log = Blocks.OAK_LOG;
                        } else {
                           leaf = kind < 0.72 ? Blocks.SPRUCE_LEAVES : Blocks.OAK_LEAVES;
                           log = kind < 0.72 ? Blocks.SPRUCE_LOG : Blocks.OAK_LOG;
                        }

                        BlockState leafState = (BlockState)leaf.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
                        boolean tall = slope < 0.45 && TerrainNoise.unit(TerrainNoise.hash(id, 3L, 0L)) < 0.38;
                        if (tall && level.getBlockState(pos.set(wx, y + 1, wz)).isAir()) {
                           level.setBlock(pos.set(wx, y, wz), log.defaultBlockState(), 2);
                           level.setBlock(pos.set(wx, y + 1, wz), leafState, 2);
                        } else {
                           level.setBlock(pos.set(wx, y, wz), leafState, 2);
                        }

                        for (Direction dir : Plane.HORIZONTAL) {
                           if (TerrainNoise.unit(TerrainNoise.hash(id, dir.get2DDataValue() + 10L, 0L)) < (krummholz ? 0.65 : 0.52)) {
                              int nx = wx + dir.getStepX();
                              int nz = wz + dir.getStepZ();
                              if (nx >= chunk.getMinBlockX() && nx <= chunk.getMaxBlockX() && nz >= chunk.getMinBlockZ() && nz <= chunk.getMaxBlockZ()) {
                                 int ny = SurfaceGenerator.rockTop(map, nx, nz) + 1;
                                 if (Math.abs(ny - y) <= 1
                                    && level.getBlockState(pos.set(nx, ny, nz)).isAir()
                                    && level.getBlockState(pos.set(nx, ny - 1, nz)).isFaceSturdy(level, pos, Direction.UP)) {
                                    level.setBlock(pos.set(nx, ny, nz), leafState, 2);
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
   }

   private static void plantBoulders(WorldGenLevel level, ChunkPos chunk, AlpinaBiomeSource.WorldTerrain world, RegionMap map, List<BoundingBox> buildings) {
      int cell = 13;
      int minCX = Math.floorDiv(chunk.getMinBlockX() - 2, cell);
      int maxCX = Math.floorDiv(chunk.getMaxBlockX() + 2, cell);
      int minCZ = Math.floorDiv(chunk.getMinBlockZ() - 2, cell);
      int maxCZ = Math.floorDiv(chunk.getMaxBlockZ() + 2, cell);
      MutableBlockPos pos = new MutableBlockPos();

      for (int cz = minCZ; cz <= maxCZ; cz++) {
         for (int cx = minCX; cx <= maxCX; cx++) {
            long id = TerrainNoise.hash(world.seed() + 1847L, cx, cz);
            int wx = cx * cell + 3 + (int)Long.remainderUnsigned(id, 6L);
            int wz = cz * cell + 3 + (int)Long.remainderUnsigned(id >>> 16, 6L);
            if ((long)wx * wx + (long)wz * wz >= 6400L) {
               RegionMap cellMap = world.terrain().regionAt(wx, wz);
               int centerY = SurfaceGenerator.rockTop(cellMap, wx, wz) + 1;
               if (cellMap.waterAt(wx, wz) < centerY - 1 && !(centerY > world.climate().snowLine(wx, wz) - 15.0)) {
                  double slope = cellMap.slopeAt(wx, wz);
                  boolean nearShore = cellMap.shoreLevelAt(wx, wz) != 0;
                  double chance = nearShore ? 0.22 : (slope > 0.42 ? 0.18 : 0.11);
                  if (!(slope > 0.62) && !(TerrainNoise.unit(TerrainNoise.hash(id, 1L, 0L)) >= chance) && !nearBuilding(buildings, wx, centerY, wz, 4, 25)) {
                     BlockState centerBelow = null;
                     if (wx >= chunk.getMinBlockX() && wx <= chunk.getMaxBlockX() && wz >= chunk.getMinBlockZ() && wz <= chunk.getMaxBlockZ()) {
                        centerBelow = level.getBlockState(pos.set(wx, centerY - 1, wz));
                        if (centerBelow.is(Blocks.WATER) || centerBelow.isAir()) {
                           continue;
                        }
                     }

                     double matRoll = TerrainNoise.unit(TerrainNoise.hash(id, 2L, 0L));
                     BlockState mainRock = (matRoll < 0.48 ? Blocks.ANDESITE : (matRoll < 0.8 ? Blocks.COBBLESTONE : Blocks.STONE)).defaultBlockState();
                     BlockState accentRock = (matRoll < 0.65 ? Blocks.MOSSY_COBBLESTONE : Blocks.ANDESITE).defaultBlockState();

                     for (int dz = -1; dz <= 1; dz++) {
                        for (int dx = -1; dx <= 1; dx++) {
                           int bx = wx + dx;
                           int bz = wz + dz;
                           if (bx >= chunk.getMinBlockX() && bx <= chunk.getMaxBlockX() && bz >= chunk.getMinBlockZ() && bz <= chunk.getMaxBlockZ()) {
                              int dist2 = dx * dx + dz * dz;
                              if ((dist2 != 2 || !(TerrainNoise.unit(TerrainNoise.hash(id, dx + 5L, dz + 5L)) > 0.35))
                                 && (dist2 != 1 || !(TerrainNoise.unit(TerrainNoise.hash(id, dx + 9L, dz + 9L)) > 0.78))) {
                                 int topY = findGroundTop(level, pos, bx, bz, SurfaceGenerator.rockTop(map, bx, bz));
                                 if (topY != Integer.MIN_VALUE && map.waterAt(bx, bz) < topY) {
                                    int height = dist2 == 0 ? 2 : (dist2 == 1 && TerrainNoise.unit(TerrainNoise.hash(id, dx + 13L, dz + 13L)) < 0.42 ? 1 : 0);

                                    for (int oy = -1; oy <= height; oy++) {
                                       pos.set(bx, topY + oy, bz);
                                       BlockState cur = level.getBlockState(pos);
                                       if (oy <= 0 || cur.isAir() || cur.canBeReplaced()) {
                                          BlockState rock = oy == height && dist2 > 0 && TerrainNoise.unit(TerrainNoise.hash(id, bx, bz)) < 0.45
                                             ? accentRock
                                             : mainRock;
                                          level.setBlock(pos, rock, 2);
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
         }
      }
   }

   private static void plantFallenLogs(WorldGenLevel level, ChunkPos chunk, AlpinaBiomeSource.WorldTerrain world, RegionMap map, List<BoundingBox> buildings) {
      int cell = 18;
      int minCX = Math.floorDiv(chunk.getMinBlockX() - 4, cell);
      int maxCX = Math.floorDiv(chunk.getMaxBlockX() + 4, cell);
      int minCZ = Math.floorDiv(chunk.getMinBlockZ() - 4, cell);
      int maxCZ = Math.floorDiv(chunk.getMaxBlockZ() + 4, cell);
      MutableBlockPos pos = new MutableBlockPos();

      for (int cz = minCZ; cz <= maxCZ; cz++) {
         for (int cx = minCX; cx <= maxCX; cx++) {
            long id = TerrainNoise.hash(world.seed() + 1889L, cx, cz);
            int wx = cx * cell + 4 + (int)Long.remainderUnsigned(id, 8L);
            int wz = cz * cell + 4 + (int)Long.remainderUnsigned(id >>> 16, 8L);
            if ((long)wx * wx + (long)wz * wz >= 6400L) {
               RegionMap cellMap = world.terrain().regionAt(wx, wz);
               int baseY = SurfaceGenerator.rockTop(cellMap, wx, wz);
               double cover = world.climate().forestCover(wx, wz, baseY + 1);
               double treeline = world.climate().snowLine(wx, wz) - 42.0;
               if (!(cover <= 0.25)
                  && !(baseY + 1 >= treeline - 25.0)
                  && !(cellMap.slopeAt(wx, wz) >= 0.26)
                  && !(TerrainNoise.unit(TerrainNoise.hash(id, 1L, 0L)) >= 0.22)
                  && !nearBuilding(buildings, wx, baseY + 1, wz, 4, 25)) {
                  boolean axisX = (id & 1L) == 0L;
                  int length = 3 + (int)Long.remainderUnsigned(id >>> 8, 3L);
                  Axis axis = axisX ? Axis.X : Axis.Z;
                  BlockState logState = (BlockState)Blocks.SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, axis);

                  for (int step = 0; step < length; step++) {
                     int lx = wx + (axisX ? step : 0);
                     int lz = wz + (axisX ? 0 : step);
                     if (lx >= chunk.getMinBlockX() && lx <= chunk.getMaxBlockX() && lz >= chunk.getMinBlockZ() && lz <= chunk.getMaxBlockZ()) {
                        int localTop = SurfaceGenerator.rockTop(map, lx, lz);
                        if (Math.abs(localTop - baseY) <= 0 && map.waterAt(lx, lz) < localTop) {
                           BlockState floor = level.getBlockState(pos.set(lx, localTop, lz));
                           if ((isTreeSoil(floor, true) || floor.is(Blocks.DIRT)) && level.getBlockState(pos.set(lx, localTop + 1, lz)).isAir()) {
                              level.setBlock(pos, logState, 2);
                              double topRoll = TerrainNoise.unit(TerrainNoise.hash(id, step + 20L, 0L));
                              if (level.getBlockState(pos.set(lx, localTop + 2, lz)).isAir()) {
                                 if (topRoll < 0.42) {
                                    level.setBlock(pos, Blocks.MOSS_CARPET.defaultBlockState(), 2);
                                 } else if (topRoll < 0.56) {
                                    level.setBlock(pos, Blocks.BROWN_MUSHROOM.defaultBlockState(), 2);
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
   }

   private static int findGroundTop(WorldGenLevel level, MutableBlockPos pos, int x, int z, int estimateY) {
      for (int y = estimateY + 2; y >= estimateY - 3; y--) {
         BlockState cur = level.getBlockState(pos.set(x, y, z));
         if ((
               cur.is(Blocks.GRASS_BLOCK)
                  || cur.is(Blocks.DIRT)
                  || cur.is(Blocks.COARSE_DIRT)
                  || cur.is(Blocks.PODZOL)
                  || cur.is(Blocks.MOSS_BLOCK)
                  || cur.is(Blocks.SAND)
                  || cur.is(Blocks.GRAVEL)
                  || cur.is(Blocks.STONE)
                  || cur.is(Blocks.ANDESITE)
            )
            && level.getBlockState(pos.set(x, y + 1, z)).isAir()) {
            return y;
         }
      }

      return Integer.MIN_VALUE;
   }

   private static void plantUndergrowth(WorldGenLevel level, ChunkPos chunk, AlpinaBiomeSource.WorldTerrain world, RegionMap map, List<BoundingBox> buildings) {
      MutableBlockPos pos = new MutableBlockPos();
      boolean broadMassifs = world.climate().broadMassifs();

      for (int z = chunk.getMinBlockZ(); z <= chunk.getMaxBlockZ(); z++) {
         for (int x = chunk.getMinBlockX(); x <= chunk.getMaxBlockX(); x++) {
            long id = TerrainNoise.hash(world.seed() + 1709L, x, z);
            double roll = TerrainNoise.unit(id);
            int groundY = SurfaceGenerator.rockTop(map, x, z);
            int y = groundY + 1;
            int water = map.waterAt(x, z);
            if (broadMassifs) {
               if (water > groundY) {
                  if (water - groundY <= 5 && groundY + 1 < water) {
                     double seagrassRoll = TerrainNoise.sample(world.seed() + 1723L, x, z, 22.0);
                     if (seagrassRoll > 0.08 && roll < 0.24) {
                        BlockState bed = level.getBlockState(pos.set(x, groundY, z));
                        if ((bed.is(Blocks.SAND) || bed.is(Blocks.GRAVEL) || bed.is(Blocks.CLAY)) && level.getBlockState(pos.setY(y)).is(Blocks.WATER)) {
                           level.setBlock(pos, Blocks.SEAGRASS.defaultBlockState(), 2);
                        }
                     }
                  }
               } else if (!nearBuilding(buildings, x, y, z, 1, 25)) {
                  if (map.shoreLevelAt(x, z) != 0 && y <= map.shoreLevelAt(x, z) + 2) {
                     boolean besideWater = isAdjacentWater(level, pos, x, y - 1, z);
                     BlockState floor = level.getBlockState(pos.set(x, y - 1, z));
                     if (besideWater
                        && level.getBlockState(pos.set(x, y, z)).isAir()
                        && (floor.is(Blocks.SAND) || floor.is(Blocks.GRASS_BLOCK) || floor.is(Blocks.DIRT))) {
                        double reedPatch = TerrainNoise.sample(world.seed() + 1727L, x, z, 18.0);
                        if (reedPatch > 0.14 && roll < 0.42 && Blocks.SUGAR_CANE.defaultBlockState().canSurvive(level, pos.set(x, y, z))) {
                           int caneHeight = 2 + (TerrainNoise.unit(TerrainNoise.hash(id, 4L, 0L)) < 0.45 ? 1 : 0);

                           for (int ch = 0; ch < caneHeight; ch++) {
                              if (level.getBlockState(pos.set(x, y + ch, z)).isAir()) {
                                 level.setBlock(pos, Blocks.SUGAR_CANE.defaultBlockState(), 2);
                              }
                           }
                           continue;
                        }

                        if (floor.is(Blocks.GRASS_BLOCK) && roll < 0.34) {
                           if (roll < 0.04) {
                              level.setBlock(pos.set(x, y, z), Blocks.FIREFLY_BUSH.defaultBlockState(), 2);
                              continue;
                           }

                           if (roll < 0.18 && level.getBlockState(pos.set(x, y + 1, z)).isAir()) {
                              DoublePlantBlock.placeAt(level, Blocks.TALL_GRASS.defaultBlockState(), pos.set(x, y, z), 2);
                              continue;
                           }

                           level.setBlock(pos.set(x, y, z), Blocks.FERN.defaultBlockState(), 2);
                           continue;
                        }
                     }
                  }

                  double snow = world.climate().snowLine(x, z);
                  double curvature = map.curvatureAt(x, z);
                  double aspect = map.aspectAt(x, z);
                  double detail = map.detailAt(x, z);
                  double variation = TerrainNoise.sample(world.seed() + 617L, x, z, 37.0);
                  double gullySnowDrop = Math.clamp(-curvature * 28.0 - detail * 6.0, -44.0, 82.0);
                  double effectiveSnow = snow - gullySnowDrop + aspect * 22.0 + 7.0 * variation;
                  BlockState groundState = level.getBlockState(pos.set(x, groundY, z));
                  if (level.getBlockState(pos.set(x, y, z)).isAir()) {
                     if (y >= effectiveSnow - 18.0
                        && y <= effectiveSnow + 8.0
                        && map.slopeAt(x, z) < 1.3
                        && (
                           groundState.is(Blocks.GRASS_BLOCK)
                              || groundState.is(Blocks.STONE)
                              || groundState.is(Blocks.ANDESITE)
                              || groundState.is(Blocks.TUFF)
                              || groundState.is(Blocks.CALCITE)
                              || groundState.is(Blocks.COBBLESTONE)
                              || groundState.is(Blocks.GRAVEL)
                              || groundState.is(Blocks.COARSE_DIRT)
                              || groundState.is(Blocks.MOSS_BLOCK)
                              || groundState.is(Blocks.PODZOL)
                        )) {
                        double edge = TerrainNoise.smooth(effectiveSnow - 18.0, effectiveSnow + 1.0, y);
                        double driftChance = edge * (curvature < 0.0 ? 0.94 : 0.72);
                        if (roll < driftChance) {
                           int layers = Math.clamp(
                              (long)(1 + (int)Math.floor(edge * 5.0 * (0.55 + 0.45 * TerrainNoise.unit(TerrainNoise.hash(id, 5L, 0L))))), 1, 6
                           );
                           BlockState snowLayer = (BlockState)Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, layers);
                           if (snowLayer.canSurvive(level, pos.set(x, y, z))) {
                              level.setBlock(pos, snowLayer, 2);
                              continue;
                           }
                        }
                     }

                     if (!(y >= effectiveSnow - 1.0) && !(roll > 0.78)) {
                        boolean isFloor = isTreeSoil(groundState, true) || groundState.is(Blocks.COARSE_DIRT);
                        if (isFloor) {
                           double cover = world.climate().forestCover(x, z, y);
                           double choice = TerrainNoise.unit(TerrainNoise.hash(id, 1L, 0L));
                           double variant = TerrainNoise.unit(TerrainNoise.hash(id, 2L, 0L));
                           double patch = TerrainNoise.sample(world.seed() + 1710L, x, z, 28.0);
                           Direction facing = Direction.from2DDataValue((int)Long.remainderUnsigned(id >>> 8, 4L));
                           if (!groundState.is(Blocks.PODZOL) && !groundState.is(Blocks.MOSS_BLOCK)) {
                              if (!groundState.is(Blocks.COARSE_DIRT)) {
                                 if (y >= effectiveSnow - 24.0) {
                                    if (choice < 0.34) {
                                       level.setBlock(pos.set(x, y, z), Blocks.SHORT_DRY_GRASS.defaultBlockState(), 2);
                                    } else if (choice < 0.52) {
                                       level.setBlock(pos.set(x, y, z), Blocks.TALL_DRY_GRASS.defaultBlockState(), 2);
                                    } else if (choice < 0.72) {
                                       level.setBlock(pos.set(x, y, z), Blocks.FERN.defaultBlockState(), 2);
                                    } else if (choice < 0.88) {
                                       level.setBlock(pos.set(x, y, z), Blocks.SHORT_GRASS.defaultBlockState(), 2);
                                    } else if (choice < 0.94) {
                                       level.setBlock(pos.set(x, y, z), (variant < 0.55 ? Blocks.CORNFLOWER : Blocks.AZURE_BLUET).defaultBlockState(), 2);
                                    }
                                 } else if (y >= 200) {
                                    if (choice < 0.38) {
                                       level.setBlock(pos.set(x, y, z), Blocks.FERN.defaultBlockState(), 2);
                                    } else if (choice < 0.52 && level.getBlockState(pos.set(x, y + 1, z)).isAir()) {
                                       DoublePlantBlock.placeAt(level, Blocks.LARGE_FERN.defaultBlockState(), pos.set(x, y, z), 2);
                                    } else if (choice < 0.66 && level.getBlockState(pos.set(x, y + 1, z)).isAir()) {
                                       DoublePlantBlock.placeAt(level, Blocks.TALL_GRASS.defaultBlockState(), pos.set(x, y, z), 2);
                                    } else if (choice < 0.84) {
                                       level.setBlock(pos.set(x, y, z), Blocks.SHORT_GRASS.defaultBlockState(), 2);
                                    } else if (choice < 0.89) {
                                       level.setBlock(pos.set(x, y, z), Blocks.BUSH.defaultBlockState(), 2);
                                    } else if (patch > 0.08 && choice < 0.96) {
                                       if (variant < 0.35) {
                                          placeFlowerBed(level, pos.set(x, y, z), Blocks.WILDFLOWERS, facing, variant * 3.0);
                                       } else {
                                          level.setBlock(pos.set(x, y, z), (variant < 0.68 ? Blocks.AZURE_BLUET : Blocks.DANDELION).defaultBlockState(), 2);
                                       }
                                    }
                                 } else if (cover >= 0.16) {
                                    double autumn = AlpinaBiomeSource.autumnField(world.seed(), x, z);
                                    double autumnBlend = TerrainNoise.smooth(0.22, 0.50, autumn);
                                    if (autumnBlend > 0.0 && choice < 0.16 * autumnBlend) {
                                       placeLeafLitter(level, pos.set(x, y, z), facing, variant);
                                    } else if (choice < 0.42) {
                                       level.setBlock(pos.set(x, y, z), Blocks.FERN.defaultBlockState(), 2);
                                    } else if (choice < 0.56 && level.getBlockState(pos.set(x, y + 1, z)).isAir()) {
                                       DoublePlantBlock.placeAt(level, Blocks.LARGE_FERN.defaultBlockState(), pos.set(x, y, z), 2);
                                    } else if (choice < 0.61) {
                                       level.setBlock(pos.set(x, y, z), Blocks.BUSH.defaultBlockState(), 2);
                                    } else if (choice < 0.65 && patch > 0.12) {
                                       int age = variant < 0.5 ? 2 : 3;
                                       level.setBlock(
                                          pos.set(x, y, z), (BlockState)Blocks.SWEET_BERRY_BUSH.defaultBlockState().setValue(SweetBerryBushBlock.AGE, age), 2
                                       );
                                    } else if (choice < 0.9 || patch > -0.25) {
                                       level.setBlock(pos.set(x, y, z), Blocks.SHORT_GRASS.defaultBlockState(), 2);
                                    }
                                 } else {
                                    double meadowDrift = TerrainNoise.sample(world.seed() + 1715L, x, z, 44.0);
                                    double colorZone = TerrainNoise.sample(world.seed() + 1716L, x, z, 26.0);
                                    double subColor = TerrainNoise.sample(world.seed() + 1718L, x, z, 11.0);
                                    double flowerDensity = TerrainNoise.smooth(-0.18, 0.52, meadowDrift);
                                    if (flowerDensity > 0.0 && choice < 0.26 + 0.54 * flowerDensity) {
                                       placeMeadowFlower(level, pos.set(x, y, z), colorZone, subColor, variant, facing);
                                    } else if (choice < 0.34 && level.getBlockState(pos.set(x, y + 1, z)).isAir()) {
                                       DoublePlantBlock.placeAt(level, Blocks.TALL_GRASS.defaultBlockState(), pos.set(x, y, z), 2);
                                    } else if (choice < 0.39) {
                                       level.setBlock(pos.set(x, y, z), Blocks.BUSH.defaultBlockState(), 2);
                                    } else if (patch > -0.36 || choice < 0.65) {
                                       level.setBlock(pos.set(x, y, z), Blocks.SHORT_GRASS.defaultBlockState(), 2);
                                    }
                                 }
                              } else if (choice < 0.34) {
                                 level.setBlock(pos.set(x, y, z), Blocks.SHORT_DRY_GRASS.defaultBlockState(), 2);
                              } else if (choice < 0.5) {
                                 level.setBlock(pos.set(x, y, z), Blocks.TALL_DRY_GRASS.defaultBlockState(), 2);
                              } else if (choice < 0.68) {
                                 level.setBlock(pos.set(x, y, z), Blocks.FERN.defaultBlockState(), 2);
                              }
                           } else if (choice < 0.07) {
                              level.setBlock(pos.set(x, y, z), (variant < 0.68 ? Blocks.BROWN_MUSHROOM : Blocks.RED_MUSHROOM).defaultBlockState(), 2);
                           } else if (choice < 0.22) {
                              placeLeafLitter(level, pos.set(x, y, z), facing, variant);
                           } else if (choice < 0.44) {
                              level.setBlock(pos.set(x, y, z), Blocks.FERN.defaultBlockState(), 2);
                           } else if (choice < 0.56 && level.getBlockState(pos.set(x, y + 1, z)).isAir()) {
                              DoublePlantBlock.placeAt(level, Blocks.LARGE_FERN.defaultBlockState(), pos.set(x, y, z), 2);
                           } else if (choice < 0.78) {
                              level.setBlock(pos.set(x, y, z), Blocks.SHORT_GRASS.defaultBlockState(), 2);
                           }
                        }
                     }
                  }
               }
            } else if (roll <= 0.47
               && water < y - 1
               && !(y > world.climate().snowLine(x, z) - 13.0)
               && !nearBuilding(buildings, x, y, z, 1, 25)
               && level.getBlockState(pos.set(x, y - 1, z)).is(Blocks.GRASS_BLOCK)
               && level.getBlockState(pos.setY(y)).isAir()) {
               double cover = world.climate().forestCover(x, z, y);
               double choice = TerrainNoise.unit(TerrainNoise.hash(id, 1L, 0L));
               double patch = TerrainNoise.sample(world.seed() + 1710L, x, z, 28.0);
               Block plant = Blocks.SHORT_GRASS;
               if (cover > 0.02 && choice < 0.35) {
                  plant = Blocks.FERN;
               } else if (cover < 0.16 && patch > 0.1 && choice < 0.23) {
                  plant = patch > 0.48 ? Blocks.OXEYE_DAISY : (patch > 0.27 ? Blocks.AZURE_BLUET : Blocks.DANDELION);
               } else if (patch < -0.32 && choice > 0.44) {
                  continue;
               }

               level.setBlock(pos, plant.defaultBlockState(), 2);
            }
         }
      }
   }

   private static void dustCanopies(WorldGenLevel level, ChunkPos chunk, AlpinaBiomeSource.WorldTerrain world, RegionMap map) {
      MutableBlockPos pos = new MutableBlockPos();
      BlockState snow1 = Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, 1);
      BlockState snow2 = Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, 2);

      for (int z = chunk.getMinBlockZ(); z <= chunk.getMaxBlockZ(); z++) {
         for (int x = chunk.getMinBlockX(); x <= chunk.getMaxBlockX(); x++) {
            int topY = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) - 1;
            if (topY <= level.getMinY()) {
               continue;
            }
            BlockState topState = level.getBlockState(pos.set(x, topY, z));
            if (topState.is(Blocks.SPRUCE_LEAVES)) {
               double snowLine = world.climate().snowLine(x, z);
               double topDust = TerrainNoise.smooth(snowLine - 46.0, snowLine + 4.0, topY);
               if (topDust > 0.0) {
                  int groundY = SurfaceGenerator.rockTop(map, x, z);
                  int minScanY = Math.max(groundY + 2, topY - 24);
                  for (int y = topY; y >= minScanY; y--) {
                     if (level.getBlockState(pos.set(x, y, z)).is(Blocks.SPRUCE_LEAVES)
                        && level.getBlockState(pos.set(x, y + 1, z)).isAir()) {
                        double shelfChance = TerrainNoise.smooth(snowLine - 46.0, snowLine + 4.0, y) * (y == topY ? 0.78 : 0.42);
                        long h = TerrainNoise.hash(world.seed() + 1933L + y * 31L, x, z);
                        if (TerrainNoise.unit(h) < shelfChance) {
                           BlockState snow = (y == topY && topDust > 0.65 && TerrainNoise.unit(h >>> 12) < 0.35) ? snow2 : snow1;
                           level.setBlock(pos.set(x, y + 1, z), snow, 2);
                        }
                     }
                  }
               }
            } else if (topState.is(Blocks.CHERRY_LEAVES)) {
               int groundY = SurfaceGenerator.rockTop(map, x, z);
               if (groundY < topY - 2
                  && level.getBlockState(pos.set(x, groundY, z)).is(Blocks.GRASS_BLOCK)
                  && level.getBlockState(pos.set(x, groundY + 1, z)).isAir()) {
                  long h = TerrainNoise.hash(world.seed() + 1949L, x, z);
                  if (TerrainNoise.unit(h) < 0.28) {
                     Direction facing = Direction.from2DDataValue((int)Long.remainderUnsigned(h >>> 8, 4L));
                     placeFlowerBed(level, pos, Blocks.PINK_PETALS, facing, TerrainNoise.unit(h >>> 16));
                  }
               }
            } else if (topState.is(Blocks.YELLOW_POPLAR_LEAVES)
               || topState.is(Blocks.ORANGE_POPLAR_LEAVES)
               || topState.is(Blocks.RED_POPLAR_LEAVES)
               || topState.is(Blocks.BIRCH_LEAVES)
               || topState.is(Blocks.OAK_LEAVES)
               || topState.is(Blocks.DARK_OAK_LEAVES)
               || topState.is(Blocks.AZALEA_LEAVES)) {
               int groundY = SurfaceGenerator.rockTop(map, x, z);
               if (groundY < topY - 2
                  && isTreeSoil(level.getBlockState(pos.set(x, groundY, z)), true)
                  && level.getBlockState(pos.set(x, groundY + 1, z)).isAir()) {
                  boolean autumn = topState.is(Blocks.YELLOW_POPLAR_LEAVES)
                     || topState.is(Blocks.ORANGE_POPLAR_LEAVES)
                     || topState.is(Blocks.RED_POPLAR_LEAVES);
                  long h = TerrainNoise.hash(world.seed() + 1973L, x, z);
                  if (TerrainNoise.unit(h) < (autumn ? 0.32 : 0.14)) {
                     Direction facing = Direction.from2DDataValue((int)Long.remainderUnsigned(h >>> 8, 4L));
                     placeLeafLitter(level, pos, facing, TerrainNoise.unit(h >>> 16));
                  }
               }
            }
         }
      }
   }

   private static void placeMeadowFlower(WorldGenLevel level, MutableBlockPos pos, double colorZone, double subColor, double variant, Direction facing) {
      if (colorZone > 0.45) {
         if (variant < 0.09 && level.getBlockState(pos.above()).isAir()) {
            DoublePlantBlock.placeAt(level, Blocks.LILAC.defaultBlockState(), pos, 2);
         } else if (variant < 0.56) {
            level.setBlock(pos, Blocks.ALLIUM.defaultBlockState(), 2);
         } else {
            placeFlowerBed(level, pos, Blocks.PINK_PETALS, facing, variant * 2.0);
         }
      } else if (colorZone > 0.14) {
         if (variant < 0.5) {
            placeFlowerBed(level, pos, Blocks.WILDFLOWERS, facing, variant * 2.5);
         } else {
            level.setBlock(pos, (subColor > 0.15 ? Blocks.GOLDEN_DANDELION : Blocks.DANDELION).defaultBlockState(), 2);
         }
      } else if (colorZone > -0.18) {
         Block blue = variant < 0.48 ? Blocks.CORNFLOWER : (subColor > 0.2 ? Blocks.BLUE_ORCHID : Blocks.AZURE_BLUET);
         level.setBlock(pos, blue.defaultBlockState(), 2);
      } else if (colorZone > -0.46) {
         Block white = variant < 0.46 ? Blocks.OXEYE_DAISY : (variant < 0.78 ? Blocks.LILY_OF_THE_VALLEY : Blocks.WHITE_TULIP);
         level.setBlock(pos, white.defaultBlockState(), 2);
      } else if (variant < 0.08 && level.getBlockState(pos.above()).isAir()) {
         DoublePlantBlock.placeAt(level, (subColor > 0.0 ? Blocks.PEONY : Blocks.ROSE_BUSH).defaultBlockState(), pos, 2);
      } else {
         level.setBlock(pos, (variant < 0.54 ? Blocks.POPPY : Blocks.PINK_TULIP).defaultBlockState(), 2);
      }
   }

   private static void placeFlowerBed(WorldGenLevel level, MutableBlockPos pos, Block bedBlock, Direction facing, double amountRoll) {
      int amount = Math.clamp((long)(2 + (int)Math.floor((amountRoll - Math.floor(amountRoll)) * 3.0)), 1, 4);
      BlockState state = (BlockState)((BlockState)bedBlock.defaultBlockState().setValue(FlowerBedBlock.FACING, facing)).setValue(FlowerBedBlock.AMOUNT, amount);
      if (state.canSurvive(level, pos)) {
         level.setBlock(pos, state, 2);
      }
   }

   private static void placeLeafLitter(WorldGenLevel level, MutableBlockPos pos, Direction facing, double amountRoll) {
      int amount = Math.clamp((long)(1 + (int)Math.floor(amountRoll * 4.0)), 1, 4);
      BlockState state = (BlockState)((BlockState)Blocks.LEAF_LITTER.defaultBlockState().setValue(LeafLitterBlock.FACING, facing))
         .setValue(SegmentableBlock.AMOUNT, amount);
      if (state.canSurvive(level, pos)) {
         level.setBlock(pos, state, 2);
      }
   }

   private static boolean isAdjacentWater(WorldGenLevel level, MutableBlockPos pos, int x, int y, int z) {
      return level.getBlockState(pos.set(x + 1, y, z)).is(Blocks.WATER)
         || level.getBlockState(pos.set(x - 1, y, z)).is(Blocks.WATER)
         || level.getBlockState(pos.set(x, y, z + 1)).is(Blocks.WATER)
         || level.getBlockState(pos.set(x, y, z - 1)).is(Blocks.WATER);
   }

   private static List<BoundingBox> buildingsNear(WorldGenLevel level, ChunkPos pos, StructureManager structures, int clearance) {
      if (!structures.shouldGenerateStructures()) {
         return List.of();
      }
      ArrayList<BoundingBox> boxes = new ArrayList<>();
      Map<Structure, LongOpenHashSet> seenStarts = new HashMap<>();
      for (int dz = -1; dz <= 1; dz++) {
         for (int dx = -1; dx <= 1; dx++) {
            int cx = pos.x() + dx;
            int cz = pos.z() + dz;
            if (!level.hasChunk(cx, cz)) {
               continue;
            }
            ChunkAccess refChunk = level.getChunk(cx, cz, ChunkStatus.STRUCTURE_REFERENCES, false);
            if (refChunk == null) {
               continue;
            }
            for (Map.Entry<Structure, LongSet> entry : refChunk.getAllReferences().entrySet()) {
               Structure structure = entry.getKey();
               if (structure.step() != Decoration.SURFACE_STRUCTURES) {
                  continue;
               }
               LongOpenHashSet seen = seenStarts.computeIfAbsent(structure, ignored -> new LongOpenHashSet());
               var it = entry.getValue().iterator();
               while (it.hasNext()) {
                  long packed = it.nextLong();
                  if (seen.contains(packed)) {
                     continue;
                  }
                  int rx = ChunkPos.getX(packed);
                  int rz = ChunkPos.getZ(packed);
                  if (!level.hasChunk(rx, rz)) {
                     continue;
                  }
                  ChunkAccess startChunk = level.getChunk(rx, rz, ChunkStatus.STRUCTURE_STARTS, false);
                  if (startChunk == null) {
                     continue;
                  }
                  seen.add(packed);
                  StructureStart start = structures.getStartForStructure(structure, startChunk);
                  if (start == null || !start.isValid()) {
                     continue;
                  }
                  for (var piece : start.getPieces()) {
                     BoundingBox box = piece.getBoundingBox();
                     if (box.maxX() >= pos.getMinBlockX() - clearance
                        && box.minX() <= pos.getMaxBlockX() + clearance
                        && box.maxZ() >= pos.getMinBlockZ() - clearance
                        && box.minZ() <= pos.getMaxBlockZ() + clearance) {
                        boxes.add(box);
                     }
                  }
               }
            }
         }
      }
      return boxes;
   }

   private static boolean nearBuilding(List<BoundingBox> boxes, int x, int y, int z, int distance, int height) {
      for (BoundingBox box : boxes) {
         int dx = Math.max(0, Math.max(box.minX() - x, x - box.maxX()));
         int dz = Math.max(0, Math.max(box.minZ() - z, z - box.maxZ()));
         if (dx * dx + dz * dz <= distance * distance && y >= box.minY() - height && y <= box.maxY() + 4) {
            return true;
         }
      }

      return false;
   }

   private static ResourceKey<Feature> tree(String path) {
      return ResourceKey.create(Registries.FEATURE, Identifier.fromNamespaceAndPath("terra_alpina", path));
   }
}
