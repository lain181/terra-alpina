package dev.terraalpina.minecraft.tree;

import dev.terraalpina.terrain.MathCompat;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.terraalpina.minecraft.AlpineBlocks;
import dev.terraalpina.terrain.TerrainNoise;
import net.minecraft.core.BlockPos;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.util.valueproviders.IntProvider;
import net.minecraft.world.level.LevelSimulatedReader;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.feature.TreeFeature;
import net.minecraft.world.level.levelgen.feature.configurations.TreeConfiguration;
import net.minecraft.world.level.levelgen.feature.foliageplacers.FoliagePlacer;
import net.minecraft.world.level.levelgen.feature.foliageplacers.FoliagePlacerType;
import net.minecraft.world.level.levelgen.feature.foliageplacers.FoliagePlacer.FoliageAttachment;
import net.minecraft.world.level.levelgen.feature.foliageplacers.FoliagePlacer.FoliageSetter;
import net.minecraft.world.level.material.Fluids;

final class CanopyFoliage extends FoliagePlacer {
   private static final double GOLDEN_ANGLE = 2.399963229728653;

   private static final BlockState AZALEA_LEAVES = Blocks.AZALEA_LEAVES.defaultBlockState();
   private static final BlockState FLOWERING_AZALEA_LEAVES = Blocks.FLOWERING_AZALEA_LEAVES.defaultBlockState();
   private static final BlockState BIRCH_LEAVES = Blocks.BIRCH_LEAVES.defaultBlockState();
   private static final BlockState OAK_LEAVES = Blocks.OAK_LEAVES.defaultBlockState();

   private static BlockState yellowPoplar() {
      return AlpineBlocks.yellowPoplarLeaves().defaultBlockState();
   }

   private static BlockState orangePoplar() {
      return AlpineBlocks.orangePoplarLeaves().defaultBlockState();
   }

   private static BlockState redPoplar() {
      return AlpineBlocks.redPoplarLeaves().defaultBlockState();
   }

   static final Codec<CanopyFoliage> CODEC = RecordCodecBuilder.create(
      instance -> foliagePlacerParts(instance).apply(instance, CanopyFoliage::new)
   );

   CanopyFoliage(IntProvider radius, IntProvider offset) {
      super(radius, offset);
   }

   protected FoliagePlacerType<?> type() {
      return AlpineTreeTypes.CANOPY_FOLIAGE;
   }

   public int foliageHeight(RandomSource random, int treeHeight, TreeConfiguration config) {
      return 4;
   }

   protected void createFoliage(
      LevelSimulatedReader level,
      FoliageSetter setter,
      RandomSource random,
      TreeConfiguration config,
      int treeHeight,
      FoliageAttachment attachment,
      int foliageHeight,
      int radius,
      int offset
   ) {
      BlockPos center = attachment.pos().above(offset);
      int code = radius + attachment.radiusOffset();

      if (code >= CanopyTrunk.LARCH_WHOLE_FLAG) {
         this.placeLarchWholeCrown(level, setter, random, config, center, Math.max(8, code - CanopyTrunk.LARCH_WHOLE_FLAG), attachment.doubleTrunk());
      } else if (code >= CanopyTrunk.SPRUCE_PRO_FLAG) {
         this.placeSpruceWholeCrown(level, setter, random, config, center, Math.max(8, code - CanopyTrunk.SPRUCE_PRO_FLAG), attachment.doubleTrunk(), true);
      } else if (code >= CanopyTrunk.SPRUCE_PACK_FLAG) {
         this.placeSpruceWholeCrown(level, setter, random, config, center, Math.max(5, code - CanopyTrunk.SPRUCE_PACK_FLAG), attachment.doubleTrunk(), false);
      } else if (code >= CanopyTrunk.MAPLE_TURNING_FLAG) {
         this.placeMapleCloud(level, setter, random, config, center, Math.max(2, code - CanopyTrunk.MAPLE_TURNING_FLAG), 2);
      } else if (code >= CanopyTrunk.MAPLE_AMBER_FLAG) {
         this.placeMapleCloud(level, setter, random, config, center, Math.max(2, code - CanopyTrunk.MAPLE_AMBER_FLAG), 1);
      } else if (code >= CanopyTrunk.MAPLE_CRIMSON_FLAG) {
         this.placeMapleCloud(level, setter, random, config, center, Math.max(2, code - CanopyTrunk.MAPLE_CRIMSON_FLAG), 0);
      } else if (code >= CanopyTrunk.ASPEN_GOLD_FLAG) {
         this.placeAspenTuft(level, setter, random, config, center, Math.max(1, code - CanopyTrunk.ASPEN_GOLD_FLAG), true);
      } else if (code >= CanopyTrunk.ASPEN_GREEN_FLAG) {
         this.placeAspenTuft(level, setter, random, config, center, Math.max(1, code - CanopyTrunk.ASPEN_GREEN_FLAG), false);
      } else if (code >= CanopyTrunk.POPLAR_CRIMSON_FLAG) {
         this.placePoplarCloud(level, setter, random, config, center, Math.max(2, code - CanopyTrunk.POPLAR_CRIMSON_FLAG), true);
      } else if (code >= CanopyTrunk.POPLAR_GOLD_FLAG) {
         this.placePoplarCloud(level, setter, random, config, center, Math.max(2, code - CanopyTrunk.POPLAR_GOLD_FLAG), false);
      } else if (code >= CanopyTrunk.PINE_CLOUD_FLAG) {
         this.placePineCloud(level, setter, random, config, center, Math.max(1, code - CanopyTrunk.PINE_CLOUD_FLAG));
      } else if (code >= CanopyTrunk.BIRCH_CLOUD_FLAG) {
         this.placeBirchCloud(level, setter, random, config, center, Math.max(1, code - CanopyTrunk.BIRCH_CLOUD_FLAG));
      } else if (code >= CherryBranches.CROWN_FLAG) {
         this.placeCherryCrown(level, setter, random, config, center, Math.max(2, code - CherryBranches.CROWN_FLAG));
      } else if (code >= CanopyTrunk.BROADLEAF_FLAG) {
         this.placeBroadleafCloud(level, setter, random, config, center, Math.max(2, code - CanopyTrunk.BROADLEAF_FLAG));
      } else {
         this.placeSpruceWholeCrown(level, setter, random, config, center, Math.max(6, treeHeight - 3), false, false);
      }
   }

