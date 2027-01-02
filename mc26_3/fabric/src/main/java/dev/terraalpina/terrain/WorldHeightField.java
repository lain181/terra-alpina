package dev.terraalpina.terrain;

/**
 * Pre-erosion, pre-hydrology partition-of-unity HeightField.Area.
 * Combines Alpine, Scottish/Westfjords, Boreal Plain, and Volcanic/Sulfur Caldera relief cleanly,
 * uses routed watersheds and lowland distributaries, and descends across a shelf into open sea at Y=64.
 */
public final class WorldHeightField implements HeightField.Area {
   private static final ThreadLocal<double[]> RIVER_SCRATCH = ThreadLocal.withInitial(() -> new double[6]);
   private static final ThreadLocal<double[]> FLOOR=ThreadLocal.withInitial(()->new double[10]);
   private static final ThreadLocal<StructuralFabric.Sample> STRIKE=ThreadLocal.withInitial(StructuralFabric.Sample::new);
   private final long seed;
   private final GlacialRanges alpine;
   final CoastalTroughs troughs;
   final SedimentaryCoast pockets;
   private final NaturalLandmarks dryLandmarks;
   private final MountainFoothills foothills;
   private final boolean compactCoasts;
   private final boolean catchment;

   WorldHeightField(long seed, GlacialRanges alpine, boolean modern) {
      this(seed, alpine, modern, false);
   }

   WorldHeightField(long seed, GlacialRanges alpine, boolean modern, boolean compactCoasts) {
      this(seed,alpine,modern,compactCoasts,false);
   }

   WorldHeightField(long seed,GlacialRanges alpine,boolean modern,boolean compactCoasts,boolean catchment){
      this.catchment=catchment;
      this.seed = seed;
      this.compactCoasts = compactCoasts;
      this.alpine = alpine;
      this.foothills = null;
      this.troughs = modern ? new CoastalTroughs(seed,alpine) : null;
      RiverNetwork.register(seed, alpine);
      this.pockets=!modern ? null : new SedimentaryCoast(seed,(x0,z0,x1,z1)->{
         HeightField field=alpine.forArea(x0,z0,x1,z1);
         double[] weights=new double[4];
         return (x,z)->blendedElevation(seed,x,z,field.elevation(x,z),weights,false);
      },this.troughs);
      this.dryLandmarks = modern ? new NaturalLandmarks(seed, this::forArea) : null;
   }

   // Same ridge graph and coast cache, and no new watershed or landmark cache.
   private WorldHeightField(WorldHeightField base, MountainFoothills foothills) {
      this.catchment=base.catchment;
      this.seed=base.seed;
      this.compactCoasts=base.compactCoasts;
      this.alpine=base.alpine;
      this.troughs=base.troughs;
      this.pockets=base.pockets;
      this.dryLandmarks=null;
      this.foothills=foothills;
   }

   WorldHeightField foothillGeometry(MountainFoothills foothills) {
      return new WorldHeightField(this,foothills);
   }

   private void terrainWeights(long seed,double x,double z,double[] w) {
      if(foothills==null)SpawnProvince.weights(seed,x,z,w,catchment);
      else foothills.terrainWeights(x,z,w);
   }

   void finishDryLandmarks(int x, int z, int spacing, int width, float[] height, short[] water) {
      if (dryLandmarks != null) dryLandmarks.apply(x,z,spacing,width,height,water);
   }

   boolean usesAlpineErosion() {
      return this.alpine.usesAlpineErosion();
   }

   @Override
   public HeightField forArea(int minX, int minZ, int maxX, int maxZ) {
      HeightField alpineField = this.alpine.forArea(minX, minZ, maxX, maxZ);
      return (x, z) -> {
         double ah = alpineField.elevation(x, z);
         return blendedElevation(this.seed, x, z, ah);
      };
   }

   void sampleGrid(int originX, int originZ, int spacing, int width, float[] out) {
      this.alpine.sampleGrid(originX, originZ, spacing, width, out);
      double[] w = new double[4];
      for (int gz = 0; gz < width; gz++) {
         int z = originZ + gz * spacing;
         int row = gz * width;
         for (int gx = 0; gx < width; gx++) {
            int x = originX + gx * spacing;
            int idx = row + gx;
            out[idx] = (float)blendedElevation(this.seed, x, z, out[idx], w);
         }
      }
   }

   private double blendedElevation(long seed, double x, double z, double alpineH) {
      double[] w = new double[4];
      return blendedElevation(seed, x, z, alpineH, w);
   }

   private double blendedElevation(long seed, double x, double z, double alpineH, double[] w) {
      return blendedElevation(seed,x,z,alpineH,w,true);
   }

   private double blendedElevation(long seed, double x, double z, double alpineH, double[] w, boolean allowPocket) {
      double[] rv = this.troughs==null ? RIVER_SCRATCH.get() : FLOOR.get();
      RiverNetwork.forSeed(seed).sample(x, z, rv);
      terrainWeights(seed, x, z, w);
      double riverSurf = riverSurfaceRaw(seed, x, z);
      double uplift = riverSurf - BiomeClimate.SEA_LEVEL;
      double h = 0.0;
      if (w[0] > 0.0005) {
         h += w[0] * (alpineElevation(seed, x, z, alpineH) + uplift);
      }
      if (w[1] > 0.0005) {
         h += w[1] * (scottishElevation(seed, x, z, alpineH) + uplift);
      }
      if (w[2] > 0.0005) {
         h += w[2] * (borealPlainElevation(seed, x, z) + uplift);
      }
      if (w[3] > 0.0005) {
         h += w[3] * volcanicElevation(seed, x, z, alpineH, uplift);
      }
      h = applyContinentalRivers(seed, x, z, h, localRiverStage(riverSurf,rv), w, rv);
      double coast=applyOceanCoast(seed, x, z, h, w, rv, allowPocket);
      if(this.troughs==null) return coast;
      double inherited=this.troughs.bed(x,z,coast);
      return allowPocket && inherited>53 && inherited<83
          ? this.pockets.bed(x,z,inherited) : inherited;
   }

