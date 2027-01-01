package dev.terraalpina.minecraft;

import dev.terraalpina.terrain.TerrainNoise;
import it.unimi.dsi.fastutil.ints.IntListIterator;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.StructureTags;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Util;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.GenerationStep.Decoration;
import net.minecraft.world.level.levelgen.Heightmap.Types;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.TreeFeature;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;

final class VillageTrees {
   private static final int VILLAGE_PIECE_DISTANCE = 8;
   private static final ResourceKey<Feature> OAK = tree("village_oak_compact");
   private static final ResourceKey<Feature> ACACIA = tree("village_acacia_compact");
   private static final ResourceKey<Feature> SPRUCE = tree("village_spruce");
   private static final ResourceKey<Feature> PINE = tree("village_pine");
   private static final int CROWN_RADIUS = 4;

   private VillageTrees() {
   }

   static void decorate(WorldGenLevel var0, ChunkPos var1, StructureManager var2, ChunkGenerator var3) {
      if (var2.shouldGenerateStructures()) {
         Registry<net.minecraft.world.level.levelgen.structure.Structure> var4 = var2.registryAccess().lookupOrThrow(Registries.STRUCTURE);
         List<StructureStart> var5 = var2.startsForStructure(var1.x(), var1.z(), var0x -> var0x.step() == Decoration.SURFACE_STRUCTURES);
         List<StructureStart> var6 = var5.stream().filter(var1x -> var4.wrapAsHolder(var1x.getStructure()).is(StructureTags.VILLAGE)).toList();
         if (!var6.isEmpty()) {
            ArrayList<BoundingBox> var7 = new ArrayList<>();

            for (StructureStart var9 : var5) {
               for (StructurePiece var11 : var9.getPieces()) {
                  BoundingBox var12 = var11.getBoundingBox();
                  if (intersects(var12, var1.getMinBlockX(), var1.getMinBlockZ(), var1.getMaxBlockX(), var1.getMaxBlockZ())) {
                     var7.add(var12);
                  }
               }
            }

            RandomSource var23 = RandomSource.create(TerrainNoise.hash(var0.getSeed() + 4679L, var1.x(), var1.z()));
            Registry<Feature> var24 = var0.registryAccess().lookupOrThrow(Registries.FEATURE);

            for (StructureStart var26 : var6) {
               Holder<net.minecraft.world.level.levelgen.structure.Structure> var27 = var4.wrapAsHolder(var26.getStructure());
               if (!var27.is(StructureTags.ON_DESERT_VILLAGE_MAPS)) {
                  byte var13 = 4;
                  int var14 = 16 - 2 * var13;
                  BoundingBox var15 = StructurePiece.createBoundingBox(var26.getPieces().stream());
                  List<BoundingBox> var16 = var26.getPieces()
                     .stream()
                     .<BoundingBox>map(StructurePiece::getBoundingBox)
                     .filter(var1x -> intersects(var1x, var1.getMinBlockX() - 8, var1.getMinBlockZ() - 8, var1.getMaxBlockX() + 8, var1.getMaxBlockZ() + 8))
                     .toList();
                  if (!var16.isEmpty()) {
                     ResourceKey var17 = OAK;
                     if (var27.is(StructureTags.ON_SAVANNA_VILLAGE_MAPS)) {
                        var17 = ACACIA;
                     } else if (var27.is(StructureTags.ON_SNOWY_VILLAGE_MAPS)) {
                        var17 = SPRUCE;
                     } else if (var27.is(StructureTags.ON_TAIGA_VILLAGE_MAPS)) {
                        var17 = var23.nextBoolean() ? SPRUCE : PINE;
                     }

                     if (var17 == PINE && var3.getBiomeSource() instanceof AlpinaBiomeSource alpina)
                        var17 = dev.terraalpina.minecraft.tree.WoodlandTreeKeys.forGeneration(PINE, alpina.world().terrain().generation());
                     Feature var18 = (Feature)var24.getOrThrow(var17).value();
                     IntListIterator var19 = Util.toShuffledList(IntStream.range(0, var14 * var14), var23).iterator();

                     while (var19.hasNext()) {
                        int var20 = (Integer)var19.next();
                        int var21 = var1.getMinBlockX() + var13 + var20 % var14;
                        int var22 = var1.getMinBlockZ() + var13 + var20 / var14;
                        if (intersects(var15, var21, var22, var21, var22)
                           && nearVillagePiece(var16, var21, var22)
                           && clearOfPieces(var7, var21, var22, var13)
                           && plant(var0, var3, var18, var23, var21, var22)) {
                           return;
                        }
                     }
                  }
               }
            }
         }
      }
   }

   private static boolean nearVillagePiece(List<BoundingBox> var0, int var1, int var2) {
      for (BoundingBox var4 : var0) {
         int var5 = Math.max(0, Math.max(var4.minX() - var1, var1 - var4.maxX()));
         int var6 = Math.max(0, Math.max(var4.minZ() - var2, var2 - var4.maxZ()));
         if (var5 * var5 + var6 * var6 <= 64) {
            return true;
         }
      }

      return false;
   }

   private static boolean clearOfPieces(List<BoundingBox> var0, int var1, int var2, int var3) {
      for (BoundingBox var5 : var0) {
         if (intersects(var5, var1 - var3, var2 - var3, var1 + var3, var2 + var3)) {
            return false;
         }
      }

      return true;
   }

   private static boolean intersects(BoundingBox var0, int var1, int var2, int var3, int var4) {
      return var0.minX() <= var3 && var0.maxX() >= var1 && var0.minZ() <= var4 && var0.maxZ() >= var2;
   }

   private static boolean plant(WorldGenLevel var0, ChunkGenerator var1, Feature var2, RandomSource var3, int var4, int var5) {
      int var6 = var0.getHeight(Types.MOTION_BLOCKING, var4, var5);
      BlockPos var7 = new BlockPos(var4, var6, var5);
      BlockState var8 = var0.getBlockState(var7.below());
      if (var8.is(Blocks.SNOW)) {
         var7 = var7.below();
         var8 = var0.getBlockState(var7.below());
      }

      if (!var8.is(Blocks.GRASS_BLOCK) && !var8.is(Blocks.PODZOL) && !var8.is(BlockTags.DIRT)) {
         return false;
      } else {
         BlockState var9 = var0.getBlockState(var7);
         boolean var10 = var9.is(Blocks.SNOW);
         if (var9.getFluidState().isEmpty() && (var10 || TreeFeature.validTreePos(var0, var7))) {
            if (var10 && !var0.setBlock(var7, Blocks.AIR.defaultBlockState(), 2)) {
               return false;
            } else if (var2.place(var0, var1, var3, var7)) {
               return true;
            } else {
               if (var10) {
                  var0.setBlock(var7, var9, 2);
               }

               return false;
            }
         } else {
            return false;
         }
      }
   }

   private static ResourceKey<Feature> tree(String var0) {
      return ResourceKey.create(Registries.FEATURE, Identifier.fromNamespaceAndPath("terra_alpina", var0));
   }
}
