package dev.terraalpina.terrain;

import java.io.*;
import java.util.*;

/** Sample actual terrain from either Alpha-6 or Alpha-7 jar (identical harness).
 * CSV columns: fixture, x,z, exact double representation, water stage, actual wet.
 * Fixture manifest uses named sites with rectangular 1/8-block grids.
 */
public final class CombinedEcosystemTerrainProbe {
  record Site(String name,int x,int z,int radius,int step){}
  public static void main(String[] args) throws Exception {
    long seed=Long.parseLong(args[0]);int generation=Integer.parseInt(args[1]);
    TerrainGenerator t=new TerrainGenerator(seed,new WorldgenConfig(WorldgenConfig.Quality.STANDARD,64,generation));
    List<Site> sites=switch(args[0]){
      case "1"->List.of(new Site("forest",1536,-512,64,4),new Site("corrie",4143,-7044,96,4),new Site("river",1984,-4096,96,4),new Site("sea",3040,-2032,96,2),new Site("coast",2848,-2048,96,2));
      case "77777"->List.of(new Site("lake",5090,1986,112,2),new Site("fjord",4266,-1414,96,2),new Site("river",6927,-5719,96,4));
      case "2026"->List.of(new Site("lake",-9302,-9382,64,2),new Site("coast",9757,512,96,2),new Site("river",4536,-3140,96,4));
      case "12345"->List.of(new Site("river",6311,-6463,128,2),new Site("mountain",6658,-6142,64,4));
      default->throw new IllegalArgumentException("unknown seed");
    };
    for(Site s:sites){for(int z=s.z-s.radius;z<=s.z+s.radius;z+=s.step)for(int x=s.x-s.radius;x<=s.x+s.radius;x+=s.step){
      RegionMap r=t.regionAt(x,z);double h=r.heightAt(x,z);int w=r.waterAt(x,z);System.out.println(s.name+","+x+","+z+","+Long.toUnsignedString(Double.doubleToLongBits(h),16)+","+w+","+(w>h));
    }}
  }
}
