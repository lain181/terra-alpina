package dev.terraalpina.minecraft;
import dev.terraalpina.terrain.*;
import java.util.*;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
public class AtlanticNonTarget {
 public static void main(String[] args) {
   SharedConstants.tryDetectVersion();Bootstrap.bootStrap();
   for(long seed:new long[]{1,12345,77777}){
     double high=-1;int bx=0,bz=0;
     for(int z=-16000;z<=16000;z+=512)for(int x=-16000;x<=16000;x+=512){
       if(x*x+z*z<4000000)continue;
       double score=1;
       for(int dz=-256;dz<=256;dz+=128)for(int dx=-256;dx<=256;dx+=128){
         double[] p=new double[4];BiomeClimate.provinceWeights(seed,x+dx,z+dz,p);
         double c=BiomeClimate.continentalness(seed,x+dx,z+dz);
         if(p[1]+p[3]>.29||c<.10)score=-1;
         else score=Math.min(score,p[2]);
       }
       if(score>high){high=score;bx=x;bz=z;}
     }
     if(high<0){System.out.println("NO_NONATLANTIC "+seed);continue;}
     System.out.println("BOREAL "+seed+" "+bx+" "+bz+" score "+high);
     AtlanticCompatibility.scan(23,seed,bx,bz);AtlanticCompatibility.scan(24,seed,bx,bz);
   }
 }
}
