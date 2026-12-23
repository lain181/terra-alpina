package dev.terraalpina.minecraft.tree;

import dev.terraalpina.terrain.MathCompat;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.LevelSimulatedReader;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.TreeFeature;
import net.minecraft.world.level.levelgen.feature.foliageplacers.FoliagePlacer.FoliageAttachment;

final class CherryBranches {
   static final int CROWN_FLAG = 20;
   private static final int MAX_REACH = 9;
   private static final BlockState CHERRY_FENCE = Blocks.CHERRY_FENCE.defaultBlockState();
   private final BlockPos base;
   private final Predicate<BlockPos> placeLog;
   private final BiConsumer<BlockPos, BlockState> placeExtra;
   private final Set<BlockPos> logs = new HashSet<>();
   private final List<FoliageAttachment> crown = new ArrayList<>();

   CherryBranches(BlockPos base, Predicate<BlockPos> placeLog, BiConsumer<BlockPos, BlockState> placeExtra) {
      this.base = base;
      this.placeLog = placeLog;
      this.placeExtra = placeExtra;
   }

   List<FoliageAttachment> grow(LevelSimulatedReader level, RandomSource random, int height) {
      if (!this.log(this.base)) {
         return this.crown;
      }

      double leanAngle = random.nextDouble() * Math.PI * 2.0;
      int archetype = random.nextInt(3); // 0 = S-curve bonsai, 1 = tall forked, 2 = broad umbrella fan

      this.flareRoots(level, random, leanAngle, archetype == 2);

      if (archetype == 0) {
         this.growSCurveBonsai(level, random, height, leanAngle);
      } else if (archetype == 1) {
         this.growTallForked(level, random, height, leanAngle);
      } else {
         this.growUmbrellaFan(level, random, height, leanAngle);
      }

      return this.crown;
   }

   // Archetype 0: Dramatic S-curved bonsai with iconic outstretched low side limb (Calven images 1, 3, 7)
   private void growSCurveBonsai(LevelSimulatedReader level, RandomSource random, int height, double leanAngle) {
      int h = MathCompat.clamp(height, 15, 22);
      int midY = Math.max(4, (int)(h * 0.34));
      int forkY = Math.max(midY + 3, (int)(h * 0.56));

      BlockPos ctrl1 = point(this.base, leanAngle + 0.35, 2.2, Math.max(2, midY / 2));
      BlockPos midPos = point(this.base, leanAngle, 3.4, midY);
      BlockPos ctrl2 = point(midPos, leanAngle - 0.85, 1.8, (forkY - midY) / 2);
      BlockPos forkPos = point(this.base, leanAngle - 0.55, 2.8, forkY);

      BlockPos lowerJoin = this.thickCurve(this.base, ctrl1, midPos, true);
      BlockPos upperJoin = this.thickCurve(lowerJoin, ctrl2, forkPos, true);

      // Iconic outstretched low side limb sweeping opposite/sideways
      double lowAngle = leanAngle + (random.nextBoolean() ? 2.2 : -2.2) + (random.nextDouble() - 0.5) * 0.35;
      BlockPos lowElbow = this.limb(lowerJoin.above(1), lowAngle, 4.2 + random.nextDouble() * 0.9, 1, false);
      BlockPos lowTip = this.limb(lowElbow, lowAngle + 0.25, 2.8 + random.nextDouble() * 0.7, 1, false);
      this.twigLattice(level, lowTip, lowAngle);
      this.addCrown(lowTip, 3 + (random.nextFloat() < 0.4F ? 1 : 0), lowAngle, true);

      // Sweeping main crown arch
      double apexAngle = leanAngle + 0.55;
      BlockPos apexMid = this.limb(upperJoin, apexAngle, 2.4, Math.max(2, (h - forkY) / 2), true);
      BlockPos apexTip = this.limb(apexMid, apexAngle - 0.35, 2.5, Math.max(2, h - (apexMid.getY() - this.base.getY()) - 2), false);
      this.twigLattice(level, apexTip, apexAngle);
      this.addCrown(apexTip, 5, apexAngle, false);

      // 3-4 cascading primary limbs
      int limbs = 3 + random.nextInt(2);
      for (int i = 0; i < limbs; i++) {
         double angle = leanAngle + (i + 0.4) * (Math.PI * 2.0 / limbs) + (random.nextDouble() - 0.5) * 0.38;
         int targetY = Math.max(forkY + 2, h - 2 - random.nextInt(4));
         double reach = 4.8 + random.nextDouble() * 2.1;
         BlockPos origin = i == 0 ? lowerJoin.above(2) : upperJoin;
         int rise1 = Math.max(2, (this.base.getY() + targetY - origin.getY()) / 2);
         BlockPos mid = this.limb(origin, angle - 0.2, reach * 0.5, rise1, true);
         int rise2 = Math.max(1, this.base.getY() + targetY - mid.getY());
         BlockPos tip = this.limb(mid, angle + 0.15, reach * 0.52, rise2, false);
         this.twigLattice(level, tip, angle);
         this.addCrown(tip, i == 0 ? 5 : 4, angle, false);

         if (i < 2) {
            double subAngle = angle + (random.nextBoolean() ? 0.9 : -0.9);
            BlockPos subTip = this.limb(mid, subAngle, 2.6 + random.nextDouble() * 0.8, 1 + random.nextInt(2), false);
            this.twigLattice(level, subTip, subAngle);
            this.addCrown(subTip, 3 + random.nextInt(2), subAngle, false);
         }
      }
   }

