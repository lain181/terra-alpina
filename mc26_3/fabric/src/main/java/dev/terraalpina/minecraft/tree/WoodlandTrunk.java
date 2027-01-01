package dev.terraalpina.minecraft.tree;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.terraalpina.terrain.OrographicClimate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.BiConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.TreeFeature;
import net.minecraft.world.level.levelgen.feature.foliageplacers.FoliagePlacer.FoliageAttachment;
import net.minecraft.world.level.levelgen.feature.trunkplacers.TrunkPlacer;
import net.minecraft.world.level.levelgen.feature.trunkplacers.TrunkPlacerType;

final class WoodlandTrunk extends TrunkPlacer {
   static final MapCodec<WoodlandTrunk> CODEC = RecordCodecBuilder.mapCodec(instance ->
      trunkPlacerParts(instance)
         .and(StringRepresentable.fromEnum(Style::values).fieldOf("form").forGetter(tree -> tree.style))
         .and(com.mojang.serialization.Codec.BOOL.optionalFieldOf("mixed_spruce_base",false).forGetter(tree -> tree.mixedSpruceBase))
         .apply(instance, WoodlandTrunk::new)
   );

   private final Style style;
   private final boolean mixedSpruceBase;

   WoodlandTrunk(int baseHeight, int heightRandA, int heightRandB, Style style,boolean mixedSpruceBase) {
      super(baseHeight, heightRandA, heightRandB);
      this.style = style;
      this.mixedSpruceBase=mixedSpruceBase;
   }

   @Override
   protected TrunkPlacerType<?> type() {
      return AlpineTreeTypes.WOODLAND_TRUNK;
   }

   @Override
   public List<FoliageAttachment> placeTrunk(
      WorldGenLevel level, BiConsumer<BlockPos, BlockState> blocks, RandomSource random,
      int height, BlockPos base, TreeFeature tree
   ) {
      placeBelowTrunkBlock(level, blocks, random, base.below(), tree);
      if (this.style.field != null) return placeFieldTree(level, blocks, random, height, base, tree);
      if (this.style.clean != null) {
         return placeCleanConifer(level, blocks, random, height, base, tree);
      }
      double wind = this.style.form == WoodlandShape.Form.WIND
         ? Math.atan2(OrographicClimate.windZ(level.getSeed(), base.getX(), base.getZ()),
            OrographicClimate.windX(level.getSeed(), base.getX(), base.getZ()))
         : 0.0;
      long shapeSeed = random.nextLong();
      WoodlandShape.BotanicPlan model = this.style.botanic ? WoodlandShape.botanicPlan(this.style.form, height, shapeSeed, wind) : null;
      WoodlandShape.Plan plan = model == null ? WoodlandShape.plan(this.style.form, height, shapeSeed, wind) : model.shape();
      Map<WoodlandShape.Point, BlockState> twigStates = model == null ? null : new HashMap<>();
      Set<WoodlandShape.Point> placed = new HashSet<>(plan.logs().size());
      for (WoodlandShape.Log log : plan.logs()) {
         if (log.parent() != null && !placed.contains(log.parent())) {
            continue;
         }
         BlockPos pos = absolute(base, log.point());
         if (log.rootedFlare() && (!level.isStateAtPosition(pos.below(), WoodlandTrunk::rootSubstrate)
            || level.isFluidAtPosition(pos, fluid -> !fluid.isEmpty()))) {
            continue;
         }
         Direction.Axis axis = switch (log.axis()) {
            case X -> Direction.Axis.X;
            case Y -> Direction.Axis.Y;
            case Z -> Direction.Axis.Z;
         };
         // Gaps caused by solid blocks end that branch. Never anchor foliage to a
         // log we could not place, or place subsequent logs beyond that obstacle.
         boolean thin = model != null && model.twigs().contains(log.point());
         if (this.placeLog(level, blocks, random, pos, tree, state -> {
            if (thin) {
               BlockState twig = twigFor(state);
               twigStates.put(log.point(), twig);
               return twig;
            }
            return state.hasProperty(RotatedPillarBlock.AXIS) ? state.setValue(RotatedPillarBlock.AXIS, axis) : state;
         })) {
            placed.add(log.point());
         }
      }
      // Set connection state against actual successfully placed neighbors,
      // never against aspirational geometry behind terrain obstructions.
      if (twigStates != null) {
         for (Map.Entry<WoodlandShape.Point, BlockState> entry : twigStates.entrySet()) {
            WoodlandShape.Point q = entry.getKey();
            if (!placed.contains(q)) continue;
            blocks.accept(absolute(base, q), entry.getValue()
               .setValue(FenceBlock.NORTH, placed.contains(q.offset(0,0,-1)))
               .setValue(FenceBlock.EAST, placed.contains(q.offset(1,0,0)))
               .setValue(FenceBlock.SOUTH, placed.contains(q.offset(0,0,1)))
               .setValue(FenceBlock.WEST, placed.contains(q.offset(-1,0,0))));
         }
      }
      List<FoliageAttachment> result = new ArrayList<>(plan.anchors().size());
      for (WoodlandShape.Anchor anchor : plan.anchors()) {
         if (placed.contains(anchor.point()) && (twigStates == null || !twigStates.containsKey(anchor.point()))) {
            result.add(new FoliageAttachment(absolute(base, anchor.point()), anchor.token(), false));
         }
      }
      return result;
   }

