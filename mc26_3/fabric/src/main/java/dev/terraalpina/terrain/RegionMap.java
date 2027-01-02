package dev.terraalpina.terrain;

import java.util.concurrent.atomic.AtomicLong;

public final class RegionMap {
   private static final AtomicLong NEXT_ID = new AtomicLong(1L);
   private static final ThreadLocal<RegionMap.HeightCache> HEIGHT_CACHE = ThreadLocal.withInitial(RegionMap.HeightCache::new);
   private final long id = NEXT_ID.getAndIncrement();
   private boolean catchment;
   RegionMap withCatchment(){catchment=true;return this;}
   private final int originX;
   private final int originZ;
   private final int spacing;
   private final int spacingShift;
   private final int spacingMask;
   private final double invSpacing;
   private final int width;
   private final float[] height;
   private final short[] water;
   private final long detailSeed;
   private final boolean alpineDetail;
   private final boolean gradedShores;
   private final MarineDepth marineDepth;
   private final boolean[] marineSource;
   private final float[] maritime;
   private static final ThreadLocal<double[]> MARITIME_P=ThreadLocal.withInitial(()->new double[4]);
   private final int lowestLakeLevel;
   private final int highestLakeLevel;
   private RegionMap headwaterBase;
   private RegionMap alpineReliefBase;
   private RegionMap atlanticReliefBase;
   private AtlanticReliefProfile.Field atlanticField;
   private AtlanticReliefProfile.RouteGuard atlanticRouteGuard;
   private static final ThreadLocal<AtlanticDeltaCache> ATLANTIC_DELTAS=ThreadLocal.withInitial(AtlanticDeltaCache::new);
   private static final class AtlanticDeltaCache {
      static final int N=8192;
      final long[] rid=new long[N],key=new long[N];
      final double[] delta=new double[N];
   }
   public boolean atlanticRelief() { return atlanticReliefBase!=null; }
   public double atlanticReliefWeight(double x,double z){return atlanticField==null?0:atlanticField.at(x,z);}

   RegionMap withAtlanticReliefProfile() {
      RegionMap copy = new RegionMap(originX,originZ,spacing,width,height,water,detailSeed,
          alpineDetail,lowestLakeLevel != Integer.MAX_VALUE,gradedShores,marineDepth,marineSource,maritime);
      copy.catchment=catchment;copy.atlanticHighlands=atlanticHighlands;
      copy.headwaterBase=headwaterBase;
      copy.headwaterOverlay=headwaterOverlay;
      copy.alpineReliefBase=alpineReliefBase;
      copy.atlanticReliefBase=this;
      copy.atlanticField=new AtlanticReliefProfile.Field(detailSeed,originX,originZ,
           originX+(width-1)*spacing,originZ+(width-1)*spacing,catchment);
      if(headwaterOverlay!=null)copy.atlanticRouteGuard=new AtlanticReliefProfile.RouteGuard(headwaterOverlay);
      return copy;
   }

   /** The old height/water source owns every existing stage and its entire
    * dry bilinear support. Extra dry shaping only on the finished Gen23 base. */
   private double atlanticDelta(double x,double z,double base) {
      if(base<=116)return 0;
      int ix=(int)x,iz=(int)z;
      if(x==ix && z==iz) {
          var cache=ATLANTIC_DELTAS.get();
          int hash=ix*0x9e3779b9^Integer.rotateLeft(iz*0x85ebca6b,13);
          int k=(hash^(hash>>>16))&(AtlanticDeltaCache.N-1);
          long key=((long)ix<<32)|(iz&0xffffffffL);
          if(cache.rid[k]==id && cache.key[k]==key)return cache.delta[k];
          double delta=atlanticDeltaUncached(x,z,base);
          cache.rid[k]=id;cache.key[k]=key;cache.delta[k]=delta;
          return delta;
      }
      return atlanticDeltaUncached(x,z,base);
   }

