package dev.terraalpina.minecraft;
import dev.terraalpina.terrain.*;
import java.util.*;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.core.registries.BuiltInRegistries;
public class AtlanticCompatibility{
 static int[][] targets={{1920,9600},{-2432,-7040},{3968,-16000},{-4096,-3072},{-5768,-4528}};
 static long[] seeds={1,12345,77777,77777,12345};
 static void scan(int gen,long seed,int cx,int cz){
  var t=new TerrainGenerator(seed,new WorldgenConfig(WorldgenConfig.Quality.STANDARD,56,gen));
  var c=new ClimateEngine(seed,gen,t);
  for(int z=cz-128;z<=cz+128;z+=32)for(int x=cx-128;x<=cx+128;x+=32){
   RegionMap r=t.regionAt(x,z);
   int y=SurfaceGenerator.rockTop(r,x,z),w=r.waterAt(x,z);
   double h=r.heightAt(x,z),sw=r.scottishWeightAt(x,z),vw=r.volcanicWeightAt(x,z);
   BlockState b=ColumnMicrodetails.top(t,r,c,seed,x,z,y,w,sw,vw,CliffTalus.originalGround(r,c,seed,x,z,y,w,sw,vw));
   System.out.printf(Locale.ROOT,"S %d %d %d %d %s %s %s %d %d %s %s %s %s%n",gen,seed,x,z,Double.toHexString(h),Double.toHexString(r.slopeAt(x,z)),Double.toHexString(r.curvatureAt(x,z)),y,w,BuiltInRegistries.BLOCK.getKey(b.getBlock()),LandscapeEcology.cover(seed,c,t,r,x,z,h,w),Double.toHexString(c.snowLine(x,z)),Double.toHexString(c.moisture(x,z)));
  }
 }
 public static void main(String[] args){
  SharedConstants.tryDetectVersion();Bootstrap.bootStrap();
  if(args[0].equals("legacy")){
   for(int gen:new int[]{17,22,23})for(int i=0;i<targets.length;i++)scan(gen,seeds[i],targets[i][0],targets[i][1]);
  }else if(args[0].equals("scout")){
   for(long seed:new long[]{1,12345,77777}){
      outer:for(int z=-16000;z<=16000;z+=512)for(int x=-16000;x<=16000;x+=512){
        boolean ok=true;
        for(int dz=-512;dz<=512;dz+=256)for(int dx=-512;dx<=512;dx+=256){
         if(BiomeClimate.borealPlainWeight(seed,x+dx,z+dz)<.999 || BiomeClimate.continentalness(seed,x+dx,z+dz)<.42)ok=false;
        }
        if(ok){System.out.println("BOREAL "+seed+" "+x+" "+z);break outer;}
      }
   }
  }else{scan(Integer.parseInt(args[0]),Long.parseLong(args[1]),Integer.parseInt(args[2]),Integer.parseInt(args[3]));}
 }
}
