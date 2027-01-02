package dev.terraalpina.minecraft;

import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.terraalpina.terrain.ClimateEngine;
import dev.terraalpina.terrain.LandscapeEcology;
import dev.terraalpina.terrain.KarstCaves;
import dev.terraalpina.terrain.KarstFormations;
import dev.terraalpina.terrain.RegionMap;
import dev.terraalpina.terrain.TerrainGenerator;
import dev.terraalpina.terrain.TerrainNoise;
import dev.terraalpina.terrain.WorldgenConfig;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReferenceArray;
import java.util.function.Predicate;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeResolver;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate.Sampler;
import net.minecraft.world.level.levelgen.RandomState;

public final class AlpinaBiomeSource extends BiomeSource {
   private static final int MACRO_GROVE_CELL = 1344;
   private final AtomicReferenceArray<AlpinaBiomeSource.MacroSite> macroSites = new AtomicReferenceArray<>(512);
   private static final Codec<WorldgenConfig.Quality> QUALITY_CODEC = Codec.STRING.comapFlatMap(var0 -> {
      try {
         return DataResult.success(WorldgenConfig.Quality.valueOf(var0.toUpperCase(Locale.ROOT)));
      } catch (IllegalArgumentException var2) {
         return DataResult.error(() -> "Expected fast, standard or high, got " + var0);
      }
   }, var0 -> var0.name().toLowerCase(Locale.ROOT));
   public static final MapCodec<AlpinaBiomeSource> CODEC = RecordCodecBuilder.mapCodec(
      var0 -> var0.group(
            QUALITY_CODEC.optionalFieldOf("quality", WorldgenConfig.Quality.STANDARD).forGetter(var0x -> var0x.config.quality()),
            Codec.intRange(4, 256).optionalFieldOf("cache_regions", 64).forGetter(var0x -> var0x.config.cacheRegions()),
            Codec.intRange(1, WorldgenConfig.LAKE_DISTRICTS).optionalFieldOf("generation", 1).forGetter(var0x -> var0x.config.generation()),
            Biome.CODEC.fieldOf("plains").forGetter(var0x -> var0x.plains),
            Biome.CODEC.fieldOf("forest").forGetter(var0x -> var0x.forest),
            Biome.CODEC.fieldOf("taiga").forGetter(var0x -> var0x.taiga),
            Biome.CODEC.fieldOf("meadow").forGetter(var0x -> var0x.meadow),
            Biome.CODEC.fieldOf("grove").forGetter(var0x -> var0x.grove),
            Biome.CODEC.fieldOf("rock").forGetter(var0x -> var0x.rock),
            Biome.CODEC.fieldOf("summit").forGetter(var0x -> var0x.summit),
            Biome.CODEC.fieldOf("lake").forGetter(var0x -> var0x.lake),
            AlpinaBiomeSource.LakeBands.CODEC.optionalFieldOf("lake_bands").forGetter(var0x -> var0x.lakeBands),
            AlpinaRegions.CODEC.optionalFieldOf("regions").forGetter(var0x -> var0x.regions),
            Biome.CODEC.optionalFieldOf("scottish_highlands").forGetter(var0x -> var0x.scottishHighlands),
            LandscapePalette.CODEC.optionalFieldOf("landscape_biomes").forGetter(v -> v.landscape)
         )
         .apply(var0, AlpinaBiomeSource::new)
   );
   private final WorldgenConfig config;
   private final Holder<Biome> plains;
   private final Holder<Biome> forest;
   private final Holder<Biome> taiga;
   private final Holder<Biome> meadow;
   private final Holder<Biome> grove;
   private final Holder<Biome> rock;
   private final Holder<Biome> summit;
   private final Holder<Biome> lake;
   private final Optional<AlpinaBiomeSource.LakeBands> lakeBands;
   private final Optional<AlpinaRegions> regions;
   private final Optional<Holder<Biome>> scottishHighlands;
   private final Optional<LandscapePalette> landscape;
   private final BiomeSource surfaceSearch = new AlpinaBiomeSource.SurfaceSearch();
   private volatile AlpinaBiomeSource.WorldTerrain world;

