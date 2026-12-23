package dev.terraalpina.terrain;

import java.util.Arrays;

final class GlacialLakes implements RegionalHydrology {
   static final int CELL = 2304;
   private static final int EXTENT = 704;
   private static final int HOME_LAKE = Integer.MIN_VALUE;
   private static final int MIN_CARVED_BED = -48;
   private final long seed;
   private final HeightField.Area heights;
   private final GlacialValley valley;
   private final RegionCache<GlacialLakes.Lake> basins;
   private final int spacing;
   private final int passes;
   private final int homeX;
   private final int homeZ;
   private final boolean layered;
   private final boolean deepBasins;
   private final boolean gradedShores;
   private final ExpandedLakes expanded;

   GlacialLakes(long seed, HeightField.Area heights, GlacialValley valley, WorldgenConfig config) {
      this.seed = seed;
      this.heights = heights;
      this.valley = valley;
      this.layered = config.generation() >= 4;
      this.deepBasins = config.generation() >= 5;
      this.gradedShores = config.generation() >= WorldgenConfig.GRADED_SHORES;
      this.spacing = config.quality().spacing;
      this.passes = config.quality().erosionPasses;
      this.homeX = this.snap(valley.x(725.0, 0.0));
      this.homeZ = this.snap(valley.z(725.0, 0.0));
      this.basins = new RegionCache<>(config.cacheRegions(), this::buildBasin);
      this.expanded = config.generation() >= WorldgenConfig.DIVERSE_LAKES
         ? new ExpandedLakes(seed, heights, config, homeX, homeZ) : null;
   }

   @Override
   public void carveLakes(int x, int z, int spacing, int width, float[] terrain, short[] water) {
      int endX = x + (width - 1) * spacing;
      int endZ = z + (width - 1) * spacing;
      if (x <= this.homeX + 704 && endX >= this.homeX - 704 && z <= this.homeZ + 704 && endZ >= this.homeZ - 704) {
         this.basins.get(Integer.MIN_VALUE, 0).copyTo(x, z, spacing, width, terrain, water);
      }

      for (int cz = Math.floorDiv(z, CELL); cz <= Math.floorDiv(endZ, CELL); cz++) {
         for (int cx = Math.floorDiv(x, CELL); cx <= Math.floorDiv(endX, CELL); cx++) {
            Lake ordinary = this.basins.get(cx, cz);
            if (expanded == null) {
               ordinary.copyTo(x, z, spacing, width, terrain, water);
            } else {
               Lake large = expanded.largeAt(Math.floorDiv(cx, 2), Math.floorDiv(cz, 2)).lake();
               Lake rift = expanded.riftAt(cx, cz).lake();
               Lake mega = expanded.megaAt(Math.floorDiv(cx, 4), Math.floorDiv(cz, 4)).lake();
               if (!large.overlaps(ordinary, 56) && !rift.overlaps(ordinary, 48) && !mega.overlaps(ordinary, 80)) {
                  ordinary.copyTo(x, z, spacing, width, terrain, water);
               }
               mega.copyTo(x, z, spacing, width, terrain, water);
               large.copyTo(x, z, spacing, width, terrain, water);
               rift.copyTo(x, z, spacing, width, terrain, water);
            }
         }
      }
   }

