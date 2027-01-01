package dev.terraalpina.minecraft;

import dev.terraalpina.terrain.ClimateEngine;
import dev.terraalpina.terrain.RegionMap;
import dev.terraalpina.terrain.TerrainGenerator;
import dev.terraalpina.terrain.TerrainNoise;
import dev.terraalpina.terrain.WorldgenConfig;
import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/** Headless audit of the actual stateless stand selector; not a Minecraft decoration run. */
public final class ForestEcologyCheck {
   private record Probe(int x, int z, long fingerprint) {}

   private static void require(boolean value, String message) {
      if (!value) throw new AssertionError(message);
   }

   private static ForestEcology.Stand stand(long seed, int x, int z) {
      double moisture = TerrainNoise.sample(seed + 472L, x, z, 680.0);
      double curvature = TerrainNoise.sample(seed + 993L, x, z, 18.0) * 0.6;
      return ForestEcology.sample(seed, x, z, moisture, curvature);
   }

   private static long key(ForestEcology.Stand stand) {
      return Double.doubleToRawLongBits(stand.age()) ^ Long.rotateLeft(Double.doubleToRawLongBits(stand.gap()), 13)
         ^ Long.rotateLeft(Double.doubleToRawLongBits(stand.shelter()), 29) ^ Long.rotateLeft(Double.doubleToRawLongBits(stand.regeneration()), 50);
   }