   private AlpinaBiomeSource(
      WorldgenConfig.Quality var1,
      int var2,
      int var3,
      Holder<Biome> var4,
      Holder<Biome> var5,
      Holder<Biome> var6,
      Holder<Biome> var7,
      Holder<Biome> var8,
      Holder<Biome> var9,
      Holder<Biome> var10,
      Holder<Biome> var11,
      Optional<AlpinaBiomeSource.LakeBands> var12,
      Optional<AlpinaRegions> var13,
      Optional<Holder<Biome>> var14,
      Optional<LandscapePalette> landscape
   ) {
      this.config = new WorldgenConfig(var1, var2, var3);
      this.plains = var4;
      this.forest = var5;
      this.taiga = var6;
      this.meadow = var7;
      this.grove = var8;
      this.rock = var9;
      this.summit = var10;
      this.lake = var11;
      this.lakeBands = var12;
      this.regions = var13;
      this.scottishHighlands = var14;
      this.landscape = landscape;
   }

   synchronized void bind(long var1) {
      if (this.world == null) {
         int var3 = Math.min(this.config.generation(), 6);
         int var4 = this.config.generation() >= 14 ? this.config.generation() : var3;
         WorldgenConfig var5 = new WorldgenConfig(this.config.quality(), this.config.cacheRegions(), var4);
         TerrainGenerator var6 = new TerrainGenerator(var1, var5);
         ClimateEngine var7 = this.config.generation() >= WorldgenConfig.ECOSYSTEMS
            ? new ClimateEngine(var1, this.config.generation(), var6) : new ClimateEngine(var1, var3);
         KarstCaves var8 = this.config.generation() >= 7
            ? new KarstCaves(
               var1,
               var6,
               this.config.cacheRegions(),
               this.config.generation() >= 8,
               this.config.generation() >= 9,
               this.config.generation() >= 10,
               this.windingKarst(),
               this.caveFormations()
            )
            : null;
         KarstFormations var9 = this.caveFormations() ? new KarstFormations(var1, var8, var6) : null;
         this.world = new AlpinaBiomeSource.WorldTerrain(var1, var6, var7, var8, var9);
      } else if (this.world.seed() != var1) {
         throw new IllegalStateException("A Terra Alpina biome source belongs to one world seed");
      }
   }

   AlpinaBiomeSource.WorldTerrain world() {
      AlpinaBiomeSource.WorldTerrain var1 = this.world;
      if (var1 == null) {
         throw new IllegalStateException("Terra Alpina biome source must be bound by createState first");
      } else {
         return var1;
      }
   }

   WorldgenConfig.Quality quality() {
      return this.config.quality();
   }

   boolean alpineRevision() {
      return this.config.generation() >= 2;
   }

   boolean highlands() {
      return this.config.generation() >= 3;
   }

   boolean regionalBiomes() {
      return this.config.generation() >= 11 && this.regions.isPresent();
   }

   boolean windingKarst() {
      return this.config.generation() >= 12;
   }

   boolean caveFormations() {
      return this.config.generation() >= 13;
   }

   protected MapCodec<? extends BiomeSource> codec() {
      return CODEC;
   }

   protected Stream<Holder<Biome>> collectPossibleBiomes() {
      Stream var1 = this.surfaceBiomes();
      return this.regionalBiomes() ? Stream.concat(var1, this.regions.orElseThrow().underground().biomes()) : var1;
   }

   private Stream<Holder<Biome>> surfaceBiomes() {
      Stream<Holder<Biome>> var1 = Stream.of(this.plains, this.forest, this.taiga, this.meadow, this.grove, this.rock, this.summit);
      Stream<Holder<Biome>> var2 = Stream.concat(var1, this.usesLakeBands() ? this.lakeBands.orElseThrow().biomes() : Stream.of(this.lake));
      Stream<Holder<Biome>> var3 = this.regionalBiomes() ? Stream.concat(var2, this.regions.orElseThrow().surface().biomes()) : var2;
      Stream<Holder<Biome>> previous = this.scottishHighlands.isPresent() ? Stream.concat(var3, Stream.of(this.scottishHighlands.get())) : var3;
      return this.landscape.map(p -> Stream.concat(previous, p.biomes())).orElse(previous);
   }

   public Pair<BlockPos, Holder<Biome>> findBiomeHorizontal(
      int var1, int var2, int var3, int var4, int var5, Predicate<Holder<Biome>> var6, RandomSource var7, boolean var8, RandomState var9
   ) {
      return this.regionalBiomes() && this.regions.orElseThrow().underground().biomes().noneMatch(var6)
         ? this.surfaceSearch.findBiomeHorizontal(var1, var2, var3, var4, var5, var6, var7, var8, var9)
         : super.findBiomeHorizontal(var1, var2, var3, var4, var5, var6, var7, var8, var9);
   }