   private GlacialLakes.Lake buildBasin(int cx, int cz) {
      if (cx == Integer.MIN_VALUE) {
         return this.fill(this.homeX, this.homeZ, this.valley, 509.0, 174.0, TerrainNoise.hash(this.seed, 555L, 19L));
      } else {
         long id = TerrainNoise.hash(this.seed + 555L, cx, cz);
         if (TerrainNoise.unit(id) < 0.26) {
            return GlacialLakes.Lake.EMPTY;
         } else {
            int originX = cx * 2304;
            int originZ = cz * 2304;
            HeightField field = this.heights.forArea(originX, originZ, originX + 2304, originZ + 2304);
            GlacialLakes.Site best = null;

            for (int dz = 768; dz <= 1536; dz += 128) {
               for (int dx = 768; dx <= 1536; dx += 128) {
                  long pick = TerrainNoise.hash(id, dx, dz);
                  int x = this.snap(originX + dx + (int)(pick & 63L) - 32);
                  int z = this.snap(originZ + dz + (int)(pick >>> 8 & 63L) - 32);
                  if ((long)x * x + (long)z * z >= 4928400L) {
                     double center = field.elevation(x, z);
                     if (!(center > 113.0)) {
                        for (int axis = 0; axis < 6; axis++) {
                           double angle = (axis + 0.25 * TerrainNoise.unit(pick)) * Math.PI / 6.0;
                           GlacialValley direction = new GlacialValley(StrictMath.cos(angle), StrictMath.sin(angle));
                           double a = field.elevation(x + (int)direction.x(183.0, 0.0), z + (int)direction.z(183.0, 0.0));
                           double b = field.elevation(x - (int)direction.x(183.0, 0.0), z - (int)direction.z(183.0, 0.0));
                           double min = Math.min(center, Math.min(a, b));
                           double max = Math.max(center, Math.max(a, b));
                           if (!(max - min > 16.0)) {
                              double left = field.elevation(x + (int)direction.x(0.0, 205.0), z + (int)direction.z(0.0, 205.0));
                              double right = field.elevation(x - (int)direction.x(0.0, 205.0), z - (int)direction.z(0.0, 205.0));
                              double score = (max - min) * 1.5
                                 + center * 0.34
                                 - 0.17 * MathCompat.clamp((left + right) * 0.5 - center, -18.0, 63.0)
                                 + 3.0 * TerrainNoise.unit(TerrainNoise.hash(pick, axis, 13L));
                              if (best == null || score < best.score) {
                                 best = new GlacialLakes.Site(x, z, direction, score);
                              }
                           }
                        }
                     }
                  }
               }
            }

            return best == null
               ? GlacialLakes.Lake.EMPTY
               : this.fill(
                  best.x,
                  best.z,
                  best.direction,
                  TerrainNoise.lerp(307.0, 520.0, TerrainNoise.unit(TerrainNoise.hash(id, 1L, 2L))),
                  TerrainNoise.lerp(105.0, 219.0, TerrainNoise.unit(TerrainNoise.hash(id, 2L, 1L))),
                  id
               );
         }
      }
   }

