package dev.terraalpina.terrain;
import java.util.Locale;
/** Actual Fabric 26.3 columns, not only the analytic profile of the model. */
public final class FloodplainAudit {
    static void require(boolean v,String message){if(!v)throw new AssertionError(message);}
    static double deep(TerrainGenerator t,int x,int z){
        double max=0;
        for(int d=-45;d<=45;d++){var r=t.regionAt(x,z+d);int h=r.waterAt(x,z+d);
            if(h>0)max=Math.max(max,h-r.heightAt(x,z+d));}
        return max;
    }
    public static void main(String[] args) {
        var g=new TerrainGenerator(12345,new WorldgenConfig(WorldgenConfig.Quality.STANDARD,56,17));
        var n=RiverNetwork.forSeed(12345);
        double bend=deep(g,6277,-6509),straight=deep(g,6490,-6520);
        require(bend>5 && straight>1 && bend-straight>2,"No observable pool/riffle distinction in the reference reach");
        var fan=new double[10];n.sample(2977,-3325,fan);
        require(fan[9]>1 && g.regionAt(2977,-3325).waterAt(2977,-3325)==0,"Expected a dry sector on the mapped tributary fan");
        n.sample(3500,-7000,fan);require(fan[9]==0,"Fan outside a qualifying tributary");
        double highest=0;int mismatch=0,total=0;
        for(int[] q:new int[][]{{5120,-6100},{5632,-6150},{6144,-6410},{6656,-6550},{7168,-6470},{2560,-3815},{3072,-3370}}){
            for(int z=q[1]-96;z<=q[1]+96;z+=2){int x=q[0];var a=g.regionAt(x-1,z);var b=g.regionAt(x,z);
                highest=Math.max(highest,Math.abs(a.heightAt(x,z)-b.heightAt(x,z)));if(a.waterAt(x,z)!=b.waterAt(x,z))mismatch++;total++;}
        }
        require(highest==0&&mismatch==0,"Water or bed seam through active floor/fan");
        System.out.printf(Locale.ROOT,"pool %.2f / straight %.2f; %d matched-coordinate column pairs, maxDelta %.7f, stage mismatches %d%n",bend,straight,total,highest,mismatch);
    }
}