   private double atlanticDeltaUncached(double x,double z,double base) {
      if(base<=116)return 0;
      double weight=atlanticReliefWeight(x,z);
      if(weight<=.00001)return 0;
      int ix=(int)Math.floor(x),iz=(int)Math.floor(z);
      if(atlanticReliefBase.waterAt(ix,iz)>0)return 0;
      double guard=dryShelfWeight(x,z);
      if(guard<=0)return 0;
      if(atlanticRouteGuard!=null)guard*=atlanticRouteGuard.at(ix,iz);
      if(guard<=0)return 0;
      double delta=AtlanticReliefProfile.correction(detailSeed,x,z,base,weight)*guard;
      // Negative highland compression must not make a dry column spill into
      // any inherited water stage immediately beside it.
      if(delta<0) {
          int w=Math.max(Math.max(atlanticReliefBase.waterAt(ix-1,iz),atlanticReliefBase.waterAt(ix+1,iz)),
                         Math.max(atlanticReliefBase.waterAt(ix,iz-1),atlanticReliefBase.waterAt(ix,iz+1)));
          if(w>0) return 0;
      }
      return delta;
   }
   private RegionMap lakeFlankBase;
   private LakeFlankProfile.Field lakeFlankField;
   RegionMap withLakeFlanks(LakeFlankProfile.Field field) {
      RegionMap c=new RegionMap(originX,originZ,spacing,width,height,water,detailSeed,
          alpineDetail,lowestLakeLevel != Integer.MAX_VALUE,gradedShores,marineDepth,marineSource,maritime);
      c.catchment=catchment;c.atlanticHighlands=atlanticHighlands;c.headwaterBase=headwaterBase;c.headwaterOverlay=headwaterOverlay;
      c.alpineReliefBase=alpineReliefBase;c.atlanticReliefBase=atlanticReliefBase;
      c.atlanticField=atlanticField;c.atlanticRouteGuard=atlanticRouteGuard;
      c.lakeFlankBase=this;c.lakeFlankField=field;return c;
   }
   double lakeRasterHeight(int x,int z) { return baseHeightAt(x,z); }
   private double lakeFlankDelta(double x,double z,double h) {
      if(h<=BiomeClimate.SEA_LEVEL+2)return 0;
      double delta=lakeFlankField.correction(x,z,h);if(delta>=0)return 0;
      int ix=(int)Math.floor(x),iz=(int)Math.floor(z);
      if(lakeFlankBase.waterAt(ix,iz)>0)return 0;
      double guard=dryShelfWeight(x,z);
      if(atlanticRouteGuard!=null)guard*=atlanticRouteGuard.at(ix,iz);
      return delta*guard;
   }
   private boolean atlanticHighlands;
   public boolean atlanticHighlands() { return atlanticHighlands; }
   RegionMap withAtlanticHighlands() { atlanticHighlands=true;return this; }
   private MountainHeadwaters.Overlay headwaterOverlay;

   /** The finished inherited geography remains immutable and owns its exact
    * detail, water support and waterfall graph. This view only changes the
    * physical vertical scale presented to world generation. */
   RegionMap withAlpineReliefProfile() {
      RegionMap copy = new RegionMap(originX,originZ,spacing,width,height,water,detailSeed,
          alpineDetail,lowestLakeLevel != Integer.MAX_VALUE,gradedShores,marineDepth,marineSource,maritime);
      copy.catchment=catchment;copy.atlanticHighlands=atlanticHighlands;
      copy.headwaterBase=headwaterBase;
      copy.headwaterOverlay=headwaterOverlay;
      copy.alpineReliefBase=this;
      return copy;
   }

   RegionMap withHeadwaters(MountainHeadwaters.Overlay overlay) {
      RegionMap copy = new RegionMap(originX,originZ,spacing,width,height,water,detailSeed,
          alpineDetail,lowestLakeLevel != Integer.MAX_VALUE,gradedShores,marineDepth,marineSource,maritime);
      copy.catchment=catchment;copy.atlanticHighlands=atlanticHighlands;
      copy.headwaterBase=this;
      copy.headwaterOverlay=overlay;
      return copy;
   }

   RegionMap(int var1, int var2, int var3, int var4, float[] var5, short[] var6) {
      this(var1, var2, var3, var4, var5, var6, 0L, false);
   }

   RegionMap(int var1, int var2, int var3, int var4, float[] var5, short[] var6, long var7, boolean var9) {
      this(var1, var2, var3, var4, var5, var6, var7, var9, false);
   }

   RegionMap(int var1, int var2, int var3, int var4, float[] var5, short[] var6, long var7, boolean var9, boolean var10) {
      this(var1, var2, var3, var4, var5, var6, var7, var9, var10, false);
   }

   RegionMap(int var1, int var2, int var3, int var4, float[] var5, short[] var6, long var7, boolean var9, boolean var10, boolean var11) {
      this(var1,var2,var3,var4,var5,var6,var7,var9,var10,var11,null,null);
   }