   private GlacialLakes.Lake fill(int x, int z, GlacialValley direction, double length, double width, long id) {
      int half = 704 / this.spacing;
      int diameter = half * 2 + 1;
      int center = half * diameter + half;
      float[] ground = TerrainGenerator.erodedGrid(this.heights, x - 704, z - 704, this.spacing, diameter, this.passes);
      float[] bed = new float[ground.length];
      float[] cut = new float[ground.length];
      float[] overdeepening = this.deepBasins ? new float[ground.length] : null;
      int[] queue = new int[ground.length];
      boolean[] visited = new boolean[ground.length];
      double bend = TerrainNoise.lerp(-72.0, 72.0, TerrainNoise.unit(TerrainNoise.hash(id, 4L, 0L)));
      double skew = TerrainNoise.lerp(-0.29, 0.29, TerrainNoise.unit(TerrainNoise.hash(id, 5L, 0L)));
      double depth = TerrainNoise.lerp(26.0, 42.0, TerrainNoise.unit(TerrainNoise.hash(id, 6L, 0L)));
      double troughAlong = TerrainNoise.lerp(-0.25, 0.23, TerrainNoise.unit(TerrainNoise.hash(id, 7L, 0L)));
      double troughAcross = TerrainNoise.lerp(-0.29, 0.29, TerrainNoise.unit(TerrainNoise.hash(id, 8L, 0L)));
      double troughDepth = TerrainNoise.lerp(49.0, 67.0, TerrainNoise.unit(TerrainNoise.hash(id, 9L, 0L)));
      LakeShore shoreline = LakeShore.fromSeed(id);

      for (int iz = 0; iz < diameter; iz++) {
         for (int ix = 0; ix < diameter; ix++) {
            int dx = (ix - half) * this.spacing;
            int dz = (iz - half) * this.spacing;
            double along = direction.along(dx, dz) / length;
            double rawAcross = direction.across(dx, dz);
            double across = rawAcross - bend * along * along - 32.0 * TerrainNoise.sample(id + 31L, along * 350.0, 0.0, 143.0);
            double bays = 1.0 + skew * along + 0.23 * TerrainNoise.sample(id + 21L, along * 410.0, across * 0.22, 136.0);
            double cross = across / (width * Math.max(0.48, bays));
            double shore = along * along + cross * cross + 0.24 * TerrainNoise.sample(id + 29L, x + dx, z + dz, 75.0);
            if (this.layered) {
               shore += 0.84 * shoreline.headlands(along, rawAcross / width) - 0.62 * shoreline.bay(along, rawAcross / width);
               shore += 0.086 * TerrainNoise.sample(id + 34L, x + dx, z + dz, 42.0);
            }

            double shelf = this.layered ? TerrainNoise.smooth(0.41, 0.98, shore) : 0.0;
            double bottom = 9.0 - (depth + 9.0) * (1.0 - TerrainNoise.smooth(0.06, 1.31, shore));
            int node = iz * diameter + ix;
            cut[node] = (float)TerrainNoise.lerp(bottom, Math.max(-4.5, bottom), 0.62 * shelf);
            if (overdeepening != null && cut[node] < 0.0F) {
               double axial = along - troughAlong;
               double lateral = cross - troughAcross - 0.15 * axial;
               double trough = (1.0 - TerrainNoise.smooth(0.06, 0.74, Math.abs(axial))) * (1.0 - TerrainNoise.smooth(0.12, 0.79, Math.abs(lateral)));
               overdeepening[node] = (float)(troughDepth * trough);
            }
         }
      }

      int ceiling = (int)Math.floor(ground[center]) - 1;

      for (int level = ceiling; level >= ceiling - 22; level -= 3) {
         for (int i = 0; i < ground.length; i++) {
            if (gradedShores && cut[i] < 0) {
               double influence = (1 - TerrainNoise.smooth(4, 30, ground[i] - level)) * TerrainNoise.smooth(0, 9, -cut[i]);
               bed[i] = (float) Math.min(ground[i], Math.max(ground[i] - 49 * influence, level + cut[i]));
            } else {
               bed[i] = ground[i] <= level + 27 && cut[i] < 0.0F ? Math.min(ground[i], Math.max(ground[i] - 49.0F, level + cut[i])) : ground[i];
            }
         }

         Arrays.fill(visited, false);
         int count = ValleyLakes.flood(bed, queue, visited, diameter, center, level);
         int area = count * this.spacing * this.spacing;
         if (level > 20 && area >= 30000 && area <= 480000) {
            if (overdeepening != null) {
               shapeFloodedBed(level, ground, bed, overdeepening, queue, count, visited, diameter);
            }

            if (gradedShores) {
               return LakeMargins.trim(id, x - 704, z - 704, spacing, diameter, (short)level, ground, bed, queue, visited);
            }
            return GlacialLakes.Lake.trim(x - 704, z - 704, this.spacing, diameter, (short)level, bed, queue, count);
         }
      }

      return GlacialLakes.Lake.EMPTY;
   }