   // =========================================================================
   // 1. CONTINUOUS VOLUMETRIC SPRUCE (Spruce Tree Pack & Spruce Tree Designs PRO)
   // =========================================================================
   private void placeSpruceWholeCrown(
      LevelSimulatedReader level, FoliageSetter setter, RandomSource random, TreeConfiguration config,
      BlockPos crownBase, int crownHeight, boolean isTall, boolean proSpire
   ) {
      long seed = random.nextLong();
      double basePhase = random.nextDouble() * Math.PI * 2.0;
      boolean isYoung = crownHeight <= 15;
      double maxR;
      if (isYoung) {
         // Smoothly proportional slender young / village spruce (never a stubby fat cone!)
         double frac = MathCompat.clamp((crownHeight - 6.0) / 9.0, 0.0, 1.0);
         maxR = (2.45 + 1.45 * frac) + random.nextDouble() * 0.30;
      } else if (proSpire) {
         maxR = (isTall ? 6.0 : 5.0) + random.nextDouble() * 0.5;
      } else {
         maxR = (isTall ? 6.3 : 5.4) + random.nextDouble() * 0.5;
      }
      int bound = Math.min(7, (int)Math.ceil(maxR) + 1);
      double tierPeriod = isYoung ? 2.35 : (proSpire ? 2.65 : 2.85);
      double droopFactor = isYoung ? 0.16 : (proSpire ? 0.24 : 0.20);
      MutableBlockPos pos = new MutableBlockPos();

      for (int y = -1; y <= crownHeight + 1; y++) {
         for (int dz = -bound; dz <= bound; dz++) {
            for (int dx = -bound; dx <= bound; dx++) {
               double dist = Math.sqrt(dx * dx + dz * dz);
               if (dist > maxR + 0.8) {
                  continue;
               }
               // True drooping bough geometry: outer tips sit lower than trunk attachment
               double yEff = y + droopFactor * dist;
               double t = yEff / crownHeight;
               if (t < -0.06 || t > 1.02) {
                  continue;
               }
               double tc = MathCompat.clamp(t, 0.0, 1.0);
               // Full, stately alpine cone: keeps real boughs all the way to 90% height (no skinny 12-block pole!)
               double taper = isYoung
                  ? Math.pow(1.0 - tc, 0.78)
                  : (proSpire
                     ? Math.pow(1.0 - tc, 0.76) * (1.0 + 0.08 * Math.pow(1.0 - tc, 2.0))
                     : Math.pow(1.0 - tc, 0.72) * (0.96 + 0.14 * Math.sin(tc * Math.PI * 0.85)));
               double envelope = maxR * taper + (isYoung ? (tc < 0.86 ? 0.62 : 0.26) : (tc < 0.88 ? 0.75 : 0.35));

               double tierPos = yEff / tierPeriod;
               int tierIdx = (int)Math.floor(tierPos);
               double tierFrac = tierPos - tierIdx;
               // Distinct horizontal bough shelves with shadow crevices between whorls
               double shelf = proSpire
                  ? (0.64 + 0.42 * Math.cos(tierFrac * Math.PI * 2.0))
                  : (0.78 + 0.26 * Math.cos(tierFrac * Math.PI * 2.0));

               double angle = Math.atan2(dz, dx);
               double whorlPhase = basePhase + tierIdx * GOLDEN_ANGLE;
               int arms = tc < 0.48 ? 6 : (tc < 0.82 ? 5 : 4);
               int wx = crownBase.getX() + dx;
               int wz = crownBase.getZ() + dz;
               double noise = TerrainNoise.sample(seed ^ (tierIdx * 41L), wx, wz, 2.7);
               double armMod = (proSpire ? 0.84 : 0.88) + 0.22 * Math.cos((angle + whorlPhase) * arms) + 0.12 * noise;

               double reach = envelope * shelf * armMod;
               double innerCore = tc < 0.86 ? Math.max(1.05, envelope * (proSpire ? 0.46 : 0.60)) : (tc < 0.95 ? 1.05 : 0.0);
               if (dist <= Math.max(reach, innerCore)) {
                  tryPlaceLeaf(level, setter, random, config, pos.set(wx, crownBase.getY() + y, wz));
               }
            }
         }
      }

      // Crisp 3-block evergreen spire tip
      int topY = crownBase.getY() + crownHeight;
      tryPlaceLeaf(level, setter, random, config, pos.set(crownBase.getX(), topY + 1, crownBase.getZ()));
      tryPlaceLeaf(level, setter, random, config, pos.set(crownBase.getX(), topY + 2, crownBase.getZ()));
      tryPlaceLeaf(level, setter, random, config, pos.set(crownBase.getX(), topY + 3, crownBase.getZ()));
      placeCardinal(level, setter, random, config, pos.set(crownBase.getX(), topY + 1, crownBase.getZ()), 0.85F);
      placeCardinal(level, setter, random, config, pos.set(crownBase.getX(), topY, crownBase.getZ()), 1.0F);
   }

