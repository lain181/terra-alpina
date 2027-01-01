package dev.terraalpina.mixin;
import com.mojang.datafixers.util.Pair;
import dev.terraalpina.performance.DeferredRingPositions;
import java.util.Set;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.*;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.placement.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.injection.*;import org.spongepowered.asm.mixin.injection.callback.*;
@Mixin(ChunkGenerator.class)
public abstract class DeferredRingLocateMixin {
    @Invoker("getStructureGeneratingAt")
    private static Pair<BlockPos,Holder<Structure>> terra$check(Set<Holder<Structure>> s, LevelReader l,StructureManager m,boolean skip,StructurePlacement rule,ChunkPos c){throw new AssertionError();}
    @Inject(method="getNearestGeneratedStructure(Ljava/util/Set;Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/level/StructureManager;Lnet/minecraft/core/BlockPos;ZLnet/minecraft/world/level/levelgen/structure/placement/ConcentricRingsStructurePlacement;)Lcom/mojang/datafixers/util/Pair;",at=@At("HEAD"),cancellable=true)
    private void terra$locate(Set<Holder<Structure>> structures,ServerLevel world,StructureManager manager,BlockPos origin,boolean skip,ConcentricRingsStructurePlacement placement,CallbackInfoReturnable<Pair<BlockPos,Holder<Structure>>> ci){
        if(!(((ChunkGenerator)(Object)this).getBiomeSource() instanceof dev.terraalpina.minecraft.AlpinaBiomeSource))return;
        var list=world.getChunkSource().getGeneratorState().getRingPositionsFor(placement);
        if(!(list instanceof DeferredRingPositions ring))return;
        Pair<BlockPos,Holder<Structure>> best=null;double dist=Double.POSITIVE_INFINITY;
        var test=new BlockPos.MutableBlockPos();
        for(int i=0;i<ring.size();i++){
            if(best!=null && ring.minimumDistSqr(i,origin)>=dist)continue;
            ChunkPos c=ring.get(i);double d=test.set(c.x()*16+8,32,c.z()*16+8).distSqr(origin);
            if(best!=null&&d>=dist)continue;
            var hit=terra$check(structures,world,manager,skip,placement,c);
            if(hit!=null){best=hit;dist=d;}
        }
        ci.setReturnValue(best);
    }
}
