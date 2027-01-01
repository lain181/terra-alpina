package dev.terraalpina.terrain;

import java.util.ArrayList;
import java.util.List;

/**
 * Hydrologically traced macro-watershed river network:
 * - Deterministic mountain/highland spring tarns traced monotonically downhill to open ocean (oceanWeight >= 0.48)
 * - Steers organically along GlacialRanges valleys around ~400m peaks, sulfur calderas, and the pure spawn core
 * - Converges into branching trunk rivers via shared drainage creases and flares smoothly into open ocean bays
 */
public final class RiverNetwork {
   private static final int SOURCE_CELL = 2304;
   private static final int COARSE_STEP = 64;
   private static final int COARSE_GRID = 33; // covers 32*64 = 2048 blocks + upper boundary row/col
   private static final int COARSE_SPAN = (COARSE_GRID - 1) * COARSE_STEP; // 2048
   private static final double STEP_LEN = 48.0;
   private static final int MAX_STEPS = 240; // ~11520 blocks max reach
   private static final int MIN_RIVER_STEPS = 42; // ~2016+ blocks base trace (~2.2-2.5km meandered)
   private static final int SEARCH_CELLS = 6; // 6 * 2304 = 13824 > max reach + apron halo
   private static final int TILE_SIZE = 512;

   private static final River EMPTY_RIVER = new River(-1, 0, 0, 0.0, new Segment[0], new Segment[0], new Segment[0],null);
   private static final Segment[] NO_SEGMENTS = new Segment[0];
   private static final RiverLake[] NO_LAKES = new RiverLake[0];

   private static final Object REGISTRY_LOCK = new Object();
   private static final int MAX_CACHED_SEEDS = 4;
   private static final long[] CACHED_SEEDS = new long[MAX_CACHED_SEEDS];
   private static final GlacialRanges[] CACHED_ALPINES = new GlacialRanges[MAX_CACHED_SEEDS];
   private static final RiverNetwork[] CACHED_NETWORKS = new RiverNetwork[MAX_CACHED_SEEDS];
   private static final boolean[] CACHED_USED = new boolean[MAX_CACHED_SEEDS];
   private static int nextEvict = 0;

   private final long seed;
   private final GlacialRanges alpine;
   private final RegionCache<float[]> coarseCache;
   private final RegionCache<River> riverCache;
   private final RegionCache<TileRivers> tileCache;

   private RiverNetwork(long seed, GlacialRanges alpine) {
      this.seed = seed;
      this.alpine = alpine != null ? alpine.watershedBasis() : new GlacialRanges(seed, GlacialValley.fromSeed(seed), 17);
      this.coarseCache = new RegionCache<>(256, this::buildCoarseTile);
      this.riverCache = new RegionCache<>(512, this::traceCell);
      this.tileCache = new RegionCache<>(512, this::buildTileRivers);
   }

   static void register(long seed, GlacialRanges alpine) {
      synchronized (REGISTRY_LOCK) {
         for (int i = 0; i < MAX_CACHED_SEEDS; i++) {
            if (CACHED_USED[i] && CACHED_SEEDS[i] == seed) {
               if (alpine != null && CACHED_ALPINES[i] != alpine) {
                  CACHED_ALPINES[i] = alpine;
                  CACHED_NETWORKS[i] = new RiverNetwork(seed, alpine);
               }
               return;
            }
         }
         int slot = -1;
         for (int i = 0; i < MAX_CACHED_SEEDS; i++) {
            if (!CACHED_USED[i]) {
               slot = i;
               break;
            }
         }
         if (slot < 0) {
            slot = nextEvict;
            nextEvict = (nextEvict + 1) % MAX_CACHED_SEEDS;
         }
         CACHED_USED[slot] = true;
         CACHED_SEEDS[slot] = seed;
         CACHED_ALPINES[slot] = alpine;
         CACHED_NETWORKS[slot] = new RiverNetwork(seed, alpine);
      }
   }

   public static RiverNetwork forSeed(long seed) {
      synchronized (REGISTRY_LOCK) {
         for (int i = 0; i < MAX_CACHED_SEEDS; i++) {
            if (CACHED_USED[i] && CACHED_SEEDS[i] == seed) {
               return CACHED_NETWORKS[i];
            }
         }
      }
      register(seed, null);
      synchronized (REGISTRY_LOCK) {
         for (int i = 0; i < MAX_CACHED_SEEDS; i++) {
            if (CACHED_USED[i] && CACHED_SEEDS[i] == seed) {
               return CACHED_NETWORKS[i];
            }
         }
      }
      return new RiverNetwork(seed, null);
   }

   private float[] buildCoarseTile(int tx, int tz) {
      float[] buf = new float[COARSE_GRID * COARSE_GRID];
      this.alpine.sampleGrid(tx * COARSE_SPAN, tz * COARSE_SPAN, COARSE_STEP, COARSE_GRID, buf);
      return buf;
   }

   private double coarseAlpine(double x, double z) {
      int tx = Math.floorDiv((int)Math.floor(x), COARSE_SPAN);
      int tz = Math.floorDiv((int)Math.floor(z), COARSE_SPAN);
      float[] tile = this.coarseCache.get(tx, tz);
      double fx = Math.clamp((x - tx * COARSE_SPAN) / COARSE_STEP, 0.0, COARSE_GRID - 1.0001);
      double fz = Math.clamp((z - tz * COARSE_SPAN) / COARSE_STEP, 0.0, COARSE_GRID - 1.0001);
      int ix = (int)fx;
      int iz = (int)fz;
      double txFrac = fx - ix;
      double tzFrac = fz - iz;
      int idx = iz * COARSE_GRID + ix;
      double a = TerrainNoise.lerp(tile[idx], tile[idx + 1], txFrac);
      double b = TerrainNoise.lerp(tile[idx + COARSE_GRID], tile[idx + COARSE_GRID + 1], txFrac);
      return TerrainNoise.lerp(a, b, tzFrac);
   }

   private double valleyCrease(double x, double z) {
      double vx = x + 280.0 * TerrainNoise.sample(this.seed + 6782L, x, z, 2100.0);
      double vz = z + 280.0 * TerrainNoise.sample(this.seed + 6783L, x, z, 2100.0);
      return Math.abs(TerrainNoise.sample(this.seed + 6781L, vx, vz, 2600.0));
   }

   private boolean inVolcanicCaldera(double x, double z, double threshold) {
      return BiomeClimate.volcanicHighlandWeight(this.seed, x, z) > 0.42
         && WorldHeightField.rawBasinField(this.seed, x, z) >= threshold;
   }

   private double coarseWorldHeight(double x, double z) {
      double ah = coarseAlpine(x, z);
      double[] w = new double[4];
      BiomeClimate.provinceWeights(this.seed, x, z, w);
      double uplift = WorldHeightField.riverSurfaceRaw(this.seed, x, z) - BiomeClimate.SEA_LEVEL;
      double h = 0.0;
      if (w[0] > 0.0005) h += w[0] * (WorldHeightField.alpineElevation(this.seed, x, z, ah) + uplift);
      if (w[1] > 0.0005) h += w[1] * (WorldHeightField.scottishElevation(this.seed, x, z, ah) + uplift);
      if (w[2] > 0.0005) h += w[2] * (WorldHeightField.borealPlainElevation(this.seed, x, z) + uplift);
      if (w[3] > 0.0005) h += w[3] * WorldHeightField.volcanicDryElevation(this.seed, x, z, ah, uplift);
      return h;
   }

