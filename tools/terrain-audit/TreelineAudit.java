package dev.terraalpina.terrain;

import java.io.PrintWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

/** Actual terrain plus a synthetic matched-slope ecology check (does not generate blocks). */
public final class TreelineAudit {
   private static final long[][] AREAS = {
      {1, 3968, -4224}, {77777, -2688, 7296}, {77777, -2668, 7942},
      {6437427750436655120L, -7680, 2048}, {12345, 6160, -4608}
   };

   private static void check(boolean pass, String message) {
      if (!pass) throw new AssertionError(message);
   }

   private static double snowLine(ClimateEngine climate, RegionMap region, long seed, int x, int z, double sw) {
      double base = climate.snowLine(x, z) + 58.0 * TerrainNoise.smooth(0.12, 0.88, sw);
      return base - Math.clamp(-region.curvatureAt(x, z) * 28.0 - region.detailAt(x, z) * 6.0, -44.0, 82.0)
         + region.aspectAt(x, z) * 22.0 + 7.0 * TerrainNoise.sample(seed + 617L, x, z, 37.0);
   }

   private static double smooth(double a, double b, double x) {
      return TerrainNoise.smooth(a, b, x);
   }

   private static void matchedExposure() {
      double ridge = TreelineEcology.profile(250, 355, .86, .32, 0, .3).treeLine();
      double lee = TreelineEcology.profile(250, 355, .14, .65, 0, .3).treeLine();
      check(lee - ridge >= 38.0, "Lee does not support a higher treeline");
      double low = TreelineEcology.profile(202, 355, .46, .52, .12, .31).treeDensity();
      double high = TreelineEcology.profile(334, 355, .46, .52, .12, .31).treeDensity();
      check(low > .98 && high == 0.0, "Tall tree fade returned an invalid envelope");
      TreelineEcology.Profile mid = TreelineEcology.profile(285, 355, .46, .52, .12, .31);
      check(mid.scrub() > .35 && mid.meadow() > .15, "Scrub and meadow should overlap, not create a hard stripe");
      System.out.printf("matched slopes: exposed line %.2f; sheltered line %.2f; delta %.2f; mid scrub %.3f, meadow %.3f%n", ridge, lee, lee - ridge, mid.scrub(), mid.meadow());
   }

