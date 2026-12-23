package dev.terraalpina.minecraft.tree;

import dev.terraalpina.terrain.MathCompat;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.LevelSimulatedReader;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.TreeFeature;
import net.minecraft.world.level.levelgen.feature.configurations.TreeConfiguration;
import net.minecraft.world.level.levelgen.feature.foliageplacers.FoliagePlacer.FoliageAttachment;
import net.minecraft.world.level.levelgen.feature.trunkplacers.TrunkPlacer;
import net.minecraft.world.level.levelgen.feature.trunkplacers.TrunkPlacerType;

final class CanopyTrunk extends TrunkPlacer {
   static final int BROADLEAF_FLAG = 10;
   static final int BIRCH_CLOUD_FLAG = 30;
   static final int PINE_CLOUD_FLAG = 40;
   static final int POPLAR_GOLD_FLAG = 50;
   static final int POPLAR_CRIMSON_FLAG = 60;
   static final int ASPEN_GREEN_FLAG = 70;
   static final int ASPEN_GOLD_FLAG = 75;
   static final int MAPLE_CRIMSON_FLAG = 80;
   static final int MAPLE_AMBER_FLAG = 85;
   static final int MAPLE_TURNING_FLAG = 90;
   static final int SPRUCE_PACK_FLAG = 100;
   static final int SPRUCE_PRO_FLAG = 200;
   static final int LARCH_WHOLE_FLAG = 300;

   private static final double GOLDEN_ANGLE = 2.399963229728653;

   static final Codec<CanopyTrunk> CODEC = RecordCodecBuilder.create(
      instance -> trunkPlacerParts(instance)
         .and(StringRepresentable.fromEnum(CanopyTrunk.Form::values).fieldOf("form").forGetter(placer -> placer.form))
         .apply(instance, CanopyTrunk::new)
   );
   private final CanopyTrunk.Form form;

   CanopyTrunk(int baseHeight, int heightRandA, int heightRandB, CanopyTrunk.Form form) {
      super(baseHeight, heightRandA, heightRandB);
      this.form = form;
   }

   protected TrunkPlacerType<?> type() {
      return AlpineTreeTypes.CANOPY_TRUNK;
   }

   public List<FoliageAttachment> placeTrunk(
      LevelSimulatedReader level, BiConsumer<BlockPos, BlockState> blocks, RandomSource random, int height, BlockPos base, TreeConfiguration feature
   ) {
      setDirtAt(level, blocks, random, base.below(), feature);
      return switch (this.form) {
         case CHERRY -> new CherryBranches(base, pos -> this.placeLog(level, blocks, random, pos, feature), blocks).grow(level, random, height);
         case BIRCH -> this.placeBirch(level, blocks, random, height, base, feature);
         case POPLAR -> this.placePoplar(level, blocks, random, height, base, feature);
         case OAK -> this.placeOak(level, blocks, random, height, base, feature);
         case ASPEN -> this.placeAspen(level, blocks, random, height, base, feature);
         case MAPLE -> this.placeMaple(level, blocks, random, height, base, feature);
         case SPRUCE -> this.placeSpruce(level, blocks, random, height, base, feature, false);
         case TOWER_SPRUCE -> this.placeSpruce(level, blocks, random, height, base, feature, true);
         case LARCH -> this.placeLarch(level, blocks, random, height, base, feature);
         case PINE -> this.placePine(level, blocks, random, height, base, feature);
         case WIND -> this.placeWindswept(level, blocks, random, height, base, feature);
      };
   }

   // =========================================================================
   // 1. BIRCH — Realistic European Silver Birch (Betula pendula / Берёза повислая)
   // Tall slender stark-white birch_wood trunks with subtle dark root scar (pale_oak_wood),
   // graceful arching branches, birch_fence pendulous twigs, and cascading weeping curtains!
   //   0 (40%): Tall Graceful Weeping Silver Birch (gentle natural curve, cascading teardrop fountain!)
   //   1 (35%): Twin-Stem Leaning Birch Pair (two slender white shafts arching apart in a romantic V!)
   //   2 (25%): Tall Slender Woodland Silver Birch (straight sunlit shaft, narrow airy weeping crown)
   // =========================================================================
   private List<FoliageAttachment> placeBirch(
      LevelSimulatedReader level, BiConsumer<BlockPos, BlockState> blocks, RandomSource random, int height, BlockPos base, TreeConfiguration feature
   ) {
      ArrayList<FoliageAttachment> foliage = new ArrayList<>();
      BlockState whiteBark = Blocks.BIRCH_WOOD.defaultBlockState();
      BlockState darkFoot = Blocks.ACACIA_WOOD.defaultBlockState();
      BlockState birchFence = Blocks.BIRCH_FENCE.defaultBlockState();

      int h = MathCompat.clamp(height, 15, 25);
      int roll = random.nextInt(100);
      int archetype = roll < 40 ? 0 : (roll < 75 ? 1 : 2);
      double phase = random.nextDouble() * Math.PI * 2.0;

      if (archetype == 0) {
         // ARCHETYPE 0: TALL GRACEFUL WEEPING SILVER BIRCH (Плакучая берёза)
         int bareH = Math.max(7, (int)Math.round(h * (0.40 + random.nextDouble() * 0.06)));
         int crownH = Math.max(8, h - bareH);
         Direction leanDir = Direction.getNearest(Math.cos(phase), 0.0, Math.sin(phase));
         Direction footA = Direction.from2DDataValue(random.nextInt(4));
         // Grounded root flare with subtle dark cracked birch base scar
         this.anchorCustomRoot(level, blocks, base.relative(footA), darkFoot);
         this.anchorCustomRoot(level, blocks, base.relative(footA.getClockWise()), whiteBark);
         if (h >= 20) {
            this.anchorCustomRoot(level, blocks, base.relative(footA.getOpposite()), darkFoot);
         }

         int bend1 = Math.max(4, (int)Math.round(h * 0.34));
         int bend2 = h >= 20 ? (int)Math.round(h * 0.66) : -1;
         BlockPos cursor = base;
         for (int y = 0; y < h; y++) {
            BlockState bark = (y == 0 && random.nextFloat() < 0.65F) ? darkFoot : whiteBark;
            this.placeBlock(level, blocks, cursor, bark);
            if (y == bend1 || y == bend2) {
               BlockPos shift = cursor.relative(leanDir);
               if (this.placeBlock(level, blocks, shift, whiteBark)) {
                  cursor = shift;
               }
            }
            // Graceful arching white branches fanning up-and-outward in a weeping teardrop fountain
            if (y >= bareH && y < h - 2 && (y - bareH) % 2 == 0) {
               double t = (double)(y - bareH) / Math.max(1, crownH);
               // Classic silver birch silhouette: widest around lower-mid crown (t ~ 0.25-0.50), delicate pointed crest
               double env = Math.sin(MathCompat.clamp(0.22 + t * 0.76, 0.0, 1.0) * Math.PI);
               int arms = t < 0.68 ? 2 : 1;
               for (int a = 0; a < arms; a++) {
                  double ang = phase + y * GOLDEN_ANGLE + a * (Math.PI * 0.96 + (random.nextDouble() - 0.5) * 0.35);
                  double reach = Math.max(1.5, (1.6 + 2.5 * env) * (0.86 + random.nextDouble() * 0.28));
                  int rise = t > 0.55 ? 3 : 2;
                  BlockPos tip = this.diagonalCustomBranch(level, blocks, cursor, ang, reach, rise, whiteBark);
                  // Pendulous drooping birch_fence whip twig at outer branch tip!
                  if (reach >= 2.6 && random.nextFloat() < 0.65F) {
                     this.placeFence(level, blocks, tip.below(), birchFence);
                  }
                  int rad = (t < 0.65 && env > 0.58) ? 3 : 2;
                  foliage.add(new FoliageAttachment(tip, BIRCH_CLOUD_FLAG + rad, false));
               }
            }
            cursor = cursor.above();
         }
         // Delicate tapering silver birch crown crest
         foliage.add(new FoliageAttachment(cursor.below(), BIRCH_CLOUD_FLAG + 2, false));
         foliage.add(new FoliageAttachment(cursor.above(1), BIRCH_CLOUD_FLAG + 1, false));
      } else if (archetype == 1) {
         // ARCHETYPE 1: TWIN-STEM LEANING SILVER BIRCH PAIR (Двуствольная берёза)
         // Two slender pure-white shafts gracefully curving apart from a shared root base!
         int d0 = random.nextInt(4);
         Direction outA = Direction.from2DDataValue(d0);
         Direction outB = outA.getOpposite();
         BlockPos baseA = base;
         BlockPos baseB = base.relative(outB);
         this.anchorCustomRoot(level, blocks, base.relative(outA), darkFoot);
         boolean hasSecond = this.anchorCustomRoot(level, blocks, baseB, darkFoot);
         this.anchorCustomRoot(level, blocks, base.relative(outA.getClockWise()), whiteBark);

         int stems = hasSecond ? 2 : 1;
         for (int s = 0; s < stems; s++) {
            BlockPos stemBase = s == 0 ? baseA : baseB;
            Direction sway = s == 0 ? outA : outB;
            double stemAng = Math.atan2(sway.getStepZ(), sway.getStepX());
            int sh = s == 0 ? MathCompat.clamp(h + 1, 18, 24) : Math.max(13, h - 3 - random.nextInt(3));
            int bareH = Math.max(7, (int)Math.round(sh * 0.48));
            int crownH = Math.max(7, sh - bareH);
            int sway1 = Math.max(3, (int)Math.round(sh * 0.24));
            int sway2 = Math.max(sway1 + 3, (int)Math.round(sh * 0.56));
            BlockPos cursor = stemBase;

            for (int y = 0; y < sh; y++) {
               BlockState bark = (y == 0) ? darkFoot : whiteBark;
               this.placeBlock(level, blocks, cursor, bark);
               if (y == sway1 || y == sway2) {
                  BlockPos shift = cursor.relative(sway);
                  if (this.placeBlock(level, blocks, shift, whiteBark)) {
                     cursor = shift;
                  }
               }
               if (y >= bareH && y < sh - 2 && (y - bareH) % 2 == 0) {
                  double t = (double)(y - bareH) / Math.max(1, crownH);
                  double env = Math.sin(MathCompat.clamp(0.20 + t * 0.78, 0.0, 1.0) * Math.PI);
                  // Fan outward away from sibling trunk so the clean white V-fork stays clearly visible!
                  double ang = stemAng + (y % 4 == 0 ? 0.52 : -0.52) + (random.nextDouble() - 0.5) * 0.35;
                  double reach = Math.max(1.4, (1.4 + 2.0 * env) * (0.85 + random.nextDouble() * 0.28));
                  BlockPos tip = this.diagonalCustomBranch(level, blocks, cursor, ang, reach, t > 0.45 ? 3 : 2, whiteBark);
                  if (reach >= 2.4 && random.nextFloat() < 0.60F) {
                     this.placeFence(level, blocks, tip.below(), birchFence);
                  }
                  int rad = (t > 0.15 && t < 0.65) ? 2 : 1;
                  foliage.add(new FoliageAttachment(tip, BIRCH_CLOUD_FLAG + rad, false));
                  if (s == 0 && t > 0.35 && t < 0.78) {
                     BlockPos inner = this.diagonalCustomBranch(level, blocks, cursor, ang + Math.PI * 0.85, reach * 0.72, 2, whiteBark);
                     foliage.add(new FoliageAttachment(inner, BIRCH_CLOUD_FLAG + 2, false));
                  }
               }
               cursor = cursor.above();
            }
            foliage.add(new FoliageAttachment(cursor.below(), BIRCH_CLOUD_FLAG + 2, false));
            foliage.add(new FoliageAttachment(cursor.above(1), BIRCH_CLOUD_FLAG + 1, false));
            if (s == 0) {
               foliage.add(new FoliageAttachment(cursor.above(3), BIRCH_CLOUD_FLAG + 1, false));
            }
         }
      } else {
         // ARCHETYPE 2: TALL SLENDER WOODLAND SILVER BIRCH (Стройная лесная берёза)
         int bareH = Math.max(7, (int)Math.round(h * (0.45 + random.nextDouble() * 0.07)));
         int crownH = Math.max(7, h - bareH);
         Direction footA = Direction.from2DDataValue(random.nextInt(4));
         this.anchorCustomRoot(level, blocks, base.relative(footA), darkFoot);
         this.anchorCustomRoot(level, blocks, base.relative(footA.getOpposite()), whiteBark);

         BlockPos cursor = base;
         int lowWeepY = Math.max(5, bareH - 2);
         for (int y = 0; y < h; y++) {
            this.placeBlock(level, blocks, cursor, y == 0 ? darkFoot : whiteBark);
            if (y == lowWeepY && h >= 17) {
               // Charming detached lower weeping bough giving organic woodland realism
               BlockPos lowTip = this.diagonalCustomBranch(level, blocks, cursor, phase + Math.PI, 2.5, 1, whiteBark);
               this.placeFence(level, blocks, lowTip.below(), birchFence);
               foliage.add(new FoliageAttachment(lowTip, BIRCH_CLOUD_FLAG + 2, false));
            }
            if (y >= bareH && y < h - 2 && (y - bareH) % 2 == 0) {
               double t = (double)(y - bareH) / Math.max(1, crownH);
               double env = Math.sin(MathCompat.clamp(0.18 + t * 0.80, 0.0, 1.0) * Math.PI);
               int arms = t < 0.72 ? 2 : 1;
               for (int a = 0; a < arms; a++) {
                  double ang = phase + y * GOLDEN_ANGLE + a * Math.PI + (random.nextDouble() - 0.5) * 0.4;
                  double reach = Math.max(1.3, (1.4 + 1.9 * env) * (0.85 + random.nextDouble() * 0.30));
                  BlockPos tip = this.diagonalCustomBranch(level, blocks, cursor, ang, reach, t > 0.5 ? 3 : 2, whiteBark);
                  if (random.nextFloat() < 0.55F) {
                     this.placeFence(level, blocks, tip.below(), birchFence);
                  }
                  foliage.add(new FoliageAttachment(tip, BIRCH_CLOUD_FLAG + (t < 0.65 && env > 0.55 ? 2 : 1), false));
               }
            }
            cursor = cursor.above();
         }
         foliage.add(new FoliageAttachment(cursor.below(), BIRCH_CLOUD_FLAG + 2, false));
         foliage.add(new FoliageAttachment(cursor.above(1), BIRCH_CLOUD_FLAG + 1, false));
      }

      return foliage;
   }