   public BiomeResolver createResolver(Sampler var1) {
      AlpinaBiomeSource.WorldTerrain var2 = this.world();
      if (this.regionalBiomes()) {
         AlpinaRegions.Underground var3 = this.regions.orElseThrow().underground();
         return (var3x, var4, var5) -> {
            int var6 = QuartPos.toBlock(var3x) + 2;
            int var7 = QuartPos.toBlock(var4) + 2;
            int var8 = QuartPos.toBlock(var5) + 2;
            RegionMap var9 = var2.terrain().regionAt(var6, var8);
            Holder var10 = this.resolve(var2, var9, var6, var8);
            int var11 = SurfaceGenerator.rockTop(var9, var6, var8);
            if (var7 <= var11 - 16 && var7 >= -54) {
               KarstCaves.Plan var12 = var2.caves().plan(var6 & -16, var8 & -16);
               return var3.resolve(var3.column(var10, var2.seed(), var6, var8, var11, var9.waterAt(var6, var8), var12), var7);
            } else {
               return var10;
            }
         };
      } else {
         return (var2x, var3x, var4) -> this.resolve(var2, QuartPos.toBlock(var2x) + 2, QuartPos.toBlock(var4) + 2);
      }
   }

   public BiomeResolver createResolverForChunk(Sampler var1, int var2, int var3, int var4, int var5, int var6, int var7) {
      AlpinaBiomeSource.WorldTerrain var8 = this.world();
      if (this.regionalBiomes()) {
         return this.regionalResolver(var1, var8, var2, var4, var5, var7);
      } else {
         ArrayList var9 = new ArrayList(var5 * var7);

         for (int var10 = 0; var10 < var7; var10++) {
            for (int var11 = 0; var11 < var5; var11++) {
               var9.add(this.resolve(var8, QuartPos.toBlock(var2 + var11) + 2, QuartPos.toBlock(var4 + var10) + 2));
            }
         }

         return (var7x, var8x, var9x) -> {
            int var10x = var7x - var2;
            int var11x = var9x - var4;
            return var10x >= 0 && var11x >= 0 && var10x < var5 && var11x < var7
               ? (Holder)var9.get(var11x * var5 + var10x)
               : this.resolve(var8, QuartPos.toBlock(var7x) + 2, QuartPos.toBlock(var9x) + 2);
         };
      }
   }

   private BiomeResolver regionalResolver(Sampler var1, AlpinaBiomeSource.WorldTerrain var2, int var3, int var4, int var5, int var6) {
      AlpinaRegions.Underground var7 = this.regions.orElseThrow().underground();
      BiomeResolver var8 = this.createResolver(var1);
      HashMap<Long, KarstCaves.Plan> var9 = new HashMap<>();
      AlpinaRegions.Column[] var10 = new AlpinaRegions.Column[var5 * var6];

      for (int var11 = 0; var11 < var6; var11++) {
         for (int var12 = 0; var12 < var5; var12++) {
            int var13 = QuartPos.toBlock(var3 + var12) + 2;
            int var14 = QuartPos.toBlock(var4 + var11) + 2;
            int var15 = var13 & -16;
            int var16 = var14 & -16;
            long var17 = (long)var15 << 32 | var16 & 4294967295L;
            KarstCaves.Plan var19 = var9.computeIfAbsent(var17, var3x -> var2.caves().plan(var15, var16));
            RegionMap var20 = var2.terrain().regionAt(var13, var14);
            int var21 = SurfaceGenerator.rockTop(var20, var13, var14);
            var10[var11 * var5 + var12] = var7.column(
               this.resolve(var2, var20, var13, var14), var2.seed(), var13, var14, var21, var20.waterAt(var13, var14), var19
            );
         }
      }

      return (var7x, var8x, var9x) -> {
         int var10x = var7x - var3;
         int var11x = var9x - var4;
         return var10x >= 0 && var11x >= 0 && var10x < var5 && var11x < var6
            ? var7.resolve(var10[var11x * var5 + var10x], QuartPos.toBlock(var8x) + 2)
            : var8.getNoiseBiome(var7x, var8x, var9x);
      };
   }

   Holder<Biome> resolve(AlpinaBiomeSource.WorldTerrain var1, int var2, int var3) {
      return this.resolve(var1, var1.terrain().regionAt(var2, var3), var2, var3);
   }

