package dev.terraalpina.minecraft;
import dev.terraalpina.terrain.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Material only: narrow joints and short lenses, never added geometry, fluid or vegetation. */
final class ShoreMicrofacies {
    private ShoreMicrofacies(){}
    static BlockState skin(TerrainGenerator terrain,RegionMap region,ClimateEngine climate,long seed,int x,int z,
                           int y,int waterTop,double sw,double vw,BlockState original){
        if(!region.gradedShores() || y<BiomeClimate.SEA_LEVEL || y>BiomeClimate.SEA_LEVEL+3
                || waterTop>y || (waterTop>0 && waterTop!=BiomeClimate.SEA_LEVEL)) return original;
        boolean clast=original.is(Blocks.GRAVEL)||original.is(Blocks.SAND)||original.is(Blocks.CLAY);
        boolean rock=original.is(Blocks.STONE)||original.is(Blocks.ANDESITE)||original.is(Blocks.COBBLESTONE)
                ||original.is(Blocks.TUFF)||original.is(Blocks.BASALT)||original.is(Blocks.BLACKSTONE)
                ||original.is(Blocks.DEEPSLATE)||original.is(Blocks.COBBLED_DEEPSLATE)||original.is(Blocks.SMOOTH_BASALT);
        if(!rock && !clast)return original;
        int kind=MarinePocketFrame.facies(terrain,seed,x,z);
        if(kind==1 && rock && region.atlanticHighlands() && sw>=vw && !AtlanticHighlands.staffa(seed,x,z,region.coastalSeaWeightAt(x,z),region.slopeAt(x,z),BiomeClimate.SEA_LEVEL))return Blocks.ANDESITE.defaultBlockState();
        if(kind==1 && rock)return (original.is(Blocks.BLACKSTONE)||original.is(Blocks.DEEPSLATE)
                 ? Blocks.SMOOTH_BASALT:Blocks.DEEPSLATE).defaultBlockState();
        if(kind==2 && (clast||rock))return original.is(Blocks.GRAVEL)
                 ? Blocks.ANDESITE.defaultBlockState():Blocks.GRAVEL.defaultBlockState();
        return original;
    }
}
