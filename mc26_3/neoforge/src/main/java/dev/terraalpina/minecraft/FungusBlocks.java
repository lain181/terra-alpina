package dev.terraalpina.minecraft;

import dev.terraalpina.terrain.KarstFormations;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;

record FungusBlocks(BlockState stem, BlockState ridge, BlockState cap, BlockState rim, BlockState spots, BlockState gills, BlockState light) {
   private static final Map<KarstFormations.FungusPalette, FungusBlocks> PALETTES = palettes();

   private FungusBlocks(Block var1, Block var2, Block var3, Block var4, Block var5, Block var6, Block var7) {
      this(
         var1.defaultBlockState(),
         var2.defaultBlockState(),
         var3.defaultBlockState(),
         var4.defaultBlockState(),
         var5.defaultBlockState(),
         var6.defaultBlockState(),
         var7.defaultBlockState()
      );
   }

   static FungusBlocks forPalette(KarstFormations.FungusPalette var0) {
      return PALETTES.get(var0);
   }

   BlockState state(KarstFormations.Part var1) {
      return switch (var1) {
         case STEM_BASE, STEM -> this.stem;
         case STEM_RIDGE, FUNGUS_GILL_RIB -> this.ridge;
         case STEM_COLLAR, CAP_SPOT -> this.spots;
         case FUNGUS_CAP -> this.cap;
         case FUNGUS_RIM -> this.rim;
         case FUNGUS_GILL -> this.gills;
         case GLOW_VINE, GLOW_VINE_TIP, FUNGUS_LIGHT -> this.light;
         default -> throw new IllegalArgumentException("Not a mushroom part: " + var1);
      };
   }

   private static Map<KarstFormations.FungusPalette, FungusBlocks> palettes() {
      EnumMap var0 = new EnumMap<>(KarstFormations.FungusPalette.class);
      var0.put(
         KarstFormations.FungusPalette.GROTTO,
         new FungusBlocks(
            Blocks.MUSHROOM_STEM,
            Blocks.CALCITE,
            (Block)Blocks.CONCRETE.blue(),
            Blocks.LAPIS_BLOCK,
            (Block)Blocks.CONCRETE.lightBlue(),
            (Block)Blocks.CONCRETE.cyan(),
            Blocks.SEA_LANTERN
         )
      );
      var0.put(
         KarstFormations.FungusPalette.MOSS,
         new FungusBlocks(
            Blocks.MUSHROOM_STEM.defaultBlockState(),
            Blocks.STRIPPED_BIRCH_WOOD.defaultBlockState(),
            Blocks.MOSS_BLOCK.defaultBlockState(),
            (BlockState)Blocks.AZALEA_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true),
            ((Block)Blocks.DYED_TERRACOTTA.lime()).defaultBlockState(),
            ((Block)Blocks.DYED_TERRACOTTA.green()).defaultBlockState(),
            Blocks.VERDANT_FROGLIGHT.defaultBlockState()
         )
      );
      var0.put(
         KarstFormations.FungusPalette.LAKE,
         new FungusBlocks(
            Blocks.MUSHROOM_STEM,
            Blocks.CALCITE,
            (Block)Blocks.CONCRETE.cyan(),
            Blocks.PRISMARINE_BRICKS,
            Blocks.PRISMARINE,
            Blocks.DARK_PRISMARINE,
            Blocks.SEA_LANTERN
         )
      );
      return Map.copyOf(var0);
   }
}