   Holder<Biome> resolve(AlpinaBiomeSource.WorldTerrain var1, RegionMap var2, int var3, int var4) {
      double var5 = var2.heightAt(var3, var4);
      int var7 = (int)Math.floor(var5);
      int var8 = var2.waterAt(var3, var4);
      if (this.landscape.isPresent()) {
         LandscapePalette palette = this.landscape.get();
         LandscapeEcology.Cover cover = LandscapeEcology.cover(var1.seed(), var1.climate(), var1.terrain(), var2, var3, var4, var5, var8);
         Holder<Biome> ecological = switch (cover) {
            case SEA -> palette.sea();
            case DEEP_SEA -> palette.deepSea();
            case SHORE -> palette.rockyShore();
            case VOLCANIC -> palette.volcanic();
            case RIVER -> palette.river();
            case FOREST -> this.forest;
            case TAIGA -> this.taiga;
            case GROVE -> this.grove;
            case MEADOW -> this.meadow;
            case ROCK -> this.rock;
            case SNOW -> this.regions.map(r -> r.surface().snowfield()).orElse(this.summit);
            case SUMMIT -> this.summit;
            case HEATH -> this.scottishHighlands.orElse(this.meadow);
            case LAKE, LEGACY -> null;
         };
         if (ecological != null) return ecological;
      }
      if (var8 > var7) {
         return this.usesLakeBands() ? this.lakeBands.orElseThrow().byDepth(lakeDepth(var2, var3, var4, var8, var5)) : this.lake;
      } else {
         double sw = var2.scottishWeightAt(var3, var4);
         double bw = var2.borealPlainWeightAt(var3, var4);
         double vw = var2.volcanicWeightAt(var3, var4);
         double aw = Math.max(0.0, 1.0 - sw - bw - vw);
         double var9 = var2.slopeAt(var3, var4);
         double var11 = ScottishSurface.effectiveSnowLine(var1.climate(), var3, var4, sw);
         double var13 = var1.climate().moisture(var3, var4);
         int var15 = var1.climate().elevationBand(var7);
         double sA = aw + 0.09 * TerrainNoise.sample(var1.seed() + 7010L, var3, var4, 42.0);
         double sS = sw > 0.0 ? sw + 0.09 * TerrainNoise.sample(var1.seed() + 7011L, var3, var4, 42.0) : -1.0;
         double sB = bw > 0.0 ? bw + 0.09 * TerrainNoise.sample(var1.seed() + 7012L, var3, var4, 42.0) : -1.0;
         double sV = vw > 0.0 ? vw + 0.09 * TerrainNoise.sample(var1.seed() + 7013L, var3, var4, 42.0) : -1.0;
         if (var7 < var11 - 6.0 && (sS > sA || sB > sA || sV > sA)) {
            if (sB >= sS && sB >= sV) {
               double borealMeadow = 0.65 * TerrainNoise.sample(var1.seed() + 7611L, var3, var4, 210.0)
                  + 0.35 * TerrainNoise.sample(var1.seed() + 7612L, var3, var4, 78.0);
               return borealMeadow > 0.22 ? this.meadow : this.taiga;
            }
            if (this.scottishHighlands.isPresent()) {
               if (sS >= sV && var2.coastalSeaWeightAt(var3, var4) < 0.14) {
                  double grove = dev.terraalpina.terrain.BiomeClimate.glenWoodland(var1.seed(), var3, var4, var7, var9, var11);
                  if (grove * sw > 0.62) return this.forest;
                  if (bw > 0.22 && grove + bw > 0.82) return this.grove;
               }
               return this.scottishHighlands.get();
            }
         }
         if (this.regionalBiomes()) {
            return this.alpineRegion(var1, var3, var7, var4, var9, var11, var13, var15);
         } else if (var7 >= var11) {
            return this.summit;
         } else if (var9 > 0.9 && var15 > 128) {
            return this.rock;
         } else if (this.alpineRevision()) {
            if (var7 > var11 - (this.highlands() ? 63 : 32)) {
               return this.grove;
            } else if ((long)var3 * var3 + (long)var4 * var4 < 8100L) {
               return this.meadow;
            } else {
               double var16 = var1.climate().forestCover(var3, var4, var7);
               if (var16 > -0.1 && var15 > 83) {
                  return this.taiga;
               } else if (var16 > 0.22) {
                  return this.forest;
               } else {
                  return var15 > 95 ? this.meadow : this.plains;
               }
            }
         } else if (var7 > var11 - 43.0) {
            return this.grove;
         } else if (var7 > 122 || (long)var3 * var3 + (long)var4 * var4 < 36100L) {
            return this.meadow;
         } else if (!(var13 > 0.42) && (!(var13 > -0.06) || var7 <= 99)) {
            return var13 > 0.02 ? this.forest : this.plains;
         } else {
            return this.taiga;
         }
      }
   }

