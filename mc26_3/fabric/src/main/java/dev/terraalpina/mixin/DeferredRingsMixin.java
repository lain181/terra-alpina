package dev.terraalpina.mixin;
import dev.terraalpina.minecraft.AlpinaBiomeSource;
import dev.terraalpina.performance.DeferredRingPositions;
import java.util.List;import java.util.concurrent.CompletableFuture;
import net.minecraft.core.Holder;import net.minecraft.core.HolderSet;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.placement.ConcentricRingsStructurePlacement;
import org.spongepowered.asm.mixin.*;import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.injection.*;import org.spongepowered.asm.mixin.injection.callback.*;
@Mixin(ChunkGeneratorStructureState.class)
public abstract class DeferredRingsMixin {
    @Shadow @Final private BiomeSource biomeSource;
    @Shadow @Final private long concentricRingsSeed;
    @Invoker("lambda$generateRingPositions$0") protected abstract ChunkPos terra$vanillaResolve(int x,int z,HolderSet preferred,RandomSource random);
    @Inject(method="generateRingPositions",at=@At("HEAD"),cancellable=true)
    private void terra$defer(Holder<StructureSet> set,ConcentricRingsStructurePlacement rule,CallbackInfoReturnable<CompletableFuture<List<ChunkPos>>> ci){
        if(!(biomeSource instanceof AlpinaBiomeSource)||Boolean.getBoolean("terra.alpina.eagerRings"))return;
        ci.setReturnValue(CompletableFuture.completedFuture(new DeferredRingPositions(concentricRingsSeed,rule.distance(),rule.count(),rule.spread(),
            (x,z,r)->terra$vanillaResolve(x,z,rule.preferredBiomes(),r))));
    }
}
