package dev.terraalpina;

import com.mojang.serialization.MapCodec;
import dev.terraalpina.minecraft.AlpinaBiomeSource;
import dev.terraalpina.minecraft.AlpinaChunkGenerator;
import dev.terraalpina.minecraft.tree.AlpineTreeTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.feature.foliageplacers.FoliagePlacerType;
import net.minecraft.world.level.levelgen.feature.trunkplacers.TrunkPlacerType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod("terra_alpina")
public final class TerraAlpinaNeoForge {
    private static final DeferredRegister<MapCodec<? extends ChunkGenerator>> CHUNK_GENERATORS =
            DeferredRegister.create(Registries.CHUNK_GENERATOR, "terra_alpina");
    private static final DeferredRegister<MapCodec<? extends BiomeSource>> BIOME_SOURCES =
            DeferredRegister.create(Registries.BIOME_SOURCE, "terra_alpina");
    private static final DeferredRegister<TrunkPlacerType<?>> TRUNK_PLACERS =
            DeferredRegister.create(Registries.TRUNK_PLACER_TYPE, "terra_alpina");
    private static final DeferredRegister<FoliagePlacerType<?>> FOLIAGE_PLACERS =
            DeferredRegister.create(Registries.FOLIAGE_PLACER_TYPE, "terra_alpina");

    static {
        CHUNK_GENERATORS.register("alpine", () -> AlpinaChunkGenerator.CODEC);
        BIOME_SOURCES.register("alpine", () -> AlpinaBiomeSource.CODEC);
        TRUNK_PLACERS.register("alpine_trunk", AlpineTreeTypes::trunk);
        TRUNK_PLACERS.register("canopy_trunk", AlpineTreeTypes::canopyTrunk);
        FOLIAGE_PLACERS.register("alpine_needles", AlpineTreeTypes::needles);
        FOLIAGE_PLACERS.register("canopy_foliage", AlpineTreeTypes::canopyFoliage);
    }

    public TerraAlpinaNeoForge(IEventBus modBus) {
        CHUNK_GENERATORS.register(modBus);
        BIOME_SOURCES.register(modBus);
        TRUNK_PLACERS.register(modBus);
        FOLIAGE_PLACERS.register(modBus);
    }
}