   // =========================================================================
   // 2. FEATHERY AUTUMN LARCH (Pine Tree Pack — Orange Trees)
   // =========================================================================
   private void placeLarchWholeCrown(
      LevelSimulatedReader level, FoliageSetter setter, RandomSource random, TreeConfiguration config,
      BlockPos crownBase, int crownHeight, boolean isTall
   ) {
      long seed = random.nextLong();
      double basePhase = random.nextDouble() * Math.PI * 2.0;
      BlockState baseLeaf = config.foliageProvider.getState(random, crownBase);
      boolean isOrangeBase = baseLeaf.is(AlpineBlocks.orangePoplarLeaves());

      double maxR = (isTall ? 5.5 : 4.6) + random.nextDouble() * 0.5;
      int bound = Math.min(7, (int)Math.ceil(maxR) + 1);
      double tierPeriod = 2.55;
      MutableBlockPos pos = new MutableBlockPos();

      for (int y = -1; y <= crownHeight + 1; y++) {
         for (int dz = -bound; dz <= bound; dz++) {
            for (int dx = -bound; dx <= bound; dx++) {
               double dist = Math.sqrt(dx * dx + dz * dz);
               if (dist > maxR + 0.7) {
                  continue;
               }
               double yEff = y + 0.20 * dist;
               double t = yEff / crownHeight;
               if (t < -0.05 || t > 1.02) {
                  continue;
               }
               double tc = MathCompat.clamp(t, 0.0, 1.0);
               double envelope = maxR * Math.pow(1.0 - tc, 0.78) + (tc < 0.85 ? 0.65 : 0.20);

               double tierPos = yEff / tierPeriod;
               int tierIdx = (int)Math.floor(tierPos);
               double tierFrac = tierPos - tierIdx;
               double shelf = 0.72 + 0.34 * Math.cos(tierFrac * Math.PI * 2.0);

               double angle = Math.atan2(dz, dx);
               int arms = tc < 0.52 ? 5 : 4;
               int wx = crownBase.getX() + dx;
               int wz = crownBase.getZ() + dz;
               double noise = TerrainNoise.sample(seed ^ (tierIdx * 53L), wx, wz, 2.4);
               double reach = envelope * shelf * (0.86 + 0.22 * Math.cos((angle + basePhase + tierIdx * GOLDEN_ANGLE) * arms) + 0.14 * noise);
               double innerCore = tc < 0.82 ? Math.max(1.05, envelope * 0.54) : (tc < 0.96 ? 1.05 : 0.0);

               if (dist <= Math.max(reach, innerCore) && !(dist > reach * 0.88 && noise < -0.35)) {
                  double shade = tc * 0.35 + (dist / Math.max(1.0, maxR)) * 0.25 + TerrainNoise.sample(seed ^ 191L, wx, wz, 3.1) * 0.45;
                  BlockState leaf;
                  if (isOrangeBase) {
                     leaf = shade > 0.34 ? yellowPoplar() : (shade < -0.18 ? redPoplar() : orangePoplar());
                  } else {
                     leaf = shade < -0.05 ? orangePoplar() : yellowPoplar();
                  }
                  placeCustomLeaf(level, setter, pos.set(wx, crownBase.getY() + y, wz), leaf);
               }
            }
         }
      }

      // Clean conical glowing tip right below the fence pinnacle (no bunny ears!)
      int topY = crownBase.getY() + crownHeight;
      BlockState tipLeaf = isOrangeBase ? orangePoplar() : yellowPoplar();
      placeCustomLeaf(level, setter, pos.set(crownBase.getX(), topY, crownBase.getZ()), tipLeaf);
      placeCustomLeaf(level, setter, pos.set(crownBase.getX(), topY + 1, crownBase.getZ()), isOrangeBase ? yellowPoplar() : tipLeaf);
   }

