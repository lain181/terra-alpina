package dev.terraalpina;

import dev.terraalpina.minecraft.AlpineBlocks;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;
import net.minecraft.client.renderer.RenderType;

public final class TerraAlpinaFabricClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        BlockRenderLayerMap.INSTANCE.putBlocks(
                RenderType.cutoutMipped(),
                AlpineBlocks.yellowPoplarLeaves(),
                AlpineBlocks.orangePoplarLeaves(),
                AlpineBlocks.redPoplarLeaves()
        );
    }
}
