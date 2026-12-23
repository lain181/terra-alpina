package dev.terraalpina.minecraft.tree;

import net.minecraft.world.level.levelgen.feature.foliageplacers.FoliagePlacerType;
import net.minecraft.world.level.levelgen.feature.trunkplacers.TrunkPlacerType;

public final class AlpineTreeTypes {
   public static final TrunkPlacerType<AlpineTrunk> TRUNK = new TrunkPlacerType<>(AlpineTrunk.CODEC);
   public static final FoliagePlacerType<AlpineNeedles> NEEDLES = new FoliagePlacerType<>(AlpineNeedles.CODEC);
   public static final TrunkPlacerType<CanopyTrunk> CANOPY_TRUNK = new TrunkPlacerType<>(CanopyTrunk.CODEC);
   public static final FoliagePlacerType<CanopyFoliage> CANOPY_FOLIAGE = new FoliagePlacerType<>(CanopyFoliage.CODEC);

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
