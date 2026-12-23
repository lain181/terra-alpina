package dev.terraalpina.minecraft;

import dev.terraalpina.terrain.MathCompat;
import dev.terraalpina.terrain.TerrainNoise;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder.Reference;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;

final class TrialCover {
   static final ResourceKey<Structure> TRIALS = ResourceKey.create(Registries.STRUCTURE, new ResourceLocation("trial_chambers"));
   static final TrialCover EMPTY = new TrialCover(0, new BitSet[0], new BitSet[0]);
   private static final int SHELL = 7;
   private static final int PADDING = 16;
   private static final int REFERENCE_RANGE = 8;
   private static final long SHELL_SALT = 3655287157789695058L;
   private static final long COLUMN_SALT = -9173855447961294435L;
   private final int bottom;
   private final BitSet[] columns;
   private final BitSet[] rims;

   private TrialCover(int var1, BitSet[] var2, BitSet[] var3) {
      this.bottom = var1;
      this.columns = var2;
      this.rims = var3;
   }

   static void addShellReferences(WorldGenLevel var0, StructureManager var1, ChunkAccess var2) {
      Optional<Reference<Structure>> var3 = var1.registryAccess().lookupOrThrow(Registries.STRUCTURE).get(TRIALS);
      if (!var3.isEmpty()) {
         Structure var4 = var3.orElseThrow().value();
         ChunkPos var5 = var2.getPos();

         for (int var6 = var5.z - 8; var6 <= var5.z + 8; var6++) {
            for (int var7 = var5.x - 8; var7 <= var5.x + 8; var7++) {
               ChunkAccess nearChunk = var0.getChunk(var7, var6);
               StructureStart var8 = var1.getStartForStructure(SectionPos.bottomOf(nearChunk), var4, nearChunk);
               if (var8 != null && var8.isValid()) {
                  BoundingBox var9 = var8.getBoundingBox();
                  if (intersects(var5, var9, 16) && !intersects(var5, var9, 0)) {
                     var1.addReferenceForStructure(SectionPos.bottomOf(nearChunk), var4, ChunkPos.asLong(var7, var6), var2);
                  }
               }
            }
         }
      }
   }

   private static boolean intersects(ChunkPos var0, BoundingBox var1, int var2) {
      return var1.intersects(var0.getMinBlockX() - var2, var0.getMinBlockZ() - var2, var0.getMaxBlockX() + var2, var0.getMaxBlockZ() + var2);
   }

   static TrialCover plan(ChunkAccess var0, StructureManager var1, long var2, int[] var4, boolean var5) {
      if (var0.getAllReferences().isEmpty()) {
         return EMPTY;
      } else {
         Optional<Reference<Structure>> var6 = var1.registryAccess().lookupOrThrow(Registries.STRUCTURE).get(TRIALS);
         if (var6.isEmpty()) {
            return EMPTY;
         } else {
            ChunkPos var7 = var0.getPos();
            List<StructureStart> var8 = var1.startsForStructure(SectionPos.of(var7, 0), var6.orElseThrow().value());
            if (var8.isEmpty()) {
               return EMPTY;
            } else {
               TrialCover var9 = new TrialCover(var0.getMinBuildHeight(), new BitSet[256], new BitSet[256]);

               for (StructureStart var11 : var8) {
                  BoundingBox var12 = var11.getBoundingBox();
                  if (var5) {
                     for (TrialCover.Spine var14 : spines(var11)) {
                        var9.rockSpine(var0, var12, var14, var2, var4);
                     }
                  }

                  for (StructurePiece var20 : var11.getPieces()) {
                     var9.wrapPiece(var0, var12, var20.getBoundingBox(), var2, var5);
                  }
               }

               for (StructureStart var16 : var8) {
                  for (StructurePiece var19 : var16.getPieces()) {
                     var9.clearRims(var7, var19.getBoundingBox());
                  }
               }

               return var9;
            }
         }
      }
   }