   // =========================================================================
   // 3. WEEPING SILVER BIRCH CANOPY CLUSTERS (Betula pendula / Берёза повислая)
   // Airy dappled crown puffs with signature cascading 1-4 block vertical weeping
   // leaf curtains hanging cleanly from the outer rim (100% attached, never floating!)
   // and subtle inner oak_leaves shading for rich 3D depth!
   // =========================================================================
   private void placeBirchCloud(
      LevelSimulatedReader level, FoliageSetter setter, RandomSource random, TreeConfiguration config, BlockPos center, int radius
   ) {
      long seed = random.nextLong();
      double rot = random.nextDouble() * Math.PI;
      double cos = Math.cos(rot);
      double sin = Math.sin(rot);
      double rx = radius <= 1 ? 1.65 : (radius == 2 ? 2.25 : 2.85);
      double rz = rx * (0.82 + random.nextDouble() * 0.16);
      double ryTop = radius <= 1 ? 1.45 : (radius == 2 ? 1.85 : 2.20);
      double ryBot = radius <= 1 ? 0.65 : 0.90;
      int bound = (int)Math.ceil(rx) + 1;
      int yMin = -(int)Math.ceil(ryBot);
      int yMax = (int)Math.ceil(ryTop);
      MutableBlockPos pos = new MutableBlockPos();

      for (int dz = -bound; dz <= bound; dz++) {
         for (int dx = -bound; dx <= bound; dx++) {
            double u = (dx * cos + dz * sin) / rx;
            double w = (dz * cos - dx * sin) / rz;
            double h2 = u * u + w * w;
            if (h2 > 1.24) {
               continue;
            }
            int wx = center.getX() + dx;
            int wz = center.getZ() + dz;
            double billow = TerrainNoise.sample(seed, wx, wz, 2.3) * 0.28;
            int lowestDy = Integer.MAX_VALUE;
            for (int dy = yMin; dy <= yMax; dy++) {
               double ry = dy >= 0 ? ryTop : ryBot;
               double v = dy / ry;
               double dist2 = h2 + v * v;
               double edge = TerrainNoise.sample(seed ^ (dy * 37L), wx, wz, 1.9) * 0.20;
               if (dist2 < 0.96 + billow + edge) {
                  // Airy dappled silver-birch foliage
                  if (dist2 > 0.72 && random.nextFloat() < 0.16F) {
                     continue;
                  }
                  // Keep inner center-bottom open so white birch trunk & arching limbs shine cleanly through
                  if (dy < 0 && h2 < 0.28) {
                     continue;
                  }
                  BlockState leaf = (dy <= 0 && h2 < 0.36 && random.nextFloat() < 0.28F) ? OAK_LEAVES : BIRCH_LEAVES;
                  if (placeCustomLeaf(level, setter, pos.set(wx, center.getY() + dy, wz), leaf)) {
                     lowestDy = Math.min(lowestDy, dy);
                  }
               }
            }
            // Iconic Silver Birch cascading weeping leaf strands hanging down from outer perimeter!
            if (lowestDy != Integer.MAX_VALUE && h2 > 0.36 && h2 < 1.06) {
               double curtain = TerrainNoise.sample(seed ^ 911L, wx, wz, 1.7);
               if (curtain > -0.10) {
                  int maxDrop = radius >= 3 ? 3 : (radius == 2 ? 3 : 2);
                  int strandLen = 1 + (int)Math.floor(MathCompat.clamp((curtain + 0.10) / 0.88, 0.0, 0.99) * maxDrop);
                  if (random.nextFloat() < 0.68F) {
                     for (int drop = 1; drop <= strandLen; drop++) {
                        if (!placeCustomLeaf(level, setter, pos.set(wx, center.getY() + lowestDy - drop, wz), BIRCH_LEAVES)) {
                           break;
                        }
                     }
                  }
               }
            }
         }
      }
   }

