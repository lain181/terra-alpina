package dev.terraalpina.terrain;

record GlacialValley(double ux, double uz) {
   static final int LAKE_DISTANCE = 725;

   static GlacialValley fromSeed(long seed) {
      double orientation = (Math.PI * 2) * TerrainNoise.unit(TerrainNoise.hash(seed + 211L, 4L, 9L));
      return new GlacialValley(StrictMath.cos(orientation), StrictMath.sin(orientation));
   }

   double along(double x, double z) {
      return x * this.ux + z * this.uz;
   }

   double across(double x, double z) {
      return z * this.ux - x * this.uz;
   }

   double x(double along, double across) {
      return along * this.ux - across * this.uz;
   }

   double z(double along, double across) {
      return along * this.uz + across * this.ux;
   }
}
