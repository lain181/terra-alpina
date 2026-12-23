package dev.terraalpina.minecraft;

import dev.terraalpina.terrain.TerrainNoise;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientChunkCache;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.dimension.DimensionType;

public final class LakeWaterColor {
   private static final int SHALLOW = 6404534;
   private static final int OPEN = 4889512;
   private static final int DEEP = 3504793;
   private static final int COLOR_DEPTH = 37;
   private static final ResourceKey<DimensionType> HIGHLANDS = ResourceKey.create(
      Registries.DIMENSION_TYPE, Identifier.fromNamespaceAndPath("terra_alpina", "highlands")
   );
   private static final int[] DEPTH_COLORS = new int[38];
   private static final LakeWaterColor.BiomeFlag[] BIOME_CACHE = new LakeWaterColor.BiomeFlag[64];
   private static volatile LakeWaterColor.LevelFlag lastLevel;

   private LakeWaterColor() {
   }

   public static int at(BlockAndTintGetter var0, BlockPos var1) {
      ClientLevel var2 = Minecraft.getInstance().level;
      if (var2 != null
         && var0.getHeight() == var2.getHeight()
         && var0.getMinY() == var2.getMinY()
         && !var0.isOutsideBuildHeight(var1)
         && var0.getFluidState(var1).is(FluidTags.WATER)) {
         int var3 = var1.getX();
         int var4 = var1.getY();
         int var5 = var1.getZ();
         LevelChunk var6 = var2.getChunkSource().getChunk(var3 >> 4, var5 >> 4, ChunkStatus.FULL, false);
         if (var6 == null) {
            return -1;
         } else {
            int var7 = QuartPos.fromBlock(var3);
            int var8 = QuartPos.fromBlock(var4);
            int var9 = QuartPos.fromBlock(var5);
            if (lakeBiome(var6, var7, var8, var9) || isHighlands(var2) && bordersLake(var2, var6, var7, var8, var9)) {
               int var10 = var2.getMinY();
               int var11 = Math.min(37, var4 - var10 + 1);
               LevelChunkSection[] var12 = var6.getSections();
               int var13 = var6.getMinSectionY();
               int var14 = var3 & 15;
               int var15 = var5 & 15;
               int var16 = 0;

               for (int var17 = Math.min(4, var11); var17 <= var11; var17 = Math.min(var17 + 4, var11)) {
                  if (var17 == var11 || !isWater(var12, var13, var14, var15, var4 - var17)) {
                     int var18 = var17;

                     while (var18 - var16 > 1) {
                        int var19 = var18 + var16 >>> 1;
                        if (isWater(var12, var13, var14, var15, var4 - var19)) {
                           var16 = var19;
                        } else {
                           var18 = var19;
                        }
                     }

                     return DEPTH_COLORS[var18];
                  }

                  var16 = var17;
               }

               return 3504793;
            } else {
               return -1;
            }
         }
      } else {
         return -1;
      }
   }

   private static boolean isHighlands(ClientLevel var0) {
      LakeWaterColor.LevelFlag var1 = lastLevel;
      if (var1 != null && var1.level == var0) {
         return var1.isHighlands;
      } else {
         boolean var2 = var0.dimensionTypeRegistration().is(HIGHLANDS);
         lastLevel = new LakeWaterColor.LevelFlag(var0, var2);
         return var2;
      }
   }

   private static boolean isWater(LevelChunkSection[] var0, int var1, int var2, int var3, int var4) {
      int var5 = (var4 >> 4) - var1;
      if (var5 >= 0 && var5 < var0.length) {
         LevelChunkSection var6 = var0[var5];
         return !var6.hasOnlyAir() && var6.getFluidState(var2, var4 & 15, var3).is(FluidTags.WATER);
      } else {
         return false;
      }
   }

   private static boolean lakeBiome(LevelChunk var0, int var1, int var2, int var3) {
      Holder var4 = var0.getNoiseBiome(var1, var2, var3);
      int var5 = System.identityHashCode(var4) & 63;
      LakeWaterColor.BiomeFlag var6 = BIOME_CACHE[var5];
      if (var6 != null && var6.holder == var4) {
         return var6.isLake;
      } else {
         ResourceKey var7 = (ResourceKey)var4.unwrapKey().orElse(null);
         boolean var8 = var7 != null && var7.identifier().getNamespace().equals("terra_alpina") && var7.identifier().getPath().startsWith("lake_");
         BIOME_CACHE[var5] = new LakeWaterColor.BiomeFlag(var4, var8);
         return var8;
      }
   }

   private static boolean bordersLake(ClientLevel var0, LevelChunk var1, int var2, int var3, int var4) {
      int var5 = var2 & 3;
      int var6 = var4 & 3;
      if (var5 >= 1 && var5 <= 2 && var6 >= 1 && var6 <= 2) {
         for (int var20 = -1; var20 <= 1; var20++) {
            for (int var21 = -1; var21 <= 1; var21++) {
               if ((var21 != 0 || var20 != 0) && lakeBiome(var1, var2 + var21, var3, var4 + var20)) {
                  return true;
               }
            }
         }

         return false;
      } else {
         int var7 = var1.getPos().x();
         int var8 = var1.getPos().z();
         ClientChunkCache var9 = null;
         int var10 = Integer.MIN_VALUE;
         int var11 = Integer.MIN_VALUE;
         LevelChunk var12 = null;

         for (int var13 = -1; var13 <= 1; var13++) {
            int var14 = var4 + var13;
            int var15 = var14 >> 2;

            for (int var16 = -1; var16 <= 1; var16++) {
               if (var16 != 0 || var13 != 0) {
                  int var17 = var2 + var16;
                  int var18 = var17 >> 2;
                  LevelChunk var19;
                  if (var18 == var7 && var15 == var8) {
                     var19 = var1;
                  } else {
                     if (var18 != var10 || var15 != var11) {
                        if (var9 == null) {
                           var9 = var0.getChunkSource();
                        }

                        var10 = var18;
                        var11 = var15;
                        var12 = var9.getChunk(var18, var15, ChunkStatus.FULL, false);
                     }

                     var19 = var12;
                  }

                  if (var19 != null && lakeBiome(var19, var17, var3, var14)) {
                     return true;
                  }
               }
            }
         }

         return false;
      }
   }

   static int depthColor(double var0) {
      return var0 < 11.0 ? blend(6404534, 4889512, TerrainNoise.smooth(1.0, 11.0, var0)) : blend(4889512, 3504793, TerrainNoise.smooth(11.0, 37.0, var0));
   }

   private static int blend(int var0, int var1, double var2) {
      int var4 = mix(var0 >> 16, var1 >> 16, var2);
      int var5 = mix(var0 >> 8, var1 >> 8, var2);
      return var4 << 16 | var5 << 8 | mix(var0, var1, var2);
   }

   private static int mix(int var0, int var1, double var2) {
      return (int)Math.round(TerrainNoise.lerp(var0 & 0xFF, var1 & 0xFF, var2));
   }

   static {
      for (int var0 = 0; var0 <= 37; var0++) {
         DEPTH_COLORS[var0] = depthColor(var0);
      }
   }

   private record BiomeFlag(Holder<Biome> holder, boolean isLake) {
   }

   private record LevelFlag(ClientLevel level, boolean isHighlands) {
   }
}
