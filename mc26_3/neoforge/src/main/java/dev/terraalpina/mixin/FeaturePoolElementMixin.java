package dev.terraalpina.mixin;

import dev.terraalpina.minecraft.AlpinaChunkGenerator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Holder.Reference;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.chunk.ChunkGenerator;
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

@Mixin(value = FeaturePoolElement.class, remap = false)
abstract class FeaturePoolElementMixin {
   @Shadow
   @Final
   private Holder<PlacedFeature> feature;

   @Inject(method = "place", at = @At("HEAD"), cancellable = true, remap = false)
   private void terraAlpina$placeVillageTree(
      StructureTemplateManager var1,
      WorldGenLevel var2,
      StructureManager var3,
      ChunkGenerator var4,
      BlockPos var5,
      BlockPos var6,
      Rotation var7,
      BoundingBox var8,
      RandomSource var9,
      LiquidSettings var10,
      boolean var11,
      CallbackInfoReturnable<Boolean> var12
   ) {
      if (var4 instanceof AlpinaChunkGenerator) {
         Identifier var13 = this.feature.unwrapKey().<Identifier>map(ResourceKey::identifier).orElse(null);
         if (var13 != null && "minecraft".equals(var13.getNamespace())) {
            String var15 = var13.getPath();

            String var14 = switch (var15) {
               case "oak" -> "village_oak";
               case "acacia" -> "village_acacia";
               case "spruce" -> "village_spruce";
               case "pine" -> "village_pine";
               default -> null;
            };
            if (var14 != null) {
               ResourceKey var18 = ResourceKey.create(Registries.FEATURE, Identifier.fromNamespaceAndPath("terra_alpina", var14));
               Reference var19 = var2.registryAccess().lookupOrThrow(Registries.FEATURE).getOrThrow(var18);
               PlacedFeature var17 = new PlacedFeature(var19, ((PlacedFeature)this.feature.value()).placement());
               var12.setReturnValue(var17.place(var2, var4, var9, var5));
            }
         }
      }
   }
}
