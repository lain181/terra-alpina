package dev.terraalpina.minecraft.tree;

import net.minecraft.world.level.levelgen.feature.foliageplacers.FoliagePlacerType;
import net.minecraft.world.level.levelgen.feature.trunkplacers.TrunkPlacerType;

public final class AlpineTreeTypes {
   static final TrunkPlacerType<AlpineTrunk> TRUNK = new TrunkPlacerType<>(AlpineTrunk.CODEC);
   static final FoliagePlacerType<AlpineNeedles> NEEDLES = new FoliagePlacerType<>(AlpineNeedles.CODEC);
   static final TrunkPlacerType<CanopyTrunk> CANOPY_TRUNK = new TrunkPlacerType<>(CanopyTrunk.CODEC);
   static final FoliagePlacerType<CanopyFoliage> CANOPY_FOLIAGE = new FoliagePlacerType<>(CanopyFoliage.CODEC);

   private AlpineTreeTypes() {
   }

   public static TrunkPlacerType<?> trunk() {
      return TRUNK;
   }

   public static FoliagePlacerType<?> needles() {
      return NEEDLES;
   }

   public static TrunkPlacerType<?> canopyTrunk() {
      return CANOPY_TRUNK;
   }

   public static FoliagePlacerType<?> canopyFoliage() {
      return CANOPY_FOLIAGE;
   }
}
