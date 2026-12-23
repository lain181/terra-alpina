package dev.terraalpina;

import com.mojang.serialization.MapCodec;
import dev.terraalpina.minecraft.AlpinaBiomeSource;
import dev.terraalpina.minecraft.AlpinaChunkGenerator;
import dev.terraalpina.minecraft.AlpineBlocks;
import dev.terraalpina.minecraft.tree.AlpineTreeTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.feature.foliageplacers.FoliagePlacerType;
import net.minecraft.world.level.levelgen.feature.trunkplacers.TrunkPlacerType;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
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
    private static final DeferredRegister.Blocks BLOCKS =
            DeferredRegister.createBlocks("terra_alpina");
    private static final DeferredRegister.Items ITEMS =
            DeferredRegister.createItems("terra_alpina");

    private static final DeferredBlock<Block> YELLOW_POPLAR_LEAVES = BLOCKS.register(
            "yellow_poplar_leaves", () -> AlpineBlocks.createAutumnLeaves(MapColor.COLOR_YELLOW));
    private static final DeferredBlock<Block> ORANGE_POPLAR_LEAVES = BLOCKS.register(
            "orange_poplar_leaves", () -> AlpineBlocks.createAutumnLeaves(MapColor.COLOR_ORANGE));
    private static final DeferredBlock<Block> RED_POPLAR_LEAVES = BLOCKS.register(
            "red_poplar_leaves", () -> AlpineBlocks.createAutumnLeaves(MapColor.COLOR_RED));

    private static final DeferredItem<BlockItem> YELLOW_POPLAR_LEAVES_ITEM = ITEMS.register(
            "yellow_poplar_leaves", () -> new BlockItem(YELLOW_POPLAR_LEAVES.get(), new Item.Properties()));
    private static final DeferredItem<BlockItem> ORANGE_POPLAR_LEAVES_ITEM = ITEMS.register(
            "orange_poplar_leaves", () -> new BlockItem(ORANGE_POPLAR_LEAVES.get(), new Item.Properties()));
    private static final DeferredItem<BlockItem> RED_POPLAR_LEAVES_ITEM = ITEMS.register(
            "red_poplar_leaves", () -> new BlockItem(RED_POPLAR_LEAVES.get(), new Item.Properties()));

    static {
        CHUNK_GENERATORS.register("alpine", () -> AlpinaChunkGenerator.CODEC);
        BIOME_SOURCES.register("alpine", () -> AlpinaBiomeSource.CODEC);
        TRUNK_PLACERS.register("alpine_trunk", AlpineTreeTypes::trunk);
        TRUNK_PLACERS.register("canopy_trunk", AlpineTreeTypes::canopyTrunk);
        FOLIAGE_PLACERS.register("alpine_needles", AlpineTreeTypes::needles);
        FOLIAGE_PLACERS.register("canopy_foliage", AlpineTreeTypes::canopyFoliage);
        AlpineBlocks.init(YELLOW_POPLAR_LEAVES, ORANGE_POPLAR_LEAVES, RED_POPLAR_LEAVES);
    }

    public TerraAlpinaNeoForge(IEventBus modBus) {
        CHUNK_GENERATORS.register(modBus);
        BIOME_SOURCES.register(modBus);
        TRUNK_PLACERS.register(modBus);
        FOLIAGE_PLACERS.register(modBus);
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        modBus.addListener(TerraAlpinaNeoForge::onBuildCreativeTabs);
    }

    private static void onBuildCreativeTabs(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.NATURAL_BLOCKS) {
            event.accept(YELLOW_POPLAR_LEAVES_ITEM);
            event.accept(ORANGE_POPLAR_LEAVES_ITEM);
            event.accept(RED_POPLAR_LEAVES_ITEM);
        }
    }
}