   RegionMap(int var1,int var2,int var3,int var4,float[] var5,short[] var6,long var7,
             boolean var9,boolean var10,boolean var11,MarineDepth marineDepth,boolean[] marineSource) {
      this(var1,var2,var3,var4,var5,var6,var7,var9,var10,var11,marineDepth,marineSource,null);
   }

   RegionMap(int var1,int var2,int var3,int var4,float[] var5,short[] var6,long var7,
             boolean var9,boolean var10,boolean var11,MarineDepth marineDepth,boolean[] marineSource,float[] maritime) {
      this.maritime=maritime;
      this.originX = var1;
      this.originZ = var2;
      this.spacing = var3;
      this.spacingShift = Integer.bitCount(var3) == 1 ? Integer.numberOfTrailingZeros(var3) : -1;
      this.spacingMask = var3 - 1;
      this.invSpacing = this.spacingShift >= 0 ? 1.0 / var3 : 0.0;
      this.width = var4;
      this.height = var5;
      this.water = var6;
      this.detailSeed = var7;
      this.alpineDetail = var9;
      this.gradedShores = var11;
      this.marineDepth = marineDepth;
      this.marineSource = marineSource;
      int var12 = Integer.MAX_VALUE;
      int var13 = 0;
      if (var10) {
         for (short var17 : var6) {
            if (var17 > 0) {
               var12 = Math.min(var12, var17);
               var13 = Math.max(var13, var17);
            }
         }
      }

      this.lowestLakeLevel = var12;
      this.highestLakeLevel = var13;
   }

   private double baseHeightAt(double var1, double var3) {
      if(lakeFlankBase!=null) {double h=lakeFlankBase.baseHeightAt(var1,var3);return h+lakeFlankDelta(var1,var3,h);}
      if(atlanticReliefBase!=null) {
         double h=atlanticReliefBase.baseHeightAt(var1,var3);
         return h+atlanticDelta(var1,var3,h);
      }
      if(alpineReliefBase!=null)return AlpineReliefProfile.elevation(alpineReliefBase.baseHeightAt(var1,var3));
      double var5 = this.spacingShift >= 0 ? (var1 - this.originX) * this.invSpacing : (var1 - this.originX) / this.spacing;
      double var7 = this.spacingShift >= 0 ? (var3 - this.originZ) * this.invSpacing : (var3 - this.originZ) / this.spacing;
      int var9 = this.width - 2;
      int var10 = Math.clamp((long)Math.floor(var5), 0, var9);
      int var11 = Math.clamp((long)Math.floor(var7), 0, var9);
      double var12 = Math.clamp(var5 - var10, 0.0, 1.0);
      double var14 = Math.clamp(var7 - var11, 0.0, 1.0);
      int var16 = var11 * this.width + var10;
      double var17 = TerrainNoise.lerp(this.height[var16], this.height[var16 + 1], var12);
      double var19 = TerrainNoise.lerp(this.height[var16 + this.width], this.height[var16 + this.width + 1], var12);
      return TerrainNoise.lerp(var17, var19, var14);
   }

   /** Broad landform signals for ecology. Sample only the region halo, not an adjacent unloaded tile.
    * out = gradient magnitude, signed crown (hollow < 0), aspect toward prevailing exposure. */
   public void ecologicalShape(int x, int z, double[] out) {
      int r = Math.min(24, 2 * this.spacing);
      double west = baseHeightAt(x-r,z), east = baseHeightAt(x+r,z);
      double north = baseHeightAt(x,z-r), south = baseHeightAt(x,z+r);
      double dx = (east-west)/(2*r), dz = (south-north)/(2*r);
      double grade = Math.hypot(dx,dz);
      out[0] = grade;
      out[1] = baseHeightAt(x,z) - 0.25 * (west+east+north+south);
      out[2] = -(0.65*dx+0.76*dz) / Math.max(0.35,grade);
   }

   /** Bilinear world-grid interpolation of the exact dry geography pass.
    * Never transfers the climate of a wet support. */
   public double maritimeMountainAt(double x,double z) {
      if(maritime==null)return 0;
      double px=(x-originX)/spacing,pz=(z-originZ)/spacing;
      int ix=Math.clamp((long)Math.floor(px),0,width-2),iz=Math.clamp((long)Math.floor(pz),0,width-2);
      double fx=Math.clamp(px-ix,0,1),fz=Math.clamp(pz-iz,0,1);
      int k=iz*width+ix;
      return TerrainNoise.lerp(TerrainNoise.lerp(maritime[k],maritime[k+1],fx),
          TerrainNoise.lerp(maritime[k+width],maritime[k+width+1],fx),fz);
   }