   @Override
   public void finishGrid(int originX, int originZ, int spacing, int width, float[] elevations) {
      float[] preFinish = elevations.clone();
      this.alpine.finishGrid(originX, originZ, spacing, width, elevations);
      RiverNetwork rn = RiverNetwork.forSeed(this.seed);
      double[] rv = this.troughs==null ? RIVER_SCRATCH.get() : FLOOR.get();
      double[] pw = new double[4];
      for (int gz = 0; gz < width; gz++) {
         int z = originZ + gz * spacing;
         int row = gz * width;
         for (int gx = 0; gx < width; gx++) {
            int x = originX + gx * spacing;
            int idx = row + gx;
            terrainWeights(this.seed, x, z, pw);
            double pre = preFinish[idx];
            double seaW = BiomeClimate.oceanWeight(this.seed, x, z);
            rn.sample(x, z, rv);
            double tarnVal = rv[3];
            double riverW = Math.max(tarnVal, 1.0 - TerrainNoise.smooth(rv[1] * 0.85, rv[1] * 8.4 + 130.0, rv[0]));
            double riverSurf = localRiverStage(riverSurfaceRaw(this.seed, x, z),rv);
            double lowRiverDamp = riverW * (1.0 - TerrainNoise.smooth(Math.max(92.0, riverSurf + 18.0), riverSurf + 66.0, pre));
            double coastDamp = seaW * (1.0 - TerrainNoise.smooth(115.0, 175.0, pre));
            double basin = pw[3] > 0.35 ? geothermalBasinMask(this.seed, x, z) : 0.0;
            double damp = Math.min(1.0, 0.55 * pw[0] + pw[2] + 0.78 * pw[3] + coastDamp + lowRiverDamp + basin);
            if (damp > 0.0005) {
               elevations[idx] = (float)TerrainNoise.lerp(elevations[idx], pre, damp);
            }

            double sv = pw[1] + 0.25 * pw[3];
            if (sv > 0.05 && pre > 88.0F && basin < 0.45) {
               int x0 = Math.max(0, gx - 1);
               int x1 = Math.min(width - 1, gx + 1);
               int z0 = Math.max(0, gz - 1);
               int z1 = Math.min(width - 1, gz + 1);
               double dx = (preFinish[row + x1] - preFinish[row + x0]) / ((double)(x1 - x0) * spacing);
               double dz = (preFinish[z1 * width + gx] - preFinish[z0 * width + gx]) / ((double)(z1 - z0) * spacing);
               double slope = Math.sqrt(dx * dx + dz * dz);
               double flankMask = TerrainNoise.smooth(0.05, 0.45, sv)
                  * TerrainNoise.smooth(88.0, 142.0, pre)
                  * TerrainNoise.smooth(0.22, 0.65, slope)
                  * (1.0 - TerrainNoise.smooth(0.10, 0.45, basin))
                  * (1.0 - TerrainNoise.smooth(0.32, 0.62, seaW));
               if (flankMask > 0.001) {
                  double rx = x * 0.92 + z * 0.39;
                  double rz = z * 0.92 - x * 0.39;
                  double w1 = 24.0 * TerrainNoise.sample(this.seed + 6811L, x, z, 96.0);
                  double w2 = 20.0 * TerrainNoise.sample(this.seed + 6812L, x, z, 104.0);
                  double flute = TerrainNoise.sample(this.seed + 6813L, rx + w1, (rz + w2) * 0.65, 110.0);
                  double chute = 1.0 - TerrainNoise.smooth(0.015, 0.32, Math.abs(flute));
                  double ribRaw = 1.0 - Math.abs(TerrainNoise.sample(this.seed + 6814L, (rx + w1 * 0.4) * 0.72, rz, 92.0));
                  double rib = 4.5 * (ribRaw * ribRaw - 0.34);
                  double strataMod = TerrainNoise.smooth(-0.45, 0.55, TerrainNoise.sample(this.seed + 6815L, x, z, 138.0));
                  double delta = flankMask * (rib - (3.8 + 2.8 * strataMod) * chute);
                  double minFlankFloor = riverW > 0.05 ? Math.max(84.0, riverSurf + 3.0) : 84.0;
                  elevations[idx] = (float)Math.max(minFlankFloor, elevations[idx] + delta);
               }
            }

            // Keep the eroded thalweg wet without stamping a second, narrower canal
            // with a different bank ceiling on top of the original valley cross-section.
            double wet = Math.max(rv[2], 1.0 - TerrainNoise.smooth(rv[1] * 0.38, rv[1] * 1.24, rv[0]));
            if (wet > 0.0) {
               double softDepth=TerrainNoise.lerp(2.4,5.2,rv[4]);
               if(rv.length>=10)softDepth=Math.max(1.7,softDepth+FloodplainGeometry.depthShift(rv,rv[1]));
               double softBed=riverSurf-softDepth;
               elevations[idx] = (float)TerrainNoise.lerp(elevations[idx], Math.min(elevations[idx], softBed), wet);
            }
            double bar = mouthBar(this.seed, x, z, seaW, riverSurf, rv);
            if (bar > 0) {
               elevations[idx] = (float)TerrainNoise.lerp(elevations[idx],
                  Math.max(elevations[idx], riverSurf + 2.0), bar);
            }
         }
      }
   }

