package dev.terraalpina.mixin;

import dev.terraalpina.minecraft.AlpinaChunkGenerator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Holder.Reference;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.pools.FeaturePoolElement;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(FeaturePoolElement.class)
abstract class FeaturePoolElementMixin {
   @Shadow
   @Final
   private Holder<PlacedFeature> feature;

   @Inject(method = "place", at = @At("HEAD"), cancellable = true)
   private void terraAlpina$placeVillageTree(
      StructureTemplateManager templates,
      WorldGenLevel level,
      StructureManager structures,
      ChunkGenerator generator,
      BlockPos pos,
      BlockPos pivot,
      Rotation rotation,
      BoundingBox box,
      RandomSource random,
      LiquidSettings liquidSettings,
      boolean keepJigsaws,
      CallbackInfoReturnable<Boolean> cir
   ) {
      if (generator instanceof AlpinaChunkGenerator) {
         ResourceLocation id = this.feature.unwrapKey().map(ResourceKey::location).orElse(null);
         if (id != null && "minecraft".equals(id.getNamespace())) {
            String replacement = switch (id.getPath()) {
               case "oak" -> "village_oak";
               case "acacia" -> "village_acacia";
               case "spruce" -> "village_spruce";
               case "pine" -> "village_pine";
               default -> null;
            };
            if (replacement != null) {
               ResourceKey<ConfiguredFeature<?, ?>> key = ResourceKey.create(
                  Registries.CONFIGURED_FEATURE, ResourceLocation.fromNamespaceAndPath("terra_alpina", replacement)
               );
               Reference<ConfiguredFeature<?, ?>> configured = level.registryAccess().lookupOrThrow(Registries.CONFIGURED_FEATURE).getOrThrow(key);
               PlacedFeature placed = new PlacedFeature(configured, this.feature.value().placement());
               cir.setReturnValue(placed.place(level, generator, random, pos));
            }
         }
      }
   }
}