   // =========================================================================
   // 2. POPLAR — Reference: Poplar Tree Pack (all 4 archetypes!)
   // 0: Tall slender golden columnar poplar
   // 1: Twin-stem crimson/orange/gold autumn poplar
   // 2: Triple-stem white-bark aspen/poplar cluster with golden umbrella crown
   // 3: Broad spreading fiery autumn maple/poplar
   // =========================================================================
   private List<FoliageAttachment> placePoplar(
      LevelSimulatedReader level, BiConsumer<BlockPos, BlockState> blocks, RandomSource random, int height, BlockPos base, TreeConfiguration feature
   ) {
      ArrayList<FoliageAttachment> foliage = new ArrayList<>();
      int roll = random.nextInt(100);
      int archetype = roll < 30 ? 0 : (roll < 55 ? 1 : (roll < 80 ? 2 : 3));
      double phase = random.nextDouble() * Math.PI * 2.0;

      if (archetype == 0) {
         // Archetype 0: Tall slender golden columnar poplar (top-left of Poplar Pack)
         int h = MathCompat.clamp(height + 2, 14, 21);
         this.anchorRoot(level, blocks, random, feature, base.relative(Direction.from2DDataValue(random.nextInt(4))));
         int clearY = Math.max(4, (int)(h * 0.28));
         BlockPos cursor = base;
         for (int y = 0; y < h; y++) {
            this.placeLog(level, blocks, random, cursor, feature);
            if (y >= clearY && y < h - 1 && (y - clearY) % 2 == 0) {
               double t = (double)(y - clearY) / Math.max(1, h - clearY);
               double angle = phase + y * GOLDEN_ANGLE;
               double reach = t < 0.72 ? (2.2 + random.nextDouble() * 1.1) : 1.4;
               BlockPos tip = this.diagonalBranch(level, blocks, random, feature, cursor, angle, reach, 1, false);
               int rad = (t > 0.12 && t < 0.72) ? 3 : 2;
               foliage.add(new FoliageAttachment(tip, POPLAR_GOLD_FLAG + rad, false));
               if (t > 0.18 && t < 0.65) {
                  BlockPos opp = this.diagonalBranch(level, blocks, random, feature, cursor, angle + Math.PI, reach * 0.8, 1, false);
                  foliage.add(new FoliageAttachment(opp, POPLAR_GOLD_FLAG + 2, false));
               }
            }
            cursor = cursor.above();
         }
         foliage.add(new FoliageAttachment(cursor.below(), POPLAR_GOLD_FLAG + 2, false));
      } else if (archetype == 1) {
         // Archetype 1: Twin-stem crimson-orange-gold poplar (top-right of Poplar Pack)
         int h = MathCompat.clamp(height + 1, 14, 20);
         Direction split = Direction.from2DDataValue(random.nextInt(4));
         BlockPos[] bases = {base, base.relative(split)};
         this.anchorRoot(level, blocks, random, feature, bases[1]);
         this.anchorRoot(level, blocks, random, feature, base.relative(split.getOpposite()));

         for (int s = 0; s < 2; s++) {
            int sh = s == 0 ? h : h - 1 - random.nextInt(2);
            Direction out = s == 0 ? split.getOpposite() : split;
            BlockPos cursor = bases[s];
            int clearY = Math.max(4, (int)(sh * 0.26));
            int splayY = Math.max(3, (int)(sh * 0.32));
            for (int y = 0; y < sh; y++) {
               this.placeLog(level, blocks, random, cursor, feature);
               if (y == splayY) {
                  BlockPos shifted = cursor.relative(out);
                  if (this.placeLog(level, blocks, random, shifted, feature)) {
                     cursor = shifted;
                  }
               }
               if (y >= clearY && y < sh - 1 && (y - clearY) % 3 == 0) {
                  double t = (double)(y - clearY) / Math.max(1, sh - clearY);
                  double angle = phase + (s * Math.PI) + y * 1.4;
                  BlockPos tip = this.diagonalBranch(level, blocks, random, feature, cursor, angle, 2.5 + random.nextDouble(), 1, false);
                  int rad = (t < 0.68) ? 3 : 2;
                  foliage.add(new FoliageAttachment(tip, POPLAR_CRIMSON_FLAG + rad, false));
               }
               cursor = cursor.above();
            }
            foliage.add(new FoliageAttachment(cursor.below(), POPLAR_CRIMSON_FLAG + 3, false));
         }
      } else if (archetype == 2) {
         // Archetype 2: Triple-stem white-bark aspen/poplar cluster (Poplar Pack bottom-right — cleanly separated slender white stems!)
         int h = MathCompat.clamp(height + 1, 15, 20);
         BlockState whiteBark = Blocks.BIRCH_WOOD.defaultBlockState();
         BlockState footBark = Blocks.ACACIA_WOOD.defaultBlockState();
         int startDir = random.nextInt(4);
         Direction d1 = Direction.from2DDataValue(startDir);
         Direction d2 = Direction.from2DDataValue((startDir + 1) & 3);
         // Spaced 2 blocks apart so all 3 slender white trunks stay distinctly separated with crisp air gaps!
         BlockPos[] stems = {
            base,
            base.relative(d1, 2),
            base.relative(d2, 2)
         };

         for (int s = 0; s < 3; s++) {
            BlockPos stemBase = stems[s];
            if (s > 0 && !this.anchorCustomRoot(level, blocks, stemBase, footBark)) {
               continue;
            }
            int sh = s == 0 ? h : (s == 1 ? h - 2 - random.nextInt(2) : h - 4 - random.nextInt(2));
            double outAngle = phase + s * (Math.PI * 2.0 / 3.0);
            Direction outDir = Direction.getNearest(Math.cos(outAngle), 0.0, Math.sin(outAngle));
            BlockPos cursor = stemBase;
            int splay1 = Math.max(3, (int)(sh * 0.34));
            int bareH = Math.max(6, (int)(sh * 0.42));

            for (int y = 0; y < sh; y++) {
               this.placeBlock(level, blocks, cursor, y == 0 ? footBark : whiteBark);
               if (s > 0 && y == splay1 && y < sh - 3) {
                  BlockPos next = cursor.relative(outDir);
                  if (this.placeBlock(level, blocks, next, whiteBark)) {
                     cursor = next;
                  }
               }
               if (y >= bareH && y < sh - 2 && (y - bareH) % 3 == 0) {
                  double t = (double)(y - bareH) / Math.max(1, sh - bareH);
                  double bAng = outAngle + (y % 2 == 0 ? 0.45 : -0.45);
                  double reach = (t < 0.6 ? 2.8 : 2.0) + random.nextDouble() * 0.6;
                  BlockPos tip = this.diagonalCustomBranch(level, blocks, cursor, bAng, reach, 1, whiteBark);
                  foliage.add(new FoliageAttachment(tip.above(1), POPLAR_GOLD_FLAG + 2, false));
               }
               cursor = cursor.above();
            }
            foliage.add(new FoliageAttachment(cursor.below(), POPLAR_GOLD_FLAG + 2, false));
         }
         foliage.add(new FoliageAttachment(base.above(h + 1), POPLAR_GOLD_FLAG + 2, false));
      } else {
         // Archetype 3: Broad spreading fiery autumn maple/poplar (bottom-left of Poplar Pack)
         int h = MathCompat.clamp(height - 2, 10, 14);
         for (int i = 0; i < 4; i++) {
            Direction d = Direction.from2DDataValue(i);
            if (this.anchorRoot(level, blocks, random, feature, base.relative(d))) {
               this.placeLog(level, blocks, random, base.relative(d).above(), feature);
            }
         }
         int splitY = Math.max(3, h / 3);
         BlockPos cursor = base;
         for (int y = 0; y < h - 1; y++) {
            this.placeLog(level, blocks, random, cursor, feature);
            if (y < splitY) {
               this.placeLog(level, blocks, random, cursor.east(), feature);
            }
            cursor = cursor.above();
         }
         BlockPos splitPos = base.above(splitY);
         int arms = 5;
         for (int i = 0; i < arms; i++) {
            double angle = phase + i * (Math.PI * 2.0 / arms) + (random.nextDouble() - 0.5) * 0.32;
            double reach = 4.2 + random.nextDouble() * 1.8;
            int rise = 2 + random.nextInt(3);
            BlockPos tip = this.diagonalBranch(level, blocks, random, feature, splitPos, angle, reach, rise, false);
            foliage.add(new FoliageAttachment(tip, POPLAR_CRIMSON_FLAG + 3, false));
         }
         foliage.add(new FoliageAttachment(cursor, POPLAR_CRIMSON_FLAG + 4, false));
      }

      return foliage;
   }

