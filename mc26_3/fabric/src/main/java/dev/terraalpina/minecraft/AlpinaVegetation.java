package dev.terraalpina.minecraft;

import dev.terraalpina.minecraft.tree.WoodlandTreeKeys;
import dev.terraalpina.terrain.BiomeClimate;
import dev.terraalpina.terrain.RegionMap;
import dev.terraalpina.terrain.TerrainNoise;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map.Entry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.core.Direction.Axis;
import net.minecraft.core.Direction.Plane;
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
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.GenerationStep.Decoration;
import net.minecraft.world.level.levelgen.Heightmap.Types;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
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

   static void decorate(WorldGenLevel var0, ChunkPos var1, StructureManager var2, AlpinaChunkGenerator var3, AlpinaBiomeSource.WorldTerrain var4) {
      AlpinaBiomeSource var5 = (AlpinaBiomeSource)var3.getBiomeSource();
      boolean var6 = var5.windingKarst();
      int var7 = var4.terrain().ecosystems() ? 18 : (var6 ? 15 : 10);
      List var8 = buildingsNear(var0, var1, var2, var7);
      RegionMap var9 = var4.terrain().regionAt(var1.getMinBlockX(), var1.getMinBlockZ());
      int minX = var1.getMinBlockX();
      int minZ = var1.getMinBlockZ();
      int maxX = var1.getMaxBlockX();
      int maxZ = var1.getMaxBlockZ();
      double c0 = var9.scottishWeightAt(minX, minZ) + var9.volcanicWeightAt(minX, minZ);
      double c1 = var9.scottishWeightAt(maxX, minZ) + var9.volcanicWeightAt(maxX, minZ);
      double c2 = var9.scottishWeightAt(minX, maxZ) + var9.volcanicWeightAt(minX, maxZ);
      double c3 = var9.scottishWeightAt(maxX, maxZ) + var9.volcanicWeightAt(maxX, maxZ);
      double c4 = var9.scottishWeightAt(minX + 8, minZ + 8) + var9.volcanicWeightAt(minX + 8, minZ + 8);
      double maxComb = Math.max(Math.max(c0, c1), Math.max(c2, Math.max(c3, c4)));
      double minComb = Math.min(Math.min(c0, c1), Math.min(c2, Math.min(c3, c4)));

      if (minComb < 0.96) {
         plantTrees(var0, var1, var3, var4, var9, var8, var6 ? var5 : null);
         if (var6) {
            plantCherries(var0, var1, var3, var4, var9, var8);
         }

         if (var4.climate().broadMassifs()) {
            plantSurfaceDetails(var0, var1, var4, var9, var8);
         }

         plantUndergrowth(var0, var1, var4, var9, var8);
         if (var4.climate().broadMassifs()) {
            dustCanopies(var0, var1, var4, var9);
         }
      }

      if (maxComb > 0.001) {
         ScottishVegetation.decorate(var0, var1, var3, var4, var9, var8);
      }

      if (var4.terrain().ecosystems()) RiparianVegetation.decorate(var0, var1, var4, var9, var8);
      VillageTrees.decorate(var0, var1, var2, var3);
   }

   private static void plantTrees(
      WorldGenLevel var0,
      ChunkPos var1,
      AlpinaChunkGenerator var2,
      AlpinaBiomeSource.WorldTerrain var3,
      RegionMap var4,
      List<BoundingBox> var5,
      AlpinaBiomeSource var6
   ) {
      boolean var7 = var3.climate().highlands();
      boolean var8 = var3.climate().layered();
      boolean var9 = var3.climate().broadMassifs();
      boolean ecosystems = var3.terrain().ecosystems();
      int var10 = var9 ? 6 : 11;
      int var11 = var9 ? 3 : 5;
      int var12 = var9 ? 1 : 3;
      double var13 = var9 ? 0.84 : 0.72;
      int var15 = Math.floorDiv(var1.getMinBlockX(), var10);
      int var16 = Math.floorDiv(var1.getMinBlockZ(), var10);

      for (int var17 = var16; var17 <= Math.floorDiv(var1.getMaxBlockZ(), var10); var17++) {
         for (int var18 = var15; var18 <= Math.floorDiv(var1.getMaxBlockX(), var10); var18++) {
            long var19 = TerrainNoise.hash(var3.seed() + 1643L, var18, var17);
            int var21 = var18 * var10 + var12 + (int)Long.remainderUnsigned(var19, var11);
            int var22 = var17 * var10 + var12 + (int)Long.remainderUnsigned(var19 >>> 16, var11);
            if (var21 >= var1.getMinBlockX() && var21 <= var1.getMaxBlockX() && var22 >= var1.getMinBlockZ() && var22 <= var1.getMaxBlockZ()) {
               int var23 = SurfaceGenerator.rockTop(var4, var21, var22) + 1;
               double var24 = var3.climate().forestCover(var21, var22, var23);
               double var26 = var9 ? 0.96 * TerrainNoise.smooth(-0.02, 0.3, var24) : 0.04 + 0.95 * TerrainNoise.smooth(-0.23, 0.25, var24);
               boolean var28 = false;
               double bwTree = var4.borealPlainWeightAt(var21, var22);
               if (var9 && var6 != null && bwTree < 0.15) {
                  AlpinaBiomeSource.MacroResult var29 = var6.macroGroveAt(var3, var21, var22);
                  if (var29.kind() == AlpinaBiomeSource.MacroKind.BIRCH && var29.zone() > 0) {
                     var26 = Math.max(var26, var29.zone() == 2 ? 0.58 : 0.46);
                     var28 = true;
                  } else if (var29.kind() == AlpinaBiomeSource.MacroKind.PINE && var29.zone() > 0) {
                     var26 = Math.max(var26, 0.48);
                     var28 = true;
                  } else if (var29.zone() == -1) {
                     var26 *= 0.06;
                  }
               }

               double var41 = var4.slopeAt(var21, var22);
               if (var9 && !var28) {
                  int var31 = var3.climate().elevationBand(var23);
                  if (var31 < 146 && var41 < 0.54) {
                     double var32 = AlpinaBiomeSource.openField(var3.seed(), var21, var22);
                     if (var32 > 0.25) {
                        var26 = 0.0;
                     } else if (var32 > 0.1) {
                        var26 *= 1.0 - TerrainNoise.smooth(0.1, 0.25, var32);
                     }
                  }
               }

               double bw = bwTree;
               double borealMeadow = 0.0;
               if (bw > 0.05) {
                  borealMeadow = 0.65 * TerrainNoise.sample(var3.seed() + 7611L, var21, var22, 210.0)
                     + 0.35 * TerrainNoise.sample(var3.seed() + 7612L, var21, var22, 78.0);
                  double gladeFade = 1.0 - TerrainNoise.smooth(0.14, 0.30, borealMeadow);
                  double taigaPatch = TerrainNoise.smooth(-0.35, 0.45, TerrainNoise.sample(var3.seed() + 7601L, var21, var22, 155.0));
                  double plainDensity = (0.18 + 0.24 * taigaPatch) * gladeFade;
                  int shoreLvl = var4.shoreLevelAt(var21, var22);
                  if (shoreLvl == BiomeClimate.BOREAL_RIVER_WATER && var23 <= shoreLvl + 4) {
                     plainDensity *= 0.35;
                  }
                  if (var41 > 0.56) {
                     plainDensity *= 0.15;
                  }
                  var26 = TerrainNoise.lerp(var26, plainDensity, bw);
               }

               // The inland mountain woods are not the sparse boreal plain:
               // existing stand ecology supplies forest gaps and age structure.
               // Gradual upland exposure and snow/soil gates below still apply.
               double inland = var4.maritimeMountainAt(var21,var22);
               if (inland > 0) {
                  double forestPatch = TerrainNoise.smooth(-.52,.38,TerrainNoise.sample(var3.seed()+78351L,var21,var22,360));
                  double canopy = (.38+.43*forestPatch)*(1-TerrainNoise.smooth(.37,.84,var41));
                  double glade = TerrainNoise.smooth(.22,.62,TerrainNoise.sample(var3.seed()+78352L,var21,var22,140));
                  canopy *= 1-.70*glade;
                  var26 = TerrainNoise.lerp(var26,canopy,TerrainNoise.smooth(.16,.76,inland));
               }
               double var42 = ScottishSurface.effectiveSnowLine(var3.climate(), var21, var22, var4.scottishWeightAt(var21, var22)) - (var9 ? 28 : (var7 ? 64 : 31));
               var26 *= 1.0 - TerrainNoise.smooth(var42 - 24.0, var42 + 6.0, var23);
               var26 *= 1.0 - TerrainNoise.smooth(0.08, 0.58, var4.scottishWeightAt(var21, var22));
               var26 *= 1.0 - TerrainNoise.smooth(0.08, 0.45, var4.volcanicWeightAt(var21, var22));
               ForestEcology.Stand stand = null;
               if (ecosystems && var26 > 0.0 && var23 < var42 - 20.0 && var41 <= 0.64
                  && var4.scottishWeightAt(var21, var22) + var4.volcanicWeightAt(var21, var22) < 0.40) {
                  stand = ForestEcology.sample(var3.seed(), var21, var22, var3.climate().moisture(var21, var22), var4.curvatureAt(var21, var22));
                  var26 = stand.density(var26);
               }
               int var33 = ecosystems ? 15 : (var7 ? 7 + (int)Long.remainderUnsigned(var19 >>> 32, 4L) : 7);
               if ((long)var21 * var21 + (long)var22 * var22 >= 6400L
                  && var4.waterAt(var21, var22) < var23 - 1
                  && TerrainNoise.unit(TerrainNoise.hash(var19, 1L, 0L)) < var26
                  && var41 <= var13
                  && !nearBuilding(var5, var21, var23, var22, var33, var7 ? 46 : 25)
                  && (var6 == null || !nearCherryStem(var6, var3, var21, var22))) {
                  BlockPos var34 = new BlockPos(var21, var23, var22);
                  BlockState var35 = var0.getBlockState(var34.below());
                  if (isTreeSoil(var35, var9)) {
                     double var36 = TerrainNoise.unit(TerrainNoise.hash(var19, 2L, 0L));
                     Holder var38 = var0.getNoiseBiome(QuartPos.fromBlock(var21), QuartPos.fromBlock(var23), QuartPos.fromBlock(var22));
                     if (var6 == null || !var38.is(Biomes.CHERRY_GROVE)) {
                        ResourceKey<Feature> var39;
                        if (bw > 0.45 && var8) {
                           if (var36 < 0.24) var39 = TOWER_SPRUCE;
                           else if (var36 < 0.50) var39 = SPRUCE;
                           else if (var36 < 0.72) var39 = BRANCHED_SPRUCE;
                           else if (var36 < 0.88) var39 = YOUNG_SPRUCE;
                           else var39 = DENSE_SPRUCE;
                        } else if (var8) {
                           var39 = composedTree(var3, var38, var21, var23, var22, var36, var41, var42, var24);
                        } else if (var7) {
                           var39 = var23 < 151 && var36 < 0.12
                              ? BIRCH
                              : (!(var23 >= var42 - 33.0) && (!(var41 > 0.46) || !(var36 < 0.32)) ? (var36 < 0.52 ? OPEN_PINE : BRANCHED_SPRUCE) : YOUNG_SPRUCE);
                        } else {
                           var39 = var23 < 111 && var36 < 0.22 ? BIRCH : (var36 < 0.56 ? PINE : SPRUCE);
                        }

                        if (stand != null && isSpruceOrPine(var39)) {
                           double deadRoll = TerrainNoise.unit(TerrainNoise.hash(var19, 902L, 7L));
                           if (deadRoll < stand.snagChance() && trySnag(var0, var1, var34, var19)) {
                              continue;
                           }
                           ForestEcology.Stage stage = stand.stage(var19, ForestEcology.elderSite(var3.seed(), var18, var17));
                           var39 = standTree(var39, stage, var36);
                        }

                        if (ecosystems) var39 = WoodlandTreeKeys.forGeneration(var39, var3.terrain().generation());
                        ((Feature)var0.registryAccess().lookupOrThrow(Registries.FEATURE).getOrThrow(var39).value())
                           .place(var0, var2, RandomSource.create(var19), var34);
                     }
                  }
               }
            }
         }
      }
   }

   private static boolean isSpruceOrPine(ResourceKey<Feature> key) {
      return key == SPRUCE || key == BRANCHED_SPRUCE || key == DENSE_SPRUCE || key == YOUNG_SPRUCE
         || key == TOWER_SPRUCE || key == PINE || key == OPEN_PINE || key == CROWNED_PINE;
   }

   private static ResourceKey<Feature> standTree(ResourceKey<Feature> original, ForestEcology.Stage stage, double roll) {
      boolean pine = original == PINE || original == OPEN_PINE || original == CROWNED_PINE;
      if (stage == ForestEcology.Stage.ELDER) return pine ? CROWNED_PINE : TOWER_SPRUCE;
      if (stage == ForestEcology.Stage.YOUNG) return pine && roll < 0.47 ? PINE : YOUNG_SPRUCE;
      if (original == TOWER_SPRUCE || original == YOUNG_SPRUCE) return roll < 0.48 ? BRANCHED_SPRUCE : DENSE_SPRUCE;
      return original == CROWNED_PINE ? OPEN_PINE : original;
   }

   private static boolean trySnag(WorldGenLevel level, ChunkPos chunk, BlockPos base, long hash) {
      int height = 4 + (int)Long.remainderUnsigned(hash >>> 33, 6L);
      if (base.getY() + height > level.getMaxY()) return false;
      for (int i = 0; i < height; i++) {
         if (!level.getBlockState(base.above(i)).isAir()) return false;
      }
      BlockState bark = Blocks.SPRUCE_LOG.defaultBlockState();
      BlockState exposed = Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState();
      int barkHeight = 1 + (int)Long.remainderUnsigned(hash >>> 23, 3L);
      for (int i = 0; i < height; i++) {
         level.setBlock(base.above(i), i < barkHeight ? bark : exposed, 2);
      }
      // A broken branch stub is always attached and never crosses a chunk boundary.
      Direction direction = Direction.from2DDataValue((int)Long.remainderUnsigned(hash >>> 15, 4L));
      BlockPos stub = base.above(height - 2).relative(direction);
      if (insideChunk(chunk, stub.getX(), stub.getZ()) && level.getBlockState(stub).isAir()) {
         level.setBlock(stub, exposed.setValue(RotatedPillarBlock.AXIS, direction.getAxis()), 2);
      }
      return true;
   }

   private static boolean insideChunk(ChunkPos chunk, int x, int z) {
      return x >= chunk.getMinBlockX() && x <= chunk.getMaxBlockX() && z >= chunk.getMinBlockZ() && z <= chunk.getMaxBlockZ();
   }

   private static void plantCherries(
      WorldGenLevel var0, ChunkPos var1, AlpinaChunkGenerator var2, AlpinaBiomeSource.WorldTerrain var3, RegionMap var4, List<BoundingBox> var5
   ) {
      int var6 = Math.floorDiv(var1.getMaxBlockX(), 16);
      int var7 = Math.floorDiv(var1.getMaxBlockZ(), 16);

      for (int var8 = Math.floorDiv(var1.getMinBlockZ(), 16); var8 <= var7; var8++) {
         for (int var9 = Math.floorDiv(var1.getMinBlockX(), 16); var9 <= var6; var9++) {
            long var10 = cherrySeed(var3, var9, var8);
            int var12 = cherryCoordinate(var9, var10);
            int var13 = cherryCoordinate(var8, var10 >>> 16);
            if (var12 >= var1.getMinBlockX() && var12 <= var1.getMaxBlockX() && var13 >= var1.getMinBlockZ() && var13 <= var1.getMaxBlockZ()) {
               int var14 = SurfaceGenerator.rockTop(var4, var12, var13) + 1;
               if (var4.waterAt(var12, var13) < var14 - 1
                  && !(var4.slopeAt(var12, var13) > 0.64)
                  && var4.borealPlainWeightAt(var12, var13) <= 0.15
                  && !nearBuilding(var5, var12, var14, var13, 15, 28)
                  && isCherryGrove(var0, var12, var14, var13)) {
                  BlockPos var15 = new BlockPos(var12, var14, var13);
                  if (isTreeSoil(var0.getBlockState(var15.below()), true)) {
                     ((Feature)var0.registryAccess().lookupOrThrow(Registries.FEATURE).getOrThrow(MOUNTAIN_CHERRY).value())
                        .place(var0, var2, RandomSource.create(var10), var15);
                  }
               }
            }
         }
      }
   }

   private static boolean nearCherryStem(AlpinaBiomeSource var0, AlpinaBiomeSource.WorldTerrain var1, int var2, int var3) {
      byte var4 = 9;

      for (int var5 = Math.floorDiv(var3 - var4, 16); var5 <= Math.floorDiv(var3 + var4, 16); var5++) {
         for (int var6 = Math.floorDiv(var2 - var4, 16); var6 <= Math.floorDiv(var2 + var4, 16); var6++) {
            long var7 = cherrySeed(var1, var6, var5);
            int var9 = cherryCoordinate(var6, var7);
            int var10 = cherryCoordinate(var5, var7 >>> 16);
            int var11 = var9 - var2;
            int var12 = var10 - var3;
            if (var11 * var11 + var12 * var12 <= var4 * var4 && var0.resolve(var1, (var9 & -4) + 2, (var10 & -4) + 2).is(Biomes.CHERRY_GROVE)) {
               return true;
            }
         }
      }

      return false;
   }

   private static long cherrySeed(AlpinaBiomeSource.WorldTerrain var0, int var1, int var2) {
      return TerrainNoise.hash(var0.seed() + 2869L, var1, var2);
   }

   private static int cherryCoordinate(int var0, long var1) {
      return var0 * 16 + 4 + (int)Long.remainderUnsigned(var1, 7L);
   }

   private static boolean isCherryGrove(WorldGenLevel var0, int var1, int var2, int var3) {
      return var0.getNoiseBiome(QuartPos.fromBlock(var1), QuartPos.fromBlock(var2), QuartPos.fromBlock(var3)).is(Biomes.CHERRY_GROVE);
   }

   private static boolean isTreeSoil(BlockState var0, boolean var1) {
      return var0.is(Blocks.GRASS_BLOCK) ? true : var1 && (var0.is(Blocks.PODZOL) || var0.is(Blocks.MOSS_BLOCK));
   }

   private static ResourceKey<Feature> composedTree(
      AlpinaBiomeSource.WorldTerrain var0, Holder<Biome> var1, int var2, int var3, int var4, double var5, double var7, double var9, double var11
   ) {
      boolean var13 = var0.climate().broadMassifs();
      if (var13) {
         double var14 = TerrainNoise.smooth(var9 - 46.0, var9 - 10.0, var3);
         if (var1.is(Biomes.OLD_GROWTH_BIRCH_FOREST)) {
            return var5 < 0.88 ? BENT_BIRCH : BIRCH;
         } else if (var1.is(Biomes.BIRCH_FOREST)) {
            return var5 < 0.62 ? BENT_BIRCH : BIRCH;
         } else if (var1.is(Biomes.OLD_GROWTH_PINE_TAIGA)) {
            if (var14 > 0.45 && var5 < 0.35 + 0.5 * var14) {
               return var5 < 0.48 ? YOUNG_SPRUCE : PINE;
            } else if (var7 > 0.48 && var5 < 0.45) {
               return PINE;
            } else if (var5 < 0.52) {
               return CROWNED_PINE;
            } else if (var5 < 0.78) {
               return OPEN_PINE;
            } else {
               return var5 < 0.9 ? PINE : YOUNG_SPRUCE;
            }
         } else {
            double var16 = AlpinaBiomeSource.autumnField(var0.seed(), var2, var4);
            int var18 = var0.climate().elevationBand(var3);
            double var19 = TerrainNoise.smooth(86.0, 104.0, var18) * (1.0 - TerrainNoise.smooth(142.0, 164.0, var18));
            double var21 = TerrainNoise.smooth(0.22, 0.5, var16) * var19;
            double var23 = TerrainNoise.unit(TerrainNoise.hash(var0.seed() + 1753L, var2, var4));
            if (var21 > 0.0 && var23 < var21) {
               double var25 = 1.0 - TerrainNoise.smooth(130.0, 156.0, var3);
               if (var25 > 0.0 && var5 < 0.4 * var25) {
                  if (var5 < 0.18 * var25) {
                     return GOLDEN_POPLAR;
                  } else {
                     return var5 < 0.29 * var25 ? AUTUMN_MAPLE : VALLEY_ASPEN;
                  }
               } else if (var14 > 0.45 && var5 < 0.4 + 0.45 * var14) {
                  return var5 < 0.55 ? YOUNG_SPRUCE : GOLDEN_LARCH;
               } else {
                  return var5 < 0.54 ? AUTUMN_LARCH : (var5 < 0.86 ? GOLDEN_LARCH : DENSE_SPRUCE);
               }
            } else if (var1.is(Biomes.FOREST)) {
               if (var3 < 134 && var7 < 0.26 && var5 < 0.05) {
                  return MEADOW_OAK;
               } else if (var3 < 148 && var7 < 0.36 && var5 >= 0.05 && var5 < 0.15) {
                  return VALLEY_ASPEN;
               } else if (var3 < 142 && var7 < 0.32 && var5 >= 0.15 && var5 < 0.23) {
                  return AUTUMN_MAPLE;
               } else if (var11 > 0.24 && var5 > 0.84) {
                  return TOWER_SPRUCE;
               } else {
                  return var5 < 0.72 ? DENSE_SPRUCE : YOUNG_SPRUCE;
               }
            } else if (!var1.is(Biomes.MEADOW) && !var1.is(Biomes.FLOWER_FOREST) && !var1.is(Biomes.PLAINS)) {
               if ((!(var14 > 0.35) || !(var5 < 0.3 + 0.6 * var14)) && (!(var7 > 0.5) || !(var5 < 0.44))) {
                  if (var5 < 0.22) {
                     return YOUNG_SPRUCE;
                  } else {
                     return var11 > 0.28 && var5 > 0.76 ? TOWER_SPRUCE : DENSE_SPRUCE;
                  }
               } else {
                  return var5 < 0.58 ? YOUNG_SPRUCE : SPRUCE;
               }
            } else if (var3 < 134 && var7 < 0.24 && var5 < 0.05) {
               return MEADOW_OAK;
            } else if (var3 < 146 && var7 < 0.34 && var5 >= 0.05 && var5 < 0.14) {
               return VALLEY_ASPEN;
            } else if (var3 < 140 && var7 < 0.3 && var5 >= 0.14 && var5 < 0.21) {
               return AUTUMN_MAPLE;
            } else if (var14 > 0.4 && var5 < 0.55) {
               return YOUNG_SPRUCE;
            } else {
               return var5 < 0.68 ? YOUNG_SPRUCE : DENSE_SPRUCE;
            }
         }
      } else if (var1.is(Biomes.BIRCH_FOREST) || var1.is(Biomes.OLD_GROWTH_BIRCH_FOREST)) {
         return var5 < 0.65 ? BENT_BIRCH : BIRCH;
      } else if (var1.is(Biomes.OLD_GROWTH_PINE_TAIGA)) {
         return var5 < 0.75 ? CROWNED_PINE : PINE;
      } else if (var1.is(Biomes.FOREST) && var7 < 0.38 && var5 < 0.45) {
         return MEADOW_OAK;
      } else {
         return var3 >= var9 - 34.0 || var7 > 0.56 && var5 < 0.42 ? YOUNG_SPRUCE : DENSE_SPRUCE;
      }
   }

   private static void plantSurfaceDetails(WorldGenLevel var0, ChunkPos var1, AlpinaBiomeSource.WorldTerrain var2, RegionMap var3, List<BoundingBox> var4) {
      plantBushes(var0, var1, var2, var3, var4);
      plantBoulders(var0, var1, var2, var3, var4);
      if (var2.terrain().ecosystems()) {
         plantStandDebris(var0, var1, var2, var3, var4);
      } else {
         plantFallenLogs(var0, var1, var2, var3, var4);
      }
   }

   private static void plantStandDebris(WorldGenLevel level, ChunkPos chunk, AlpinaBiomeSource.WorldTerrain world, RegionMap region, List<BoundingBox> buildings) {
      // One candidate per chunk; bounded local deadwood linked to stand age, not a second forest.
      long hash = TerrainNoise.hash(world.seed() ^ 0x7cc775e18d77ac33L, chunk.getMinBlockX(), chunk.getMinBlockZ());
      int x = chunk.getMinBlockX() + 2 + (int)Long.remainderUnsigned(hash, 12L);
      int z = chunk.getMinBlockZ() + 2 + (int)Long.remainderUnsigned(hash >>> 16, 12L);
      if ((long)x * x + (long)z * z < 6400L || region.scottishWeightAt(x, z) + region.volcanicWeightAt(x, z) >= 0.40) return;
      int ground = SurfaceGenerator.rockTop(region, x, z);
      double snow = ScottishSurface.effectiveSnowLine(world.climate(), x, z, region.scottishWeightAt(x, z));
      double boreal = region.borealPlainWeightAt(x, z);
      double climateCover = world.climate().forestCover(x, z, ground + 1);
      if (ground >= snow - 65.0 || climateCover + 0.25 * boreal < 0.11 || region.waterAt(x, z) >= ground
         || region.shoreLevelAt(x, z) > 0 || region.slopeAt(x, z) > 0.46) return;
      ForestEcology.Stand stand = ForestEcology.sample(world.seed(), x, z, world.climate().moisture(x, z), region.curvatureAt(x, z));
      if (TerrainNoise.unit(TerrainNoise.hash(hash, 1L, 0L)) >= stand.fallenWoodChance()) return;
      int wanted = 4 + (int)Long.remainderUnsigned(hash >>> 29, 5L);
      int preferred = (int)Long.remainderUnsigned(hash >>> 24, 4L);
      for (int i = 0; i < 4; i++) {
         Direction direction = Direction.from2DDataValue((preferred + i) & 3);
         if (tryFallenStem(level, chunk, region, buildings, x, ground + 1, z, direction, wanted, hash, stand.shelter())) return;
      }
   }

   private static boolean tryFallenStem(WorldGenLevel level, ChunkPos chunk, RegionMap region, List<BoundingBox> buildings,
      int x, int y, int z, Direction direction, int wanted, long hash, double shelter) {
      if (y + 1 > level.getMaxY()) return false;
      MutableBlockPos pos = new MutableBlockPos();
      int count = 0, contacts = 0;
      boolean lastSupported = true;
      for (; count < wanted; count++) {
         int px = x + count * direction.getStepX();
         int pz = z + count * direction.getStepZ();
         if (!insideChunk(chunk, px, pz) || nearBuilding(buildings, px, y, pz, 4, 25)) break;
         int top = SurfaceGenerator.rockTop(region, px, pz);
         if (top < y - 2 || top > y - 1 || region.waterAt(px, pz) >= top || region.shoreLevelAt(px, pz) > 0) break;
         BlockState soil = level.getBlockState(pos.set(px, top, pz));
         if (!(isTreeSoil(soil, true) || soil.is(Blocks.DIRT) || soil.is(Blocks.ROOTED_DIRT) || soil.is(Blocks.COARSE_DIRT))
            || !level.getBlockState(pos.setY(y)).isAir()) break;
         boolean supported = top == y - 1;
         if ((!supported && !lastSupported) || (!supported && !level.getBlockState(pos.setY(y - 1)).isAir())) break;
         if (supported) contacts++;
         lastSupported = supported;
      }
      if (!lastSupported) count--;
      if (count < 4 || contacts < 3) return false;
      BlockState bark = Blocks.SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, direction.getAxis());
      BlockState exposed = Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, direction.getAxis());
      for (int i = 0; i < count; i++) {
         int px = x + i * direction.getStepX();
         int pz = z + i * direction.getStepZ();
         double roll = TerrainNoise.unit(TerrainNoise.hash(hash, 803L, i));
         level.setBlock(pos.set(px, y, pz), roll < 0.20 || i == count - 1 ? exposed : bark, 2);
         if (i > 0 && i < count - 1 && roll < 0.16 + 0.38 * shelter && level.getBlockState(pos.setY(y + 1)).isAir()) {
            BlockState moss = Blocks.MOSS_CARPET.defaultBlockState();
            if (moss.canSurvive(level, pos)) level.setBlock(pos, moss, 2);
         }
      }
      return true;
   }

   private static void plantBushes(WorldGenLevel var0, ChunkPos var1, AlpinaBiomeSource.WorldTerrain var2, RegionMap var3, List<BoundingBox> var4) {
      byte var5 = 6;
      int var6 = Math.floorDiv(var1.getMinBlockX(), var5);
      int var7 = Math.floorDiv(var1.getMaxBlockX(), var5);
      int var8 = Math.floorDiv(var1.getMinBlockZ(), var5);
      int var9 = Math.floorDiv(var1.getMaxBlockZ(), var5);
      MutableBlockPos var10 = new MutableBlockPos();

      for (int var11 = var8; var11 <= var9; var11++) {
         for (int var12 = var6; var12 <= var7; var12++) {
            long var13 = TerrainNoise.hash(var2.seed() + 1811L, var12, var11);
            int var15 = var12 * var5 + 1 + (int)Long.remainderUnsigned(var13, 4L);
            int var16 = var11 * var5 + 1 + (int)Long.remainderUnsigned(var13 >>> 16, 4L);
            if (var15 >= var1.getMinBlockX()
               && var15 <= var1.getMaxBlockX()
               && var16 >= var1.getMinBlockZ()
               && var16 <= var1.getMaxBlockZ()
               && var3.scottishWeightAt(var15, var16) < 0.45
               && (long)var15 * var15 + (long)var16 * var16 >= 6400L) {
               int var17 = SurfaceGenerator.rockTop(var3, var15, var16) + 1;
               if (var3.waterAt(var15, var16) < var17 - 1 && !nearBuilding(var4, var15, var17, var16, 4, 25)) {
                  double var18 = ScottishSurface.effectiveSnowLine(var2.climate(), var15, var16, var3.scottishWeightAt(var15, var16));
                  double var20 = var18 - 28.0;
                  double var22 = var3.slopeAt(var15, var16);
                  double var24 = var2.climate().forestCover(var15, var16, var17);
                  double var26 = TerrainNoise.unit(TerrainNoise.hash(var13, 1L, 0L));
                  boolean var28 = var17 >= var20 - 16.0 && var17 <= var20 + 24.0;
                  double var29 = var28 ? 0.14 : (var24 > -0.15 && var24 < 0.38 ? 0.085 : 0.035);
                  if (!var28 && AlpinaBiomeSource.openField(var2.seed(), var15, var16) > 0.25) {
                     var29 = 0.0;
                  }

                  if (!(var22 > (var28 ? 0.9 : 0.72)) && !(var26 >= var29)) {
                     BlockState var31 = var0.getBlockState(var10.set(var15, var17 - 1, var16));
                     if ((isTreeSoil(var31, true) || var31.is(Blocks.COARSE_DIRT)) && var0.getBlockState(var10.setY(var17)).isAir()) {
                        double var32 = TerrainNoise.unit(TerrainNoise.hash(var13, 2L, 0L));
                        Block var34 = Blocks.SPRUCE_LOG;
                        Block var35;
                        if (var28) {
                           var35 = Blocks.SPRUCE_LEAVES;
                        } else if (var17 < 170 && var24 < 0.16 && var32 < 0.45) {
                           var35 = var32 < 0.14 ? Blocks.FLOWERING_AZALEA_LEAVES : (var32 < 0.3 ? Blocks.AZALEA_LEAVES : Blocks.OAK_LEAVES);
                           var34 = Blocks.OAK_LOG;
                        } else {
                           var35 = var32 < 0.72 ? Blocks.SPRUCE_LEAVES : Blocks.OAK_LEAVES;
                           var34 = var32 < 0.72 ? Blocks.SPRUCE_LOG : Blocks.OAK_LOG;
                        }

                        BlockState var36 = (BlockState)var35.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
                        boolean var37 = var22 < 0.45 && TerrainNoise.unit(TerrainNoise.hash(var13, 3L, 0L)) < 0.38;
                        if (var37 && var0.getBlockState(var10.set(var15, var17 + 1, var16)).isAir()) {
                           var0.setBlock(var10.set(var15, var17, var16), var34.defaultBlockState(), 2);
                           var0.setBlock(var10.set(var15, var17 + 1, var16), var36, 2);
                        } else {
                           var0.setBlock(var10.set(var15, var17, var16), var36, 2);
                        }

                        for (Direction var39 : Plane.HORIZONTAL) {
                           if (TerrainNoise.unit(TerrainNoise.hash(var13, var39.get2DDataValue() + 10L, 0L)) < (var28 ? 0.65 : 0.52)) {
                              int var40 = var15 + var39.getStepX();
                              int var41 = var16 + var39.getStepZ();
                              if (var40 >= var1.getMinBlockX() && var40 <= var1.getMaxBlockX() && var41 >= var1.getMinBlockZ() && var41 <= var1.getMaxBlockZ()) {
                                 int var42 = SurfaceGenerator.rockTop(var3, var40, var41) + 1;
                                 if (Math.abs(var42 - var17) <= 1
                                    && var0.getBlockState(var10.set(var40, var42, var41)).isAir()
                                    && var0.getBlockState(var10.set(var40, var42 - 1, var41)).isFaceSturdy(var0, var10, Direction.UP)) {
                                    var0.setBlock(var10.set(var40, var42, var41), var36, 2);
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

   private static void plantBoulders(WorldGenLevel var0, ChunkPos var1, AlpinaBiomeSource.WorldTerrain var2, RegionMap var3, List<BoundingBox> var4) {
      byte var5 = 13;
      int var6 = Math.floorDiv(var1.getMinBlockX() - 2, var5);
      int var7 = Math.floorDiv(var1.getMaxBlockX() + 2, var5);
      int var8 = Math.floorDiv(var1.getMinBlockZ() - 2, var5);
      int var9 = Math.floorDiv(var1.getMaxBlockZ() + 2, var5);
      MutableBlockPos var10 = new MutableBlockPos();

      for (int var11 = var8; var11 <= var9; var11++) {
         for (int var12 = var6; var12 <= var7; var12++) {
            long var13 = TerrainNoise.hash(var2.seed() + 1847L, var12, var11);
            int var15 = var12 * var5 + 3 + (int)Long.remainderUnsigned(var13, 6L);
            int var16 = var11 * var5 + 3 + (int)Long.remainderUnsigned(var13 >>> 16, 6L);
            if ((long)var15 * var15 + (long)var16 * var16 >= 6400L) {
               RegionMap var17 = var2.terrain().regionAt(var15, var16);
               int var18 = SurfaceGenerator.rockTop(var17, var15, var16) + 1;
               if (var17.waterAt(var15, var16) < var18 - 1 && !(var18 > ScottishSurface.effectiveSnowLine(var2.climate(), var15, var16, var17.scottishWeightAt(var15, var16)) - 15.0)) {
                  double var19 = var17.slopeAt(var15, var16);
                  boolean var21 = var17.shoreLevelAt(var15, var16) != 0;
                  double var22 = var21 ? 0.22 : (var19 > 0.42 ? 0.18 : 0.11);
                  if (!(var19 > 0.62) && !(TerrainNoise.unit(TerrainNoise.hash(var13, 1L, 0L)) >= var22) && !nearBuilding(var4, var15, var18, var16, 4, 25)) {
                     BlockState var24 = null;
                     if (var15 >= var1.getMinBlockX() && var15 <= var1.getMaxBlockX() && var16 >= var1.getMinBlockZ() && var16 <= var1.getMaxBlockZ()) {
                        var24 = var0.getBlockState(var10.set(var15, var18 - 1, var16));
                        if (var24.is(Blocks.WATER) || var24.isAir()) {
                           continue;
                        }
                     }

                     double var25 = TerrainNoise.unit(TerrainNoise.hash(var13, 2L, 0L));
                     BlockState var27 = (var25 < 0.48 ? Blocks.ANDESITE : (var25 < 0.8 ? Blocks.COBBLESTONE : Blocks.STONE)).defaultBlockState();
                     BlockState var28 = (var25 < 0.65 ? Blocks.MOSSY_COBBLESTONE : Blocks.ANDESITE).defaultBlockState();

                     for (int var29 = -1; var29 <= 1; var29++) {
                        for (int var30 = -1; var30 <= 1; var30++) {
                           int var31 = var15 + var30;
                           int var32 = var16 + var29;
                           if (var31 >= var1.getMinBlockX() && var31 <= var1.getMaxBlockX() && var32 >= var1.getMinBlockZ() && var32 <= var1.getMaxBlockZ()) {
                              int var33 = var30 * var30 + var29 * var29;
                              if ((var33 != 2 || !(TerrainNoise.unit(TerrainNoise.hash(var13, var30 + 5L, var29 + 5L)) > 0.35))
                                 && (var33 != 1 || !(TerrainNoise.unit(TerrainNoise.hash(var13, var30 + 9L, var29 + 9L)) > 0.78))) {
                                 int var34 = findGroundTop(var0, var10, var31, var32, SurfaceGenerator.rockTop(var3, var31, var32));
                                 if (var34 != Integer.MIN_VALUE && var3.waterAt(var31, var32) < var34) {
                                    int var35 = var33 == 0
                                       ? 2
                                       : (var33 == 1 && TerrainNoise.unit(TerrainNoise.hash(var13, var30 + 13L, var29 + 13L)) < 0.42 ? 1 : 0);

                                    for (int var36 = -1; var36 <= var35; var36++) {
                                       var10.set(var31, var34 + var36, var32);
                                       BlockState var37 = var0.getBlockState(var10);
                                       if (var36 <= 0 || var37.isAir() || var37.canBeReplaced()) {
                                          BlockState var38 = var36 == var35 && var33 > 0 && TerrainNoise.unit(TerrainNoise.hash(var13, var31, var32)) < 0.45
                                             ? var28
                                             : var27;
                                          var0.setBlock(var10, var38, 2);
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

   private static void plantFallenLogs(WorldGenLevel var0, ChunkPos var1, AlpinaBiomeSource.WorldTerrain var2, RegionMap var3, List<BoundingBox> var4) {
      byte var5 = 18;
      int var6 = Math.floorDiv(var1.getMinBlockX() - 4, var5);
      int var7 = Math.floorDiv(var1.getMaxBlockX() + 4, var5);
      int var8 = Math.floorDiv(var1.getMinBlockZ() - 4, var5);
      int var9 = Math.floorDiv(var1.getMaxBlockZ() + 4, var5);
      MutableBlockPos var10 = new MutableBlockPos();

      for (int var11 = var8; var11 <= var9; var11++) {
         for (int var12 = var6; var12 <= var7; var12++) {
            long var13 = TerrainNoise.hash(var2.seed() + 1889L, var12, var11);
            int var15 = var12 * var5 + 4 + (int)Long.remainderUnsigned(var13, 8L);
            int var16 = var11 * var5 + 4 + (int)Long.remainderUnsigned(var13 >>> 16, 8L);
            if ((long)var15 * var15 + (long)var16 * var16 >= 6400L) {
               RegionMap var17 = var2.terrain().regionAt(var15, var16);
               int var18 = SurfaceGenerator.rockTop(var17, var15, var16);
               double var19 = var2.climate().forestCover(var15, var16, var18 + 1);
               double var21 = ScottishSurface.effectiveSnowLine(var2.climate(), var15, var16, var17.scottishWeightAt(var15, var16)) - 42.0;
               if (!(var19 <= 0.25)
                  && !(var18 + 1 >= var21 - 25.0)
                  && !(var17.slopeAt(var15, var16) >= 0.26)
                  && !(TerrainNoise.unit(TerrainNoise.hash(var13, 1L, 0L)) >= 0.22)
                  && !nearBuilding(var4, var15, var18 + 1, var16, 4, 25)) {
                  boolean var23 = (var13 & 1L) == 0L;
                  int var24 = 3 + (int)Long.remainderUnsigned(var13 >>> 8, 3L);
                  Axis var25 = var23 ? Axis.X : Axis.Z;
                  BlockState var26 = (BlockState)Blocks.SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, var25);

                  for (int var27 = 0; var27 < var24; var27++) {
                     int var28 = var15 + (var23 ? var27 : 0);
                     int var29 = var16 + (var23 ? 0 : var27);
                     if (var28 >= var1.getMinBlockX() && var28 <= var1.getMaxBlockX() && var29 >= var1.getMinBlockZ() && var29 <= var1.getMaxBlockZ()) {
                        int var30 = SurfaceGenerator.rockTop(var3, var28, var29);
                        if (Math.abs(var30 - var18) <= 0 && var3.waterAt(var28, var29) < var30) {
                           BlockState var31 = var0.getBlockState(var10.set(var28, var30, var29));
                           if ((isTreeSoil(var31, true) || var31.is(Blocks.DIRT)) && var0.getBlockState(var10.set(var28, var30 + 1, var29)).isAir()) {
                              var0.setBlock(var10, var26, 2);
                              double var32 = TerrainNoise.unit(TerrainNoise.hash(var13, var27 + 20L, 0L));
                              if (var0.getBlockState(var10.set(var28, var30 + 2, var29)).isAir()) {
                                 if (var32 < 0.42) {
                                    var0.setBlock(var10, Blocks.MOSS_CARPET.defaultBlockState(), 2);
                                 } else if (var32 < 0.56) {
                                    var0.setBlock(var10, Blocks.BROWN_MUSHROOM.defaultBlockState(), 2);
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

   private static int findGroundTop(WorldGenLevel var0, MutableBlockPos var1, int var2, int var3, int var4) {
      for (int var5 = var4 + 2; var5 >= var4 - 3; var5--) {
         BlockState var6 = var0.getBlockState(var1.set(var2, var5, var3));
         if ((
               var6.is(Blocks.GRASS_BLOCK)
                  || var6.is(Blocks.DIRT)
                  || var6.is(Blocks.COARSE_DIRT)
                  || var6.is(Blocks.PODZOL)
                  || var6.is(Blocks.MOSS_BLOCK)
                  || var6.is(Blocks.SAND)
                  || var6.is(Blocks.GRAVEL)
                  || var6.is(Blocks.STONE)
                  || var6.is(Blocks.ANDESITE)
            )
            && var0.getBlockState(var1.set(var2, var5 + 1, var3)).isAir()) {
            return var5;
         }
      }

      return Integer.MIN_VALUE;
   }

   private static void plantUndergrowth(WorldGenLevel var0, ChunkPos var1, AlpinaBiomeSource.WorldTerrain var2, RegionMap var3, List<BoundingBox> var4) {
      MutableBlockPos var5 = new MutableBlockPos();
      boolean var6 = var2.climate().broadMassifs();
      boolean ecosystems = var2.terrain().ecosystems();

      for (int var7 = var1.getMinBlockZ(); var7 <= var1.getMaxBlockZ(); var7++) {
         for (int var8 = var1.getMinBlockX(); var8 <= var1.getMaxBlockX(); var8++) {
            double sw = var3.scottishWeightAt(var8, var7);
            double vw = var3.volcanicWeightAt(var8, var7);
            double combW = sw + vw;
            if (combW > 0.05 && combW + 0.14 * TerrainNoise.sample(var2.seed() + 7501L, var8, var7, 24.0) >= 0.45) {
               continue;
            }
            long var9 = TerrainNoise.hash(var2.seed() + 1709L, var8, var7);
            double var11 = TerrainNoise.unit(var9);
            int var13 = SurfaceGenerator.rockTop(var3, var8, var7);
            int var14 = var13 + 1;
            int var15 = var3.waterAt(var8, var7);
            if (var6) {
               if (var15 > var13) {
                  if (var15 - var13 <= 5 && var13 + 1 < var15) {
                     double var51 = TerrainNoise.sample(var2.seed() + 1723L, var8, var7, 22.0);
                     if (var51 > 0.08 && var11 < 0.24) {
                        BlockState var54 = var0.getBlockState(var5.set(var8, var13, var7));
                        if ((var54.is(Blocks.SAND) || var54.is(Blocks.GRAVEL) || var54.is(Blocks.CLAY))
                           && var0.getBlockState(var5.setY(var14)).is(Blocks.WATER)) {
                           var0.setBlock(var5, Blocks.SEAGRASS.defaultBlockState(), 2);
                        }
                     }
                  }
               } else if (!nearBuilding(var4, var8, var14, var7, 1, 25)) {
                  int shore = var3.shoreLevelAt(var8, var7);
                  if (shore != 0 && var14 <= shore + 2) {
                     boolean var49 = isAdjacentWater(var0, var5, var8, var14 - 1, var7);
                     BlockState var17 = var0.getBlockState(var5.set(var8, var14 - 1, var7));
                     if (var49
                        && var0.getBlockState(var5.set(var8, var14, var7)).isAir()
                        && (var17.is(Blocks.SAND) || var17.is(Blocks.GRASS_BLOCK) || var17.is(Blocks.DIRT))) {
                        double var52 = TerrainNoise.sample(var2.seed() + 1727L, var8, var7, 18.0);
                        if (var52 > 0.14 && var11 < 0.42 && Blocks.SUGAR_CANE.defaultBlockState().canSurvive(var0, var5.set(var8, var14, var7))) {
                           int var56 = 2 + (TerrainNoise.unit(TerrainNoise.hash(var9, 4L, 0L)) < 0.45 ? 1 : 0);

                           for (int var21 = 0; var21 < var56; var21++) {
                              if (var0.getBlockState(var5.set(var8, var14 + var21, var7)).isAir()) {
                                 var0.setBlock(var5, Blocks.SUGAR_CANE.defaultBlockState(), 2);
                              }
                           }
                           continue;
                        }

                        if (var17.is(Blocks.GRASS_BLOCK) && var11 < 0.34) {
                           if (var11 < 0.04) {
                              var0.setBlock(var5.set(var8, var14, var7), Blocks.FIREFLY_BUSH.defaultBlockState(), 2);
                              continue;
                           }

                           if (var11 < 0.18 && var0.getBlockState(var5.set(var8, var14 + 1, var7)).isAir()) {
                              DoublePlantBlock.placeAt(var0, Blocks.TALL_GRASS.defaultBlockState(), var5.set(var8, var14, var7), 2);
                              continue;
                           }

                           var0.setBlock(var5.set(var8, var14, var7), Blocks.FERN.defaultBlockState(), 2);
                           continue;
                        }
                     }
                  }

                  double var50 = ScottishSurface.effectiveSnowLine(var2.climate(), var8, var7, var3.scottishWeightAt(var8, var7));
                  double var53 = var3.curvatureAt(var8, var7);
                  double var55 = var3.aspectAt(var8, var7);
                  double var57 = var3.detailAt(var8, var7);
                  double var24 = TerrainNoise.sample(var2.seed() + 617L, var8, var7, 37.0);
                  double var26 = Math.clamp(-var53 * 28.0 - var57 * 6.0, -44.0, 82.0);
                  double var28 = var50 - var26 + var55 * 22.0 + 7.0 * var24;
                  BlockState var30 = var0.getBlockState(var5.set(var8, var13, var7));
                  if (var0.getBlockState(var5.set(var8, var14, var7)).isAir()) {
                     if (var14 >= var28 - 18.0
                        && var14 <= var28 + 8.0
                        && var3.slopeAt(var8, var7) < 1.3
                        && (
                           var30.is(Blocks.GRASS_BLOCK)
                              || var30.is(Blocks.STONE)
                              || var30.is(Blocks.ANDESITE)
                              || var30.is(Blocks.TUFF)
                              || var30.is(Blocks.CALCITE)
                              || var30.is(Blocks.COBBLESTONE)
                              || var30.is(Blocks.GRAVEL)
                              || var30.is(Blocks.COARSE_DIRT)
                              || var30.is(Blocks.MOSS_BLOCK)
                              || var30.is(Blocks.PODZOL)
                        )) {
                        double var31 = TerrainNoise.smooth(var28 - 18.0, var28 + 1.0, var14);
                        double var33 = var31 * (var53 < 0.0 ? 0.94 : 0.72);
                        if (var11 < var33) {
                           int var35 = Math.clamp(
                              (long)(1 + (int)Math.floor(var31 * 5.0 * (0.55 + 0.45 * TerrainNoise.unit(TerrainNoise.hash(var9, 5L, 0L))))), 1, 6
                           );
                           BlockState var36 = (BlockState)Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, var35);
                           if (var36.canSurvive(var0, var5.set(var8, var14, var7))) {
                              var0.setBlock(var5, var36, 2);
                              continue;
                           }
                        }
                     }

                     if (!(var14 >= var28 - 1.0) && !(var11 > 0.78)) {
                        boolean var58 = isTreeSoil(var30, true) || var30.is(Blocks.COARSE_DIRT);
                        if (var58) {
                           double var32 = var2.climate().forestCover(var8, var7, var14);
                           double var34 = TerrainNoise.unit(TerrainNoise.hash(var9, 1L, 0L));
                           double var59 = TerrainNoise.unit(TerrainNoise.hash(var9, 2L, 0L));
                           double var38 = TerrainNoise.sample(var2.seed() + 1710L, var8, var7, 28.0);
                           Direction var40 = Direction.from2DDataValue((int)Long.remainderUnsigned(var9 >>> 8, 4L));
                           if (ecosystems && var14 < var28 - 27.0 && (long)var8 * var8 + (long)var7 * var7 >= 6400L
                              && var15 < var13 && shore == 0
                              && var32 + 0.22 * var3.borealPlainWeightAt(var8, var7) >= 0.14
                              && var34 < 0.75 && !var30.is(Blocks.COARSE_DIRT)) {
                              ForestEcology.Stand stand = ForestEcology.sample(var2.seed(), var8, var7, var2.climate().moisture(var8, var7), var53);
                              ForestEcology.Floor floor = stand.floor(var2.seed(), var8, var7, var34);
                              if (floor != ForestEcology.Floor.BASELINE && var3.slopeAt(var8, var7) < 0.54) {
                                 var5.set(var8, var14, var7);
                                 if (floor == ForestEcology.Floor.LITTER) {
                                    placeLeafLitter(var0, var5, var40, var59);
                                    if (!var0.getBlockState(var5).isAir()) continue;
                                 } else {
                                    BlockState plant = (floor == ForestEcology.Floor.MOSS ? Blocks.MOSS_CARPET : Blocks.FERN).defaultBlockState();
                                    if (plant.canSurvive(var0, var5)) {
                                       var0.setBlock(var5, plant, 2);
                                       continue;
                                    }
                                 }
                              }
                           }
                           if (!var30.is(Blocks.PODZOL) && !var30.is(Blocks.MOSS_BLOCK)) {
                              if (!var30.is(Blocks.COARSE_DIRT)) {
                                 if (var14 >= var28 - 24.0) {
                                    if (var34 < 0.34) {
                                       var0.setBlock(var5.set(var8, var14, var7), Blocks.SHORT_DRY_GRASS.defaultBlockState(), 2);
                                    } else if (var34 < 0.52) {
                                       var0.setBlock(var5.set(var8, var14, var7), Blocks.TALL_DRY_GRASS.defaultBlockState(), 2);
                                    } else if (var34 < 0.72) {
                                       var0.setBlock(var5.set(var8, var14, var7), Blocks.FERN.defaultBlockState(), 2);
                                    } else if (var34 < 0.88) {
                                       var0.setBlock(var5.set(var8, var14, var7), Blocks.SHORT_GRASS.defaultBlockState(), 2);
                                    } else if (var34 < 0.94) {
                                       var0.setBlock(
                                          var5.set(var8, var14, var7), (var59 < 0.55 ? Blocks.CORNFLOWER : Blocks.AZURE_BLUET).defaultBlockState(), 2
                                       );
                                    }
                                 } else if (var14 >= 200) {
                                    if (var34 < 0.38) {
                                       var0.setBlock(var5.set(var8, var14, var7), Blocks.FERN.defaultBlockState(), 2);
                                    } else if (var34 < 0.52 && var0.getBlockState(var5.set(var8, var14 + 1, var7)).isAir()) {
                                       DoublePlantBlock.placeAt(var0, Blocks.LARGE_FERN.defaultBlockState(), var5.set(var8, var14, var7), 2);
                                    } else if (var34 < 0.66 && var0.getBlockState(var5.set(var8, var14 + 1, var7)).isAir()) {
                                       DoublePlantBlock.placeAt(var0, Blocks.TALL_GRASS.defaultBlockState(), var5.set(var8, var14, var7), 2);
                                    } else if (var34 < 0.84) {
                                       var0.setBlock(var5.set(var8, var14, var7), Blocks.SHORT_GRASS.defaultBlockState(), 2);
                                    } else if (var34 < 0.89) {
                                       var0.setBlock(var5.set(var8, var14, var7), Blocks.BUSH.defaultBlockState(), 2);
                                    } else if (var38 > 0.08 && var34 < 0.96) {
                                       if (var59 < 0.35) {
                                          placeFlowerBed(var0, var5.set(var8, var14, var7), Blocks.WILDFLOWERS, var40, var59 * 3.0);
                                       } else {
                                          var0.setBlock(
                                             var5.set(var8, var14, var7), (var59 < 0.68 ? Blocks.AZURE_BLUET : Blocks.DANDELION).defaultBlockState(), 2
                                          );
                                       }
                                    }
                                 } else if (var32 >= 0.16) {
                                    double var60 = AlpinaBiomeSource.autumnField(var2.seed(), var8, var7);
                                    double var61 = TerrainNoise.smooth(0.22, 0.5, var60);
                                    if (var61 > 0.0 && var34 < 0.16 * var61) {
                                       placeLeafLitter(var0, var5.set(var8, var14, var7), var40, var59);
                                    } else if (var34 < 0.42) {
                                       var0.setBlock(var5.set(var8, var14, var7), Blocks.FERN.defaultBlockState(), 2);
                                    } else if (var34 < 0.56 && var0.getBlockState(var5.set(var8, var14 + 1, var7)).isAir()) {
                                       DoublePlantBlock.placeAt(var0, Blocks.LARGE_FERN.defaultBlockState(), var5.set(var8, var14, var7), 2);
                                    } else if (var34 < 0.61) {
                                       var0.setBlock(var5.set(var8, var14, var7), Blocks.BUSH.defaultBlockState(), 2);
                                    } else if (var34 < 0.65 && var38 > 0.12) {
                                       int var62 = var59 < 0.5 ? 2 : 3;
                                       var0.setBlock(
                                          var5.set(var8, var14, var7),
                                          (BlockState)Blocks.SWEET_BERRY_BUSH.defaultBlockState().setValue(SweetBerryBushBlock.AGE, var62),
                                          2
                                       );
                                    } else if (var34 < 0.9 || var38 > -0.25) {
                                       var0.setBlock(var5.set(var8, var14, var7), Blocks.SHORT_GRASS.defaultBlockState(), 2);
                                    }
                                 } else {
                                    double var41 = TerrainNoise.sample(var2.seed() + 1715L, var8, var7, 44.0);
                                    double var43 = TerrainNoise.sample(var2.seed() + 1716L, var8, var7, 26.0);
                                    double var45 = TerrainNoise.sample(var2.seed() + 1718L, var8, var7, 11.0);
                                    double var47 = TerrainNoise.smooth(-0.18, 0.52, var41);
                                    if (var47 > 0.0 && var34 < 0.26 + 0.54 * var47) {
                                       placeMeadowFlower(var0, var5.set(var8, var14, var7), var43, var45, var59, var40);
                                    } else if (var34 < 0.34 && var0.getBlockState(var5.set(var8, var14 + 1, var7)).isAir()) {
                                       DoublePlantBlock.placeAt(var0, Blocks.TALL_GRASS.defaultBlockState(), var5.set(var8, var14, var7), 2);
                                    } else if (var34 < 0.39) {
                                       var0.setBlock(var5.set(var8, var14, var7), Blocks.BUSH.defaultBlockState(), 2);
                                    } else if (var38 > -0.36 || var34 < 0.65) {
                                       var0.setBlock(var5.set(var8, var14, var7), Blocks.SHORT_GRASS.defaultBlockState(), 2);
                                    }
                                 }
                              } else if (var34 < 0.34) {
                                 var0.setBlock(var5.set(var8, var14, var7), Blocks.SHORT_DRY_GRASS.defaultBlockState(), 2);
                              } else if (var34 < 0.5) {
                                 var0.setBlock(var5.set(var8, var14, var7), Blocks.TALL_DRY_GRASS.defaultBlockState(), 2);
                              } else if (var34 < 0.68) {
                                 var0.setBlock(var5.set(var8, var14, var7), Blocks.FERN.defaultBlockState(), 2);
                              }
                           } else if (var34 < 0.07) {
                              var0.setBlock(var5.set(var8, var14, var7), (var59 < 0.68 ? Blocks.BROWN_MUSHROOM : Blocks.RED_MUSHROOM).defaultBlockState(), 2);
                           } else if (var34 < 0.22) {
                              placeLeafLitter(var0, var5.set(var8, var14, var7), var40, var59);
                           } else if (var34 < 0.44) {
                              var0.setBlock(var5.set(var8, var14, var7), Blocks.FERN.defaultBlockState(), 2);
                           } else if (var34 < 0.56 && var0.getBlockState(var5.set(var8, var14 + 1, var7)).isAir()) {
                              DoublePlantBlock.placeAt(var0, Blocks.LARGE_FERN.defaultBlockState(), var5.set(var8, var14, var7), 2);
                           } else if (var34 < 0.78) {
                              var0.setBlock(var5.set(var8, var14, var7), Blocks.SHORT_GRASS.defaultBlockState(), 2);
                           }
                        }
                     }
                  }
               }
            } else if (var11 <= 0.47
               && var15 < var14 - 1
               && !(var14 > ScottishSurface.effectiveSnowLine(var2.climate(), var8, var7, var3.scottishWeightAt(var8, var7)) - 13.0)
               && !nearBuilding(var4, var8, var14, var7, 1, 25)
               && var0.getBlockState(var5.set(var8, var14 - 1, var7)).is(Blocks.GRASS_BLOCK)
               && var0.getBlockState(var5.setY(var14)).isAir()) {
               double var16 = var2.climate().forestCover(var8, var7, var14);
               double var18 = TerrainNoise.unit(TerrainNoise.hash(var9, 1L, 0L));
               double var20 = TerrainNoise.sample(var2.seed() + 1710L, var8, var7, 28.0);
               Block var22 = Blocks.SHORT_GRASS;
               if (var16 > 0.02 && var18 < 0.35) {
                  var22 = Blocks.FERN;
               } else if (var16 < 0.16 && var20 > 0.1 && var18 < 0.23) {
                  var22 = var20 > 0.48 ? Blocks.OXEYE_DAISY : (var20 > 0.27 ? Blocks.AZURE_BLUET : Blocks.DANDELION);
               } else if (var20 < -0.32 && var18 > 0.44) {
                  continue;
               }

               var0.setBlock(var5, var22.defaultBlockState(), 2);
            }
         }
      }
   }

   private static void dustCanopies(WorldGenLevel var0, ChunkPos var1, AlpinaBiomeSource.WorldTerrain var2, RegionMap var3) {
      MutableBlockPos var4 = new MutableBlockPos();
      BlockState var5 = (BlockState)Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, 1);
      BlockState var6 = (BlockState)Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, 2);

      for (int var7 = var1.getMinBlockZ(); var7 <= var1.getMaxBlockZ(); var7++) {
         for (int var8 = var1.getMinBlockX(); var8 <= var1.getMaxBlockX(); var8++) {
            int var9 = var0.getHeight(Types.MOTION_BLOCKING, var8, var7) - 1;
            if (var9 > var0.getMinY()) {
               BlockState var10 = var0.getBlockState(var4.set(var8, var9, var7));
               if (var10.is(Blocks.SPRUCE_LEAVES)) {
                  double var24 = ScottishSurface.effectiveSnowLine(var2.climate(), var8, var7, var3.scottishWeightAt(var8, var7));
                  double var26 = TerrainNoise.smooth(var24 - 46.0, var24 + 4.0, var9);
                  if (var26 > 0.0) {
                     int var27 = SurfaceGenerator.rockTop(var3, var8, var7);
                     int var16 = Math.max(var27 + 2, var9 - 24);

                     for (int var17 = var9; var17 >= var16; var17--) {
                        if (var0.getBlockState(var4.set(var8, var17, var7)).is(Blocks.SPRUCE_LEAVES)
                           && var0.getBlockState(var4.set(var8, var17 + 1, var7)).isAir()) {
                           double var18 = TerrainNoise.smooth(var24 - 46.0, var24 + 4.0, var17) * (var17 == var9 ? 0.78 : 0.42);
                           long var20 = TerrainNoise.hash(var2.seed() + 1933L + var17 * 31L, var8, var7);
                           if (TerrainNoise.unit(var20) < var18) {
                              BlockState var22 = var17 == var9 && var26 > 0.65 && TerrainNoise.unit(var20 >>> 12) < 0.35 ? var6 : var5;
                              var0.setBlock(var4.set(var8, var17 + 1, var7), var22, 2);
                           }
                        }
                     }
                  }
               } else if (var10.is(Blocks.CHERRY_LEAVES)) {
                  int var23 = SurfaceGenerator.rockTop(var3, var8, var7);
                  if (var23 < var9 - 2
                     && var0.getBlockState(var4.set(var8, var23, var7)).is(Blocks.GRASS_BLOCK)
                     && var0.getBlockState(var4.set(var8, var23 + 1, var7)).isAir()) {
                     long var25 = TerrainNoise.hash(var2.seed() + 1949L, var8, var7);
                     if (TerrainNoise.unit(var25) < 0.28) {
                        Direction var14 = Direction.from2DDataValue((int)Long.remainderUnsigned(var25 >>> 8, 4L));
                        placeFlowerBed(var0, var4, Blocks.PINK_PETALS, var14, TerrainNoise.unit(var25 >>> 16));
                     }
                  }
               } else if (var10.is(Blocks.YELLOW_POPLAR_LEAVES)
                  || var10.is(Blocks.ORANGE_POPLAR_LEAVES)
                  || var10.is(Blocks.RED_POPLAR_LEAVES)
                  || var10.is(Blocks.BIRCH_LEAVES)
                  || var10.is(Blocks.OAK_LEAVES)
                  || var10.is(Blocks.DARK_OAK_LEAVES)
                  || var10.is(Blocks.AZALEA_LEAVES)) {
                  int var11 = SurfaceGenerator.rockTop(var3, var8, var7);
                  if (var11 < var9 - 2
                     && isTreeSoil(var0.getBlockState(var4.set(var8, var11, var7)), true)
                     && var0.getBlockState(var4.set(var8, var11 + 1, var7)).isAir()) {
                     boolean var12 = var10.is(Blocks.YELLOW_POPLAR_LEAVES) || var10.is(Blocks.ORANGE_POPLAR_LEAVES) || var10.is(Blocks.RED_POPLAR_LEAVES);
                     long var13 = TerrainNoise.hash(var2.seed() + 1973L, var8, var7);
                     if (TerrainNoise.unit(var13) < (var12 ? 0.32 : 0.14)) {
                        Direction var15 = Direction.from2DDataValue((int)Long.remainderUnsigned(var13 >>> 8, 4L));
                        placeLeafLitter(var0, var4, var15, TerrainNoise.unit(var13 >>> 16));
                     }
                  }
               }
            }
         }
      }
   }

   private static void placeMeadowFlower(WorldGenLevel var0, MutableBlockPos var1, double var2, double var4, double var6, Direction var8) {
      if (var2 > 0.45) {
         if (var6 < 0.09 && var0.getBlockState(var1.above()).isAir()) {
            DoublePlantBlock.placeAt(var0, Blocks.LILAC.defaultBlockState(), var1, 2);
         } else if (var6 < 0.56) {
            var0.setBlock(var1, Blocks.ALLIUM.defaultBlockState(), 2);
         } else {
            placeFlowerBed(var0, var1, Blocks.PINK_PETALS, var8, var6 * 2.0);
         }
      } else if (var2 > 0.14) {
         if (var6 < 0.5) {
            placeFlowerBed(var0, var1, Blocks.WILDFLOWERS, var8, var6 * 2.5);
         } else {
            var0.setBlock(var1, (var4 > 0.15 ? Blocks.GOLDEN_DANDELION : Blocks.DANDELION).defaultBlockState(), 2);
         }
      } else if (var2 > -0.18) {
         Block var9 = var6 < 0.48 ? Blocks.CORNFLOWER : (var4 > 0.2 ? Blocks.BLUE_ORCHID : Blocks.AZURE_BLUET);
         var0.setBlock(var1, var9.defaultBlockState(), 2);
      } else if (var2 > -0.46) {
         Block var10 = var6 < 0.46 ? Blocks.OXEYE_DAISY : (var6 < 0.78 ? Blocks.LILY_OF_THE_VALLEY : Blocks.WHITE_TULIP);
         var0.setBlock(var1, var10.defaultBlockState(), 2);
      } else if (var6 < 0.08 && var0.getBlockState(var1.above()).isAir()) {
         DoublePlantBlock.placeAt(var0, (var4 > 0.0 ? Blocks.PEONY : Blocks.ROSE_BUSH).defaultBlockState(), var1, 2);
      } else {
         var0.setBlock(var1, (var6 < 0.54 ? Blocks.POPPY : Blocks.PINK_TULIP).defaultBlockState(), 2);
      }
   }

   private static void placeFlowerBed(WorldGenLevel var0, MutableBlockPos var1, Block var2, Direction var3, double var4) {
      int var6 = Math.clamp((long)(2 + (int)Math.floor((var4 - Math.floor(var4)) * 3.0)), 1, 4);
      BlockState var7 = (BlockState)((BlockState)var2.defaultBlockState().setValue(FlowerBedBlock.FACING, var3)).setValue(FlowerBedBlock.AMOUNT, var6);
      if (var7.canSurvive(var0, var1)) {
         var0.setBlock(var1, var7, 2);
      }
   }

   private static void placeLeafLitter(WorldGenLevel var0, MutableBlockPos var1, Direction var2, double var3) {
      int var5 = Math.clamp((long)(1 + (int)Math.floor(var3 * 4.0)), 1, 4);
      BlockState var6 = (BlockState)((BlockState)Blocks.LEAF_LITTER.defaultBlockState().setValue(LeafLitterBlock.FACING, var2))
         .setValue(SegmentableBlock.AMOUNT, var5);
      if (var6.canSurvive(var0, var1)) {
         var0.setBlock(var1, var6, 2);
      }
   }

   private static boolean isAdjacentWater(WorldGenLevel var0, MutableBlockPos var1, int var2, int var3, int var4) {
      return var0.getBlockState(var1.set(var2 + 1, var3, var4)).is(Blocks.WATER)
         || var0.getBlockState(var1.set(var2 - 1, var3, var4)).is(Blocks.WATER)
         || var0.getBlockState(var1.set(var2, var3, var4 + 1)).is(Blocks.WATER)
         || var0.getBlockState(var1.set(var2, var3, var4 - 1)).is(Blocks.WATER);
   }

   private static List<BoundingBox> buildingsNear(WorldGenLevel var0, ChunkPos var1, StructureManager var2, int var3) {
      if (!var2.shouldGenerateStructures()) {
         return List.of();
      } else {
         ArrayList var4 = new ArrayList();
         HashMap<Structure, LongOpenHashSet> var5 = new HashMap<>();

         for (int var6 = -1; var6 <= 1; var6++) {
            for (int var7 = -1; var7 <= 1; var7++) {
               int var8 = var1.x() + var7;
               int var9 = var1.z() + var6;
               if (var0.hasChunk(var8, var9)) {
                  ChunkAccess var10 = var0.getChunk(var8, var9, ChunkStatus.STRUCTURE_REFERENCES, false);
                  if (var10 != null) {
                     for (Entry var12 : var10.getAllReferences().entrySet()) {
                        Structure var13 = (Structure)var12.getKey();
                        if (var13.step() == Decoration.SURFACE_STRUCTURES) {
                           LongOpenHashSet var14 = var5.computeIfAbsent(var13, var0x -> new LongOpenHashSet());
                           LongIterator var15 = ((LongSet)var12.getValue()).iterator();

                           while (var15.hasNext()) {
                              long var16 = var15.nextLong();
                              if (!var14.contains(var16)) {
                                 int var18 = ChunkPos.getX(var16);
                                 int var19 = ChunkPos.getZ(var16);
                                 if (var0.hasChunk(var18, var19)) {
                                    ChunkAccess var20 = var0.getChunk(var18, var19, ChunkStatus.STRUCTURE_STARTS, false);
                                    if (var20 != null) {
                                       var14.add(var16);
                                       StructureStart var21 = var2.getStartForStructure(var13, var20);
                                       if (var21 != null && var21.isValid()) {
                                          for (StructurePiece var23 : var21.getPieces()) {
                                             BoundingBox var24 = var23.getBoundingBox();
                                             if (var24.maxX() >= var1.getMinBlockX() - var3
                                                && var24.minX() <= var1.getMaxBlockX() + var3
                                                && var24.maxZ() >= var1.getMinBlockZ() - var3
                                                && var24.minZ() <= var1.getMaxBlockZ() + var3) {
                                                var4.add(var24);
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

         return var4;
      }
   }

   private static boolean nearBuilding(List<BoundingBox> var0, int var1, int var2, int var3, int var4, int var5) {
      for (BoundingBox var7 : var0) {
         int var8 = Math.max(0, Math.max(var7.minX() - var1, var1 - var7.maxX()));
         int var9 = Math.max(0, Math.max(var7.minZ() - var3, var3 - var7.maxZ()));
         if (var8 * var8 + var9 * var9 <= var4 * var4 && var2 >= var7.minY() - var5 && var2 <= var7.maxY() + 4) {
            return true;
         }
      }

      return false;
   }

   private static ResourceKey<Feature> tree(String var0) {
      return ResourceKey.create(Registries.FEATURE, Identifier.fromNamespaceAndPath("terra_alpina", var0));
   }
}