   /**
    * Pre-erosion terrain sculptor for Scottish Highlands & Westfjords built directly on GlacialRanges (alpineH):
    * Preserves jagged serrated ridge spines, branching spurs, cirques, and eroded U-valleys with zero flat tabletop caps.
    */
   static double scottishElevation(long seed, double x, double z, double alpineH) {
      double vx = x + 165.0 * TerrainNoise.sample(seed + 6101L, x, z, 480.0)
         + 42.0 * TerrainNoise.sample(seed + 6102L, x, z, 155.0);
      double vz = z + 165.0 * TerrainNoise.sample(seed + 6103L, x, z, 480.0)
         + 42.0 * TerrainNoise.sample(seed + 6104L, x, z, 155.0);

      double above = Math.max(0.0, alpineH - 72.0);
      double baseBench = 71.0 + 0.36 * above;
      double escarT = Math.min(1.55, Math.max(0.0, above - 48.0) / 215.0);
      double escarpment = 102.0 * Math.pow(escarT, 1.32) * TerrainNoise.smooth(32.0, 118.0, above);
      double raw = baseBench + escarpment;

      double benchZone = TerrainNoise.smooth(22.0, 70.0, above) * (1.0 - TerrainNoise.smooth(145.0, 215.0, above));
      if (benchZone > 0.001) {
         double bWarp = 18.0 * TerrainNoise.sample(seed + 6145L, vx, vz, 220.0);
         double bPhase = (raw + bWarp) / 36.0;
         double bFrac = bPhase - Math.floor(bPhase);
         double bStep = (TerrainNoise.smooth(0.18, 0.72, bFrac) - bFrac) * 6.5;
         raw += bStep * benchZone;
      }

      double slopeMask = TerrainNoise.smooth(24.0, 108.0, above);
      if (slopeMask > 0.0) {
         double r1 = 1.0 - Math.abs(TerrainNoise.sample(seed + 6141L, vx * 0.86 - vz * 0.51, vz * 0.86 + vx * 0.51, 460.0));
         double r2 = 1.0 - Math.abs(TerrainNoise.sample(seed + 6142L, vx * 0.54 + vz * 0.84, vz * 0.54 - vx * 0.84, 215.0));
         double areteMod = (0.68 * r1 + 0.32 * r2 - 0.48) * 24.0;
         raw += areteMod * slopeMask;
      }

      // Broad outwash flats interleave with wind-scoured rock swells; do not flatten mountain spines.
      double low = 1.0 - TerrainNoise.smooth(23.0, 115.0, above);
      if (low > 0) {
         double plain = TerrainNoise.smooth(-0.15, 0.47, TerrainNoise.sample(seed + 6151L, vx, vz, 910.0));
         double flat = 75.0 + 2.7 * TerrainNoise.sample(seed + 6152L, vx, vz, 510.0)
            + 0.85 * TerrainNoise.sample(seed + 6153L, x, z, 145.0);
         double rocks = 11.0 * TerrainNoise.sample(seed + 6154L, vx * 0.64 + vz * 0.37, vz - vx * 0.42, 215.0);
         raw = TerrainNoise.lerp(raw + (1.0 - plain) * low * (9.0 + rocks), flat, 0.82 * plain * low);
      }
      return Math.max(67.0, raw);
   }

   /**
    * Pre-erosion terrain sculptor for Northern Boreal Plain Forests & Rolling Misty Forested Hills:
    * Gentle low taiga plains (Y ~ 68..86) grading into soft rolling hills (Y ~ 88..146).
    * Continuous rivers flow through these plains via applyContinentalRivers.
    */
   static double alpineElevation(long seed, double x, double z, double alpineH) {
      if (alpineH <= 95.0) {
         return alpineH;
      }
      double above = alpineH - 95.0;
      // Lauterbrunnen/Swiss Alps calibration: steepen sweeping lower-to-mid glacial U-valley walls
      // while gently rounding extreme summit needles above 460m into broad cirques & pyramid shoulders.
      double wallLift = 38.0 * TerrainNoise.smooth(25.0, 235.0, above);
      double h = alpineH + wallLift;
      if (h > 460.0) {
         h = 460.0 + (h - 460.0) * 0.65;
      }
      return h;
   }

   static double borealPlainElevation(long seed, double x, double z) {
      double vx = x + 120.0 * TerrainNoise.sample(seed + 6301L, x, z, 460.0);
      double vz = z + 120.0 * TerrainNoise.sample(seed + 6302L, x, z, 460.0);
      // Lapland/Oulanka-calibrated undulating taiga plain (p50 ~0.09-0.11 instead of dead-flat 0.05)
      double swell = 0.58 * TerrainNoise.sample(seed + 6311L, vx, vz, 380.0)
         + 0.28 * TerrainNoise.sample(seed + 6312L, vx, vz, 150.0)
         + 0.14 * TerrainNoise.sample(seed + 6313L, x, z, 68.0);
      double microRoll = TerrainNoise.sample(seed + 6314L, x, z, 44.0);
      double plainHeight = 76.5 + 14.5 * swell + 3.8 * microRoll;

      // Broad domed boreal fells / rolling forested hills (relief ~110-140m, gentle domes, zero cliffs)
      double hillWave = TerrainNoise.smooth(-0.18, 0.56, TerrainNoise.sample(seed + 6305L, vx, vz, 880.0));
      double rollingNoise = 0.68 * TerrainNoise.sample(seed + 6306L, vx, vz, 680.0)
         + 0.32 * TerrainNoise.sample(seed + 6307L, vx, vz, 270.0);
      double rollingHills = 88.0 + 62.0 * Math.pow(Math.max(0.0, 0.54 + 0.46 * rollingNoise), 1.08);
      return Math.max(68.5, TerrainNoise.lerp(plainHeight, rollingHills, hillWave));
   }

