package dev.terraalpina.minecraft;

import dev.terraalpina.terrain.ClimateEngine;
import dev.terraalpina.terrain.RegionMap;
import dev.terraalpina.terrain.TerrainGenerator;
import dev.terraalpina.terrain.TerrainNoise;
import dev.terraalpina.terrain.WorldHeightField;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** A thin, dry surface apron downhill of exposed parent rock; never changes ground geometry. */
final class CliffTalus {
   // TerrainGenerator owns 512x512 regions. Their short interpolation halo cannot cover our entire trace.
   private static final int REGION_SHIFT = 9;
   private static final int[] SEARCH = { 6, 11, 17, 24, 32, 39 };

   private CliffTalus() {
   }

   static BlockState skin(TerrainGenerator terrain, RegionMap region, ClimateEngine climate, long seed, int x, int z, int y,
                          int water, double sw, double vw, BlockState original) {
      Hit hit = trace(terrain, region, climate, seed, x, z, y, water, sw, vw, original);
      return hit == null ? original : hit.material;
   }

   static Hit trace(TerrainGenerator terrain, RegionMap region, ClimateEngine climate, long seed, int x, int z, int y,
                    int water, double sw, double vw, BlockState original) {
      if (!region.gradedShores() || y < 97 || water >= y || !isRockyApron(original)) return null;
      double slope = region.slopeAt(x, z);
      if (slope < 0.26 || slope > 0.87) return null;

      // Broad lobes broken up by coherent small stone packets. No independent per-column coin flip.
      double packets = 0.60 * TerrainNoise.sample(seed + 8131L, x, z, 17.0)
         + 0.40 * TerrainNoise.sample(seed + 8132L, x, z, 5.0);
      if (packets < -0.035 || isWetMargin(region, x, z, y, water)
          || (vw > 0.35 && WorldHeightField.geothermalBasinMask(seed, x, z) > 0.07)) return null;
      if (y >= localSnowLine(region, climate, seed, x, z, sw, vw) - 19.0) return null;
      // Do not repurpose the shallow alpha5 shelf surfaces that can support soil or roots.
      if (slope < 0.58 && MountainShelf.seating(region, x, z, y, slope) > 0.20) return null;

      double gx = region.heightAt(x + 3, z) - region.heightAt(x - 3, z);
      double gz = region.heightAt(x, z + 3) - region.heightAt(x, z - 3);
      double magnitude = Math.hypot(gx, gz);
      if (magnitude < 0.9) return null;
      double ux = gx / magnitude, uz = gz / magnitude;
      double start = region.heightAt(x, z);
      double prev = start;
      for (int d : SEARCH) {
         double taper = TerrainNoise.smooth(7.0, 40.0, d);
         if (packets < -0.035 + 0.36 * taper) break;
         int px = x + (int)Math.round(ux * d), pz = z + (int)Math.round(uz * d);
         RegionMap parentRegion = at(terrain, region, x, z, px, pz);
         double h = parentRegion.heightAt(px, pz);
         int py = (int)Math.floor(h), pw = parentRegion.waterAt(px, pz);
         // A reverse slope or water breaks the gravity-connected path; do not jump across it.
         if (h < prev - 0.65 || h < start + d * 0.15 || pw >= py) break;
         prev = h;
         if (h - start < 7.0 || parentRegion.slopeAt(px, pz) < 1.16) continue;
         // Verify a rising wall along this catchment rather than a steep side slope next to it.
         double lip = heightAt(terrain, parentRegion, px, pz, px + (int)Math.round(ux * 2.0), pz + (int)Math.round(uz * 2.0));
         double foot = heightAt(terrain, parentRegion, px, pz, px - (int)Math.round(ux * 2.0), pz - (int)Math.round(uz * 2.0));
         if (lip - foot < 3.2 || isWetMargin(parentRegion, px, pz, py, pw)) continue;

         double ps = parentRegion.scottishWeightAt(px, pz), pv = parentRegion.volcanicWeightAt(px, pz);
         if (pv > 0.35 && WorldHeightField.geothermalBasinMask(seed, px, pz) > 0.07) return null;
         BlockState parent = originalGround(parentRegion, climate, seed, px, pz, py, pw, ps, pv);
         BlockState fragments = fragments(parent);
         // This is the first exposed wall, so a non-rocky/snowy source is a negative, not a reason to route behind it.
         if (fragments == null || fragments == original || !dryConnection(terrain, region, x, z, px, pz, d, start)) return null;
         return new Hit(px, py, pz, d, parent, fragments);
      }
      return null;
   }