   // =========================================================================
   // 3. OAK — Classic Spreading English / Alpine Oak (width >= height, gnarled roots,
   //    short powerful trunk, crooked sprawling boughs clearly visible under billowing
   //    separated oak domes) + neat compact village oaks for height < 12.
   //    3 distinct meadow oak archetypes:
   //      0 (50%): Wide Spreading Field Oak (short sturdy trunk, iconic low lateral limb)
   //      1 (30%): Stately Tall Woodland Oak (vaulted cathedral limbs, towering multi-dome)
   //      2 (20%): Ancient Gnarled Leaning Oak (sweeping trunk, asymmetric outstretched boughs)
   // =========================================================================
   private List<FoliageAttachment> placeOak(
      LevelSimulatedReader level, BiConsumer<BlockPos, BlockState> blocks, RandomSource random, int height, BlockPos base, TreeConfiguration feature
   ) {
      ArrayList<FoliageAttachment> foliage = new ArrayList<>();
      boolean isGrand = height >= 12;

      if (!isGrand) {
         // Charming, lush compact English village oak / acacia (mini dome cousin of meadow_oak!)
         double phase = random.nextDouble() * Math.PI * 2.0;
         Direction lean = Direction.from2DDataValue(random.nextInt(4));
         BlockPos cursor = base;
         BlockState fence = null;
         int h = MathCompat.clamp(height, 9, 11);
         int splitY = Math.max(3, (int)Math.round(h * 0.40));
         // Grounded 3-way roots + 1 trunk buttress so it never looks like a toothpick
         for (int i = 0; i < 3; i++) {
            Direction d = Direction.from2DDataValue((lean.get2DDataValue() + i) & 3);
            if (this.anchorRoot(level, blocks, random, feature, base.relative(d)) && i == 0) {
               this.placeLog(level, blocks, random, base.relative(d).above(), feature);
            }
         }
         BlockPos splitPos = base.above(splitY);
         for (int y = 0; y < h - 2; y++) {
            this.placeLog(level, blocks, random, cursor, feature);
            if (y == 0) {
               fence = fenceFor(level, base);
            }
            if (y == splitY - 1) {
               BlockPos shift = cursor.relative(lean);
               if (this.placeLog(level, blocks, random, shift, feature)) {
                  cursor = shift;
               }
            }
            if (y == splitY) {
               splitPos = cursor;
            }
            cursor = cursor.above();
         }
         // 4 asymmetric spreading boughs + 2 ascending central crown arms for a lush rounded mini oak dome!
         for (int i = 0; i < 4; i++) {
            double angle = phase + i * (Math.PI * 2.0 / 4.0) + (random.nextDouble() - 0.5) * 0.35;
            double reach = (i == 0 ? 3.5 : 2.8) + random.nextDouble() * 0.6;
            int rise = i == 0 ? 2 : (2 + (i % 2));
            BlockPos origin = i % 2 == 0 ? splitPos : splitPos.above(1);
            BlockPos tip = this.diagonalBranch(level, blocks, random, feature, origin, angle, reach, rise, false);
            if (fence != null && random.nextFloat() < 0.60F) {
               this.placeFence(level, blocks, tip.below(), fence);
            }
            foliage.add(new FoliageAttachment(tip.above(1), BROADLEAF_FLAG + 2, false));
         }
         BlockPos crownA = this.diagonalBranch(level, blocks, random, feature, cursor.below(1), phase + 0.7, 1.8, 3, false);
         BlockPos crownB = this.diagonalBranch(level, blocks, random, feature, cursor.below(1), phase + 3.8, 1.8, 3, false);
         foliage.add(new FoliageAttachment(crownA.above(1), BROADLEAF_FLAG + 2, false));
         foliage.add(new FoliageAttachment(crownB.above(1), BROADLEAF_FLAG + 2, false));
         foliage.add(new FoliageAttachment(cursor.above(3), BROADLEAF_FLAG + 2, false));
         return foliage;
      }

      // GRAND SPREADING ALPINE / ENGLISH OAK
      BlockState oakBark = Blocks.OAK_WOOD.defaultBlockState();
      BlockState strippedOak = Blocks.STRIPPED_OAK_WOOD.defaultBlockState();
      BlockState oakFence = Blocks.OAK_FENCE.defaultBlockState();

      int roll = random.nextInt(100);
      int archetype = roll < 50 ? 0 : (roll < 80 ? 1 : 2);
      int h = archetype == 1 ? MathCompat.clamp(height + 1, 14, 19) : MathCompat.clamp(height, 12, 16);
      double phase = random.nextDouble() * Math.PI * 2.0;
      Direction leanDir = Direction.getNearest(Math.cos(phase), 0.0, Math.sin(phase));
      Direction sideDir = leanDir.getClockWise();

      // Massive sprawling gnarled buttress roots gripping the meadow floor
      int rootStart = random.nextInt(4);
      for (int i = 0; i < 4; i++) {
         Direction d = Direction.from2DDataValue((rootStart + i) & 3);
         boolean extraLong = (archetype == 2 && d == leanDir.getOpposite()) || i < 2;
         BlockPos r1 = base.relative(d);
         if (this.anchorTexturedRoot(level, blocks, random, r1, oakBark, strippedOak, 0.10F)) {
            this.placeTexturedBlock(level, blocks, random, r1.above(), oakBark, strippedOak, 0.10F);
            if (extraLong || i < 3) {
               this.placeTexturedBlock(level, blocks, random, r1.above(2), oakBark, strippedOak, 0.10F);
            }
            BlockPos r2 = r1.relative(d);
            if (this.anchorTexturedRoot(level, blocks, random, r2, oakBark, strippedOak, 0.10F)) {
               if (extraLong) {
                  this.placeTexturedBlock(level, blocks, random, r2.above(), oakBark, strippedOak, 0.10F);
                  this.anchorTexturedRoot(level, blocks, random, r2.relative(d), oakBark, strippedOak, 0.10F);
               }
            }
         }
      }
      // Diagonal root shoulders for organic non-square cross-section
      this.anchorTexturedRoot(level, blocks, random, base.relative(leanDir).relative(sideDir), oakBark, strippedOak, 0.10F);
      this.anchorTexturedRoot(level, blocks, random, base.relative(leanDir.getOpposite()).relative(sideDir.getOpposite()), oakBark, strippedOak, 0.10F);
      this.placeTexturedBlock(level, blocks, random, base.relative(leanDir).relative(sideDir).above(), oakBark, strippedOak, 0.10F);

      int splitY = archetype == 1
         ? MathCompat.clamp((int)Math.round(h * 0.40), 6, 8)
         : MathCompat.clamp((int)Math.round(h * 0.35), 5, 6);
      int trunkTopY = splitY + (archetype == 1 ? 4 : 3);
      BlockPos cursor = base;
      BlockPos splitPos = base.above(splitY);
      BlockPos lowPos = base.above(Math.max(4, splitY - 1));

      for (int y = 0; y < trunkTopY; y++) {
         this.placeTexturedBlock(level, blocks, random, cursor, oakBark, strippedOak, 0.10F);
         // Thick gnarled lower trunk tapering organically into the main fork
         if (y < splitY) {
            this.placeTexturedBlock(level, blocks, random, cursor.relative(sideDir), oakBark, strippedOak, 0.10F);
            if (y < splitY - 1) {
               this.placeTexturedBlock(level, blocks, random, cursor.relative(leanDir.getOpposite()), oakBark, strippedOak, 0.10F);
            }
            if (y < Math.max(2, splitY - 2)) {
               this.placeTexturedBlock(level, blocks, random, cursor.relative(sideDir).relative(leanDir.getOpposite()), oakBark, strippedOak, 0.10F);
            }
         }
         // Natural organic trunk sweep (stronger in Archetype 2 Ancient Gnarled Leaning Oak)
         boolean shouldBend = (archetype == 2 && (y == 2 || y == splitY - 1))
            || (archetype != 2 && y == Math.max(2, splitY / 2));
         if (shouldBend) {
            BlockPos shift = cursor.relative(leanDir);
            if (this.placeTexturedBlock(level, blocks, random, shift, oakBark, strippedOak, 0.10F)) {
               cursor = shift;
            }
         }
         if (y == Math.max(4, splitY - 1)) {
            lowPos = cursor;
         }
         if (y == splitY) {
            splitPos = cursor;
         }
         cursor = cursor.above();
      }

      // Iconic low sprawling side limb (classic open-field oak character!)
      if (archetype == 0 || archetype == 2) {
         double lowAngle = phase + (archetype == 2 ? 0.35 : (random.nextBoolean() ? 1.75 : -1.75));
         double lowReach = archetype == 2 ? (5.4 + random.nextDouble() * 0.8) : (4.8 + random.nextDouble() * 0.8);
         BlockPos lowTip = this.crookedBranch(
            level, blocks, random, lowPos, lowAngle, lowReach, 2,
            (random.nextBoolean() ? 0.30 : -0.30), 1, true, oakBark, strippedOak, 0.10F
         );
         this.placeFence(level, blocks, lowTip.below(), oakFence);
         foliage.add(new FoliageAttachment(lowTip.above(1), BROADLEAF_FLAG + 2, false));
         BlockPos lowMid = new BlockPos((lowPos.getX() + lowTip.getX()) / 2, (lowPos.getY() + lowTip.getY()) / 2 + 1, (lowPos.getZ() + lowTip.getZ()) / 2);
         BlockPos lowFork = this.crookedBranch(
            level, blocks, random, lowMid, lowAngle + 0.55, 2.3, 2, 0.15, 0, false, oakBark, strippedOak, 0.10F
         );
         foliage.add(new FoliageAttachment(lowFork.above(1), BROADLEAF_FLAG + 2, false));
      } else {
         double accentAng = phase + 2.1;
         BlockPos accentTip = this.crookedBranch(
            level, blocks, random, lowPos, accentAng, 4.4 + random.nextDouble() * 0.7, 2, 0.25, 1, true, oakBark, strippedOak, 0.10F
         );
         this.placeFence(level, blocks, accentTip.below(), oakFence);
         foliage.add(new FoliageAttachment(accentTip.above(1), BROADLEAF_FLAG + 2, false));
      }

      // 5 bold crooked spreading primary oak limbs with fractal midpoint forks + visible oak_fence twigs
      int limbs = archetype == 1 ? 4 : 5;
      for (int i = 0; i < limbs; i++) {
         double ang = phase + i * (Math.PI * 2.0 / limbs) + (random.nextDouble() - 0.5) * 0.30;
         double leanBonus = archetype == 2 ? (0.75 * Math.cos(ang - phase)) : 0.0;
         double reach = MathCompat.clamp((archetype == 1 ? 4.5 : 4.8) + leanBonus + random.nextDouble() * 1.0, 3.6, 6.0);
         int rise = archetype == 1 ? (4 + random.nextInt(2)) : (3 + random.nextInt(2));
         double bend = (i % 2 == 0 ? 1.0 : -1.0) * (0.22 + random.nextDouble() * 0.18);
         BlockPos origin = (i % 2 == 0) ? splitPos.above(1) : cursor.below(1);

         BlockPos tip = this.crookedBranch(
            level, blocks, random, origin, ang, reach, rise, bend, 1, true, oakBark, strippedOak, 0.10F
         );
         this.placeFence(level, blocks, tip.below(), oakFence);
         if (random.nextFloat() < 0.60F) {
            Direction twigDir = Direction.getNearest(Math.cos(ang), 0.0, Math.sin(ang));
            this.placeFence(level, blocks, tip.relative(twigDir), oakFence);
         }
         foliage.add(new FoliageAttachment(tip.above(1), BROADLEAF_FLAG + (reach >= 4.9 ? 3 : 2), false));

         // Fractal secondary fork diverging upward from limb midpoint (adds classic billowing oak dome volume!)
         BlockPos mid = new BlockPos(
            (origin.getX() + tip.getX()) / 2,
            (origin.getY() + tip.getY()) / 2 + 1,
            (origin.getZ() + tip.getZ()) / 2
         );
         double forkAng = ang + (i % 2 == 0 ? -0.62 : 0.62);
         BlockPos forkTip = this.crookedBranch(
            level, blocks, random, mid, forkAng, 2.3 + random.nextDouble() * 0.6, 3, 0.16, 1, false, oakBark, strippedOak, 0.10F
         );
         if (random.nextFloat() < 0.45F) {
            this.placeFence(level, blocks, forkTip.below(), oakFence);
         }
         foliage.add(new FoliageAttachment(forkTip.above(1), BROADLEAF_FLAG + 2, false));
      }

      // Lush vaulted rounded-dome oak summit (3 ascending crown arms so oak forms a grand rounded dome, NEVER a flat dish!)
      for (int c = 0; c < 3; c++) {
         double cAng = phase + 0.6 + c * (Math.PI * 2.0 / 3.0);
         BlockPos cTip = this.crookedBranch(
            level, blocks, random, cursor.below(1), cAng, 2.6 + random.nextDouble() * 0.6, 4 + (c == 0 ? 1 : 0),
            (c % 2 == 0 ? 0.20 : -0.20), 1, false, oakBark, strippedOak, 0.10F
         );
         foliage.add(new FoliageAttachment(cTip.above(1), BROADLEAF_FLAG + 3, false));
      }
      foliage.add(new FoliageAttachment(cursor.above(archetype == 1 ? 6 : 5), BROADLEAF_FLAG + 3, false));
      return foliage;
   }

