package dev.terraalpina.minecraft;

import dev.terraalpina.terrain.BiomeClimate;
import dev.terraalpina.terrain.RegionMap;
import dev.terraalpina.terrain.TerrainNoise;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.GrowingPlantHeadBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.material.Fluids;

/** Cold-water kelp stands on verified rocky shelves, not planted in the dark
 * basin, lake, river or surface breaker. Does not replace vanilla vegetation. */
final class MarineFlora {
    private static final int SEA=BiomeClimate.SEA_LEVEL, CELL=2;
    private static final BlockState STALK=Blocks.KELP_PLANT.defaultBlockState();
    private static final BlockState TIP=Blocks.KELP.defaultBlockState()
        .setValue(GrowingPlantHeadBlock.AGE,GrowingPlantHeadBlock.MAX_AGE);
    private static final BlockState WATER=Blocks.WATER.defaultBlockState();

    private MarineFlora(){}

    static void decorate(WorldGenLevel level,ChunkAccess chunk,AlpinaBiomeSource.WorldTerrain world) {
        // Old presets never run a block probe, and a nearby structure wins over flora.
        if(!world.terrain().ecosystems() || !chunk.getAllReferences().isEmpty())return;
        int sx=chunk.getPos().getMinBlockX(),sz=chunk.getPos().getMinBlockZ();
        RegionMap r=world.terrain().regionAt(sx,sz);
        long seed=world.seed();
        for(int j=Math.floorDiv(sz,CELL);j<=Math.floorDiv(sz+15,CELL);j++) {
            for(int i=Math.floorDiv(sx,CELL);i<=Math.floorDiv(sx+15,CELL);i++) {
                long hash=cellHash(seed,i,j);
                int x=i*CELL+(int)(hash&1),z=j*CELL+(int)((hash>>>19)&1);
                if(x<sx||x>=sx+16||z<sz||z>=sz+16)continue;
                int length=candidateLength(r,seed,x,z,hash);
                if(length>0)plant(level,x,SurfaceGenerator.rockTop(r,x,z),z,length);
            }
        }
    }

    static long cellHash(long seed,int i,int j) {
        return TerrainNoise.hash(seed+859339L,i,j);
    }

    static int candidateLength(RegionMap r,long seed,int x,int z,long hash) {
        if(r.waterAt(x,z)!=SEA)return 0;
        double n1=TerrainNoise.sample(seed+859341L,x,z,58),n2=TerrainNoise.sample(seed+859343L,x,z,23);
        double stand=TerrainNoise.smooth(.03,.39,.69*n1+.31*n2);
        // Compact groves have ground-level aisles and a thinning fringe.
        // The per-cell candidate cap is 1/4 of columns even in a dense stand.
        if(TerrainNoise.unit(TerrainNoise.hash(hash,71,0))>stand*.86 || !r.marineHabitatAt(x,z))return 0;
        int d=SEA-SurfaceGenerator.rockTop(r,x,z);
        if(d<9||d>26)return 0;
        int length=3+(int)(8*TerrainNoise.unit(TerrainNoise.hash(hash,113,0)));
        return Math.min(Math.min(length,d-2), Math.max(3,19-d/2));
    }

    private static boolean rock(BlockState s) {
        return s.is(Blocks.STONE)||s.is(Blocks.ANDESITE)||s.is(Blocks.DIORITE)||s.is(Blocks.GRANITE)
            ||s.is(Blocks.TUFF)||s.is(Blocks.DEEPSLATE)||s.is(Blocks.COBBLED_DEEPSLATE)
            ||s.is(Blocks.BLACKSTONE)||s.is(Blocks.BASALT)||s.is(Blocks.SMOOTH_BASALT);
    }

    static int plant(WorldGenLevel level,int x,int bed,int z,int wanted) {
        if(wanted<2 || bed+wanted>SEA-2)return 0;
        var pos=new BlockPos.MutableBlockPos().set(x,bed,z);
        var substrate=level.getBlockState(pos);
        if(!rock(substrate)||!substrate.isFaceSturdy(level,pos,Direction.UP))return 0;
        int available=0;
        for(int dy=1;dy<=wanted;dy++) {
            pos.set(x,bed+dy,z);
            BlockState s=level.getBlockState(pos);
            if(!s.is(Blocks.WATER)||!s.getFluidState().isSourceOfType(Fluids.WATER)||!level.ensureCanWrite(pos))break;
            available++;
        }
        if(available<2)return 0;
        for(int dy=1;dy<=available;dy++) {
            pos.set(x,bed+dy,z);
            if(!level.setBlock(pos,dy==available?TIP:STALK,Block.UPDATE_CLIENTS)) {
                // Unexpected rejection. Restore only the source-water blocks
                // written by this unfinished stalk, not pre-existing plants.
                for(int undo=1;undo<dy;undo++)level.setBlock(pos.set(x,bed+undo,z),WATER,Block.UPDATE_CLIENTS);
                return 0;
            }
        }
        return available;
    }
}