   private double inlandProvince(int x,int z,int province,double legacy) {
      if(maritime==null && !atlanticHighlands)return legacy;
      double f=maritimeMountainAt(x,z);
      boolean shift=atlanticHighlands && province!=2 && waterAt(x,z)==0;
      if(f<=0 && !shift)return legacy;
      double[] p=MARITIME_P.get();
      SpawnProvince.weights(detailSeed,x,z,p,catchment);
      if(f>0)MaritimeMountains.ecology(detailSeed,x,z,f,p,catchment);
      if(shift) AtlanticHighlands.ecology(detailSeed,x,z,p);
      return p[province];
   }

   /** Legacy decorated-waterfall eligibility retained even in a converted habitat. */
   public double scottishWeightBeforeAtlanticAt(int x,int z) {
      double f=maritimeMountainAt(x,z);
      if(f<=0)return SpawnProvince.weight(detailSeed,x,z,1,catchment);
      double[] p=MARITIME_P.get();
      SpawnProvince.weights(detailSeed,x,z,p,catchment);
      MaritimeMountains.ecology(detailSeed,x,z,f,p,catchment);
      return p[1];
   }

   public double scottishWeightAt(int var1, int var2) {
      return inlandProvince(var1,var2,1,BiomeClimate.scottishWeight(this.detailSeed, var1, var2));
   }

   public double coastalSeaWeightAt(int var1, int var2) {
      return BiomeClimate.coastalSeaWeight(this.detailSeed, var1, var2);
   }

   public double borealPlainWeightAt(int var1, int var2) {
      return inlandProvince(var1,var2,2,BiomeClimate.borealPlainWeight(this.detailSeed, var1, var2));
   }

   public double volcanicWeightAt(int var1, int var2) {
      return inlandProvince(var1,var2,3,BiomeClimate.volcanicHighlandWeight(this.detailSeed, var1, var2));
   }

   // True only when the four ORIGINAL lattice corners were filled by the sea,
   // not inherited lake/river hydrology, and the full bilinear cell was deep.
   // Post-hydrology overlay must never feed its own connectivity check.
   boolean deepMarineCell(double x,double z) {
      return marineCell(x,z,BiomeClimate.SEA_LEVEL-9);
   }

   boolean marinePassageCell(double x,double z) {
      return marineCell(x,z,BiomeClimate.SEA_LEVEL-1.0f);
   }

   private boolean marineCell(double x,double z,float ceiling) {
      if(marineSource==null)return false;
      int ix=(int)Math.floor((x-originX)/spacing),iz=(int)Math.floor((z-originZ)/spacing);
      if(ix<0||iz<0||ix>=width-1||iz>=width-1)return false;
      int at=iz*width+ix;
      return marineNode(at,ceiling)&&marineNode(at+1,ceiling)&&marineNode(at+width,ceiling)&&marineNode(at+width+1,ceiling);
   }

   private boolean marineNode(int at,float ceiling) {
      return marineSource[at] && height[at]<=ceiling && water[at]==BiomeClimate.SEA_LEVEL;
   }

   /** A gen18 submerged shelf connected to a verified open-water sounding. */
   public boolean marineHabitatAt(int x,int z) {
      return deepMarineCell(x,z) && marineDepth!=null && marineDepth.habitat(x,z);
   }

   public double heightAt(double var1, double var3) {
      if(lakeFlankBase!=null) {double h=lakeFlankBase.heightAt(var1,var3);return h+lakeFlankDelta(var1,var3,h);}
      if(atlanticReliefBase!=null) {
         double inherited=atlanticReliefBase.heightAt(var1,var3);
         if(inherited<=115)return inherited;
         return inherited+atlanticDelta(var1,var3,atlanticReliefBase.baseHeightAt(var1,var3));
      }
      if(alpineReliefBase!=null) {
         double inherited=alpineReliefBase.heightAt(var1,var3);
         int level=alpineReliefBase.waterAt((int)Math.floor(var1),(int)Math.floor(var3));
         return AlpineReliefProfile.ground(inherited,level);
      }
      if(headwaterOverlay!=null) {
         var column=headwaterOverlay.get((int)Math.floor(var1),(int)Math.floor(var3));
         return column==null ? headwaterBase.heightAt(var1,var3) : column.height();
      }
      double var5 = this.baseHeightAt(var1, var3);
      if(this.marineDepth!=null && var5<=BiomeClimate.SEA_LEVEL-9 && this.deepMarineCell(var1,var3)) {
         return this.marineDepth.floor(var1,var3,var5);
      }
      if (this.alpineDetail && !(var5 <= 84.0)) {
         return this.heightAtDetailed(var1, var3, var5);
      } else if (!(var5 < this.lowestLakeLevel - 1) && !(var5 >= this.highestLakeLevel)) {
         int var7 = (int)var1;
         int var8 = (int)var3;
         return var7 != var1 || var8 != var3 || var7 == 0 && Double.doubleToRawLongBits(var1) != 0L || var8 == 0 && Double.doubleToRawLongBits(var3) != 0L
            ? var5
            : this.closeShallowLakeBank(var7, var8, var5);
      } else {
         return var5;
      }
   }