   static double rawBasinField(long seed, double x, double z) {
      double vx = x + 150.0 * TerrainNoise.sample(seed + 6401L, x, z, 460.0)
         + 38.0 * TerrainNoise.sample(seed + 6405L, x, z, 140.0);
      double vz = z + 150.0 * TerrainNoise.sample(seed + 6402L, x, z, 460.0)
         + 38.0 * TerrainNoise.sample(seed + 6406L, x, z, 140.0);
      return 0.70 * TerrainNoise.sample(seed + 6441L, vx, vz, 740.0)
         + 0.30 * TerrainNoise.sample(seed + 6442L, vx, vz, 310.0);
   }

   /**
    * Broad organic caldera basin mask in [0.0, 1.0] for Terralith/Lithosphere geothermal sulfur plains.
    * Strictly isolated inland (oceanWeight <= 0.0005 && continentalness > 0.14) so Y=78 pools never meet Y=64 sea.
    */
   public static double geothermalBasinMask(long seed, double x, double z) {
      double vw = BiomeClimate.volcanicHighlandWeight(seed, x, z);
      if (vw <= 0.45) {
         return 0.0;
      }
      double seaW = BiomeClimate.oceanWeight(seed, x, z);
      if (seaW > 0.0005) {
         return 0.0;
      }
      double c = BiomeClimate.continentalness(seed, x, z);
      if (c <= 0.22) {
         return 0.0;
      }
      double rvMask = riverValleyMask(seed, x, z);
      if (rvMask >= 0.45) {
         return 0.0;
      }
      double inlandFade = TerrainNoise.smooth(0.22, 0.42, c);
      double riverFade = 1.0 - TerrainNoise.smooth(0.02, 0.45, rvMask);
      return TerrainNoise.smooth(0.45, 0.82, vw)
         * inlandFade
         * riverFade
         * TerrainNoise.smooth(0.02, 0.48, rawBasinField(seed, x, z));
   }

   /**
    * Warped multi-lobed field for irregular geothermal sulfur & travertine pools.
    */
   public static double sulfurPoolField(long seed, double x, double z) {
      double px = x + 36.0 * TerrainNoise.sample(seed + 6451L, x, z, 120.0);
      double pz = z + 36.0 * TerrainNoise.sample(seed + 6452L, x, z, 120.0);
      return 0.64 * TerrainNoise.sample(seed + 6453L, px, pz, 115.0)
         + 0.36 * TerrainNoise.sample(seed + 6454L, px, pz, 46.0);
   }

   /**
    * Pre-erosion terrain sculptor for GlacialRanges-driven Volcanic Highlands, Rugged Lava Ridges & Stepped Terralith Calderas.
    */
   static double volcanicDryElevation(long seed, double x, double z, double alpineH, double uplift) {
      double vx = x + 150.0 * TerrainNoise.sample(seed + 6401L, x, z, 480.0)
         + 36.0 * TerrainNoise.sample(seed + 6405L, x, z, 155.0);
      double vz = z + 150.0 * TerrainNoise.sample(seed + 6402L, x, z, 480.0)
         + 36.0 * TerrainNoise.sample(seed + 6406L, x, z, 155.0);

      double above = Math.max(0.0, alpineH - 74.0);
      // Landmannalaugar-calibrated concave-upward profile:
      // broad low-slope lava plains & ash flats (<0.15) rising monotonically into stepped volcanic ridges.
      double t = Math.min(1.65, above / 360.0);
      double baseVolc = 76.0 + 0.08 * above + 92.0 * Math.pow(t, 1.80) + uplift;

      // Subtle stepped basalt/rhyolite benches along mid/upper flanks
      double benchZone = TerrainNoise.smooth(75.0, 150.0, above) * (1.0 - TerrainNoise.smooth(240.0, 340.0, above));
      if (benchZone > 0.001) {
         double bWarp = 16.0 * TerrainNoise.sample(seed + 6428L, vx, vz, 240.0);
         double bPhase = (baseVolc + bWarp) / 34.0;
         double bFrac = bPhase - Math.floor(bPhase);
         baseVolc += (TerrainNoise.smooth(0.18, 0.74, bFrac) - bFrac) * 3.8 * benchZone;
      }

      // Broad cohesive volcanic buttresses (lower cliff bend, closer to Iceland 5.5 deg)
      double rib1 = 1.0 - Math.abs(TerrainNoise.sample(seed + 6426L, vx * 0.85 - vz * 0.52, vz * 0.85 + vx * 0.52, 280.0));
      double rib2 = 1.0 - Math.abs(TerrainNoise.sample(seed + 6427L, vx * 0.52 + vz * 0.85, vz * 0.52 - vx * 0.85, 130.0));
      double lavaRib = 0.70 * Math.pow(rib1, 1.30) + 0.30 * Math.pow(rib2, 1.30);
      double valleyHummock = 3.0 * (lavaRib - 0.34) * (1.0 - TerrainNoise.smooth(86.0 + uplift, 114.0 + uplift, baseVolc));
      double slopeRib = 7.0 * (lavaRib - 0.38) * TerrainNoise.smooth(98.0 + uplift, 170.0 + uplift, baseVolc);
      return Math.max(78.5 + uplift, baseVolc + valleyHummock + slopeRib);
   }

