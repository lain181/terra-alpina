package dev.terraalpina.minecraft;

import dev.terraalpina.terrain.TerrainNoise;
import it.unimi.dsi.fastutil.ints.IntListIterator;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.StructureTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.GenerationStep.Decoration;
import net.minecraft.world.level.levelgen.Heightmap.Types;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.levelgen.feature.TreeFeature;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;

final class VillageTrees {
   private static final ResourceKey<ConfiguredFeature<?, ?>> OAK = tree("village_oak_compact");
   private static final ResourceKey<ConfiguredFeature<?, ?>> ACACIA = tree("village_acacia_compact");
   private static final ResourceKey<ConfiguredFeature<?, ?>> SPRUCE = tree("village_spruce");
   private static final ResourceKey<ConfiguredFeature<?, ?>> PINE = tree("village_pine");

   private VillageTrees() {
   }

   static void decorate(WorldGenLevel level, ChunkPos pos, StructureManager structures, ChunkGenerator generator) {
      if (structures.shouldGenerateStructures()) {
         Registry<Structure> structureReg = structures.registryAccess().registryOrThrow(Registries.STRUCTURE);
         List<StructureStart> starts = structures.startsForStructure(pos, s -> s.step() == Decoration.SURFACE_STRUCTURES);
         List<StructureStart> villages = starts.stream().filter(start -> structureReg.wrapAsHolder(start.getStructure()).is(StructureTags.VILLAGE)).toList();
         if (!villages.isEmpty()) {
            ArrayList<BoundingBox> boxes = new ArrayList<>();

            for (StructureStart start : starts) {
               for (StructurePiece piece : start.getPieces()) {
                  BoundingBox box = piece.getBoundingBox();
                  if (intersects(box, pos.getMinBlockX(), pos.getMinBlockZ(), pos.getMaxBlockX(), pos.getMaxBlockZ())) {
                     boxes.add(box);
                  }
               }
            }

            RandomSource random = RandomSource.create(TerrainNoise.hash(level.getSeed() + 4679L, pos.x, pos.z));
            Registry<ConfiguredFeature<?, ?>> features = level.registryAccess().registryOrThrow(Registries.CONFIGURED_FEATURE);

            for (StructureStart village : villages) {
               Holder<Structure> holder = structureReg.wrapAsHolder(village.getStructure());
               String keyPath = holder.unwrapKey().map(k -> k.location().getPath()).orElse("");
               if (!holder.is(StructureTags.ON_DESERT_VILLAGE_MAPS) && !keyPath.contains("desert")) {
                  byte margin = 4;
                  int span = 16 - 2 * margin;
                  BoundingBox total = StructurePiece.createBoundingBox(village.getPieces().stream());
                  List<BoundingBox> nearby = village.getPieces()
                     .stream()
                     .map(StructurePiece::getBoundingBox)
                     .filter(b -> intersects(b, pos.getMinBlockX() - 8, pos.getMinBlockZ() - 8, pos.getMaxBlockX() + 8, pos.getMaxBlockZ() + 8))
                     .toList();
                  if (!nearby.isEmpty()) {
                     ResourceKey<ConfiguredFeature<?, ?>> chosen = OAK;
                     if (holder.is(StructureTags.ON_SAVANNA_VILLAGE_MAPS) || keyPath.contains("savanna")) {
                        chosen = ACACIA;
                     } else if (holder.is(StructureTags.ON_SNOWY_VILLAGE_MAPS) || keyPath.contains("snowy")) {
                        chosen = SPRUCE;
                     } else if (holder.is(StructureTags.ON_TAIGA_VILLAGE_MAPS) || keyPath.contains("taiga")) {
                        chosen = random.nextBoolean() ? SPRUCE : PINE;
                     }

                     ConfiguredFeature<?, ?> feature = features.getOrThrow(chosen);
                     IntListIterator it = Util.toShuffledList(IntStream.range(0, span * span), random).iterator();

                     while (it.hasNext()) {
                        int idx = it.nextInt();
                        int wx = pos.getMinBlockX() + margin + idx % span;
                        int wz = pos.getMinBlockZ() + margin + idx / span;
                        if (intersects(total, wx, wz, wx, wz)
                           && nearVillagePiece(nearby, wx, wz)
                           && clearOfPieces(boxes, wx, wz, margin)
                           && plant(level, generator, feature, random, wx, wz)) {
                           return;
                        }
                     }
                  }
               }
            }
         }
      }
   }

   private static boolean nearVillagePiece(List<BoundingBox> boxes, int x, int z) {
      for (BoundingBox box : boxes) {
         int dx = Math.max(0, Math.max(box.minX() - x, x - box.maxX()));
         int dz = Math.max(0, Math.max(box.minZ() - z, z - box.maxZ()));
         if (dx * dx + dz * dz <= 64) {
            return true;
         }
      }
      return false;
   }

   private static boolean clearOfPieces(List<BoundingBox> boxes, int x, int z, int pad) {
      for (BoundingBox box : boxes) {
         if (intersects(box, x - pad, z - pad, x + pad, z + pad)) {
            return false;
         }
      }
      return true;
   }

   private static boolean intersects(BoundingBox box, int minX, int minZ, int maxX, int maxZ) {
      return box.minX() <= maxX && box.maxX() >= minX && box.minZ() <= maxZ && box.maxZ() >= minZ;
   }

   private static boolean plant(WorldGenLevel level, ChunkGenerator generator, ConfiguredFeature<?, ?> feature, RandomSource random, int x, int z) {
      int y = level.getHeight(Types.MOTION_BLOCKING, x, z);
      BlockPos pos = new BlockPos(x, y, z);
      BlockState below = level.getBlockState(pos.below());
      if (below.is(Blocks.SNOW)) {
         pos = pos.below();
         below = level.getBlockState(pos.below());
      }

      if (!below.is(Blocks.GRASS_BLOCK) && !below.is(Blocks.PODZOL) && !below.is(BlockTags.DIRT)) {
         return false;
      } else {
         BlockState cur = level.getBlockState(pos);
         boolean hasSnow = cur.is(Blocks.SNOW);
         if (cur.getFluidState().isEmpty() && (hasSnow || TreeFeature.validTreePos(level, pos))) {
            if (hasSnow && !level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2)) {
               return false;
            } else if (feature.place(level, generator, random, pos)) {
               return true;
            } else {
               if (hasSnow) {
                  level.setBlock(pos, cur, 2);
               }
               return false;
            }
         } else {
            return false;
         }
      }
   }

   private static ResourceKey<ConfiguredFeature<?, ?>> tree(String path) {
      return ResourceKey.create(Registries.CONFIGURED_FEATURE, ResourceLocation.fromNamespaceAndPath("terra_alpina", path));
   }
}
