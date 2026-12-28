package dev.terraalpina.minecraft;

import dev.terraalpina.terrain.FloodplainMosaic;
import dev.terraalpina.terrain.RegionMap;
import dev.terraalpina.terrain.TerrainNoise;
import java.util.List;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/** Different undergrowth in the intermittently wet glades of dry point-bar swales.
 * Geometry supplies the habitat; this never creates a water source or changes terrain. */
final class RiparianVegetation {
    private RiparianVegetation(){}

    static void decorate(WorldGenLevel level,ChunkPos chunk,AlpinaBiomeSource.WorldTerrain world,
                         RegionMap region,List<BoundingBox> buildings) {
        final long seed=world.seed();
        MutableBlockPos at=new MutableBlockPos(),above=new MutableBlockPos();
        for(int z=chunk.getMinBlockZ();z<=chunk.getMaxBlockZ();z++) {
            for(int x=chunk.getMinBlockX();x<=chunk.getMaxBlockX();x++) {
                long key=TerrainNoise.hash(seed+71873L,x,z);
                double roll=TerrainNoise.unit(key);
                if(roll>.32)continue;
                double habitat=FloodplainMosaic.riparian(seed,region,x,z);
                if(habitat<=.06)continue;
                double damp=TerrainNoise.smooth(-.32,.42,TerrainNoise.sample(seed+71877L,x,z,39));
                if(roll>(.11+.18*damp)*TerrainNoise.smooth(.06,.68,habitat))continue;
                int y=SurfaceGenerator.rockTop(region,x,z)+1;
                if(nearBuilding(buildings,x,y,z) || region.slopeAt(x,z)>.44)continue;
                at.set(x,y,z);
                if(!level.ensureCanWrite(at) || !level.isEmptyBlock(at))continue;
                BlockState soil=level.getBlockState(above.set(x,y-1,z));
                if(!(soil.is(Blocks.GRASS_BLOCK)||soil.is(Blocks.MOSS_BLOCK)||soil.is(Blocks.PODZOL)
                     ||soil.is(Blocks.DIRT)||soil.is(Blocks.COARSE_DIRT)||soil.is(Blocks.ROOTED_DIRT)))continue;
                double pick=TerrainNoise.unit(TerrainNoise.hash(key,3L,0L));
                // Moist pockets favor ferns and patches of moss; sunny glades have taller grasses.
                BlockState plant=(damp>.55 ? (pick<.22 ? Blocks.MOSS_CARPET : pick<.77 ? Blocks.FERN : Blocks.LARGE_FERN)
                    : (pick<.29 ? Blocks.FERN : pick<.83 ? Blocks.SHORT_GRASS : Blocks.TALL_GRASS)).defaultBlockState();
                if(!plant.canSurvive(level,at))continue;
                if(plant.getBlock() instanceof DoublePlantBlock) {
                    above.set(x,y+1,z);
                    if(level.ensureCanWrite(above)&&level.isEmptyBlock(above))DoublePlantBlock.placeAt(level,plant,at,2);
                } else level.setBlock(at,plant,2);
            }
        }
    }

    private static boolean nearBuilding(List<BoundingBox> boxes,int x,int y,int z) {
        for(BoundingBox b:boxes)if(x>=b.minX()-4&&x<=b.maxX()+4&&z>=b.minZ()-4&&z<=b.maxZ()+4
                &&y>=b.minY()-12&&y<=b.maxY()+12)return true;
        return false;
    }
}