   private static void shapeFloodedBed(int level, float[] ground, float[] bed, float[] overdeepening, int[] wet, int count, boolean[] flooded, int width) {
      for (int i = 0; i < count; i++) {
         int node = wet[i];
         if (surroundedByWater(flooded, node, width)) {
            double depth = level - bed[node];
            double shelf = 6.0 * TerrainNoise.smooth(1.0, 10.0, depth) * (1.0 - TerrainNoise.smooth(12.0, 25.0, depth));
            double pit = overdeepening[node] * TerrainNoise.smooth(5.0, 23.0, depth);
            bed[node] = (float)Math.min((double)ground[node], Math.max(-48.0, level - (depth - shelf + pit)));
         }
      }
   }

   private static boolean surroundedByWater(boolean[] flooded, int node, int width) {
      for (int row = node - width; row <= node + width; row += width) {
         if (!flooded[row - 1] || !flooded[row] || !flooded[row + 1]) {
            return false;
         }
      }

      return true;
   }

   private int snap(double coord) {
      return (int)Math.round(coord / this.spacing) * this.spacing;
   }

   record Lake(int x, int z, int width, int rows, short level, float[] bed, float[] rim, int spacing, boolean naturalShore) {
      static final Lake EMPTY = new Lake(0, 0, 0, 0, (short) 0, new float[0], null, 1, false);

      boolean overlaps(Lake other, int gap) {
         return width > 0 && other.width > 0
            && x <= other.x + (other.width - 1) * other.spacing + gap && other.x <= x + (width - 1) * spacing + gap
            && z <= other.z + (other.rows - 1) * other.spacing + gap && other.z <= z + (rows - 1) * spacing + gap;
      }

      static GlacialLakes.Lake trim(int x, int z, int spacing, int width, short level, float[] bed, int[] wet, int count) {
         return trim(x, z, spacing, width, level, bed, wet, count, null, false);
      }

      static Lake trim(
         int x, int z, int spacing, int width, short level, float[] bed, int[] wet, int count, float[] shore, boolean naturalShore
      ) {
         int minX = width;
         int minZ = width;
         int maxX = 0;
         int maxZ = 0;

         for (int i = 0; i < count; i++) {
            int dx = wet[i] % width;
            int dz = wet[i] / width;
            minX = Math.min(minX, dx);
            minZ = Math.min(minZ, dz);
            maxX = Math.max(maxX, dx);
            maxZ = Math.max(maxZ, dz);
         }
         if (shore != null) {
            for (int i = 0; i < shore.length; i++) {
               if (!Float.isNaN(shore[i])) {
                  minX = Math.min(minX, i % width);
                  minZ = Math.min(minZ, i / width);
                  maxX = Math.max(maxX, i % width);
                  maxZ = Math.max(maxZ, i / width);
               }
            }
         }

         int columns = maxX - minX + 1;
         int rows = maxZ - minZ + 1;
         float[] result = new float[columns * rows];
         Arrays.fill(result, Float.NaN);

         for (int i = 0; i < count; i++) {
            result[(wet[i] / width - minZ) * columns + wet[i] % width - minX] = bed[wet[i]];
         }

         float[] rim = shore == null ? null : new float[result.length];
         if (rim != null) {
            for (int row = 0; row < rows; row++) {
               System.arraycopy(shore, (minZ + row) * width + minX, rim, row * columns, columns);
            }
         }
         return new Lake(x + minX * spacing, z + minZ * spacing, columns, rows, level, result, rim, spacing, naturalShore);
      }

      void copyTo(int originX, int originZ, int spacing, int side, float[] height, short[] water) {
         if (width == 0) {
            return;
         }
         if (this.spacing != spacing) {
            copyResampled(originX, originZ, spacing, side, height, water);
            return;
         }
         int dx = (this.x - originX) / spacing;
         int dz = (this.z - originZ) / spacing;

         for (int iz = Math.max(0, -dz); iz < Math.min(this.rows, side - dz); iz++) {
            for (int ix = Math.max(0, -dx); ix < Math.min(this.width, side - dx); ix++) {
               int source = iz * this.width + ix;
               int index = (iz + dz) * side + ix + dx;
               float value = this.bed[source];
               if (!Float.isNaN(value)) {
                  height[index] = value;
                  water[index] = this.level;
               } else if (rim != null && !Float.isNaN(rim[source])) {
                  height[index] = naturalShore ? rim[source] : Math.min(height[index], rim[source]);
               }
            }
         }
      }