   private void wrapPiece(ChunkAccess var1, BoundingBox var2, BoundingBox var3, long var4, boolean var6) {
      ChunkPos var7 = var1.getPos();
      int var8 = var6 ? 16 : 11;
      int var9 = Math.max(var7.getMinBlockX(), Math.max(var3.minX() - var8, var2.minX() - (var6 ? var8 : 0)));
      int var10 = Math.min(var7.getMaxBlockX(), Math.min(var3.maxX() + var8, var2.maxX() + (var6 ? var8 : 0)));
      int var11 = Math.max(var7.getMinBlockZ(), Math.max(var3.minZ() - var8, var2.minZ() - (var6 ? var8 : 0)));
      int var12 = Math.min(var7.getMaxBlockZ(), Math.min(var3.maxZ() + var8, var2.maxZ() + (var6 ? var8 : 0)));
      int var13 = var6 ? 7 : 0;

      for (int var14 = var11; var14 <= var12; var14++) {
         for (int var15 = var9; var15 <= var10; var15++) {
            int var16 = Math.max(0, Math.max(var3.minX() - var15, var15 - var3.maxX()) - var13);
            int var17 = Math.max(0, Math.max(var3.minZ() - var14, var14 - var3.maxZ()) - var13);
            double var18 = TerrainNoise.sample(var4 ^ 3655287157789695058L, var15, var14, var6 ? 12.0 : 9.0);
            double var20 = var6 ? 6.2 + 2.3 * var18 : 8.0 + 3.0 * var18;
            double var22 = (var16 * var16 + var17 * var17) / (var20 * var20);
            if (!(var22 > 1.0)) {
               double var24 = Math.sqrt(1.0 - var22);
               int var26 = var6 ? 7 + (int)(8.0 * var24 + Math.max(0.0, var18 * 2.0)) : (int)(6.0 + 22.0 * var24 + 3.0 * var18);
               int var27 = var6 ? 7 + (int)(6.0 * var24 + Math.max(0.0, var18 * 2.0)) : (int)(5.0 + 10.0 * var24 + 4.0 * var18);
               int var28 = Math.max(this.bottom, var3.minY() - var26);
               int var29 = Math.min(var1.getMaxBuildHeight() - 1, var3.maxY() + var27);
               if (var28 <= var29) {
                  int var30 = index(var15, var14);
                  this.mark(this.columns, var30, var28, var29);
                  if (var22 > 0.56) {
                     this.mark(this.rims, var30, var28, var29);
                  } else {
                     this.mark(this.rims, var30, var28, var28);
                     this.mark(this.rims, var30, var29, var29);
                  }
               }
            }
         }
      }
   }

   private static List<TrialCover.Spine> spines(StructureStart var0) {
      BoundingBox var1 = var0.getBoundingBox();
      BlockPos var2 = var1.getCenter();
      ArrayList<TrialCover.Spine> var3 = new ArrayList<>();
      var3.add(
         new TrialCover.Spine(
            var2.getX(), var2.getY(), var2.getZ(), MathCompat.clamp(var1.getXSpan() * 0.35, 16.0, 43.0), MathCompat.clamp(var1.getZSpan() * 0.35, 16.0, 43.0)
         )
      );

      for (BoundingBox var6 : var0.getPieces()
         .stream()
         .map(var0x -> var0x.getBoundingBox())
         .filter(var0x -> var0x.getXSpan() >= 13 && var0x.getZSpan() >= 13)
         .sorted(Comparator.<BoundingBox>comparingInt(var0x -> var0x.getXSpan() * var0x.getZSpan()).reversed())
         .toList()) {
         BlockPos var7 = var6.getCenter();
         if (var3.stream().noneMatch(var1x -> var1x.distance(var7.getX(), var7.getZ()) < 0.78)) {
            var3.add(
               new TrialCover.Spine(
                  var7.getX(),
                  var7.getY(),
                  var7.getZ(),
                  MathCompat.clamp(var6.getXSpan() * 0.72 + 8.0, 16.0, 34.0),
                  MathCompat.clamp(var6.getZSpan() * 0.72 + 8.0, 16.0, 34.0)
               )
            );
         }
      }

      return var3;
   }

