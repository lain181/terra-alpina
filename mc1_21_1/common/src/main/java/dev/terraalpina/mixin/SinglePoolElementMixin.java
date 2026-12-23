package dev.terraalpina.mixin;

import com.mojang.datafixers.util.Either;
import dev.terraalpina.minecraft.AlpinaChunkGenerator;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.pools.SinglePoolElement;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(SinglePoolElement.class)
abstract class SinglePoolElementMixin {
   @Shadow
   @Final
   protected Either<ResourceLocation, StructureTemplate> template;

   @Invoker("getTemplate")
   protected abstract StructureTemplate terraAlpina$getTemplate(StructureTemplateManager manager);

   @Redirect(
      method = "place",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/world/level/levelgen/structure/pools/SinglePoolElement;getTemplate(Lnet/minecraft/world/level/levelgen/structure/templatesystem/StructureTemplateManager;)Lnet/minecraft/world/level/levelgen/structure/templatesystem/StructureTemplate;"
      )
   )
   private StructureTemplate terraAlpina$meetingPointTree(
      SinglePoolElement instance,
      StructureTemplateManager targetManager,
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
      boolean keepJigsaws
   ) {
      if (generator instanceof AlpinaChunkGenerator) {
         ResourceLocation id = this.template.left().orElse(null);
         if (id != null
            && "minecraft".equals(id.getNamespace())
            && (
               "village/plains/town_centers/plains_meeting_point_3".equals(id.getPath())
                  || "village/plains/zombie/town_centers/plains_meeting_point_3".equals(id.getPath())
            )) {
            ResourceLocation custom = ResourceLocation.fromNamespaceAndPath("terra_alpina", id.getPath());
            return targetManager.get(custom).orElseGet(() -> this.terraAlpina$getTemplate(templates));
         }
      }

      return this.terraAlpina$getTemplate(targetManager);
   }
}
