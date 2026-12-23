package dev.terraalpina.minecraft;

import java.util.Objects;
import java.util.function.Supplier;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

public final class AlpineBlocks {
    private static Supplier<? extends Block> yellowPoplarLeaves;
    private static Supplier<? extends Block> orangePoplarLeaves;
    private static Supplier<? extends Block> redPoplarLeaves;

    private AlpineBlocks() {
    }

    public static void init(Supplier<? extends Block> yellow, Supplier<? extends Block> orange, Supplier<? extends Block> red) {
        yellowPoplarLeaves = yellow;
        orangePoplarLeaves = orange;
        redPoplarLeaves = red;
    }

    public static Block yellowPoplarLeaves() {
        return Objects.requireNonNull(yellowPoplarLeaves, "AlpineBlocks not initialized").get();
    }

    public static Block orangePoplarLeaves() {
        return Objects.requireNonNull(orangePoplarLeaves, "AlpineBlocks not initialized").get();
    }

    public static Block redPoplarLeaves() {
        return Objects.requireNonNull(redPoplarLeaves, "AlpineBlocks not initialized").get();
    }

    public static LeavesBlock createAutumnLeaves(MapColor mapColor) {
        return new LeavesBlock(
            BlockBehaviour.Properties.of()
                .mapColor(mapColor)
                .strength(0.2F)
                .randomTicks()
                .sound(SoundType.GRASS)
                .noOcclusion()
                .isValidSpawn((state, level, pos, entityType) -> entityType == EntityType.OCELOT || entityType == EntityType.PARROT)
                .isSuffocating((state, level, pos) -> false)
                .isViewBlocking((state, level, pos) -> false)
                .ignitedByLava()
                .pushReaction(PushReaction.DESTROY)
                .isRedstoneConductor((state, level, pos) -> false)
        );
    }
}
