package dev.terraalpina.terrain;

import java.util.Arrays;

final class LakeMargins {
    private LakeMargins() {}

    static GlacialLakes.Lake trim(long seed, int x0, int z0, int grid, int side, short level,
            float[] ground, float[] bed, int[] wetNodes, boolean[] wet) {
        float[] distance = new float[bed.length];
        Arrays.fill(distance, Float.POSITIVE_INFINITY);
        for (int i = side + 1; i < bed.length - side - 1; i++) {
            if (wet[i] != wet[i - 1] || wet[i] != wet[i + 1] || wet[i] != wet[i - side] || wet[i] != wet[i + side]) {
                distance[i] = 0.5f * grid;
            }
        }
        // An eight-neighbour distance field keeps the bank grade consistent around diagonal inlets.
        float diagonal = (float)(grid * Math.sqrt(2));
        for (int i = side + 1; i < distance.length - side - 1; i++) {
            if (i % side != 0 && i % side != side - 1) {
                distance[i] = Math.min(distance[i], Math.min(grid + Math.min(distance[i - 1], distance[i - side]),
                        diagonal + Math.min(distance[i - side - 1], distance[i - side + 1])));
            }
        }
        for (int i = distance.length - side - 2; i > side; i--) {
            if (i % side != 0 && i % side != side - 1) {
                distance[i] = Math.min(distance[i], Math.min(grid + Math.min(distance[i + 1], distance[i + side]),
                        diagonal + Math.min(distance[i + side - 1], distance[i + side + 1])));
            }
        }
        float[] rim = new float[bed.length];
        Arrays.fill(rim, Float.NaN);
        int count = 0;
        for (int i = 0; i < distance.length; i++) {
            double d = distance[i];
            if (d >= 40) {
                if (wet[i]) wetNodes[count++] = i;
                continue;
            }
            int x = x0 + i % side * grid;
            int z = z0 + i / side * grid;
            double blend = 1 - TerrainNoise.smooth(4, 40, d);
            double displacement = 5.0 * TerrainNoise.sample(seed + 331, x, z, 42)
                    + 2.4 * TerrainNoise.sample(seed + 332, x, z, 15);
            double signed = (wet[i] ? -d : d) + displacement * blend;
            double grade = 0.22 + 0.11 * TerrainNoise.sample(seed + 333, x, z, 82);
            double bank = level + signed * (grade + 0.008 * Math.abs(signed));
            double height = TerrainNoise.lerp(wet[i] ? bed[i] : ground[i], bank, blend);
            if (signed < 0) {
                bed[i] = (float)Math.min(level - 0.02, height);
                wetNodes[count++] = i;
            } else {
                rim[i] = (float)Math.max(level + 0.02, height);
            }
        }
        return GlacialLakes.Lake.trim(x0, z0, grid, side, level, bed, wetNodes, count, rim, true);
    }
}