   private double heightAtDetailed(double var1, double var3, double var5) {
      int var7 = (int)var1;
      int var8 = (int)var3;
      if (var7 == var1 && var8 == var3 && (var7 != 0 || Double.doubleToRawLongBits(var1) == 0L) && (var8 != 0 || Double.doubleToRawLongBits(var3) == 0L)) {
         int var9 = var7 & 31 | (var8 & 7) << 5;
         long var10 = (long)var7 << 32 | var8 & 4294967295L;
         RegionMap.HeightCache var12 = HEIGHT_CACHE.get();
         if (var12.rid[var9] == this.id && var12.key[var9] == var10) {
            return var12.val[var9];
         } else {
            double var13 = this.detailedHeightAt(var1, var3, var5);
            if (!(var13 < this.lowestLakeLevel - 1) && !(var13 >= this.highestLakeLevel)) {
               var13 = this.closeShallowLakeBank(var7, var8, var13);
            }

            var12.rid[var9] = this.id;
            var12.key[var9] = var10;
            var12.val[var9] = var13;
            return var13;
         }
      } else {
         return this.detailedHeightAt(var1, var3, var5);
      }
   }

   private double closeShallowLakeBank(int var1, int var2, double var3) {
      int var5 = this.spacingShift >= 0 ? var1 - this.originX & this.spacingMask : Math.floorMod(var1 - this.originX, this.spacing);
      int var6 = this.spacingShift >= 0 ? var2 - this.originZ & this.spacingMask : Math.floorMod(var2 - this.originZ, this.spacing);
      boolean var7 = var5 == 0;
      boolean var8 = var5 == this.spacing - 1;
      boolean var9 = var6 == 0;
      boolean var10 = var6 == this.spacing - 1;
      if ((var7 || var8 || var9 || var10) && this.waterAt(var1, var2) == 0) {
         int var11 = (int)Math.floor(var3) + 1;
         boolean var12 = var7 && this.floodedAtLevel(var1 - 1, var2, var11)
            || var8 && this.floodedAtLevel(var1 + 1, var2, var11)
            || var9 && this.floodedAtLevel(var1, var2 - 1, var11)
            || var10 && this.floodedAtLevel(var1, var2 + 1, var11);
         return var12 ? var11 : var3;
      } else {
         return var3;
      }
   }

   private boolean floodedAtLevel(int var1, int var2, int var3) {
      return this.waterAt(var1, var2) == var3 && this.detailedHeightAt(var1, var2) < var3;
   }

   private double detailedHeightAt(double var1, double var3) {
      return this.detailedHeightAt(var1, var3, this.baseHeightAt(var1, var3));
   }

