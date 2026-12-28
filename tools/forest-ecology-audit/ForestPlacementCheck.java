package dev.terraalpina.minecraft;

import dev.terraalpina.terrain.RegionMap;
import java.lang.reflect.Proxy;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/** Exercises real Minecraft BlockStates behind a minimal in-memory WorldGenLevel; not a full server. */
public final class ForestPlacementCheck {
   private static final int GROUND = 100;

   private static void require(boolean value, String message) {
      if (!value) throw new AssertionError(message);
   }

   private static final class TestLevel {
      final Map<BlockPos, BlockState> initial = new HashMap<>();
      final Map<BlockPos, BlockState> writes = new HashMap<>();
      final WorldGenLevel world = (WorldGenLevel) Proxy.newProxyInstance(WorldGenLevel.class.getClassLoader(),
         new Class<?>[]{WorldGenLevel.class}, (proxy, method, args) -> switch (method.getName()) {
            case "getBlockState" -> state((BlockPos) args[0]);
            case "isEmptyBlock" -> state((BlockPos) args[0]).isAir();
            case "setBlock" -> {
               var pos = ((BlockPos) args[0]).immutable();
               require(state(pos).isAir(), "unexpected replacement: " + pos);
               writes.put(pos, (BlockState) args[1]);
               yield true;
            }
            case "getMaxY" -> 703;
            case "getMinY" -> -64;
            case "getHeight" -> 768;
            default -> throw new AssertionError("Unexpected in-memory level call: " + method);
         });

      BlockState state(BlockPos p) {
         return writes.getOrDefault(p, initial.getOrDefault(p, (p.getY() == GROUND ? Blocks.GRASS_BLOCK
            : p.getY() < GROUND ? Blocks.DIRT : Blocks.AIR).defaultBlockState()));
      }
   }

   private static RegionMap region(boolean wet) throws Exception {
      var create = RegionMap.class.getDeclaredConstructor(int.class, int.class, int.class, int.class, float[].class, short[].class);
      create.setAccessible(true);
      float[] heights = new float[64 * 64];
      short[] water = new short[heights.length];
      Arrays.fill(heights, GROUND);
      if (wet) Arrays.fill(water, (short)(GROUND + 3));
      return create.newInstance(-128, -128, 4, 64, heights, water);
   }

   public static void main(String[] args) throws Exception {
      SharedConstants.tryDetectVersion();
      Bootstrap.bootStrap();
      var deadwood = AlpinaVegetation.class.getDeclaredMethod("tryFallenStem", WorldGenLevel.class, ChunkPos.class, RegionMap.class,
         List.class, int.class, int.class, int.class, Direction.class, int.class, long.class, double.class);
      deadwood.setAccessible(true);
      var snag = AlpinaVegetation.class.getDeclaredMethod("trySnag", WorldGenLevel.class, ChunkPos.class, BlockPos.class, long.class);
      snag.setAccessible(true);
      var chunk = new ChunkPos(0, 0);
      var flat = region(false);
      var wet = region(true);
      require(SurfaceGenerator.rockTop(flat, 4, 6) == GROUND, "flat terrain setup");

      var level = new TestLevel();
      require((boolean)deadwood.invoke(null, level.world, chunk, flat, List.of(), 4, GROUND + 1, 6, Direction.EAST, 8, 77L, 0.9), "flat log fails");
      for (int x = 4; x < 12; x++) {
         var block = level.state(new BlockPos(x, GROUND + 1, 6));
         require(block.is(Blocks.SPRUCE_LOG) || block.is(Blocks.STRIPPED_SPRUCE_LOG), "missing log segment");
         require(block.getValue(RotatedPillarBlock.AXIS) == Direction.Axis.X, "wrong log grain");
      }
      require(level.writes.size() >= 8 && level.writes.size() <= 14, "unbounded deadwood writes");
      require(level.state(new BlockPos(11, GROUND + 1, 6)).is(Blocks.STRIPPED_SPRUCE_LOG), "broken end not exposed");

      var wetLevel = new TestLevel();
      require(!(boolean)deadwood.invoke(null, wetLevel.world, chunk, wet, List.of(), 4, GROUND + 1, 6, Direction.EAST, 8, 77L, 0.9), "water overwritten");
      require(wetLevel.writes.isEmpty(), "partial water writes");
      var edge = new TestLevel();
      require(!(boolean)deadwood.invoke(null, edge.world, chunk, flat, List.of(), 14, GROUND + 1, 6, Direction.EAST, 8, 77L, 0.9), "accepted clipped chunk-edge stem");
      require(edge.writes.isEmpty(), "partial chunk-edge write");
      var building = new TestLevel();
      var boxes = List.of(new BoundingBox(7, GROUND, 6, 8, GROUND + 3, 7));
      require(!(boolean)deadwood.invoke(null, building.world, chunk, flat, boxes, 4, GROUND + 1, 6, Direction.EAST, 8, 77L, 0.9), "structure clearance ignored");
      require(building.writes.isEmpty(), "wrote next to structure");
      var obstruction = new TestLevel();
      obstruction.initial.put(new BlockPos(6, GROUND + 1, 6), Blocks.OAK_PLANKS.defaultBlockState());
      require(!(boolean)deadwood.invoke(null, obstruction.world, chunk, flat, List.of(), 4, GROUND + 1, 6, Direction.EAST, 8, 77L, 0.9), "accepted short blocked stem");
      require(obstruction.writes.isEmpty(), "partial obstructed stem write");

      var first = new TestLevel();
      var second = new TestLevel();
      var left = new ChunkPos(-1, 0);
      require((boolean)deadwood.invoke(null, first.world, left, flat, List.of(), -12, GROUND + 1, 6, Direction.EAST, 7, 45L, 0.8), "negative chunk stem fails");
      require((boolean)deadwood.invoke(null, first.world, chunk, flat, List.of(), 4, GROUND + 1, 6, Direction.EAST, 8, 77L, 0.9), "right chunk stem fails");
      require((boolean)deadwood.invoke(null, second.world, chunk, flat, List.of(), 4, GROUND + 1, 6, Direction.EAST, 8, 77L, 0.9), "right chunk stem fails");
      require((boolean)deadwood.invoke(null, second.world, left, flat, List.of(), -12, GROUND + 1, 6, Direction.EAST, 7, 45L, 0.8), "negative chunk stem fails");
      require(first.writes.equals(second.writes), "deadwood reversed chunk order differs");

      var trunk = new TestLevel();
      var base = new BlockPos(6, GROUND + 1, 6);
      long trunkSeed = 140732998L;
      require((boolean)snag.invoke(null, trunk.world, chunk, base, trunkSeed), "clear snag fails");
      int logs = 0;
      while (trunk.writes.containsKey(base.above(logs))) logs++;
      require(logs >= 4 && logs <= 9 && trunk.writes.size() == logs + 1, "snag disconnected or missing branch stub");
      var obstructedTrunk = new TestLevel();
      obstructedTrunk.initial.put(base.above(2), Blocks.STONE.defaultBlockState());
      require(!(boolean)snag.invoke(null, obstructedTrunk.world, chunk, base, trunkSeed), "snag overwrote obstruction");
      require(obstructedTrunk.writes.isEmpty(), "partial obstructed trunk write");
      System.out.printf("Minecraft BlockState audit: 8-block connected fallen stem (%d total writes); wet, edge, structure, obstruction excluded; %d identical states with reversed chunk order; snag %d blocks + stub, collision excluded.%n",
         level.writes.size(), first.writes.size(), logs);
   }
}
