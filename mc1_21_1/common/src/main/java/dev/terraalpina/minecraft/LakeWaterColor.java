package dev.terraalpina.minecraft;

import dev.terraalpina.terrain.TerrainNoise;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientChunkCache;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.dimension.DimensionType;

public final class LakeWaterColor {
   private static final int SHALLOW = 0x61b9b6;
   private static final int OPEN = 0x4a9ba8;
   private static final int DEEP = 0x357a99;
   private static final int COLOR_DEPTH = 37;
   private static final ResourceKey<DimensionType> HIGHLANDS = ResourceKey.create(
      Registries.DIMENSION_TYPE, ResourceLocation.fromNamespaceAndPath("terra_alpina", "highlands")
   );
   private static final int[] DEPTH_COLORS = new int[COLOR_DEPTH + 1];
   private static final BiomeFlag[] BIOME_CACHE = new BiomeFlag[64];
   private static volatile LevelFlag lastLevel;

   private LakeWaterColor() {
   }

   public static int at(BlockAndTintGetter view, BlockPos pos) {
      ClientLevel level = Minecraft.getInstance().level;
      if (level != null
         && view.getHeight() == level.getHeight()
         && view.getMinBuildHeight() == level.getMinBuildHeight()
         && !view.isOutsideBuildHeight(pos)
         && view.getFluidState(pos).is(FluidTags.WATER)) {
         int x = pos.getX();
         int y = pos.getY();
         int z = pos.getZ();
         LevelChunk chunk = level.getChunkSource().getChunk(x >> 4, z >> 4, ChunkStatus.FULL, false);
         if (chunk == null) {
            return -1;
         } else {
            int qx = QuartPos.fromBlock(x);
            int qy = QuartPos.fromBlock(y);
            int qz = QuartPos.fromBlock(z);
            if (lakeBiome(chunk, qx, qy, qz) || isHighlands(level) && bordersLake(level, chunk, qx, qy, qz)) {
               int minY = level.getMinBuildHeight();
               int bound = Math.min(COLOR_DEPTH, y - minY + 1);
               LevelChunkSection[] sections = chunk.getSections();
               int minSection = chunk.getMinSection();
               int lx = x & 15;
               int lz = z & 15;
               int wet = 0;

               for (int tested = Math.min(4, bound); tested <= bound; tested = Math.min(tested + 4, bound)) {
                  if (tested == bound || !isWater(sections, minSection, lx, lz, y - tested)) {
                     int dry = tested;

                     while (dry - wet > 1) {
                        int mid = (dry + wet) >>> 1;
                        if (isWater(sections, minSection, lx, lz, y - mid)) {
                           wet = mid;
                        } else {
                           dry = mid;
                        }
                     }

                     return DEPTH_COLORS[dry];
                  }

                  wet = tested;
               }

               return DEEP;
            } else {
               return -1;
            }
         }
      } else {
         return -1;
      }
   }

   public static boolean isHighlands(ClientLevel level) {
      LevelFlag cached = lastLevel;
      if (cached != null && cached.level == level) {
         return cached.isHighlands;
      } else {
         boolean result = level.dimensionTypeRegistration().is(HIGHLANDS);
         lastLevel = new LevelFlag(level, result);
         return result;
      }
   }

   private static boolean isWater(LevelChunkSection[] sections, int minSection, int lx, int lz, int y) {
      int idx = (y >> 4) - minSection;
      if (idx >= 0 && idx < sections.length) {
         LevelChunkSection section = sections[idx];
         return !section.hasOnlyAir() && section.getFluidState(lx, y & 15, lz).is(FluidTags.WATER);
      } else {
         return false;
      }
   }

   private static boolean lakeBiome(LevelChunk chunk, int qx, int qy, int qz) {
      Holder<Biome> holder = chunk.getNoiseBiome(qx, qy, qz);
      int slot = System.identityHashCode(holder) & 63;
      BiomeFlag cached = BIOME_CACHE[slot];
      if (cached != null && cached.holder == holder) {
         return cached.isLake;
      } else {
         ResourceKey<Biome> key = holder.unwrapKey().orElse(null);
         boolean isLake = key != null && key.location().getNamespace().equals("terra_alpina") && key.location().getPath().startsWith("lake_");
         BIOME_CACHE[slot] = new BiomeFlag(holder, isLake);
         return isLake;
      }
   }

   private static boolean bordersLake(ClientLevel level, LevelChunk chunk, int qx, int qy, int qz) {
      int rx = qx & 3;
      int rz = qz & 3;
      if (rx >= 1 && rx <= 2 && rz >= 1 && rz <= 2) {
         for (int dz = -1; dz <= 1; dz++) {
            for (int dx = -1; dx <= 1; dx++) {
               if ((dx != 0 || dz != 0) && lakeBiome(chunk, qx + dx, qy, qz + dz)) {
                  return true;
               }
            }
         }
         return false;
      } else {
         int baseCx = chunk.getPos().x;
         int baseCz = chunk.getPos().z;
         ClientChunkCache cache = null;
         int cachedCx = Integer.MIN_VALUE;
         int cachedCz = Integer.MIN_VALUE;
         LevelChunk cachedChunk = null;

         for (int dz = -1; dz <= 1; dz++) {
            int nz = qz + dz;
            int cz = nz >> 2;

            for (int dx = -1; dx <= 1; dx++) {
               if (dx != 0 || dz != 0) {
                  int nx = qx + dx;
                  int cx = nx >> 2;
                  LevelChunk neighbor;
                  if (cx == baseCx && cz == baseCz) {
                     neighbor = chunk;
                  } else {
                     if (cx != cachedCx || cz != cachedCz) {
                        if (cache == null) {
                           cache = level.getChunkSource();
                        }
                        cachedCx = cx;
                        cachedCz = cz;
                        cachedChunk = cache.getChunk(cx, cz, ChunkStatus.FULL, false);
                     }
                     neighbor = cachedChunk;
                  }

                  if (neighbor != null && lakeBiome(neighbor, nx, qy, nz)) {
                     return true;
                  }
               }
            }
         }

         return false;
      }
   }

   static int depthColor(double depth) {
      return depth < 11.0 ? blend(SHALLOW, OPEN, TerrainNoise.smooth(1.0, 11.0, depth)) : blend(OPEN, DEEP, TerrainNoise.smooth(11.0, COLOR_DEPTH, depth));
   }

   private static int blend(int from, int to, double factor) {
      int red = mix(from >> 16, to >> 16, factor);
      int green = mix(from >> 8, to >> 8, factor);
      return red << 16 | green << 8 | mix(from, to, factor);
   }

   private static int mix(int from, int to, double factor) {
      return (int)Math.round(TerrainNoise.lerp(from & 0xFF, to & 0xFF, factor));
   }

   static {
      for (int i = 0; i <= COLOR_DEPTH; i++) {
         DEPTH_COLORS[i] = depthColor(i);
      }
   }

   private record BiomeFlag(Holder<Biome> holder, boolean isLake) {
   }

   private record LevelFlag(ClientLevel level, boolean isHighlands) {
   }
}