   static double volcanicElevation(long seed, double x, double z, double alpineH, double uplift) {
      double vx = x + 140.0 * TerrainNoise.sample(seed + 6401L, x, z, 440.0)
         + 36.0 * TerrainNoise.sample(seed + 6405L, x, z, 135.0);
      double vz = z + 140.0 * TerrainNoise.sample(seed + 6402L, x, z, 440.0)
         + 36.0 * TerrainNoise.sample(seed + 6406L, x, z, 135.0);

      double dryVolcanic = volcanicDryElevation(seed, x, z, alpineH, uplift);

      double basin = geothermalBasinMask(seed, x, z);
      if (basin <= 0.0) {
         return dryVolcanic;
      }

      double valleyFloor = 81.6 + 1.8 * TerrainNoise.sample(seed + 6443L, x, z, 95.0)
         + 0.6 * TerrainNoise.sample(seed + 6444L, x, z, 38.0);
      double calderaBlend = Math.pow(basin, 0.85);
      double h = TerrainNoise.lerp(dryVolcanic, valleyFloor, calderaBlend);

      double poolZone = TerrainNoise.smooth(0.42, 0.72, basin);
      if (poolZone > 0.0) {
         double pf = sulfurPoolField(seed, x, z);
         double poolMask = poolZone * TerrainNoise.smooth(-0.02, 0.34, pf);
         double poolFloor = 66.2 + 4.2 * (1.0 - TerrainNoise.smooth(0.10, 0.65, pf))
            + 0.8 * TerrainNoise.sample(seed + 6455L, x, z, 28.0);
         double innerRimMask = poolZone * TerrainNoise.smooth(-0.14, 0.06, pf) * (1.0 - poolMask);
         double outerShelfMask = poolZone * TerrainNoise.smooth(-0.28, -0.06, pf) * (1.0 - TerrainNoise.smooth(-0.14, 0.06, pf));
         h = TerrainNoise.lerp(h, 80.8 + 0.5 * TerrainNoise.sample(seed + 6457L, x, z, 42.0), outerShelfMask * 0.76);
         h = TerrainNoise.lerp(h, 79.0 + 0.35 * TerrainNoise.sample(seed + 6456L, x, z, 36.0), innerRimMask * 0.85);
         h = TerrainNoise.lerp(h, poolFloor, poolMask);
      }
      return h;
   }

   /**
    * Smooth downhill river water surface elevation in blocks: starts in high mountain/highland interiors (Y ~ 74..96)
    * and descends gently (gradient <= 0.045 blocks/block) to SEA_LEVEL = 64 at ocean estuaries.
    */
   public static double riverSurfaceRaw(long seed, double x, double z) {
      double distSq = x * x + z * z;
      if (distSq <= 1150.0 * 1150.0) {
         return BiomeClimate.SEA_LEVEL;
      }
      double c = BiomeClimate.continentalness(seed, x, z);
      double coastFade = TerrainNoise.smooth(0.04, 0.14, c);
      if (coastFade <= 0.0005) {
         return BiomeClimate.SEA_LEVEL;
      }
      double mc = BiomeClimate.macroContinentalness(seed, x, z);
      double inland = TerrainNoise.smooth(0.04, 0.62, mc);
      if (inland <= 0.0005) {
         return BiomeClimate.SEA_LEVEL;
      }
      double spawnFade = TerrainNoise.smooth(1150.0, 1750.0, Math.sqrt(distSq));
      double t = BiomeClimate.temperature(seed, x, z);
      double m = BiomeClimate.moisture(seed, x, z);
      double plainSmooth = TerrainNoise.smooth(-0.10, 0.55, -0.55 * t - 0.55 * m);
      double plainScale = 1.0 - 0.65 * plainSmooth;
      double headLift = 0.72 + 0.28 * TerrainNoise.smooth(-0.25, 0.65, TerrainNoise.sample(seed + 6755L, x, z, 3800.0));
      return BiomeClimate.SEA_LEVEL + 32.0 * coastFade * inland * spawnFade * plainScale * headLift;
   }

   /**
    * Water level for an active downhill watershed river channel or highland spring tarn, or 0 outside channels.
    */
   private static double localRiverStage(double raw, double[] sample) {
      if (!Double.isFinite(sample[5])) return raw;
      // Do not change province uplift or any cell outside a routed valley.
      double blend=1.0-TerrainNoise.smooth(1.6*sample[1],8.4*sample[1]+126.0,sample[0]);
      return TerrainNoise.lerp(raw,sample[5],blend);
   }

   public static double routedRiverSurface(long seed, double x, double z) {
      double[] rv=RIVER_SCRATCH.get();
      RiverNetwork.forSeed(seed).sample(x,z,rv);
      return localRiverStage(riverSurfaceRaw(seed,x,z),rv);
   }

   public static int riverWaterLevelAt(long seed, double x, double z) {
      double distSq = x * x + z * z;
      if (distSq <= 1150.0 * 1150.0 || BiomeClimate.oceanWeight(seed, x, z) > 0.02) {
         return 0;
      }
      double[] rv = RIVER_SCRATCH.get();
      RiverNetwork.forSeed(seed).sample(x, z, rv);
      if (rv[0] < rv[1] * 1.40 || rv[2] > 0.02) {
         return Math.max(BiomeClimate.SEA_LEVEL, (int)Math.round(localRiverStage(riverSurfaceRaw(seed,x,z),rv)));
      }
      return 0;
   }

