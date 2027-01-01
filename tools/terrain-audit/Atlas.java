package dev.terraalpina.terrain;
import java.io.*;
import java.util.concurrent.*;
public class Atlas{
 public static void main(String[] a)throws Exception{
 long seed=Long.parseLong(a[0]);int x0=Integer.parseInt(a[1]),z0=Integer.parseInt(a[2]),nx=Integer.parseInt(a[3]),nz=Integer.parseInt(a[4]),step=Integer.parseInt(a[5]);
 var t=new TerrainGenerator(seed,new WorldgenConfig(WorldgenConfig.Quality.STANDARD,220,28));
 var pool=Executors.newFixedThreadPool(4);
 var jobs=new java.util.ArrayList<Future<?>>();
 for(int i=0;i<nx*nz;i++){
 int u=i%nx,v=i/nx,xx=x0+512*u,zz=z0+512*v;
 jobs.add(pool.submit(()->{
 var m=t.regionAt(xx,zz);
 try(var out=new DataOutputStream(new BufferedOutputStream(new FileOutputStream(a[6]+"/"+u+"_"+v)))){
 for(int z=zz;z<zz+512;z+=step)for(int x=xx;x<xx+512;x+=step){
 double h=m.heightAt(x,z);int w=m.waterAt(x,z);
 out.writeFloat((float)h);out.writeShort(w);out.writeByte(m.marinePassageCell(x,z)?1:0);
 out.writeByte(m.headwaterChannelAt(x,z)?2:WorldHeightField.riverWaterLevelAt(seed,x,z)>0?1:0);
 }}
 System.out.println(u+" "+v);return true;
 }));}
 pool.shutdown();for(var j:jobs)j.get();
 }}
