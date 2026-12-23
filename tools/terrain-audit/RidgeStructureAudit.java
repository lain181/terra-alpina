package dev.terraalpina.terrain;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Locale;
import java.lang.reflect.Method;

/** Actual-source structural QA, independent of final raster metrics (RidgeSurvey + ridge_metrics.py).
 * Compiles/runs with the other terrain-audit classes. No runtime reflection in the generator. */
public final class RidgeStructureAudit {
    static void require(boolean v,String msg){if(!v)throw new AssertionError(msg);}
    static void field(){
        var a=new StructuralFabric.Sample();var b=new StructuralFabric.Sample();double max=0,minX=1,maxX=0;
        for(long seed:new long[]{12345,77777,2026,-13})for(int cell:new int[]{0,1,-1,1253,-1043,4000})
            for(boolean swap:new boolean[]{false,true}){
            double x=cell*5632.,z=(cell*1137.)-1421.12,e=.001;
            StructuralFabric.sample(seed,swap?z:x-e,swap?x-e:z,a);
            StructuralFabric.sample(seed,swap?z:x+e,swap?x+e:z,b);
            max=Math.max(max,Math.max(Math.abs(a.rib-b.rib),Math.abs(a.ribbon-b.ribbon)));
            minX=Math.min(minX,a.axisX);maxX=Math.max(maxX,a.axisX);
            require(Math.abs(1-Math.hypot(a.axisX,a.axisZ))<1e-10,"not a unit local axis");
            require(Math.abs(a.rib)<=1&&a.ribbon>=0&&a.ribbon<=1&&a.coherence<=1.0000001,"range");
            require(1-Math.abs(a.axisX*b.axisX+a.axisZ*b.axisZ)<1e-8,"regional axis seam");
        }
        require(max<.0002&&maxX-minX>.6,"world seam or fixed direction");
        System.out.printf(Locale.ROOT,"struct fabric boundary delta %.8f (%d positions), unit tangents, no fixed global axis%n",max,48);
    }
    static void graphs()throws Exception{
        Method cell=GlacialRanges.class.getDeclaredMethod("buildCell",int.class,int.class);cell.setAccessible(true);
        for(boolean candidate:new boolean[]{false,true}){
            ArrayList<Double> length=new ArrayList<>();int nLong=0;
            long seed=12345;GlacialValley v=GlacialValley.fromSeed(seed);
            GlacialRanges g=candidate?AlpinaRidgeFabric.ranges(seed,v,17):new GlacialRanges(seed,v,17);
            for(int z=-6;z<=-3;z++)for(int x=3;x<=5;x++){
                GlacialRanges.Ridge[] edges=(GlacialRanges.Ridge[])cell.invoke(g,x,z);
                long id=TerrainNoise.hash(seed+812,x,z);double arc=0;int found=0;
                for(int k=1;k<=5;k++){
                    long edgeId=TerrainNoise.hash(id,k,17);
                    for(var e:edges)if(e.id==edgeId){arc+=Math.hypot(e.dx,e.dz);found++;break;}
                }
                if(found==0)continue;require(found==5,"disconnected graph");
                length.add(arc);if(arc>=3000)nLong++;
            }
            Collections.sort(length);System.out.printf(Locale.ROOT,"seed12345 original owner cells 3..5,-6..-3 %s: %d intact main graphs, median %.0f blocks, longest %.0f, %d exceed 3km%n",candidate?"new":"legacy",length.size(),length.get(length.size()/2),length.get(length.size()-1),nLong);
        }
    }
    static void seams(){double max=0;int mismatch=0,num=0;
        var g=new TerrainGenerator(12345,new WorldgenConfig(WorldgenConfig.Quality.STANDARD,56,17));
        for(int x=5120;x<=7680;x+=512)for(int z=-7410;z< -5420;z+=118){
            var l=g.regionAt(x-1,z);var r=g.regionAt(x,z);
            max=Math.max(max,Math.abs(l.heightAt(x,z)-r.heightAt(x,z)));
            if(l.waterAt(x,z)!=r.waterAt(x,z))mismatch++;num++;
        }
        System.out.printf(Locale.ROOT,"region seam %d identical-coordinate tests: max height delta %.7f, %d water differences%n",num,max,mismatch);
        require(max==0&&mismatch==0,"ridge seam");
    }
    public static void main(String[] args)throws Exception{field();graphs();seams();}
}