   private Holder<Biome> alpineRegion(AlpinaBiomeSource.WorldTerrain var1, int var2, int var3, int var4, double var5, double var7, double var9, int var11) {
      AlpinaRegions.Surface var12 = this.regions.orElseThrow().surface();
      double var13 = TerrainNoise.sample(var1.seed() ^ 5474810158751707361L, var2, var4, 116.0);
      double var15 = var7 + 14.0 * var13;
      double var17 = var1.climate().forestCover(var2, var4, var3);
      double var19 = var5 + 0.09 * var13;
      if (var3 > var15 + 43.0) {
         return this.summit;
      } else if (var3 >= var15 - 10.0) {
         return var19 > 1.15 ? this.summit : var12.snowfield();
      } else if (this.windingKarst() && var12.variety().isPresent() && var19 > 0.76 && var11 > 127 && var9 < -0.08) {
         return var12.variety().orElseThrow().scree();
      } else if (var19 > 0.96 && var11 > 124) {
         return this.rock;
      } else if (var3 > var15 - 51.0) {
         return this.grove;
      } else if ((long)var2 * var2 + (long)var4 * var4 < 8100L) {
         return this.meadow;
      } else {
         double var21 = 0.58 * var9 + 0.42 * var13;
         AlpinaBiomeSource.MacroResult var23 = this.macroGroveAt(var1, var2, var4);
         if (var23.kind == AlpinaBiomeSource.MacroKind.BIRCH) {
            if (var23.zone > 0 && var11 < 142 && var19 < 0.78) {
               if (var23.zone == 2 && this.windingKarst() && var12.variety().isPresent()) {
                  return var12.variety().orElseThrow().matureBirch();
               }

               return var12.birch();
            }

            if (var23.zone == -1 && var11 < 146 && var19 < 0.68) {
               return var21 > 0.0 ? var12.flowers() : (var11 > 95 ? this.meadow : this.plains);
            }
         } else if (var23.kind == AlpinaBiomeSource.MacroKind.PINE) {
            if (var23.zone > 0 && var11 < 162 && var19 < 0.8) {
               return var12.oldGrowth();
            }

            if (var23.zone == -1 && var11 < 158 && var19 < 0.68) {
               return var11 > 93 ? this.meadow : this.plains;
            }
         } else if (var23.kind == AlpinaBiomeSource.MacroKind.CHERRY && this.windingKarst() && var12.variety().isPresent()) {
            if (var23.zone > 0 && var11 > 78 && var11 < 138 && var19 < 0.72 && (!this.naturalShores() || var17 < 0.045)) {
               return var12.variety().orElseThrow().cherry();
            }

            if (var23.zone == -1 && var11 < 144 && var19 < 0.66) {
               return var12.flowers();
            }
         }

         if (var11 > 116 && var19 > 0.57 && var3 > var15 - 154.0) {
            return var12.windswept();
         } else {
            double var24 = openField(var1.seed(), var2, var4);
            if (var24 > 0.13 && var11 < 144 && var19 < 0.52) {
               if (var24 > 0.25) {
                  return var11 > 95 ? this.meadow : this.plains;
               } else {
                  return var21 > 0.06 && var11 < 136 ? var12.flowers() : (var11 > 94 ? this.meadow : this.plains);
               }
            } else if (var17 > 0.24 + 0.08 * var13 && var11 > 94) {
               return this.taiga;
            } else if (var11 < 120 && var17 >= 0.14) {
               return this.forest;
            } else if (var11 < 142 && var17 > -0.34 && var21 > 0.04 && var19 < 0.52) {
               return var12.flowers();
            } else {
               return var11 > 94 ? this.meadow : this.plains;
            }
         }
      }
   }

   static double openField(long var0, int var2, int var3) {
      double var4 = var2
         + 210.0 * TerrainNoise.sample(var0 ^ 1032481567L, var2, var3, 390.0)
         + 65.0 * TerrainNoise.sample(var0 ^ 2759727555L, var2, var3, 130.0);
      double var6 = var3
         + 210.0 * TerrainNoise.sample(var0 ^ 2354181165L, var2, var3, 390.0)
         + 65.0 * TerrainNoise.sample(var0 ^ 512939957L, var2, var3, 130.0);
      double var8 = var4 * 0.79863551 - var6 * 0.60181502;
      double var10 = var4 * 0.60181502 + var6 * 0.79863551;
      return 0.68 * TerrainNoise.sample(var0 ^ 1657359985L, var8, var10, 740.0) + 0.32 * TerrainNoise.sample(var0 ^ 3551625001L, var8, var10, 280.0);
   }

