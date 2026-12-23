package dev.terraalpina.terrain;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;

final class ValleyLakes implements RegionalHydrology {
   private static final int CELL = 1024;
   private static final int PATCH_RADIUS = 224;
   private static final double[] AXIS_X = new double[]{1.0, 0.866025403784, 0.5, 0.0, -0.5, -0.866025403784};
   private static final double[] AXIS_Z = new double[]{0.0, 0.5, 0.866025403784, 1.0, 0.866025403784, 0.5};
   private final long seed;
   private final HeightField.Area terrain;
   private final int spacing;
   private final int passes;
   private final RegionCache<ValleyLakes.LakePatch> basins;

   ValleyLakes(long seed, HeightField.Area terrain, WorldgenConfig.Quality quality, int cacheRegions) {
      this.seed = seed;
      this.terrain = terrain;
      this.spacing = quality.spacing;
      this.passes = quality.erosionPasses;
      this.basins = new RegionCache<>(cacheRegions, this::buildBasin);
   }

   @Override
   public void carveLakes(int originX, int originZ, int spacing, int width, float[] heights, short[] water) {
      int lastX = originX + (width - 1) * spacing;
      int lastZ = originZ + (width - 1) * spacing;

      for (int cz = Math.floorDiv(originZ, 1024); cz <= Math.floorDiv(lastZ, 1024); cz++) {
         for (int cx = Math.floorDiv(originX, 1024); cx <= Math.floorDiv(lastX, 1024); cx++) {
            this.basins.get(cx, cz).copyTo(originX, originZ, spacing, width, heights, water);
         }
      }
   }

   private ValleyLakes.LakePatch buildBasin(int cx, int cz) {
      long id = TerrainNoise.hash(this.seed + 266L, cx, cz);
      if (TerrainNoise.unit(id) < 0.3) {
         return ValleyLakes.LakePatch.EMPTY;
      } else {
         int originX = cx * 1024;
         int originZ = cz * 1024;
         HeightField field = this.terrain.forArea(originX, originZ, originX + 1024, originZ + 1024);
         ArrayList<ValleyLakes.Site> candidates = new ArrayList<>();

         for (int iz = 272; iz <= 752; iz += 80) {
            for (int ix = 272; ix <= 752; ix += 80) {
               long roll = TerrainNoise.hash(id, ix, iz);
               int x = this.snap(originX + ix + (int)(roll & 15L) - 8);
               int z = this.snap(originZ + iz + (int)(roll >>> 8 & 15L) - 8);
               double center = field.elevation(x, z);
               if (!((double)x * x + (double)z * z < 96100.0) && !(center > 116.0)) {
                  ValleyLakes.Site site = this.assess(field, x, z, center, roll);
                  if (site != null) {
                     candidates.add(site);
                  }
               }
            }
         }

         candidates.sort(Comparator.comparingDouble(ValleyLakes.Site::score));

         for (int i = 0; i < Math.min(4, candidates.size()); i++) {
            ValleyLakes.LakePatch lake = this.floodSite(candidates.get(i), id);
            if (lake != ValleyLakes.LakePatch.EMPTY) {
               return lake;
            }
         }

         return ValleyLakes.LakePatch.EMPTY;
      }
   }

   private ValleyLakes.Site assess(HeightField field, int x, int z, double center, long roll) {
      double best = Double.POSITIVE_INFINITY;
      int bestAxis = 0;

      for (int axis = 0; axis < AXIS_X.length; axis++) {
         double u = AXIS_X[axis];
         double v = AXIS_Z[axis];
         double head = along(field, x, z, u, v, 114);
         double tail = along(field, x, z, u, v, -114);
         double middleForward = along(field, x, z, u, v, 55);
         double middleBack = along(field, x, z, u, v, -55);
         double low = Math.min(center, Math.min(middleForward, middleBack));
         double high = Math.max(center, Math.max(middleForward, middleBack));
         if (!(high - low > 10.0) && !(Math.abs(head - tail) > 19.0) && !(Math.min(head, tail) < center - 9.0)) {
            double left = along(field, x, z, -v, u, 87);
            double right = along(field, x, z, -v, u, -87);
            double sideRelief = MathCompat.clamp((left + right) * 0.5 - center, -15.0, 40.0);
            double score = (high - low) * 1.7 + Math.abs(head - tail) * 0.45 - sideRelief * 0.25 + 2.0 * TerrainNoise.unit(TerrainNoise.hash(roll, axis, 1L));
            if (score < best) {
               best = score;
               bestAxis = axis;
            }
         }
      }

      return Double.isFinite(best) ? new ValleyLakes.Site(x, z, bestAxis, center * 0.23 + best) : null;
   }

   private static double along(HeightField field, int x, int z, double u, double v, int distance) {
      return field.elevation(x + (int)Math.round(distance * u), z + (int)Math.round(distance * v));
   }

