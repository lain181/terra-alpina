package dev.terraalpina.mixin;

import com.mojang.datafixers.util.Either;
import dev.terraalpina.minecraft.AlpinaChunkGenerator;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.pools.SinglePoolElement;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = SinglePoolElement.class, remap = false)
abstract class SinglePoolElementMixin {
   @Shadow
   @Final
   protected Either<Identifier, StructureTemplate> template;

   @Invoker(value = "getTemplate", remap = false)
   protected abstract StructureTemplate terraAlpina$getTemplate(StructureTemplateManager var1);

   @Redirect(
      method = "place",
      remap = false,
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/world/level/levelgen/structure/pools/SinglePoolElement;getTemplate(Lnet/minecraft/world/level/levelgen/structure/templatesystem/StructureTemplateManager;)Lnet/minecraft/world/level/levelgen/structure/templatesystem/StructureTemplate;"
      )
   )
   private StructureTemplate terraAlpina$meetingPointTree(
      SinglePoolElement var1, StructureTemplateManager var2, StructureTemplateManager var3, WorldGenLevel var4, StructureManager var5, ChunkGenerator var6
   ) {
      if (var6 instanceof AlpinaChunkGenerator) {
         Identifier var7 = (Identifier)this.template.left().orElse(null);
         if (var7 != null
            && "minecraft".equals(var7.getNamespace())
            && (
               "village/plains/town_centers/plains_meeting_point_3".equals(var7.getPath())
                  || "village/plains/zombie/town_centers/plains_meeting_point_3".equals(var7.getPath())
            )) {
            Identifier var8 = Identifier.fromNamespaceAndPath("terra_alpina", var7.getPath());
            return var2.get(var8).orElseGet(() -> this.terraAlpina$getTemplate(var3));
         }
      }

      return this.terraAlpina$getTemplate(var2);
   }
}
