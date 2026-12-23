package dev.terraalpina.terrain;

record LakeShore(double side, double point, double inlet, double secondPoint) {
   static LakeShore fromSeed(long seed) {
      return new LakeShore(
         TerrainNoise.unit(TerrainNoise.hash(seed, 0L, 6L)) < 0.5 ? -1.0 : 1.0,
         TerrainNoise.lerp(-0.38, -0.13, TerrainNoise.unit(TerrainNoise.hash(seed, 1L, 6L))),
         TerrainNoise.lerp(0.2, 0.5, TerrainNoise.unit(TerrainNoise.hash(seed, 2L, 6L))),
         TerrainNoise.lerp(0.3, 0.65, TerrainNoise.unit(TerrainNoise.hash(seed, 3L, 6L)))
      );
   }

   double headlands(double along, double across) {
      double q = across * this.side;
      return Math.max(oval(along, q, this.point, 1.02, 0.23, 0.76), 0.79 * oval(along, q, this.secondPoint, -1.02, 0.25, 0.6));
   }

   double bay(double along, double across) {
      return oval(along, across * this.side, this.inlet, 0.91, 0.38, 0.71);
   }

   private static double oval(double along, double across, double x, double z, double width, double length) {
      double u = (along - x) / width;
      double v = (across - z) / length;
      return 1.0 - TerrainNoise.smooth(0.08, 1.0, u * u + v * v);
   }
}
