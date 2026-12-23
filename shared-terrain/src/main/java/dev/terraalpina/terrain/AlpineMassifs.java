package dev.terraalpina.terrain;

import java.util.ArrayList;

final class AlpineMassifs {
   private static final int CELL = 816;
   private static final int MAX_REACH = 860;
   private final long seed;
   private final AlpineMassifs.Massif spawnMassif;

   AlpineMassifs(long seed) {
      this.seed = seed;
      long id = TerrainNoise.hash(seed, 14L, 2L);
      double direction = (Math.PI * 2) * TerrainNoise.unit(id);
      this.spawnMassif = massif(id, 322.0 * StrictMath.cos(direction), 322.0 * StrictMath.sin(direction), direction + (Math.PI / 2), 1.05);
   }

   HeightField forArea(int minX, int minZ, int maxX, int maxZ) {
      ArrayList<AlpineMassifs.Massif> massifs = new ArrayList<>();
      if (this.spawnMassif.intersects(minX, minZ, maxX, maxZ)) {
         massifs.add(this.spawnMassif);
      }

      for (int cz = Math.floorDiv(minZ - 860, 816); cz <= Math.floorDiv(maxZ + 860, 816); cz++) {
         for (int cx = Math.floorDiv(minX - 860, 816); cx <= Math.floorDiv(maxX + 860, 816); cx++) {
            long id = TerrainNoise.hash(this.seed + 83L, cx, cz);
            double x = cx * 816 + TerrainNoise.lerp(115.0, 701.0, TerrainNoise.unit(id));
            double z = cz * 816 + TerrainNoise.lerp(115.0, 701.0, TerrainNoise.unit(TerrainNoise.hash(id, 1L, 0L)));
            if (!(x * x + z * z < 324900.0) && !(TerrainNoise.unit(TerrainNoise.hash(id, 0L, 1L)) < 0.14)) {
               double bearing = Math.PI * (TerrainNoise.sample(this.seed + 84L, x, z, 2350.0) + 0.7 * TerrainNoise.unit(TerrainNoise.hash(id, 1L, 1L)));
               double height = TerrainNoise.lerp(0.45, 1.17, TerrainNoise.smooth(-0.8, 0.62, TerrainNoise.sample(this.seed + 85L, x, z, 2650.0)));
               AlpineMassifs.Massif massif = massif(id, x, z, bearing, height);
               if (massif.intersects(minX, minZ, maxX, maxZ)) {
                  massifs.add(massif);
               }
            }
         }
      }

      AlpineMassifs.Massif[] nearby = massifs.toArray(AlpineMassifs.Massif[]::new);
      return (xx, zx) -> this.elevation(nearby, xx, zx);
   }

   private double elevation(AlpineMassifs.Massif[] massifs, int x, int z) {
      double broadWarp = TerrainNoise.sample(this.seed + 90L, x, z, 119.0);
      double jagged = TerrainNoise.sample(this.seed + 91L, x, z, 37.0);
      double px = x + 29.0 * broadWarp + 9.0 * jagged;
      double pz = z + 29.0 * TerrainNoise.sample(this.seed + 92L, x, z, 131.0) + 9.0 * TerrainNoise.sample(this.seed + 93L, x, z, 39.0);
      double rise = 0.0;

      for (AlpineMassifs.Massif massif : massifs) {
         for (AlpineMassifs.Ridge ridge : massif.ridges) {
            rise = Math.max(rise, ridge.heightAt(px, pz));
         }
      }

      double plain = 75.0 + 9.0 * TerrainNoise.sample(this.seed + 94L, x, z, 510.0) + 3.8 * TerrainNoise.sample(this.seed + 95L, x, z, 142.0);
      double hillside = TerrainNoise.smooth(28.0, 160.0, rise);
      double cracks = 12.0 * jagged + 7.0 * TerrainNoise.sample(this.seed + 96L, x, z, 19.0);
      double spawnBlend = TerrainNoise.smooth(2500.0, 42849.0, (double)x * x + (double)z * z);
      double height = plain + (rise + hillside * cracks) * spawnBlend;
      return height <= 277.0 ? height : 277.0 + (height - 277.0) / (1.0 + (height - 277.0) / 37.0);
   }

