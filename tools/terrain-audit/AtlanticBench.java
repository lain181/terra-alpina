package dev.terraalpina.terrain;
import java.util.*;
/** Identical warmed block/slope/climate queries, same JVM and CPU count,
 * per candidate terrain window. Not client FPS. */
public class AtlanticBench {
 static double query(TerrainGenerator t,ClimateEngine c,int cx,int cz){
  double sum=0;
  for(int z=cz-128;z<cz+128;z+=2)for(int x=cx-128;x<cx+128;x+=2){
    var r=t.regionAt(x,z);sum+=r.heightAt(x,z)+r.slopeAt(x,z)+r.curvatureAt(x,z)+r.waterAt(x,z);
    if((x&15)==0&&(z&15)==0)sum+=c.snowLine(x,z)+r.scottishWeightAt(x,z)+r.volcanicWeightAt(x,z);
  }
  return sum;
 }
 public static void main(String[] args) {
  long seed=Long.parseLong(args[0]);int cx=Integer.parseInt(args[1]),cz=Integer.parseInt(args[2]);
  var a=new TerrainGenerator(seed,new WorldgenConfig(WorldgenConfig.Quality.STANDARD,56,23));
  var b=new TerrainGenerator(seed,new WorldgenConfig(WorldgenConfig.Quality.STANDARD,56,24));
  var ca=new ClimateEngine(seed,23,a);var cb=new ClimateEngine(seed,24,b);
  double sum=0;for(int i=0;i<3;i++){sum+=query(a,ca,cx,cz);sum+=query(b,cb,cx,cz);}
  long[] aa=new long[6],bb=new long[6];
  for(int i=0;i<6;i++)if((i&1)==0){long n=System.nanoTime();sum+=query(a,ca,cx,cz);aa[i]=System.nanoTime()-n;n=System.nanoTime();sum+=query(b,cb,cx,cz);bb[i]=System.nanoTime()-n;}
  else{long n=System.nanoTime();sum+=query(b,cb,cx,cz);bb[i]=System.nanoTime()-n;n=System.nanoTime();sum+=query(a,ca,cx,cz);aa[i]=System.nanoTime()-n;}
  Arrays.sort(aa);Arrays.sort(bb);double ma=(aa[2]+aa[3])/2e6,mb=(bb[2]+bb[3])/2e6;
  System.out.printf(Locale.ROOT,"seed=%d site=%d,%d warm median %.2f->%.2f ms (%+.1f%%), digest %.3f%n",seed,cx,cz,ma,mb,100*(mb/ma-1),sum);
 }
}
