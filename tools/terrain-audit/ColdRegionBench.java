package dev.terraalpina.terrain;
import java.lang.management.ManagementFactory;
/** Three cold regions per seed; CPU and wall times only for this fixture, not full-game startup. */
public class ColdRegionBench{
 public static void main(String[] args){var cpu=ManagementFactory.getThreadMXBean();long hash=17;int[][] qs={{77777,4832,1792},{12345,6656,-6144},{2026,-8704,-7680}};
 for(int[] q:qs){long t=System.nanoTime(),c=cpu.getCurrentThreadCpuTime();var g=new TerrainGenerator(q[0],new WorldgenConfig(WorldgenConfig.Quality.STANDARD,48,17));
 for(int d=0;d<3;d++){int ox=Math.floorDiv(q[1],512)*512+512*d,oz=Math.floorDiv(q[2],512)*512;var r=g.regionAt(ox,oz);
 for(int j=0;j<512;j+=16)for(int i=0;i<512;i+=16){int x=ox+i,z=oz+j;hash=31*hash+Double.doubleToRawLongBits(r.heightAt(x,z));hash=31*hash+r.waterAt(x,z);}}
 System.out.printf(java.util.Locale.ROOT,"%d cpu %.3f wall %.3f hash %d%n",q[0],(cpu.getCurrentThreadCpuTime()-c)*1e-9,(System.nanoTime()-t)*1e-9,hash);System.out.flush();}
 }
}