   private static AlpineMassifs.Massif massif(long id, double x, double z, double bearing, double strength) {
      double ux = StrictMath.cos(bearing);
      double uz = StrictMath.sin(bearing);
      double length = TerrainNoise.lerp(0.8, 1.06, TerrainNoise.unit(TerrainNoise.hash(id, 5L, 5L)));
      AlpineMassifs.Node[] spine = new AlpineMassifs.Node[5];

      for (int i = 0; i < spine.length; i++) {
         long point = TerrainNoise.hash(id, i, 28L);
         double along = (i - 2) * 159 * length + TerrainNoise.lerp(-32.0, 32.0, TerrainNoise.unit(point));
         double across = TerrainNoise.lerp(-91.0, 91.0, TerrainNoise.unit(TerrainNoise.hash(point, 1L, 0L)));
         double height = strength * TerrainNoise.lerp(155.0, 269.0, TerrainNoise.unit(TerrainNoise.hash(point, 2L, 0L)));
         if (i == 2) {
            height = strength * TerrainNoise.lerp(246.0, 278.0, TerrainNoise.unit(point));
         } else if (i == 0 || i == 4) {
            height *= 0.62;
         }

         spine[i] = new AlpineMassifs.Node(x + along * ux - across * uz, z + along * uz + across * ux, height);
      }

      AlpineMassifs.Ridge[] ridges = new AlpineMassifs.Ridge[6];

      for (int i = 0; i < 4; i++) {
         ridges[i] = new AlpineMassifs.Ridge(spine[i], spine[i + 1], TerrainNoise.hash(id, i, 53L));
      }

      for (int i = 0; i < 2; i++) {
         long branch = TerrainNoise.hash(id, i, 59L);
         AlpineMassifs.Node root = spine[1 + 2 * i];
         double lengthAcross = (i == 0 ? -1 : 1) * TerrainNoise.lerp(154.0, 252.0, TerrainNoise.unit(branch));
         double lengthAlong = TerrainNoise.lerp(-85.0, 85.0, TerrainNoise.unit(TerrainNoise.hash(branch, 1L, 1L)));
         AlpineMassifs.Node end = new AlpineMassifs.Node(
            root.x + lengthAlong * ux - lengthAcross * uz,
            root.z + lengthAlong * uz + lengthAcross * ux,
            root.height * TerrainNoise.lerp(0.54, 0.9, TerrainNoise.unit(TerrainNoise.hash(branch, 1L, 0L)))
         );
         ridges[4 + i] = new AlpineMassifs.Ridge(root, end, branch);
      }

      return new AlpineMassifs.Massif(ridges);
   }

   private record Massif(AlpineMassifs.Ridge[] ridges) {
      boolean intersects(int minX, int minZ, int maxX, int maxZ) {
         for (AlpineMassifs.Ridge ridge : this.ridges) {
            if (ridge.minX <= maxX + 38 && ridge.maxX >= minX - 38 && ridge.minZ <= maxZ + 38 && ridge.maxZ >= minZ - 38) {
               return true;
            }
         }

         return false;
      }
   }

   private record Node(double x, double z, double height) {
   }

   private static final class Ridge {
      private final AlpineMassifs.Node start;
      private final AlpineMassifs.Node end;
      private final double dx;
      private final double dz;
      private final double inverseLength;
      private final double reach;
      private final double wall;
      private final double crown;
      private final double saddle;
      private final double aspect;
      private final double minX;
      private final double maxX;
      private final double minZ;
      private final double maxZ;

      Ridge(AlpineMassifs.Node start, AlpineMassifs.Node end, long id) {
         this.start = start;
         this.end = end;
         this.dx = end.x - start.x;
         this.dz = end.z - start.z;
         this.inverseLength = 1.0 / (this.dx * this.dx + this.dz * this.dz);
         this.reach = TerrainNoise.lerp(207.0, 294.0, TerrainNoise.unit(id));
         this.wall = TerrainNoise.lerp(73.0, 121.0, TerrainNoise.unit(TerrainNoise.hash(id, 1L, 0L)));
         this.crown = TerrainNoise.lerp(25.0, 66.0, TerrainNoise.unit(TerrainNoise.hash(id, 0L, 1L)));
         this.saddle = TerrainNoise.lerp(0.13, 0.34, TerrainNoise.unit(TerrainNoise.hash(id, 1L, 1L)));
         this.aspect = TerrainNoise.lerp(-0.18, 0.18, TerrainNoise.unit(TerrainNoise.hash(id, 2L, 0L)));
         double bounds = this.reach * 1.18;
         this.minX = Math.min(start.x, end.x) - bounds;
         this.maxX = Math.max(start.x, end.x) + bounds;
         this.minZ = Math.min(start.z, end.z) - bounds;
         this.maxZ = Math.max(start.z, end.z) + bounds;
      }

      double heightAt(double x, double z) {
         if (!(x < this.minX) && !(x > this.maxX) && !(z < this.minZ) && !(z > this.maxZ)) {
            double ax = x - this.start.x;
            double az = z - this.start.z;
            double t = MathCompat.clamp((ax * this.dx + az * this.dz) * this.inverseLength, 0.0, 1.0);
            double offX = ax - t * this.dx;
            double offZ = az - t * this.dz;
            double distance = Math.sqrt(offX * offX + offZ * offZ);
            distance /= 1.0 + this.aspect * MathCompat.clamp((offX * this.dz - offZ * this.dx) * Math.sqrt(this.inverseLength) / 95.0, -1.0, 1.0);
            double floor = 0.3 * (1.0 - TerrainNoise.smooth(0.0, this.reach, distance));
            double face = 0.46 * (1.0 - TerrainNoise.smooth(this.wall * 0.38, this.wall, distance));
            double crest = 0.24 * Math.max(0.0, 1.0 - distance / this.crown);
            double height = TerrainNoise.lerp(this.start.height, this.end.height, t) * (1.0 - 4.0 * this.saddle * t * (1.0 - t));
            return (floor + face + crest) * height;
         } else {
            return 0.0;
         }
      }
   }
}
