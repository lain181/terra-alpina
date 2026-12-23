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
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

@Mod("terra_alpina")
public final class TerraAlpinaForge {
    private static final DeferredRegister<MapCodec<? extends ChunkGenerator>> CHUNK_GENERATORS =
            DeferredRegister.create(Registries.CHUNK_GENERATOR, "terra_alpina");
    private static final DeferredRegister<MapCodec<? extends BiomeSource>> BIOME_SOURCES =
            DeferredRegister.create(Registries.BIOME_SOURCE, "terra_alpina");
    private static final DeferredRegister<TrunkPlacerType<?>> TRUNK_PLACERS =
            DeferredRegister.create(Registries.TRUNK_PLACER_TYPE, "terra_alpina");
    private static final DeferredRegister<FoliagePlacerType<?>> FOLIAGE_PLACERS =
            DeferredRegister.create(Registries.FOLIAGE_PLACER_TYPE, "terra_alpina");
    private static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(ForgeRegistries.BLOCKS, "terra_alpina");
    private static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, "terra_alpina");

    private static final RegistryObject<Block> YELLOW_POPLAR_LEAVES = BLOCKS.register(
            "yellow_poplar_leaves", () -> AlpineBlocks.createAutumnLeaves(MapColor.COLOR_YELLOW));
    private static final RegistryObject<Block> ORANGE_POPLAR_LEAVES = BLOCKS.register(
            "orange_poplar_leaves", () -> AlpineBlocks.createAutumnLeaves(MapColor.COLOR_ORANGE));
    private static final RegistryObject<Block> RED_POPLAR_LEAVES = BLOCKS.register(
            "red_poplar_leaves", () -> AlpineBlocks.createAutumnLeaves(MapColor.COLOR_RED));

    private static final RegistryObject<Item> YELLOW_POPLAR_LEAVES_ITEM = ITEMS.register(
            "yellow_poplar_leaves", () -> new BlockItem(YELLOW_POPLAR_LEAVES.get(), new Item.Properties()));
    private static final RegistryObject<Item> ORANGE_POPLAR_LEAVES_ITEM = ITEMS.register(
            "orange_poplar_leaves", () -> new BlockItem(ORANGE_POPLAR_LEAVES.get(), new Item.Properties()));
    private static final RegistryObject<Item> RED_POPLAR_LEAVES_ITEM = ITEMS.register(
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

    public TerraAlpinaForge(FMLJavaModLoadingContext context) {
        IEventBus modBus = context.getModEventBus();
        CHUNK_GENERATORS.register(modBus);
        BIOME_SOURCES.register(modBus);
        TRUNK_PLACERS.register(modBus);
        FOLIAGE_PLACERS.register(modBus);
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        modBus.addListener(TerraAlpinaForge::onBuildCreativeTabs);
    }

    private static void onBuildCreativeTabs(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.NATURAL_BLOCKS) {
            event.accept(YELLOW_POPLAR_LEAVES_ITEM.get());
            event.accept(ORANGE_POPLAR_LEAVES_ITEM.get());
            event.accept(RED_POPLAR_LEAVES_ITEM.get());
        }
    }
}
