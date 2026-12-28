package dev.terraalpina.terrain;
import java.util.*;

public final class CompactCompatibility {
    private static long hash(long h,long word) { return (h^word)*0x100000001B3L; }
    public static void main(String[] args) {
        long seed=Long.parseLong(args[0]);int g=Integer.parseInt(args[1]);
        var t=new TerrainGenerator(seed,new WorldgenConfig(WorldgenConfig.Quality.STANDARD,56,g));
        var caves=new KarstCaves(seed,t,64,true,true,true,true,true);
        int[][] sites = switch ((int)seed) {
          case 77777 -> new int[][]{{5352,3392},{-14528,-7088},{-7256,-3096}};
          case 2026  -> new int[][]{{7136,-2080},{7792,7840},{5909,-5886}};
          case 12345 -> new int[][]{{-2432,-7040},{64,-15248},{396,-2879}};
          default -> new int[][]{{0,0},{-1468,284},{1024,1024}};
        };
        for(int[] s:sites){
            int minX=s[0]-96,minZ=s[1]-96,n=0,wet=0,head=0;
            long terrain=0xcbf29ce484222325L, cave=terrain, stages=terrain;
            byte[] column=new byte[264];
            for(int z=minZ;z<=minZ+192;z+=8)for(int x=minX;x<=minX+192;x+=8){
                var r=t.regionAt(x,z);double h=r.heightAt(x,z);int w=r.waterAt(x,z);n++;
                wet+=w>Math.floor(h)?1:0;head+=r.headwaterChannelAt(x,z)?1:0;
                terrain=hash(terrain,Double.doubleToLongBits(h));terrain=hash(terrain,w);
                terrain=hash(terrain,Double.doubleToLongBits(r.slopeAt(x,z)));
                stages=hash(stages,Double.doubleToLongBits(WorldHeightField.routedRiverSurface(seed,x,z)));
                if((x&15)==0&&(z&15)==0){
                  var p=caves.plan(x,z);
                  caves.edgeColumn(p,x,z,-64,199,column);
                  for(byte b:column)cave=hash(cave,b);
                }
            }
            System.out.printf(Locale.ROOT,"seed=%d x=%d z=%d columns=%d wet=%d headwater=%d terrain=%016x stages=%016x cave=%016x%n",
                seed,s[0],s[1],n,wet,head,terrain,stages,cave);
        }
    }
}