   // =========================================================================
   // 4. POPLAR MULTI-SHADE AUTUMN CLOUDS (Poplar Tree Pack — 4 archetypes!)
   // =========================================================================
   private void placePoplarCloud(
      LevelSimulatedReader level, FoliageSetter setter, RandomSource random, TreeConfiguration config, BlockPos center, int radius, boolean crimson
   ) {
      long seed = random.nextLong();
      double rot = random.nextDouble() * Math.PI;
      double cos = Math.cos(rot);
      double sin = Math.sin(rot);
      double rx = radius + 0.50;
      double rz = rx * (0.78 + random.nextDouble() * 0.18);
      double ryTop = Math.max(1.55, radius * 0.68);
      double ryBot = Math.max(0.85, radius * 0.40);
      int bound = radius + 1;
      int yMin = -(int)Math.ceil(ryBot);
      int yMax = (int)Math.ceil(ryTop);
      MutableBlockPos pos = new MutableBlockPos();

      for (int dz = -bound; dz <= bound; dz++) {
         for (int dx = -bound; dx <= bound; dx++) {
            double u = (dx * cos + dz * sin) / rx;
            double w = (dz * cos - dx * sin) / rz;
            double h2 = u * u + w * w;
            if (h2 > 1.28) {
               continue;
            }
            int wx = center.getX() + dx;
            int wz = center.getZ() + dz;
            double billow = TerrainNoise.sample(seed, wx, wz, 2.5) * 0.28;
            for (int dy = yMin; dy <= yMax; dy++) {
               double ry = dy >= 0 ? ryTop : ryBot;
               double v = dy / ry;
               double dist2 = h2 + v * v;
               double surface = TerrainNoise.sample(seed ^ (dy * 29L), wx, wz, 2.0) * 0.18;
               if (dist2 < 0.96 + billow + surface) {
                  // Lifted underside so slender white/poplar stems shine cleanly between layered tiers
                  if (dy < 0 && h2 < 0.32) {
                     continue;
                  }
                  // Slight crisp edge texture like Poplar Tree Pack
                  if (dist2 > 0.76 && random.nextFloat() < 0.18F) {
                     continue;
                  }
                  double tone = (dy / Math.max(1.0, ryTop)) * 0.55 + TerrainNoise.sample(seed ^ 523L, wx, wz, 3.0) * 0.45;
                  BlockState leaf;
                  if (crimson) {
                     leaf = tone < -0.08 ? redPoplar() : (tone < 0.34 ? orangePoplar() : yellowPoplar());
                  } else {
                     leaf = tone < -0.10 ? orangePoplar() : yellowPoplar();
                  }
                  placeCustomLeaf(level, setter, pos.set(wx, center.getY() + dy, wz), leaf);
               }
            }
         }
      }
   }

   // =========================================================================
   // 5. SCULPTED FLUFFY PINE NEEDLE TUFTS (Scots Pine & Ponderosa Pine!)
   // Chunky, rounded-irregular conifer tufts with ragged needle edges and subtle
   // air pockets so light filters through the pine needles (NEVER flat acacia slabs!).
   // =========================================================================
   private void placePineCloud(
      LevelSimulatedReader level, FoliageSetter setter, RandomSource random, TreeConfiguration config, BlockPos center, int radius
   ) {
      long seed = random.nextLong();
      double rot = random.nextDouble() * Math.PI;
      double cos = Math.cos(rot);
      double sin = Math.sin(rot);
      double rx = radius == 1 ? 1.85 : (radius == 2 ? 2.65 : 3.45);
      double rz = rx * (0.78 + random.nextDouble() * 0.18);
      double ryTop = radius == 1 ? 1.65 : (radius == 2 ? 2.05 : 2.55);
      double ryBot = radius == 1 ? 0.90 : (radius == 2 ? 1.15 : 1.40);
      int bound = (int)Math.ceil(rx) + 1;
      int yMin = -(int)Math.ceil(ryBot);
      int yMax = (int)Math.ceil(ryTop);
      MutableBlockPos pos = new MutableBlockPos();

      for (int dz = -bound; dz <= bound; dz++) {
         for (int dx = -bound; dx <= bound; dx++) {
            double u = (dx * cos + dz * sin) / rx;
            double w = (dz * cos - dx * sin) / rz;
            double h2 = u * u + w * w;
            if (h2 > 1.32) {
               continue;
            }
            int wx = center.getX() + dx;
            int wz = center.getZ() + dz;
            double angle = Math.atan2(dz, dx) + rot;
            double lobes = 0.18 * Math.cos(angle * 4.0) + TerrainNoise.sample(seed, wx, wz, 2.3) * 0.34;
            int lowestDy = Integer.MAX_VALUE;
            for (int dy = yMin; dy <= yMax; dy++) {
               double ry = dy >= 0 ? ryTop : ryBot;
               double v = dy / ry;
               double dist2 = h2 + v * v;
               double surface = TerrainNoise.sample(seed ^ (dy * 43L), wx, wz, 1.9) * 0.24;
               if (dist2 < 0.96 + lobes + surface) {
                  // Subtle ragged pine-needle porosity on outer shell so sunlight filters through
                  if (dist2 > 0.72 && random.nextFloat() < 0.16F) {
                     continue;
                  }
                  if (tryPlaceLeaf(level, setter, random, config, pos.set(wx, center.getY() + dy, wz))) {
                     lowestDy = Math.min(lowestDy, dy);
                  }
               }
            }
            // Attached drooping pine-needle tip on outer rim (never floating!)
            if (lowestDy != Integer.MAX_VALUE && h2 > 0.55 && h2 < 1.00 && lobes > 0.12 && random.nextFloat() < 0.35F) {
               tryPlaceLeaf(level, setter, random, config, pos.set(wx, center.getY() + lowestDy - 1, wz));
            }
         }
      }
   }

