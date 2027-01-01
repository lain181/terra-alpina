package dev.terraalpina.minecraft;

import dev.terraalpina.terrain.*;
import java.util.Locale;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Predict tree attempts on real generated geometry; does not run decoration or claim placed trees. */
public final class MountainShelfAudit {
   public static void main(String[] args) {
      SharedConstants.tryDetectVersion();
      Bootstrap.bootStrap();
      long seed = Long.parseLong(args[0]);
      int gen = Integer.parseInt(args[1]);
      var terrain = new TerrainGenerator(seed, new WorldgenConfig(WorldgenConfig.Quality.STANDARD,56,gen));
      var climate = new ClimateEngine(seed, Math.min(6,gen));
      for (int i=2;i<args.length;i+=3) {
         scan(seed,terrain,climate,Integer.parseInt(args[i]),Integer.parseInt(args[i+1]),Integer.parseInt(args[i+2]));
      }
   }

   static void scan(long seed,TerrainGenerator t,ClimateEngine c,int mx,int mz,int radius) {
      int dry=0, seat=0, footprint=0, seatedSoil=0, climaticallyEligible=0, candidate=0, oldAccepted=0, oldRooted=0;
      int narrowRejects=0, snowOrUpperRejects=0;
      for(int cz=Math.floorDiv(mz-radius,8);cz<=Math.floorDiv(mz+radius,8);cz++) {
         for(int cx=Math.floorDiv(mx-radius,8);cx<=Math.floorDiv(mx+radius,8);cx++) {
            long h=TerrainNoise.hash(seed+7201L,cx,cz);
            int x=cx*8+1+(int)Long.remainderUnsigned(h,6L);
            int z=cz*8+1+(int)Long.remainderUnsigned(h>>>16,6L);
            RegionMap r=t.regionAt(x,z);
            int y=SurfaceGenerator.rockTop(r,x,z), water=r.waterAt(x,z);
            double sw=r.scottishWeightAt(x,z),vw=r.volcanicWeightAt(x,z), sea=r.coastalSeaWeightAt(x,z), s=r.slopeAt(x,z);
            if(y<105 || water>=y || sw<.60 || vw>.25 || sea>.12) continue;
            dry++;
            double snow=ScottishSurface.effectiveSnowLine(c,x,z,sw);
            double localSnow=snow-Math.clamp(-r.curvatureAt(x,z)*28.0-r.detailAt(x,z)*6.0,-44.0,82.0)
               +r.aspectAt(x,z)*22.0+7.0*TerrainNoise.sample(seed+617L,x,z,37.0);
            double soil=MountainShelf.seating(r,x,z,y,s);
            if (soil>=.18) {
               seat++;
               if(MountainShelf.broadFootprint(r,x,z,y)) footprint++;
               else narrowRejects++;
               if(y>=localSnow-40) snowOrUpperRejects++;
            }
            double g=0.65*TerrainNoise.sample(seed+7211L,x,z,210.0)+0.35*TerrainNoise.sample(seed+7212L,x,z,72.0);
            double fade=TerrainNoise.smooth(.60,.78,sw), trans=TerrainNoise.smooth(.08,.30,sw)*(1-TerrainNoise.smooth(.50,.68,sw));
            int treeY=y+1,shore=r.shoreLevelAt(x,z);
            double transition=trans*(1-TerrainNoise.smooth(snow-58,snow-18,treeY))*(1-.55*TerrainNoise.smooth(.36,.67,s))*(.20+.48*TerrainNoise.smooth(-.22,.36,g));
            double deeph=(treeY<=118 && s<=.35)?1-TerrainNoise.smooth(86.0,118.0,treeY):0;
            double shoreBonus=shore>BiomeClimate.SEA_LEVEL && treeY<=shore+8 ? .035 : 0;
            double deep=fade*deeph*(.002+.045*TerrainNoise.smooth(.45,.78,g)+shoreBonus)
                 +.38*fade*BiomeClimate.glenWoodland(seed,x,z,treeY,s,snow);
            boolean existing=s<=.74 && transition+deep>.0005 && TerrainNoise.unit(TerrainNoise.hash(h,1L,0L))<transition+deep;
            if(existing) oldAccepted++;
            double newChance=MountainShelf.treeChance(r,c,seed,x,z,y,s,localSnow);
            if(!existing && newChance>0.0) climaticallyEligible++;
            if(!existing && newChance<=0.0 && soil<.18) continue;
            BlockState skin=ScottishSurface.skin(r,c,seed,x,z,y,water,sw,vw);
            int d=SurfaceGenerator.bedrockDepth(seed,x,z), strata=c.layered()?SurfaceGenerator.strataAt(r,c,seed,x,z,y,skin):SurfaceGenerator.NO_STRATA;
            BlockState top=ScottishSurface.ground(skin,0,y,y,seed,x,z,d,-64,strata,sw,vw);
            if(!(rootSoil(top)||top.is(Blocks.MOSS_BLOCK))) continue;
            BlockState root1=ScottishSurface.ground(skin,1,y-1,y,seed,x,z,d,-64,strata,sw,vw);
            BlockState root2=ScottishSurface.ground(skin,2,y-2,y,seed,x,z,d,-64,strata,sw,vw);
            if(!rootSoil(root1)||!rootSoil(root2)) continue;
            if(soil>=.18) seatedSoil++;
            if(existing) oldRooted++;
            double roll=TerrainNoise.unit(TerrainNoise.hash(h,37L,0L));
            if(!existing && roll<newChance) {
               candidate++;
               if(candidate<=12) System.out.printf(Locale.ROOT,
                  "ATTEMPT,%d,%d,%d,%s,%s,%.4f,%.4f,%.4f%n",x,y,z,BuiltInRegistries.BLOCK.getKey(top.getBlock()),
                  BuiltInRegistries.BLOCK.getKey(root1.getBlock()),soil,newChance,roll);
            }
         }
      }
      System.out.printf(Locale.ROOT,
         "TOTAL,%d,%d,r=%d,dry=%d,seated=%d,broad=%d,seatedSoil=%d,climate=%d,additionalRootedAttempts=%d,legacy=%d,legacyRooted=%d,narrowRejected=%d,coldRejected=%d%n",
         mx,mz,radius,dry,seat,footprint,seatedSoil,climaticallyEligible,candidate,oldAccepted,oldRooted,narrowRejects,snowOrUpperRejects);
   }

   static boolean rootSoil(BlockState b) {
      return b.is(Blocks.DIRT)||b.is(Blocks.ROOTED_DIRT)||b.is(Blocks.COARSE_DIRT)||b.is(Blocks.PODZOL)||b.is(Blocks.GRASS_BLOCK);
   }
}