   // =========================================================================
   // 3B. ASPEN — Quaking / Eurasian Aspen (Осина, Populus tremula / tremuloides)
   // Dark rough furrowed foot collar (pale_oak_wood) -> sleek pale poplar_wood shaft,
   // bare slender lower 42-50%, steep acute upward branches & shimmering narrow teardrop crown!
   //   55% Clonal multi-stem cluster (2-3 staggered slender trunks from shared roots)
   //   45% Tall graceful solo trembling aspen pillar
   // =========================================================================
   private List<FoliageAttachment> placeAspen(
      LevelSimulatedReader level, BiConsumer<BlockPos, BlockState> blocks, RandomSource random, int height, BlockPos base, TreeConfiguration feature
   ) {
      ArrayList<FoliageAttachment> foliage = new ArrayList<>();
      BlockState footBark = Blocks.ACACIA_WOOD.defaultBlockState();
      BlockState stemBark = Blocks.BIRCH_WOOD.defaultBlockState();
      BlockState aspenFence = Blocks.BIRCH_FENCE.defaultBlockState();

      // Whole clonal stand shares the same seasonal coloration (58% sunlit green-gold, 42% golden flame!)
      int leafFlag = random.nextFloat() < 0.58F ? ASPEN_GREEN_FLAG : ASPEN_GOLD_FLAG;
      double phase = random.nextDouble() * Math.PI * 2.0;
      boolean clonalCluster = random.nextFloat() < 0.55F;

      if (clonalCluster) {
         int h = MathCompat.clamp(height, 15, 21);
         int stemCount = random.nextFloat() < 0.62F ? 3 : 2;
         int dir0 = random.nextInt(4);
         BlockPos[] origins = new BlockPos[stemCount];
         origins[0] = base;
         Direction d1 = Direction.from2DDataValue(dir0);
         origins[1] = base.relative(d1, 1 + random.nextInt(2));
         if (stemCount == 3) {
            Direction d2 = Direction.from2DDataValue((dir0 + 1 + random.nextInt(2)) & 3);
            origins[2] = base.relative(d2, 1 + random.nextInt(2));
            if (origins[2].equals(origins[1])) {
               origins[2] = base.relative(d1.getClockWise());
            }
         }

         for (int s = 0; s < stemCount; s++) {
            BlockPos stemBase = origins[s];
            if (s > 0 && !this.anchorCustomRoot(level, blocks, stemBase, footBark)) {
               continue;
            }
            int sh = s == 0 ? h : (s == 1 ? Math.max(11, h - 2 - random.nextInt(3)) : Math.max(10, h - 4 - random.nextInt(3)));
            int bareH = Math.max(5, (int)Math.round(sh * (0.42 + random.nextDouble() * 0.08)));
            int crownH = Math.max(6, sh - bareH);
            double outAng = phase + s * (Math.PI * 2.0 / stemCount);
            Direction outDir = Direction.getNearest(Math.cos(outAng), 0.0, Math.sin(outAng));
            int splayY = Math.max(4, (int)Math.round(sh * 0.38));

            BlockPos cursor = stemBase;
            for (int y = 0; y < sh; y++) {
               BlockState bark = (y <= 1 || (y == 2 && random.nextFloat() < 0.45F)) ? footBark : stemBark;
               this.placeBlock(level, blocks, cursor, bark);
               // Subtle outward splay on secondary clonal stems for graceful separation
               if (s > 0 && y == splayY) {
                  BlockPos shift = cursor.relative(outDir);
                  if (this.placeBlock(level, blocks, shift, stemBark)) {
                     cursor = shift;
                  }
               }
               // Steep upward-angled slender aspen twigs along upper half
               if (y >= bareH && y < sh - 2 && (y - bareH) % 2 == 0) {
                  double t = (double)(y - bareH) / Math.max(1, crownH);
                  // Teardrop/flame width envelope: fullest at lower-mid crown, sleek narrow top!
                  double env = Math.sin(MathCompat.clamp(0.18 + t * 0.80, 0.0, 1.0) * Math.PI);
                  double reach = Math.max(1.1, (1.2 + 1.15 * env) * (0.85 + random.nextDouble() * 0.3));
                  int rise = t > 0.55 ? 3 : 2;
                  double ang = outAng + y * GOLDEN_ANGLE;
                  BlockPos tip = this.diagonalCustomBranch(level, blocks, cursor, ang, reach, rise, stemBark);
                  if (random.nextFloat() < 0.45F) {
                     this.placeFence(level, blocks, tip.above(), aspenFence);
                  }
                  int tuftR = (t < 0.65 && env > 0.55) ? 2 : 1;
                  foliage.add(new FoliageAttachment(tip, leafFlag + tuftR, false));
                  if (s == 0 && t > 0.12 && t < 0.62) {
                     BlockPos opp = this.diagonalCustomBranch(level, blocks, cursor, ang + Math.PI, reach * 0.85, 2, stemBark);
                     foliage.add(new FoliageAttachment(opp, leafFlag + 1, false));
                  }
               }
               cursor = cursor.above();
            }
            // Softly pointed shimmering aspen flame crest
            foliage.add(new FoliageAttachment(cursor.below(), leafFlag + 2, false));
            foliage.add(new FoliageAttachment(cursor.above(1), leafFlag + 1, false));
         }
      } else {
         // Tall graceful solo trembling aspen pillar
         int h = MathCompat.clamp(height + 1, 16, 23);
         int bareH = Math.max(7, (int)Math.round(h * (0.44 + random.nextDouble() * 0.06)));
         int crownH = Math.max(8, h - bareH);
         Direction footA = Direction.from2DDataValue(random.nextInt(4));
         this.anchorCustomRoot(level, blocks, base.relative(footA), footBark);
         this.anchorCustomRoot(level, blocks, base.relative(footA.getClockWise()), footBark);

         Direction swayDir = Direction.getNearest(Math.cos(phase), 0.0, Math.sin(phase));
         int swayY = random.nextFloat() < 0.55F ? (int)(h * 0.54) : -1;
         BlockPos cursor = base;

         for (int y = 0; y < h; y++) {
            BlockState bark = (y <= 2 || (y == 3 && random.nextFloat() < 0.40F)) ? footBark : stemBark;
            this.placeBlock(level, blocks, cursor, bark);
            if (y == swayY) {
               BlockPos shift = cursor.relative(swayDir);
               if (this.placeBlock(level, blocks, shift, stemBark)) {
                  cursor = shift;
               }
            }
            // Occasional tiny dry twig stub on lower bare aspen stem
            if (y >= 4 && y < bareH - 2 && random.nextFloat() < 0.14F) {
               this.placeFence(level, blocks, cursor.relative(Direction.from2DDataValue(random.nextInt(4))), aspenFence);
            }
            if (y >= bareH && y < h - 2 && (y - bareH) % 2 == 0) {
               double t = (double)(y - bareH) / Math.max(1, crownH);
               double env = Math.sin(MathCompat.clamp(0.16 + t * 0.82, 0.0, 1.0) * Math.PI);
               int arms = (t < 0.72) ? 2 : 1;
               for (int a = 0; a < arms; a++) {
                  double ang = phase + y * GOLDEN_ANGLE + a * (Math.PI * 0.96 + (random.nextDouble() - 0.5) * 0.35);
                  double reach = Math.max(1.1, (1.35 + 1.45 * env) * (0.84 + random.nextDouble() * 0.32));
                  int rise = t > 0.50 ? 3 : 2;
                  BlockPos tip = this.diagonalCustomBranch(level, blocks, cursor, ang, reach, rise, stemBark);
                  if (random.nextFloat() < 0.40F) {
                     this.placeFence(level, blocks, tip.below(), aspenFence);
                  }
                  int tuftR = (t > 0.08 && t < 0.68 && env > 0.58) ? 2 : 1;
                  foliage.add(new FoliageAttachment(tip, leafFlag + tuftR, false));
               }
            }
            cursor = cursor.above();
         }
         foliage.add(new FoliageAttachment(cursor.below(), leafFlag + 2, false));
         foliage.add(new FoliageAttachment(cursor.above(1), leafFlag + 1, false));
      }

      return foliage;
   }

