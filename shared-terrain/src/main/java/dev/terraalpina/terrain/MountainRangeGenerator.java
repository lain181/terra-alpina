package dev.terraalpina.terrain;

final class MountainRangeGenerator {
   private final long seed;
   private final double cos;
   private final double sin;
   private final double phase;

   MountainRangeGenerator(long seed) {
      this.seed = seed;
      double orientation = TerrainNoise.unit(TerrainNoise.hash(seed, 3L, 17L)) * Math.PI;
      this.cos = StrictMath.cos(orientation);
      this.sin = StrictMath.sin(orientation);
      double offset = 0.12 + 0.075 * TerrainNoise.unit(TerrainNoise.hash(seed, 2L, 19L));
      double side = (TerrainNoise.hash(seed, 5L, 19L) & 1L) == 0L ? -1.0 : 1.0;
      this.phase = side * offset - this.warp(0.0, 0.0);
   }

   double elevation(int x, int z) {
      double across = x * this.cos - z * this.sin;
      double along = x * this.sin + z * this.cos;
      double wave = Math.abs(StrictMath.sin(Math.PI * (across / 1320.0 + this.warp(across, along) + this.phase)));
      double crest = 1.0 - wave;
      double massif = TerrainNoise.smooth(-0.3, 0.42, TerrainNoise.sample(this.seed + 3L, x, z, 3300.0));
      double fromOrigin = StrictMath.hypot(x, z);
      double nearSpawn = 1.0 - TerrainNoise.smooth(1900.0, 3500.0, fromOrigin);
      double alpine = Math.max(massif, nearSpawn * 0.89) * TerrainNoise.smooth(52.0, 340.0, fromOrigin);
      double plain = 79.0 + 4.0 * TerrainNoise.sample(this.seed + 4L, x, z, 550.0) + 1.25 * TerrainNoise.sample(this.seed + 5L, x, z, 97.0);
      double foothills = 43.0 * TerrainNoise.smooth(0.04, 0.7, crest);
      double summitProfile = crest * crest * crest;
      double summit = (172.0 + 28.0 * TerrainNoise.sample(this.seed + 6L, across, along * 0.45, 530.0)) * summitProfile;
      double buttresses = 23.0 * TerrainNoise.smooth(0.05, 0.65, crest) * TerrainNoise.sample(this.seed + 7L, across, along, 179.0)
         + 11.0 * Math.sqrt(crest) * TerrainNoise.sample(this.seed + 8L, x, z, 53.0)
         + 4.0 * crest * TerrainNoise.sample(this.seed + 9L, x, z, 21.0);
      double valley = 17.0 * TerrainNoise.smooth(0.74, 1.0, wave);
      return MathCompat.clamp(plain + alpine * (foothills + summit + buttresses - valley), 48.0, 308.0);
   }

   private double warp(double across, double along) {
      return 0.65 * TerrainNoise.sample(this.seed + 1L, across, along * 0.55, 1300.0) + 0.13 * TerrainNoise.sample(this.seed + 2L, across, along * 0.7, 430.0);
   }
}