   static double autumnField(long var0, int var2, int var3) {
      double var4 = var2
         + 230.0 * TerrainNoise.sample(var0 ^ 1260509671L, var2, var3, 430.0)
         + 70.0 * TerrainNoise.sample(var0 ^ 2445822517L, var2, var3, 140.0);
      double var6 = var3
         + 230.0 * TerrainNoise.sample(var0 ^ 1870539545L, var2, var3, 430.0)
         + 70.0 * TerrainNoise.sample(var0 ^ 760455409L, var2, var3, 140.0);
      double var8 = var4 * 0.79863551 - var6 * 0.60181502;
      double var10 = var4 * 0.60181502 + var6 * 0.79863551;
      return 0.68 * TerrainNoise.sample(var0 ^ 390701781L, var8, var10, 820.0) + 0.32 * TerrainNoise.sample(var0 ^ 1491321243L, var8, var10, 310.0);
   }

   AlpinaBiomeSource.MacroResult macroGroveAt(AlpinaBiomeSource.WorldTerrain var1, int var2, int var3) {
      int var4 = Math.floorDiv(var2, 1344);
      int var5 = Math.floorDiv(var3, 1344);
      AlpinaBiomeSource.MacroSite var6 = this.resolveMacroSite(var1, var4, var5);
      if (var6.kind == AlpinaBiomeSource.MacroKind.NONE) {
         return new AlpinaBiomeSource.MacroResult(AlpinaBiomeSource.MacroKind.NONE, 0);
      } else {
         int var7 = var2 - var6.centerX;
         int var8 = var3 - var6.centerZ;
         if ((long)var7 * var7 + (long)var8 * var8 > 202500L) {
            return new AlpinaBiomeSource.MacroResult(AlpinaBiomeSource.MacroKind.NONE, 0);
         } else {
            double var9 = var7
               + 68.0 * TerrainNoise.sample(var1.seed() ^ 982631037L, var2, var3, 195.0)
               + 22.0 * TerrainNoise.sample(var1.seed() ^ 1910524693L, var2, var3, 62.0);
            double var11 = var8
               + 68.0 * TerrainNoise.sample(var1.seed() ^ 1546358593L, var2, var3, 195.0)
               + 22.0 * TerrainNoise.sample(var1.seed() ^ 434611763L, var2, var3, 62.0);
            double var13 = Math.cos(var6.angle);
            double var15 = Math.sin(var6.angle);
            double var17 = var9 * var13 + var11 * var15;
            double var19 = (-var9 * var15 + var11 * var13) / 0.74;
            double var21 = Math.sqrt(var17 * var17 + var19 * var19);
            if (var6.kind == AlpinaBiomeSource.MacroKind.BIRCH && var21 <= var6.radius * 0.58) {
               return new AlpinaBiomeSource.MacroResult(AlpinaBiomeSource.MacroKind.BIRCH, 2);
            } else if (var21 <= var6.radius) {
               return new AlpinaBiomeSource.MacroResult(var6.kind, 1);
            } else {
               double var23 = var6.kind == AlpinaBiomeSource.MacroKind.PINE ? 82.0 : 76.0;
               return var21 <= var6.radius + var23
                  ? new AlpinaBiomeSource.MacroResult(var6.kind, -1)
                  : new AlpinaBiomeSource.MacroResult(AlpinaBiomeSource.MacroKind.NONE, 0);
            }
         }
      }
   }