   private River traceCell(int cx, int cz) {
      long cellHash = TerrainNoise.hash(this.seed + 6770L, cx, cz);
      if (TerrainNoise.unit(cellHash) < 0.25) {
         return EMPTY_RIVER;
      }

      double bestScore = Double.POSITIVE_INFINITY;
      double sx = 0.0;
      double sz = 0.0;
      boolean foundStart = false;

      for (int gz = 0; gz < 3; gz++) {
         for (int gx = 0; gx < 3; gx++) {
            long candHash = TerrainNoise.hash(cellHash, gx * 3L + gz, 11L);
            double candX = cx * (double)SOURCE_CELL + 340.0 + gx * 740.0 + 400.0 * (TerrainNoise.unit(candHash) - 0.5);
            double candZ = cz * (double)SOURCE_CELL + 340.0 + gz * 740.0 + 400.0 * (TerrainNoise.unit(TerrainNoise.hash(candHash, 1L, 0L)) - 0.5);
            if (candX * candX + candZ * candZ < 1500.0 * 1500.0) {
               continue;
            }
            if (BiomeClimate.oceanWeight(this.seed, candX, candZ) > 0.0) {
               continue;
            }
            double c = BiomeClimate.continentalness(this.seed, candX, candZ);
            if (c < 0.25) {
               continue;
            }
            if (inVolcanicCaldera(candX, candZ, -0.08)) {
               continue;
            }
            double elev = coarseWorldHeight(candX, candZ);
            double sc = 0.014 * Math.abs(elev - 128.0) - 0.45 * c + 0.25 * valleyCrease(candX, candZ)
               + 0.08 * TerrainNoise.unit(TerrainNoise.hash(candHash, 2L, 0L));
            if (sc < bestScore) {
               bestScore = sc;
               sx = candX;
               sz = candZ;
               foundStart = true;
            }
         }
      }

      if (!foundStart) {
         return EMPTY_RIVER;
      }

      double[] xs = new double[MAX_STEPS + 1];
      double[] zs = new double[MAX_STEPS + 1];
      xs[0] = sx;
      zs[0] = sz;
      int count = 1;
      double prevDirX = 0.0;
      double prevDirZ = 0.0;
      boolean reachedSea = false;

      for (int step = 0; step < MAX_STEPS; step++) {
         double px = xs[step];
         double pz = zs[step];
         double mcCur = BiomeClimate.macroContinentalness(this.seed, px, pz);
         double cCur = BiomeClimate.continentalness(this.seed, px, pz);
         double elevCur = coarseWorldHeight(px, pz);
         double surfCur = WorldHeightField.riverSurfaceRaw(this.seed, px, pz);

         double bestCandScore = Double.POSITIVE_INFINITY;
         double bestNx = 0.0;
         double bestNz = 0.0;
         double bestDx = 0.0;
         double bestDz = 0.0;
         boolean picked = false;

         double baseAngle = step == 0 ? 0.0 : Math.atan2(prevDirZ, prevDirX);
         double[] maxSweep = step == 0 ? new double[]{Math.PI} : new double[]{Math.toRadians(42.0), Math.toRadians(68.0)};

         for (double halfCone : maxSweep) {
            int nAngles = step == 0 ? 24 : 19;
            for (int k = 0; k < nAngles; k++) {
               double frac = nAngles == 1 ? 0.0 : (double)k / (step == 0 ? nAngles : nAngles - 1);
               double ang = step == 0 ? frac * 2.0 * Math.PI : baseAngle + (frac * 2.0 - 1.0) * halfCone;
               double dx = Math.cos(ang);
               double dz = Math.sin(ang);
               double nx = px + dx * STEP_LEN;
               double nz = pz + dz * STEP_LEN;

               if (nx * nx + nz * nz <= 1260.0 * 1260.0) {
                  continue;
               }
               if (inVolcanicCaldera(nx, nz, 0.04)) {
                  continue;
               }
               double mcNext = BiomeClimate.macroContinentalness(this.seed, nx, nz);
               double cNext = BiomeClimate.continentalness(this.seed, nx, nz);
               double mcLook = BiomeClimate.macroContinentalness(this.seed, px + dx * 280.0, pz + dz * 280.0);
               double mcFar = BiomeClimate.macroContinentalness(this.seed, px + dx * 1100.0, pz + dz * 1100.0);
               if (!(mcNext < mcCur - 0.0001 || (mcLook < mcCur - 0.003 && mcNext < mcCur + 0.0020) || (cNext < cCur - 0.0015 && mcNext < mcCur + 0.0020))) {
                  continue;
               }
               boolean looped = false;
               for (int back = 0; back < step - 2; back++) {
                  double bdx = nx - xs[back];
                  double bdz = nz - zs[back];
                  double distSq = bdx * bdx + bdz * bdz;
                  if (distSq < 96.0 * 96.0 || (back < step - 5 && distSq < 240.0 * 240.0)) {
                     looped = true;
                     break;
                  }
               }
               if (looped) {
                  continue;
               }

               double vw = BiomeClimate.volcanicHighlandWeight(this.seed, nx, nz);
               double calderaPenalty = vw > 0.38
                  ? 1.8 * TerrainNoise.smooth(-0.16, 0.03, WorldHeightField.rawBasinField(this.seed, nx, nz))
                  : 0.0;
               double elevNext = coarseWorldHeight(nx, nz);
               double elevMid = coarseWorldHeight(px + dx * 110.0, pz + dz * 110.0);
               double elevLook = coarseWorldHeight(px + dx * 220.0, pz + dz * 220.0);
               double relNext = Math.max(0.0, elevNext - surfCur);
               double relMid = Math.max(0.0, elevMid - surfCur);
               double relLook = Math.max(0.0, elevLook - surfCur);
               double hillPenalty = 0.014 * relNext + 0.011 * relMid + 0.008 * relLook
                  + 0.025 * Math.max(0.0, elevNext - elevCur);
               double headingDot = step == 0 ? 0.0 : (dx * prevDirX + dz * prevDirZ);

               double score = ((mcNext - mcCur) * 3.8 + (mcLook - mcCur) * 2.2 + (mcFar - mcCur) * 1.8 + (cNext - cCur) * 1.6)
                  + hillPenalty
                  + 0.18 * valleyCrease(nx, nz)
                  + calderaPenalty
                  - 0.24 * headingDot;

               if (score < bestCandScore) {
                  bestCandScore = score;
                  bestNx = nx;
                  bestNz = nz;
                  bestDx = dx;
                  bestDz = dz;
                  picked = true;
               }
            }
            if (picked) {
               break;
            }
         }

         if (!picked) {
            break;
         }

         xs[count] = bestNx;
         zs[count] = bestNz;
         count++;
         prevDirX = bestDx;
         prevDirZ = bestDz;

         if (BiomeClimate.oceanWeight(this.seed, bestNx, bestNz) >= 0.48) {
            reachedSea = true;
            break;
         }
      }

      if (!reachedSea || count < MIN_RIVER_STEPS) {
         return EMPTY_RIVER;
      }

      // 2 passes of guarded interior Laplacian smoothing on coarse watershed path
      double[] baseXs = new double[count];
      double[] baseZs = new double[count];
      System.arraycopy(xs, 0, baseXs, 0, count);
      System.arraycopy(zs, 0, baseZs, 0, count);
      for (int pass = 0; pass < 2; pass++) {
         double[] nxs = baseXs.clone();
         double[] nzs = baseZs.clone();
         for (int i = 1; i < count - 1; i++) {
            double mx = 0.25 * baseXs[i - 1] + 0.50 * baseXs[i] + 0.25 * baseXs[i + 1];
            double mz = 0.25 * baseZs[i - 1] + 0.50 * baseZs[i] + 0.25 * baseZs[i + 1];
            if (mx * mx + mz * mz > 1240.0 * 1240.0 && !inVolcanicCaldera(mx, mz, 0.05)) {
               nxs[i] = mx;
               nzs[i] = mz;
            }
         }
         baseXs = nxs;
         baseZs = nzs;
      }

      // 2x polyline subdivision (~24-block vertices) for silky smooth Amazon-style meanders
      int subCount = count * 2 - 1;
      double[] subXs = new double[subCount];
      double[] subZs = new double[subCount];
      for (int i = 0; i < count; i++) {
         subXs[i * 2] = baseXs[i];
         subZs[i * 2] = baseZs[i];
         if (i < count - 1) {
            subXs[i * 2 + 1] = 0.5 * (baseXs[i] + baseXs[i + 1]);
            subZs[i * 2 + 1] = 0.5 * (baseZs[i] + baseZs[i + 1]);
         }
      }

      double[] arc = new double[subCount];
      for (int i = 1; i < subCount; i++) {
         arc[i] = arc[i - 1] + Math.hypot(subXs[i] - subXs[i - 1], subZs[i] - subZs[i - 1]);
      }

      // Bake curvature-safe Amazon S-meanders (smoothly feathered, zero concentric spirals/cusps)
      double[] kappa = new double[subCount];
      double[] nxArr = new double[subCount];
      double[] nzArr = new double[subCount];
      double[] targetOffset = new double[subCount];
      double[] allowedScale = new double[subCount];
      for (int i = 1; i < subCount - 1; i++) {
         int i0 = Math.max(0, i - 3);
         int i1 = Math.min(subCount - 1, i + 3);
         double v1x = subXs[i] - subXs[i0];
         double v1z = subZs[i] - subZs[i0];
         double v2x = subXs[i1] - subXs[i];
         double v2z = subZs[i1] - subZs[i];
         double l1 = Math.hypot(v1x, v1z);
         double l2 = Math.hypot(v2x, v2z);
         if (l1 > 1.0 && l2 > 1.0) {
            double cosA = Math.clamp((v1x * v2x + v1z * v2z) / (l1 * l2), -1.0, 1.0);
            kappa[i] = Math.acos(cosA) / (0.5 * (l1 + l2));
         }
      }

      double phase1 = 6.28318 * TerrainNoise.unit(TerrainNoise.hash(cellHash, 21L, 0L));
      double phase2 = 6.28318 * TerrainNoise.unit(TerrainNoise.hash(cellHash, 22L, 0L));
      double[] candScales = {1.0, 0.75, 0.50, 0.25, 0.0};
      for (int i = 1; i < subCount - 1; i++) {
         double tx = subXs[i + 1] - subXs[i - 1];
         double tz = subZs[i + 1] - subZs[i - 1];
         double tLen = Math.hypot(tx, tz);
         if (tLen < 1e-4) {
            continue;
         }
         double nx = -tz / tLen;
         double nz = tx / tLen;
         nxArr[i] = nx;
         nzArr[i] = nz;
         double elevOrig = coarseWorldHeight(subXs[i], subZs[i]);
         double surfOrig = WorldHeightField.riverSurfaceRaw(this.seed, subXs[i], subZs[i]);
         double seaW = BiomeClimate.oceanWeight(this.seed, subXs[i], subZs[i]);
         double plainFlatness = 1.0 - TerrainNoise.smooth(14.0, 52.0, elevOrig - surfOrig);
         // Stage and altitude alone cannot tell an open valley from a gorge.
         // Sample its flanks: keep the line pinned between rock walls, let it
         // move across open valley floors, and favour the lower abutment.
         double look = 96.0;
         double leftH = coarseWorldHeight(subXs[i]+nx*look,subZs[i]+nz*look);
         double rightH = coarseWorldHeight(subXs[i]-nx*look,subZs[i]-nz*look);
         double free = 1.0-TerrainNoise.smooth(3.0,25.0,Math.min(leftH,rightH)-elevOrig);
         double driftFade = TerrainNoise.smooth(0.0,560.0,arc[i])*(1.0-TerrainNoise.smooth(0.08,0.40,seaW));
         double rawAmp = TerrainNoise.lerp(24.0,118.0,Math.max(plainFlatness,0.82*free))*driftFade;
         double amp = rawAmp / (1.0 + 3.2 * kappa[i] * rawAmp);

         double wave1 = Math.sin(arc[i] / 300.0 + phase1 + 0.45 * Math.sin(arc[i] / 880.0 + phase2));
         double wave2 = Math.sin(arc[i] / 165.0 + phase2);
         double envelope = 0.65 + 0.35 * Math.sin(arc[i] / 920.0 + phase1 * 1.7);
         double lowSide = 48.0*free*driftFade*Math.clamp((rightH-leftH)/35.0,-1.0,1.0);
         targetOffset[i] = amp * envelope * (0.84 * wave1 + 0.16 * wave2)
            + lowSide/(1.0+3.2*kappa[i]*Math.abs(lowSide));

         double maxElev = Math.max(elevOrig + 12.0, surfOrig + 26.0);
         for (double sc : candScales) {
            if (sc == 0.0) {
               break;
            }
            double cxCand = subXs[i] + nx * (targetOffset[i] * sc);
            double czCand = subZs[i] + nz * (targetOffset[i] * sc);
            if (cxCand * cxCand + czCand * czCand <= 1280.0 * 1280.0) {
               continue;
            }
            if (inVolcanicCaldera(cxCand, czCand, 0.02)) {
               continue;
            }
            if (coarseWorldHeight(cxCand, czCand) > maxElev) {
               continue;
            }
            allowedScale[i] = sc;
            break;
         }
      }

      for (int pass = 0; pass < 4; pass++) {
         double[] nextScale = allowedScale.clone();
         nextScale[0] = 0.0;
         nextScale[subCount - 1] = 0.0;
         for (int i = 1; i < subCount - 1; i++) {
            nextScale[i] = 0.25 * allowedScale[i - 1] + 0.50 * allowedScale[i] + 0.25 * allowedScale[i + 1];
         }
         allowedScale = nextScale;
      }

      double[] sxs = subXs.clone();
      double[] szs = subZs.clone();
      for (int i = 1; i < subCount - 1; i++) {
         sxs[i] = subXs[i] + nxArr[i] * targetOffset[i] * allowedScale[i];
         szs[i] = subZs[i] + nzArr[i] * targetOffset[i] * allowedScale[i];
      }

      for (int dampPass = 0; dampPass < 3; dampPass++) {
         boolean hadViolation = false;
         boolean[] shrinkMask = new boolean[subCount];
         for (int i = 0; i < subCount; i++) {
            for (int j = i + 11; j < subCount; j++) {
               double dx = sxs[i] - sxs[j];
               double dz = szs[i] - szs[j];
               if (dx * dx + dz * dz < 210.0 * 210.0) {
                  hadViolation = true;
                  for (int k = Math.max(1, i - 5); k <= Math.min(subCount - 2, i + 5); k++) {
                     shrinkMask[k] = true;
                  }
                  for (int k = Math.max(1, j - 5); k <= Math.min(subCount - 2, j + 5); k++) {
                     shrinkMask[k] = true;
                  }
               }
            }
         }
         for (int i = 0; i < subCount - 1; i++) {
            for (int j = i + 2; j < subCount - 1; j++) {
               if (segmentsIntersect(sxs[i], szs[i], sxs[i + 1], szs[i + 1], sxs[j], szs[j], sxs[j + 1], szs[j + 1])) {
                  hadViolation = true;
                  for (int k = Math.max(1, i - 5); k <= Math.min(subCount - 2, i + 5); k++) {
                     shrinkMask[k] = true;
                  }
                  for (int k = Math.max(1, j - 5); k <= Math.min(subCount - 2, j + 5); k++) {
                     shrinkMask[k] = true;
                  }
               }
            }
         }
         if (!hadViolation) {
            break;
         }
         for (int k = 1; k < subCount - 1; k++) {
            if (shrinkMask[k]) {
               allowedScale[k] *= 0.45;
            }
         }
         for (int sp = 0; sp < 2; sp++) {
            double[] nextScale = allowedScale.clone();
            nextScale[0] = 0.0;
            nextScale[subCount - 1] = 0.0;
            for (int k = 1; k < subCount - 1; k++) {
               nextScale[k] = 0.25 * allowedScale[k - 1] + 0.50 * allowedScale[k] + 0.25 * allowedScale[k + 1];
            }
            allowedScale = nextScale;
         }
         for (int i = 1; i < subCount - 1; i++) {
            sxs[i] = subXs[i] + nxArr[i] * targetOffset[i] * allowedScale[i];
            szs[i] = subZs[i] + nzArr[i] * targetOffset[i] * allowedScale[i];
         }
      }

      // 4 passes of guarded interior Laplacian smoothing on meandered polyline
      for (int pass = 0; pass < 4; pass++) {
         double[] nxs = sxs.clone();
         double[] nzs = szs.clone();
         for (int i = 1; i < subCount - 1; i++) {
            double mx = 0.25 * sxs[i - 1] + 0.50 * sxs[i] + 0.25 * sxs[i + 1];
            double mz = 0.25 * szs[i - 1] + 0.50 * szs[i] + 0.25 * szs[i + 1];
            if (mx * mx + mz * mz <= 1240.0 * 1240.0 || inVolcanicCaldera(mx, mz, 0.05)) {
               continue;
            }
            boolean nearSelf = false;
            for (int j = 0; j < subCount; j++) {
               if (Math.abs(j - i) > 10) {
                  double bdx = mx - sxs[j];
                  double bdz = mz - szs[j];
                  if (bdx * bdx + bdz * bdz < 190.0 * 190.0) {
                     nearSelf = true;
                     break;
                  }
               }
            }
            if (!nearSelf) {
               nxs[i] = mx;
               nzs[i] = mz;
            }
         }
         sxs = nxs;
         szs = nzs;
      }

      if (!isCleanRiverPath(sxs, szs)) {
         sxs = subXs.clone();
         szs = subZs.clone();
         for (int pass = 0; pass < 4; pass++) {
            double[] nxs = sxs.clone();
            double[] nzs = szs.clone();
            for (int i = 1; i < subCount - 1; i++) {
               double mx = 0.25 * sxs[i - 1] + 0.50 * sxs[i] + 0.25 * sxs[i + 1];
               double mz = 0.25 * szs[i - 1] + 0.50 * szs[i] + 0.25 * szs[i + 1];
               if (mx * mx + mz * mz <= 1240.0 * 1240.0 || inVolcanicCaldera(mx, mz, 0.05)) {
                  continue;
               }
               boolean nearSelf = false;
               for (int j = 0; j < subCount; j++) {
                  if (Math.abs(j - i) > 10) {
                     double bdx = mx - sxs[j];
                     double bdz = mz - szs[j];
                     if (bdx * bdx + bdz * bdz < 190.0 * 190.0) {
                        nearSelf = true;
                        break;
                     }
                  }
               }
               if (!nearSelf) {
                  nxs[i] = mx;
                  nzs[i] = mz;
               }
            }
            sxs = nxs;
            szs = nzs;
         }
         if (!isCleanRiverPath(sxs, szs)) {
            return EMPTY_RIVER;
         }
      }

      arc[0] = 0.0;
      for (int i = 1; i < subCount; i++) {
         arc[i] = arc[i - 1] + Math.hypot(sxs[i] - sxs[i - 1], szs[i] - szs[i - 1]);
      }
      double totalArc = arc[subCount - 1];

      double[] halfW = new double[subCount];
      double[] prog = new double[subCount];
      double[] bankBias = new double[subCount], stage = new double[subCount];
      double[] turns=new double[subCount],open=new double[subCount];
      final double seaLevel = BiomeClimate.SEA_LEVEL;
      final double sourceLevel = WorldHeightField.riverSurfaceRaw(seed,sxs[0],szs[0]);
      // Climate is a terrain prior, not a local river level. Two downhill path
      // vertices may have increasing climate heights. Store one downstream
      // non-increasing grade from the headwater to the real sea outlet.
      double lowEnvelope = sourceLevel;
      for (int i = 0; i < subCount; i++) {
         double grow = Math.min(1.0, arc[i] / 3800.0);
         prog[i] = totalArc > 1.0 ? arc[i] / totalArc : (double)i / (subCount - 1);
         lowEnvelope = Math.min(lowEnvelope,WorldHeightField.riverSurfaceRaw(seed,sxs[i],szs[i]));
         double graded = Math.min(lowEnvelope,TerrainNoise.lerp(lowEnvelope,TerrainNoise.lerp(sourceLevel,seaLevel,prog[i]),0.37));
         stage[i] = Math.max(seaLevel,Math.min(graded, seaLevel+(totalArc-arc[i])*0.015));
         double baseW = 10.5 + 23.5 * Math.pow(grow, 0.85);
         double wMod = 0.90 + 0.22 * (0.5 + 0.5 * TerrainNoise.sample(this.seed + 6715L, sxs[i], szs[i], 360.0));
         double seaW = BiomeClimate.oceanWeight(this.seed, sxs[i], szs[i]);
         double estuaryMult = TerrainNoise.lerp(1.0, 2.4, TerrainNoise.smooth(0.0, 0.38, seaW));
         // Measure the valley cross-section once per routed vertex, not once per block.
         // A confined reach narrows. If the valley opens to one side it has a
         // wider floodplain there; bends give the inside of a turn a gentler toe.
         int a = Math.max(0, i - 4), b = Math.min(subCount - 1, i + 4);
         double dx = sxs[b] - sxs[a], dz = szs[b] - szs[a], len = Math.max(1.0, Math.hypot(dx, dz));
         double nx = -dz / len, nz = dx / len, probe = 76.0 + 1.15 * baseW;
         double mid = coarseWorldHeight(sxs[i], szs[i]);
         double left = coarseWorldHeight(sxs[i]+probe*nx, szs[i]+probe*nz) - mid;
         double right = coarseWorldHeight(sxs[i]-probe*nx, szs[i]-probe*nz) - mid;
         double ax=sxs[i]-sxs[a], az=szs[i]-szs[a], bx=sxs[b]-sxs[i], bz=szs[b]-szs[i];
         double turn=(ax*bz-az*bx)/Math.max(1.0,Math.hypot(ax,az)*Math.hypot(bx,bz));
         bankBias[i] = Math.clamp((right-left)/60.0 + 0.60*turn, -1.0, 1.0);
         double pinch = TerrainNoise.smooth(2,34,Math.min(left,right));
         double broad = 1.0-TerrainNoise.smooth(8,34,Math.max(left,right));
         double inlandFactor = 1.0-TerrainNoise.smooth(0.06,0.42,seaW);
         turns[i]=Math.clamp(2.7*turn,-1,1);
         open[i]=(0.23+.77*(1-pinch))*(.65+.35*broad)*inlandFactor
             *TerrainNoise.smooth(140,650,arc[i])*(1-TerrainNoise.smooth(.78,.97,prog[i]));
         halfW[i] = baseW*wMod*estuaryMult*(1.0+inlandFactor*(0.19*broad-0.20*pinch));
      }

      long riverId = (((long)cx & 0xffffffffL) << 32) | ((long)cz & 0xffffffffL);
      FloodplainGeometry.Station[] form=new FloodplainGeometry.Station[subCount];
      for(int i=0;i<subCount;i++) {
         int a=Math.max(0,i-4),b=Math.min(subCount-1,i+4);
         double slope=(stage[a]-stage[b])/Math.max(1,arc[b]-arc[a]);
         form[i]=new FloodplainGeometry.Station(turns[i],open[i]*(1-TerrainNoise.smooth(.004,.023,slope)));
      }
      Segment[] segs = new Segment[subCount - 1];
      for (int i = 0; i < subCount - 1; i++) {
         double maxHW = Math.max(halfW[i], halfW[i + 1]);
         double pad = maxHW * 10.8 + 190.0;
         segs[i] = new Segment(
            riverId,
            sxs[i], szs[i],
            sxs[i + 1], szs[i + 1],
            halfW[i], halfW[i + 1],
            prog[i], prog[i + 1], bankBias[i], bankBias[i + 1], stage[i], stage[i+1],
            pad,form[i],form[i+1]
         );
      }

      double tarnR = halfW[0] * 1.15;
      Segment[] mouthArm = distributary(riverId, sxs, szs, halfW, prog, arc, stage);
      Segment[] feeder=tributary(riverId,sxs,szs,halfW,prog,stage);
      FloodplainGeometry.Fan fan=null;
      if(feeder.length>=6) {
         // The feeder's last 5 segments span ~185 m. Require higher ground upstream
         // and a flatter recipient channel; presence of a tributary alone is insufficient.
         Segment up=feeder[feeder.length-5],end=feeder[feeder.length-1];
         double dx=end.x1-up.x0,dz=end.z1-up.z0,len=Math.hypot(dx,dz);
         int join=0;while(join<sxs.length-1 && (sxs[join]!=end.x1 || szs[join]!=end.z1))join++;
         int a=Math.max(0,join-3),b=Math.min(stage.length-1,join+3);
         double trunkGrade=(stage[a]-stage[b])/Math.max(1,arc[b]-arc[a]);
         double relief=coarseWorldHeight(up.x0,up.z0)-coarseWorldHeight(end.x1,end.z1);
         double slopeBreak=relief/Math.max(1,len)-trunkGrade;
         if(len>110 && slopeBreak>.012 && trunkGrade<.012) {
            double load=2.8+5.0*TerrainNoise.smooth(.012,.065,slopeBreak);
            fan=new FloodplainGeometry.Fan(up.x0,up.z0,dx/len,dz/len,len,load);
         }
      }
      return new River(riverId,(int)Math.round(sxs[0]),(int)Math.round(szs[0]),tarnR,segs,mouthArm,feeder,fan);
   }

