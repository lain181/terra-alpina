package dev.terraalpina.minecraft.tree;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.LevelSimulatedReader;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.configurations.TreeConfiguration;
import net.minecraft.world.level.levelgen.feature.foliageplacers.FoliagePlacer.FoliageAttachment;
import net.minecraft.world.level.levelgen.feature.trunkplacers.TrunkPlacer;
import net.minecraft.world.level.levelgen.feature.trunkplacers.TrunkPlacerType;

final class AlpineTrunk extends TrunkPlacer {
   static final MapCodec<AlpineTrunk> CODEC = RecordCodecBuilder.mapCodec(
      instance -> trunkPlacerParts(instance)
         .and(StringRepresentable.fromEnum(AlpineTrunk.Habit::values).fieldOf("habit").forGetter(placer -> placer.habit))
         .apply(instance, AlpineTrunk::new)
   );
   private final AlpineTrunk.Habit habit;

   AlpineTrunk(int baseHeight, int heightRandA, int heightRandB, AlpineTrunk.Habit habit) {
      super(baseHeight, heightRandA, heightRandB);
      this.habit = habit;
   }

   protected TrunkPlacerType<?> type() {
      return AlpineTreeTypes.TRUNK;
   }

   public List<FoliageAttachment> placeTrunk(
      LevelSimulatedReader level, BiConsumer<BlockPos, BlockState> blocks, RandomSource random, int height, BlockPos base, TreeConfiguration feature
   ) {
      setDirtAt(level, blocks, random, base.below(), feature);
      ArrayList<FoliageAttachment> foliage = new ArrayList<>();
      Direction wind = Direction.from2DDataValue(random.nextInt(4));
      int lean = this.habit == AlpineTrunk.Habit.WIND ? 2 + random.nextInt(2) : (random.nextFloat() < 0.44F ? 1 + random.nextInt(2) : 0);
      int firstBend = (int)(height * (0.48 + random.nextDouble() * 0.14));
      int bare = (int)(height * (this.habit.bare + random.nextDouble() * 0.13));
      int nextBranch = Math.max(4, bare);
      int heading = random.nextInt(4);
      int bends = 0;
      BlockPos top = base;

      for (int y = 0; y < height; y++) {
         top = base.above(y).relative(wind, bends);
         this.placeLog(level, blocks, random, top, feature);
         if (bends < lean && y == firstBend + 3 * bends && y + 1 < height - 1) {
            BlockPos elbow = top.relative(wind);
            if (this.log(level, blocks, random, elbow, feature, wind)) {
               top = elbow;
               bends++;
            }
         }

         if (y == nextBranch && y < height - 3) {
            double taper = Math.pow(1.0 - (double)(y - bare) / (height - bare), 0.74);
            Direction first = this.habit == AlpineTrunk.Habit.WIND && random.nextFloat() < 0.69F ? wind : Direction.from2DDataValue(heading);
            int length = Math.max(1, (int)Math.round(1.0 + this.habit.width * taper * (0.72 + random.nextDouble() * 0.44)));
            this.branch(level, blocks, random, feature, foliage, top, first, length);
            if (random.nextFloat() < this.habit.fork * taper) {
               Direction second = Direction.from2DDataValue(first.get2DDataValue() + 1 + random.nextInt(2) & 3);
               this.branch(level, blocks, random, feature, foliage, top, second, Math.max(1, length - 1 - random.nextInt(2)));
            }

            heading = heading + 1 + random.nextInt(2) & 3;
            nextBranch += 1 + random.nextInt(this.habit == AlpineTrunk.Habit.PINE ? 4 : 3);
         } else if (y >= 3 && y < bare && random.nextFloat() < 0.13F) {
            Direction twig = Direction.from2DDataValue(random.nextInt(4));
            this.log(level, blocks, random, top.relative(twig), feature, twig);
         }
      }

      foliage.add(new FoliageAttachment(top.above(), 0, false));
      return foliage;
   }

   private void branch(
      LevelSimulatedReader level,
      BiConsumer<BlockPos, BlockState> blocks,
      RandomSource random,
      TreeConfiguration feature,
      List<FoliageAttachment> foliage,
      BlockPos origin,
      Direction direction,
      int length
   ) {
      BlockPos tip = origin;
      int reached = 0;

      for (int i = 1; i <= length; i++) {
         BlockPos next = tip.relative(direction);
         if (!this.log(level, blocks, random, next, feature, direction)) {
            break;
         }

         reached = i;
         tip = next;
         if (i == length - 1 && length >= 4 && random.nextFloat() < 0.53F) {
            Direction turn = random.nextBoolean() ? direction.getClockWise() : direction.getCounterClockWise();
            BlockPos elbow = next.relative(turn);
            if (this.log(level, blocks, random, elbow, feature, turn)) {
               tip = elbow;
            }
         }

         if (i == length - 2 && length >= 5 && random.nextBoolean()) {
            foliage.add(new FoliageAttachment(tip, 1, false));
         }
      }

      if (reached > 0) {
         int radius = reached >= 4 && random.nextFloat() < 0.48F ? 2 : 1;
         foliage.add(new FoliageAttachment(tip, radius, false));
      }
   }

   private boolean log(LevelSimulatedReader level, BiConsumer<BlockPos, BlockState> blocks, RandomSource random, BlockPos pos, TreeConfiguration feature, Direction axis) {
      return this.placeLog(level, blocks, random, pos, feature, state -> (BlockState)state.setValue(RotatedPillarBlock.AXIS, axis.getAxis()));
   }

   static enum Habit implements StringRepresentable {
      SPRUCE("spruce", 0.21, 5.4, 0.85),
      PINE("pine", 0.43, 4.8, 0.47),
      WIND("wind", 0.24, 5.9, 0.31);

      private final String id;
      private final double bare;
      private final double width;
      private final double fork;

      private Habit(String id, double bare, double width, double fork) {
         this.id = id;
         this.bare = bare;
         this.width = width;
         this.fork = fork;
      }

      public String getSerializedName() {
         return this.id;
      }
   }
}