   /**
    * Smooth river valley proximity mask in [0.0, 1.0] for GlacialLakes suppression and narrow channel detection.
    */
   public static double riverValleyMask(long seed, double x, double z) {
      double distSq = x * x + z * z;
      if (distSq <= 1150.0 * 1150.0) {
         return 0.0;
      }
      double[] rv = RIVER_SCRATCH.get();
      RiverNetwork.forSeed(seed).sample(x, z, rv);
      double segV = rv[0] >= rv[1] * 4.0 ? 0.0 : 1.0 - TerrainNoise.smooth(rv[1] * 0.85, rv[1] * 4.0, rv[0]);
      return Math.max(rv[3], segV);
   }

   /**
    * Full gorge influence mask in [0.0, 1.0] covering widened spur-warped mountain river aprons.
    */
   public static double riverInfluenceMask(long seed, double x, double z) {
      double distSq = x * x + z * z;
      if (distSq <= 1150.0 * 1150.0) {
         return 0.0;
      }
      double[] rv = RIVER_SCRATCH.get();
      RiverNetwork.forSeed(seed).sample(x, z, rv);
      double maxReach = rv[1] * 8.4 + 130.0;
      double segV = rv[0] >= maxReach ? 0.0 : 1.0 - TerrainNoise.smooth(rv[1] * 0.85, maxReach, rv[0]);
      return Math.max(rv[3], segV);
   }

   private static double applyContinentalRivers(long seed, double x, double z, double h, double riverSurface, double[] w, double[] rv) {
      double distSq = x * x + z * z;
      if (distSq <= 1150.0 * 1150.0) {
         return h;
      }
      double d = rv[0];
      double halfW = rv[1];
      double tarnChan = rv[2];
      double tarnVal = rv[3];
      double prog = rv[4];
      if (d >= halfW * 8.4 + 130.0 && tarnVal <= 0.0005) {
         return h;
      }

      // Widen the valley as the amount of incision increases, instead of squeezing
      // hundreds of blocks of relief into a width chosen only by the water channel.
      // The entire profile fits inside RiverNetwork's tile halo, including its warp.
      double seaW = BiomeClimate.oceanWeight(seed, x, z);
      double incision = Math.max(0.0, h - riverSurface);
      double toe = halfW * 1.15;
      double shoulder = Math.min(halfW * 8.4 + 108.0,
         Math.max(halfW * 3.2, toe + 28.0 + 1.85 * incision));
      double warp = 0.10 * (shoulder - toe) * TerrainNoise.sample(seed + 6721L, x, z, 270.0);
      shoulder += warp * (1.0 - TerrainNoise.smooth(halfW * 7.0 + 75.0, halfW * 8.4 + 108.0, shoulder));
      double rise = TerrainNoise.smooth(toe, shoulder, d);
      double foot = riverSurface + 2.4 + 1.6 * TerrainNoise.sample(seed + 6712L, x, z, 180.0);
      double depth = TerrainNoise.lerp(3.2, 6.5, prog) + 3.0 * TerrainNoise.smooth(0.02, 0.35, seaW);
      if(rv.length>=10 && rv[7]>0) {
         depth=Math.max(1.85,depth+FloodplainGeometry.depthShift(rv,halfW));
         halfW=FloodplainGeometry.width(halfW,rv);
      }
      double thalweg = riverSurface - depth - 0.75 * TerrainNoise.sample(seed + 6711L, x, z, 100.0);
      double bed = TerrainNoise.lerp(thalweg, foot, TerrainNoise.smooth(halfW * 0.42, halfW * 1.52, d));
      double section = TerrainNoise.lerp(bed, h, rise);
      double bowl = TerrainNoise.lerp(h, Math.min(h, foot), tarnVal);
      bowl = TerrainNoise.lerp(bowl, Math.min(bowl, thalweg), tarnChan);
      double old=Math.min(h,Math.min(section,bowl));
      return rv.length>=10 ? FloodplainGeometry.sculpt(old,riverSurface,rv) : old;
   }

