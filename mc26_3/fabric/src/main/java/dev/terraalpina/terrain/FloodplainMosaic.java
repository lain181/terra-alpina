package dev.terraalpina.terrain;

/** A static record of past lateral migration: a low bench and shallow abandoned
 * scroll swales on the inside of unconfined bends, not a second water network.
 * Applied after lake and stage masks are installed. Never creates water. */
public final class FloodplainMosaic {
    private static final ThreadLocal<double[]> SAMPLE=ThreadLocal.withInitial(()->new double[10]);
    private FloodplainMosaic(){}

    static void apply(long seed,int originX,int originZ,int spacing,int width,float[] height,short[] water) {
        RiverNetwork net=RiverNetwork.forSeed(seed);
        double[] r=SAMPLE.get();
        float[] original=null;
        // Two lattice nodes of wet protection, including diagonal nodes. The
        // existing three-node region halo is sufficient for these stencil reads.
        for(int gz=2;gz<width-2;gz++)for(int gx=2;gx<width-2;gx++) {
            int i=gz*width+gx;
            float h=original==null ? height[i] : original[i];
            if(water[i]!=0 || h<68 || h>125)continue;
            int x=originX+gx*spacing,z=originZ+gz*spacing;
            if((long)x*x+(long)z*z<1440L*1440L || !net.sampleFloodplain(x,z,r))continue;
            double profile=profile(seed,x,z,h,r);
            if(profile<=.001)continue;
            float[] before=original==null ? height : original;
            float localMin=h,localMax=h;
            for(int j=-1;j<=1;j++)for(int k=-1;k<=1;k++) {
                float a=before[i+j*width+k];localMin=Math.min(localMin,a);localMax=Math.max(localMax,a);
            }
            // No artificial channels tunnelling through intact hillsides.
            double gentle=1-TerrainNoise.smooth(.16,.52,(localMax-localMin)/(2.0*spacing));
            if(gentle<=.001 || localMin<r[5]+2.5) continue;
            boolean nearWater=false;
            for(int j=-2;j<=2&&!nearWater;j++)for(int k=-2;k<=2;k++)if(water[i+j*width+k]!=0){nearWater=true;break;}
            if(nearWater)continue;
            if(original==null)original=height.clone();
            double shelf=Math.max(68.0,r[5]+3.6);
            double cut=Math.min(h-shelf,Math.min(4.0,8.5*profile*gentle));
            if(cut>.015)height[i]=(float)(h-cut);
        }
    }

    /** Positive only on low, sheltered point-bar land inside a quiet natural river bend. */
    private static double profile(long seed,int x,int z,double h,double[] r) {
        if(!Double.isFinite(r[5]) || r[2]>.0001 || r[3]>.005 || r[4]<.14 || r[4]>.85) return 0;
        double rel=h-r[5];
        if(rel<3.6 || rel>31 || r[0]>r[1]*5.05 || r[0]<r[1]*1.65) return 0;
        // Signed distance to the true routed centerline, not a square patch or a noise river.
        if(r[8]*r[6]<=0 || Math.abs(r[8])<.52*r[0])return 0;
        double q=r[0]/r[1];
        double valley=TerrainNoise.smooth(.20,.64,r[7])*TerrainNoise.smooth(.08,.47,Math.abs(r[6]));
        if(valley<=.0001)return 0;
        double coast=BiomeClimate.oceanWeight(seed,x,z);
        if(coast>.012 || (BiomeClimate.volcanicHighlandWeight(seed,x,z)>.28
                && WorldHeightField.geothermalBasinMask(seed,x,z)>.12))return 0;
        // Along-valley weathered patches; vary bar width and leave discontinuous remnants.
        double patch=TerrainNoise.sample(seed+71039L,x,z,325);
        double drift=.32*TerrainNoise.sample(seed+71041L,x,z,145)
                    +.18*TerrainNoise.sample(seed+71043L,x,z,78);
        double envelope=TerrainNoise.smooth(1.65,2.2,q)*(1-TerrainNoise.smooth(4.4,5.05,q));
        double low=TerrainNoise.smooth(3.6,7.8,rel)*(1-TerrainNoise.smooth(18,31,rel));
        double first=1-TerrainNoise.smooth(.12,.60,Math.abs(q-(2.65+drift)));
        double second=(1-TerrainNoise.smooth(.10,.51,Math.abs(q-(3.86+1.50*drift))))
                      *TerrainNoise.smooth(-.21,.34,patch);
        return valley*envelope*low*(.20+.80*Math.max(first,.80*second))
              *(.56+.44*TerrainNoise.smooth(-.44,.15,patch));
    }

    /** For generation-18 decoration only. Values represent intermittently damp
     * low banks, never standing water or a reason to clear existing trees. */
    public static double riparian(long seed,RegionMap region,int x,int z) {
        if(region.waterAt(x,z)>0)return 0;
        double h=region.heightAt(x,z);
        if(h<68||h>125 || (long)x*x+(long)z*z<1440L*1440L)return 0;
        double[] r=SAMPLE.get();
        if(!RiverNetwork.forSeed(seed).sampleFloodplain(x,z,r))return 0;
        return Math.clamp(1.6*profile(seed,x,z,h,r),0,1);
    }
}