   private AlpinaBiomeSource.MacroSite resolveMacroSite(AlpinaBiomeSource.WorldTerrain var1, int var2, int var3) {
      int var4 = var2 & 31 | (var3 & 15) << 5;
      AlpinaBiomeSource.MacroSite var5 = this.macroSites.get(var4);
      if (var5 != null && var5.cellX == var2 && var5.cellZ == var3) {
         return var5;
      } else {
         long var6 = TerrainNoise.hash(var1.seed() ^ 134480468763573L, var2, var3);
         double var8 = TerrainNoise.unit(var6);
         if (var8 < 0.3) {
            AlpinaBiomeSource.MacroSite var38 = new AlpinaBiomeSource.MacroSite(var2, var3, AlpinaBiomeSource.MacroKind.NONE, 0, 0, 0.0, 0.0);
            this.macroSites.set(var4, var38);
            return var38;
         } else {
            AlpinaBiomeSource.MacroKind var10;
            if (var8 < 0.56) {
               var10 = AlpinaBiomeSource.MacroKind.BIRCH;
            } else if (var8 < 0.74) {
               var10 = AlpinaBiomeSource.MacroKind.PINE;
            } else {
               var10 = AlpinaBiomeSource.MacroKind.CHERRY;
            }

            short var11 = 450;
            int var12 = 1344 - 2 * var11;
            int var13 = var2 * 1344;
            int var14 = var3 * 1344;
            int var15 = 0;
            int var16 = 0;
            double var17 = Double.MAX_VALUE;
            long var19 = 0L;
            boolean var21 = false;

            for (int var22 = 0; var22 < 12; var22++) {
               long var23 = var22 == 0 ? var6 : TerrainNoise.hash(var6, var22 + 19L, var22 * 37L);
               int var25 = var13 + var11 + (int)Long.remainderUnsigned(var23, var12);
               int var26 = var14 + var11 + (int)Long.remainderUnsigned(var23 >>> 16, var12);
               if ((long)var25 * var25 + (long)var26 * var26 >= 336400L) {
                  RegionMap var27 = var1.terrain().regionAt(var25, var26);
                  int var28 = SurfaceGenerator.rockTop(var27, var25, var26);
                  int var29 = var1.climate().elevationBand(var28);
                  double var30 = var27.slopeAt(var25, var26);
                  double var32 = ScottishSurface.effectiveSnowLine(var1.climate(), var25, var26, var27.scottishWeightAt(var25, var26));
                  if (var27.waterAt(var25, var26) < var28 - 1 && !(var30 >= 0.62)) {
                     if (var10 == AlpinaBiomeSource.MacroKind.BIRCH) {
                        if (var29 <= 134 && var28 < var32 - 52.0) {
                           double var34 = var29 + var30 * 30.0;
                           if (!var21 || var34 < var17) {
                              var21 = true;
                              var17 = var34;
                              var15 = var25;
                              var16 = var26;
                              var19 = var23;
                           }
                        }
                     } else if (var10 == AlpinaBiomeSource.MacroKind.PINE) {
                        if (var29 >= 86 && var29 <= 148 && var28 < var32 - 42.0) {
                           double var42 = Math.abs(var29 - 116.0) + var30 * 25.0;
                           if (!var21 || var42 < var17) {
                              var21 = true;
                              var17 = var42;
                              var15 = var25;
                              var16 = var26;
                              var19 = var23;
                           }
                        }
                     } else if (var10 == AlpinaBiomeSource.MacroKind.CHERRY) {
                        double var43 = var1.climate().forestCover(var25, var26, var28);
                        if (var29 >= 80 && var29 <= 132 && var28 < var32 - 56.0 && (!this.naturalShores() || var43 < 0.03)) {
                           double var36 = var43 * 120.0 + var30 * 30.0;
                           if (!var21 || var36 < var17) {
                              var21 = true;
                              var17 = var36;
                              var15 = var25;
                              var16 = var26;
                              var19 = var23;
                           }
                        }
                     }
                  }
               }
            }

            if (var21) {
               double var40 = switch (var10) {
                  case NONE -> 0.0;
                  case BIRCH -> 215.0 + Long.remainderUnsigned(var19 >>> 32, 70L);
                  case PINE -> 220.0 + Long.remainderUnsigned(var19 >>> 32, 72L);
                  case CHERRY -> 220.0 + Long.remainderUnsigned(var19 >>> 32, 70L);
               };
               double var24 = (var19 >>> 44 & 15L) * (Math.PI / 8);
               AlpinaBiomeSource.MacroSite var41 = new AlpinaBiomeSource.MacroSite(var2, var3, var10, var15, var16, var40, var24);
               this.macroSites.set(var4, var41);
               return var41;
            } else {
               AlpinaBiomeSource.MacroSite var39 = new AlpinaBiomeSource.MacroSite(var2, var3, AlpinaBiomeSource.MacroKind.NONE, 0, 0, 0.0, 0.0);
               this.macroSites.set(var4, var39);
               return var39;
            }
         }
      }
   }

   private boolean usesLakeBands() {
      return this.config.generation() >= 5 && this.lakeBands.isPresent();
   }