   /**
    * Universal continental coastline transition into real open oceans (SEA_LEVEL = 64):
    * Mountain ridges jut out as dramatic headlands/fjords directly into deep water; traced river mouths open cleanly into bays.
    */
   private double applyOceanCoast(long seed, double x, double z, double h, double[] w, double[] rv, boolean allowCompact) {
      double seaW = BiomeClimate.oceanWeight(seed, x, z);
      double ridgeProm = TerrainNoise.smooth(105.0, 215.0, h) * 0.10 * (1.0 - TerrainNoise.smooth(0.45, 0.85, seaW));
      double effSeaW = Math.clamp(seaW - ridgeProm, 0.0, 1.0);
      if (effSeaW <= 0.0005) {
         if (seaW <= 0.0005
            && x * x + z * z > BiomeClimate.SPAWN_CORE_RADIUS * BiomeClimate.SPAWN_CORE_RADIUS
            && w[0] < 0.999
            && riverValleyMask(seed, x, z) <= 0.001) {
            return Math.max(66.5, h);
         }
         return h;
      }

      double vx = x + 150.0 * TerrainNoise.sample(seed + 6101L, x, z, 460.0);
      double vz = z + 150.0 * TerrainNoise.sample(seed + 6103L, x, z, 460.0);
      double seabed = 28.0 + 18.0 * (0.5 + 0.5 * TerrainNoise.sample(seed + 6172L, x, z, 320.0))
         + 4.0 * TerrainNoise.sample(seed + 6173L, x, z, 85.0);

      double sheerBiomeBias = w[0] * 0.25 + w[1] * 0.50 + w[2] * 0.15 + w[3] * 0.35;
      double coastNoise = 0.5 + 0.5 * TerrainNoise.sample(seed + 6171L, vx, vz, 520.0);
      double mountainCoast = TerrainNoise.smooth(98.0, 145.0, h);
      double sheerCoast = Math.max(
         mountainCoast * 0.88,
         TerrainNoise.smooth(0.42, 0.70, 0.58 * coastNoise + 0.42 * sheerBiomeBias)
      );

      // Keep river estuaries open directly into bays without thin parallel spits or headland dams
      double dryLandMask = TerrainNoise.smooth(59.0, 67.0, h);
      double riverMouthChannel = Math.max(rv[2], 1.0 - TerrainNoise.smooth(rv[1] * 0.72, rv[1] * 1.45, rv[0]));
      double mouthBayDrop = Math.max(TerrainNoise.smooth(0.03, 0.14, seaW) * (1.0 - dryLandMask), riverMouthChannel);

      // Keep inherited falloff in narrow estuaries, freshwater tarns and the
      // protected paths used to trace a glacial inlet or select a pocket beach.
      // Macro coastline, watersheds, and climate remain in world coordinates.
      final double coastFreedom = compactCoasts && allowCompact && seaW > .26
         ? CompactCoastalRelief.freedom(x,z,seaW,rv,troughs) : 0;
      final double shoreW=coastFreedom>0
         ? CompactCoastalRelief.shoreWeight(seed,x,z,effSeaW,coastFreedom) : effSeaW;

      // Style A: Jagged mountain headlands & cliffs plunging into deep ocean fjords with serrated spur breakup (no flat roofs)
      double coastalEase = 1.0 - 0.22 * TerrainNoise.smooth(0.0, 0.40, seaW) * TerrainNoise.smooth(190.0, 340.0, h);
      double headlandTop = TerrainNoise.lerp(h, Math.max(84.0, 64.0 + (h - 64.0) * coastalEase), dryLandMask);
      double coastSpur = (0.09 * TerrainNoise.sample(seed + 6181L, x, z, 155.0)
         + 0.045 * TerrainNoise.sample(seed + 6182L, x, z, 62.0)) * TerrainNoise.smooth(92.0, 155.0, h);
      double stackN = TerrainNoise.sample(seed + 6179L, x, z, 54.0);
      double flatStack = Math.min(1.0, TerrainNoise.smooth(0.62, 0.74, stackN))
         * TerrainNoise.smooth(0.44, 0.60, effSeaW)
         * sheerCoast
         * Math.clamp(w[1] + w[3], 0.0, 1.0)
         * (1.0 - riverMouthChannel);

      double lowlandMask = (1.0 - TerrainNoise.smooth(98.0, 132.0, h)) * dryLandMask;
      double outwashPlain = 68.5 + 2.0 * TerrainNoise.sample(seed + 6174L, x, z, 95.0);
      double oceanElev=oceanBed(h,effSeaW,headlandTop,coastSpur,seabed,lowlandMask,outwashPlain,sheerCoast);
      if (shoreW < effSeaW) {
         double expanded=oceanBed(h,shoreW,headlandTop,coastSpur,seabed,lowlandMask,outwashPlain,sheerCoast);
         // Project low shelves, not a second high coastal wall. Offshore beds
         // substantially below sea level cannot become accidental dry dams.
         double gain=Math.max(0,expanded-oceanElev);
         oceanElev += Math.min(gain,21.0);
      }
      oceanElev = TerrainNoise.lerp(oceanElev, Math.min(oceanElev, 52.0), mouthBayDrop);

      // Drown the low bench on the flanks of a sea-connected lower trunk.
      // Previously a nearly level 68.5-block outwash plate intersected the
      // coast contour and the river stencil as two long, knife-point polygons.
      // A drowned floodplain grades into tidal flats; high rock headlands and
      // all shores without a nearby ocean-bound channel retain their profile.
      if (rv[4] > 0.70 && seaW > 0.10 && seaW < 0.68 && rv[0] < rv[1]*6.4 && oceanElev<85.0) {
         double lower=TerrainNoise.smooth(0.70,0.87,rv[4]);
         double tide=TerrainNoise.smooth(0.10,0.32,seaW)*(1.0-TerrainNoise.smooth(0.48,0.68,seaW));
         double flank=1.0-TerrainNoise.smooth(rv[1]*1.15,rv[1]*6.4,rv[0]);
         double low=1.0-TerrainNoise.smooth(70.0,85.0,oceanElev);
         double shoreGrain=TerrainNoise.sample(seed+6174L,vx,vz,135.0);
         double bench=60.6 + 4.0*TerrainNoise.smooth(1.1,5.2,rv[0]/rv[1]) + 3.9*shoreGrain;
         oceanElev=TerrainNoise.lerp(oceanElev,Math.min(oceanElev,bench),lower*tide*flank*low);
      }

      // Confine skerries to the continental shelf. A drowned, elongated bedrock belt
      // supplies a family of islands rather than a scattering of identical round bumps.
      if (seaW <= 0.42 || riverMouthChannel >= 0.999) return oceanElev + flatStack * 22.0;
      double c = BiomeClimate.continentalness(seed, x, z);
      double shelf = TerrainNoise.smooth(-0.61, -0.28, c) * TerrainNoise.smooth(0.42, 0.69, seaW);
      if (shelf < 0.001 && coastFreedom <= 0) return oceanElev + flatStack * 22.0;
      // Preserve the legacy floor when the compact pass is excluded, while
      // damping cliff stacks which alone could breach in the deep open sea.
      if (shelf <= 0) return oceanElev + flatStack * 22.0 * (1-coastFreedom);
      double sx = x + 72.0 * TerrainNoise.sample(seed + 6175L, x, z, 330.0);
      double sz = z + 65.0 * TerrainNoise.sample(seed + 6176L, x, z, 275.0);
      double along = 0.83 * sx + 0.56 * sz, across = -0.56 * sx + 0.83 * sz;
      double belt = TerrainNoise.smooth(-0.06, 0.56,
         TerrainNoise.sample(seed + 6191L, along * 0.55, across * 1.32, 580.0));
      double crowns = 0.66 * TerrainNoise.sample(seed + 6177L, along * 0.62, across, 182.0)
         + 0.34 * TerrainNoise.sample(seed + 6178L, along, across, 66.0);
      double ridge = TerrainNoise.smooth(-0.32, 0.63, crowns);
      double primary=shelf*belt*ridge*(1.0-riverMouthChannel);
      double inherited=oceanElev+flatStack*22.0+shelf*belt*ridge*52.0*(1.0-riverMouthChannel);
      double legacy=inherited, strike=primary, strikeHeight=52;
      if (this.troughs!=null && c<-.30) {
         // New outcrops are an OUTER-shelf process. Inshore tidal basins are not
         // automatically open water: in particular a sheltered lagoon may have
         // sea-level freshwater and must not be filled with fabricated skerries.
         // Keep existing inner-shelf geometry; ramp across the outer transition.
         // Only marine shelf outcrops use resistant bands. The same seed-anchored
         // fabric steers the neighbouring glacial ridges. Layered rock is locally
         // directional but a sediment plain is not turned into parallel teeth.
         StructuralFabric.Sample fabric=STRIKE.get();StructuralFabric.sample(seed,sx,sz,fabric);
         double exposure=Math.clamp(.12+.68*sheerCoast+.20*(w[0]+w[1])+.14*w[3],0,1);
         double pocket=TerrainNoise.sample(seed+6191L,sx,sz,615);
         double fabricBelt=TerrainNoise.smooth(-.23,.46,.74*pocket+.26*fabric.rib);
         double grain=.61*TerrainNoise.sample(seed+6177L,sx,sz,177)+.39*TerrainNoise.sample(seed+6178L,sx,sz,70);
         double crown=TerrainNoise.smooth(-.30,.54,(.36+.26*exposure)*fabric.rib+(.64-.26*exposure)*grain);
         double direction=TerrainNoise.smooth(.30,.39,-c);
         if (coastFreedom > 0) {
            // A broad old rock root that rises above the sea on its own
            // still owns its island. Shift only the lower shelf into the
            // regional fabric, not an already usable island's core.
            double root=TerrainNoise.smooth(58,65,oceanElev+52*primary);
            double transition=direction*(1-root);
            strike=TerrainNoise.lerp(primary,shelf*fabricBelt*crown*(1-riverMouthChannel),transition);
            strikeHeight=TerrainNoise.lerp(52,47+10*exposure,transition);
         }
         double structured=oceanElev+flatStack*22.0+shelf*fabricBelt*crown*(47+10*exposure)*(1-riverMouthChannel);
         // Old submerged bathymetry is not imposed as the new fabric. Keep the
         // resistant roots of ALREADY emerging islands; a change in bedrock strike
         // must not erase a whole established archipelago or dam a traced mouth.
         double remnant=TerrainNoise.smooth(51.0,66.0,inherited);
         double surviving=TerrainNoise.lerp(oceanElev+flatStack*22.0,inherited,remnant);
         legacy=TerrainNoise.lerp(inherited,Math.max(structured,surviving),TerrainNoise.smooth(.30,.39,-c));
      }
      if (coastFreedom <= 0) return legacy;
      double single=CompactCoastalRelief.shelfRelief(oceanElev,strike,strikeHeight,flatStack,c);
      return TerrainNoise.lerp(legacy,single,coastFreedom);
   }

