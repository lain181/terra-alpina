package dev.terraalpina.minecraft;

import dev.terraalpina.terrain.TerrainNoise;

/** Altitude interval of a quiet geological lens. No carver, block writes, water
 * edits or chunk-local RNG. The same field serves both of Minecraft's biome
 * resolvers. A biome is a quart-volume (including host rock), not a paint
 * applied to air; placement of sculk still requires an exposed substrate.
 */
final class DeepDarkProvince {
    static final int BOTTOM = -52, TOP = -10;
    private DeepDarkProvince() {}

    // 0 is empty. Integer packing avoids allocating one object per quart column.
    static int band(long seed, int x, int z, int rockTop, int water) {
        if (water > 0 && rockTop <= water + 3 || rockTop < 60) return 0;
        double broad = TerrainNoise.sample(seed ^ 0x50726f76696e6365L, x, z, 224);
        double seam  = TerrainNoise.sample(seed ^ 0x5265736f6e616e74L, x, z, 79);
        double upland = TerrainNoise.smooth(72, 168, rockTop);
        // Mountain roots are favoured, but the outer limit fades continuously.
        double inside = 0.78*broad + 0.22*seam - (0.44 - 0.10*upland);
        if (inside <= 0.025) return 0;
        double centre = -33 + 5*TerrainNoise.sample(seed ^ 0x42656464696e674cL, x, z, 132);
        double radius = Math.min(19, 77*inside);
        int lo = Math.max(BOTTOM, (int)Math.ceil(centre - radius));
        int hi = Math.min(Math.min(TOP, rockTop - 48), (int)Math.floor(centre + radius));
        return lo > hi ? 0 : (lo - BOTTOM + 1) << 8 | (hi - BOTTOM + 1);
    }
    static boolean contains(int band, int blockY) {
        return band != 0 && blockY >= (band >>> 8) + BOTTOM - 1 &&
               blockY <= (band & 255) + BOTTOM - 1;
    }
}