   private void rockSpine(ChunkAccess var1, BoundingBox var2, TrialCover.Spine var3, long var4, int[] var6) {
      ChunkPos var7 = var1.getPos();
      int var8 = Math.max(var7.getMinBlockX(), var2.minX() - 16);
      int var9 = Math.min(var7.getMaxBlockX(), var2.maxX() + 16);
      int var10 = Math.max(var7.getMinBlockZ(), var2.minZ() - 16);
      int var11 = Math.min(var7.getMaxBlockZ(), var2.maxZ() + 16);
      double var12 = TerrainNoise.unit(TerrainNoise.hash(var4, var3.x, var3.z)) * (Math.PI * 2);
      double var14 = Math.cos(var12);
      double var16 = Math.sin(var12);

      for (int var18 = var10; var18 <= var11; var18++) {
         for (int var19 = var8; var19 <= var9; var19++) {
            if (!(Math.abs(var19 - var3.x) > var3.rx * 1.29 + 10.0) && !(Math.abs(var18 - var3.z) > var3.rz * 1.29 + 10.0)) {
               int var20 = index(var19, var18);
               double var21 = TerrainNoise.sample(var4 ^ -9173855447961294435L, var19, var18, 13.0);

               for (int var23 = this.bottom + 5; var23 <= Math.min(var1.getMaxBuildHeight() - 1, var6[var20] - 11); var23++) {
                  double var24 = 6.1 * Math.sin((var23 - var3.y) * 0.033) + 2.6 * Math.sin(var23 * 0.081 + var12);
                  double var26 = 0.81
                     + 0.19 * TerrainNoise.smooth(16.0, 73.0, Math.abs(var23 - var3.y))
                     + 0.13 * var21
                     + 0.048 * Math.sin(var23 * 0.13 + var12);
                  double var28 = var3.distance(var19 - var14 * var24, var18 - var16 * var24);
                  if (var28 <= var26 * var26) {
                     this.mark(this.columns, var20, var23, var23);
                     if (var28 > (var26 - 0.1) * (var26 - 0.1)) {
                        this.mark(this.rims, var20, var23, var23);
                     }
                  }
               }
            }
         }
      }
   }

   private void clearRims(ChunkPos var1, BoundingBox var2) {
      if (var2.maxY() >= this.bottom) {
         for (int var3 = Math.max(var1.getMinBlockZ(), var2.minZ()); var3 <= Math.min(var1.getMaxBlockZ(), var2.maxZ()); var3++) {
            for (int var4 = Math.max(var1.getMinBlockX(), var2.minX()); var4 <= Math.min(var1.getMaxBlockX(), var2.maxX()); var4++) {
               BitSet var5 = this.rims[index(var4, var3)];
               if (var5 != null) {
                  var5.clear(Math.max(0, var2.minY() - this.bottom), var2.maxY() - this.bottom + 1);
               }
            }
         }
      }
   }

   private void mark(BitSet[] var1, int var2, int var3, int var4) {
      if (var1[var2] == null) {
         var1[var2] = new BitSet();
      }

      var1[var2].set(var3 - this.bottom, var4 - this.bottom + 1);
   }

   private static int index(int var0, int var1) {
      return (var1 & 15) * 16 + (var0 & 15);
   }

   boolean covers(int var1, int var2, int var3) {
      return this.marked(this.columns, var1, var2, var3);
   }

   boolean exposedRim(int var1, int var2, int var3) {
      return this.marked(this.rims, var1, var2, var3);
   }

   private boolean marked(BitSet[] var1, int var2, int var3, int var4) {
      if (var1.length != 0 && var3 >= this.bottom) {
         BitSet var5 = var1[index(var2, var4)];
         return var5 != null && var5.get(var3 - this.bottom);
      } else {
         return false;
      }
   }

   private record Spine(int x, int y, int z, double rx, double rz) {
      double distance(double var1, double var3) {
         double var5 = (var1 - this.x) / this.rx;
         double var7 = (var3 - this.z) / this.rz;
         return var5 * var5 + var7 * var7;
      }
   }
}
