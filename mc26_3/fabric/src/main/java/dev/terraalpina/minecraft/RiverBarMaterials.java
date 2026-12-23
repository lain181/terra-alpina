package dev.terraalpina.minecraft;

import dev.terraalpina.terrain.ClimateEngine;
import dev.terraalpina.terrain.RegionMap;
import dev.terraalpina.terrain.RiverNetwork;
import dev.terraalpina.terrain.TerrainNoise;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Top-block mineral veneer on pre-existing, mobile inner bars. Never carves or places fluid. */
final class RiverBarMaterials {
    private RiverBarMaterials() {}
    private static final ThreadLocal<double[]> RIVER = ThreadLocal.withInitial(() -> new double[10]);

    static BlockState skin(RegionMap region, ClimateEngine climate, long seed, int x, int z,
                           int y, int waterTop, double sw, double vw, BlockState original) {
        // A bank is not the footprint of RegionMap's coarse water lattice. Preserve the turf
        // boundary and sort only existing loose mineral substrate on low-gradient bars.
        if (!region.gradedShores() || y<60 || y>100 || !looseMineral(original)) return original;
        double[] r=RIVER.get();
        RiverNetwork.forSeed(seed).sample(x,z,r);
        if (!Double.isFinite(r[5]) || (waterTop>y && Math.abs(waterTop-r[5])>1.5)
                || r[2]>.01 || r[3]>.03
                || r[4]<.09 || r[4]>.79 || r[7]<.34 || r[9]>.35) return original;
        double side=r[8]/Math.max(1,r[1]), inside=Math.copySign(1.0,side)*r[6];
        if (inside < .28) return original; // Outer bends and straight reaches are exact A.
        double q=r[0]/Math.max(1,r[1]);
        if (q<.36 || q>1.75 || region.coastalSeaWeightAt(x,z)>.12) return original;
        double patch=TerrainNoise.sample(seed+81219L,x,z,18);
        // Trace a finite lens on the bank, thinning at both hydraulic edges and weak turns.
        double strength=inside*r[7];
        double relative=region.heightAt(x,z)-r[5];
        if(relative < -2.35-.35*patch || relative > 1.55+.45*patch) return original;
        double middle=.99+.13*patch, radius=.16+.39*strength+.10*patch;
        if (Math.abs(q-middle)>radius || strength+.15*patch<.23 || region.slopeAt(x,z)>.64) return original;
        // The low channel-facing margin is coarse; finer sediment occurs on the upper bar.
        return (relative>=-.25 && q>middle+.025-.10*patch)
                ? Blocks.SAND.defaultBlockState() : Blocks.GRAVEL.defaultBlockState();
    }
    private static boolean looseMineral(BlockState s) {
        return s.is(Blocks.SAND) || s.is(Blocks.GRAVEL) || s.is(Blocks.CLAY);
    }
}
