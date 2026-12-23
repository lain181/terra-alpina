package dev.terraalpina.minecraft;

import dev.terraalpina.terrain.MathCompat;
import dev.terraalpina.terrain.RegionMap;
import dev.terraalpina.terrain.TerrainGenerator;
import java.util.Arrays;
import java.util.List;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.levelgen.GenerationStep.Decoration;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pools.FeaturePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool.Projection;
import net.minecraft.world.level.levelgen.structure.structures.JigsawStructure;

final class StructureSites {
   private static final int MAX_GRADING = 4;
   private static final int FOUNDATION_BLEND = 4;

   private StructureSites() {
   }

   private static boolean isSurfaceJigsaw(Structure structure) {
      return structure instanceof JigsawStructure && structure.step() == Decoration.SURFACE_STRUCTURES;
   }

   static boolean reject(StructureStart start, TerrainGenerator terrain) {
      if (start.isValid() && isSurfaceJigsaw(start.getStructure())) {
         for (StructurePiece piece : start.getPieces()) {
            BoundingBox box = piece.getBoundingBox();
            boolean rigid = piece instanceof PoolElementStructurePiece pool && needsFoundation(pool);
            int deck = rigid ? foundationTop((PoolElementStructurePiece)piece) : 0;

            for (int z = box.minZ(); z <= box.maxZ(); z++) {
               for (int x = box.minX(); x <= box.maxX(); x++) {
                  RegionMap map = terrain.regionAt(x, z);
                  int ground = SurfaceGenerator.rockTop(map, x, z);
                  if (map.waterAt(x, z) != 0 || map.slopeAt(x, z) > 0.48 || rigid && Math.abs(deck - ground) > MAX_GRADING) {
                     return true;
                  }
               }
            }
         }

         return false;
      } else {
         return false;
      }
   }

   static void grade(ChunkPos pos, StructureManager structures, int[] top) {
      List<StructureStart> starts = structures.startsForStructure(pos, StructureSites::isSurfaceJigsaw);
      if (!starts.isEmpty()) {
         int[] foundations = new int[256];
         int[] distances = new int[256];
         Arrays.fill(foundations, Integer.MIN_VALUE);
         Arrays.fill(distances, FOUNDATION_BLEND + 1);

         for (StructureStart start : starts) {
            for (StructurePiece piece : start.getPieces()) {
               if (piece instanceof PoolElementStructurePiece pool && needsFoundation(pool)) {
                  gradeFootprint(pos, pool.getBoundingBox(), foundationTop(pool), foundations, distances);
               }
            }
         }

         for (int i = 0; i < top.length; i++) {
            if (foundations[i] != Integer.MIN_VALUE) {
               int distance = distances[i];
               if (distance == 0) {
                  top[i] = foundations[i];
               } else {
                  int change = MathCompat.clamp(foundations[i] - top[i], -MAX_GRADING, MAX_GRADING);
                  top[i] += (int) Math.round(change * (FOUNDATION_BLEND + 1.0 - distance) / (FOUNDATION_BLEND + 1.0));
               }
            }
         }
      }
   }

   static boolean[] surfaceFootprints(ChunkPos pos, StructureManager structures) {
      List<StructureStart> starts = structures.startsForStructure(pos, structure -> structure.step() == Decoration.SURFACE_STRUCTURES);
      if (starts.isEmpty()) {
         return null;
      } else {
         boolean[] protectedColumns = new boolean[256];

         for (StructureStart start : starts) {
            for (StructurePiece piece : start.getPieces()) {
               BoundingBox box = piece.getBoundingBox();
               int x0 = Math.max(box.minX() - 3, pos.getMinBlockX());
               int x1 = Math.min(box.maxX() + 3, pos.getMaxBlockX());
               int z0 = Math.max(box.minZ() - 3, pos.getMinBlockZ());
               int z1 = Math.min(box.maxZ() + 3, pos.getMaxBlockZ());

               for (int z = z0; z <= z1; z++) {
                  for (int x = x0; x <= x1; x++) {
                     protectedColumns[(z & 15) << 4 | x & 15] = true;
                  }
               }
            }
         }

         return protectedColumns;
      }
   }

   private static boolean needsFoundation(PoolElementStructurePiece piece) {
      return piece.getElement().getProjection() == Projection.RIGID && !(piece.getElement() instanceof FeaturePoolElement);
   }

   private static int foundationTop(PoolElementStructurePiece piece) {
      return piece.getBoundingBox().minY() + piece.getElement().getGroundLevelDelta() - 1;
   }

   private static void gradeFootprint(ChunkPos pos, BoundingBox box, int deck, int[] foundations, int[] distances) {
      int minX = Math.max(box.minX() - FOUNDATION_BLEND, pos.getMinBlockX());
      int maxX = Math.min(box.maxX() + FOUNDATION_BLEND, pos.getMaxBlockX());
      int minZ = Math.max(box.minZ() - FOUNDATION_BLEND, pos.getMinBlockZ());
      int maxZ = Math.min(box.maxZ() + FOUNDATION_BLEND, pos.getMaxBlockZ());

      for (int z = minZ; z <= maxZ; z++) {
         for (int x = minX; x <= maxX; x++) {
            int index = (z & 15) << 4 | x & 15;
            int dx = Math.max(0, Math.max(box.minX() - x, x - box.maxX()));
            int dz = Math.max(0, Math.max(box.minZ() - z, z - box.maxZ()));
            int distance = Math.max(dx, dz);
            if (distance < distances[index] || distance == distances[index] && deck > foundations[index]) {
               distances[index] = distance;
               foundations[index] = deck;
            }
         }
      }
   }
}