   private double detailedHeightAt(double var1, double var3, double var5) {
      if (this.alpineDetail && !(var5 <= 84.0)) {
         double sw = SpawnProvince.weight(this.detailSeed,var1,var3,1,catchment);
         double bw = SpawnProvince.weight(this.detailSeed,var1,var3,2,catchment);
         double vw = SpawnProvince.weight(this.detailSeed,var1,var3,3,catchment);
         double cragProvince = Math.min(1.0, sw + 0.55 * vw);
         if (cragProvince <= 0.001 && var5 <= 102.0) {
            return var5;
         }
         double var7 = (this.baseHeightAt(var1 + 3.0, var3) - this.baseHeightAt(var1 - 3.0, var3)) / 6.0;
         double var9 = (this.baseHeightAt(var1, var3 + 3.0) - this.baseHeightAt(var1, var3 - 3.0)) / 6.0;
         double var11 = Math.sqrt(var7 * var7 + var9 * var9);
         double elevMin = TerrainNoise.lerp(102.0, 84.0, cragProvince);
         double elevMax = TerrainNoise.lerp(185.0, 124.0, cragProvince);
         double var13 = TerrainNoise.smooth(elevMin, elevMax, var5);
         double slopeMin = TerrainNoise.lerp(0.32, 0.16, cragProvince);
         double slopeMax = TerrainNoise.lerp(0.90, 0.56, cragProvince);
         double var15 = TerrainNoise.smooth(slopeMin, slopeMax, var11);
         double var17 = var13 * var15;
         if (var17 <= 0.0) {
            return var5;
         } else {
            double var19 = 1.0 / Math.max(0.25, var11);
            double var21 = var7 * var19;
            double var23 = var9 * var19;
            double var25 = var1 + 6.5 * TerrainNoise.sample(this.detailSeed + 901L, var1, var3, 36.0);
            double var27 = var3 + 6.5 * TerrainNoise.sample(this.detailSeed + 902L, var1, var3, 36.0);
            double var29 = 15.0;
            double var31 = 1.0 - Math.abs(TerrainNoise.sample(this.detailSeed + 903L, var25, var27, 21.0));
            double var33 = 1.0 - Math.abs(TerrainNoise.sample(this.detailSeed + 903L, var25 + var21 * var29, var27 + var23 * var29, 21.0));
            double var35 = 1.0 - Math.abs(TerrainNoise.sample(this.detailSeed + 903L, var25 - var21 * var29, var27 - var23 * var29, 21.0));
            double var37 = 0.25 * var35 + 0.5 * var31 + 0.25 * var33;
            double var39 = (var37 * var37 - 0.36) * TerrainNoise.lerp(4.2, 2.5, cragProvince);
            double var41 = Math.clamp(0.35 + 1.05 * var37, 0.25, 1.0);
            double var43 = 7.5;
            double var45 = 1.0 - Math.abs(TerrainNoise.sample(this.detailSeed + 905L, var25, var27, 11.0));
            double var47 = 1.0 - Math.abs(TerrainNoise.sample(this.detailSeed + 905L, var25 + var21 * var43, var27 + var23 * var43, 11.0));
            double var49 = 1.0 - Math.abs(TerrainNoise.sample(this.detailSeed + 905L, var25 - var21 * var43, var27 - var23 * var43, 11.0));
            double var51 = 0.25 * var49 + 0.5 * var45 + 0.25 * var47;
            double var53 = (var51 * var51 - 0.36) * 3.0 * var41 * TerrainNoise.lerp(1.0, 1.08, cragProvince);
            double var55 = TerrainNoise.sample(this.detailSeed + 907L, var1, var3, 5.4) * TerrainNoise.lerp(1.10, 1.65, cragProvince) * var41;
            double cragMicro = 0.0;
            if (cragProvince > 0.001) {
               double cragF = 1.0 - Math.abs(TerrainNoise.sample(this.detailSeed + 909L, var25, var27, 4.0));
               cragMicro = (cragF * cragF - 0.35) * 1.85 * cragProvince * var41;
            }
            double strataElevMin = TerrainNoise.lerp(155.0, 108.0, cragProvince);
            double strataElevMax = TerrainNoise.lerp(295.0, 195.0, cragProvince);
            double strataSlopeMin = TerrainNoise.lerp(0.72, 0.45, cragProvince);
            double strataSlopeMax = TerrainNoise.lerp(1.38, 1.12, cragProvince);
            double var57 = TerrainNoise.smooth(strataElevMin, strataElevMax, var5) * TerrainNoise.smooth(strataSlopeMin, strataSlopeMax, var11);
            double var59 = 0.0;
            if (var57 > 0.0) {
               double var61 = 16.0 * TerrainNoise.sample(this.detailSeed + 908L, var1, var3, 125.0);
               double strataStep = TerrainNoise.lerp(14.0, 10.5, cragProvince);
               double var63 = (var5 + var61) / strataStep;
               double var65 = var63 - Math.floor(var63);
               var59 = (TerrainNoise.smooth(0.22, 0.76, var65) - var65) * TerrainNoise.lerp(3.6, 3.4, cragProvince) * var57;
            }

            double var67 = (var39 + var53 + var55 + cragMicro) * var17 + var59;
            if (sw > 0.0 || bw > 0.0 || vw > 0.0) {
               var67 *= TerrainNoise.lerp(1.0, 1.06, sw)
                  * TerrainNoise.lerp(1.0, 0.18, bw)
                  * TerrainNoise.lerp(1.0, 1.08, vw);
               if (vw > 0.35) {
                  double b = WorldHeightField.geothermalBasinMask(this.detailSeed, var1, var3);
                  var67 *= 1.0 - TerrainNoise.smooth(0.15, 0.45, b);
               }
            }
            if (var5 < 118.0) {
               var67 *= 1.0 - TerrainNoise.smooth(0.15, 0.55, WorldHeightField.riverValleyMask(this.detailSeed, var1, var3));
            }
            double var68 = var5 + var67;
            // Only already dry inland terrain can reveal a shelf. Keep the land near
            // the water lattice fixed, including high source lakes and river banks.
            if (gradedShores && var5>107 && var5<337 && var11>.28 && var11<2.10
                  && bw+vw<.91) {
                double ledge=BedrockBenches.sculpt(detailSeed,var1,var3,var68,var5,var11,sw,bw,vw);
                if(ledge!=var68)var68=Math.fma(dryShelfWeight(var1,var3),ledge-var68,var68);
            }
            return var68 <= 685.0 ? var68 : 685.0 + (var68 - 685.0) / (1.0 + (var68 - 685.0) / 14.0);
         }
      } else {
         return var5;
      }
   }