   // =========================================================================
   // 6. SCULPTED BILLOWING OAK CLOUD CLUSTERS (Spreading English / Alpine Oak!)
   // Lifted vaulted underside so crooked gnarled oak limbs shine underneath,
   // sculpted scalloped lobes & dappled light (NO giant blocky broccoli cube!).
   // =========================================================================
   private void placeBroadleafCloud(
      LevelSimulatedReader level, FoliageSetter setter, RandomSource random, TreeConfiguration config, BlockPos center, int radius
   ) {
      long seed = random.nextLong();
      double rot = random.nextDouble() * Math.PI;
      double cos = Math.cos(rot);
      double sin = Math.sin(rot);
      double rx = radius <= 2 ? 2.75 : (radius == 3 ? 3.55 : 4.0);
      double rz = rx * (0.84 + random.nextDouble() * 0.14);
      double ryTop = radius <= 2 ? 2.15 : (radius == 3 ? 2.75 : 3.05);
      double ryBot = radius <= 2 ? 0.88 : (radius == 3 ? 1.12 : 1.25);
      int bound = (int)Math.ceil(rx) + 1;
      int yMin = -(int)Math.ceil(ryBot);
      int yMax = (int)Math.ceil(ryTop);
      MutableBlockPos pos = new MutableBlockPos();

      for (int dz = -bound; dz <= bound; dz++) {
         for (int dx = -bound; dx <= bound; dx++) {
            double u = (dx * cos + dz * sin) / rx;
            double w = (dz * cos - dx * sin) / rz;
            double h2 = u * u + w * w;
            if (h2 > 1.30) {
               continue;
            }
            int wx = center.getX() + dx;
            int wz = center.getZ() + dz;
            double angle = Math.atan2(dz, dx) + rot;
            double billow = 0.16 * Math.cos(angle * 3.0) + TerrainNoise.sample(seed, wx, wz, 2.5) * 0.30;
            int lowestDy = Integer.MAX_VALUE;
            for (int dy = yMin; dy <= yMax; dy++) {
               double ry = dy >= 0 ? ryTop : ryBot;
               double v = dy / ry;
               double dist2 = h2 + v * v;
               double surface = TerrainNoise.sample(seed ^ (dy * 31L), wx, wz, 1.9) * 0.22;
               if (dist2 < 0.96 + billow + surface) {
                  // Keep center-bottom vaulted & open so gnarled crooked oak limbs stand out clearly
                  if (dy < 0 && h2 < 0.34) {
                     continue;
                  }
                  // Dappled airy outer rim so sunlight filters cleanly through oak leaves
                  if (dist2 > 0.76 && random.nextFloat() < 0.16F) {
                     continue;
                  }
                  if (tryPlaceLeaf(level, setter, random, config, pos.set(wx, center.getY() + dy, wz))) {
                     lowestDy = Math.min(lowestDy, dy);
                  }
               }
            }
            // Attached graceful hanging outer oak leaf sprig (never disconnected!)
            if (lowestDy != Integer.MAX_VALUE && h2 > 0.58 && h2 < 0.98 && billow > 0.12 && random.nextFloat() < 0.26F) {
               tryPlaceLeaf(level, setter, random, config, pos.set(wx, center.getY() + lowestDy - 1, wz));
            }
         }
      }
   }

   // =========================================================================
   // 6B. SHIMMERING QUAKING ASPEN VERTICAL TUFTS (Осина)
   // Narrow vertical flame/teardrop clusters with 22% airy quaking light gaps.
   //   gold=false: Sunlit green-gold aspen (birch_leaves kissed with yellow_poplar tips)
   //   gold=true:  Glowing autumn gold aspen (yellow_poplar + warm orange_poplar shadows)
   // =========================================================================
   private void placeAspenTuft(
      LevelSimulatedReader level, FoliageSetter setter, RandomSource random, TreeConfiguration config, BlockPos center, int radius, boolean gold
   ) {
      long seed = random.nextLong();
      double rot = random.nextDouble() * Math.PI;
      double cos = Math.cos(rot);
      double sin = Math.sin(rot);
      double rx = radius <= 1 ? 1.48 : (radius == 2 ? 1.95 : 2.35);
      double rz = rx * (0.84 + random.nextDouble() * 0.14);
      double ryTop = radius <= 1 ? 2.15 : (radius == 2 ? 2.75 : 3.20);
      double ryBot = radius <= 1 ? 1.05 : 1.35;
      int bound = (int)Math.ceil(rx) + 1;
      int yMin = -(int)Math.ceil(ryBot);
      int yMax = (int)Math.ceil(ryTop);
      MutableBlockPos pos = new MutableBlockPos();

      for (int dz = -bound; dz <= bound; dz++) {
         for (int dx = -bound; dx <= bound; dx++) {
            double u = (dx * cos + dz * sin) / rx;
            double w = (dz * cos - dx * sin) / rz;
            double h2 = u * u + w * w;
            if (h2 > 1.25) {
               continue;
            }
            int wx = center.getX() + dx;
            int wz = center.getZ() + dz;
            double billow = TerrainNoise.sample(seed, wx, wz, 2.2) * 0.28;
            for (int dy = yMin; dy <= yMax; dy++) {
               double ry = dy >= 0 ? ryTop : ryBot;
               double v = dy / ry;
               // Subtle upward teardrop taper on top half
               double taper = dy > 0 ? (1.0 + 0.25 * (dy / ryTop)) : 1.0;
               double dist2 = h2 * taper + v * v;
               double edge = TerrainNoise.sample(seed ^ (dy * 41L), wx, wz, 1.8) * 0.22;
               if (dist2 < 0.95 + billow + edge) {
                  // Shimmering airy outer quaking-aspen leaves
                  if (dist2 > 0.66 && random.nextFloat() < 0.22F) {
                     continue;
                  }
                  double tone = (dy / Math.max(1.0, ryTop)) * 0.50 + Math.sqrt(h2) * 0.22 + TerrainNoise.sample(seed ^ 719L, wx, wz, 2.8) * 0.42;
                  BlockState leaf;
                  if (gold) {
                     leaf = tone < -0.22 ? orangePoplar() : yellowPoplar();
                  } else {
                     leaf = tone > 0.30 ? yellowPoplar() : BIRCH_LEAVES;
                  }
                  placeCustomLeaf(level, setter, pos.set(wx, center.getY() + dy, wz), leaf);
               }
            }
         }
      }
   }