   // =========================================================================
   // 3C. MAPLE — Sugar Maple / Red Autumn Maple (Клён)
   // Sturdy dark_oak_wood trunk & flared roots, upright 45-55 deg vase-forked limbs +
   // dark_oak_fence inner twigs, full layered rounded-dome fiery canopy!
   //   3 Palettes: 45% Crimson-Scarlet, 35% Golden-Amber Sugar, 20% Turning Green->Red
   //   2 Archetypes: 60% Classic Stately Domed Maple, 40% Spreading Twin-Fork Maple
   // =========================================================================
   private List<FoliageAttachment> placeMaple(
      LevelSimulatedReader level, BiConsumer<BlockPos, BlockState> blocks, RandomSource random, int height, BlockPos base, TreeConfiguration feature
   ) {
      ArrayList<FoliageAttachment> foliage = new ArrayList<>();
      BlockState mapleBark = Blocks.DARK_OAK_WOOD.defaultBlockState();
      BlockState strippedMaple = Blocks.STRIPPED_DARK_OAK_WOOD.defaultBlockState();
      BlockState mapleFence = Blocks.DARK_OAK_FENCE.defaultBlockState();

      int pRoll = random.nextInt(100);
      int mapleFlag = pRoll < 45 ? MAPLE_CRIMSON_FLAG : (pRoll < 78 ? MAPLE_AMBER_FLAG : MAPLE_TURNING_FLAG);
      boolean twinFork = random.nextFloat() < 0.40F;
      int h = twinFork ? MathCompat.clamp(height - 1, 14, 19) : MathCompat.clamp(height, 15, 21);
      double phase = random.nextDouble() * Math.PI * 2.0;
      Direction mainDir = Direction.getNearest(Math.cos(phase), 0.0, Math.sin(phase));

      // Clean flared dark root base (distinctly sleeker & more symmetrical than gnarled oak!)
      for (int i = 0; i < 4; i++) {
         Direction d = Direction.from2DDataValue(i);
         BlockPos r1 = base.relative(d);
         if (this.anchorTexturedRoot(level, blocks, random, r1, mapleBark, strippedMaple, 0.10F)) {
            this.placeTexturedBlock(level, blocks, random, r1.above(), mapleBark, strippedMaple, 0.10F);
            if (i < 2) {
               this.anchorTexturedRoot(level, blocks, random, r1.relative(d), mapleBark, strippedMaple, 0.10F);
            }
         }
      }

      if (!twinFork) {
         // ARCHETYPE 0: Classic Stately Domed Sugar / Red Maple
         int splitY = MathCompat.clamp((int)Math.round(h * 0.34), 5, 7);
         int trunkTopY = splitY + 4;
         BlockPos cursor = base;
         BlockPos splitPos = base.above(splitY);

         for (int y = 0; y < trunkTopY; y++) {
            this.placeTexturedBlock(level, blocks, random, cursor, mapleBark, strippedMaple, 0.12F);
            if (y < splitY - 1) {
               this.placeTexturedBlock(level, blocks, random, cursor.relative(mainDir.getClockWise()), mapleBark, strippedMaple, 0.12F);
            }
            if (y == splitY) {
               splitPos = cursor;
            }
            cursor = cursor.above();
         }

         // 5 strong upright vase limbs ascending at ~45-55 deg into a lush rounded ovoid dome
         int limbs = 5;
         for (int i = 0; i < limbs; i++) {
            double ang = phase + i * (Math.PI * 2.0 / limbs) + (random.nextDouble() - 0.5) * 0.26;
            double reach = 3.8 + random.nextDouble() * 1.1;
            int rise = 4 + random.nextInt(2);
            BlockPos origin = (i % 2 == 0) ? splitPos : splitPos.above(2);
            BlockPos tip = this.crookedBranch(
               level, blocks, random, origin, ang, reach, rise, (i % 2 == 0 ? 0.16 : -0.16), 1, true, mapleBark, strippedMaple, 0.12F
            );
            this.placeFence(level, blocks, tip.below(), mapleFence);
            foliage.add(new FoliageAttachment(tip.above(1), mapleFlag + 3, false));

            // Steep ascending secondary fork creating deep multi-tier maple crown fullness!
            BlockPos mid = new BlockPos((origin.getX() + tip.getX()) / 2, (origin.getY() + tip.getY()) / 2 + 1, (origin.getZ() + tip.getZ()) / 2);
            double forkAng = ang + (i % 2 == 0 ? 0.50 : -0.50);
            BlockPos forkTip = this.crookedBranch(
               level, blocks, random, mid, forkAng, 2.2 + random.nextDouble() * 0.6, 3, 0.12, 1, false, mapleBark, strippedMaple, 0.12F
            );
            if (random.nextFloat() < 0.55F) {
               this.placeFence(level, blocks, forkTip.below(), mapleFence);
            }
            foliage.add(new FoliageAttachment(forkTip.above(1), mapleFlag + 2, false));
         }

         // Rounded crown summit arms (stately ovoid maple silhouette!)
         for (int c = 0; c < 3; c++) {
            double cAng = phase + 0.4 + c * (Math.PI * 2.0 / 3.0);
            BlockPos cTip = this.crookedBranch(level, blocks, random, cursor.below(1), cAng, 2.3, 4, (c % 2 == 0 ? 0.14 : -0.14), 1, false, mapleBark, strippedMaple, 0.12F);
            foliage.add(new FoliageAttachment(cTip.above(1), mapleFlag + 3, false));
         }
         foliage.add(new FoliageAttachment(cursor.above(5), mapleFlag + 3, false));
         foliage.add(new FoliageAttachment(cursor.above(7), mapleFlag + 2, false));
      } else {
         // ARCHETYPE 1: Spreading Twin-Fork Valley Maple (low Y-fork into two sweeping dark trunks!)
         int splitY = MathCompat.clamp((int)Math.round(h * 0.30), 4, 5);
         BlockPos cursor = base;
         for (int y = 0; y <= splitY; y++) {
            this.placeTexturedBlock(level, blocks, random, cursor, mapleBark, strippedMaple, 0.12F);
            if (y < splitY) {
               this.placeTexturedBlock(level, blocks, random, cursor.relative(mainDir), mapleBark, strippedMaple, 0.12F);
            }
            cursor = cursor.above();
         }
         BlockPos forkPos = base.above(splitY);

         // Two co-dominant sweeping dark trunks arching into a lush rounded maple dome
         for (int s = 0; s < 2; s++) {
            double stemAng = phase + (s == 0 ? 0.0 : Math.PI) + (random.nextDouble() - 0.5) * 0.28;
            BlockPos stemTop = this.crookedBranch(
               level, blocks, random, forkPos, stemAng, 2.3 + random.nextDouble() * 0.4, 5, (s == 0 ? 0.14 : -0.14), 1, true, mapleBark, strippedMaple, 0.12F
            );
            // 3 ascending maple limbs off each twin trunk
            for (int b = 0; b < 3; b++) {
               double bAng = stemAng + (b - 1) * 0.98 + (random.nextDouble() - 0.5) * 0.22;
               double reach = (b == 1 ? 2.8 : 3.5) + random.nextDouble() * 0.7;
               int rise = b == 1 ? 4 : 3;
               BlockPos bOrigin = b == 1 ? stemTop : new BlockPos((forkPos.getX() + stemTop.getX()) / 2, (forkPos.getY() + stemTop.getY()) / 2 + 1, (forkPos.getZ() + stemTop.getZ()) / 2);
               BlockPos tip = this.crookedBranch(
                  level, blocks, random, bOrigin, bAng, reach, rise, (b == 0 ? -0.16 : 0.16), 1, false, mapleBark, strippedMaple, 0.12F
               );
               this.placeFence(level, blocks, tip.below(), mapleFence);
               foliage.add(new FoliageAttachment(tip.above(1), mapleFlag + 3, false));
            }
            // Ascending inner arch arm bridging cleanly into the tall rounded crown peak
            BlockPos archTip = this.crookedBranch(
               level, blocks, random, stemTop, stemAng + Math.PI, 1.4, 4, 0.10, 1, false, mapleBark, strippedMaple, 0.12F
            );
            foliage.add(new FoliageAttachment(stemTop.above(3), mapleFlag + 3, false));
            foliage.add(new FoliageAttachment(archTip.above(1), mapleFlag + 3, false));
         }
         foliage.add(new FoliageAttachment(forkPos.above(8), mapleFlag + 3, false));
         foliage.add(new FoliageAttachment(forkPos.above(10), mapleFlag + 2, false));
      }

      return foliage;
   }

   // =========================================================================
   // 4. SPRUCE & TOWER SPRUCE — Reference: Spruce Tree Pack & Spruce Designs PRO
   // Continuous sculpted volumetric multi-tier evergreen with real interior timber
   // branches, flared buttress roots, and drooping layered boughs.
   // =========================================================================
   private List<FoliageAttachment> placeSpruce(
      LevelSimulatedReader level, BiConsumer<BlockPos, BlockState> blocks, RandomSource random, int height, BlockPos base, TreeConfiguration feature, boolean proSpire
   ) {
      ArrayList<FoliageAttachment> foliage = new ArrayList<>();
      int h = Math.max(8, height);
      boolean isTall = h >= 22;

      // Grounded buttress roots
      int rootCount = h >= 24 ? 4 : (h >= 14 ? 3 : (h >= 10 ? 2 : 0));
      int rStart = random.nextInt(4);
      for (int i = 0; i < rootCount; i++) {
         Direction d = Direction.from2DDataValue((rStart + i) & 3);
         BlockPos r = base.relative(d);
         if (this.anchorRoot(level, blocks, random, feature, r)) {
            if (h >= 20 && i < 3) {
               this.placeLog(level, blocks, random, r.above(), feature);
            }
            if (h >= 28 && i < 2) {
               this.placeLog(level, blocks, random, r.above(2), feature);
               this.anchorRoot(level, blocks, random, feature, r.relative(d));
            }
         }
      }

      // Tall spruces get a sturdy lower buttress column
      Direction thickDir = Direction.from2DDataValue(rStart);
      int thickH = h >= 26 ? 4 : (h >= 20 ? 2 : 0);

      // Clean visible lower spruce stem (3-4 blocks on young/village spruces so they stand tall instead of squatting!)
      int bareHeight = h <= 17
         ? MathCompat.clamp((int)Math.round(h * 0.22), 3, 4)
         : MathCompat.clamp((int)Math.round(h * (proSpire ? 0.13 : 0.15)), 3, 5);
      int crownHeight = Math.max(6, h - bareHeight);
      double boughPhase = random.nextDouble() * Math.PI * 2.0;

      for (int y = 0; y < h; y++) {
         BlockPos p = base.above(y);
         this.placeLog(level, blocks, random, p, feature);
         if (y < thickH) {
            this.placeLog(level, blocks, random, p.relative(thickDir), feature);
            if (y < thickH - 1) {
               this.placeLog(level, blocks, random, p.relative(thickDir.getClockWise()), feature);
            }
         }

         // Interior wooden radiating boughs inside the lower 60% of the crown
         if (y >= bareHeight + 1 && y < bareHeight + (int)(crownHeight * 0.62) && (y - bareHeight) % 3 == 1) {
            double progress = (double)(y - bareHeight) / crownHeight;
            int armLen = (progress < 0.35 && isTall) ? 2 : 1;
            int arms = progress < 0.45 ? 4 : 3;
            for (int a = 0; a < arms; a++) {
               double ang = boughPhase + y * GOLDEN_ANGLE + a * (Math.PI * 2.0 / arms);
               Direction dir = Direction.getNearest(Math.cos(ang), 0.0, Math.sin(ang));
               BlockPos b1 = p.relative(dir);
               if (this.limbLog(level, blocks, random, b1, feature, dir) && armLen >= 2) {
                  this.limbLog(level, blocks, random, b1.relative(dir), feature, dir);
               }
            }
         }
      }

      int flag = proSpire ? SPRUCE_PRO_FLAG : SPRUCE_PACK_FLAG;
      foliage.add(new FoliageAttachment(base.above(bareHeight), flag + Math.min(48, crownHeight), isTall));
      return foliage;
   }

