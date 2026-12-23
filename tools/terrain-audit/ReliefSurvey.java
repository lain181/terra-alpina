package dev.terraalpina.terrain;
import java.io.*;
import java.nio.file.*;
/** Portable real surface height + water survey. The optional key is a format marker, NOT a resolved biome. */
public class ReliefSurvey {
 public static void main(String[] args)throws Exception{
  long seed=Long.parseLong(args[0]);int cx=Integer.parseInt(args[1]),cz=Integer.parseInt(args[2]),n=Integer.parseInt(args[3]),step=Integer.parseInt(args[4]);
  if(n<3||n>1050||step<1||step>256)throw new IllegalArgumentException("Invalid grid");
  Path path=Path.of(args[5]);int x0=cx-step*(n/2)+2,z0=cz-step*(n/2)+2;
  TerrainGenerator t=new TerrainGenerator(seed,new WorldgenConfig(WorldgenConfig.Quality.STANDARD,56,17));
  float[] h=new float[n*n];short[] w=new short[n*n];
  for(int j=0;j<n;j+=32)for(int i=0;i<n;i+=32)for(int y=j;y<Math.min(n,j+32);y++)for(int x=i;x<Math.min(n,i+32);x++){
    int wx=x0+step*x,wz=z0+step*y,k=y*n+x;var r=t.regionAt(wx,wz);h[k]=(float)r.heightAt(wx,wz);w[k]=(short)r.waterAt(wx,wz);
  }
  try(var out=new DataOutputStream(new BufferedOutputStream(Files.newOutputStream(path)))){
    for(int q:new int[]{(int)seed,x0,z0,n,step,1})out.writeInt(q);out.writeUTF("geomorphology:height_only");
    for(int i=0;i<h.length;i++){out.writeFloat(h[i]);out.writeShort(w[i]);out.writeShort(0);}
  }
 }
}