   private ValleyLakes.LakePatch floodSite(ValleyLakes.Site site, long id) {
      int originX = site.x - 224;
      int originZ = site.z - 224;
      int half = 224 / this.spacing;
      int width = 2 * half + 1;
      int center = half * width + half;
      float[] ground = TerrainGenerator.erodedGrid(this.terrain, originX, originZ, this.spacing, width, this.passes);
      float[] channel = new float[ground.length];
      int[] queue = new int[ground.length];
      boolean[] visited = new boolean[ground.length];
      long shape = TerrainNoise.hash(id, site.x, site.z);
      double radius = TerrainNoise.lerp(89.0, 178.0, TerrainNoise.unit(shape));
      double breadth = TerrainNoise.lerp(29.0, 68.0, TerrainNoise.unit(TerrainNoise.hash(shape, 1L, 0L)));
      double bend = TerrainNoise.lerp(-37.0, 37.0, TerrainNoise.unit(TerrainNoise.hash(shape, 2L, 0L)));
      double bias = TerrainNoise.lerp(-0.34, 0.34, TerrainNoise.unit(TerrainNoise.hash(shape, 3L, 0L)));
      double depth = TerrainNoise.lerp(9.0, 23.0, TerrainNoise.unit(TerrainNoise.hash(shape, 4L, 0L)));
      double u = AXIS_X[site.axis];
      double v = AXIS_Z[site.axis];
      int ceiling = (int)Math.floor(ground[center]);

      for (int level = ceiling; level >= ceiling - 6; level -= 2) {
         for (int iz = 0; iz < width; iz++) {
            double dz = (iz - half) * this.spacing;

            for (int ix = 0; ix < width; ix++) {
               double dx = (ix - half) * this.spacing;
               int i = iz * width + ix;
               channel[i] = ground[i];
               double along = (dx * u + dz * v) / radius;
               double across = -dx * v + dz * u - bend * along * along;
               if (!(Math.abs(along) >= 1.13) && !(Math.abs(across) >= breadth * 1.38) && !(ground[i] > level + 17)) {
                  double lobes = 1.0 + bias * along + 0.26 * TerrainNoise.sample(shape, along * 125.0, 0.0, 57.0);
                  double side = across / (breadth * lobes);
                  double contour = along * along
                     + side * side
                     + 0.23 * TerrainNoise.sample(shape + 7L, originX + ix * this.spacing, originZ + iz * this.spacing, 33.0);
                  double cut = level + 7 - (depth + 7.0) * (1.0 - TerrainNoise.smooth(0.03, 1.04, contour));
                  channel[i] = (float)Math.min((double)ground[i], Math.max((double)(ground[i] - 26.0F), cut));
               }
            }
         }

         Arrays.fill(visited, false);
         int count = flood(channel, queue, visited, width, center, level);
         int minimum = Math.max(10, (int)(radius * breadth * 0.6 / (this.spacing * this.spacing)));
         if (count >= minimum && count <= ground.length / 5) {
            int deep = 0;

            for (int i = 0; i < count; i++) {
               if (channel[queue[i]] < level - 5) {
                  deep++;
               }
            }

            if (deep >= count / 5) {
               short[] water = new short[ground.length];

               for (int ixx = 0; ixx < count; ixx++) {
                  water[queue[ixx]] = (short)level;
               }

               return new ValleyLakes.LakePatch(originX, originZ, width, channel, water);
            }
         }
      }

      return ValleyLakes.LakePatch.EMPTY;
   }

   static int flood(float[] terrain, int[] queue, boolean[] visited, int width, int center, int level) {
      if (terrain[center] >= level) {
         return 0;
      } else {
         int size = 1;
         queue[0] = center;
         visited[center] = true;

         for (int index = 0; index < size; index++) {
            int node = queue[index];
            int x = node % width;
            int z = node / width;
            if (x < 2 || z < 2 || x >= width - 2 || z >= width - 2) {
               return 0;
            }

            for (int dz = -1; dz <= 1; dz++) {
               for (int dx = -1; dx <= 1; dx++) {
                  int next = node + dz * width + dx;
                  if (!visited[next] && terrain[next] < level) {
                     visited[next] = true;
                     queue[size++] = next;
                  }
               }
            }
         }

         return size;
      }
   }

   private int snap(int coordinate) {
      return Math.floorDiv(coordinate + this.spacing / 2, this.spacing) * this.spacing;
   }

   private record LakePatch(int x, int z, int width, float[] bed, short[] water) {
      static final ValleyLakes.LakePatch EMPTY = new ValleyLakes.LakePatch(0, 0, 0, new float[0], new short[0]);

      void copyTo(int originX, int originZ, int spacing, int outputWidth, float[] heights, short[] levels) {
         int dx = (this.x - originX) / spacing;
         int dz = (this.z - originZ) / spacing;

         for (int iz = Math.max(0, -dz); iz < Math.min(this.width, outputWidth - dz); iz++) {
            for (int ix = Math.max(0, -dx); ix < Math.min(this.width, outputWidth - dx); ix++) {
               int i = iz * this.width + ix;
               if (this.water[i] != 0) {
                  int target = (iz + dz) * outputWidth + ix + dx;
                  heights[target] = this.bed[i];
                  levels[target] = this.water[i];
               }
            }
         }
      }
   }

   private record Site(int x, int z, int axis, double score) {
   }
}