   /** One optional seaward fork across low depositional ground. Steep fjord mouths stay single.
    * Uses the same channel, shoulder and water sampler as the trunk; no delta polygon or chunk mask. */
   private Segment[] distributary(long id, double[] x, double[] z, double[] widths, double[] prog, double[] arc, double[] stage) {
      int end = x.length - 1, start = end;
      while (start > 0 && arc[end] - arc[start] < 480.0) start--;
      double length = arc[end] - arc[start];
      if (length < 350.0 || widths[end] < 37.0 || coarseWorldHeight(x[start], z[start]) > 104.0) return NO_SEGMENTS;
      double dx = x[end] - x[start], dz = z[end] - z[start], run = Math.hypot(dx, dz);
      if (run < 220.0) return NO_SEGMENTS;
      double sign = (TerrainNoise.hash(seed + 6890L, id, 0) & 1L) == 0 ? 1 : -1;
      for (int pass = 0; pass < 2; pass++, sign = -sign) {
         double reach = Math.min(205.0, widths[end] * 3.5);
         double nx = -dz / run * sign, nz = dx / run * sign;
         double[] xx = new double[end-start+1], zz = new double[xx.length];
         boolean viable = true;
         for (int i = start; i <= end; i++) {
            double u = (arc[i]-arc[start])/length;
            double offset = reach * TerrainNoise.smooth(0.0, 1.0, u) * (1.0 + 0.13 * Math.sin(2.0*Math.PI*u));
            int j = i-start; xx[j] = x[i]+nx*offset; zz[j] = z[i]+nz*offset;
            double ocean = BiomeClimate.oceanWeight(seed,xx[j],zz[j]);
            // No new gorge through a ridge; no artificial mouth ending in dry land.
            if ((ocean < 0.38 && coarseWorldHeight(xx[j],zz[j]) > 110.0) || (i==end && ocean < 0.40)) {
               viable=false;break;
            }
         }
         if (!viable || !isCleanRiverPath(xx,zz)) continue;
         Segment[] arm = new Segment[xx.length-1];
         for (int j=0;j<arm.length;j++) {
            int i=start+j; double hw0=widths[i]*0.55, hw1=widths[i+1]*0.55;
            arm[j]=new Segment(id,xx[j],zz[j],xx[j+1],zz[j+1],hw0,hw1,prog[i],prog[i+1],0.0,0.0,stage[i],stage[i+1],Math.max(hw0,hw1)*10.8+190.0);
         }
         return arm;
      }
      return NO_SEGMENTS;
   }

