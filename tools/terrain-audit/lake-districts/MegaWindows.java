package dev.terraalpina.terrain;
import java.io.*;
public class MegaWindows {
 public static void main(String[] a)throws Exception{
  int gen=Integer.parseInt(a[0]); long seed=Long.parseLong(a[1]);int r=Integer.parseInt(a[2]);
  var t=new TerrainGenerator(seed,new WorldgenConfig(WorldgenConfig.Quality.STANDARD,64,gen));
  var g=(GlacialLakes)LakeCensus.prop(t,"hydrology");var ex=(ExpandedLakes)LakeCensus.prop(g,"expanded");
  var inf=gen==30?(LakeInfill)LakeCensus.prop(g,"infill"):null;
  LakeCensus.seed=seed;LakeCensus.out=new PrintStream(new BufferedOutputStream(new FileOutputStream(a[3])),true);LakeCensus.out.println("seed\troute\tcellX\tcellZ\tx\tz\tcenterX\tcenterZ\tlevel\tarea\tstep\tmaxDepth");
  int cells=0;
  for(int z=-r;z<r;z++)for(int x=-r;x<r;x++){
    LakeCensus.lake("mega",x,z,ex.megaAt(x,z).lake());if(inf!=null)LakeCensus.lake("+mega",x,z,inf.mega(x,z));cells++;
    System.err.printf("mega %d %d %d/%d%n",gen,seed,cells,4*r*r);
  }
  LakeCensus.out.close();
 }
}