      private void copyResampled(int originX, int originZ, int outputSpacing, int side, float[] height, short[] water) {
         int lastX = x + (width - 1) * spacing;
         int lastZ = z + (rows - 1) * spacing;
         if (originX > lastX || originZ > lastZ || originX + (side - 1) * outputSpacing < x || originZ + (side - 1) * outputSpacing < z) {
            return;
         }
         for (int iz = 0; iz < side; iz++) {
            double gz = (originZ + iz * outputSpacing - z) / (double) spacing;
            if (gz < 0 || gz > rows - 1) {
               continue;
            }
            int nz = Math.min((int) gz, rows - 2);
            double fz = gz - nz;
            for (int ix = 0; ix < side; ix++) {
               double gx = (originX + ix * outputSpacing - x) / (double) spacing;
               if (gx < 0 || gx > width - 1) {
                  continue;
               }
               int nx = Math.min((int) gx, width - 2);
               double fx = gx - nx;
               int node = nz * width + nx;
               double a = (1 - fx) * (1 - fz), b = fx * (1 - fz), c = (1 - fx) * fz, d = fx * fz;
               double wet = wetWeight(bed[node], a) + wetWeight(bed[node + 1], b)
                  + wetWeight(bed[node + width], c) + wetWeight(bed[node + width + 1], d);
               int index = iz * side + ix;
               if (naturalShore && wet > 0) {
                  double surface = signedHeight(node) * a + signedHeight(node + 1) * b
                     + signedHeight(node + width) * c + signedHeight(node + width + 1) * d;
                  height[index] = (float) surface;
                  if (surface < level) {
                     water[index] = level;
                  }
                  continue;
               }
               if (wet < 0.5) {
                  if (rim != null) {
                     double rimWeight = wetWeight(rim[node], a) + wetWeight(rim[node + 1], b)
                        + wetWeight(rim[node + width], c) + wetWeight(rim[node + width + 1], d);
                     if (rimWeight > 0.0) {
                        double heightSum = weightedHeight(rim[node], a) + weightedHeight(rim[node + 1], b)
                           + weightedHeight(rim[node + width], c) + weightedHeight(rim[node + width + 1], d);
                        float blended = (float) TerrainNoise.lerp(height[index], heightSum / rimWeight, TerrainNoise.smooth(0.02, 0.9, rimWeight));
                        if (naturalShore && rimWeight >= 0.5) {
                           height[index] = Math.max(level + 1.0F, blended);
                        } else {
                           height[index] = Math.min(height[index], blended);
                        }
                     }
                  }
                  continue;
               }
               double depth = wetDepth(bed[node], a) + wetDepth(bed[node + 1], b)
                  + wetDepth(bed[node + width], c) + wetDepth(bed[node + width + 1], d);
               float floor = (float) (level - Math.max(0.5, depth / wet * TerrainNoise.smooth(0.48, 0.98, wet)));
               height[index] = floor;
               water[index] = level;
            }
         }
      }

      private float signedHeight(int node) {
         if (!Float.isNaN(bed[node])) {
            return bed[node];
         }
         return Float.isNaN(rim[node]) ? level + 1 : rim[node];
      }

      private static double wetWeight(float height, double weight) {
         return Float.isNaN(height) ? 0.0 : weight;
      }

      private static double weightedHeight(float height, double weight) {
         return Float.isNaN(height) ? 0.0 : height * weight;
      }

      private double wetDepth(float height, double weight) {
         return Float.isNaN(height) ? 0.0 : (level - height) * weight;
      }
   }

   private record Site(int x, int z, GlacialValley direction, double score) {
   }
}