   // Archetype 1: Tall graceful forked cherry with delicate low side twig (Calven image 4)
   private void growTallForked(LevelSimulatedReader level, RandomSource random, int height, double leanAngle) {
      int h = MathCompat.clamp(height, 18, 24);
      int forkY = Math.max(7, (int)(h * 0.46));
      BlockPos ctrl = point(this.base, leanAngle + 0.25, 1.3, forkY / 2);
      BlockPos forkPos = point(this.base, leanAngle, 2.1, forkY);
      BlockPos mainJoin = this.thickCurve(this.base, ctrl, forkPos, true);

      // Delicate low accent twig with small blossom puff
      double tinyAngle = leanAngle + Math.PI + (random.nextDouble() - 0.5) * 0.8;
      BlockPos tinyOrigin = point(this.base, leanAngle, 1.0, Math.max(4, forkY - 2));
      BlockPos tinyTip = this.limb(this.nearestLog(tinyOrigin, mainJoin), tinyAngle, 2.8, 1, false);
      this.twigLattice(level, tinyTip, tinyAngle);
      this.addCrown(tinyTip, 2, tinyAngle, true);

      // 4 high sweeping forked limbs
      for (int i = 0; i < 4; i++) {
         double angle = leanAngle + i * (Math.PI * 0.5) + (random.nextDouble() - 0.5) * 0.45;
         int rise1 = 3 + random.nextInt(3);
         int rise2 = 2 + random.nextInt(3);
         double reach = 4.6 + random.nextDouble() * 2.2;
         BlockPos mid = this.limb(mainJoin, angle - 0.18, reach * 0.48, rise1, true);
         BlockPos tip = this.limb(mid, angle + 0.14, reach * 0.54, rise2, false);
         this.twigLattice(level, tip, angle);
         this.addCrown(tip, (i < 2) ? 5 : 4, angle, false);

         double subAngle = angle + (random.nextBoolean() ? 0.85 : -0.85);
         BlockPos subTip = this.limb(mid, subAngle, 2.5 + random.nextDouble(), 2, false);
         this.twigLattice(level, subTip, subAngle);
         this.addCrown(subTip, 4, subAngle, false);
      }

      // High central leader puff
      BlockPos apex = this.limb(mainJoin, leanAngle - 0.4, 2.0, Math.max(5, h - forkY - 2), false);
      this.twigLattice(level, apex, leanAngle);
      this.addCrown(apex, 5, leanAngle, false);
   }

