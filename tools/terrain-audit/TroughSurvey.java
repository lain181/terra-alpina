package dev.terraalpina.terrain;

import java.util.Locale;

/** Reports representative finite reaches; costs scale with survey area, not game columns. */
public class TroughSurvey {
    public static void main(String[] args) throws Exception {
        Locale.setDefault(Locale.ROOT);
        int radius=args.length==0?4:Integer.parseInt(args[0]);
        for(long seed:new long[]{77777,12345,2026}){
            TerrainGenerator terrain=new TerrainGenerator(seed,new WorldgenConfig(WorldgenConfig.Quality.STANDARD,56,17));
            var m=TerrainGenerator.class.getDeclaredField("mountains");m.setAccessible(true);
            CoastalTroughs ts=((WorldHeightField)m.get(terrain)).troughs;
            int count=0;
            for(int z=-radius;z<=radius;z++)for(int x=-radius;x<=radius;x++){
                for(var r:ts.reaches(x,z)){
                    count++;System.out.print(seed+","+x+","+z);
                    for(int i=0;i<r.x.length;i++)System.out.printf(",%.0f:%.0f:%.0f:%.2f",r.x[i],r.z[i],r.r[i],r.bed[i]);
                    System.out.println();
                }
            }
            System.err.println("seed="+seed+" reaches="+count+" cells="+(2*radius+1)*(2*radius+1));
        }
    }
}