   private double dryShelfWeight(double x,double z) {
      // Continuous attenuation rather than a hard switch at a sampled water-cell
      // edge. Two-node margin fits inside the existing three-node region halo.
      double px=(x-originX)/spacing,pz=(z-originZ)/spacing;
      int gx=Math.clamp((long)Math.floor(px),0,width-1),gz=Math.clamp((long)Math.floor(pz),0,width-1);
      double min=4.0;
      for(int j=Math.max(0,gz-2);j<=Math.min(width-1,gz+2);j++)
         for(int i=Math.max(0,gx-2);i<=Math.min(width-1,gx+2);i++)if(water[j*width+i]!=0) {
            double a=px-i,b=pz-j;min=Math.min(min,a*a+b*b);
         }
      return TerrainNoise.smooth(.90,4.0,min);
   }

   public double detailAt(int var1, int var2) {
      if(lakeFlankBase!=null)return lakeFlankBase.detailAt(var1,var2);
      if(atlanticReliefBase!=null)return atlanticReliefBase.detailAt(var1,var2);
      if(alpineReliefBase!=null) {
         double base=alpineReliefBase.baseHeightAt(var1,var2);
         double detail=alpineReliefBase.detailAt(var1,var2);
         return AlpineReliefProfile.elevation(base+detail)-AlpineReliefProfile.elevation(base);
      }
      double var3 = this.baseHeightAt(var1, var2);
      if (this.alpineDetail && !(var3 <= 84.0)) {
         return this.heightAtDetailed(var1, var2, var3) - var3;
      } else {
         return !(var3 < this.lowestLakeLevel - 1) && !(var3 >= this.highestLakeLevel) ? this.closeShallowLakeBank(var1, var2, var3) - var3 : 0.0;
      }
   }

   public double curvatureAt(int var1, int var2) {
      double var3 = this.baseHeightAt(var1, var2);
      double var5 = 0.25
         * (this.baseHeightAt(var1 + 4, var2) + this.baseHeightAt(var1 - 4, var2) + this.baseHeightAt(var1, var2 + 4) + this.baseHeightAt(var1, var2 - 4));
      double var7 = 0.25
         * (this.baseHeightAt(var1 + 10, var2) + this.baseHeightAt(var1 - 10, var2) + this.baseHeightAt(var1, var2 + 10) + this.baseHeightAt(var1, var2 - 10));
      double var9 = this.heightAt(var1, var2);
      double var11 = 0.25 * (this.heightAt(var1 + 2, var2) + this.heightAt(var1 - 2, var2) + this.heightAt(var1, var2 + 2) + this.heightAt(var1, var2 - 2));
      return (var3 - var5) * 0.45 + (var3 - var7) * 0.16 + (var9 - var11) * 0.55;
   }

   public double aspectAt(int var1, int var2) {
      double var3 = (this.baseHeightAt(var1 + 3, var2) - this.baseHeightAt(var1 - 3, var2)) / 6.0;
      double var5 = (this.baseHeightAt(var1, var2 + 3) - this.baseHeightAt(var1, var2 - 3)) / 6.0;
      double var7 = Math.sqrt(var3 * var3 + var5 * var5);
      return var7 < 0.04 ? 0.0 : -(var3 * 0.65 + var5 * 0.76) / Math.max(0.35, var7);
   }

