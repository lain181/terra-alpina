package dev.terraalpina.mixin;

import dev.terraalpina.minecraft.LakeWaterColor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.DimensionSpecialEffects;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(DimensionSpecialEffects.class)
abstract class OverworldEffectsMixin {
   @Inject(method = "getCloudHeight", at = @At("HEAD"), cancellable = true)
   private void terraAlpina$raiseHighlandsClouds(CallbackInfoReturnable<Float> cir) {
      if ((Object) this instanceof DimensionSpecialEffects.OverworldEffects) {
         ClientLevel level = Minecraft.getInstance().level;
         if (level != null && LakeWaterColor.isHighlands(level)) {
            cir.setReturnValue(638.0F);
         }
      }
   }
}
