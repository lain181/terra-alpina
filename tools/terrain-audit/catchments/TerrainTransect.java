package dev.terraalpina.terrain;
import java.io.*;import java.util.*;import java.util.concurrent.*;
/** Real final terrain evaluator, not diamond-square or a synthetic noise preview.
 * Writes separate tiles (height, stored water level, ecological terrain class). */
public final class TerrainTransect {
 public static void main(String[] a)throws Exception{
  int gen=Integer.parseInt(a[0]),radius=Integer.parseInt(a[2]),step=Integer.parseInt(a[3]);long seed=Long.parseLong(a[1]);
  String dir=a[4];WorldgenConfig.Quality q=WorldgenConfig.Quality.valueOf(a[5]);
  var t=new TerrainGenerator(seed,new WorldgenConfig(q,96,gen));var c=new ClimateEngine(seed,gen,t);
  System.out.printf("start Gen%d seed=%d radius=%d sampleStep=%d quality=%s%n",gen,seed,radius,step,q);
  int tiles=(radius*2)/512;var pool=Executors.newFixedThreadPool(2);
  var jobs=new ArrayList<Future<?>>();long start=System.nanoTime();
  for(int j=0;j<tiles;j++)for(int i=0;i<tiles;i++){
   int ox=i*512-radius,oz=j*512-radius,ix=i,iz=j;
   jobs.add(pool.submit(()->{RegionMap m=t.regionAt(ox,oz);
    try(var f=new DataOutputStream(new BufferedOutputStream(new FileOutputStream(dir+"/"+ix+"_"+iz+".bin")))){
     for(int z=oz;z<oz+512;z+=step)for(int x=ox;x<ox+512;x+=step){
      double h=m.heightAt(x,z);int w=m.waterAt(x,z);
      f.writeFloat((float)h);f.writeShort(w);
      double[] p=new double[4];t.vegetationProvinceWeights(m,x,z,h,p);for(double v:p)f.writeByte((int)Math.round(255*v));
     }
    }
    return null;
   }));
  }
  pool.shutdown();for(var f:jobs)f.get();System.out.printf("complete %d regions %.1fs%n",jobs.size(),(System.nanoTime()-start)/1e9);
 }
}
