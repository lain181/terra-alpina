package dev.terraalpina.terrain;
import java.io.PrintWriter;import java.nio.file.Files;import java.nio.file.Path;import java.util.Locale;
public class AlpineSurvey {
 public static void main(String[] args)throws Exception{
  long seed=Long.parseLong(args[0]);int cx=Integer.parseInt(args[1]),cz=Integer.parseInt(args[2]);var q=WorldgenConfig.Quality.valueOf(args[3]);int half=Integer.parseInt(args[4]),step=Integer.parseInt(args[5]);Path out=Path.of(args[6]);
  var old=new TerrainGenerator(seed,new WorldgenConfig(q,196,22));var now=new TerrainGenerator(seed,new WorldgenConfig(q,196,23));
  int changed=0,wet=0,waterMismatch=0,wetBedMismatch=0,wetStateMismatch=0,headMismatch=0,count=0;
  double maxAdd=0,maxCut=0;double[] aShape=new double[3],bShape=new double[3];
  long start=System.nanoTime();
  try(var csv=new PrintWriter(Files.newBufferedWriter(out))) {
   csv.println("x,z,h,top,water,slope,grade,crown,h23,top23,water23,slope23,grade23,crown23");
   for(int z=cz-half;z<=cz+half;z+=step)for(int x=cx-half;x<=cx+half;x+=step){
    RegionMap a=old.regionAt(x,z),b=now.regionAt(x,z);double h=a.heightAt(x,z),k=b.heightAt(x,z);int w=a.waterAt(x,z),v=b.waterAt(x,z);
    a.ecologicalShape(x,z,aShape);b.ecologicalShape(x,z,bShape);
    if(w!=v)waterMismatch++;if((w>h)!=(v>k))wetStateMismatch++;if(w>h){wet++;if(h!=k)wetBedMismatch++;}
    if(a.headwaterChannelAt(x,z)!=b.headwaterChannelAt(x,z))headMismatch++;
    if(Math.abs(h-k)>.001)changed++;maxAdd=Math.max(maxAdd,k-h);maxCut=Math.max(maxCut,h-k);count++;
    csv.printf(Locale.ROOT,"%d,%d,%.5f,%d,%d,%.5f,%.5f,%.5f,%.5f,%d,%d,%.5f,%.5f,%.5f%n",x,z,h,(int)Math.floor(h),w,a.slopeAt(x,z),aShape[0],aShape[1],k,(int)Math.floor(k),v,b.slopeAt(x,z),bShape[0],bShape[1]);
    if(count%1024==0)csv.flush();
   }
  }
  int sites=0;
  System.out.printf(Locale.ROOT,"seed%d %s center %d %d: %d columns, %d changed, add %.3f cut %.3f, wet %d, stage mismatch %d, bed mismatch %d, wet state mismatch %d, headwater mismatch %d, sites %d wall %.1fs%n",seed,q,cx,cz,count,changed,maxAdd,maxCut,wet,waterMismatch,wetBedMismatch,wetStateMismatch,headMismatch,sites,(System.nanoTime()-start)*1e-9);
  // Pre-hydrology morphology may change local wet extent; report explicitly for review.
 }
}
