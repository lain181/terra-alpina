package dev.terraalpina.terrain;

import java.util.*;

/** Headless, exact terrain audit for the 18-only wind/orographic field. */
public final class OrographicClimateAudit {
    public static void main(String[] args) {
        long seed=Long.parseLong(args[0]); int cx=Integer.parseInt(args[1]),cz=Integer.parseInt(args[2]);
        TerrainGenerator terrain=new TerrainGenerator(seed,new WorldgenConfig(WorldgenConfig.Quality.STANDARD,64,18));
        ClimateEngine original=new ClimateEngine(seed,6), legacy=new ClimateEngine(seed,17,terrain), ec=new ClimateEngine(seed,18,terrain);
        OrographicClimate field=new OrographicClimate(seed,terrain);
        ArrayList<int[]> coords=new ArrayList<>();
        for(int z=cz-1024;z<=cz+1024;z+=128)for(int x=cx-1024;x<=cx+1024;x+=128) coords.add(new int[]{x,z});
        double[] expected=new double[coords.size()];int wet=0,dry=0;double peak=-1,trough=1;int idx=0;
        System.out.println("x,z,h,legacy,new,adjust,snowDelta");
        for(int[] p:coords) {
            int x=p[0],z=p[1];double before=original.moisture(x,z),after=ec.moisture(x,z),adj=field.moistureAdjustment(x,z);
            if(Double.doubleToLongBits(before)!=Double.doubleToLongBits(legacy.moisture(x,z)))throw new AssertionError("legacy moisture changed");
            if(Double.doubleToLongBits(original.snowLine(x,z))!=Double.doubleToLongBits(legacy.snowLine(x,z)))throw new AssertionError("legacy snowline changed");
            if(Double.doubleToLongBits(original.forestCover(x,z,150))!=Double.doubleToLongBits(legacy.forestCover(x,z,150)))throw new AssertionError("legacy forestCover changed");
            if(!Double.isFinite(adj)||adj<-.45||adj>.55)throw new AssertionError("unbounded field");
            if(adj>.10)wet++; if(adj<-.10)dry++;peak=Math.max(peak,adj);trough=Math.min(trough,adj);expected[idx++]=adj;
            double h=terrain.regionAt(x,z).heightAt(x,z);
            System.out.printf(Locale.ROOT,"%d,%d,%.5f,%.7f,%.7f,%.7f,%.7f%n",x,z,h,before,after,adj,ec.snowLine(x,z)-original.snowLine(x,z));
        }
        // Force lookups in reverse across all cached tiles. Exact same output.
        for(int i=coords.size()-1;i>=0;i--){int[] p=coords.get(i);if(Double.doubleToLongBits(field.moistureAdjustment(p[0],p[1]))!=Double.doubleToLongBits(expected[i]))throw new AssertionError("traversal order changed");}
        double maxSeam=0;
        for(int z=cz-768;z<=cz+768;z+=128){int x=Math.floorDiv(cx,512)*512; double l=field.moistureAdjustment(x-1,z),m=field.moistureAdjustment(x,z),r=field.moistureAdjustment(x+1,z);maxSeam=Math.max(maxSeam,Math.max(Math.abs(l-m),Math.abs(r-m)));}
        if(wet==0||dry==0||maxSeam>.001) throw new AssertionError("no distinct wet/dry slopes or discontinuous seam");
        System.err.printf(Locale.ROOT,"seed=%d samples=%d wet>0.1=%d dry<-0.1=%d range=%.5f..%.5f seam<=%.8f; legacy+reverse exact%n",seed,coords.size(),wet,dry,trough,peak,maxSeam);
    }
}
