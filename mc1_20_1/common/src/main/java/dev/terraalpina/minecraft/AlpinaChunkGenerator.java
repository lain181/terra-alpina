package dev.terraalpina.minecraft;

import dev.terraalpina.terrain.MathCompat;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.terraalpina.minecraft.AlpinaBiomeSource.WorldTerrain;
import dev.terraalpina.terrain.RegionMap;
import dev.terraalpina.terrain.WorldgenConfig;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicReferenceArray;
import java.util.function.Function;
import net.minecraft.SharedConstants;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.Carvers;
import net.minecraft.data.worldgen.placement.MiscOverworldPlacements;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeGenerationSettings;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.FixedBiomeSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.CarvingMask;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.levelgen.Aquifer;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.carver.CarvingContext;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

public final class AlpinaChunkGenerator extends ChunkGenerator {
    public static final Codec<AlpinaChunkGenerator> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            AlpinaBiomeSource.CODEC.fieldOf("biome_source").forGetter(generator -> generator.biomes)
    ).apply(instance, AlpinaChunkGenerator::new));
    private static final int MIN_Y = -64;
    private static final int DEPTH = 384;
    private static final int SEA_LEVEL = 63;
    private static final BlockState LAVA = Blocks.LAVA.defaultBlockState();
    private final AlpinaBiomeSource biomes;
    // Adjacent chunks share most of their 17-by-17 neighbourhood of carver origins.
    private final AtomicReferenceArray<CarverSource> carverSources = new AtomicReferenceArray<>(8192);
    private volatile NoiseBasedChunkGenerator carverHost;
    private record CarverSource(int x, int z, Holder<Biome> biome, boolean allowsSmall) {}

    private AlpinaChunkGenerator(AlpinaBiomeSource biomes) {
        super(biomes, safeFeatures(biomes.highlands(), biomes.windingKarst(), biomes.caveFormations()));
        this.biomes = biomes;
    }

    private static Function<Holder<Biome>, BiomeGenerationSettings> safeFeatures(boolean highlands,
            boolean customCherryTrees, boolean curatedCaves) {
        var cache = new ConcurrentHashMap<Holder<Biome>, BiomeGenerationSettings>();
        return biome -> cache.computeIfAbsent(biome, key -> {
            var original = key.value().getGenerationSettings();
            var builder = new BiomeGenerationSettings.PlainBuilder();
            for (GenerationStep.Carving step : GenerationStep.Carving.values()) {
                for (var carver : original.getCarvers(step)) {
                    builder.addCarver(step, carver);
                }
            }
            for (int index = 0; index < original.features().size(); index++) {
                for (var feature : original.features().get(index)) {
                    if (!feature.is(MiscOverworldPlacements.LAKE_LAVA_SURFACE)
                            && !feature.is(MiscOverworldPlacements.LAKE_LAVA_UNDERGROUND)
                            && !((highlands || curatedCaves) && feature.unwrapKey().map(featureKey -> {
                                var id = featureKey.location();
                                if (!id.getNamespace().equals("minecraft")) {
                                    return false;
                                }
                                String path = id.getPath();
                                if (curatedCaves && path.equals("glow_lichen")) {
                                    return true;
                                }
                                if (!highlands) {
                                    return false;
                                }
                                if (path.equals("ore_granite_upper") || path.equals("ore_diorite_upper")
                                        || path.equals("ore_andesite_upper")) {
                                    return true;
                                }
                                return path.startsWith("trees_")
                                        && (!path.equals("trees_cherry") || customCherryTrees);
                            }).orElse(false))) {
                        builder.addFeature(index, feature);
                    }
                }
            }
            return builder.build();
        });
    }

    @Override
    protected Codec<? extends ChunkGenerator> codec() {
        return CODEC;
    }

    @Override
    public ChunkGeneratorStructureState createState(HolderLookup<StructureSet> structureSets,
            RandomState randomState, long legacyWorldSeed) {
        biomes.bind(legacyWorldSeed);
        var selected = biomes.windingKarst() ? AlpinaStructureSets.useVanillaTrials(structureSets)
                : biomes.regionalBiomes() ? AlpinaStructureSets.replaceTrials(structureSets) : structureSets;
        return super.createState(selected, randomState, legacyWorldSeed);
    }

    @Override
    public void createStructures(RegistryAccess registries, ChunkGeneratorStructureState state,
            StructureManager structures, ChunkAccess chunk, StructureTemplateManager templates) {
        super.createStructures(registries, state, structures, chunk, templates);
        var terrain = biomes.world().terrain();
        var starts = chunk.getAllStarts();
        Map<Structure, StructureStart> safeStarts = null;
        for (var entry : starts.entrySet()) {
            if (StructureSites.reject(entry.getValue(), terrain)) {
                if (safeStarts == null) {
                    safeStarts = new HashMap<>(starts);
                }
                safeStarts.remove(entry.getKey());
            }
        }
        if (safeStarts != null) {
            chunk.setAllStarts(safeStarts);
        }
    }

    @Override
    public void createReferences(WorldGenLevel level, StructureManager structures, ChunkAccess chunk) {
        super.createReferences(level, structures, chunk);
        if (biomes.caveFormations()) {
            TrialCover.addShellReferences(level, structures, chunk);
        }
    }

    @Override
    public CompletableFuture<ChunkAccess> createBiomes(Executor executor, RandomState randomState, Blender blender,
            StructureManager structures, ChunkAccess chunk) {
        return CompletableFuture.supplyAsync(Util.wrapThreadWithTaskName("init_biomes", () -> {
            chunk.fillBiomesFromNoise(this.biomes.chunkResolver(chunk), randomState.sampler());
            return chunk;
        }), executor);
    }

    @Override
    public CompletableFuture<ChunkAccess> fillFromNoise(Executor executor, Blender blender, RandomState randomState,
            StructureManager structures, ChunkAccess chunk) {
        return CompletableFuture.supplyAsync(Util.wrapThreadWithTaskName("terraAlpinaTerrain", () -> {
            fillChunk(chunk, structures);
            return chunk;
        }), executor);
    }

    @Override
    public void buildSurface(WorldGenRegion level, StructureManager structures, RandomState randomState, ChunkAccess chunk) {
        // Surface skin and strata are built directly during fillFromNoise.
    }

    private void fillChunk(ChunkAccess chunk, StructureManager structures) {
        WorldTerrain world = biomes.world();
        ChunkPos pos = chunk.getPos();
        int originX = pos.getMinBlockX();
        int originZ = pos.getMinBlockZ();
        RegionMap map = world.terrain().regionAt(originX, originZ);
        int[] top = new int[256];
        int[] water = new int[256];
        int[] bedrock = new int[256];
        int[] strata = world.climate().layered() ? new int[256] : null;
        BlockState[] skins = new BlockState[256];
        int minY = Math.max(MIN_Y, chunk.getMinBuildHeight());
        int maxY = Math.min(MIN_Y + getGenDepth() - 1, chunk.getMaxBuildHeight() - 1);
        for (int z = 0; z < 16; z++) {
            for (int x = 0; x < 16; x++) {
                top[z * 16 + x] = SurfaceGenerator.rockTop(map, originX + x, originZ + z);
            }
        }
        if (!chunk.getAllReferences().isEmpty()) {
            StructureSites.grade(pos, structures, top);
        }
        int peak = minY;
        for (int i = 0; i < 256; i++) {
            int x = originX + (i & 15);
            int z = originZ + (i >> 4);
            top[i] = Math.min(top[i], maxY);
            water[i] = map.waterAt(x, z);
            bedrock[i] = SurfaceGenerator.bedrockDepth(world.seed(), x, z);
            skins[i] = SurfaceGenerator.skin(map, world.climate(), world.seed(), x, z, top[i], water[i]);
            if (strata != null) {
                strata[i] = SurfaceGenerator.strataAt(map, world.climate(), world.seed(), x, z, top[i], skins[i]);
            }
            peak = Math.max(peak, Math.max(top[i], water[i]));
        }

        fillSections(chunk, minY, Math.min(peak, maxY), top, water, skins, bedrock, strata);
        updateHeightmaps(chunk, top, water, skins, minY, maxY);
    }

    @Override
    public void applyCarvers(WorldGenRegion level, long seed, RandomState randomState, BiomeManager biomeManager,
            StructureManager structures, ChunkAccess chunk, GenerationStep.Carving step) {
        if (step != GenerationStep.Carving.AIR || SharedConstants.DEBUG_DISABLE_CARVERS) {
            return;
        }
        WorldTerrain world = biomes.world();
        ChunkPos pos = chunk.getPos();
        int originX = pos.getMinBlockX();
        int originZ = pos.getMinBlockZ();
        RegionMap map = world.terrain().regionAt(originX, originZ);
        int[] top = new int[256];
        int[] water = new int[256];
        int minY = Math.max(MIN_Y, chunk.getMinBuildHeight());
        int maxY = Math.min(MIN_Y + getGenDepth() - 1, chunk.getMaxBuildHeight() - 1);
        for (int z = 0; z < 16; z++) {
            for (int x = 0; x < 16; x++) {
                top[z * 16 + x] = SurfaceGenerator.rockTop(map, originX + x, originZ + z);
            }
        }
        if (!chunk.getAllReferences().isEmpty()) {
            StructureSites.grade(pos, structures, top);
        }
        for (int i = 0; i < 256; i++) {
            int x = originX + (i & 15);
            int z = originZ + (i >> 4);
            top[i] = Math.min(top[i], maxY);
            water[i] = map.waterAt(x, z);
        }
        var cover = biomes.windingKarst()
                ? TrialCover.plan(chunk, structures, world.seed(), top, biomes.caveFormations()) : TrialCover.EMPTY;
        int[] bankCeilings = biomes.protectedLakeBanks() ? bankCeilings(map, originX, originZ, top, water) : null;
        CarvingMask protoMask = ((ProtoChunk) chunk).getOrCreateCarvingMask(step);
        carveVanilla(level, randomState, biomeManager, chunk, world, top, cover, bankCeilings, protoMask, minY, step);
        if (world.caves() != null) {
            CaveCarver.carve(chunk, world.caves(), world.seed(), top, water,
                    (lx, y, lz) -> !protoMask.get(lx, y, lz),
                    structures, biomes.regionalBiomes(), biomes.windingKarst(),
                    cover, world.formations(), bankCeilings, biomes.naturalShores());
        }
    }

    static int[] bankCeilings(RegionMap map, int originX, int originZ, int[] top, int[] water) {
        int[] ceiling = new int[256];
        for (int i = 0; i < ceiling.length; i++) {
            if (water[i] > 0 && water[i] >= top[i] - 3) {
                ceiling[i] = top[i] - 30;
                continue;
            }
            int x = originX + (i & 15);
            int z = originZ + (i >> 4);
            double slope = top[i] >= 100 ? map.slopeAt(x, z) : 0;
            int limit = top[i] >= 145 && slope > 0.82 ? top[i] - 9 : top[i];
            if (slope > 0.64) {
                int lake = map.shoreLevelAt(x, z);
                if (lake > 0 && top[i] >= lake - 3) {
                    limit = Math.min(limit, lake - 14);
                }
            }
            ceiling[i] = limit;
        }
        return ceiling;
    }

    private static void fillSections(ChunkAccess chunk, int minY, int peak, int[] top, int[] water,
            BlockState[] skins, int[] bedrock, int[] strata) {
        int minSection = chunk.getSectionIndex(minY);
        for (int sectionIndex = minSection; sectionIndex <= chunk.getSectionIndex(peak); sectionIndex++) {
            LevelChunkSection section = chunk.getSection(sectionIndex);
            int sectionBottom = chunk.getSectionYFromSectionIndex(sectionIndex) * 16;
            section.acquire();
            try {
                for (int i = 0; i < 256; i++) {
                    int x = i & 15;
                    int z = i >> 4;
                    int ceiling = Math.min(sectionBottom + 15, Math.max(top[i], water[i]));
                    int strataColumn = strata == null ? SurfaceGenerator.NO_STRATA : strata[i];
                    for (int y = Math.max(sectionBottom, minY); y <= ceiling; y++) {
                        BlockState state = y > top[i] ? SurfaceGenerator.WATER
                                : SurfaceGenerator.ground(skins[i], top[i] - y, y, bedrock[i], minY, strataColumn);
                        section.setBlockState(x, y & 15, z, state, false);
                    }
                }
            } finally {
                section.release();
            }
        }
    }

    private static void updateHeightmaps(ChunkAccess chunk, int[] top, int[] water, BlockState[] skins, int minY, int maxY) {
        Heightmap floor = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.OCEAN_FLOOR_WG);
        Heightmap surface = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.WORLD_SURFACE_WG);
        for (int i = 0; i < 256; i++) {
            if (top[i] < minY) {
                continue;
            }
            int x = i & 15;
            int z = i >> 4;
            floor.update(x, top[i], z, skins[i]);
            if (water[i] > top[i]) {
                surface.update(x, Math.min(water[i], maxY), z, SurfaceGenerator.WATER);
            } else {
                surface.update(x, top[i], z, skins[i]);
            }
        }
    }

    private CarverSource carverSource(WorldTerrain world, int cx, int cz) {
        int slot = (cx & 127) | ((cz & 63) << 7);
        CarverSource source = carverSources.get(slot);
        if (source != null && source.x == cx && source.z == cz) return source;
        source = new CarverSource(cx, cz, biomes.resolve(world, cx * 16 + 2, cz * 16 + 2),
                world.caves() == null || world.caves().allowsSmallCarvers(cx, cz));
        carverSources.set(slot, source);
        return source;
    }

    private NoiseBasedChunkGenerator getOrCreateCarverHost(RegistryAccess registries) {
        NoiseBasedChunkGenerator host = this.carverHost;
        if (host == null) {
            Holder<NoiseGeneratorSettings> overworld = registries.lookupOrThrow(Registries.NOISE_SETTINGS)
                    .getOrThrow(NoiseGeneratorSettings.OVERWORLD);
            Holder<Biome> fallbackBiome = biomes.possibleBiomes().iterator().next();
            host = new NoiseBasedChunkGenerator(new FixedBiomeSource(fallbackBiome), overworld);
            this.carverHost = host;
        }
        return host;
    }

    private void carveVanilla(WorldGenRegion level, RandomState randomState, BiomeManager biomeManager,
            ChunkAccess chunk, WorldTerrain world, int[] top, TrialCover cover, int[] bankCeilings,
            CarvingMask protoMask, int minY, GenerationStep.Carving step) {
        ChunkPos target = chunk.getPos();
        int originX = target.getMinBlockX();
        int originZ = target.getMinBlockZ();
        CarvingContext context = new AlpinaCarvingContext(
                getOrCreateCarverHost(level.registryAccess()),
                level.registryAccess(),
                chunk.getHeightAccessorForGeneration(),
                randomState,
                getMinY(),
                getGenDepth());
        CarvingMask mask = new CarvingMask(context.getGenDepth(), context.getMinGenY());
        mask.setAdditionalMask((lx, y, lz) -> {
            int idx = (lz & 15) * 16 + (lx & 15);
            int safeTop = bankCeilings == null ? top[idx] - 12 : Math.min(top[idx] - 12, bankCeilings[idx]);
            return y <= minY + 5 || y > safeTop || cover.covers(originX + lx, y, originZ + lz) || protoMask.get(lx, y, lz);
        });
        Aquifer aquifer = Aquifer.createDisabled((x, y, z) -> new Aquifer.FluidStatus(-53, LAVA));
        WorldgenRandom random = new WorldgenRandom(new LegacyRandomSource(0L));
        int startX = target.x - 8;
        for (int sourceZ = target.z - 8; sourceZ <= target.z + 8; sourceZ++) {
            for (int sourceX = startX; sourceX <= target.x + 8; sourceX++) {
                CarverSource source = carverSource(world, sourceX, sourceZ);
                int index = 0;
                for (var holder : source.biome.value().getGenerationSettings().getCarvers(step)) {
                    long carverSeed = world.seed() + index++;
                    if (!source.allowsSmall && (holder.is(Carvers.CAVE) || holder.is(Carvers.CAVE_EXTRA_UNDERGROUND))) {
                        continue;
                    }
                    var carver = holder.value();
                    random.setLargeFeatureSeed(carverSeed, sourceX, sourceZ);
                    if (carver.isStartChunk(random)) {
                        carver.carve(context, chunk, biomeManager::getBiome, random, aquifer, new ChunkPos(sourceX, sourceZ), mask);
                    }
                }
            }
        }
    }

    @Override
    public int getBaseHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor level, RandomState randomState) {
        RegionMap map = biomes.world().terrain().regionAt(x, z);
        int top = SurfaceGenerator.rockTop(map, x, z);
        if (type.isOpaque().test(SurfaceGenerator.WATER)) {
            top = Math.max(top, map.waterAt(x, z));
        }
        return MathCompat.clamp(top + 1, level.getMinBuildHeight(), level.getMaxBuildHeight());
    }

    @Override
    public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor level, RandomState randomState) {
        WorldTerrain world = biomes.world();
        RegionMap map = world.terrain().regionAt(x, z);
        int ground = SurfaceGenerator.rockTop(map, x, z);
        int water = map.waterAt(x, z);
        int minY = Math.max(MIN_Y, level.getMinBuildHeight());
        int maxY = Math.min(MIN_Y + getGenDepth() - 1, level.getMaxBuildHeight() - 1);
        BlockState[] column = new BlockState[Math.max(0, maxY - minY + 1)];
        Arrays.fill(column, SurfaceGenerator.AIR);
        int bedrock = SurfaceGenerator.bedrockDepth(world.seed(), x, z);
        BlockState skin = SurfaceGenerator.skin(map, world.climate(), world.seed(), x, z, ground, water);
        int strata = SurfaceGenerator.strataAt(map, world.climate(), world.seed(), x, z, ground, skin);
        for (int y = minY; y <= Math.min(maxY, Math.max(ground, water)); y++) {
            column[y - minY] = y > ground ? SurfaceGenerator.WATER
                    : SurfaceGenerator.ground(skin, ground - y, y, bedrock, minY, strata);
        }
        return new NoiseColumn(minY, column);
    }

    @Override
    public void applyBiomeDecoration(WorldGenLevel level, ChunkAccess chunk, StructureManager structures) {
        super.applyBiomeDecoration(level, chunk, structures);
        if (biomes.alpineRevision() && !SharedConstants.debugVoidTerrain(chunk.getPos())) {
            AlpinaVegetation.decorate(level, chunk.getPos(), structures, this, biomes.world());
        }
    }

    @Override
    public void spawnOriginalMobs(WorldGenRegion level) {
        ChunkPos center = level.getCenter();
        Holder<Biome> biome = level.getBiome(center.getWorldPosition().atY(level.getMaxBuildHeight() - 1));
        WorldgenRandom random = new WorldgenRandom(new LegacyRandomSource(0L));
        random.setDecorationSeed(level.getSeed(), center.getMinBlockX(), center.getMinBlockZ());
        NaturalSpawner.spawnMobsForChunkGeneration(level, biome, center, random);
    }

    @Override
    public int getMinY() {
        return MIN_Y;
    }

    @Override
    public int getGenDepth() {
        return biomes.highlands() ? WorldgenConfig.HIGHLANDS_HEIGHT : DEPTH;
    }

    @Override
    public int getSeaLevel() {
        return SEA_LEVEL;
    }

    @Override
    public int getSpawnHeight(LevelHeightAccessor level) {
        return level.getMinBuildHeight() - 1;
    }

    @Override
    public void addDebugScreenInfo(List<String> lines, RandomState state, BlockPos pos) {
        RegionMap map = biomes.world().terrain().regionAt(pos.getX(), pos.getZ());
        int ground = SurfaceGenerator.rockTop(map, pos.getX(), pos.getZ());
        lines.add("Terra Alpina " + biomes.quality() + "  Ground Y=" + ground
                + "  Lake Y=" + map.waterAt(pos.getX(), pos.getZ()));
    }

    private static final class AlpinaCarvingContext extends CarvingContext {
        private final int minGenY;
        private final int genDepth;

        AlpinaCarvingContext(NoiseBasedChunkGenerator host, RegistryAccess registries, LevelHeightAccessor level,
                RandomState randomState, int minGenY, int genDepth) {
            super(host, registries, level, null, randomState, host.generatorSettings().value().surfaceRule());
            this.minGenY = minGenY;
            this.genDepth = genDepth;
        }

        @Override
        public int getMinGenY() {
            return this.minGenY;
        }

        @Override
        public int getGenDepth() {
            return this.genDepth;
        }

        @Override
        public Optional<BlockState> topMaterial(Function<BlockPos, Holder<Biome>> biomeGetter, ChunkAccess chunk,
                BlockPos pos, boolean hasFluid) {
            return Optional.empty();
        }
    }
}
