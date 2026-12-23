package dev.terraalpina.minecraft;

import dev.terraalpina.terrain.MathCompat;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.state.BlockState;

enum CavePalette {
   DESERT(Blocks.DRIPSTONE_BLOCK, Blocks.TUFF, Blocks.STONE, Blocks.DRIPSTONE_BLOCK, Blocks.DRIPSTONE_BLOCK, 12),
   MOSS(Blocks.MOSS_BLOCK, Blocks.MOSSY_COBBLESTONE, Blocks.ROOTED_DIRT, Blocks.VERDANT_FROGLIGHT, Blocks.VERDANT_FROGLIGHT, 13),
   AMETHYST(Blocks.SMOOTH_BASALT, Blocks.AMETHYST_BLOCK, Blocks.CALCITE, Blocks.BUDDING_AMETHYST, Blocks.PEARLESCENT_FROGLIGHT, 13),
   LAKE(Blocks.PRISMARINE, Blocks.TUFF, Blocks.SMOOTH_BASALT, Blocks.SEA_LANTERN, Blocks.SEA_LANTERN, 13),
   MAGMA(Blocks.BLACKSTONE, Blocks.OBSIDIAN, Blocks.DEEPSLATE, Blocks.MAGMA_BLOCK, Blocks.SHROOMLIGHT, 11),
   FUNGI(Blocks.MUD, Blocks.BLUE_TERRACOTTA, Blocks.MYCELIUM, Blocks.LAPIS_BLOCK, Blocks.SEA_LANTERN, 13),
   FROST(Blocks.PACKED_ICE, Blocks.BLUE_ICE, Blocks.SNOW_BLOCK, Blocks.LIGHT_BLUE_STAINED_GLASS, Blocks.SEA_LANTERN, 13),
   BASALT(Blocks.BASALT, Blocks.POLISHED_BASALT, Blocks.SMOOTH_BASALT, Blocks.GILDED_BLACKSTONE, Blocks.SHROOMLIGHT, 11);

   private final BlockState main;
   private final BlockState layer;
   private final BlockState floor;
   private final BlockState fixture;
   private final BlockState glow;
   private final int level;

   private CavePalette(Block nullxx, Block nullxxx, Block nullxxxx, Block nullxxxxx, Block nullxxxxxx, int nullxxxxxxx) {
      this(nullxx, nullxxx, nullxxxx, nullxxxxx, nullxxxxxx.defaultBlockState(), nullxxxxxxx);
   }

   private CavePalette(Block nullxx, Block nullxxx, Block nullxxxx, Block nullxxxxx, BlockState nullxxxxxx, int nullxxxxxxx) {
      this.main = nullxx.defaultBlockState();
      this.layer = nullxxx.defaultBlockState();
      this.floor = nullxxxx.defaultBlockState();
      this.fixture = nullxxxxx.defaultBlockState();
      this.glow = nullxxxxxx;
      this.level = nullxxxxxxx;
   }

   static CavePalette forTheme(byte var0) {
      return switch (var0) {
         case 2 -> MOSS;
         case 3 -> AMETHYST;
         case 4 -> LAKE;
         default -> DESERT;
         case 10, 20, 21 -> MAGMA;
         case 11 -> FUNGI;
         case 12 -> FROST;
         case 14 -> BASALT;
      };
   }

   BlockState shell(double var1, boolean var3) {
      if (var3 && var1 < -0.21) {
         return this.floor;
      } else {
         return var1 > 0.24 ? this.layer : this.main;
      }
   }

   BlockState fixture() {
      return this.fixture;
   }

   BlockState glow() {
      return this.glow;
   }

   int level() {
      return this.level;
   }

   BlockState relief(int var1, int var2, boolean var3) {
      return switch (this) {
         case DESERT -> var1 == 0 ? this.main : this.layer;
         case MOSS -> var3 && var1 > 0 ? Blocks.MANGROVE_ROOTS.defaultBlockState() : this.main;
         case AMETHYST -> var1 == 0 ? this.main : this.layer;
         case LAKE -> var1 == 0 ? this.layer : this.floor;
         case MAGMA, FROST, BASALT -> var1 * 2 < var2 ? this.main : this.layer;
         case FUNGI -> var1 == var2 - 1 ? this.layer : Blocks.MUSHROOM_STEM.defaultBlockState();
      };
   }

   BlockState light(boolean var1, boolean var2) {
      return this.lightAt(var1, var2 ? this.level : Math.max(8, this.level - 3));
   }

   BlockState lightAt(boolean var1, int var2) {
      return (BlockState)((BlockState)Blocks.LIGHT.defaultBlockState().setValue(LightBlock.WATERLOGGED, var1))
         .setValue(LightBlock.LEVEL, MathCompat.clamp((long)var2, 1, 14));
   }
}