   public int waterAt(int var1, int var2) {
      if(lakeFlankBase!=null)return lakeFlankBase.waterAt(var1,var2);
      if(alpineReliefBase!=null)return AlpineReliefProfile.stage(alpineReliefBase.waterAt(var1,var2));
      if(headwaterOverlay!=null) {
         var column=headwaterOverlay.get(var1,var2);
         return column==null || column.water()==0 ? headwaterBase.waterAt(var1,var2) : column.water();
      }
      int var3 = this.width - 2;
      int var4 = this.spacingShift >= 0
         ? Math.clamp((long)(var1 - this.originX >> this.spacingShift), 0, var3)
         : Math.clamp((long)Math.floorDiv(var1 - this.originX, this.spacing), 0, var3);
      int var5 = this.spacingShift >= 0
         ? Math.clamp((long)(var2 - this.originZ >> this.spacingShift), 0, var3)
         : Math.clamp((long)Math.floorDiv(var2 - this.originZ, this.spacing), 0, var3);
      int var6 = var5 * this.width + var4;
      return Math.max(Math.max(this.water[var6], this.water[var6 + 1]), Math.max(this.water[var6 + this.width], this.water[var6 + this.width + 1]));
   }

   /** True only for actual new channel columns, not old water or dry banks. */
   public boolean headwaterChannelAt(int x,int z) {
      if(headwaterOverlay==null)return false;
      var c=headwaterOverlay.get(x,z);
      return c!=null&&c.water()>0;
   }

   /** Protect the new carved banks and any nearby water from unrelated cliff springs. */
   public boolean headwaterVicinityAt(int x,int z,int radius) {
      if(headwaterOverlay==null)return false;
      for(int dz=-radius;dz<=radius;dz++)for(int dx=-radius;dx<=radius;dx++)
         if(headwaterOverlay.get(x+dx,z+dz)!=null)return true;
      return false;
   }

   /** Schedule normal Minecraft fluid flow only across downward cascade lips. */
   private boolean riverLips;
   void enableRiverLips(){riverLips=true;}
   public boolean headwaterLipAt(int x,int z) {
      if(riverLips) {
         int w=waterAt(x,z);
         if(w<=64 || w<=heightAt(x,z) || WorldHeightField.riverWaterLevelAt(detailSeed,x,z)==0)return false;
         for(int d=0;d<4;d++){
            int a=x+(d==0?1:d==1?-1:0),b=z+(d==2?1:d==3?-1:0);
            int v=waterAt(a,b);
            if(v>=64 && w-v>=2 && v>heightAt(a,b))return true;
         }
         return false;
      }
      // An old >=2-block downhill lip remains >=1 block after the monotone
      // transfer, so keep its original fluid tick at the new integer stage.
      if(alpineReliefBase!=null)return alpineReliefBase.headwaterLipAt(x,z);
      if(!headwaterChannelAt(x,z))return false;
      int stage=waterAt(x,z);
      for(int d=0;d<4;d++){
         int nx=x+(d==0?1:d==1?-1:0),nz=z+(d==2?1:d==3?-1:0);
         int next=waterAt(nx,nz);
         if(next>Math.floor(heightAt(nx,nz))&&stage-next>=2)return true;
      }
      return false;
   }

   public int shoreLevelAt(int var1, int var2) {
      if (this.gradedShores && this.highestLakeLevel == 0 && headwaterOverlay==null) {
         return 0;
      } else {
         int var3 = this.floodedLevelAt(var1 + 5, var2);
         int var4 = this.floodedLevelAt(var1 - 5, var2);
         int var5 = this.floodedLevelAt(var1, var2 - 5);
         int var6 = this.floodedLevelAt(var1, var2 + 5);
         return Math.max(Math.max(var3, var4), Math.max(var5, var6));
      }
   }

   private int floodedLevelAt(int var1, int var2) {
      int var3 = this.waterAt(var1, var2);
      return var3 > 0 && this.heightAt(var1, var2) < var3 ? var3 : 0;
   }

   public boolean gradedShores() {
      return this.gradedShores;
   }

   public double slopeAt(int var1, int var2) {
      double var3 = (this.heightAt(var1 + 2, var2) - this.heightAt(var1 - 2, var2)) / 4.0;
      double var5 = (this.heightAt(var1, var2 + 2) - this.heightAt(var1, var2 - 2)) / 4.0;
      return Math.sqrt(var3 * var3 + var5 * var5);
   }

   private static final class HeightCache {
      final long[] rid = new long[256];
      final long[] key = new long[256];
      final double[] val = new double[256];
   }
}