   /**
    * Route one first-order feeder backwards from an inland trunk vertex. At each step
    * favour a valley floor bounded by higher lateral divides, not simply higher ground.
    * A failed candidate produces no branch (never cut a trench through a divide).
    * Distances are in blocks. This is a local catchment proxy, not flow accumulation.
    */
   private Segment[] tributary(long id, double[] x, double[] z, double[] hw, double[] prog, double[] stage) {
      final int n=x.length, steps=10;
      long hash=TerrainNoise.hash(seed+11231L,id,0);
      for(int attempt=0;attempt<6;attempt++) {
         int join=Math.clamp((int)((0.28+0.38*TerrainNoise.unit(TerrainNoise.hash(hash,attempt,1)))*(n-1)),2,n-3);
         if(hw[join]<15 || BiomeClimate.oceanWeight(seed,x[join],z[join])>0.015) continue;
         // Avoid joining on an integer water step: the 8-block surface grid uses the
         // highest corner, so its neighbouring cells may otherwise show an uphill tile.
         int a0=join,b0=join;
         while(a0>0 && Math.hypot(x[a0]-x[join],z[a0]-z[join])<50)a0--;
         while(b0<n-1 && Math.hypot(x[b0]-x[join],z[b0]-z[join])<50)b0++;
         if(Math.round(stage[a0])!=Math.round(stage[b0]))continue;
         // This pilot drains lowland floodplains; upland basins retain the
         // glacial-lake solver as sole authority (its surface can preempt stream stage).
         if(stage[join]>BiomeClimate.SEA_LEVEL+16)continue;
         double theta=Math.atan2(z[join-2]-z[join+2],x[join-2]-x[join+2]);
         double side=((hash+attempt)&1)==0?1:-1;
         final double bearing=theta+side*(0.78+0.38*TerrainNoise.unit(TerrainNoise.hash(hash,attempt,2)));
         double dir=bearing;
         double[] xx=new double[steps+1],zz=new double[steps+1],levels=new double[steps+1];
         xx[0]=x[join];zz[0]=z[join];levels[0]=stage[join];
         double prev=coarseWorldHeight(xx[0],zz[0]);
         int count=0;
         for(int k=1;k<=steps;k++){
            double best=Double.POSITIVE_INFINITY,nx=0,nz=0,nd=dir,nh=prev;
            for(int j=-2;j<=2;j++){
               double angle=dir+j*0.19;
               if(Math.cos(angle-bearing)<0.70) continue;
               double ux=Math.cos(angle),uz=Math.sin(angle),a=xx[k-1]+37*ux,b=zz[k-1]+37*uz;
               if(a*a+b*b<1500.0*1500.0 || BiomeClimate.oceanWeight(seed,a,b)>0.025 || inVolcanicCaldera(a,b,0.0))continue;
               double h=coarseWorldHeight(a,b),dh=h-prev;
               if(dh < -6 || dh>9 || h<levels[0]-1.5 || h>levels[0]+34) continue;
               // Refuse to fold back onto another part of the parent trunk.
               boolean touches=false;
               for(int i=0;i<n;i+=2){
                  if(k<=2 && Math.abs(i-join)<=8) continue;
                  double limit=Math.min(k*10.0,hw[i]+12.0);
                  if(Math.hypot(a-x[i],b-z[i])<limit){touches=true;break;}
               }
               if(touches)continue;
               double l=coarseWorldHeight(a-uz*48,b+ux*48),r=coarseWorldHeight(a+uz*48,b-ux*48);
               double confinement=Math.clamp(Math.min(l,r)-h,-8.0,8.0);
               double cost=Math.abs(dh-1.0)*0.45-0.44*confinement+Math.abs(j)*0.37
                   +1.4*TerrainNoise.sample(seed+11232L,a,b,120.0);
               if(cost<best){best=cost;nx=a;nz=b;nd=angle;nh=h;}
            }
            if(!Double.isFinite(best))break;
            xx[k]=nx;zz[k]=nz;dir=nd;prev=nh;count=k;
            // Backwater stays level across the shared floodplain: the nearest channel can switch at confluence.
            double rise=0.55*TerrainNoise.smooth(3.0*hw[join]+36,5.0*hw[join]+64,k*37.0);
            levels[k]=Math.max(levels[k-1],Math.min(levels[k-1]+rise,nh-1.4));
         }
         if(count<6 || prev<levels[0]+2)continue;
         Segment[] arm=new Segment[count];
         double endW=Math.clamp(hw[join]*0.55,9.0,16.0);
         for(int a=0;a<count;a++){
            int i=count-a;double f0=i/(double)count,f1=(i-1.0)/count;
            double w0=TerrainNoise.lerp(endW,7.5,f0),w1=TerrainNoise.lerp(endW,7.5,f1);
            // Shared id avoids artificial cross-river width boost at this known junction.
            arm[a]=new Segment(id,xx[i],zz[i],xx[i-1],zz[i-1],w0,w1,
                prog[join]*(1-f0),prog[join]*(1-f1),0,0,levels[i],levels[i-1],w1*10.8+190.0);
         }
         return arm;
      }
      return NO_SEGMENTS;
   }

