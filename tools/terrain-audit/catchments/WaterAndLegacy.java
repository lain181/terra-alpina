package dev.terraalpina.terrain;
import java.io.*;import java.util.*;import java.security.*;
public final class WaterAndLegacy {
 static long key(int x,int z){return ((long)x<<32)|(z&0xffffffffL);}
 static void lake(long seed,int x0,int z0,int stage,int generation)throws Exception{
  var t=new TerrainGenerator(seed,new WorldgenConfig(WorldgenConfig.Quality.STANDARD,96,generation));
  Set<Long> seen=new HashSet<>();List<Long> wet=new ArrayList<>();var queue=new ArrayDeque<Long>();queue.add(key(x0,z0));
  while(!queue.isEmpty()){
   long v=queue.removeFirst();if(!seen.add(v))continue;int x=(int)(v>>32),z=(int)v;
   var m=t.regionAt(x,z);int w=m.waterAt(x,z);double h=m.heightAt(x,z);
   if(w!=stage||h>=w)continue;wet.add(v);if(wet.size()>500000)throw new AssertionError("unbounded");
   for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++)if(dx!=0||dz!=0)queue.add(key(x+dx*16,z+dz*16));
  }
  Collections.sort(wet);if(wet.size()<500)throw new AssertionError("no large lake "+wet.size());
  var d=MessageDigest.getInstance("SHA-256");var out=new DataOutputStream(new java.security.DigestOutputStream(OutputStream.nullOutputStream(),d));
  for(long v:wet){int x=(int)(v>>32),z=(int)v;var m=t.regionAt(x,z);out.writeLong(v);out.writeLong(Double.doubleToLongBits(m.heightAt(x,z)));out.writeShort(m.waterAt(x,z));}
  System.out.printf("lake seed=%d anchor=%d,%d Y=%d cells16=%d approxArea=%d wet_ground_digest=%s%n",seed,x0,z0,stage,wet.size(),wet.size()*256,HexFormat.of().formatHex(d.digest()));
 }
 public static void main(String[] args)throws Exception{
  int g=Integer.parseInt(args[0]);lake(12345,-5968,-6304,140,g);lake(654,-13856,13088,77,g);
  var d=MessageDigest.getInstance("SHA-256");var o=new DataOutputStream(new DigestOutputStream(OutputStream.nullOutputStream(),d));
  var t=new TerrainGenerator(1,new WorldgenConfig(WorldgenConfig.Quality.STANDARD,96,g));
  for(int[] center:new int[][]{{0,0},{1490,320},{1485,-62},{-1580,190},{9024,-6144}}){
   for(int z=center[1]-72;z<=center[1]+72;z+=8)for(int x=center[0]-72;x<=center[0]+72;x+=8){
    var m=t.regionAt(x,z);o.writeLong(Double.doubleToLongBits(m.heightAt(x,z)));o.writeInt(m.waterAt(x,z));o.writeDouble(m.scottishWeightAt(x,z));o.writeDouble(m.borealPlainWeightAt(x,z));o.writeDouble(m.volcanicWeightAt(x,z));}
  }
  System.out.println("transect digest: "+HexFormat.of().formatHex(d.digest()));
 }
}