   // Archetype 2: Broad stately umbrella fan cherry (Calven image 5)
   private void growUmbrellaFan(LevelSimulatedReader level, RandomSource random, int height, double leanAngle) {
      int h = MathCompat.clamp(height, 16, 21);
      int forkY = Math.max(6, (int)(h * 0.42));
      BlockPos ctrl = point(this.base, leanAngle, 0.8, forkY / 2);
      BlockPos forkPos = point(this.base, leanAngle, 1.4, forkY);
      BlockPos trunkTop = this.thickCurve(this.base, ctrl, forkPos, true);

      // Sturdy flared stem thickening
      for (int y = 0; y < forkY - 1; y++) {
         this.log(this.base.above(y).east());
         if (y < forkY - 2) {
            this.log(this.base.above(y).south());
         }
      }

      // 5 wide radial umbrella arms fanning out into a sweeping domed canopy
      int arms = 5;
      for (int i = 0; i < arms; i++) {
         double angle = leanAngle + i * (Math.PI * 2.0 / arms) + (random.nextDouble() - 0.5) * 0.30;
         boolean longSide = (i == 0 || i == 1);
         double reach = longSide ? (5.6 + random.nextDouble() * 1.6) : (4.2 + random.nextDouble() * 1.4);
         int rise1 = 2 + random.nextInt(2);
         int rise2 = longSide ? 2 : 3;
         BlockPos mid = this.limb(trunkTop, angle - 0.15, reach * 0.52, rise1, true);
         BlockPos tip = this.limb(mid, angle + 0.12, reach * 0.50, rise2, false);
         this.twigLattice(level, tip, angle);
         this.addCrown(tip, longSide ? 5 : 4, angle, false);

         if (i % 2 == 0) {
            double subAngle = angle + 0.65;
            BlockPos subTip = this.limb(mid, subAngle, 2.6, 2, false);
            this.twigLattice(level, subTip, subAngle);
            this.addCrown(subTip, 4, subAngle, false);
         }
      }

      // Broad crowning dome
      BlockPos apex = this.limb(trunkTop, leanAngle + 0.3, 1.6, Math.max(4, h - forkY - 2), false);
      this.addCrown(apex, 5, leanAngle, false);
   }

   private BlockPos nearestLog(BlockPos target, BlockPos fallback) {
      BlockPos best = fallback;
      double bestDist = Double.MAX_VALUE;
      for (BlockPos p : this.logs) {
         double d = p.distSqr(target);
         if (d < bestDist) {
            bestDist = d;
            best = p;
         }
      }
      return best;
   }

   private void flareRoots(LevelSimulatedReader level, RandomSource random, double leanAngle, boolean sturdy) {
      int startDir = random.nextInt(4);
      for (int i = 0; i < 4; i++) {
         Direction dir = Direction.from2DDataValue((startDir + i) & 3);
         BlockPos r1 = this.base.relative(dir);
         if (this.anchorRoot(level, r1) && this.log(r1)) {
            if (sturdy || i < 3) {
               this.log(r1.above());
            }
            if (sturdy || i < 2) {
               this.log(r1.above(2));
            }
            BlockPos r2 = r1.relative(dir);
            if ((sturdy || i < 3) && this.anchorRoot(level, r2)) {
               this.log(r2);
               BlockPos r3 = r2.relative(dir);
               if (i == 0 && this.anchorRoot(level, r3)) {
                  this.log(r3);
               }
            }
         }
      }
      Direction counter = Direction.getNearest(Math.cos(leanAngle + Math.PI), 0.0, Math.sin(leanAngle + Math.PI));
      BlockPos c1 = this.base.relative(counter);
      if (this.anchorRoot(level, c1) && this.log(c1)) {
         this.log(c1.above());
         BlockPos c2 = c1.relative(counter);
         if (this.anchorRoot(level, c2)) {
            this.log(c2);
         }
      }
   }

   private boolean anchorRoot(LevelSimulatedReader level, BlockPos pos) {
      BlockPos below = pos.below();
      if (level.isStateAtPosition(below, s -> level instanceof LevelReader lr && s.isFaceSturdy(lr, below, Direction.UP))) {
         return true;
      }
      BlockPos below2 = below.below();
      if (level.isStateAtPosition(below2, s -> level instanceof LevelReader lr && s.isFaceSturdy(lr, below2, Direction.UP))) {
         return this.log(below);
      }
      return false;
   }

   private BlockPos limb(BlockPos start, double angle, double reach, int rise, boolean thick) {
      BlockPos end = point(start, angle, reach, rise);
      BlockPos ctrl = point(start, angle - 0.24, reach * 0.54, Math.max(0, rise / 3));
      return this.thickCurve(start, ctrl, end, thick);
   }

