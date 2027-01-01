package dev.terraalpina.minecraft;

import dev.terraalpina.terrain.ClimateEngine;
import dev.terraalpina.terrain.RegionMap;
import dev.terraalpina.terrain.TerrainGenerator;
import net.minecraft.world.level.block.state.BlockState;

/** Material selection for the ONE exposed mineral column top. Its result must
 * never be reused as the skin/strata key for the next block down. Stronger site
 * evidence wins: do not recolour an identified river bar as coastal deposit. */
final class ColumnMicrodetails {
    static BlockState top(TerrainGenerator terrain, RegionMap r, ClimateEngine climate, long seed, int x, int z,
                          int y, int water, double sw, double vw, BlockState original) {
        if (!r.gradedShores()) return original;
        BlockState result = RiverBarMaterials.skin(r,climate,seed,x,z,y,water,sw,vw,original);
        if (result != original) return result;
        result = ShoreMicrofacies.skin(terrain,r,climate,seed,x,z,y,water,sw,vw,original);
        return result != original ? result : CliffTalus.skin(terrain,r,climate,seed,x,z,y,water,sw,vw,original);
    }
    private ColumnMicrodetails() {}
}
