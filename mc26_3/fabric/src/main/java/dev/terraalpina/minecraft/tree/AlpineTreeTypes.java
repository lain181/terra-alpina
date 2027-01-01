package dev.terraalpina.minecraft.tree;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.levelgen.feature.foliageplacers.FoliagePlacerType;
import net.minecraft.world.level.levelgen.feature.trunkplacers.TrunkPlacerType;

/** Fabric registration. Keep the four Alpha-6 IDs and append the new feature types. */
public final class AlpineTreeTypes {
   static final TrunkPlacerType<AlpineTrunk> TRUNK = new TrunkPlacerType<>(AlpineTrunk.CODEC);
   static final FoliagePlacerType<AlpineNeedles> NEEDLES = new FoliagePlacerType<>(AlpineNeedles.CODEC);
   static final TrunkPlacerType<CanopyTrunk> CANOPY_TRUNK = new TrunkPlacerType<>(CanopyTrunk.CODEC);
   static final FoliagePlacerType<CanopyFoliage> CANOPY_FOLIAGE = new FoliagePlacerType<>(CanopyFoliage.CODEC);
   static final TrunkPlacerType<WoodlandTrunk> WOODLAND_TRUNK = new TrunkPlacerType<>(WoodlandTrunk.CODEC);
   static final FoliagePlacerType<WoodlandFoliage> WOODLAND_FOLIAGE = new FoliagePlacerType<>(WoodlandFoliage.CODEC);

   private AlpineTreeTypes() {}

   public static void register() {
      Registry.register(BuiltInRegistries.TRUNK_PLACER_TYPE, id("alpine_trunk"), TRUNK);
      Registry.register(BuiltInRegistries.FOLIAGE_PLACER_TYPE, id("alpine_needles"), NEEDLES);
      Registry.register(BuiltInRegistries.TRUNK_PLACER_TYPE, id("canopy_trunk"), CANOPY_TRUNK);
      Registry.register(BuiltInRegistries.FOLIAGE_PLACER_TYPE, id("canopy_foliage"), CANOPY_FOLIAGE);
      Registry.register(BuiltInRegistries.TRUNK_PLACER_TYPE, id("woodland_trunk"), WOODLAND_TRUNK);
      Registry.register(BuiltInRegistries.FOLIAGE_PLACER_TYPE, id("woodland_foliage"), WOODLAND_FOLIAGE);
   }

   private static Identifier id(String path) {
      return Identifier.fromNamespaceAndPath("terra_alpina", path);
   }
}
