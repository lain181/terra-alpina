package dev.terraalpina.minecraft;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.terraalpina.terrain.RegionMap;
import dev.terraalpina.terrain.TerrainGenerator;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReferenceArray;
import java.util.function.Function;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.HolderSet;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.data.worldgen.Carvers;
import net.minecraft.data.worldgen.placement.MiscOverworldPlacements;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.util.Util;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeGenerationSettings;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.BiomeGenerationSettings.PlainBuilder;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.CarvingMask;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.CarvingMask.Filter;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.WorldGenerationContext;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.Heightmap.Types;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.carver.WorldCarver;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

public final class AlpinaChunkGenerator extends ChunkGenerator {
   public static final MapCodec<AlpinaChunkGenerator> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
      AlpinaBiomeSource.CODEC.codec().fieldOf("biome_source").forGetter((AlpinaChunkGenerator g) -> g.biomes),
      CaveMode.CODEC.optionalFieldOf("cave_mode", CaveMode.ALPINA).forGetter((AlpinaChunkGenerator g) -> g.caveMode)
   ).apply(instance, AlpinaChunkGenerator::new));
   private static final int MIN_Y = -64;
   private static final int DEPTH = 384;
   private static final int SEA_LEVEL = 63;
   private static final BlockState LAVA = Blocks.LAVA.defaultBlockState();
   private final AlpinaBiomeSource biomes;
   private final CaveMode caveMode;
   private final AtomicReferenceArray<AlpinaChunkGenerator.CarverSource> carverSources = new AtomicReferenceArray<>(8192);

   private AlpinaChunkGenerator(AlpinaBiomeSource var1, CaveMode caveMode) {
      super(var1, safeFeatures(var1.highlands(), var1.windingKarst(), var1.caveFormations()));
      this.biomes = var1;
      this.caveMode = caveMode;
   }

   private static Function<Holder<Biome>, BiomeGenerationSettings> safeFeatures(boolean var0, boolean var1, boolean var2) {
      ConcurrentHashMap<Holder<Biome>, BiomeGenerationSettings> var3 = new ConcurrentHashMap<>();
      return var4 -> var3.computeIfAbsent(
         var4,
         var3xx -> {
            BiomeGenerationSettings var4x = var3xx.value().getGenerationSettings();
            PlainBuilder var5 = new PlainBuilder();
            var4x.getCarvers().forEach(var5::addCarver);

            for (int var6 = 0; var6 < var4x.features().size(); var6++) {
               for (Holder var8 : var4x.features().get(var6)) {
                  if (!var8.is(MiscOverworldPlacements.LAKE_LAVA_SURFACE)
                     && !var8.is(MiscOverworldPlacements.LAKE_LAVA_UNDERGROUND)
                     && (
                        !var0 && !var2
                           || !(Boolean)var8.unwrapKey()
                              .map(
                                 var3xxx -> {
                                    Identifier var4xx = ((ResourceKey)var3xxx).identifier();
                                    if (!var4xx.getNamespace().equals("minecraft")) {
                                       return false;
                                    } else {
                                       String var5x = var4xx.getPath();
                                       if ((var2 && var5x.equals("glow_lichen")) || var5x.equals("freeze_top_layer")) {
                                          return true;
                                       } else if (!var0) {
                                          return false;
                                       } else {
                                          return !var5x.equals("ore_granite_upper")
                                                && !var5x.equals("ore_diorite_upper")
                                                && !var5x.equals("ore_andesite_upper")
                                             ? var5x.startsWith("trees_") && (!var5x.equals("trees_cherry") || var1)
                                             : true;
                                       }
                                    }
                                 }
                              )
                              .orElse(false)
                     )) {
                     var5.addFeature(var6, var8);
                  }
               }
            }

            return var5.build();
         }
      );
   }

   protected MapCodec<? extends ChunkGenerator> codec() {
      return CODEC;
   }

   public ChunkGeneratorStructureState createState(HolderLookup<StructureSet> var1, RandomState var2, long var3) {
      this.biomes.bind(var3);
      HolderLookup var5 = this.biomes.windingKarst()
         ? AlpinaStructureSets.useVanillaTrials(var1)
         : (this.biomes.regionalBiomes() ? AlpinaStructureSets.replaceTrials(var1) : var1);
      return super.createState(var5, var2, var3);
   }

   public void createStructures(
      RegistryAccess var1, ChunkGeneratorStructureState var2, StructureManager var3, ChunkAccess var4, StructureTemplateManager var5, ResourceKey<Level> var6
   ) {
      super.createStructures(var1, var2, var3, var4, var5, var6);
      TerrainGenerator var7 = this.biomes.world().terrain();
      Map<Structure, StructureStart> var8 = (Map)var4.getAllStarts();
      HashMap<Structure, StructureStart> var9 = null;

      for (Entry<Structure, StructureStart> var11 : var8.entrySet()) {
         if (StructureSites.reject(var11.getValue(), var7)) {
            if (var9 == null) {
               var9 = new HashMap(var8);
            }

            var9.remove(var11.getKey());
         }
      }

      if (var9 != null) {
         var4.setAllStarts(var9);
      }
   }

   public void createReferences(WorldGenLevel var1, StructureManager var2, ChunkAccess var3) {
      super.createReferences(var1, var2, var3);
      if (this.caveMode == CaveMode.ALPINA && this.biomes.caveFormations()) {
         TrialCover.addShellReferences(var1, var2, var3);
      }
   }

   public CompletableFuture<ChunkAccess> buildTerrain(
      ChunkAccess var1, Blender var2, RandomState var3, StructureManager var4, BiomeManager var5, WorldGenRegion var6, Set<Holder<Biome>> var7
   ) {
      return CompletableFuture.supplyAsync(() -> {
         this.buildChunk(var1, var4, var2);
         return var1;
      }, Util.backgroundExecutor().forName("terraAlpinaTerrain"));
   }

   private void buildChunk(ChunkAccess var1, StructureManager var2, Blender var3) {
      AlpinaBiomeSource.WorldTerrain var4 = this.biomes.world();
      ChunkPos var5 = var1.getPos();
      int var6 = var5.getMinBlockX();
      int var7 = var5.getMinBlockZ();
      RegionMap var8 = var4.terrain().regionAt(var6, var7);
      int[] var9 = new int[256];
      int[] var10 = new int[256];
      int[] var11 = new int[256];
      int[] var12 = var4.climate().layered() ? new int[256] : null;
      BlockState[] var13 = new BlockState[256];
      double[] scottishW = new double[256];
      double[] volcanicW = new double[256];
      int var14 = Math.max(-64, var1.getMinY());
      int var15 = Math.min(-64 + this.getGenDepth() - 1, var1.getMaxY());

      for (int var16 = 0; var16 < 16; var16++) {
         for (int var17 = 0; var17 < 16; var17++) {
            int cx = var6 + var17;
            int cz = var7 + var16;
            int idx = var16 * 16 + var17;
            var9[idx] = SurfaceGenerator.rockTop(var8, cx, cz);
            scottishW[idx] = var8.scottishWeightAt(cx, cz);
            volcanicW[idx] = var8.volcanicWeightAt(cx, cz);
         }
      }

      if (!var1.getAllReferences().isEmpty()) {
         StructureSites.grade(var5, var2, var9);
      }

      int var20 = var14;

      for (int var21 = 0; var21 < 256; var21++) {
         int var18 = var6 + (var21 & 15);
         int var19 = var7 + (var21 >> 4);
         double sw = scottishW[var21];
         double vw = volcanicW[var21];
         var9[var21] = Math.min(var9[var21], var15);
         var10[var21] = var8.waterAt(var18, var19);
         var11[var21] = SurfaceGenerator.bedrockDepth(var4.seed(), var18, var19);
         if (sw > 0.001 || vw > 0.001) {
            var13[var21] = ScottishSurface.skin(var8, var4.climate(), var4.seed(), var18, var19, var9[var21], var10[var21], sw, vw);
         } else {
            var13[var21] = SurfaceGenerator.skin(var8, var4.climate(), var4.seed(), var18, var19, var9[var21], var10[var21]);
         }
         if (var12 != null) {
            var12[var21] = SurfaceGenerator.strataAt(var8, var4.climate(), var4.seed(), var18, var19, var9[var21], var13[var21]);
         }

         var20 = Math.max(var20, Math.max(var9[var21], var10[var21]));
      }

      fillSections(var1, var14, Math.min(var20, var15), var9, var10, var13, var11, var12, scottishW, volcanicW, var4.seed(), var6, var7, var8, var4.terrain(), var4.climate());
      updateHeightmaps(var1, var9, var10, var13, var14, var15);
      if (this.caveMode != CaveMode.OFF && !SharedConstants.DEBUG_DISABLE_CARVERS) {
         TrialCover var22 = this.caveMode == CaveMode.ALPINA && this.biomes.windingKarst() ? TrialCover.plan(var1, var2, var4.seed(), var9, this.biomes.caveFormations()) : TrialCover.EMPTY;
         int[] var23 = this.biomes.protectedLakeBanks() ? bankCeilings(var8, var6, var7, var9, var10) : null;
         this.carve(var1, var4, var9, var3, var22, var23);
         if (this.caveMode == CaveMode.ALPINA && var4.caves() != null) {
            CaveCarver.carve(
               var1,
               var4.caves(),
               var4.seed(),
               var9,
               var10,
               var3,
               var2,
               this.biomes.regionalBiomes(),
               this.biomes.windingKarst(),
               var22,
               var4.formations(),
               var23,
               this.biomes.naturalShores()
            );
         }
      }
   }

   static int[] bankCeilings(RegionMap var0, int var1, int var2, int[] var3, int[] var4) {
      int[] var5 = new int[256];

      for (int var6 = 0; var6 < var5.length; var6++) {
         if (var4[var6] > 0 && var4[var6] >= var3[var6] - 3) {
            var5[var6] = var3[var6] - 30;
         } else {
            int var7 = var1 + (var6 & 15);
            int var8 = var2 + (var6 >> 4);
            double var9 = var3[var6] >= 100 ? var0.slopeAt(var7, var8) : 0.0;
            int var11 = var3[var6] >= 145 && var9 > 0.82 ? var3[var6] - 9 : var3[var6];
            if (var9 > 0.64) {
               int var12 = var0.shoreLevelAt(var7, var8);
               if (var12 > 0 && var3[var6] >= var12 - 3) {
                  var11 = Math.min(var11, var12 - 14);
               }
            }

            var5[var6] = var11;
         }
      }

      return var5;
   }

   private static void fillSections(
      ChunkAccess var0,
      int var1,
      int var2,
      int[] var3,
      int[] var4,
      BlockState[] var5,
      int[] var6,
      int[] var7,
      double[] scottishW,
      double[] volcanicW,
      long seed,
      int minBlockX,
      int minBlockZ, RegionMap region, TerrainGenerator terrain, dev.terraalpina.terrain.ClimateEngine climate
   ) {
      int var8 = var0.getSectionIndex(var1);

      for (int var9 = var8; var9 <= var0.getSectionIndex(var2); var9++) {
         LevelChunkSection var10 = var0.getSection(var9);
         int var11 = var0.getSectionYFromSectionIndex(var9) * 16;
         var10.acquire();

         try {
            for (int var12 = 0; var12 < 256; var12++) {
               int var13 = var12 & 15;
               int var14 = var12 >> 4;
               int var15 = Math.min(var11 + 15, Math.max(var3[var12], var4[var12]));
               int var16 = var7 == null ? Integer.MIN_VALUE : var7[var12];
               double sw = scottishW[var12];
               double vw = volcanicW[var12];
               int wx = minBlockX + var13;
               int wz = minBlockZ + var14;
               boolean fractured=region.atlanticRelief()&&region.atlanticReliefWeight(wx,wz)>.24;

               for (int var17 = Math.max(var11, var1); var17 <= var15; var17++) {
                  BlockState var18;
                  if (var17 > var3[var12]) {
                     var18 = SurfaceGenerator.WATER;
                  } else if (sw > 0.001 || vw > 0.001) {
                     var18 = ScottishSurface.ground(var5[var12], var3[var12] - var17, var17, var3[var12], seed, wx, wz, var6[var12], var1, var16, sw, vw,region.atlanticHighlands(),fractured);
                  } else {
                     var18 = SurfaceGenerator.ground(var5[var12], var3[var12] - var17, var17, var6[var12], var1, var16);
                  }
                  if (var17 == var3[var12]) {
                     var18 = ColumnMicrodetails.top(terrain, region, climate, seed, wx, wz, var17, var4[var12], sw, vw, var18);
                  }
                  var10.setBlockState(var13, var17 & 15, var14, var18, false);
               }
            }
         } finally {
            var10.release();
         }
      }
   }

   private static void updateHeightmaps(ChunkAccess var0, int[] var1, int[] var2, BlockState[] var3, int var4, int var5) {
      Heightmap var6 = var0.getOrCreateHeightmapUnprimed(Types.OCEAN_FLOOR_WG);
      Heightmap var7 = var0.getOrCreateHeightmapUnprimed(Types.WORLD_SURFACE_WG);

      for (int var8 = 0; var8 < 256; var8++) {
         if (var1[var8] >= var4) {
            int var9 = var8 & 15;
            int var10 = var8 >> 4;
            var6.update(var9, var1[var8], var10, var3[var8]);
            if (var2[var8] > var1[var8]) {
               var7.update(var9, Math.min(var2[var8], var5), var10, SurfaceGenerator.WATER);
            } else {
               var7.update(var9, var1[var8], var10, var3[var8]);
            }
         }
      }
   }

   private AlpinaChunkGenerator.CarverSource carverSource(AlpinaBiomeSource.WorldTerrain var1, int var2, int var3) {
      int var4 = var2 & 127 | (var3 & 63) << 7;
      AlpinaChunkGenerator.CarverSource var5 = this.carverSources.get(var4);
      if (var5 != null && var5.x == var2 && var5.z == var3) {
         return var5;
      } else {
         var5 = new AlpinaChunkGenerator.CarverSource(
            var2, var3, this.biomes.resolve(var1, var2 * 16 + 2, var3 * 16 + 2), this.caveMode != CaveMode.ALPINA || var1.caves() == null || var1.caves().allowsSmallCarvers(var2, var3)
         );
         this.carverSources.set(var4, var5);
         return var5;
      }
   }

   private void carve(ChunkAccess var1, AlpinaBiomeSource.WorldTerrain var2, int[] var3, Blender var4, TrialCover var5, int[] var6) {
      ChunkPos var7 = var1.getPos();
      WorldGenerationContext var8 = new WorldGenerationContext(this, var1.getHeightAccessorForGeneration());
      CarvingMask var9 = new CarvingMask(var8.getMinGenY() + 5, var8.getMinGenY() + var8.getGenDepth() - 1);
      WorldgenRandom var10 = new WorldgenRandom(new LegacyRandomSource(0L));
      int var11 = var7.x() - 8;

      for (int var12 = var7.z() - 8; var12 <= var7.z() + 8; var12++) {
         for (int var13 = var11; var13 <= var7.x() + 8; var13++) {
            AlpinaChunkGenerator.CarverSource var14 = this.carverSource(var2, var13, var12);
            int var15 = 0;

            for (Holder var17 : ((Biome)var14.biome.value()).getGenerationSettings().getCarvers()) {
               int carverOrdinal = var15++;
               long var18 = var2.seed() + carverOrdinal;
               if (this.caveMode != CaveMode.ALPINA) {
                  // Only the vanilla cave and canyon carvers, never third-party/Alpina carvers.
                  int id = var17.is(Carvers.CAVE) ? 0 : var17.is(Carvers.CAVE_EXTRA_UNDERGROUND) ? 1 : var17.is(Carvers.CANYON) ? 2 : -1;
                  if (id < 0 || !this.caveMode.keepOrigin(var2.seed(), var13, var12, id)) continue;
               }
               if (var14.allowsSmall || !var17.is(Carvers.CAVE) && !var17.is(Carvers.CAVE_EXTRA_UNDERGROUND)) {
                  WorldCarver var20 = (WorldCarver)var17.value();
                  var10.setLargeFeatureSeed(var18, var13, var12);
                  if (var20.isStartChunk(var10)) {
                     var20.carve(var8, var10, var7, new ChunkPos(var13, var12), var9);
                  }
               }
            }
         }
      }

      if (!var9.isEmpty()) {
         Filter var21 = var4.getCarvingFilter();
         MutableBlockPos var22 = new MutableBlockPos();
         var9.visit((var7x, var8x, var9x, var10x) -> {
            int var11x = var8x * 16 + var7x;
            int var12x = var6 == null ? var3[var11x] - 12 : Math.min(var3[var11x] - 12, var6[var11x]);
            int var13x = Math.min(var10x, var12x);

            for (int var14x = var9x; var14x <= var13x; var14x++) {
               if (!var5.covers(var7x, var14x, var8x) && (var21 == null || var21.test(var7x, var14x, var8x))) {
                  var22.set(var7.getBlockX(var7x), var14x, var7.getBlockZ(var8x));
                  if (var14x <= -54) {
                     var1.setBlockState(var22, LAVA);
                     var1.markPosForPostProcessing(var22);
                  } else {
                     var1.setBlockState(var22, SurfaceGenerator.AIR);
                  }
               }
            }
         });
      }
   }

   public int getBaseHeight(int var1, int var2, Types var3, LevelHeightAccessor var4, RandomState var5) {
      RegionMap var6 = this.biomes.world().terrain().regionAt(var1, var2);
      int var7 = SurfaceGenerator.rockTop(var6, var1, var2);
      if (var3.isOpaque().test(SurfaceGenerator.WATER)) {
         var7 = Math.max(var7, var6.waterAt(var1, var2));
      }

      return Math.clamp((long)(var7 + 1), var4.getMinY(), var4.getMaxY() + 1);
   }

   public NoiseColumn getBaseColumn(int var1, int var2, LevelHeightAccessor var3, RandomState var4) {
      AlpinaBiomeSource.WorldTerrain var5 = this.biomes.world();
      RegionMap var6 = var5.terrain().regionAt(var1, var2);
      int var7 = SurfaceGenerator.rockTop(var6, var1, var2);
      int var8 = var6.waterAt(var1, var2);
      int var9 = Math.max(-64, var3.getMinY());
      int var10 = Math.min(-64 + this.getGenDepth() - 1, var3.getMaxY());
      BlockState[] var11 = new BlockState[Math.max(0, var10 - var9 + 1)];
      Arrays.fill(var11, SurfaceGenerator.AIR);
      int var12 = SurfaceGenerator.bedrockDepth(var5.seed(), var1, var2);
      double sw = var6.scottishWeightAt(var1, var2);
      double vw = var6.volcanicWeightAt(var1, var2);
      BlockState var13 = (sw > 0.001 || vw > 0.001)
         ? ScottishSurface.skin(var6, var5.climate(), var5.seed(), var1, var2, var7, var8, sw, vw)
         : SurfaceGenerator.skin(var6, var5.climate(), var5.seed(), var1, var2, var7, var8);
      int var14 = SurfaceGenerator.strataAt(var6, var5.climate(), var5.seed(), var1, var2, var7, var13);

      boolean fractured=var6.atlanticRelief()&&var6.atlanticReliefWeight(var1,var2)>.24;
      for (int var15 = var9; var15 <= Math.min(var10, Math.max(var7, var8)); var15++) {
         if (var15 > var7) {
            var11[var15 - var9] = SurfaceGenerator.WATER;
         } else if (sw > 0.001 || vw > 0.001) {
            var11[var15 - var9] = ScottishSurface.ground(var13, var7 - var15, var15, var7, var5.seed(), var1, var2, var12, var9, var14, sw, vw,var6.atlanticHighlands(),fractured);
         } else {
            var11[var15 - var9] = SurfaceGenerator.ground(var13, var7 - var15, var15, var12, var9, var14);
         }
      }

      if (var7 >= var9 && var7 <= var10) {
         int top = var7 - var9;
         var11[top] = ColumnMicrodetails.top(var5.terrain(), var6, var5.climate(), var5.seed(), var1, var2, var7, var8, sw, vw, var11[top]);
      }
      return new NoiseColumn(var9, var11);
   }

   public void applyBiomeDecoration(WorldGenLevel var1, ChunkAccess var2, StructureManager var3) {
      super.applyBiomeDecoration(var1, var2, var3);
      if (this.biomes.alpineRevision() && !SharedConstants.debugVoidTerrain(var2.getPos())) {
         AlpinaVegetation.decorate(var1, var2.getPos(), var3, this, this.biomes.world());
         MarineFlora.decorate(var1,var2,this.biomes.world());
         var terrain=this.biomes.world().terrain();
         if(terrain.headwatersEnabled()) {
            var pos=var2.getPos();
            var region=terrain.regionAt(pos.getMinBlockX(),pos.getMinBlockZ());
            for(int z=pos.getMinBlockZ();z<pos.getMinBlockZ()+16;z++)for(int x=pos.getMinBlockX();x<pos.getMinBlockX()+16;x++){
               if(!region.headwaterLipAt(x,z))continue;
               BlockPos lip=new BlockPos(x,region.waterAt(x,z),z);
               if(var1.getFluidState(lip).is(Fluids.WATER))var1.scheduleTick(lip,Fluids.WATER,1);
            }
         }
      }
   }

   public void spawnOriginalMobs(WorldGenRegion var1) {
      ChunkPos var2 = var1.getCenter();
      WorldgenRandom var3 = new WorldgenRandom(new LegacyRandomSource(0L));
      var3.setDecorationSeed(var1.getSeed(), var2.getMinBlockX(), var2.getMinBlockZ());
      NaturalSpawner.spawnMobsForChunkGeneration(var1, var2.getWorldPosition().atY(var1.getMaxY()), var2, var3);
   }

   public int getMinY() {
      return -64;
   }

   public int getGenDepth() {
      return this.biomes.highlands() ? 768 : 384;
   }

   public int getSeaLevel() {
      return 63;
   }

   public int getSpawnHeight(LevelHeightAccessor var1) {
      return var1.getMinY() - 1;
   }

   public void addDebugScreenInfo(List<String> var1, RandomState var2, BlockPos var3, SamplerContext var4) {
      RegionMap var5 = this.biomes.world().terrain().regionAt(var3.getX(), var3.getZ());
      int var6 = SurfaceGenerator.rockTop(var5, var3.getX(), var3.getZ());
      double sw = var5.scottishWeightAt(var3.getX(), var3.getZ());
      double bw = var5.borealPlainWeightAt(var3.getX(), var3.getZ());
      double vw = var5.volcanicWeightAt(var3.getX(), var3.getZ());
      String extra = (sw > 0.01 ? String.format("  Scottish=%.0f%%", sw * 100.0) : "")
         + (bw > 0.01 ? String.format("  BorealPlain=%.0f%%", bw * 100.0) : "")
         + (vw > 0.01 ? String.format("  Volcanic=%.0f%%", vw * 100.0) : "");
      var1.add("Terra Alpina " + this.biomes.quality() + extra + "  Ground Y=" + var6 + "  Lake Y=" + var5.waterAt(var3.getX(), var3.getZ()));
   }

   private record CarverSource(int x, int z, Holder<Biome> biome, boolean allowsSmall) {
   }
}
