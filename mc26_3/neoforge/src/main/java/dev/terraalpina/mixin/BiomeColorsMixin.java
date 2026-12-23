package dev.terraalpina.mixin;

import dev.terraalpina.minecraft.LakeWaterColor;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = BiomeColors.class, remap = false)
abstract class BiomeColorsMixin {
   @Inject(method = "getAverageWaterColor", at = @At("HEAD"), cancellable = true, remap = false)
   private static void terraAlpina$colorLakeByDepth(BlockAndTintGetter var0, BlockPos var1, CallbackInfoReturnable<Integer> var2) {
      int var3 = LakeWaterColor.at(var0, var1);
      if (var3 >= 0) {
         var2.setReturnValue(var3);
      }
   }
}