   private List<FoliageAttachment> placeCleanConifer(
      WorldGenLevel level, BiConsumer<BlockPos, BlockState> blocks, RandomSource random,
      int height, BlockPos base, TreeFeature tree
   ) {
      long shapeSeed=random.nextLong(); // same one and only draw as the historical clean feature
      CleanConiferShape.Profile profile = CleanConiferShape.profile(this.style.clean, height, shapeSeed);
      boolean bark=this.mixedSpruceBase && naturallyBarkedSpruce(this.style.clean,height,shapeSeed);
      List<FoliageAttachment> anchors = new ArrayList<>();
      for (int y = 0; y <= profile.stemTop(); y++) {
         BlockPos pos = base.above(y);
         boolean narrowBase = !bark && y < profile.bare();
         // A one-column, connected leader. Dry, free-growing spruce fences default
         // to a 4/16-wide post; no horizontal fence arms or wood are generated.
         boolean placed = this.placeLog(level, blocks, random, pos, tree,
            state -> narrowBase ? Blocks.SPRUCE_FENCE.defaultBlockState() : state);
         if (!placed) break; // Never continue the stem beyond an obstruction.
         if (y>=profile.bare()) anchors.add(new FoliageAttachment(pos, profile.token(y), false));
      }
      return anchors;
   }

   static boolean naturallyBarkedSpruce(CleanConiferShape.Form f,int h,long seed) {
      // A wholly separate random stream. It must not move any existing whorl, leaf or next feature.
      int threshold=switch(f){case YOUNG -> 4;case DENSE,TOWER -> 9;case ALPINE,BRANCHED -> 8;case WIND,SLOPE -> 6;};
      return new java.util.SplittableRandom(seed^0x39e88fad3ebfacd7L).nextInt(12)<threshold-(h<14?1:0);
   }

   private List<FoliageAttachment> placeFieldTree(WorldGenLevel level, BiConsumer<BlockPos, BlockState> blocks,
      RandomSource random, int height, BlockPos base, TreeFeature tree) {
      SilvaShape.Profile shape = SilvaShape.profile(this.style.field, height, random.nextLong());
      List<FoliageAttachment> anchors = new ArrayList<>(shape.stemTop() - shape.crownStart() + 1);
      for (int y=0; y<=shape.stemTop(); y++) {
         BlockPos pos=base.above(y);
         boolean post=!shape.solidFoot() && y<shape.crownStart();
         // Register only *real* supported wood, never a fence, as a leaf anchor. Stop at solid obstructions.
         if (!this.placeLog(level, blocks, random, pos, tree, state -> post ? twigFor(state) : state)) break;
         if (y>=shape.crownStart()) anchors.add(new FoliageAttachment(pos,shape.token(y),false));
      }
      return anchors;
   }

   private static BlockState twigFor(BlockState wood) {
      if (wood.is(Blocks.SPRUCE_WOOD) || wood.is(Blocks.SPRUCE_LOG)) return Blocks.SPRUCE_FENCE.defaultBlockState();
      if (wood.is(Blocks.BIRCH_WOOD) || wood.is(Blocks.BIRCH_LOG)) return Blocks.BIRCH_FENCE.defaultBlockState();
      if (wood.is(Blocks.POPLAR_WOOD) || wood.is(Blocks.POPLAR_LOG)) return Blocks.POPLAR_FENCE.defaultBlockState();
      if (wood.is(Blocks.DARK_OAK_WOOD) || wood.is(Blocks.DARK_OAK_LOG)) return Blocks.DARK_OAK_FENCE.defaultBlockState();
      return Blocks.OAK_FENCE.defaultBlockState();
   }