   private static boolean segmentsIntersect(
      double ax, double az, double bx, double bz,
      double cx, double cz, double dx, double dz
   ) {
      if (Math.max(ax, bx) < Math.min(cx, dx) || Math.max(cx, dx) < Math.min(ax, bx)
         || Math.max(az, bz) < Math.min(cz, dz) || Math.max(cz, dz) < Math.min(az, bz)) {
         return false;
      }
      double abx = bx - ax;
      double abz = bz - az;
      double cdx = dx - cx;
      double cdz = dz - cz;
      double d1 = abx * (cz - az) - abz * (cx - ax);
      double d2 = abx * (dz - az) - abz * (dx - ax);
      double d3 = cdx * (az - cz) - cdz * (ax - cx);
      double d4 = cdx * (bz - cz) - cdz * (bx - cx);
      return ((d1 > 0.0 && d2 < 0.0) || (d1 < 0.0 && d2 > 0.0))
         && ((d3 > 0.0 && d4 < 0.0) || (d3 < 0.0 && d4 > 0.0));
   }

   private static boolean isCleanRiverPath(double[] xs, double[] zs) {
      int n = xs.length;
      for (int i = 0; i < n - 1; i++) {
         for (int j = i + 2; j < n - 1; j++) {
            if (segmentsIntersect(xs[i], zs[i], xs[i + 1], zs[i + 1], xs[j], zs[j], xs[j + 1], zs[j + 1])) {
               return false;
            }
         }
      }
      double minDistSq = 165.0 * 165.0;
      for (int i = 0; i < n; i++) {
         for (int j = i + 13; j < n; j++) {
            double dx = xs[i] - xs[j];
            double dz = zs[i] - zs[j];
            if (dx * dx + dz * dz < minDistSq) {
               return false;
            }
         }
      }
      for (int i = 1; i < n - 1; i++) {
         double v1x = xs[i] - xs[i - 1];
         double v1z = zs[i] - zs[i - 1];
         double v2x = xs[i + 1] - xs[i];
         double v2z = zs[i + 1] - zs[i];
         double l1 = Math.hypot(v1x, v1z);
         double l2 = Math.hypot(v2x, v2z);
         if (l1 > 1e-4 && l2 > 1e-4) {
            double cosA = (v1x * v2x + v1z * v2z) / (l1 * l2);
            if (cosA <= 0.615661475) { // cos(52 deg)
               return false;
            }
         }
      }
      return true;
   }

