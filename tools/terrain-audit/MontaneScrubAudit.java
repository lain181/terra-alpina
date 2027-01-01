package dev.terraalpina.minecraft;

import dev.terraalpina.terrain.ClimateEngine;
import dev.terraalpina.terrain.RegionMap;
import dev.terraalpina.terrain.TerrainGenerator;
import dev.terraalpina.terrain.TerrainNoise;
import dev.terraalpina.terrain.WorldgenConfig;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * Calls the actual worldgen shrub decorator with vanilla BlockStates and sampled physical
 * terrain/skin. An in-memory world facade isolates writes; this is not a full server check.
 */
public final class MontaneScrubAudit {
   private static final long SEED = 1L;
   private static final ClimateEngine CLIMATE = new ClimateEngine(SEED, 17);
   private static final TerrainGenerator TERRAIN = new TerrainGenerator(SEED,
      new WorldgenConfig(WorldgenConfig.Quality.STANDARD,64,17));
   private static final int CENTER_X = 3968, CENTER_Z = -4224;

   private static void must(boolean pass, String message) {
      if (!pass) throw new AssertionError(message);
   }

   public static void main(String[] args) throws Exception {
      SharedConstants.tryDetectVersion();
      Bootstrap.bootStrap();
      Method actual = ScottishVegetation.class.getDeclaredMethod("plantHighlandShrubsAndBoulders",
         WorldGenLevel.class, ChunkPos.class, ClimateEngine.class, long.class, RegionMap.class, List.class, boolean.class);
      actual.setAccessible(true);

      int oldWood = 0, modernWood = 0, stems = 0, modernLeaves = 0, saved = 0;
      ChunkPos witness = null;
      List<String> examples = new ArrayList<>();
      for (int cz = (CENTER_Z-208)>>4; cz <= (CENTER_Z+208)>>4; cz++) {
         for (int cx = (CENTER_X-208)>>4; cx <= (CENTER_X+208)>>4; cx++) {
            ChunkPos chunk = new ChunkPos(cx,cz);
            RegionMap map = TERRAIN.regionAt(chunk.getMinBlockX(),chunk.getMinBlockZ());
            Map<BlockPos,BlockState> old = place(actual, chunk,map,false,List.of());
            Map<BlockPos,BlockState> now = place(actual, chunk,map,true,List.of());
            saved++;
            Set<BlockPos> wood = new HashSet<>();
            for (var e : old.entrySet()) if (wood(e.getValue())) oldWood++;
            for (var e : now.entrySet()) if (wood(e.getValue())) wood.add(e.getKey());
            if (wood.isEmpty()) continue;
            modernWood += wood.size();
            if (witness == null) witness = chunk;
            for (BlockPos p : wood) {
               int cellX = Math.floorDiv(p.getX(),9), cellZ = Math.floorDiv(p.getZ(),9);
               long anchorHash = TerrainNoise.hash(SEED+7301L,cellX,cellZ);
               boolean root = p.getX() == cellX*9+2+(int)Long.remainderUnsigned(anchorHash,5L)
                  && p.getZ() == cellZ*9+2+(int)Long.remainderUnsigned(anchorHash>>>16,5L)
                  && p.getY() == Math.floor(map.heightAt(p.getX(),p.getZ())) + 1;
               if (root) {
                  stems++;
                  if (examples.size() < 5) examples.add(p.toShortString());
               }
               must(p.getX() >= chunk.getMinBlockX() && p.getX() <= chunk.getMaxBlockX()
                     && p.getZ() >= chunk.getMinBlockZ() && p.getZ() <= chunk.getMaxBlockZ(), "Scrub crossed a chunk");
               must(map.waterAt(p.getX(),p.getZ()) < p.getY(), "Scrub in physical water");
               if (!root) {
                  boolean touching = false;
                  for (Direction d : Direction.values()) if (wood.contains(p.relative(d))) touching=true;
                  must(touching, "Disconnected wood: " + p);
               }
            }
            for (var e : now.entrySet()) {
               BlockPos p = e.getKey();
               if (!e.getValue().is(Blocks.BIRCH_LEAVES) && !e.getValue().is(Blocks.SPRUCE_LEAVES)) continue;
               if (old.containsKey(p) && old.get(p).equals(e.getValue())) continue;
               boolean touching = false;
               for (Direction d : Direction.values()) if (wood.contains(p.relative(d))) touching=true;
               must(touching && !e.getValue().getValue(LeavesBlock.PERSISTENT)
                  && e.getValue().getValue(LeavesBlock.DISTANCE) == 1, "Detached or persistent scrub leaves");
               modernLeaves++;
            }
         }
      }
      must(witness != null && stems >= 4 && modernLeaves >= stems && oldWood==0, "Not enough distinct new shrubs");
      RegionMap wm = TERRAIN.regionAt(witness.getMinBlockX(),witness.getMinBlockZ());
      BoundingBox occupied = new BoundingBox(witness.getMinBlockX(), 170, witness.getMinBlockZ(),
         witness.getMaxBlockX(), 450, witness.getMaxBlockZ());
      must(place(actual, witness,wm,true,List.of(occupied)).values().stream().noneMatch(MontaneScrubAudit::wood),
         "Shrub placed in protected structure volume");
      must(place(actual, witness,wm,true,List.of()).equals(place(actual, witness,wm,true,List.of())),
         "The same chunk’s shrub decor was nondeterministic");
      System.out.printf("actual Scottish scrub decorator: chunks=%d, legacy/new wood=%d/%d, rooted stems=%d, leaf tufts=%d; reproducible dry witnesses=%s%n",
         saved,oldWood,modernWood,stems,modernLeaves,examples);
   }

   private static boolean wood(BlockState b) {
      return b.is(Blocks.SPRUCE_LOG) || b.is(Blocks.BIRCH_LOG);
   }

   private static Map<BlockPos,BlockState> place(Method actual,ChunkPos chunk,RegionMap region,boolean ecosystems,List<BoundingBox> boxes) throws Exception {
      Map<BlockPos,BlockState> out = new HashMap<>();
      Map<Long,BlockState> skins = new HashMap<>();
      WorldGenLevel world = (WorldGenLevel) Proxy.newProxyInstance(WorldGenLevel.class.getClassLoader(),
         new Class<?>[]{WorldGenLevel.class}, (proxy,m,a) -> switch (m.getName()) {
            case "ensureCanWrite" -> true;
            case "getBlockState" -> {
               BlockPos pos = (BlockPos)a[0];
               BlockState saved = out.get(pos);
               if (saved != null) yield saved;
               int x=pos.getX(), z=pos.getZ();
               int top=SurfaceGenerator.rockTop(region,x,z), water=region.waterAt(x,z);
               if (pos.getY() > top) yield pos.getY() <= water ? Blocks.WATER.defaultBlockState() : Blocks.AIR.defaultBlockState();
               if (pos.getY() < top) yield Blocks.STONE.defaultBlockState();
               long key=((long)x<<32)|(z&0xffffffffL);
               yield skins.computeIfAbsent(key, k -> ScottishSurface.skin(region, CLIMATE, SEED, x,z,top,water,
                  region.scottishWeightAt(x,z),region.volcanicWeightAt(x,z)));
            }
            case "setBlock" -> {out.put(((BlockPos)a[0]).immutable(), (BlockState)a[1]);yield true;}
            default -> throw new UnsupportedOperationException(m.toString());
         });
      actual.invoke(null,world,chunk,CLIMATE,SEED,region,boxes,ecosystems);
      return out;
   }
}