   // =========================================================================
   // 5. LARCH — Reference: Pine Tree Pack (Orange Trees)
   // Graceful feathery autumn conical tree with fence pinnacle at the spire tip.
   // =========================================================================
   private List<FoliageAttachment> placeLarch(
      LevelSimulatedReader level, BiConsumer<BlockPos, BlockState> blocks, RandomSource random, int height, BlockPos base, TreeConfiguration feature
   ) {
      ArrayList<FoliageAttachment> foliage = new ArrayList<>();
      int h = Math.max(12, height);
      int rStart = random.nextInt(4);
      for (int i = 0; i < 3; i++) {
         Direction d = Direction.from2DDataValue((rStart + i) & 3);
         BlockPos r = base.relative(d);
         if (this.anchorRoot(level, blocks, random, feature, r) && i < 2 && h >= 18) {
            this.placeLog(level, blocks, random, r.above(), feature);
         }
      }

      int bareHeight = MathCompat.clamp((int)Math.round(h * 0.16), 2, 5);
      int crownHeight = Math.max(8, h - bareHeight);
      BlockState fence = null;

      // Stop wood trunk 2 blocks below peak so top of larch finishes in a glowing needle pyramid + fence spire
      for (int y = 0; y < h - 2; y++) {
         BlockPos p = base.above(y);
         this.placeLog(level, blocks, random, p, feature);
         if (y == 0) {
            fence = fenceFor(level, base);
         }
         if (y >= bareHeight + 1 && y < bareHeight + (int)(crownHeight * 0.55) && (y - bareHeight) % 3 == 1) {
            Direction d = Direction.from2DDataValue((rStart + y) & 3);
            this.limbLog(level, blocks, random, p.relative(d), feature, d);
            this.limbLog(level, blocks, random, p.relative(d.getOpposite()), feature, d.getOpposite());
         }
      }

      // Iconic slender fence pinnacle at the very peak above the glowing needle tip (Pine Tree Pack — Orange Trees!)
      if (fence != null) {
         this.placeFence(level, blocks, base.above(h + 2), fence);
         this.placeFence(level, blocks, base.above(h + 3), fence);
      }

      foliage.add(new FoliageAttachment(base.above(bareHeight), LARCH_WHOLE_FLAG + Math.min(48, crownHeight), h >= 20));
      return foliage;
   }

