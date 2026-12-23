package dev.terraalpina.terrain;

import jdk.jfr.Category;
import jdk.jfr.Event;
import jdk.jfr.Label;
import jdk.jfr.Name;
import jdk.jfr.StackTrace;

public final class TerrainGenerator {
   private final long seed;
   private final WorldgenConfig config;
   private final HeightField.Area mountains;
   private final RegionalHydrology hydrology;
   private final RegionCache<RegionMap> cache;

   public TerrainGenerator(long var1, WorldgenConfig var3) {
      this.seed = var1;
      this.config = var3;
      if (var3.generation() == 1) {
         MountainRangeGenerator var4 = new MountainRangeGenerator(var1);
         HeightField var5 = var4::elevation;
         this.mountains = (var1x, var2, var3x, var4x) -> var5;
         this.hydrology = new HydrologyEngine(var1, var4)::carveLakes;
      } else if (var3.generation() == 2) {
         AlpineMassifs var6 = new AlpineMassifs(var1);
         this.mountains = var6::forArea;
         this.hydrology = new ValleyLakes(var1, this.mountains, var3.quality(), var3.cacheRegions());
      } else {
         GlacialValley var7 = GlacialValley.fromSeed(var1);
         GlacialRanges ranges = AlpinaRidgeFabric.ranges(var1, var7, var3.generation());
         this.mountains = new WorldHeightField(var1, ranges, var3.generation()>=17);
         this.hydrology = new GlacialLakes(var1, this.mountains, var7, var3);
      }

      this.cache = new RegionCache<>(var3.cacheRegions(), this::buildRegion);
   }

   // Read-only access to the already classified pocket in this physical coastal cell.
   SedimentaryCoast.Bay coastalPocketAt(int x,int z){return mountains instanceof WorldHeightField f && f.pockets!=null
      ? f.pockets.inspect(Math.floorDiv(x,SedimentaryCoast.CELL),Math.floorDiv(z,SedimentaryCoast.CELL)) : null;}

   double inletAt(int x,int z){return mountains instanceof WorldHeightField f && f.troughs!=null ? f.troughs.inlet(x,z) : 0;}

   public RegionMap regionAt(int var1, int var2) {
      return this.cache.get(Math.floorDiv(var1, 512), Math.floorDiv(var2, 512));
   }

   RegionMap buildRegion(int var1, int var2) {
      TerrainGenerator.RegionBuild var3 = new TerrainGenerator.RegionBuild();
      var3.begin();
      int var4 = this.config.quality().spacing;
      int var5 = this.config.quality().erosionPasses;
      int var6 = 512 / var4 + 1 + 6;
      int var7 = var1 * 512 - 3 * var4;
      int var8 = var2 * 512 - 3 * var4;
      float[] var9 = erodedGrid(this.mountains, var7, var8, var4, var6, var5);
      short[] var10 = new short[var9.length];
      this.hydrology.carveLakes(var7, var8, var4, var6, var9, var10);
      if (!BiomeClimate.isPureAlpineBox(this.seed, var7, var8, var7 + (var6 - 1) * var4, var8 + (var6 - 1) * var4)) {
         for (int gz = 0; gz < var6; gz++) {
            int wz = var8 + gz * var4;
            int row = gz * var6;
            for (int gx = 0; gx < var6; gx++) {
               int wx = var7 + gx * var4;
               int idx = row + gx;
               if (var10[idx] != 0) {
                  continue;
               }
               float h = var9[idx];
               int riverW = WorldHeightField.riverWaterLevelAt(this.seed, wx, wz);
               if (h < BiomeClimate.SEA_LEVEL && this.inletAt(wx,wz)>.56) {
                  var10[idx]=(short)BiomeClimate.SEA_LEVEL;
               } else if (riverW > 0 && h < (float)riverW) {
                  var10[idx] = (short)riverW;
               } else if (h < (float)BiomeClimate.SEA_LEVEL) {
                  if ((long)wx * wx + (long)wz * wz > (long)(BiomeClimate.SPAWN_CORE_RADIUS * BiomeClimate.SPAWN_CORE_RADIUS)) {
                     var10[idx] = (short)BiomeClimate.SEA_LEVEL;
                  }
               } else if (h < (float)BiomeClimate.SULFUR_POOL_WATER
                  && BiomeClimate.volcanicHighlandWeight(this.seed, wx, wz) > 0.45
                  && WorldHeightField.geothermalBasinMask(this.seed, wx, wz) > 0.16
                  && WorldHeightField.riverValleyMask(this.seed, wx, wz) <= 0.001) {
                  var10[idx] = (short)BiomeClimate.SULFUR_POOL_WATER;
               }
            }
         }
      }
      var3.regionX = var1;
      var3.regionZ = var2;
      var3.spacing = var4;
      var3.commit();
      int var11 = this.config.generation();
      return new RegionMap(var7, var8, var4, var6, var9, var10, this.seed, var11 >= 6, var11 >= 16, var11 >= 17);
   }

   static float[] erodedGrid(HeightField.Area var0, int var1, int var2, int var3, int var4, int var5) {
      boolean var6 = (var0 instanceof GlacialRanges var7 && var7.usesAlpineErosion())
         || (var0 instanceof WorldHeightField whf && whf.usesAlpineErosion());
      int var20 = var6 ? Math.max(11, Math.min(16, 128 / var3)) : var5;
      int var8 = var6 ? var20 + 4 : var20;
      int var9 = var4 + 2 * var8;
      int var10 = var1 - var8 * var3;
      int var11 = var2 - var8 * var3;
      float[] var12 = new float[var9 * var9];
      if (var0 instanceof GlacialRanges var13) {
         var13.sampleGrid(var10, var11, var3, var9, var12);
      } else if (var0 instanceof WorldHeightField whf2) {
         whf2.sampleGrid(var10, var11, var3, var9, var12);
      } else {
         HeightField var14 = var0.forArea(var10, var11, var10 + (var9 - 1) * var3, var11 + (var9 - 1) * var3);

         for (int var15 = 0; var15 < var9; var15++) {
            int var16 = var2 + (var15 - var8) * var3;
            int var17 = var15 * var9;

            for (int var18 = 0; var18 < var9; var18++) {
               int var19 = var1 + (var18 - var8) * var3;
               var12[var17 + var18] = (float)var14.elevation(var19, var16);
            }
         }
      }

      float[] var21 = var6 ? ErosionEngine.erodeAlpine(var12, var9, var3, var20, var8) : ErosionEngine.diffuse(var12, var9, var20);
      float[] var22 = new float[var4 * var4];

      for (int var23 = 0; var23 < var4; var23++) {
         System.arraycopy(var21, (var23 + var8) * var9 + var8, var22, var23 * var4, var4);
      }

      var0.finishGrid(var1, var2, var3, var4, var22);
      return var22;
   }

   @Name("terra_alpina.RegionBuild")
   @Label("Terra Alpina regional terrain")
   @Category({"Minecraft", "World Generation"})
   @StackTrace(false)
   static final class RegionBuild extends Event {
      int regionX;
      int regionZ;
      int spacing;
   }
}
