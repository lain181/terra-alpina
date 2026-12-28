package dev.terraalpina.minecraft;
import dev.terraalpina.terrain.*;
import java.util.*;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.core.registries.BuiltInRegistries;
public class LakeFlankNativeAudit {
 static int[][] targets={{3880,-3056},{3832,-3128},{4056,-3376},{394,-2879},{393,-2879},{-1680,200},{-2432,-7040},{-5768,-4528}};
 public static void main(String[] args) {
  SharedConstants.tryDetectVersion();Bootstrap.bootStrap();int gen=Integer.parseInt(args[0]);long seed=12345;
  var t=new TerrainGenerator(seed,new WorldgenConfig(WorldgenConfig.Quality.STANDARD,56,gen));var c=new ClimateEngine(seed,gen,t);
  for(int[] p:targets){int x=p[0],z=p[1];var r=t.regionAt(x,z);int y=SurfaceGenerator.rockTop(r,x,z),w=r.waterAt(x,z);double h=r.heightAt(x,z),sw=r.scottishWeightAt(x,z),vw=r.volcanicWeightAt(x,z);
   var b=ColumnMicrodetails.top(t,r,c,seed,x,z,y,w,sw,vw,CliffTalus.originalGround(r,c,seed,x,z,y,w,sw,vw));
   System.out.printf(Locale.ROOT,"POINT gen%d %d %d h=%.8f y=%d water=%d slope=%.8f block=%s lip=%b channel=%b%n",gen,x,z,h,y,w,r.slopeAt(x,z),BuiltInRegistries.BLOCK.getKey(b.getBlock()),r.headwaterLipAt(x,z),r.headwaterChannelAt(x,z));
  }
  long hash=0xcbf29ce484222325L;
  for(int[] p:targets)for(int dz=-32;dz<=32;dz+=8)for(int dx=-32;dx<=32;dx+=8){int x=p[0]+dx,z=p[1]+dz;var r=t.regionAt(x,z);int y=SurfaceGenerator.rockTop(r,x,z),w=r.waterAt(x,z);double h=r.heightAt(x,z),sw=r.scottishWeightAt(x,z),vw=r.volcanicWeightAt(x,z);var b=ColumnMicrodetails.top(t,r,c,seed,x,z,y,w,sw,vw,CliffTalus.originalGround(r,c,seed,x,z,y,w,sw,vw));
   for(long n:new long[]{Double.doubleToLongBits(h),Double.doubleToLongBits(r.slopeAt(x,z)),Double.doubleToLongBits(r.curvatureAt(x,z)),y,w,BuiltInRegistries.BLOCK.getKey(b.getBlock()).toString().hashCode()}){hash^=n;hash*=0x100000001b3L;}
  }
  System.out.printf("HASH gen%d %016x%n",gen,hash);
 }
}