   // =========================================================================
   // 6. PINE — Real Scots Pine (Pinus sylvestris / сосна обыкновенная) & Ponderosa Pine
   // Two-tone Scots pine bark: dark spruce_wood base -> warm amber stripped_spruce / stripped_jungle upper bark!
   // 4 genuinely distinct natural pine archetypes (NO flat acacia umbrellas!):
   //   0 (30%): Tall Ship-Mast Scots Pine (straight high bare trunk, rounded multi-puff upper crown)
   //   1 (25%): Tall Tiered Mountain Ponderosa Pine (irregular staggered bough clusters along upper 58%)
   //   2 (20%): Slender Young/Mid-Age Pine (compact ragged tapered conifer crown, multi-age variety)
   //   3 (25%): Picturesque Old Curved Scots Pine (gentle sweeping lean + asymmetric rounded upper puffs)
   // =========================================================================
   private List<FoliageAttachment> placePine(
      LevelSimulatedReader level, BiConsumer<BlockPos, BlockState> blocks, RandomSource random, int height, BlockPos base, TreeConfiguration feature
   ) {
      ArrayList<FoliageAttachment> foliage = new ArrayList<>();
      int h = MathCompat.clamp(height, 10, 32);
      BlockState darkBark = Blocks.SPRUCE_WOOD.defaultBlockState();
      BlockState midBark = Blocks.STRIPPED_SPRUCE_WOOD.defaultBlockState();
      BlockState upperBark = Blocks.STRIPPED_JUNGLE_WOOD.defaultBlockState();
      BlockState fence = Blocks.SPRUCE_FENCE.defaultBlockState();

      // Compact picturesque courtyard / village Scots pine (h <= 17)
      if (h <= 17) {
         int bareH = Math.max(6, (int)Math.round(h * 0.48));
         int crownH = Math.max(6, h - bareH);
         double phase = random.nextDouble() * Math.PI * 2.0;
         Direction leanDir = Direction.getNearest(Math.cos(phase), 0.0, Math.sin(phase));
         for (int i = 0; i < 3; i++) {
            this.anchorCustomRoot(level, blocks, base.relative(Direction.from2DDataValue((leanDir.get2DDataValue() + i) & 3)), darkBark);
         }
         int bendY = Math.max(4, bareH - 1);
         BlockPos cursor = base;
         for (int y = 0; y < h; y++) {
            BlockState bark = pineBark(y, h, random, darkBark, midBark, upperBark);
            this.placeBlock(level, blocks, cursor, bark);
            if (y == bendY && random.nextFloat() < 0.65F) {
               BlockPos shift = cursor.relative(leanDir);
               if (this.placeBlock(level, blocks, shift, bark)) {
                  cursor = shift;
               }
            }
            if (y == bareH - 2) {
               this.placeFence(level, blocks, cursor.relative(leanDir.getClockWise()), fence);
            }
            if (y >= bareH && y < h - 1 && (y - bareH) % 2 == 0) {
               double t = (double)(y - bareH) / Math.max(1, crownH);
               double env = Math.sin(MathCompat.clamp(0.22 + t * 0.76, 0.0, 1.0) * Math.PI);
               int arms = t < 0.65 ? 2 : 1;
               for (int a = 0; a < arms; a++) {
                  double ang = phase + y * GOLDEN_ANGLE + a * (Math.PI * 0.95);
                  double reach = Math.max(1.5, (1.7 + 1.8 * env) * (0.85 + random.nextDouble() * 0.30));
                  BlockPos tip = this.diagonalCustomBranch(level, blocks, cursor, ang, reach, t > 0.45 ? 2 : 1, t > 0.35 ? upperBark : midBark);
                  foliage.add(new FoliageAttachment(tip, PINE_CLOUD_FLAG + (env > 0.6 ? 2 : 1), false));
               }
            }
            cursor = cursor.above();
         }
         foliage.add(new FoliageAttachment(cursor.below(), PINE_CLOUD_FLAG + 2, false));
         foliage.add(new FoliageAttachment(cursor.above(1), PINE_CLOUD_FLAG + 1, false));
         return foliage;
      }

      // Select archetype cleanly based on height + random roll for rich forest variety
      int archetype;
      if (h <= 19) {
         archetype = random.nextFloat() < 0.65F ? 2 : 1;
      } else {
         int roll = random.nextInt(100);
         archetype = roll < 34 ? 0 : (roll < 62 ? 1 : (roll < 74 ? 2 : 3));
      }

      // Neat grounded pine root flares (dark spruce_wood bark)
      int rStart = random.nextInt(4);
      int rootCount = h >= 22 ? 4 : 3;
      for (int i = 0; i < rootCount; i++) {
         Direction d = Direction.from2DDataValue((rStart + i) & 3);
         BlockPos r1 = base.relative(d);
         if (this.anchorCustomRoot(level, blocks, r1, darkBark)) {
            if (h >= 21 && i < 3) {
               this.placeBlock(level, blocks, r1.above(), darkBark);
            }
            if (h >= 26 && i < 2) {
               this.placeBlock(level, blocks, r1.above(2), darkBark);
            }
            if (h >= 24 && i < 2) {
               this.anchorCustomRoot(level, blocks, r1.relative(d), darkBark);
            }
         }
      }

      double phase = random.nextDouble() * Math.PI * 2.0;
      Direction leanDir = Direction.getNearest(Math.cos(phase), 0.0, Math.sin(phase));

      if (archetype == 0) {
         // ARCHETYPE 0: TALL SHIP-MAST SCOTS PINE (Корабельная сосна)
         // Straight high bare trunk (56-62%), dark -> warm amber upper bark, rounded multi-puff dome crown!
         int bareH = Math.max(11, (int)Math.round(h * (0.56 + random.nextDouble() * 0.06)));
         int crownH = Math.max(7, h - bareH);
         int subtleBendY = random.nextFloat() < 0.45F ? (int)(h * 0.45) : -1;
         BlockPos cursor = base;

         for (int y = 0; y < h; y++) {
            BlockState bark = pineBark(y, h, random, darkBark, midBark, upperBark);
            this.placeBlock(level, blocks, cursor, bark);
            if (y < 3 && h >= 25) {
               this.placeBlock(level, blocks, cursor.relative(leanDir.getOpposite()), darkBark);
            }
            if (y == subtleBendY) {
               BlockPos shift = cursor.relative(leanDir);
               if (this.placeBlock(level, blocks, shift, bark)) {
                  cursor = shift;
               }
            }
            // Occasional tiny dead snag along bare ship-mast trunk
            if (y >= 6 && y < bareH - 2 && random.nextFloat() < 0.14F) {
               Direction snag = Direction.from2DDataValue(random.nextInt(4));
               this.placeFence(level, blocks, cursor.relative(snag), fence);
            }

            // Rounded, layered asymmetric pine boughs in the top 38-44%
            if (y >= bareH && y < h - 2 && (y - bareH) % 2 == 0) {
               double t = (double)(y - bareH) / Math.max(1, crownH);
               // Rounded dome envelope: widest around mid-lower crown, rounding smoothly into top!
               double env = Math.sin(MathCompat.clamp(0.18 + t * 0.80, 0.0, 1.0) * Math.PI);
               int arms = (t < 0.65) ? 2 : 1;
               for (int a = 0; a < arms; a++) {
                  double ang = phase + y * GOLDEN_ANGLE + a * (Math.PI * 0.92 + (random.nextDouble() - 0.5) * 0.4);
                  double reach = Math.max(1.8, (2.2 + 2.4 * env) * (0.82 + random.nextDouble() * 0.36));
                  int rise = t > 0.55 ? 2 : (t > 0.25 ? 1 : 0);
                  BlockState bBark = t > 0.35 ? upperBark : midBark;
                  BlockPos tip = this.diagonalCustomBranch(level, blocks, cursor, ang, reach, rise, bBark);
                  if (reach >= 3.2 && random.nextFloat() < 0.55F) {
                     this.placeFence(level, blocks, tip.below(), fence);
                  }
                  int tuftR = (t < 0.72 && env > 0.55) ? 3 : 2;
                  foliage.add(new FoliageAttachment(tip, PINE_CLOUD_FLAG + tuftR, false));
               }
            }
            cursor = cursor.above();
         }
         // Softly rounded irregular crowning dome (NOT flat!)
         foliage.add(new FoliageAttachment(cursor.below(), PINE_CLOUD_FLAG + 3, false));
         foliage.add(new FoliageAttachment(cursor.above(1), PINE_CLOUD_FLAG + 2, false));
      } else if (archetype == 1) {
         // ARCHETYPE 1: TALL TIERED MOUNTAIN PONDEROSA PINE (Горная многоярусная сосна)
         // Slender continuing trunk, bare bottom 36-44%, staggered irregular bough tiers with open air gaps!
         int bareH = Math.max(7, (int)Math.round(h * (0.36 + random.nextDouble() * 0.08)));
         int crownH = Math.max(9, h - bareH);
         BlockPos cursor = base;
         int nextTier = bareH;

         for (int y = 0; y < h; y++) {
            BlockState bark = pineBark(y, h, random, darkBark, midBark, upperBark);
            this.placeBlock(level, blocks, cursor, bark);
            if (y == (int)(h * 0.52) && random.nextFloat() < 0.55F) {
               BlockPos shift = cursor.relative(leanDir);
               if (this.placeBlock(level, blocks, shift, bark)) {
                  cursor = shift;
               }
            }
            if (y >= 4 && y < bareH - 1 && random.nextFloat() < 0.16F) {
               this.placeFence(level, blocks, cursor.relative(Direction.from2DDataValue(random.nextInt(4))), fence);
            }

            if (y == nextTier && y < h - 2) {
               double t = (double)(y - bareH) / Math.max(1, crownH);
               // Conical-ovoid taper: wider lower tiers, tighter bushy top!
               double width = (4.6 - 2.6 * Math.pow(t, 0.9)) * (0.82 + random.nextDouble() * 0.34);
               int arms = t < 0.45 ? 3 : 2;
               for (int a = 0; a < arms; a++) {
                  double ang = phase + y * GOLDEN_ANGLE + a * (Math.PI * 2.0 / arms) + (random.nextDouble() - 0.5) * 0.45;
                  double reach = Math.max(1.5, width * (0.75 + random.nextDouble() * 0.38));
                  // Lower Ponderosa boughs slightly horizontal/drooping; upper boughs angle upward!
                  int rise = t < 0.30 ? 0 : (t < 0.70 ? 1 : 2);
                  BlockState bBark = t > 0.45 ? upperBark : midBark;
                  BlockPos tip = this.diagonalCustomBranch(level, blocks, cursor, ang, reach, rise, bBark);
                  int tuftR = t < 0.55 ? 3 : 2;
                  foliage.add(new FoliageAttachment(tip, PINE_CLOUD_FLAG + tuftR, false));
               }
               nextTier += (t < 0.55) ? (2 + random.nextInt(2)) : 2;
            }
            cursor = cursor.above();
         }
         // Natural softly pointed pine summit
         foliage.add(new FoliageAttachment(cursor.below(), PINE_CLOUD_FLAG + 2, false));
         foliage.add(new FoliageAttachment(cursor.above(1), PINE_CLOUD_FLAG + 1, false));
      } else if (archetype == 2) {
         // ARCHETYPE 2: SLENDER YOUNG / MID-AGE PINE (Молодая сосна)
         // Clean straight trunk, bare lower 32%, ragged tapered conifer puffs & tufted apex!
         int bareH = Math.max(4, (int)Math.round(h * 0.32));
         int crownH = Math.max(7, h - bareH);
         BlockPos cursor = base;

         for (int y = 0; y < h; y++) {
            BlockState bark = pineBark(y, h, random, darkBark, midBark, upperBark);
            this.placeBlock(level, blocks, cursor, bark);
            if (y >= bareH && y < h - 1 && (y - bareH) % 2 == 0) {
               double t = (double)(y - bareH) / Math.max(1, crownH);
               double reach = Math.max(1.2, (3.2 - 2.0 * t) * (0.8 + random.nextDouble() * 0.35));
               int arms = t < 0.5 ? 2 : 1;
               for (int a = 0; a < arms; a++) {
                  double ang = phase + y * GOLDEN_ANGLE + a * Math.PI + (random.nextDouble() - 0.5) * 0.5;
                  BlockPos tip = this.diagonalCustomBranch(level, blocks, cursor, ang, reach, t > 0.5 ? 1 : 0, t > 0.4 ? upperBark : midBark);
                  foliage.add(new FoliageAttachment(tip, PINE_CLOUD_FLAG + (t < 0.6 ? 2 : 1), false));
               }
            }
            cursor = cursor.above();
         }
         foliage.add(new FoliageAttachment(cursor.below(), PINE_CLOUD_FLAG + 2, false));
         foliage.add(new FoliageAttachment(cursor.above(1), PINE_CLOUD_FLAG + 1, false));
      } else {
         // ARCHETYPE 3: PICTURESQUE OLD CURVED SCOTS PINE (Старая ветвистая сосна)
         // Graceful leaning trunk (1-3 blocks sweep), 1 low gnarled side bough, asymmetric staggered rounded upper crown!
         int bareH = Math.max(9, (int)Math.round(h * 0.50));
         int lowBoughY = Math.max(6, (int)Math.round(h * 0.36));
         int bends = 2 + random.nextInt(2);
         int bendStep = Math.max(3, (h - 5) / (bends + 1));
         int nextBend = Math.max(4, bendStep);
         BlockPos cursor = base;
         BlockPos crownOrigin = base.above(bareH);

         for (int y = 0; y < h - 2; y++) {
            BlockState bark = pineBark(y, h, random, darkBark, midBark, upperBark);
            this.placeBlock(level, blocks, cursor, bark);
            if (y < 4) {
               this.placeBlock(level, blocks, cursor.relative(leanDir.getOpposite()), darkBark);
            }
            if (y == nextBend && bends > 0 && y < h - 5) {
               BlockPos shift = cursor.relative(leanDir);
               if (this.placeBlock(level, blocks, shift, bark)) {
                  cursor = shift;
               }
               bends--;
               nextBend += bendStep;
            }
            if (y == lowBoughY) {
               double ang = phase + 2.1 + (random.nextDouble() - 0.5) * 0.5;
               BlockPos tip = this.diagonalCustomBranch(level, blocks, cursor, ang, 3.4, 1, midBark);
               this.placeFence(level, blocks, tip.below(), fence);
               foliage.add(new FoliageAttachment(tip, PINE_CLOUD_FLAG + 2, false));
            }
            if (y == bareH) {
               crownOrigin = cursor;
            }
            if (y > bareH && (y - bareH) % 3 == 0) {
               double ang = phase + y * GOLDEN_ANGLE;
               BlockPos tip = this.diagonalCustomBranch(level, blocks, cursor, ang, 3.2 + random.nextDouble() * 1.4, 2, upperBark);
               foliage.add(new FoliageAttachment(tip, PINE_CLOUD_FLAG + 3, false));
            }
            cursor = cursor.above();
         }

         // Asymmetric sweeping upper limbs (different heights & angles — rounded pine puffs, NOT flat umbrella!)
         BlockPos limbA = this.diagonalCustomBranch(level, blocks, crownOrigin.above(2), phase - 1.3, 4.2, 3, upperBark);
         BlockPos limbB = this.diagonalCustomBranch(level, blocks, cursor.below(2), phase + 1.5, 3.8, 3, upperBark);
         BlockPos peak = this.diagonalCustomBranch(level, blocks, cursor, phase + 0.2, 2.2, 3, upperBark);
         foliage.add(new FoliageAttachment(limbA, PINE_CLOUD_FLAG + 3, false));
         foliage.add(new FoliageAttachment(limbB, PINE_CLOUD_FLAG + 3, false));
         foliage.add(new FoliageAttachment(peak, PINE_CLOUD_FLAG + 3, false));
         foliage.add(new FoliageAttachment(peak.above(2), PINE_CLOUD_FLAG + 2, false));
      }

      return foliage;
   }

   private static BlockState pineBark(int y, int height, RandomSource random, BlockState dark, BlockState mid, BlockState upper) {
      double t = (double)y / Math.max(1, height);
      if (t < 0.34) {
         return dark;
      } else if (t < 0.46) {
         return random.nextFloat() < 0.55F ? dark : mid;
      } else if (t < 0.62) {
         return random.nextFloat() < 0.65F ? mid : upper;
      } else {
         return random.nextFloat() < 0.78F ? upper : mid;
      }
   }

   // =========================================================================
   // 7. WINDSWEPT — Dramatic ridge-sculpted alpine conifer
   // =========================================================================
   private List<FoliageAttachment> placeWindswept(
      LevelSimulatedReader level, BiConsumer<BlockPos, BlockState> blocks, RandomSource random, int height, BlockPos base, TreeConfiguration feature
   ) {
      ArrayList<FoliageAttachment> foliage = new ArrayList<>();
      int h = Math.max(10, height);
      double windAngle = random.nextDouble() * Math.PI * 2.0;
      Direction wind = Direction.getNearest(Math.cos(windAngle), 0.0, Math.sin(windAngle));

      // Strong slope-gripping anchor roots
      for (int i = 0; i < 3; i++) {
         Direction d = Direction.from2DDataValue((wind.get2DDataValue() + i) & 3);
         BlockPos r = base.relative(d);
         if (this.anchorRoot(level, blocks, random, feature, r) && i < 2) {
            this.placeLog(level, blocks, random, r.above(), feature);
         }
      }

      int bends = 3 + random.nextInt(2);
      int bareH = Math.max(3, (int)(h * 0.22));
      int bendStep = Math.max(2, (h - 3) / (bends + 1));
      int nextBend = Math.max(2, bendStep);
      BlockPos cursor = base;

      for (int y = 0; y < h; y++) {
         this.placeLog(level, blocks, random, cursor, feature);
         if (y == nextBend && y < h - 2 && bends > 0) {
            BlockPos lean = cursor.relative(wind);
            if (this.placeLog(level, blocks, random, lean, feature)) {
               cursor = lean;
            }
            bends--;
            nextBend += bendStep;
         }

         if (y >= bareH && y < h - 2 && (y - bareH) % 3 == 0) {
            double t = (double)(y - bareH) / Math.max(1, h - bareH);
            double armAngle = windAngle + (random.nextDouble() - 0.5) * 0.95;
            double reach = Math.max(1.8, (4.2 - 2.0 * t) * (0.85 + random.nextDouble() * 0.3));
            BlockPos tip = this.diagonalBranch(level, blocks, random, feature, cursor, armAngle, reach, 1, false);
            int rad = t < 0.45 ? 3 : 2;
            foliage.add(new FoliageAttachment(tip, PINE_CLOUD_FLAG + rad, false));
         }

         cursor = cursor.above();
      }

      // Swept leeward crown tip
      BlockPos crownTip = this.diagonalBranch(level, blocks, random, feature, cursor.below(), windAngle, 2.5, 1, false);
      foliage.add(new FoliageAttachment(crownTip, PINE_CLOUD_FLAG + 2, false));
      foliage.add(new FoliageAttachment(cursor.below(), PINE_CLOUD_FLAG + 2, false));
      return foliage;
   }