   private TileRivers buildTileRivers(int tx, int tz) {
      double minX = tx * (double)TILE_SIZE;
      double minZ = tz * (double)TILE_SIZE;
      double maxX = minX + TILE_SIZE;
      double maxZ = minZ + TILE_SIZE;

      int midX = (int)(minX + TILE_SIZE * 0.5);
      int midZ = (int)(minZ + TILE_SIZE * 0.5);
      int cX = Math.floorDiv(midX, SOURCE_CELL);
      int cZ = Math.floorDiv(midZ, SOURCE_CELL);

      List<Segment> segList = new ArrayList<>(16);
      List<RiverLake> lakeList = new ArrayList<>(4);
      List<FloodplainGeometry.Fan> fans=new ArrayList<>(1);

      for (int dz = -SEARCH_CELLS; dz <= SEARCH_CELLS; dz++) {
         for (int dx = -SEARCH_CELLS; dx <= SEARCH_CELLS; dx++) {
            River r = this.riverCache.get(cX + dx, cZ + dz);
            if (r == EMPTY_RIVER || r.segments.length == 0) {
               continue;
            }
            for (Segment seg : r.segments) {
               if (seg.maxX >= minX && seg.minX <= maxX && seg.maxZ >= minZ && seg.minZ <= maxZ) {
                  segList.add(seg);
               }
            }
            for (Segment seg : r.mouthArm) {
               if (seg.maxX >= minX && seg.minX <= maxX && seg.maxZ >= minZ && seg.minZ <= maxZ) segList.add(seg);
            }
            for (Segment seg : r.feeder) {
               if (seg.maxX >= minX && seg.minX <= maxX && seg.maxZ >= minZ && seg.minZ <= maxZ) segList.add(seg);
            }
            var fan=r.fan;
            if(fan!=null && fan.x+fan.radius>=minX && fan.x-fan.radius<=maxX && fan.z+fan.radius>=minZ && fan.z-fan.radius<=maxZ)fans.add(fan);
            double tarnHalo = r.tarnR * 2.5 + 40.0;
            if (r.sourceX + tarnHalo >= minX && r.sourceX - tarnHalo <= maxX
               && r.sourceZ + tarnHalo >= minZ && r.sourceZ - tarnHalo <= maxZ) {
               lakeList.add(new RiverLake(r.sourceX, r.sourceZ, r.tarnR, 4.5));
            }
         }
      }

      // A conservative union for the dry floodplain pass. The original sampler still
      // uses its own full halo; no route, scalar stage or water mask is changed here.
      double scrollMinX=Double.POSITIVE_INFINITY,scrollMaxX=Double.NEGATIVE_INFINITY;
      double scrollMinZ=Double.POSITIVE_INFINITY,scrollMaxZ=Double.NEGATIVE_INFINITY;
      for(Segment seg:segList) {
         if(seg.form0==null || Math.max(seg.form0.mobility,seg.form1.mobility)<=.20
            || Math.max(Math.abs(seg.form0.turn),Math.abs(seg.form1.turn))<=.08) continue;
         double pad=8.0*Math.max(seg.hw0,seg.hw1)+12.0;
         scrollMinX=Math.min(scrollMinX,Math.min(seg.x0,seg.x1)-pad);
         scrollMinZ=Math.min(scrollMinZ,Math.min(seg.z0,seg.z1)-pad);
         scrollMaxX=Math.max(scrollMaxX,Math.max(seg.x0,seg.x1)+pad);
         scrollMaxZ=Math.max(scrollMaxZ,Math.max(seg.z0,seg.z1)+pad);
      }
      return new TileRivers(
         segList.isEmpty() ? NO_SEGMENTS : segList.toArray(Segment[]::new),
         lakeList.isEmpty() ? NO_LAKES : lakeList.toArray(RiverLake[]::new),fans.toArray(FloodplainGeometry.Fan[]::new),
         scrollMinX,scrollMinZ,scrollMaxX,scrollMaxZ
      );
   }

   /**
    * Samples river proximity & morphology at world (x, z):
    * out[0] = centerline distance d (9999.0 if outside tile segments)
    * out[1] = local halfW
    * out[2] = source tarn water-bowl mask [0, 1]
    * out[3] = source tarn valley apron [0, 1]
    * out[4] = downstream progress [0, 1] (0 at spring, 1 at ocean)
    * Optional [5]: routed water stage. Optional [6..9] together: signed bend, depositional
    * mobility, signed cross-channel coordinate, potential alluvial fan thickness in blocks.
    * Surface geometry consumes these; older hydrology/biome callers keep their six entries.
    */
   // Exact read-through memo per worker and per immutable network; no tickets,
   // locks, or shared mutable slots. A 1024-entry table is ~94 KiB/worker.
   // Integer sites recur between strength, erosion, lake exclusion and water
   // passes. Fractional sites deliberately use the unchanged interpolation.
   private static final class SampleMemo {
      static final int SIZE=1024;
      final long[] keys=new long[SIZE];
      final byte[] widths=new byte[SIZE];
      final double[] values=new double[SIZE*10];
      int slot(long k){
         k=(k^(k>>>30))*0xbf58476d1ce4e5b9L;
         k=(k^(k>>>27))*0x94d049bb133111ebL;
         return (int)(k^(k>>>31))&(SIZE-1);
      }
   }
   private final ThreadLocal<SampleMemo> memo=ThreadLocal.withInitial(SampleMemo::new);
   public void sample(double x, double z, double[] out) {
      int a=(int)x,b=(int)z;
      // Preserve signed zero and all nongrid inputs exactly.
      if(a!=x||b!=z||Double.doubleToRawLongBits(x)==Long.MIN_VALUE
            ||Double.doubleToRawLongBits(z)==Long.MIN_VALUE||out.length<5){
         sampleInTile(x,z,out,this.tileCache.get(Math.floorDiv((int)Math.floor(x),TILE_SIZE),
             Math.floorDiv((int)Math.floor(z),TILE_SIZE)),true);return;
      }
      long k=((long)a<<32)|(b&0xffffffffL);
      var m=memo.get();int i=m.slot(k),n=out.length>=10?10:Math.min(6,out.length);
      if(m.widths[i]>=n&&m.keys[i]==k){System.arraycopy(m.values,i*10,out,0,n);return;}
      sampleInTile(x,z,out,this.tileCache.get(Math.floorDiv(a,TILE_SIZE),Math.floorDiv(b,TILE_SIZE)),true);
      m.keys[i]=k;m.widths[i]=(byte)n;System.arraycopy(out,0,m.values,i*10,n);
   }

   boolean sampleFloodplain(int x,int z,double[] out) {
      var tile=this.tileCache.get(Math.floorDiv(x,TILE_SIZE),Math.floorDiv(z,TILE_SIZE));
      if(x<tile.scrollMinX || x>tile.scrollMaxX || z<tile.scrollMinZ || z>tile.scrollMaxZ)return false;
      sampleInTile(x,z,out,tile,false);
      return out[7]>.20 && Math.abs(out[6])>.08;
   }

