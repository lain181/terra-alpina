package dev.terraalpina.terrain;
import java.util.concurrent.*;import java.io.*;
/** Sample the final production region, not a prospective basin mask. */
public class LakeWindow{
 public static void main(String[] a)throws Exception{
  long seed=Long.parseLong(a[0]);int gen=Integer.parseInt(a[1]),x0=Integer.parseInt(a[2]),z0=Integer.parseInt(a[3]),d=Integer.parseInt(a[4]),step=Integer.parseInt(a[5]);String dir=a[6];
  if(x0%512!=0||z0%512!=0||512%step!=0)throw new AssertionError();
  var t=new TerrainGenerator(seed,new WorldgenConfig(WorldgenConfig.Quality.STANDARD,96,gen));
  var pool=Executors.newFixedThreadPool(2);var jobs=new java.util.ArrayList<Future<?>>();
  for(int v=0;v<d;v++)for(int u=0;u<d;u++){
   int x=x0+512*u,z=z0+512*v,i=u,j=v;
   jobs.add(pool.submit(()->{var m=t.regionAt(x,z);try(var out=new DataOutputStream(new BufferedOutputStream(new FileOutputStream(dir+"/"+i+"_"+j+".bin")))){
    for(int q=z;q<z+512;q+=step)for(int p=x;p<x+512;p+=step){out.writeFloat((float)m.heightAt(p,q));out.writeShort(m.waterAt(p,q));out.writeBoolean(m.marinePassageCell(p,q));out.writeBoolean(WorldHeightField.riverWaterLevelAt(seed,p,q)>0);}
   }return true;}));
  }pool.shutdown();for(var job:jobs)job.get();
  System.out.printf("LakeWindow seed=%d gen=%d bounds=%d,%d+%d step=%d actualColumns=%d%n",seed,gen,x0,z0,d*512,step,(d*512/step)*(d*512/step));
 }
}
