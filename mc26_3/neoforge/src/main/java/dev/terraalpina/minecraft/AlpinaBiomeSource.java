package dev.terraalpina.minecraft;

import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.terraalpina.terrain.ClimateEngine;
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
   private final java.util.concurrent.atomic.AtomicReferenceArray<MacroSite> macroSites =
      new java.util.concurrent.atomic.AtomicReferenceArray<>(512);
   enum MacroKind { NONE, BIRCH, PINE, CHERRY }
   private record MacroSite(int cellX, int cellZ, MacroKind kind, int centerX, int centerZ, double radius, double angle) {}
   record MacroResult(MacroKind kind, int zone) {} // zone: 2=core, 1=grove, -1=meadow halo, 0=outside
   private static final Codec<WorldgenConfig.Quality> QUALITY_CODEC = Codec.STRING.comapFlatMap(value -> {
      try {
         return DataResult.success(WorldgenConfig.Quality.valueOf(value.toUpperCase(Locale.ROOT)));
      } catch (IllegalArgumentException var2) {
         return DataResult.error(() -> "Expected fast, standard or high, got " + value);
      }
   }, quality -> quality.name().toLowerCase(Locale.ROOT));
   public static final MapCodec<AlpinaBiomeSource> CODEC = RecordCodecBuilder.mapCodec(
      instance -> instance.group(
            QUALITY_CODEC.optionalFieldOf("quality", WorldgenConfig.Quality.STANDARD).forGetter(source -> source.config.quality()),
            Codec.intRange(4, 256).optionalFieldOf("cache_regions", 64).forGetter(source -> source.config.cacheRegions()),
            Codec.intRange(1, WorldgenConfig.GRADED_SHORES).optionalFieldOf("generation", 1).forGetter(source -> source.config.generation()),
            Biome.CODEC.fieldOf("plains").forGetter(source -> source.plains),
            Biome.CODEC.fieldOf("forest").forGetter(source -> source.forest),
            Biome.CODEC.fieldOf("taiga").forGetter(source -> source.taiga),
            Biome.CODEC.fieldOf("meadow").forGetter(source -> source.meadow),
            Biome.CODEC.fieldOf("grove").forGetter(source -> source.grove),
            Biome.CODEC.fieldOf("rock").forGetter(source -> source.rock),
            Biome.CODEC.fieldOf("summit").forGetter(source -> source.summit),
            Biome.CODEC.fieldOf("lake").forGetter(source -> source.lake),
            AlpinaBiomeSource.LakeBands.CODEC.optionalFieldOf("lake_bands").forGetter(source -> source.lakeBands),
            AlpinaRegions.CODEC.optionalFieldOf("regions").forGetter(source -> source.regions)
         )
         .apply(instance, AlpinaBiomeSource::new)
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
   private final BiomeSource surfaceSearch = new AlpinaBiomeSource.SurfaceSearch();
   private volatile AlpinaBiomeSource.WorldTerrain world;

   private AlpinaBiomeSource(
      WorldgenConfig.Quality quality,
      int cacheRegions,
      int generation,
      Holder<Biome> plains,
      Holder<Biome> forest,
      Holder<Biome> taiga,
      Holder<Biome> meadow,
      Holder<Biome> grove,
      Holder<Biome> rock,
      Holder<Biome> summit,
      Holder<Biome> lake,
      Optional<AlpinaBiomeSource.LakeBands> lakeBands,
      Optional<AlpinaRegions> regions
   ) {
      this.config = new WorldgenConfig(quality, cacheRegions, generation);
      this.plains = plains;
      this.forest = forest;
      this.taiga = taiga;
      this.meadow = meadow;
      this.grove = grove;
      this.rock = rock;
      this.summit = summit;
      this.lake = lake;
      this.lakeBands = lakeBands;
      this.regions = regions;
   }

   synchronized void bind(long seed) {
      if (this.world == null) {
         int surfaceGeneration = Math.min(this.config.generation(), 6);
         int terrainGeneration = this.config.generation() >= WorldgenConfig.DIVERSE_LAKES ? this.config.generation() : surfaceGeneration;
         WorldgenConfig surfaceConfig = new WorldgenConfig(this.config.quality(), this.config.cacheRegions(), terrainGeneration);
         TerrainGenerator terrain = new TerrainGenerator(seed, surfaceConfig);
         ClimateEngine climate = new ClimateEngine(seed, surfaceGeneration);
         KarstCaves caves = this.config.generation() >= 7
            ? new KarstCaves(
               seed,
               terrain,
               this.config.cacheRegions(),
               this.config.generation() >= 8,
               this.config.generation() >= 9,
               this.config.generation() >= 10,
               this.windingKarst(),
               this.caveFormations()
            )
            : null;
         KarstFormations formations = this.caveFormations() ? new KarstFormations(seed, caves, terrain) : null;
         this.world = new AlpinaBiomeSource.WorldTerrain(seed, terrain, climate, caves, formations);
      } else if (this.world.seed() != seed) {
         throw new IllegalStateException("A Terra Alpina biome source belongs to one world seed");
      }
   }

   AlpinaBiomeSource.WorldTerrain world() {
      AlpinaBiomeSource.WorldTerrain result = this.world;
      if (result == null) {
         throw new IllegalStateException("Terra Alpina biome source must be bound by createState first");
      } else {
         return result;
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
      Stream<Holder<Biome>> base = this.surfaceBiomes();
      return this.regionalBiomes() ? Stream.concat(base, this.regions.orElseThrow().underground().biomes()) : base;
   }

   private Stream<Holder<Biome>> surfaceBiomes() {
      Stream<Holder<Biome>> land = Stream.of(this.plains, this.forest, this.taiga, this.meadow, this.grove, this.rock, this.summit);
      Stream<Holder<Biome>> base = Stream.concat(land, this.usesLakeBands() ? this.lakeBands.orElseThrow().biomes() : Stream.of(this.lake));
      return this.regionalBiomes() ? Stream.concat(base, this.regions.orElseThrow().surface().biomes()) : base;
   }

   public Pair<BlockPos, Holder<Biome>> findBiomeHorizontal(
      int x, int y, int z, int radius, int step, Predicate<Holder<Biome>> predicate, RandomSource random, boolean closest, RandomState state
   ) {
      return this.regionalBiomes() && this.regions.orElseThrow().underground().biomes().noneMatch(predicate)
         ? this.surfaceSearch.findBiomeHorizontal(x, y, z, radius, step, predicate, random, closest, state)
         : super.findBiomeHorizontal(x, y, z, radius, step, predicate, random, closest, state);
   }

   public BiomeResolver createResolver(Sampler sampler) {
      AlpinaBiomeSource.WorldTerrain active = this.world();
      if (this.regionalBiomes()) {
         AlpinaRegions.Underground underground = this.regions.orElseThrow().underground();
         return (qx, qy, qz) -> {
            int x = QuartPos.toBlock(qx) + 2;
            int y = QuartPos.toBlock(qy) + 2;
            int z = QuartPos.toBlock(qz) + 2;
            RegionMap map = active.terrain().regionAt(x, z);
            Holder<Biome> surface = this.resolve(active, map, x, z);
            int top = SurfaceGenerator.rockTop(map, x, z);
            if (y <= top - 16 && y >= -54) {
               KarstCaves.Plan plan = active.caves().plan(x & -16, z & -16);
               return underground.resolve(underground.column(surface, active.seed(), x, z, top, map.waterAt(x, z), plan), y);
            } else {
               return surface;
            }
         };
      } else {
         return (qx, qy, qz) -> this.resolve(active, QuartPos.toBlock(qx) + 2, QuartPos.toBlock(qz) + 2);
      }
   }

   public BiomeResolver createResolverForChunk(Sampler sampler, int quartX, int quartY, int quartZ, int sizeX, int sizeY, int sizeZ) {
      AlpinaBiomeSource.WorldTerrain active = this.world();
      if (this.regionalBiomes()) {
         return this.regionalResolver(sampler, active, quartX, quartZ, sizeX, sizeZ);
      } else {
         ArrayList<Holder<Biome>> columns = new ArrayList<>(sizeX * sizeZ);

         for (int z = 0; z < sizeZ; z++) {
            for (int x = 0; x < sizeX; x++) {
               columns.add(this.resolve(active, QuartPos.toBlock(quartX + x) + 2, QuartPos.toBlock(quartZ + z) + 2));
            }
         }

         return (xx, y, zx) -> {
            int dx = xx - quartX;
            int dz = zx - quartZ;
            return dx >= 0 && dz >= 0 && dx < sizeX && dz < sizeZ
               ? columns.get(dz * sizeX + dx)
               : this.resolve(active, QuartPos.toBlock(xx) + 2, QuartPos.toBlock(zx) + 2);
         };
      }
   }

   private BiomeResolver regionalResolver(Sampler sampler, AlpinaBiomeSource.WorldTerrain active, int quartX, int quartZ, int sizeX, int sizeZ) {
      AlpinaRegions.Underground underground = this.regions.orElseThrow().underground();
      BiomeResolver fallback = this.createResolver(sampler);
      HashMap<Long, KarstCaves.Plan> plans = new HashMap<>();
      AlpinaRegions.Column[] columns = new AlpinaRegions.Column[sizeX * sizeZ];

      for (int dz = 0; dz < sizeZ; dz++) {
         for (int dx = 0; dx < sizeX; dx++) {
            int x = QuartPos.toBlock(quartX + dx) + 2;
            int z = QuartPos.toBlock(quartZ + dz) + 2;
            int cx = x & -16;
            int cz = z & -16;
            long key = (long)cx << 32 | cz & 4294967295L;
            KarstCaves.Plan plan = plans.computeIfAbsent(key, ignored -> active.caves().plan(cx, cz));
            RegionMap region = active.terrain().regionAt(x, z);
            int top = SurfaceGenerator.rockTop(region, x, z);
            columns[dz * sizeX + dx] = underground.column(this.resolve(active, region, x, z), active.seed(), x, z, top, region.waterAt(x, z), plan);
         }
      }

      return (xx, y, zx) -> {
         int dxx = xx - quartX;
         int dzx = zx - quartZ;
         return dxx >= 0 && dzx >= 0 && dxx < sizeX && dzx < sizeZ
            ? underground.resolve(columns[dzx * sizeX + dxx], QuartPos.toBlock(y) + 2)
            : fallback.getNoiseBiome(xx, y, zx);
      };
   }

   Holder<Biome> resolve(AlpinaBiomeSource.WorldTerrain active, int x, int z) {
      return this.resolve(active, active.terrain().regionAt(x, z), x, z);
   }

   Holder<Biome> resolve(AlpinaBiomeSource.WorldTerrain active, RegionMap region, int x, int z) {
      double elevation = region.heightAt(x, z);
      int y = (int)Math.floor(elevation);
      int waterLevel = region.waterAt(x, z);
      if (waterLevel > y) {
         return this.usesLakeBands() ? this.lakeBands.orElseThrow().byDepth(lakeDepth(region, x, z, waterLevel, elevation)) : this.lake;
      } else {
         double slope = region.slopeAt(x, z);
         double snowLine = active.climate().snowLine(x, z);
         double moisture = active.climate().moisture(x, z);
         int band = active.climate().elevationBand(y);
         if (this.regionalBiomes()) {
            return this.alpineRegion(active, x, y, z, slope, snowLine, moisture, band);
         } else if (y >= snowLine) {
            return this.summit;
         } else if (slope > 0.9 && band > 128) {
            return this.rock;
         } else if (this.alpineRevision()) {
            if (y > snowLine - (this.highlands() ? 63 : 32)) {
               return this.grove;
            } else if ((long)x * x + (long)z * z < 8100L) {
               return this.meadow;
            } else {
               double cover = active.climate().forestCover(x, z, y);
               if (cover > -0.1 && band > 83) {
                  return this.taiga;
               } else if (cover > 0.22) {
                  return this.forest;
               } else {
                  return band > 95 ? this.meadow : this.plains;
               }
            }
         } else if (y > snowLine - 43.0) {
            return this.grove;
         } else if (y > 122 || (long)x * x + (long)z * z < 36100L) {
            return this.meadow;
         } else if (!(moisture > 0.42) && (!(moisture > -0.06) || y <= 99)) {
            return moisture > 0.02 ? this.forest : this.plains;
         } else {
            return this.taiga;
         }
      }
   }

   private Holder<Biome> alpineRegion(AlpinaBiomeSource.WorldTerrain active, int x, int y, int z, double slope, double snow, double moisture, int band) {
      AlpinaRegions.Surface palette = this.regions.orElseThrow().surface();
      double blend = TerrainNoise.sample(active.seed() ^ 5474810158751707361L, x, z, 116.0);
      double localSnow = snow + 14.0 * blend;
      double covered = active.climate().forestCover(x, z, y);
      double steep = slope + 0.09 * blend;
      if (y > localSnow + 43.0) {
         return this.summit;
      } else if (y >= localSnow - 10.0) {
         return steep > 1.15 ? this.summit : palette.snowfield();
      } else if (this.windingKarst() && palette.variety().isPresent() && steep > 0.76 && band > 127 && moisture < -0.08) {
         return palette.variety().orElseThrow().scree();
      } else if (steep > 0.96 && band > 124) {
         return this.rock;
      } else if (y > localSnow - 51.0) {
         return this.grove;
      } else if ((long)x * x + (long)z * z < 8100L) {
         return this.meadow;
      } else {
         double warmth = 0.58 * moisture + 0.42 * blend;

         // Unified non-overlapping Macro-Biomes: Grand Birch Sanctuaries, Ancient Pine Reserves, Cherry Blossom Valleys!
         MacroResult macro = macroGroveAt(active, x, z);
         if (macro.kind == MacroKind.BIRCH) {
            if (macro.zone > 0 && band < 142 && steep < 0.78) {
               if (macro.zone == 2 && this.windingKarst() && palette.variety().isPresent()) {
                  return palette.variety().orElseThrow().matureBirch();
               }
               return palette.birch();
            }
            if (macro.zone == -1 && band < 146 && steep < 0.68) {
               return warmth > 0.0 ? palette.flowers() : (band > 95 ? this.meadow : this.plains);
            }
         } else if (macro.kind == MacroKind.PINE) {
            if (macro.zone > 0 && band < 162 && steep < 0.80) {
               return palette.oldGrowth();
            }
            if (macro.zone == -1 && band < 158 && steep < 0.68) {
               return band > 93 ? this.meadow : this.plains;
            }
         } else if (macro.kind == MacroKind.CHERRY && this.windingKarst() && palette.variety().isPresent()) {
            if (macro.zone > 0 && band > 78 && band < 138 && steep < 0.72 && (!naturalShores() || covered < 0.045)) {
               return palette.variety().orElseThrow().cherry();
            }
            if (macro.zone == -1 && band < 144 && steep < 0.66) {
               return palette.flowers();
            }
         }

         if (band > 116 && steep > 0.57 && y > localSnow - 154.0) {
            return palette.windswept();
         }

         // Sweeping organic open fields & pure treeless meadows (domain-warped, zero straight seams!)
         double field = openField(active.seed(), x, z);
         if (field > 0.13 && band < 144 && steep < 0.52) {
            if (field > 0.25) {
               return band > 95 ? this.meadow : this.plains;
            }
            return warmth > 0.06 && band < 136 ? palette.flowers() : (band > 94 ? this.meadow : this.plains);
         }

         // Normal alpine biomes (pure spruce taiga, oak/aspen/maple/spruce valley woods, expanded open meadows)
         if (covered > 0.24 + 0.08 * blend && band > 94) {
            return this.taiga;
         } else if (band < 120 && covered >= 0.14) {
            return this.forest;
         } else if (band < 142 && covered > -0.34 && warmth > 0.04 && steep < 0.52) {
            return palette.flowers();
         } else {
            return band > 94 ? this.meadow : this.plains;
         }
      }
   }

   // Domain-warped, 37-degree rotated 2-octave organic open-field / treeless meadow field (zero square seams!)
   static double openField(long seed, int x, int z) {
      double wx = x + 210.0 * TerrainNoise.sample(seed ^ 0x3D8A6B1FL, x, z, 390.0)
                    + 65.0 * TerrainNoise.sample(seed ^ 0xA47E19C3L, x, z, 130.0);
      double wz = z + 210.0 * TerrainNoise.sample(seed ^ 0x8C51F42DL, x, z, 390.0)
                    + 65.0 * TerrainNoise.sample(seed ^ 0x1E92D7B5L, x, z, 130.0);
      double rx = wx * 0.79863551 - wz * 0.60181502;
      double rz = wx * 0.60181502 + wz * 0.79863551;
      return 0.68 * TerrainNoise.sample(seed ^ 0x62C94E71L, rx, rz, 740.0)
           + 0.32 * TerrainNoise.sample(seed ^ 0xD3B17F29L, rx, rz, 280.0);
   }

   // Domain-warped, 37-degree rotated 2-octave organic autumn field (zero square/axis-aligned lines!)
   static double autumnField(long seed, int x, int z) {
      double wx = x + 230.0 * TerrainNoise.sample(seed ^ 0x4B21D9E7L, x, z, 430.0)
                    + 70.0 * TerrainNoise.sample(seed ^ 0x91C84A35L, x, z, 140.0);
      double wz = z + 230.0 * TerrainNoise.sample(seed ^ 0x6F7E2B19L, x, z, 430.0)
                    + 70.0 * TerrainNoise.sample(seed ^ 0x2D53A0F1L, x, z, 140.0);
      double rx = wx * 0.79863551 - wz * 0.60181502;
      double rz = wx * 0.60181502 + wz * 0.79863551;
      return 0.68 * TerrainNoise.sample(seed ^ 0x1749A2D5L, rx, rz, 820.0)
           + 0.32 * TerrainNoise.sample(seed ^ 0x58E3C19BL, rx, rz, 310.0);
   }

   MacroResult macroGroveAt(WorldTerrain active, int x, int z) {
      int cellX = Math.floorDiv(x, MACRO_GROVE_CELL);
      int cellZ = Math.floorDiv(z, MACRO_GROVE_CELL);
      MacroSite site = resolveMacroSite(active, cellX, cellZ);
      if (site.kind == MacroKind.NONE) {
         return new MacroResult(MacroKind.NONE, 0);
      }
      int dx = x - site.centerX;
      int dz = z - site.centerZ;
      if ((long)dx * dx + (long)dz * dz > 450L * 450L) {
         return new MacroResult(MacroKind.NONE, 0);
      }
      // Domain-warped rotated organic distance so every macro-biome flows naturally without circles or straight lines
      double warpX = dx + 68.0 * TerrainNoise.sample(active.seed() ^ 0x3A91C27DL, x, z, 195.0)
                        + 22.0 * TerrainNoise.sample(active.seed() ^ 0x71E04B15L, x, z, 62.0);
      double warpZ = dz + 68.0 * TerrainNoise.sample(active.seed() ^ 0x5C2B8F41L, x, z, 195.0)
                        + 22.0 * TerrainNoise.sample(active.seed() ^ 0x19E7A633L, x, z, 62.0);
      double cos = Math.cos(site.angle);
      double sin = Math.sin(site.angle);
      double lengthwise = warpX * cos + warpZ * sin;
      double transverse = (-warpX * sin + warpZ * cos) / 0.74;
      double effDist = Math.sqrt(lengthwise * lengthwise + transverse * transverse);

      if (site.kind == MacroKind.BIRCH && effDist <= site.radius * 0.58) {
         return new MacroResult(MacroKind.BIRCH, 2);
      }
      if (effDist <= site.radius) {
         return new MacroResult(site.kind, 1);
      }
      double halo = site.kind == MacroKind.PINE ? 82.0 : 76.0;
      if (effDist <= site.radius + halo) {
         return new MacroResult(site.kind, -1);
      }
      return new MacroResult(MacroKind.NONE, 0);
   }

   private MacroSite resolveMacroSite(WorldTerrain active, int cellX, int cellZ) {
      int slot = (cellX & 31) | ((cellZ & 15) << 5);
      MacroSite cached = this.macroSites.get(slot);
      if (cached != null && cached.cellX == cellX && cached.cellZ == cellZ) {
         return cached;
      }
      long h = TerrainNoise.hash(active.seed() ^ 0x7A4F2C91E3B5L, cellX, cellZ);
      double roll = TerrainNoise.unit(h);
      MacroKind kind;
      if (roll < 0.30) {
         MacroSite none = new MacroSite(cellX, cellZ, MacroKind.NONE, 0, 0, 0.0, 0.0);
         this.macroSites.set(slot, none);
         return none;
      } else if (roll < 0.56) {
         kind = MacroKind.BIRCH;
      } else if (roll < 0.74) {
         kind = MacroKind.PINE;
      } else {
         kind = MacroKind.CHERRY;
      }

      int margin = 450;
      int span = MACRO_GROVE_CELL - 2 * margin;
      int originX = cellX * MACRO_GROVE_CELL;
      int originZ = cellZ * MACRO_GROVE_CELL;

      // Scan up to 12 interior candidates and pick the ecologically best valley/plateau in this macro-cell
      int bestX = 0, bestZ = 0;
      double bestScore = Double.MAX_VALUE;
      long bestHash = 0L;
      boolean found = false;

      for (int attempt = 0; attempt < 12; attempt++) {
         long ah = attempt == 0 ? h : TerrainNoise.hash(h, attempt + 19L, attempt * 37L);
         int cx = originX + margin + (int)Long.remainderUnsigned(ah, span);
         int cz = originZ + margin + (int)Long.remainderUnsigned(ah >>> 16, span);
         if ((long)cx * cx + (long)cz * cz < 580L * 580L) {
            continue;
         }
         RegionMap map = active.terrain().regionAt(cx, cz);
         int y = SurfaceGenerator.rockTop(map, cx, cz);
         int band = active.climate().elevationBand(y);
         double slope = map.slopeAt(cx, cz);
         double snow = active.climate().snowLine(cx, cz);
         if (map.waterAt(cx, cz) >= y - 1 || slope >= 0.62) {
            continue;
         }
         if (kind == MacroKind.BIRCH) {
            if (band <= 134 && y < snow - 52.0) {
               double score = band + slope * 30.0;
               if (!found || score < bestScore) {
                  found = true; bestScore = score; bestX = cx; bestZ = cz; bestHash = ah;
               }
            }
         } else if (kind == MacroKind.PINE) {
            if (band >= 86 && band <= 148 && y < snow - 42.0) {
               double score = Math.abs(band - 116.0) + slope * 25.0;
               if (!found || score < bestScore) {
                  found = true; bestScore = score; bestX = cx; bestZ = cz; bestHash = ah;
               }
            }
         } else if (kind == MacroKind.CHERRY) {
            double cover = active.climate().forestCover(cx, cz, y);
            if (band >= 80 && band <= 132 && y < snow - 56.0 && (!naturalShores() || cover < 0.03)) {
               double score = cover * 120.0 + slope * 30.0;
               if (!found || score < bestScore) {
                  found = true; bestScore = score; bestX = cx; bestZ = cz; bestHash = ah;
               }
            }
         }
      }

      if (found) {
         double radius = switch (kind) {
            case BIRCH -> 215.0 + Long.remainderUnsigned(bestHash >>> 32, 70L);
            case PINE -> 220.0 + Long.remainderUnsigned(bestHash >>> 32, 72L);
            case CHERRY -> 220.0 + Long.remainderUnsigned(bestHash >>> 32, 70L);
            case NONE -> 0.0;
         };
         double angle = ((bestHash >>> 44) & 15L) * (Math.PI / 8.0);
         MacroSite site = new MacroSite(cellX, cellZ, kind, bestX, bestZ, radius, angle);
         this.macroSites.set(slot, site);
         return site;
      }

      MacroSite none = new MacroSite(cellX, cellZ, MacroKind.NONE, 0, 0, 0.0, 0.0);
      this.macroSites.set(slot, none);
      return none;
   }

   private boolean usesLakeBands() {
      return this.config.generation() >= 5 && this.lakeBands.isPresent();
   }

   boolean protectedLakeBanks() {
      return this.config.generation() >= WorldgenConfig.MEGA_LAKES;
   }

   boolean naturalShores() {
      return this.config.generation() >= WorldgenConfig.NATURAL_SHORES;
   }

   private static double lakeDepth(RegionMap region, int x, int z, int waterLevel, double elevation) {
      double depth = waterLevel - elevation;
      if (depth < 5.0) {
         return depth;
      } else {
         double rise = Math.max(Math.max(region.heightAt(x - 6, z), region.heightAt(x + 6, z)), Math.max(region.heightAt(x, z - 6), region.heightAt(x, z + 6)));
         return Math.min(depth, 4.0 + Math.max(0.0, waterLevel - rise));
      }
   }

   private record LakeBands(Holder<Biome> shelf, Holder<Biome> shallows, Holder<Biome> open, Holder<Biome> deep, Holder<Biome> basin) {
      static final Codec<AlpinaBiomeSource.LakeBands> CODEC = RecordCodecBuilder.create(
         instance -> instance.group(
               Biome.CODEC.fieldOf("shelf").forGetter(AlpinaBiomeSource.LakeBands::shelf),
               Biome.CODEC.fieldOf("shallows").forGetter(AlpinaBiomeSource.LakeBands::shallows),
               Biome.CODEC.fieldOf("open").forGetter(AlpinaBiomeSource.LakeBands::open),
               Biome.CODEC.fieldOf("deep").forGetter(AlpinaBiomeSource.LakeBands::deep),
               Biome.CODEC.fieldOf("basin").forGetter(AlpinaBiomeSource.LakeBands::basin)
            )
            .apply(instance, AlpinaBiomeSource.LakeBands::new)
      );

      Stream<Holder<Biome>> biomes() {
         return Stream.of(this.shelf, this.shallows, this.open, this.deep, this.basin);
      }

      Holder<Biome> byDepth(double depth) {
         if (depth < 5.0) {
            return this.shelf;
         } else if (depth < 13.0) {
            return this.shallows;
         } else if (depth < 25.0) {
            return this.open;
         } else {
            return depth < 44.0 ? this.deep : this.basin;
         }
      }
   }

   private final class SurfaceSearch extends BiomeSource {
      private SurfaceSearch() {
      }

      protected MapCodec<? extends BiomeSource> codec() {
         return AlpinaBiomeSource.CODEC;
      }

      protected Stream<Holder<Biome>> collectPossibleBiomes() {
         return AlpinaBiomeSource.this.surfaceBiomes();
      }

      public BiomeResolver createResolver(Sampler sampler) {
         AlpinaBiomeSource.WorldTerrain active = AlpinaBiomeSource.this.world();
         return (qx, qy, qz) -> AlpinaBiomeSource.this.resolve(active, QuartPos.toBlock(qx) + 2, QuartPos.toBlock(qz) + 2);
      }
   }

   record WorldTerrain(long seed, TerrainGenerator terrain, ClimateEngine climate, KarstCaves caves, KarstFormations formations) {
   }
}
