package dev.terraalpina.minecraft.tree;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.util.RandomSource;
import net.minecraft.util.valueproviders.IntProvider;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.levelgen.feature.TreeFeature;
import net.minecraft.world.level.levelgen.feature.foliageplacers.FoliagePlacer;
import net.minecraft.world.level.levelgen.feature.foliageplacers.FoliagePlacerType;

final class WoodlandFoliage extends FoliagePlacer {
   static final MapCodec<WoodlandFoliage> CODEC = RecordCodecBuilder.mapCodec(instance ->
      foliagePlacerParts(instance).apply(instance, WoodlandFoliage::new)
   );
   private static final WoodlandShape.Point ORIGIN = new WoodlandShape.Point(0, 0, 0);

   WoodlandFoliage(IntProvider radius, IntProvider offset) {
      super(radius, offset);
   }

   @Override
   protected FoliagePlacerType<?> type() {
      return AlpineTreeTypes.WOODLAND_FOLIAGE;
   }

   @Override
   public int foliageHeight(RandomSource random, int length, TreeFeature config) {
      return 4;
   }

   @Override
   protected void createFoliage(
      WorldGenLevel level, FoliageSetter setter, RandomSource random, TreeFeature config,
      int treeHeight, FoliageAttachment attachment, int foliageHeight, int radius, int offset
   ) {
      BlockPos anchor = attachment.pos();
      int token = attachment.radiusOffsetXZ();
      boolean field = SilvaShape.matches(token);
      boolean clean = !field && CleanConiferShape.matches(token);
      SupportedSetter supported = (clean || field) ? new SupportedSetter(setter) : null;
      Set<WoodlandShape.Point> remaining = new HashSet<>(field ? SilvaShape.slice(token) : clean
         ? CleanConiferShape.slice(token) : WoodlandShape.tuft(token, random.nextLong()));
      ArrayDeque<Step> live = new ArrayDeque<>();
      live.add(new Step(ORIGIN, 0));
      BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
      while (!live.isEmpty()) {
         Step from = live.removeFirst();
         if (from.distance >= 6) {
            continue;
         }
         for (WoodlandShape.Point side : WoodlandShape.DIRECTIONS) {
            WoodlandShape.Point next = from.point.add(side);
            if (!remaining.remove(next)) {
               continue;
            }
            pos.set(anchor.getX() + next.x(), anchor.getY() + next.y(), anchor.getZ() + next.z());
            // Existing nearby leaves are a valid bridge only after a connected
            // walk from our own wood. A blocked voxel is never traversed.
            if (supported != null) supported.distance = from.distance + 1;
            if (tryPlaceLeaf(level, supported == null ? setter : supported, random, config, pos)
               || level.isStateAtPosition(pos, state -> state.is(BlockTags.LEAVES) || state.is(BlockTags.LOGS))) {
               live.addLast(new Step(next, from.distance + 1));
            }
         }
      }
   }

   @Override
   protected boolean shouldSkipLocation(RandomSource random, int x, int y, int z, int radius, boolean doubleTrunk) {
      return false;
   }

   // A newly generated perimeter leaf must not spend even its first tick at
   // distance=7. The flood above gives an actual face-connected path to a log,
   // not just a position-based estimate. Vanilla can shorten this distance when
   // neighboring branches overlap and increases it normally if the tree is cut.
   private static final class SupportedSetter implements FoliageSetter {
      private final FoliageSetter delegate;
      int distance;
      SupportedSetter(FoliageSetter delegate) { this.delegate = delegate; }
      public boolean isSet(BlockPos pos) { return delegate.isSet(pos); }
      public void set(BlockPos pos, BlockState state) {
         delegate.set(pos, state.hasProperty(LeavesBlock.DISTANCE)
            ? state.setValue(LeavesBlock.DISTANCE, distance) : state);
      }
   }

   private record Step(WoodlandShape.Point point, int distance) {}
}