   // =========================================================================
   // 6C. FIERY LAYERED MAPLE CROWN CLUSTERS (Клён)
   // Rich bulbous scalloped maple domes with sun-to-shadow autumn gradients:
   //   palette 0: Crimson-Scarlet Red Maple (red -> orange -> yellow sunlit top)
   //   palette 1: Golden-Amber Sugar Maple (orange -> yellow, deep red shadow flecks)
   //   palette 2: Turning Green-to-Crimson Maple (oak green core -> orange -> scarlet tips)
   // =========================================================================
   private void placeMapleCloud(
      LevelSimulatedReader level, FoliageSetter setter, RandomSource random, TreeConfiguration config, BlockPos center, int radius, int palette
   ) {
      long seed = random.nextLong();
      double rot = random.nextDouble() * Math.PI;
      double cos = Math.cos(rot);
      double sin = Math.sin(rot);
      double rx = radius <= 2 ? 2.55 : 3.25;
      double rz = rx * (0.84 + random.nextDouble() * 0.14);
      double ryTop = radius <= 2 ? 2.05 : 2.55;
      double ryBot = radius <= 2 ? 0.95 : 1.25;
      int bound = (int)Math.ceil(rx) + 1;
      int yMin = -(int)Math.ceil(ryBot);
      int yMax = (int)Math.ceil(ryTop);
      MutableBlockPos pos = new MutableBlockPos();

      for (int dz = -bound; dz <= bound; dz++) {
         for (int dx = -bound; dx <= bound; dx++) {
            double u = (dx * cos + dz * sin) / rx;
            double w = (dz * cos - dx * sin) / rz;
            double h2 = u * u + w * w;
            if (h2 > 1.30) {
               continue;
            }
            int wx = center.getX() + dx;
            int wz = center.getZ() + dz;
            double angle = Math.atan2(dz, dx) + rot;
            double lobes = 0.14 * Math.cos(angle * 5.0) + TerrainNoise.sample(seed, wx, wz, 2.4) * 0.30;
            int lowestDy = Integer.MAX_VALUE;
            for (int dy = yMin; dy <= yMax; dy++) {
               double ry = dy >= 0 ? ryTop : ryBot;
               double v = dy / ry;
               double dist2 = h2 + v * v;
               double surface = TerrainNoise.sample(seed ^ (dy * 37L), wx, wz, 1.9) * 0.20;
               if (dist2 < 0.98 + lobes + surface) {
                  // Lifted underside pocket so dark forked maple skeleton gleams underneath
                  if (dy < 0 && h2 < 0.28) {
                     continue;
                  }
                  if (dist2 > 0.78 && random.nextFloat() < 0.14F) {
                     continue;
                  }
                  double tone = (dy / Math.max(1.0, ryTop)) * 0.48 + Math.sqrt(h2) * 0.26 + TerrainNoise.sample(seed ^ 863L, wx, wz, 2.9) * 0.44;
                  BlockState leaf;
                  if (palette == 0) {
                     leaf = tone < 0.18 ? redPoplar() : (tone < 0.58 ? orangePoplar() : yellowPoplar());
                  } else if (palette == 1) {
                     leaf = tone < -0.22 ? redPoplar() : (tone < 0.28 ? orangePoplar() : yellowPoplar());
                  } else {
                     leaf = tone < 0.04 ? OAK_LEAVES : (tone < 0.36 ? orangePoplar() : redPoplar());
                  }
                  if (placeCustomLeaf(level, setter, pos.set(wx, center.getY() + dy, wz), leaf)) {
                     lowestDy = Math.min(lowestDy, dy);
                  }
               }
            }
            // Attached scalloped lower maple leaf fringe (never floating!)
            if (lowestDy != Integer.MAX_VALUE && h2 > 0.55 && h2 < 0.98 && lobes > 0.10 && random.nextFloat() < 0.26F) {
               BlockState fringe = palette == 1 ? orangePoplar() : (palette == 2 ? orangePoplar() : redPoplar());
               placeCustomLeaf(level, setter, pos.set(wx, center.getY() + lowestDy - 1, wz), fringe);
            }
         }
      }
   }