   public static void main(String[] args) throws Exception {
      matchedExposure();
      PrintWriter data = args.length == 0 ? null : new PrintWriter(Files.newBufferedWriter(Path.of(args[0])));
      if (data != null) data.println("seed,center_x,center_z,x,z,height,water,scottish,volcanic,sea,shore,slope,local_snow,treeline,exposure,moisture,tree_density,broken,scrub,meadow,heath,ground_mix,scrub_candidate");
      long columns = 0, eligible = 0, scrubSites = 0;
      int[] widths = new int[5];
      double[] tree = new double[5], scrub = new double[5], meadow = new double[5], oldTrees = new double[5], newTrees = new double[5];
      long currentSeed = Long.MIN_VALUE;
      TerrainGenerator t = null;
      ClimateEngine climate = null;
      for (long[] area : AREAS) {
         long seed = area[0];
         if (currentSeed != seed) {
            currentSeed = seed;
            t = new TerrainGenerator(seed, new WorldgenConfig(WorldgenConfig.Quality.STANDARD, 64, 17));
            climate = new ClimateEngine(seed, 17);
         }
         int cx = (int)area[1], cz = (int)area[2], viable = 0, candidates = 0;
         double minLine = Double.POSITIVE_INFINITY, maxLine = Double.NEGATIVE_INFINITY, minY = Double.POSITIVE_INFINITY, maxY = Double.NEGATIVE_INFINITY;
         for (int z = cz - 208; z <= cz + 208; z += 8) for (int x = cx - 208; x <= cx + 208; x += 8) {
            RegionMap r = t.regionAt(x, z);
            int y = (int)Math.floor(r.heightAt(x,z)) + 1, water = r.waterAt(x, z), shore = r.shoreLevelAt(x, z);
            double sw = r.scottishWeightAt(x,z), vw = r.volcanicWeightAt(x,z), sea = r.coastalSeaWeightAt(x,z), slope = r.slopeAt(x,z);
            double localSnow = snowLine(climate, r, seed, x, z, sw);
            TreelineEcology.Profile p = TreelineEcology.sample(seed, x, z, y, r, localSnow);
            boolean inland = water < y - 1 && (shore == 0 || y > shore + 8) && sw >= .30 && vw < .25 && sea <= .12;
            boolean candidate = inland && slope < .48 && y < localSnow - 19 && p.scrub() * (1.0 - p.treeDensity()) > .18;
            if (data != null) data.printf(java.util.Locale.ROOT, "%d,%d,%d,%d,%d,%d,%d,%.5f,%.5f,%.5f,%d,%.5f,%.5f,%.5f,%.5f,%.5f,%.5f,%.5f,%.5f,%.5f,%.5f,%.5f,%d%n",
                  seed,cx,cz,x,z,y-1,water,sw,vw,sea,shore,slope,localSnow,p.treeLine(),p.exposure(),p.moisture(),p.treeDensity(),p.brokenStand(),p.scrub(),p.meadow(),p.heath(),p.groundMix(),candidate?1:0);
            columns++;
            if (!inland || slope >= .65) continue;
            viable++;
            eligible++;
            minLine = Math.min(minLine,p.treeLine());
            maxLine = Math.max(maxLine,p.treeLine());
            minY = Math.min(minY,y);
            maxY = Math.max(maxY,y);
            if (candidate) { candidates++; scrubSites++; }
            double d = y - p.treeLine();
            int b = d < -20 ? 0 : d < 15 ? 1 : d < 45 ? 2 : d < 75 ? 3 : 4;
            widths[b]++;
            tree[b] += p.treeDensity();
            scrub[b] += p.scrub() * (1.0 - p.treeDensity());
            meadow[b] += p.meadow();

            // Compare the actual Scottish regular-tree equations, before block/structure checks.
            double baseSnow = climate.snowLine(x,z) + 58.0 * smooth(.12,.88,sw);
            double patch = .65 * TerrainNoise.sample(seed + 7211L, x, z, 210.0)
               + .35 * TerrainNoise.sample(seed + 7212L, x, z, 72.0);
            double trans = smooth(.08,.30,sw) * (1-smooth(.50,.68,sw))
               * (1-smooth(baseSnow-58,baseSnow-18,y)) * (1-.55*smooth(.36,.67,slope))
               * (.20+.48*smooth(-.22,.36,patch));
            double deep = smooth(.60,.78,sw) * ((y<=118 && slope<=.35 ? 1-smooth(86,118,y) : 0)
               * (.002+.045*smooth(.45,.78,patch)) + .38 * BiomeClimate.glenWoodland(seed,x,z,y,slope,baseSnow));
            oldTrees[b] += trans+deep;
            newTrees[b] += y > baseSnow-170 ? (trans+deep)*p.treeDensity()
               + .16*p.brokenStand()*smooth(0,.44,patch)*(1-smooth(.34,.64,slope))
                  *(1-.77*p.exposure())*smooth(.10,.56,sw) : trans+deep;
         }
         if (viable > 0) System.out.printf("seed=%d (%d,%d): inland=%d ground range=%.0f..%.0f, treeline=%.0f..%.0f, suitable scrub=%d%n",
               seed,cx,cz,viable,minY,maxY,minLine,maxLine,candidates);
         else System.out.printf("seed=%d (%d,%d): protected/out-of-scope control, no eligible columns%n",seed,cx,cz);
      }
      if (data != null) data.close();
      check(eligible > 100 && scrubSites > 10, "No actual montane terrain witnesses");
      check(widths[0] > 0 && widths[2] > 0 && widths[3] > 0, "Missing sampled parts of ecotone");
      check(tree[0] / widths[0] > 0.94 && tree[3] / widths[3] < 0.1, "Trees not thinning along elevation gradient");
      System.out.printf("sampled=%d, inland stable=%d, prospective scrub=%d, belt counts %s%n", columns,eligible,scrubSites,Arrays.toString(widths));
      for (int b=0;b<widths.length;b++) if (widths[b] > 0) System.out.printf("belt=%d mean tree affinity=%.3f scrub=%.3f meadow=%.3f old/new regular tree likelihood=%.4f/%.4f%n",
            b,tree[b]/widths[b],scrub[b]/widths[b],meadow[b]/widths[b],oldTrees[b]/widths[b],newTrees[b]/widths[b]);
   }
}
