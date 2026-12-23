package dev.terraalpina.terrain;

public final class ClimateEngine {
   private final long seed;
   private final boolean highlands;
   private final boolean layered;
   private final boolean rugged;
   private final boolean broadMassifs;

   public ClimateEngine(long seed) {
      this(seed, false);
   }

   public ClimateEngine(long seed, boolean highlands) {
      this(seed, highlands ? 3 : 1);
   }

   public ClimateEngine(long seed, int generation) {
      this.seed = seed;
      this.highlands = generation >= 3;
      this.layered = generation >= 4;
      this.rugged = generation >= 5;
      this.broadMassifs = generation >= 6;
   }

   public boolean highlands() {
      return this.highlands;
   }

   public boolean layered() {
      return this.layered;
   }

   public boolean rugged() {
      return this.rugged;
   }

   public boolean broadMassifs() {
      return this.broadMassifs;
   }

   public int elevationBand(int y) {
      return this.highlands ? 80 + Math.round((y - 80) * 0.46F) : y;
   }

   public double moisture(int x, int z) {
      return TerrainNoise.sample(this.seed + 472L, x, z, 680.0);
   }

   public double snowLine(int x, int z) {
      if (this.broadMassifs) {
         return 308.0
            + 34.0 * TerrainNoise.sample(this.seed + 193L, x, z, 1580.0)
            + 24.0 * TerrainNoise.sample(this.seed + 194L, x, z, 260.0)
            + 12.0 * TerrainNoise.sample(this.seed + 195L, x, z, 82.0);
      } else {
         return this.highlands
            ? 392.0 + 34.0 * TerrainNoise.sample(this.seed + 193L, x, z, 1580.0)
            : 219.0 + 17.0 * TerrainNoise.sample(this.seed + 193L, x, z, 940.0);
      }
   }

   public double forestCover(int x, int z, int y) {
      y = this.elevationBand(y);
      double elevation = TerrainNoise.smooth(79.0, 118.0, y) * (1.0 - TerrainNoise.smooth(156.0, 200.0, y));
      double cover = 0.56 * TerrainNoise.sample(this.seed + 539L, x, z, 420.0)
         + 0.3 * TerrainNoise.sample(this.seed + 540L, x, z, 117.0)
         + 0.15 * this.moisture(x, z)
         + 0.27 * elevation;
      if (this.layered) {
         double glades = TerrainNoise.sample(this.seed + 541L, x, z, 188.0);
         cover -= 0.3 * TerrainNoise.smooth(0.26, 0.71, glades) * (1.0 - TerrainNoise.smooth(108.0, 152.0, y));
      }

      if (this.broadMassifs) {
         double foothillBelt = TerrainNoise.smooth(115.0, 165.0, y) * (1.0 - TerrainNoise.smooth(285.0, 345.0, y));
         double valleyMeadow = 1.0 - TerrainNoise.smooth(88.0, 138.0, y);
         cover += 0.28 * foothillBelt - 0.18 * valleyMeadow;
      }

      return cover;
   }
}
