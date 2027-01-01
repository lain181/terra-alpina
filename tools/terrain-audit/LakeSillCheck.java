package dev.terraalpina.terrain;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.Arrays;

/** Standalone check: compile together with the shared-terrain sources, then run this class. */
public final class LakeSillCheck {
   private static void equal(String name, long observed, long expected) {
      if (observed != expected) {
         throw new AssertionError(name + ": got " + observed + ", expected " + expected);
      }
   }

   public static void main(String[] args) throws Exception {
      final int width = 17;
      final int half = width / 2;
      final int center = half * width + half;
      float[] heights = new float[width * width];
      Arrays.fill(heights, 150);
      for (int z = half - 2; z <= half + 2; z++) {
         for (int x = half - 2; x <= half + 2; x++) {
            heights[z * width + x] = 90;
         }
      }
      for (int x = half + 3; x < width; x++) {
         heights[half * width + x] = 95;
      }
      heights[half * width + half + 4] = 103;
      int[] queue = new int[heights.length];
      int[] seen = new int[heights.length];
      int[] stamp = {0};
      java.util.function.IntUnaryOperator flood =
         y -> ExpandedLakes.floodStamped(heights, queue, seen, ++stamp[0], width, center, y);
      equal("dry seed", flood.applyAsInt(90), 0);
      equal("open corridor", flood.applyAsInt(106), ExpandedLakes.OVERFLOW);
      equal("presill enclosed", flood.applyAsInt(100), 26);
      int[] refinements = {0};
      int sill = ExpandedLakes.highestClosedLevel(100, 106, y -> {
         refinements[0]++;
         return flood.applyAsInt(y) == ExpandedLakes.OVERFLOW;
      });
      equal("one-cell sill", sill, 103);
      equal("first opening", flood.applyAsInt(sill + 1), ExpandedLakes.OVERFLOW);
      if (refinements[0] > 3) {
         throw new AssertionError("bounded refinement should use <=3 probes");
      }

      // Exercise the real lake-builder's fill, including profile checks and LakeMargins,
      // with exact post-erosion samples. No data downloads or whole-region generation.
      Class<?> siteClass = Class.forName("dev.terraalpina.terrain.ExpandedLakes$Site");
      Constructor<?> siteCtor = siteClass.getDeclaredConstructor(int.class, int.class, GlacialValley.class, double.class);
      siteCtor.setAccessible(true);
      Object site = siteCtor.newInstance(0, 0, new GlacialValley(1, 0), 0.0);
      Method fill = ExpandedLakes.class.getDeclaredMethod("fill", siteClass, ExpandedLakes.Profile.class,
         double.class, double.class, int.class, int.class, long.class);
      fill.setAccessible(true);
      equal("legacy level", lake(fill, site, 16, true, false).level(), 136);
      equal("graded level with measured sill", lake(fill, site, 17, true, false).level(), 139);
      equal("closed bowl keeps nominal cap", lake(fill, site, 17, false, false).level(), 142);
      equal("oversized higher basin falls back", lake(fill, site, 17, true, true).level(), 136);
      System.out.println("LakeSillCheck: all controls passed; one-cell saddle " + sill + ", " + refinements[0] + " search probes.");
   }

   private static GlacialLakes.Lake lake(Method fill, Object site, int generation, boolean corridor,
                                        boolean secondaryBasin) throws Exception {
      HeightField.Area exactGrid = new HeightField.Area() {
         @Override
         public HeightField forArea(int x0, int z0, int x1, int z1) {
            return (x, z) -> 130;
         }

         @Override
         public void finishGrid(int x, int z, int spacing, int width, float[] elevations) {
            for (int iz = 0; iz < width; iz++) {
               for (int ix = 0; ix < width; ix++) {
                  int wx = x + ix * spacing;
                  int wz = z + iz * spacing;
                  float y = 220;
                  if (Math.abs(wx) <= 144 && Math.abs(wz) <= 40) {
                     y = wx == 0 && wz == 0 ? 130 : 116;
                  } else if (corridor && wz == 0 && wx > 144) {
                     y = wx == 400 ? 139 : 116;
                  } else if (secondaryBasin && wx >= 168 && wx <= 384 && Math.abs(wz) <= 440) {
                     y = 138;
                  }
                  elevations[iz * width + ix] = y;
               }
            }
         }
      };
      ExpandedLakes lakes = new ExpandedLakes(70691, exactGrid,
         new WorldgenConfig(WorldgenConfig.Quality.STANDARD, 16, generation), 0, 0);
      return (GlacialLakes.Lake)fill.invoke(lakes, site, ExpandedLakes.Profile.RIFT, 280.0, 114.0, 512, 8, 8080L);
   }
}