   private static RegionMap at(TerrainGenerator t, RegionMap here, int x, int z, int nx, int nz) {
      return (x >> REGION_SHIFT) == (nx >> REGION_SHIFT) && (z >> REGION_SHIFT) == (nz >> REGION_SHIFT) ? here : t.regionAt(nx, nz);
   }

   private static double heightAt(TerrainGenerator t, RegionMap here, int x, int z, int nx, int nz) {
      return at(t, here, x, z, nx, nz).heightAt(nx, nz);
   }

   private static boolean dryConnection(TerrainGenerator terrain, RegionMap region, int x, int z, int px, int pz, int reach, double start) {
      // Only after finding a plausible source: audit every intervening step for narrow water or an intervening ridge.
      double prev = start;
      for (int step = 1; step <= reach; step++) {
         int nx = x + (int)Math.round((px - x) * ((double)step / reach));
         int nz = z + (int)Math.round((pz - z) * ((double)step / reach));
         RegionMap next = at(terrain, region, x, z, nx, nz);
         double level = next.heightAt(nx, nz);
         if (level < prev - 0.75 || next.waterAt(nx, nz) >= Math.floor(level)) return false;
         prev = level;
      }
      return true;
   }

   private static boolean isWetMargin(RegionMap region, int x, int z, int y, int water) {
      if (water > 0 && y <= water + 6) return true;
      int shore = region.shoreLevelAt(x, z);
      return shore > 0 && y <= shore + 8;
   }

   private static double localSnowLine(RegionMap region, ClimateEngine climate, long seed,
                                       int x, int z, double sw, double vw) {
      double slopeOffset = Math.clamp(-28.0 * region.curvatureAt(x, z) - 6.0 * region.detailAt(x, z), -44.0, 82.0);
      return ScottishSurface.effectiveSnowLine(climate, x, z, Math.min(1.0, sw + vw)) - slopeOffset
         + 22.0 * region.aspectAt(x, z) + 7.0 * TerrainNoise.sample(seed + 617L, x, z, 37.0);
   }

   static BlockState originalGround(RegionMap region, ClimateEngine climate, long seed, int x, int z, int y,
                                    int water, double sw, double vw) {
      boolean local = sw > 0.001 || vw > 0.001;
      BlockState old = local ? ScottishSurface.skin(region, climate, seed, x, z, y, water, sw, vw)
         : SurfaceGenerator.skin(region, climate, seed, x, z, y, water);
      int strata = climate.layered() ? SurfaceGenerator.strataAt(region, climate, seed, x, z, y, old)
         : SurfaceGenerator.NO_STRATA;
      int bedrock = SurfaceGenerator.bedrockDepth(seed, x, z);
      return local ? ScottishSurface.ground(old, 0, y, y, seed, x, z, bedrock, -64, strata, sw, vw,region.atlanticHighlands(),region.atlanticRelief()&&region.atlanticReliefWeight(x,z)>.24)
         : SurfaceGenerator.ground(old, 0, y, bedrock, -64, strata);
   }

   private static boolean isRockyApron(BlockState block) {
      // Only give existing bare or loose stony ground a local rock provenance; never consume turf or dirt.
      return block.is(Blocks.GRAVEL) || block.is(Blocks.COBBLESTONE) || block.is(Blocks.COBBLED_DEEPSLATE)
         || block.is(Blocks.STONE) || block.is(Blocks.TUFF) || block.is(Blocks.ANDESITE)
         || block.is(Blocks.DEEPSLATE) || block.is(Blocks.BASALT) || block.is(Blocks.SMOOTH_BASALT)
         || block.is(Blocks.BLACKSTONE) || block.is(Blocks.CALCITE) || block.is(Blocks.DIORITE)
         || block.is(Blocks.GRANITE);
   }

   static BlockState fragments(BlockState parent) {
      if (parent.is(Blocks.DEEPSLATE) || parent.is(Blocks.COBBLED_DEEPSLATE)) return Blocks.COBBLED_DEEPSLATE.defaultBlockState();
      if (parent.is(Blocks.STONE) || parent.is(Blocks.MOSSY_COBBLESTONE) || parent.is(Blocks.COBBLESTONE)) return Blocks.COBBLESTONE.defaultBlockState();
      if (parent.is(Blocks.BASALT) || parent.is(Blocks.SMOOTH_BASALT)) return Blocks.SMOOTH_BASALT.defaultBlockState();
      if (parent.is(Blocks.TUFF) || parent.is(Blocks.ANDESITE) || parent.is(Blocks.BLACKSTONE)
          || parent.is(Blocks.DIORITE) || parent.is(Blocks.GRANITE) || parent.is(Blocks.CALCITE)) return parent;
      return null;
   }

   record Hit(int x, int y, int z, int reach, BlockState parent, BlockState material) {
   }
}