   // =========================================================================
   // 7. CALVEN CHERRY BLOSSOM CLOUD PADS
   // =========================================================================
   private void placeCherryCrown(
      LevelSimulatedReader level, FoliageSetter setter, RandomSource random, TreeConfiguration config, BlockPos center, int radius
   ) {
      long seed = random.nextLong();
      double rot = random.nextDouble() * Math.PI;
      double cos = Math.cos(rot);
      double sin = Math.sin(rot);
      double rx = radius + 0.55;
      double rz = rx * (0.76 + random.nextDouble() * 0.18);
      double ryTop = radius >= 4 ? 1.95 : 1.50;
      double ryBot = radius >= 4 ? 0.95 : 0.80;
      MutableBlockPos pos = new MutableBlockPos();

      for (int dz = -radius - 1; dz <= radius + 1; dz++) {
         for (int dx = -radius - 1; dx <= radius + 1; dx++) {
            double u = (dx * cos + dz * sin) / rx;
            double w = (dz * cos - dx * sin) / rz;
            double h2 = u * u + w * w;
            if (h2 > 1.30) {
               continue;
            }
            int wx = center.getX() + dx;
            int wz = center.getZ() + dz;
            double padNoise = TerrainNoise.sample(seed, wx, wz, 2.7) * 0.28;
            double lift = 0.45 + TerrainNoise.sample(seed ^ 81L, wx, wz, 3.2) * 0.85;

            for (int dy = -1; dy <= 3; dy++) {
               double ry = dy < lift ? ryBot : ryTop;
               double v = (dy - lift) / ry;
               double dist2 = h2 + v * v;
               double detail = TerrainNoise.sample(seed ^ (dy * 29L), wx, wz, 1.9) * 0.20;
               double threshold = 0.95 + padNoise + detail + (random.nextDouble() - 0.5) * 0.18;
               int manhattan = Math.abs(dx) + Math.abs(dz) + Math.abs(dy);
               if (dist2 < threshold && manhattan <= radius + 2) {
                  // Clean lifted underside so dark cherry_wood & cherry_fence branches pop dramatically
                  if (dy >= 0 || h2 > 0.52 || random.nextFloat() < 0.22F) {
                     tryPlaceLeaf(level, setter, random, config, pos.set(wx, center.getY() + dy, wz));
                  }
               }
            }

            if (h2 > 0.76 && h2 < 1.15 && random.nextFloat() < 0.14F) {
               tryPlaceLeaf(level, setter, random, config, pos.set(wx, center.getY() - 1, wz));
            }
         }
      }
   }

   private static boolean placeCustomLeaf(LevelSimulatedReader level, FoliageSetter setter, BlockPos pos, BlockState state) {
      if (!TreeFeature.validTreePos(level, pos)) {
         return false;
      }
      if (state.hasProperty(BlockStateProperties.WATERLOGGED)) {
         state = state.setValue(BlockStateProperties.WATERLOGGED, level.isStateAtPosition(pos, s -> s.getFluidState().isSourceOfType(Fluids.WATER)));
      }
      setter.set(pos, state);
      return true;
   }

   private static void placeCardinal(
      LevelSimulatedReader level, FoliageSetter setter, RandomSource random, TreeConfiguration config, BlockPos pos, float chance
   ) {
      if (chance >= 1.0F || random.nextFloat() < chance) {
         tryPlaceLeaf(level, setter, random, config, pos.offset(1, 0, 0));
      }
      if (chance >= 1.0F || random.nextFloat() < chance) {
         tryPlaceLeaf(level, setter, random, config, pos.offset(-1, 0, 0));
      }
      if (chance >= 1.0F || random.nextFloat() < chance) {
         tryPlaceLeaf(level, setter, random, config, pos.offset(0, 0, 1));
      }
      if (chance >= 1.0F || random.nextFloat() < chance) {
         tryPlaceLeaf(level, setter, random, config, pos.offset(0, 0, -1));
      }
   }

   protected boolean shouldSkipLocation(RandomSource random, int dx, int dy, int dz, int radius, boolean doubleTrunk) {
      int d2 = dx * dx + dz * dz;
      return d2 > radius * radius + 1 || d2 > 1 && d2 >= radius * radius && random.nextFloat() < 0.34F;
   }
}