   private static void audit(long seed) {
      int n = 0, plantedBase = 0, plantedStand = 0, gaps = 0, youngStand = 0, elder = 0, young = 0;
      int youngInYoungStand = 0, youngInOldStand = 0, oldStand = 0, moss = 0, elderSites = 0;
      double gapDensity = 0, matureDensity = 0, maxAgeJump = 0, maxGapJump = 0, matureDeadwoodMean = 0, youngDeadwoodMean = 0;
      int matureCount = 0;
      List<Probe> order = new ArrayList<>();
      for (int z = -768; z <= 768; z += 6) {
         for (int x = -768; x <= 768; x += 6) {
            var s = stand(seed, x, z);
            require(s.density(0) == 0, "open field not protected");
            require(s.density(0.7) >= 0 && s.density(0.7) <= 0.98, "invalid density");
            maxAgeJump = Math.max(maxAgeJump, Math.abs(s.age() - stand(seed, x + 1, z).age()));
            maxGapJump = Math.max(maxGapJump, Math.abs(s.gap() - stand(seed, x, z + 1).gap()));
            double roll = TerrainNoise.unit(TerrainNoise.hash(seed + 1643L, x / 6, z / 6));
            boolean reserved = ForestEcology.elderSite(seed, x / 6, z / 6);
            if (reserved) {
               elderSites++;
               for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) if (dx != 0 || dz != 0) {
                  require(!ForestEcology.elderSite(seed, x / 6 + dx, z / 6 + dz), "adjacent reserved elders");
               }
            }
            var stage = s.stage(TerrainNoise.hash(seed + 7721L, x, z), reserved);
            if (roll < 0.52) plantedBase++;
            if (roll < s.density(0.52)) plantedStand++;
            if (s.gap() > 0.72) {
               gaps++;
               gapDensity += s.density(0.52);
            }
            if (s.gap() < 0.02) {
               matureCount++;
               matureDensity += s.density(0.52);
            }
            if (stage == ForestEcology.Stage.ELDER) elder++;
            if (stage == ForestEcology.Stage.YOUNG) young++;
            if (s.age() < .24) {
               youngStand++;
               youngDeadwoodMean += s.fallenWoodChance();
               if (stage == ForestEcology.Stage.YOUNG) youngInYoungStand++;
            }
            if (s.age() > .76) {
               oldStand++;
               matureDeadwoodMean += s.fallenWoodChance();
               if (stage == ForestEcology.Stage.YOUNG) youngInOldStand++;
            }
            if (s.floor(seed, x, z, roll) == ForestEcology.Floor.MOSS) moss++;
            if ((n++ & 7) == 0) order.add(new Probe(x, z, key(s)));
         }
      }
      Collections.shuffle(order, new Random(seed));
      for (var p : order) require(p.fingerprint == key(stand(seed, p.x, p.z)), "order dependence");
      require(gaps > n / 120, "canopy gaps absent");
      require(youngStand > n / 20 && oldStand > n / 20, "missing age cohorts");
      require((double)youngInYoungStand / youngStand > (double)youngInOldStand / oldStand + 0.25, "weak age distinction");
      require(gapDensity / gaps < 0.43 * matureDensity / matureCount, "gaps insufficiently open");
      require(plantedStand > 0.74 * plantedBase && plantedStand < 1.15 * plantedBase, "forest density drift");
      require(elder > 0 && elder < n / 11, "elder trees not rare");
      require(moss > 0 && moss < n / 14, "blanket moss");
      require(matureDeadwoodMean / oldStand > 0.1 && youngDeadwoodMean == 0, "deadwood not linked to stand age");
      require(maxAgeJump < 0.13 && maxGapJump < 0.41, "abrupt stand transitions " + maxAgeJump + ", " + maxGapJump);
      System.out.printf("seed %d: cells=%d, stems=%d→%d, gap=%d (avg %.3f vs %.3f), reserved=%d elders=%d, young=%d (%d%% vs %d%%), moss=%d, reverse/shuffle=%d%n",
         seed, n, plantedBase, plantedStand, gaps, gapDensity / gaps, matureDensity / matureCount, elderSites, elder, young,
         100 * youngInYoungStand / youngStand, 100 * youngInOldStand / oldStand, moss, order.size());
   }

   /** Contextual generator sampling, optionally emitting a top-down selector map CSV. */
   private static void realTerrain(long seed, int cx, int cz, String outPath) throws Exception {
      var generator = new TerrainGenerator(seed, new WorldgenConfig(WorldgenConfig.Quality.STANDARD, 20, 17));
      var climate = new ClimateEngine(seed, 17);
      int probes = 0, eligible = 0, dry = 0, baseCount = 0, standCount = 0, mossCount = 0, gapCount = 0, oldCount = 0, newCount = 0;
      try (var out = new PrintWriter(outPath)) {
         out.println("x,z,h,wet,slope,age,gap,shelter,plant_before,stage_after,moss");
         for (int iz = -32; iz <= 32; iz++) for (int ix = -32; ix <= 32; ix++) {
            int x = cx + 6 * ix, z = cz + 6 * iz;
            RegionMap region = generator.regionAt(x, z);
            int h = (int)Math.floor(region.heightAt(x, z));
            double slope = region.slopeAt(x, z);
            double cover = climate.forestCover(x, z, h + 1);
            double boreal = region.borealPlainWeightAt(x, z);
            double base = TerrainNoise.lerp(0.96 * TerrainNoise.smooth(-0.02, 0.30, cover), 0.32, boreal);
            boolean wet = region.waterAt(x, z) >= h;
            var s = ForestEcology.sample(seed, x, z, climate.moisture(x, z), region.curvatureAt(x, z));
            long hash = TerrainNoise.hash(seed + 1643L, Math.floorDiv(x, 6), Math.floorDiv(z, 6));
            boolean candidates = !wet && slope <= 0.64 && h < climate.snowLine(x, z) - 48.0
               && region.scottishWeightAt(x, z) + region.volcanicWeightAt(x, z) < 0.40;
            boolean before = candidates && TerrainNoise.unit(TerrainNoise.hash(hash, 1L, 0L)) < base;
            boolean after = candidates && TerrainNoise.unit(TerrainNoise.hash(hash, 1L, 0L)) < s.density(base);
            boolean moss = candidates && cover + 0.22 * boreal >= 0.14 && region.shoreLevelAt(x, z) == 0
               && s.floor(seed, x, z, TerrainNoise.unit(TerrainNoise.hash(hash, 11L, 0L))) == ForestEcology.Floor.MOSS;
            var stage = s.stage(hash, ForestEcology.elderSite(seed, Math.floorDiv(x, 6), Math.floorDiv(z, 6)));
            out.printf(java.util.Locale.ROOT, "%d,%d,%d,%d,%.4f,%.4f,%.4f,%.4f,%d,%d,%d%n", x, z, h, wet ? 1 : 0, slope,
               s.age(), s.gap(), s.shelter(), before ? 1 : 0, after ? stage.ordinal() + 1 : 0, moss ? 1 : 0);
            probes++;
            if (!wet) dry++;
            if (candidates) eligible++;
            if (before) baseCount++;
            if (after) {
               standCount++;
               if (stage == ForestEcology.Stage.ELDER) oldCount++;
               if (stage == ForestEcology.Stage.YOUNG) newCount++;
            }
            if (moss) mossCount++;
            if (candidates && s.gap() > 0.72) gapCount++;
         }
      }
      System.out.printf("actual terrain seed %d @ %d,%d: %,d probes (%d dry, %d eligible), baseline/model stems %d→%d (%d elder, %d young), gross gaps %d, moss offers %d%n",
         seed, cx, cz, probes, dry, eligible, baseCount, standCount, oldCount, newCount, gapCount, mossCount);
   }

   public static void main(String[] args) throws Exception {
      for (long seed : new long[]{1L, 2026L, 77777L}) audit(seed);
      if (args.length == 4) realTerrain(Long.parseLong(args[0]), Integer.parseInt(args[1]), Integer.parseInt(args[2]), args[3]);
   }
}