   private static BlockPos absolute(BlockPos pos, WoodlandShape.Point offset) {
      return pos.offset(offset.x(), offset.y(), offset.z());
   }

   private static boolean rootSubstrate(BlockState state) {
      return state.is(BlockTags.DIRT) || state.is(BlockTags.BASE_STONE_OVERWORLD)
         || state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.DIRT) || state.is(Blocks.ROOTED_DIRT)
         || state.is(Blocks.COARSE_DIRT) || state.is(Blocks.PODZOL) || state.is(Blocks.MYCELIUM)
         || state.is(Blocks.MOSS_BLOCK) || state.is(Blocks.GRAVEL) || state.is(Blocks.SAND);
   }

   enum Style implements StringRepresentable {
      SPRUCE(WoodlandShape.Form.SPRUCE),
      TOWER(WoodlandShape.Form.TOWER),
      YOUNG(WoodlandShape.Form.YOUNG),
      PINE(WoodlandShape.Form.PINE),
      OPEN_PINE(WoodlandShape.Form.OPEN_PINE),
      BIRCH(WoodlandShape.Form.BIRCH),
      WIND(WoodlandShape.Form.WIND),
      LARCH(WoodlandShape.Form.LARCH),
      BROADLEAF(WoodlandShape.Form.BROADLEAF),
      SPRUCE_BOTANIC(WoodlandShape.Form.SPRUCE, true),
      TOWER_BOTANIC(WoodlandShape.Form.TOWER, true),
      YOUNG_BOTANIC(WoodlandShape.Form.YOUNG, true),
      PINE_BOTANIC(WoodlandShape.Form.PINE, true),
      OPEN_PINE_BOTANIC(WoodlandShape.Form.OPEN_PINE, true),
      BIRCH_BOTANIC(WoodlandShape.Form.BIRCH, true),
      WIND_BOTANIC(WoodlandShape.Form.WIND, true),
      LARCH_BOTANIC(WoodlandShape.Form.LARCH, true),
      BROADLEAF_BOTANIC(WoodlandShape.Form.BROADLEAF, true),
      ALPINE_CLEAN(CleanConiferShape.Form.ALPINE),
      BRANCHED_CLEAN(CleanConiferShape.Form.BRANCHED),
      DENSE_CLEAN(CleanConiferShape.Form.DENSE),
      YOUNG_CLEAN(CleanConiferShape.Form.YOUNG),
      TOWER_CLEAN(CleanConiferShape.Form.TOWER),
      WIND_CLEAN(CleanConiferShape.Form.WIND),
      SLOPE_CLEAN(CleanConiferShape.Form.SLOPE),
      RIDGE_PINE_FIELD(SilvaShape.Form.RIDGE_PINE),
      OPEN_PINE_FIELD(SilvaShape.Form.OPEN_PINE),
      CROWNED_PINE_FIELD(SilvaShape.Form.CROWNED_PINE),
      VILLAGE_PINE_FIELD(SilvaShape.Form.VILLAGE_PINE),
      BIRCH_FIELD(SilvaShape.Form.BIRCH),
      BENT_BIRCH_FIELD(SilvaShape.Form.BENT_BIRCH),
      ASPEN_FIELD(SilvaShape.Form.ASPEN),
      POPLAR_FIELD(SilvaShape.Form.POPLAR),
      LARCH_FIELD(SilvaShape.Form.LARCH),
      GOLD_LARCH_FIELD(SilvaShape.Form.GOLD_LARCH),
      OAK_FIELD(SilvaShape.Form.OAK),
      MAPLE_FIELD(SilvaShape.Form.MAPLE);

      private final WoodlandShape.Form form;
      private final String id;
      private final boolean botanic;
      private final CleanConiferShape.Form clean;

      private final SilvaShape.Form field;

      Style(SilvaShape.Form field) {
         this.form = null;
         this.botanic = false;
         this.clean = null;
         this.field = field;
         this.id = this.name().toLowerCase(Locale.ROOT);
      }

      Style(CleanConiferShape.Form clean) {
         this.field = null;
         this.form = null;
         this.botanic = false;
         this.clean = clean;
         this.id = this.name().toLowerCase(Locale.ROOT);
      }

      Style(WoodlandShape.Form form) { this(form, false); }

      Style(WoodlandShape.Form form, boolean botanic) {
         this.field = null;
         this.form = form;
         this.botanic = botanic;
         this.clean = null;
         this.id = this.name().toLowerCase(Locale.ROOT);
      }

      @Override
      public String getSerializedName() {
         return id;
      }
   }
}