   boolean protectedLakeBanks() {
      return this.config.generation() >= 15;
   }

   boolean naturalShores() {
      return this.config.generation() >= 16;
   }

   private static double lakeDepth(RegionMap var0, int var1, int var2, int var3, double var4) {
      double var6 = var3 - var4;
      if (var6 < 5.0) {
         return var6;
      } else {
         double var8 = Math.max(
            Math.max(var0.heightAt(var1 - 6, var2), var0.heightAt(var1 + 6, var2)), Math.max(var0.heightAt(var1, var2 - 6), var0.heightAt(var1, var2 + 6))
         );
         return Math.min(var6, 4.0 + Math.max(0.0, var3 - var8));
      }
   }

   private record LandscapePalette(Holder<Biome> sea, Holder<Biome> deepSea, Holder<Biome> rockyShore, Holder<Biome> river, Holder<Biome> volcanic) {
      static final Codec<LandscapePalette> CODEC = RecordCodecBuilder.create(i -> i.group(
         Biome.CODEC.fieldOf("sea").forGetter(LandscapePalette::sea),
         Biome.CODEC.fieldOf("deep_sea").forGetter(LandscapePalette::deepSea),
         Biome.CODEC.fieldOf("rocky_shore").forGetter(LandscapePalette::rockyShore),
         Biome.CODEC.fieldOf("river").forGetter(LandscapePalette::river),
         Biome.CODEC.fieldOf("volcanic").forGetter(LandscapePalette::volcanic)
      ).apply(i, LandscapePalette::new));
      Stream<Holder<Biome>> biomes() {return Stream.of(sea,deepSea,rockyShore,river,volcanic);}
   }

   private record LakeBands(Holder<Biome> shelf, Holder<Biome> shallows, Holder<Biome> open, Holder<Biome> deep, Holder<Biome> basin) {
      static final Codec<AlpinaBiomeSource.LakeBands> CODEC = RecordCodecBuilder.create(
         var0 -> var0.group(
               Biome.CODEC.fieldOf("shelf").forGetter(AlpinaBiomeSource.LakeBands::shelf),
               Biome.CODEC.fieldOf("shallows").forGetter(AlpinaBiomeSource.LakeBands::shallows),
               Biome.CODEC.fieldOf("open").forGetter(AlpinaBiomeSource.LakeBands::open),
               Biome.CODEC.fieldOf("deep").forGetter(AlpinaBiomeSource.LakeBands::deep),
               Biome.CODEC.fieldOf("basin").forGetter(AlpinaBiomeSource.LakeBands::basin)
            )
            .apply(var0, AlpinaBiomeSource.LakeBands::new)
      );

      Stream<Holder<Biome>> biomes() {
         return Stream.of(this.shelf, this.shallows, this.open, this.deep, this.basin);
      }

      Holder<Biome> byDepth(double var1) {
         if (var1 < 5.0) {
            return this.shelf;
         } else if (var1 < 13.0) {
            return this.shallows;
         } else if (var1 < 25.0) {
            return this.open;
         } else {
            return var1 < 44.0 ? this.deep : this.basin;
         }
      }
   }

   static enum MacroKind {
      NONE,
      BIRCH,
      PINE,
      CHERRY;
   }

   record MacroResult(AlpinaBiomeSource.MacroKind kind, int zone) {
   }

   private record MacroSite(int cellX, int cellZ, AlpinaBiomeSource.MacroKind kind, int centerX, int centerZ, double radius, double angle) {
   }

   private final class SurfaceSearch extends BiomeSource {
      private SurfaceSearch() {
         Objects.requireNonNull(AlpinaBiomeSource.this);
         Objects.requireNonNull(AlpinaBiomeSource.this);
         super();
      }

      protected MapCodec<? extends BiomeSource> codec() {
         return AlpinaBiomeSource.CODEC;
      }

      protected Stream<Holder<Biome>> collectPossibleBiomes() {
         return AlpinaBiomeSource.this.surfaceBiomes();
      }

      public BiomeResolver createResolver(Sampler var1) {
         AlpinaBiomeSource.WorldTerrain var2 = AlpinaBiomeSource.this.world();
         return (var2x, var3, var4) -> AlpinaBiomeSource.this.resolve(var2, QuartPos.toBlock(var2x) + 2, QuartPos.toBlock(var4) + 2);
      }
   }

   record WorldTerrain(long seed, TerrainGenerator terrain, ClimateEngine climate, KarstCaves caves, KarstFormations formations) {
   }
}
