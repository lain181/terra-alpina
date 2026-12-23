package dev.terraalpina;

import dev.terraalpina.minecraft.AlpinaBiomeSource;
import dev.terraalpina.minecraft.AlpinaChunkGenerator;
import dev.terraalpina.minecraft.AlpineBlocks;
import dev.terraalpina.minecraft.tree.AlpineTreeTypes;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.MapColor;

public final class TerraAlpinaFabric implements ModInitializer {
    @Override
    public void onInitialize() {
        Registry.register(BuiltInRegistries.CHUNK_GENERATOR, ResourceLocation.fromNamespaceAndPath("terra_alpina", "alpine"), AlpinaChunkGenerator.CODEC);
        Registry.register(BuiltInRegistries.BIOME_SOURCE, ResourceLocation.fromNamespaceAndPath("terra_alpina", "alpine"), AlpinaBiomeSource.CODEC);
        Registry.register(BuiltInRegistries.TRUNK_PLACER_TYPE, ResourceLocation.fromNamespaceAndPath("terra_alpina", "alpine_trunk"), AlpineTreeTypes.trunk());
        Registry.register(BuiltInRegistries.TRUNK_PLACER_TYPE, ResourceLocation.fromNamespaceAndPath("terra_alpina", "canopy_trunk"), AlpineTreeTypes.canopyTrunk());
        Registry.register(BuiltInRegistries.FOLIAGE_PLACER_TYPE, ResourceLocation.fromNamespaceAndPath("terra_alpina", "alpine_needles"), AlpineTreeTypes.needles());
        Registry.register(BuiltInRegistries.FOLIAGE_PLACER_TYPE, ResourceLocation.fromNamespaceAndPath("terra_alpina", "canopy_foliage"), AlpineTreeTypes.canopyFoliage());

        Block yellow = Registry.register(BuiltInRegistries.BLOCK, ResourceLocation.fromNamespaceAndPath("terra_alpina", "yellow_poplar_leaves"), AlpineBlocks.createAutumnLeaves(MapColor.COLOR_YELLOW));
        Block orange = Registry.register(BuiltInRegistries.BLOCK, ResourceLocation.fromNamespaceAndPath("terra_alpina", "orange_poplar_leaves"), AlpineBlocks.createAutumnLeaves(MapColor.COLOR_ORANGE));
        Block red = Registry.register(BuiltInRegistries.BLOCK, ResourceLocation.fromNamespaceAndPath("terra_alpina", "red_poplar_leaves"), AlpineBlocks.createAutumnLeaves(MapColor.COLOR_RED));

        Item yellowItem = Registry.register(BuiltInRegistries.ITEM, ResourceLocation.fromNamespaceAndPath("terra_alpina", "yellow_poplar_leaves"), new BlockItem(yellow, new Item.Properties()));
        Item orangeItem = Registry.register(BuiltInRegistries.ITEM, ResourceLocation.fromNamespaceAndPath("terra_alpina", "orange_poplar_leaves"), new BlockItem(orange, new Item.Properties()));
        Item redItem = Registry.register(BuiltInRegistries.ITEM, ResourceLocation.fromNamespaceAndPath("terra_alpina", "red_poplar_leaves"), new BlockItem(red, new Item.Properties()));

        AlpineBlocks.init(() -> yellow, () -> orange, () -> red);

        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.NATURAL_BLOCKS).register(entries -> {
            entries.accept(yellowItem);
            entries.accept(orangeItem);
            entries.accept(redItem);
        });
    }
}