   private BlockPos thickCurve(BlockPos start, BlockPos ctrl, BlockPos end, boolean thick) {
      BlockPos cursor = start;
      int span = Math.max(1, Math.abs(end.getX() - start.getX()) + Math.abs(end.getY() - start.getY()) + Math.abs(end.getZ() - start.getZ()));
      int steps = span * 2;
      for (int i = 1; i <= steps; i++) {
         double t = (double)i / steps;
         BlockPos target = new BlockPos(
            blend(start.getX(), ctrl.getX(), end.getX(), t),
            blend(start.getY(), ctrl.getY(), end.getY(), t),
            blend(start.getZ(), ctrl.getZ(), end.getZ(), t)
         );
         BlockPos next = this.connect(cursor, target);
         if (thick && !next.equals(cursor) && i < steps * 0.68) {
            if (end.getY() - start.getY() > 4 && i < steps * 0.55) {
               this.log(next.west());
               this.log(next.north());
            } else {
               this.log(next.below());
            }
         }
         cursor = next;
         if (!next.equals(target)) {
            break;
         }
      }
      return cursor;
   }

   private BlockPos connect(BlockPos from, BlockPos to) {
      BlockPos cursor = from;
      while (!cursor.equals(to)) {
         int dx = to.getX() - cursor.getX();
         int dy = to.getY() - cursor.getY();
         int dz = to.getZ() - cursor.getZ();
         BlockPos step;
         if (Math.abs(dy) >= Math.abs(dx) && Math.abs(dy) >= Math.abs(dz) && dy != 0) {
            step = cursor.offset(0, Integer.signum(dy), 0);
         } else if (Math.abs(dx) >= Math.abs(dz) && dx != 0) {
            step = cursor.offset(Integer.signum(dx), 0, 0);
         } else if (dz != 0) {
            step = cursor.offset(0, 0, Integer.signum(dz));
         } else {
            step = cursor.offset(0, Integer.signum(dy), 0);
         }
         if (!this.log(step)) {
            break;
         }
         cursor = step;
      }
      return cursor;
   }

   private void twigLattice(LevelSimulatedReader level, BlockPos tip, double angle) {
      Direction dir = Direction.getNearest(Math.cos(angle), 0.0, Math.sin(angle));
      BlockPos t1 = tip.relative(dir);
      if (this.fence(level, t1)) {
         this.fence(level, t1.relative(dir));
         this.fence(level, t1.above());
      }
      Direction side = dir.getClockWise();
      this.fence(level, tip.relative(side));
      this.fence(level, tip.below().relative(dir));
   }

   private boolean fence(LevelSimulatedReader level, BlockPos pos) {
      if (this.logs.contains(pos)) {
         return false;
      }
      if (Math.abs(pos.getX() - this.base.getX()) <= MAX_REACH && Math.abs(pos.getZ() - this.base.getZ()) <= MAX_REACH && TreeFeature.validTreePos(level, pos)) {
         this.placeExtra.accept(pos, CHERRY_FENCE);
         this.logs.add(pos);
         return true;
      }
      return false;
   }

   private boolean log(BlockPos pos) {
      if (this.logs.contains(pos)) {
         return true;
      }
      if (Math.abs(pos.getX() - this.base.getX()) <= MAX_REACH && Math.abs(pos.getZ() - this.base.getZ()) <= MAX_REACH && this.placeLog.test(pos)) {
         this.logs.add(pos);
         return true;
      }
      return false;
   }

   private void addCrown(BlockPos pos, int radius, double angle, boolean allowLow) {
      int minY = allowLow ? this.base.getY() + 4 : this.base.getY() + 6;
      if (pos.getY() >= minY) {
         if (radius >= 4) {
            this.limb(pos, angle + 0.45, 1.5, 1, false);
         }
         this.crown.add(new FoliageAttachment(pos, CROWN_FLAG + radius, false));
      }
   }

   private static BlockPos point(BlockPos origin, double angle, double reach, int rise) {
      return origin.offset((int)Math.round(Math.cos(angle) * reach), rise, (int)Math.round(Math.sin(angle) * reach));
   }

   private static int blend(int a, int b, int c, double t) {
      double inv = 1.0 - t;
      return (int)Math.round(inv * inv * a + 2.0 * inv * t * b + t * t * c);
   }
}
