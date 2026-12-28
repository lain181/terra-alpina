package dev.terraalpina.terrain;
import java.io.*;import java.nio.file.*;import java.util.*;
public class LakeFlankAudit {
 public static void main(String[] args)throws Exception {
  long seed=Long.parseLong(args[0]);int cx=Integer.parseInt(args[1]),cz=Integer.parseInt(args[2]),r=Integer.parseInt(args[3]),step=Integer.parseInt(args[4]);var q=WorldgenConfig.Quality.valueOf(args[5]);
  var old=new TerrainGenerator(seed,new WorldgenConfig(q,64,25));var now=new TerrainGenerator(seed,new WorldgenConfig(q,64,26));int wet=0,changed=0,err=0,n=0;double max=0;long start=System.nanoTime();
  try(var out=new PrintWriter(Files.newBufferedWriter(Path.of(args[6])))) {
   out.println("x,z,h25,h26,w25,w26,s25,s26,head25,head26");
   for(int z=cz-r;z<=cz+r;z+=step)for(int x=cx-r;x<=cx+r;x+=step) {
    var a=old.regionAt(x,z);var b=now.regionAt(x,z);double h=a.heightAt(x,z),k=b.heightAt(x,z);int w=a.waterAt(x,z),v=b.waterAt(x,z);boolean r0=a.headwaterChannelAt(x,z),r1=b.headwaterChannelAt(x,z);
    if(w!=v||w>h!=v>k||w>0&&h!=k||r0!=r1||r0&&h!=k)err++;
    if(w>h)wet++;if(h!=k)changed++;max=Math.max(max,Math.abs(h-k));n++;
    out.printf(Locale.ROOT,"%d,%d,%.6f,%.6f,%d,%d,%.6f,%.6f,%b,%b%n",x,z,h,k,w,v,a.slopeAt(x,z),b.slopeAt(x,z),r0,r1);
   }
  }
  int seamChanged=0;double seamWorsening=0;
  for(int axis=0;axis<2;axis++)for(int i=-256;i<=256;i++) {
   int x=axis==0?Math.floorDiv(cx,512)*512:cx+i,z=axis==1?Math.floorDiv(cz,512)*512:cz+i;
   var a=old.regionAt(x-(axis==0?1:0),z-(axis==1?1:0));var b=old.regionAt(x,z);var c=now.regionAt(x-(axis==0?1:0),z-(axis==1?1:0));var d=now.regionAt(x,z);
   double oldGap=a.heightAt(x,z)-b.heightAt(x,z),newGap=c.heightAt(x,z)-d.heightAt(x,z);seamWorsening=Math.max(seamWorsening,Math.abs(newGap-oldGap));if(c.heightAt(x,z)!=a.heightAt(x,z)||d.heightAt(x,z)!=b.heightAt(x,z))seamChanged++;
  }
  System.out.printf(Locale.ROOT,"seed=%d %s %d,%d n=%d wet=%d changed=%d maxDelta %.5f wet/channelErr=%d seamChanged=%d seamNewGap %.8f wall %.2fs%n",seed,q,cx,cz,n,wet,changed,max,err,seamChanged,seamWorsening,(System.nanoTime()-start)*1e-9);
  if(err>0||seamWorsening>1e-5)throw new AssertionError("safety/seam regression");
 }
}
