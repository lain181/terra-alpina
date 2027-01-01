package dev.terraalpina.minecraft;

import dev.terraalpina.terrain.*;
import java.util.Locale;
import net.minecraft.SharedConstants;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Checks native pre-decoration BlockStates on real generated terrain; not a client render or a save test. */
public final class CliffTalusAudit {
   public static void main(String[] args) {
      SharedConstants.tryDetectVersion();
      Bootstrap.bootStrap();
      for (int i=0;i<args.length;i+=6) {
         scan(Long.parseLong(args[i]),Integer.parseInt(args[i+1]),Integer.parseInt(args[i+2]),Integer.parseInt(args[i+3]),
            Integer.parseInt(args[i+4]),Integer.parseInt(args[i+5]));
      }
   }

   static void scan(long seed,int gen,int cx,int cz,int radius,int step) {
      var t = new TerrainGenerator(seed,new WorldgenConfig(WorldgenConfig.Quality.valueOf(System.getProperty("alpina.talus.quality", "STANDARD")),56,gen));
      var c = new ClimateEngine(seed,Math.min(6,gen));
      int[] reach = new int[40];
      int hits=0,wet=0,steep=0,rootable=0,snow=0,gentle=0;
      for (int z=cz-radius;z<=cz+radius;z+=step) {
         for (int x=cx-radius;x<=cx+radius;x+=step) {
            var r = t.regionAt(x,z);
            int y=SurfaceGenerator.rockTop(r,x,z),w=r.waterAt(x,z);
            double sw=r.scottishWeightAt(x,z),vw=r.volcanicWeightAt(x,z);
            double slope=r.slopeAt(x,z);
            BlockState original=CliffTalus.originalGround(r,c,seed,x,z,y,w,sw,vw);
            boolean dryRoof=w<y && !(r.shoreLevelAt(x,z)>0 && y<=r.shoreLevelAt(x,z)+8);
            boolean rooted=original.is(Blocks.DIRT)||original.is(Blocks.ROOTED_DIRT)||original.is(Blocks.GRASS_BLOCK)
               ||original.is(Blocks.COARSE_DIRT)||original.is(Blocks.PODZOL)||original.is(Blocks.MOSS_BLOCK);
            boolean snowBlock=original.is(Blocks.SNOW_BLOCK);
            if(!dryRoof) wet++; if(slope>=1.16) steep++; if(rooted) rootable++; if(snowBlock) snow++; if(slope<.26) gentle++;
            CliffTalus.Hit h=CliffTalus.trace(t,r,c,seed,x,z,y,w,sw,vw,original);
            if(h==null) continue;
            RegionMap source = t.regionAt(h.x(), h.z());
            if(gen<17 || !dryRoof || slope>=1.16 || rooted || snowBlock || slope<.26 || y>=h.y() || source.slopeAt(h.x(),h.z())<1.16) {
               throw new AssertionError("Protection or parent falsified at "+x+","+z);
            }
            if(h.material()!=CliffTalus.fragments(h.parent()) || h.material()==original ||
                  CliffTalus.skin(t,r,c,seed,x,z,y,w,sw,vw,original)!=h.material()) {
               throw new AssertionError("Block palette or repetition differs at "+x+","+z);
            }
            int pw=source.waterAt(h.x(),h.z());
            double ps=source.scottishWeightAt(h.x(),h.z()),pv=source.volcanicWeightAt(h.x(),h.z());
            if(CliffTalus.originalGround(source,c,seed,h.x(),h.z(),h.y(),pw,ps,pv)!=h.parent()) {
               throw new AssertionError("Reported parent differs from actual visible block");
            }
            reach[h.reach()]++;
            hits++;
            System.out.printf(Locale.ROOT,"HIT,%d,%d,%d,%d,%d,%d,%d,%s,%s,%d,%d,%d,%s,%d,%.3f,%.3f%n",seed,gen,cx,cz,x,y,z,id(original),id(h.material()),
               h.x(),h.y(),h.z(),id(h.parent()),h.reach(),slope,source.slopeAt(h.x(),h.z()));
         }
      }
      int n=radius*2/step+1;
      System.out.printf(Locale.ROOT,"SITE,%d,%d,%d,%d,%d,%d,n=%d,hits=%d,wet=%d,steep=%d,root=%d,snow=%d,gentle=%d,reach=[%d,%d,%d,%d,%d,%d]%n",
         seed,gen,cx,cz,radius,step,n*n,hits,wet,steep,rootable,snow,gentle,reach[6],reach[11],reach[17],reach[24],reach[32],reach[39]);
      System.out.flush();
   }

   private static String id(BlockState material) {
      return BuiltInRegistries.BLOCK.getKey(material.getBlock()).toString();
   }
}