   private void sampleInTile(double x,double z,double[] out,TileRivers tile,boolean includeFans) {
      boolean morph=out.length>=10;
      if(morph) {
         out[6]=0;out[7]=0;out[8]=0;out[9]=0;
         if(includeFans) for(var fan:tile.fans)out[9]=Math.max(out[9],fan.relief(x,z));
      }
      double lakeChan = 0.0;
      double lakeVal = 0.0;
      for (RiverLake t : tile.lakes) {
         double dx = x - t.x;
         double dz = z - t.z;
         if(Math.abs(dx)>t.r*2.25+1e-8||Math.abs(dz)>t.r*2.25+1e-8)continue;
         double dist = Math.hypot(dx, dz);
         if (dist < t.r * 2.25) {
            double ang = Math.atan2(dz, dx);
            double wob = 0.88 + 0.16 * Math.sin(3.0 * ang + t.x * 0.01) + 0.08 * Math.cos(4.0 * ang - t.z * 0.01);
            double nd = dist / (t.r * wob);
            lakeChan = Math.max(lakeChan, 1.0 - TerrainNoise.smooth(0.75, 1.15, nd));
            lakeVal = Math.max(lakeVal, 1.0 - TerrainNoise.smooth(1.0, 2.0, nd));
         }
      }

      if (tile.segments.length == 0) {
         out[0] = 9999.0;
         out[1] = 16.0;
         out[2] = lakeChan;
         out[3] = lakeVal;
         out[4] = 0.0;
         if(out.length>5) out[5]=Double.NaN;
         return;
      }

      // Subtle micro-meander ripple on top of polyline Amazon meanders (damped at headwaters & estuaries)
      double warpScale = (1.0 - lakeChan) * (1.0 - TerrainNoise.smooth(0.05, 0.30, BiomeClimate.oceanWeight(this.seed, x, z)));
      double mx = x + warpScale * (2.5 * TerrainNoise.sample(this.seed + 6791L, x, z, 150.0)
         + 1.0 * TerrainNoise.sample(this.seed + 6792L, x, z, 58.0));
      double mz = z + warpScale * (2.5 * TerrainNoise.sample(this.seed + 6793L, x, z, 150.0)
         + 1.0 * TerrainNoise.sample(this.seed + 6794L, x, z, 58.0));

      double bestNorm = Double.POSITIVE_INFINITY;
      double bestDist = 9999.0;
      double bestHW = 16.0;
      double bestProg = 0.0, bestStage = Double.NaN;
      long bestRiverId = Long.MIN_VALUE;
      Segment bestSeg=null;double bestT=0,bestSide=0;

      double secondDistRatio = Double.POSITIVE_INFINITY;

      for (Segment s : tile.segments) {
         if (mx < s.minX || mx > s.maxX || mz < s.minZ || mz > s.maxZ) {
            continue;
         }
         double px = mx - s.x0;
         double pz = mz - s.z0;
         double t = Math.clamp((px * s.dx + pz * s.dz) * s.invLenSq, 0.0, 1.0);
         double cx = s.x0 + t * s.dx;
         double cz = s.z0 + t * s.dz;
         double ex=mx-cx,ez=mz-cz;
         double hw = TerrainNoise.lerp(s.hw0, s.hw1, t);
         double side = (ex*(-s.dz)+ez*s.dx)*s.invLen;
         hw *= 1.0 + 0.24*TerrainNoise.lerp(s.bias0,s.bias1,t)*Math.clamp(side/Math.max(1.0,hw),-1.0,1.0);
         // Keep original order, original hypot and strict ties for every possible
         // winner or confluence competitor. A runner-up beyond 1.8 cannot affect
         // the returned width. Conservative margin keeps floating-point boundaries
         // on the exact slow path (all coordinates are Minecraft block coordinates).
         double limit=s.riverId==bestRiverId?bestNorm:Math.max(bestNorm,Math.min(secondDistRatio,1.8));
         if(Double.isFinite(limit)){
            double bound=(limit+1e-12)*hw+1e-8;
            if(ex*ex+ez*ez>bound*bound)continue;
         }
         double d=Math.hypot(ex,ez);
         double norm = d / hw;
         if (norm < bestNorm) {
            if (s.riverId != bestRiverId && bestNorm < 2.2) {
               secondDistRatio = bestNorm;
            }
            bestNorm = norm;
            bestDist = d;
            bestHW = hw;
            bestProg = TerrainNoise.lerp(s.prog0, s.prog1, t);
            bestStage = TerrainNoise.lerp(s.stage0,s.stage1,t);
            bestRiverId = s.riverId;bestSeg=s;bestT=t;bestSide=side;
         } else if (s.riverId != bestRiverId && norm < secondDistRatio) {
            secondDistRatio = norm;
         }
      }

      if (secondDistRatio < 1.8) {
         double boost = 1.0 + 0.22 * (1.0 - TerrainNoise.smooth(0.8, 1.8, secondDistRatio));
         bestHW *= boost;
      }

      out[0] = bestDist;
      out[1] = bestHW;
      out[2] = lakeChan;
      out[3] = lakeVal;
      out[4] = bestProg;
      if(out.length>5) out[5]=bestStage;
      if(morph && bestSeg!=null && bestSeg.form0!=null && lakeVal<.05) {
         out[6]=TerrainNoise.lerp(bestSeg.form0.turn,bestSeg.form1.turn,bestT);
         out[7]=TerrainNoise.lerp(bestSeg.form0.mobility,bestSeg.form1.mobility,bestT);
         out[8]=bestSide;
      }
   }

   // Generation 28 only. Sample in absolute coordinates including each regional halo.
   // No changes to the route registry shared by older generation versions.
   void shapeWater(int x0,int z0,int step,int n,float[] h,short[] w,short[] lakes,boolean[] sea) {
      double[] rv=new double[6];
      for(int i=0;i<h.length;i++) {
         if(lakes[i]!=0 || sea[i])continue;
         int x=x0+i%n*step,z=z0+i/n*step;
         sample(x,z,rv);
         if(!Double.isFinite(rv[5]) || rv[0]>Math.max(22,rv[1]*1.5))continue;
         int level=WorldHeightField.riverWaterLevelAt(seed,x,z);
         // Keep head reaches broad even where a narrow cross-section pinches.
         if(rv[0]<18 && rv[2]<.01 && BiomeClimate.oceanWeight(seed,x,z)<.01 &&
            x*(double)x+z*(double)z>1400.*1400 && h[i]<rv[5]+14) {
            int target=Math.max(64,(int)Math.round(rv[5]));
            float bed=(float)(target-4.5*(1-TerrainNoise.smooth(10,18,rv[0])));
            if(bed<h[i]) {h[i]=bed; w[i]=(short)target;level=target;}
         }
         if(level<=64 || w[i]!=level)continue;
         // Three-block ledges with pools at their feet. Never lift water above its old bank.
         int terrace=64+3*((level-64)/3);
         h[i]-=level-terrace;
         w[i]=(short)terrace;
      }
      int cx=Math.floorDiv(x0+step*(n/2),SOURCE_CELL),cz=Math.floorDiv(z0+step*(n/2),SOURCE_CELL);
      for(int j=cz-SEARCH_CELLS;j<=cz+SEARCH_CELLS;j++)
         for(int k=cx-SEARCH_CELLS;k<=cx+SEARCH_CELLS;k++){
            River river=riverCache.get(k,j);
            Segment[] path=river.segments;
            if(path.length==0)continue;
            Segment last=path[path.length-1];
            if(last.x1<x0-900||last.z1<z0-900||last.x1>x0+step*n+900||last.z1>z0+step*n+900)continue;
            int start=path.length-1;
            while(start>0 && Math.hypot(path[start].x0-last.x1,path[start].z0-last.z1)<440)start--;
            double dx=last.x1-path[start].x0,dz=last.z1-path[start].z0,len=Math.hypot(dx,dz);
            if(len<280 || path[start].stage0>65)continue;
            dx/=len;dz/=len;
            long s=seed^river.id;
            double skew=TerrainNoise.unit(TerrainNoise.hash(s,19,71))-.5;
            for(int i=0;i<h.length;i++){
               if(lakes[i]!=0||w[i]>64)continue;
               int x=x0+i%n*step,z=z0+i/n*step;
               double a=x-last.x1,b=z-last.z1,t=a*dx+b*dz,q=b*dx-a*dz;
               if(t< -460||t>360||Math.abs(q)>390)continue;
               double ocean=BiomeClimate.oceanWeight(seed,x,z);
               if(ocean<.035 || h[i]>95)continue;
               double p=(t+460)/820;
               double fan=TerrainNoise.smooth(.01,.92,p);
               double width=52+268*fan;
               double drift=TerrainNoise.sample(s+591,x,z,145)*32+TerrainNoise.sample(s+592,x,z,55)*9;
               double y=q+drift+skew*fan*90;
               double fringe=TerrainNoise.sample(s+653,x,z,81)*34+TerrainNoise.sample(s+654,x,z,29)*10;
               double edge=Math.abs(y)-width+fringe;
               if(edge>85)continue;
               double fork=TerrainNoise.smooth(.08,.65,p);
               double center=29*Math.sin(6*p+skew*3)+9*TerrainNoise.sample(s+609,x,z,94);
               double main=Math.abs(y-center)-31;
               double left=Math.abs(y+width*(.64+.08*Math.sin(9*p))*fork)-22;
               double right=Math.abs(y-width*(.70+.09*Math.cos(11*p))*fork)-25;
               double channel=Math.min(main,Math.min(left,right));
               double side=Math.abs(y+width*.28+Math.sin(9*p)*27)-15;
               // Leave a breach through the outer shoal where it meets an old estuary.
               double branch=width*(.65+.43*(1-TerrainNoise.smooth(.28,.58,p)));
               if(p>.23 && p<.66)channel=Math.min(channel,Math.abs(y-branch+fringe*.35)-20+95*Math.abs(p-.44));
               if(p>.44)channel=Math.min(channel,side+Math.max(0,16-(p-.44)*120));
               double shoal=68+3*TerrainNoise.sample(s+595,x,z,84)+1.8*TerrainNoise.sample(s+601,x,z,35);
               double bed=TerrainNoise.lerp(53+TerrainNoise.sample(s,x,z,90)*2,shoal,TerrainNoise.smooth(-13,12,channel));
               double outer=TerrainNoise.smooth(-38,38,edge);
               if(h[i]<64 && bed>h[i])bed=TerrainNoise.lerp(bed,h[i],outer);
               double fade=TerrainNoise.smooth(0,.21,p)*(1-TerrainNoise.smooth(.72,1,p+.07*TerrainNoise.sample(s+68,x,z,100)))
                  *(1-TerrainNoise.smooth(-5,85,edge))*(1-TerrainNoise.smooth(77,95,h[i]))*TerrainNoise.smooth(.035,.13,ocean);
               if(fade<=0)continue;
               h[i]=(float)TerrainNoise.lerp(h[i],bed,fade);
               w[i]=(short)(h[i]<64?64:0);sea[i]=w[i]==64;
            }
         }
   }