   private static double oceanBed(double h,double sea,double headland,double spur,double bottom,double lowland,
                                  double outwash,double sheer) {
      double cliffDrop=TerrainNoise.smooth(.08,.74,Math.clamp(sea+spur,0,1));
      double cliff=TerrainNoise.lerp(headland,bottom,cliffDrop);
      double wall=TerrainNoise.smooth(.05,.24,sea)*lowland;
      double beach=TerrainNoise.lerp(h,outwash,wall);
      beach=TerrainNoise.lerp(beach,bottom,TerrainNoise.smooth(.34,.56,sea));
      return TerrainNoise.lerp(beach,cliff,sheer);
   }

   /** Mid-channel sediment lens: in broad, low, late reaches only, keeping a wet limb either side. */
   static double mouthBar(long seed, double x, double z, double sea, double level, double[] rv) {
      if (rv[4] <= 0.73 || rv[1] < 24.0 || rv[0] > rv[1] * 0.57 || sea >= 0.46 || level > 70.0) return 0;
      double floodplain = TerrainNoise.smooth(24.0, 40.0, rv[1])
         * TerrainNoise.smooth(0.73, 0.87, rv[4]) * (1.0 - TerrainNoise.smooth(0.16, 0.46, sea))
         * (1.0 - TerrainNoise.smooth(65.0, 70.0, level));
      double phase = rv[4] * 34.0 + TerrainNoise.sample(seed + 6881L, x, z, 430.0) * 0.32;
      double lentil = TerrainNoise.smooth(-0.20, 0.82, Math.cos(phase));
      double side = 1.0 - TerrainNoise.smooth(rv[1] * 0.08, rv[1] * 0.57, rv[0]);
      return floodplain * lentil * side;
   }
}
