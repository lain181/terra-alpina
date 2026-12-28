package dev.terraalpina.minecraft;

import dev.terraalpina.terrain.AtlanticHighlands;
import dev.terraalpina.terrain.AtlanticReliefProfile;
import dev.terraalpina.terrain.ClimateEngine;
import dev.terraalpina.terrain.RegionMap;
import dev.terraalpina.terrain.TerrainNoise;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Highlands are predominantly old schist, sandstone and gneiss, not flood
 * basalt. Familiar Minecraft rock and turf approximate the textures. Connected
 * geological fields/outcrop ribs avoid a column-wise random stone confetti. */
final class HighlandPalette {
    private static final long SALT=80900L;
    private static final BlockState GRASS=Blocks.GRASS_BLOCK.defaultBlockState(), MOSS=Blocks.MOSS_BLOCK.defaultBlockState(),
        PODZOL=Blocks.PODZOL.defaultBlockState(), COARSE=Blocks.COARSE_DIRT.defaultBlockState(),
        STONE=Blocks.STONE.defaultBlockState(), ANDESITE=Blocks.ANDESITE.defaultBlockState(),
        TUFF=Blocks.TUFF.defaultBlockState(), COBBLE=Blocks.COBBLESTONE.defaultBlockState(),
        MOSSY=Blocks.MOSSY_COBBLESTONE.defaultBlockState(), GRAVEL=Blocks.GRAVEL.defaultBlockState(),
        GRANITE=Blocks.GRANITE.defaultBlockState(), DIORITE=Blocks.DIORITE.defaultBlockState();

    private HighlandPalette() {}
    private static final ThreadLocal<JointCache> JOINT=ThreadLocal.withInitial(JointCache::new);
    private static final class JointCache {
        long seed;int x,z;boolean valid;double joint;
        double get(long s,int px,int pz) {
            if(!valid||s!=seed||px!=x||pz!=z){
                joint=.68*TerrainNoise.sample(s+SALT+30,.9*px+.435*pz,(-.435*px+.9*pz)*1.8,58)
                    +.32*TerrainNoise.sample(s+SALT+31,px,pz,15);
                seed=s;x=px;z=pz;valid=true;
            }
            return joint;
        }
    }

    static BlockState rock(long seed,int x,int y,int z,double slope,double grain) {
        // Province-independent lithologies, kilometre-scale rock assemblies;
        // coherent bands dip gently across valley walls instead of repeating
        // one surface color or randomising every single block down the column.
        double assembly=.72*TerrainNoise.sample(seed+SALT+1,x,z,1380)
                        +.28*TerrainNoise.sample(seed+SALT+2,x,z,420);
        double bend=20*TerrainNoise.sample(seed+SALT+3,x,z,250);
        double layer=Math.sin((y+bend+6*TerrainNoise.sample(seed+SALT+4,x,z,65))*.22);
        double vein=.70*TerrainNoise.sample(seed+SALT+5,x,z,29)+.30*TerrainNoise.sample(seed+SALT+6,x,z,8);
        double s=.40*layer+.52*vein+.08*(grain-.5);
        if(assembly>.31) { // pale quartzitic gneiss
            if(s>.49)return DIORITE;
            return s>.04?STONE:ANDESITE;
        }
        if(assembly<-.36) { // muted brown and gray sandstone analog
            if(s>.46)return GRANITE;
            if(s<-.20)return TUFF;
            return s>.03?STONE:ANDESITE;
        }
        if(s<-.43 && slope<.84)return vein<-.30?MOSSY:COBBLE;
        if(s<-.17)return TUFF;
        return s>.14?STONE:ANDESITE;
    }

    /** Jointed lower ridges. Ribs of pale, continuous gray rock contrast
     * with weathered darker gray recessed strata, not black volcanic camo. */
    static BlockState rock(long seed,int x,int y,int z,double slope,double grain,boolean fractured) {
        if(!fractured)return rock(seed,x,y,z,slope,grain);
        double rib=AtlanticReliefProfile.ribs(seed,x,z,y);
        double joint=JOINT.get().get(seed,x,z);
        // Long, pale horizontal/oblique exposures; local cracks remain distinct.
        if(rib>.64)return joint>.37?DIORITE:(joint>-.12?STONE:ANDESITE);
        if(rib>.32)return joint>-.03?STONE:ANDESITE;
        if(joint<-.39)return TUFF;
        if(joint<-.23&&slope<.79)return MOSSY;
        return rock(seed,x,y,z,slope,grain);
    }

    static BlockState pebbles(long seed,int x,int y,int z,double grain) {
        double clast=.65*TerrainNoise.sample(seed+SALT+8,x,z,13)
                   +.25*TerrainNoise.sample(seed+SALT+9,x,z,5)+.10*(grain-.5);
        if(clast>.30)return COBBLE;
        if(clast>.03)return GRAVEL;
        if(clast<-.33)return MOSSY;
        return clast<-.13?ANDESITE:STONE;
    }

    static BlockState skin(RegionMap r,ClimateEngine climate,long seed,int x,int z,int y,
                           double slope,double curvature,double aspect,double localSnow,double grain) {
        double meadow=AtlanticHighlands.meadow(seed,x,z,y,slope,curvature,localSnow);
        double exposure=.65*TerrainNoise.sample(seed+SALT+12,x,z,82)
                       +.35*TerrainNoise.sample(seed+SALT+13,x,z,19);
        double cliff=slope+.08*aspect+.10*Math.clamp(curvature,-.5,.5)+.12*exposure
                     +.07*TerrainNoise.smooth(localSnow-95,localSnow-30,y);
        // Keep seated soil on ledges, never grass over a vertical wall.
        if (slope<.75 && y<localSnow-15) {
            double shelf=MountainShelf.soilChance(r,climate,x,z,y,slope,localSnow);
            if(shelf>.13 && .58+.25*exposure+.06*(grain-.5)<shelf)
                return curvature<-.07 && grain<.28?MOSS:GRASS;
        }
        double bare=TerrainNoise.smooth(.57,.98,cliff);
        double turf=.18*meadow;
        boolean fractured=r.atlanticRelief() && r.atlanticReliefWeight(x,z)>.24;
        if(fractured) {
            double rib=AtlanticReliefProfile.ribs(seed,x,z,y);
            // Rock bands emerge only on the middle slope and existing wall.
            // Between them the less exposed turf wraps around the hill.
            double outcrop=TerrainNoise.smooth(.40,.74,slope)*TerrainNoise.smooth(.45,.87,rib);
            bare=Math.max(bare*(1-.31*meadow*(1-rib)),.87*outcrop);
        }
        if(slope>1.04||grain<bare*(1-turf)){
            return rock(seed,x,y,z,slope,grain,fractured);
        }
        // Grounded weathered stone on shoulders and small talus packets without
        // replacing the broad grassland with speckled random cobblestone.
        double shoulders=TerrainNoise.smooth(.38,.73,slope)*TerrainNoise.smooth(.05,.46,exposure)*(1-.68*meadow);
        double debris=shoulders*.52;
        if(grain<debris)return grain<debris*.36?COARSE:(grain<debris*.58?GRAVEL:rock(seed,x,y,z,slope,grain,fractured));
        double damp=TerrainNoise.smooth(.19,.62,-curvature*.8+.23*TerrainNoise.sample(seed+SALT+14,x,z,29));
        if(grain<damp*.38)return MOSS;
        double peat=ScottishSurface.moorWeight(seed,x,z,y)*(1-.74*meadow);
        if(grain<peat*.30)return grain<peat*.12?PODZOL:COARSE;
        return GRASS;
    }
}