   // Gen21 consumers query existing routes without modifying their geometry or seed caches.
   static final int HEADWATER_CELL = SOURCE_CELL;
   record HeadwaterAnchor(double x,double z,double upstreamBearing) {}
   List<HeadwaterAnchor> headwaterAnchors(int cx,int cz) {
      River r=riverCache.get(cx,cz);
      if(r.segments.length==0)return List.of();
      List<HeadwaterAnchor> list=new ArrayList<>(4);
      for(int i:new int[]{0,6,14,24}) {
         if(i+2>=r.segments.length)break;
         Segment a=r.segments[i],b=r.segments[i+2];
         list.add(new HeadwaterAnchor(a.x0,a.z0,Math.atan2(a.z0-b.z1,a.x0-b.x1)));
      }
      return list;
   }

   /**
    * Lists all ocean-bound rivers whose bounding box intersects [-halfRange, +halfRange] (used by verification audits).
    */
   public List<RiverPath> collectRiversInRange(int halfRange) {
      return collectPaths(halfRange, 0);
   }

   List<RiverPath> collectDistributariesInRange(int halfRange) {
      return collectPaths(halfRange, 1);
   }

   List<RiverPath> collectTributariesInRange(int halfRange) {
      return collectPaths(halfRange, 2);
   }

   private List<RiverPath> collectPaths(int halfRange, int kind) {
      int cMin = Math.floorDiv(-halfRange, SOURCE_CELL) - SEARCH_CELLS;
      int cMax = Math.floorDiv(halfRange, SOURCE_CELL) + SEARCH_CELLS;
      List<RiverPath> res = new ArrayList<>();
      for (int cz = cMin; cz <= cMax; cz++) {
         for (int cx = cMin; cx <= cMax; cx++) {
            River r = this.riverCache.get(cx, cz);
            Segment[] chain = switch(kind){case 1 -> r.mouthArm; case 2 -> r.feeder; default -> r.segments;};
            if (chain.length == 0) {
               continue;
            }
            boolean inRange = false;
            double[] px = new double[chain.length + 1];
            double[] pz = new double[chain.length + 1];
            for (int i = 0; i < chain.length; i++) {
               px[i] = chain[i].x0;
               pz[i] = chain[i].z0;
               if (Math.abs(px[i]) <= halfRange && Math.abs(pz[i]) <= halfRange) {
                  inRange = true;
               }
            }
            px[chain.length] = chain[chain.length - 1].x1;
            pz[chain.length] = chain[chain.length - 1].z1;
            if (Math.abs(px[chain.length]) <= halfRange && Math.abs(pz[chain.length]) <= halfRange) {
               inRange = true;
            }
            if (inRange) {
               res.add(new RiverPath(px, pz));
            }
         }
      }
      return res;
   }

   public record RiverPath(double[] xs, double[] zs) {
   }

   private record RiverLake(int x, int z, double r, double depth) {
   }

   private record TileRivers(Segment[] segments, RiverLake[] lakes,FloodplainGeometry.Fan[] fans,
                            double scrollMinX,double scrollMinZ,double scrollMaxX,double scrollMaxZ) {
   }

   private static final class Segment {
      final long riverId;
      final double x0, z0, x1, z1;
      final double dx, dz, invLenSq, invLen;
      final FloodplainGeometry.Station form0,form1;
      final double hw0, hw1;
      final double prog0, prog1, bias0, bias1, stage0, stage1;
      final double minX, minZ, maxX, maxZ;

      Segment(
         long riverId,
         double x0, double z0,
         double x1, double z1,
         double hw0, double hw1,
         double prog0, double prog1, double bias0, double bias1, double stage0, double stage1,
         double pad
      ) {
         this(riverId,x0,z0,x1,z1,hw0,hw1,prog0,prog1,bias0,bias1,stage0,stage1,pad,null,null);
      }
      Segment(long riverId,double x0,double z0,double x1,double z1,double hw0,double hw1,double prog0,double prog1,
              double bias0,double bias1,double stage0,double stage1,double pad,FloodplainGeometry.Station form0,FloodplainGeometry.Station form1) {
         this.form0=form0;this.form1=form1;
         this.riverId = riverId;
         this.x0 = x0;
         this.z0 = z0;
         this.x1 = x1;
         this.z1 = z1;
         this.dx = x1 - x0;
         this.dz = z1 - z0;
         double lenSq = this.dx * this.dx + this.dz * this.dz;
         this.invLenSq = lenSq > 1e-6 ? 1.0 / lenSq : 0.0;
         this.invLen=Math.sqrt(this.invLenSq);
         this.hw0 = hw0;
         this.hw1 = hw1;
         this.stage0 = stage0; this.stage1 = stage1;
         this.bias0 = bias0; this.bias1 = bias1;
         this.prog0 = prog0;
         this.prog1 = prog1;
         this.minX = Math.min(x0, x1) - pad;
         this.maxX = Math.max(x0, x1) + pad;
         this.minZ = Math.min(z0, z1) - pad;
         this.maxZ = Math.max(z0, z1) + pad;
      }
   }

   private static final class River {
      final long id;
      final int sourceX;
      final int sourceZ;
      final double tarnR;
      final Segment[] segments;
      final Segment[] mouthArm, feeder;
      final FloodplainGeometry.Fan fan;

      River(long id, int sourceX, int sourceZ, double tarnR, Segment[] segments, Segment[] mouthArm, Segment[] feeder,FloodplainGeometry.Fan fan) {
         this.fan=fan;
         this.id = id;
         this.sourceX = sourceX;
         this.sourceZ = sourceZ;
         this.tarnR = tarnR;
         this.segments = segments;
         this.mouthArm = mouthArm; this.feeder=feeder;
      }
   }
}