   // =========================================================================
   // Helpers
   // =========================================================================
   private BlockPos diagonalBranch(
      LevelSimulatedReader level, BiConsumer<BlockPos, BlockState> blocks, RandomSource random, TreeConfiguration feature,
      BlockPos start, double angle, double reach, int rise, boolean thick
   ) {
      int tx = start.getX() + (int)Math.round(Math.cos(angle) * reach);
      int ty = start.getY() + rise;
      int tz = start.getZ() + (int)Math.round(Math.sin(angle) * reach);
      int steps = Math.max(1, Math.max(Math.abs(tx - start.getX()), Math.max(Math.abs(ty - start.getY()), Math.abs(tz - start.getZ()))) * 2);
      BlockPos cursor = start;
      for (int i = 1; i <= steps; i++) {
         double t = (double)i / steps;
         int nx = (int)Math.round(start.getX() + (tx - start.getX()) * t);
         int ny = (int)Math.round(start.getY() + (ty - start.getY()) * t);
         int nz = (int)Math.round(start.getZ() + (tz - start.getZ()) * t);
         BlockPos next = new BlockPos(nx, ny, nz);
         if (!next.equals(cursor)) {
            if (!this.placeLog(level, blocks, random, next, feature) && !isOwnWood(level, next)) {
               break;
            }
            if (thick && i < steps * 0.55) {
               this.placeLog(level, blocks, random, next.below(), feature);
            }
            cursor = next;
         }
      }
      return cursor;
   }

   private BlockPos diagonalCustomBranch(
      LevelSimulatedReader level, BiConsumer<BlockPos, BlockState> blocks,
      BlockPos start, double angle, double reach, int rise, BlockState state
   ) {
      int tx = start.getX() + (int)Math.round(Math.cos(angle) * reach);
      int ty = start.getY() + rise;
      int tz = start.getZ() + (int)Math.round(Math.sin(angle) * reach);
      int steps = Math.max(1, Math.max(Math.abs(tx - start.getX()), Math.max(Math.abs(ty - start.getY()), Math.abs(tz - start.getZ()))) * 2);
      BlockPos cursor = start;
      for (int i = 1; i <= steps; i++) {
         double t = (double)i / steps;
         BlockPos next = new BlockPos(
            (int)Math.round(start.getX() + (tx - start.getX()) * t),
            (int)Math.round(start.getY() + (ty - start.getY()) * t),
            (int)Math.round(start.getZ() + (tz - start.getZ()) * t)
         );
         if (!next.equals(cursor)) {
            if (!this.placeBlock(level, blocks, next, state) && !isOwnWood(level, next)) {
               break;
            }
            cursor = next;
         }
      }
      return cursor;
   }

   private BlockPos crookedBranch(
      LevelSimulatedReader level, BiConsumer<BlockPos, BlockState> blocks, RandomSource random,
      BlockPos start, double angle, double reach, int rise,
      double bendAngle, int midRiseBias, boolean thickBase,
      BlockState mainBark, BlockState accentBark, float accentChance
   ) {
      double r1 = reach * 0.52;
      double r2 = reach - r1;
      int mx = start.getX() + (int)Math.round(Math.cos(angle) * r1);
      int my = start.getY() + (rise / 2) + midRiseBias;
      int mz = start.getZ() + (int)Math.round(Math.sin(angle) * r1);
      BlockPos mid = this.texturedSegment(level, blocks, random, start, mx, my, mz, thickBase, mainBark, accentBark, accentChance);

      double a2 = angle + bendAngle;
      int tx = mid.getX() + (int)Math.round(Math.cos(a2) * r2);
      int ty = start.getY() + rise;
      int tz = mid.getZ() + (int)Math.round(Math.sin(a2) * r2);
      return this.texturedSegment(level, blocks, random, mid, tx, ty, tz, false, mainBark, accentBark, accentChance);
   }

   private BlockPos texturedSegment(
      LevelSimulatedReader level, BiConsumer<BlockPos, BlockState> blocks, RandomSource random,
      BlockPos start, int tx, int ty, int tz, boolean thick,
      BlockState mainBark, BlockState accentBark, float accentChance
   ) {
      int steps = Math.max(1, Math.max(Math.abs(tx - start.getX()), Math.max(Math.abs(ty - start.getY()), Math.abs(tz - start.getZ()))) * 2);
      BlockPos cursor = start;
      for (int i = 1; i <= steps; i++) {
         double t = (double)i / steps;
         BlockPos next = new BlockPos(
            (int)Math.round(start.getX() + (tx - start.getX()) * t),
            (int)Math.round(start.getY() + (ty - start.getY()) * t),
            (int)Math.round(start.getZ() + (tz - start.getZ()) * t)
         );
         if (!next.equals(cursor)) {
            if (!this.placeTexturedBlock(level, blocks, random, next, mainBark, accentBark, accentChance) && !isOwnWood(level, next)) {
               break;
            }
            if (thick && i <= steps * 0.6) {
               this.placeTexturedBlock(level, blocks, random, next.below(), mainBark, accentBark, accentChance);
            }
            cursor = next;
         }
      }
      return cursor;
   }

   private static boolean isOwnWood(LevelSimulatedReader level, BlockPos pos) {
      return level.isStateAtPosition(pos, s -> s.is(BlockTags.LOGS) || s.is(BlockTags.FENCES));
   }

   private boolean anchorTexturedRoot(
      LevelSimulatedReader level, BiConsumer<BlockPos, BlockState> blocks, RandomSource random,
      BlockPos pos, BlockState mainBark, BlockState accentBark, float accentChance
   ) {
      BlockState state = random.nextFloat() < accentChance ? accentBark : mainBark;
      return this.anchorCustomRoot(level, blocks, pos, state);
   }

   private boolean placeTexturedBlock(
      LevelSimulatedReader level, BiConsumer<BlockPos, BlockState> blocks, RandomSource random,
      BlockPos pos, BlockState mainBark, BlockState accentBark, float accentChance
   ) {
      return this.placeBlock(level, blocks, pos, random.nextFloat() < accentChance ? accentBark : mainBark);
   }

   private boolean anchorRoot(LevelSimulatedReader level, BiConsumer<BlockPos, BlockState> blocks, RandomSource random, TreeConfiguration feature, BlockPos pos) {
      BlockPos below = pos.below();
      if (level.isStateAtPosition(below, s -> level instanceof LevelReader lr && s.isFaceSturdy(lr, below, Direction.UP))) {
         return this.placeLog(level, blocks, random, pos, feature);
      }
      BlockPos below2 = below.below();
      if (level.isStateAtPosition(below2, s -> level instanceof LevelReader lr && s.isFaceSturdy(lr, below2, Direction.UP)) && this.placeLog(level, blocks, random, below, feature)) {
         return this.placeLog(level, blocks, random, pos, feature);
      }
      return false;
   }

   private boolean anchorCustomRoot(LevelSimulatedReader level, BiConsumer<BlockPos, BlockState> blocks, BlockPos pos, BlockState state) {
      BlockPos below = pos.below();
      if (level.isStateAtPosition(below, s -> level instanceof LevelReader lr && s.isFaceSturdy(lr, below, Direction.UP))) {
         return this.placeBlock(level, blocks, pos, state);
      }
      BlockPos below2 = below.below();
      if (level.isStateAtPosition(below2, s -> level instanceof LevelReader lr && s.isFaceSturdy(lr, below2, Direction.UP)) && this.placeBlock(level, blocks, below, state)) {
         return this.placeBlock(level, blocks, pos, state);
      }
      return false;
   }

   private boolean placeBlock(LevelSimulatedReader level, BiConsumer<BlockPos, BlockState> blocks, BlockPos pos, BlockState state) {
      if (TreeFeature.validTreePos(level, pos)) {
         blocks.accept(pos, state);
         return true;
      }
      return false;
   }

   private boolean limbLog(LevelSimulatedReader level, BiConsumer<BlockPos, BlockState> blocks, RandomSource random, BlockPos pos, TreeConfiguration feature, Direction axis) {
      return this.placeLog(level, blocks, random, pos, feature, state -> state.hasProperty(RotatedPillarBlock.AXIS) ? state.setValue(RotatedPillarBlock.AXIS, axis.getAxis()) : state);
   }

   private static BlockState fenceFor(LevelSimulatedReader level, BlockPos logPos) {
      if (!(level instanceof LevelReader reader)) {
         return null;
      }
      BlockState log = reader.getBlockState(logPos);
      ResourceLocation id = BuiltInRegistries.BLOCK.getKey(log.getBlock());
      String path = id.getPath().replace("_log", "_fence").replace("_wood", "_fence");
      ResourceLocation fid = new ResourceLocation(id.getNamespace(), path);
      return BuiltInRegistries.BLOCK.containsKey(fid) && !path.equals(id.getPath()) ? BuiltInRegistries.BLOCK.get(fid).defaultBlockState() : null;
   }

   private boolean placeFence(LevelSimulatedReader level, BiConsumer<BlockPos, BlockState> blocks, BlockPos pos, BlockState fenceState) {
      if (fenceState != null && TreeFeature.validTreePos(level, pos)) {
         blocks.accept(pos, fenceState);
         return true;
      }
      return false;
   }

   static enum Form implements StringRepresentable {
      SPRUCE("spruce"),
      TOWER_SPRUCE("tower_spruce"),
      LARCH("larch"),
      PINE("pine"),
      WIND("wind"),
      BIRCH("birch"),
      POPLAR("poplar"),
      OAK("oak"),
      ASPEN("aspen"),
      MAPLE("maple"),
      CHERRY("cherry");

      private final String id;

      private Form(String id) {
         this.id = id;
      }

      public String getSerializedName() {
         return this.id;
      }
   }
}
