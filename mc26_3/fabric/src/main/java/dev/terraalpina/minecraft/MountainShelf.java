package dev.terraalpina.minecraft;

import dev.terraalpina.terrain.ClimateEngine;
import dev.terraalpina.terrain.RegionMap;
import dev.terraalpina.terrain.TerrainNoise;

/** Estimate a small, locally gentle bench in the middle of a much larger hillside. */
final class MountainShelf {
   private MountainShelf() {
   }

   static double seating(RegionMap region, int x, int z, int y, double slope) {
      if (!region.gradedShores() || y < 102 || slope > 0.58) {
         return 0.0;
      }
      double h = region.heightAt(x, z);
      double near = Math.max(
         Math.max(Math.abs(region.heightAt(x - 2, z) - h), Math.abs(region.heightAt(x + 2, z) - h)),
         Math.max(Math.abs(region.heightAt(x, z - 2) - h), Math.abs(region.heightAt(x, z + 2) - h))
      );
      if (near >= 1.85) return 0.0;

      double a = region.heightAt(x - 8, z), b = region.heightAt(x + 8, z);
      double c = region.heightAt(x, z - 8), d = region.heightAt(x, z + 8);
      double uphill = Math.max(Math.max(a, b), Math.max(c, d)) - h;
      double downhill = h - Math.min(Math.min(a, b), Math.min(c, d));
      // Both an uphill face and a drop are necessary: not a summit, plain, or valley bottom.
      double hillside = TerrainNoise.smooth(1.0, 4.2, Math.min(uphill, downhill))
         * TerrainNoise.smooth(5.5, 11.0, uphill + downhill);
      return hillside * (1.0 - TerrainNoise.smooth(0.82, 1.85, near));
   }

   static double soilChance(RegionMap region, ClimateEngine climate, int x, int z, int y, double slope, double localSnow) {
      if (y >= localSnow - 20.0) return 0.0;
      double bench = seating(region, x, z, y, slope);
      if (bench <= 0.01) return 0.0;
      double dampness = TerrainNoise.smooth(-0.45, 0.20, climate.moisture(x, z));
      double warmth = 1.0 - TerrainNoise.smooth(localSnow - 58.0, localSnow - 20.0, y);
      return bench * (0.35 + 0.65 * dampness) * warmth;
   }

   static boolean broadFootprint(RegionMap region, int x, int z, int groundY) {
      // The tree needs footing across a 5x5 footprint, not just a one-block lip.
      for (int dz = -2; dz <= 2; dz += 2) {
         for (int dx = -2; dx <= 2; dx += 2) {
            if (dx == 0 && dz == 0) continue;
            int nx = x + dx, nz = z + dz;
            int floor = SurfaceGenerator.rockTop(region, nx, nz);
            if (Math.abs(floor - groundY) > 2 || region.waterAt(nx, nz) >= floor) return false;
         }
      }
      return true;
   }

   static double treeChance(RegionMap region, ClimateEngine climate, long seed, int x, int z, int y, double slope, double localSnow) {
      int shore = region.shoreLevelAt(x, z);
      if (slope > 0.48 || y >= localSnow - 40 || region.waterAt(x, z) >= y || (shore > 0 && y <= shore + 7)) return 0.0;
      double seat = seating(region, x, z, y, slope);
      if (seat < 0.18 || !broadFootprint(region, x, z, y)) return 0.0;

      // Sheltered warmer ledges in the forest's climatic envelope, not rocky or cold summits.
      double warmth = 1.0 - TerrainNoise.smooth(localSnow - 82.0, localSnow - 40.0, y);
      double forest = TerrainNoise.smooth(-0.32, 0.25, climate.forestCover(x, z, y + 1));
      double dampness = TerrainNoise.smooth(-0.48, 0.12, climate.moisture(x, z));
      double patch = TerrainNoise.smooth(-0.16, 0.46, TerrainNoise.sample(seed + 7117L, x, z, 41.0));
      return seat * warmth * (0.21 + 0.79 * forest) * (0.30 + 0.70 * dampness) * (0.24 + 0.76 * patch) * 0.25;
   }
}
