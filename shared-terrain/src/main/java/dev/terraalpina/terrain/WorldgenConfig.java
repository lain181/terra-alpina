package dev.terraalpina.terrain;

public record WorldgenConfig(WorldgenConfig.Quality quality, int cacheRegions, int generation) {
   public static final int REGION_SIZE = 512;
   public static final int DEFAULT_CACHE_REGIONS = 64;
   public static final int HIGHLANDS = 3;
   public static final int LAYERED_HIGHLANDS = 4;
   public static final int ALPINE_RELIEF = 5;
   public static final int BROAD_MASSIFS = 6;
   public static final int KARST_CAVES = 7;
   public static final int COLOSSAL_CAVES = 8;
   public static final int LINKED_KARST = 9;
   public static final int OPEN_VAULTS = 10;
   public static final int BIOME_REGIONS = 11;
   public static final int WINDING_KARST = 12;
   public static final int CAVE_FORMATIONS = 13;
   public static final int DIVERSE_LAKES = 14;
   public static final int MEGA_LAKES = 15;
   public static final int NATURAL_SHORES = 16;
   public static final int GRADED_SHORES = 17;
   public static final int ECOSYSTEMS = 18;
   public static final int NATURAL_MASSIFS = 19;
   public static final int MARITIME_MOUNTAINS = 20;
   public static final int MOUNTAIN_HEADWATERS = 21;
   public static final int NATURAL_LANDSCAPES = 22;
   public static final int ALPINE_PERSPECTIVE = 23;
   public static final int ATLANTIC_RELIEF = 24;
   public static final int CONTINENTAL_SHELF = 25;
   public static final int LAKE_FLANKS = 26;
   public static final int GREAT_LAKES = 27;
   public static final int DELTAS = 28;
   public static final int ALPINE_CATCHMENT = 29;
   public static final int LAKE_DISTRICTS = 30;
   public static final int HIGHLANDS_HEIGHT = 768;

   public WorldgenConfig(WorldgenConfig.Quality quality, int cacheRegions, int generation) {
      if (cacheRegions < 4 || cacheRegions > 256) {
         throw new IllegalArgumentException("cache_regions must be between 4 and 256");
      } else if (generation >= 1 && generation <= LAKE_DISTRICTS) {
         this.quality = quality;
         this.cacheRegions = cacheRegions;
         this.generation = generation;
      } else {
         throw new IllegalArgumentException("generation must be between 1 and " + LAKE_DISTRICTS);
      }
   }

   public WorldgenConfig(WorldgenConfig.Quality quality, int cacheRegions) {
      this(quality, cacheRegions, 6);
   }

   public static enum Quality {
      FAST(16, 2),
      STANDARD(8, 4),
      HIGH(4, 6);

      final int spacing;
      final int erosionPasses;

      private Quality(int spacing, int erosionPasses) {
         this.spacing = spacing;
         this.erosionPasses = erosionPasses;
      }
   }
}
