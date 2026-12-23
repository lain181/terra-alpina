package dev.terraalpina.mixin;

import dev.terraalpina.minecraft.LakeWaterColor;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockAndTintGetter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BiomeColors.class)
abstract class BiomeColorsMixin {
   @Inject(method = "getAverageWaterColor", at = @At("HEAD"), cancellable = true)
   private static void terraAlpina$colorLakeByDepth(BlockAndTintGetter view, BlockPos pos, CallbackInfoReturnable<Integer> cir) {
      int color = LakeWaterColor.at(view, pos);
      if (color >= 0) {
         cir.setReturnValue(color);
      }
   }
}
