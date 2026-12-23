package dev.terraalpina.minecraft.tree;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.util.valueproviders.IntProvider;
import net.minecraft.world.level.LevelSimulatedReader;
import net.minecraft.world.level.levelgen.feature.configurations.TreeConfiguration;
import net.minecraft.world.level.levelgen.feature.foliageplacers.FoliagePlacer;
import net.minecraft.world.level.levelgen.feature.foliageplacers.FoliagePlacerType;
import net.minecraft.world.level.levelgen.feature.foliageplacers.FoliagePlacer.FoliageAttachment;
import net.minecraft.world.level.levelgen.feature.foliageplacers.FoliagePlacer.FoliageSetter;

final class AlpineNeedles extends FoliagePlacer {
   static final MapCodec<AlpineNeedles> CODEC = RecordCodecBuilder.mapCodec(instance -> foliagePlacerParts(instance).apply(instance, AlpineNeedles::new));

   AlpineNeedles(IntProvider radius, IntProvider offset) {
      super(radius, offset);
   }

   protected FoliagePlacerType<?> type() {
      return AlpineTreeTypes.NEEDLES;
   }

   public int foliageHeight(RandomSource random, int length, TreeConfiguration config) {
      return 3;
   }

   protected void createFoliage(
      LevelSimulatedReader level,
      FoliageSetter setter,
      RandomSource random,
      TreeConfiguration config,
      int treeHeight,
      FoliageAttachment attachment,
      int foliageHeight,
      int radius,
      int offset
   ) {
      BlockPos center = attachment.pos().above(offset);
      int size = radius + attachment.radiusOffset();
      if (size == 0) {
         tryPlaceLeaf(level, setter, random, config, center);
         tryPlaceLeaf(level, setter, random, config, center.above());
         this.placeLeavesRow(level, setter, random, config, center, 1, -2, false);
      } else {
         this.placeLeavesRow(level, setter, random, config, center, size, 0, false);
         this.placeLeavesRow(level, setter, random, config, center, Math.max(0, size - 1), 1, false);
         if (random.nextFloat() < 0.68F) {
            this.placeLeavesRow(level, setter, random, config, center, size - 1, -1, false);
         }
      }
   }

   protected boolean shouldSkipLocation(RandomSource random, int x, int y, int z, int radius, boolean doubleTrunk) {
      int distance = x * x + z * z;
      return distance > radius * radius + 1 || distance >= radius * radius && distance > 1 && random.nextFloat() < 0.46F;
   }
}
