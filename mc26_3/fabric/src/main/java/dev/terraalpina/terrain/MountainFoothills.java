package dev.terraalpina.terrain;

/** A smoothly tapering starter massif. The old climate winner is deliberately not
 * used as a geometric cutter: retain the existing mountains and follow their
 * actual continuation, feeding the normal erosion engine rather than inventing
 * a circular skirt or flattening them after erosion. */
final class MountainFoothills {
    static final int INNER = 1650;
    static final int OUTER_REACH = 3550;
    private static final int SHORE_REACH = 640;
    private final long seed;
    private final GlacialValley valley;

    MountainFoothills(long seed) {
        this.seed=seed;
        this.valley=GlacialValley.fromSeed(seed);
    }

    /** Broad natural transition length, extending farther along the main
     * landscape and varying from ridge to ridge with seed-stable low-frequency
     * fields. The mask alone contains no hills, peaks or additional noise relief. */
    double retention(double x,double z) {
        double r2=x*x+z*z;
        if(r2<=INNER*(double)INNER)return 1;
        if(r2>=OUTER_REACH*(double)OUTER_REACH)return 0;
        double r=Math.sqrt(r2);
        double along=valley.along(x,z)/r;
        double directional=.5+.5*along*along;
        double warp=TerrainNoise.sample(seed+78144,x,z,1550);
        double lobe=TerrainNoise.sample(seed+78147,x,z,690);
        double width=1280+510*directional+330*warp+140*lobe;
        width=Math.clamp(width,900,OUTER_REACH-INNER);
        return 1-TerrainNoise.smooth(0,1,(r-INNER)/width);
    }

    void terrainWeights(double x,double z,double[] p) {
        BiomeClimate.provinceWeights(seed,x,z,p);
        if(p[0]>.99999999)return;
        double h=retention(x,z);
        p[0]+=h*(1-p[0]);
        for(int i=1;i<4;i++)p[i]*=1-h;
    }

    /** Only regions whose erosion stencil overlaps the modified annulus need a
     * second relief solve. The center and distant wilderness stay bit exact. */
    static boolean affects(int x,int z,int spacing,int size) {
        int pad=19*spacing;
        double x0=x-pad,z0=z-pad,x1=x+(size-1)*spacing+pad,z1=z+(size-1)*spacing+pad;
        double nearX=Math.max(x0,Math.max(0,-x1)),nearZ=Math.max(z0,Math.max(0,-z1));
        double farX=Math.max(Math.abs(x0),Math.abs(x1)),farZ=Math.max(Math.abs(z0),Math.abs(z1));
        return nearX*nearX+nearZ*nearZ<OUTER_REACH*(double)OUTER_REACH
            && farX*farX+farZ*farZ>BiomeClimate.SPAWN_CORE_RADIUS*BiomeClimate.SPAWN_CORE_RADIUS;
    }

    /** Obtain a conservative, world-grid water support, not a local wet/no-wet
     * switch. Cached original lake rasters are copied into an enlarged stencil.
     * Routed channels and hydrothermal basins are included even if a particular
     * column ended dry in the original solve, preserving their entire banks.
     * The stencil is enlarged by a fixed physical reach, so distances cannot
     * depend on which RegionMap owns the same world coordinate. */
    float[] distanceToWater(RegionalHydrology hydrology,int x0,int z0,int spacing,int size,short[] exact) {
        int pad=(SHORE_REACH+spacing-1)/spacing;
        int n=size+2*pad;
        short[] lakes=new short[n*n];
        hydrology.carveLakes(x0-pad*spacing,z0-pad*spacing,spacing,n,new float[n*n],lakes);
        float[] d=new float[n*n];
        for(int j=0;j<n;j++)for(int i=0;i<n;i++) {
            int k=j*n+i;
            int x=x0+(i-pad)*spacing,z=z0+(j-pad)*spacing;
            boolean wet=lakes[k]!=0;
            if(!wet && i>=pad && j>=pad && i<pad+size && j<pad+size)
                wet=exact[(j-pad)*size+i-pad]!=0;
            if(!wet) {
                wet=BiomeClimate.oceanWeight(seed,x,z)>0.001
                    || WorldHeightField.riverWaterLevelAt(seed,x,z)>0
                    || (BiomeClimate.volcanicHighlandWeight(seed,x,z)>.45
                        && WorldHeightField.geothermalBasinMask(seed,x,z)>.16
                        && WorldHeightField.riverValleyMask(seed,x,z)<=.001);
            }
            d[k]=wet?0:SHORE_REACH;
        }
        // Octile distance on the fixed lattice. Conservative division of the
        // diagonal distance caps the envelope derivative in every bearing.
        float diag=1.41421356f*spacing;
        for(int j=0;j<n;j++)for(int i=0;i<n;i++) {
            int k=j*n+i;float best=d[k];
            if(i>0)best=Math.min(best,d[k-1]+spacing);
            if(j>0) {
                best=Math.min(best,d[k-n]+spacing);
                if(i>0)best=Math.min(best,d[k-n-1]+diag);
                if(i+1<n)best=Math.min(best,d[k-n+1]+diag);
            }
            d[k]=best;
        }
        for(int j=n-1;j>=0;j--)for(int i=n-1;i>=0;i--) {
            int k=j*n+i;float best=d[k];
            if(i+1<n)best=Math.min(best,d[k+1]+spacing);
            if(j+1<n) {
                best=Math.min(best,d[k+n]+spacing);
                if(i>0)best=Math.min(best,d[k+n-1]+diag);
                if(i+1<n)best=Math.min(best,d[k+n+1]+diag);
            }
            d[k]=best;
        }
        float[] crop=new float[size*size];
        for(int j=0;j<size;j++)System.arraycopy(d,(j+pad)*n+pad,crop,j*size,size);
        return crop;
    }

    /** Apply the difference of the two eroded height fields to established dry
     * land only. Do not copy the candidate eroded field over the lake/river
     * raster. The change is bounded by a long-run slope envelope near water,
     * so a 300-block foothill cannot appear immediately beside a 2-node guard.
     * This is continuous up to the unchanged wet support and leaves the
     * source-lake and thermal pools intact. */
    void apply(RegionalHydrology hydrology,int x0,int z0,int spacing,int size,float[] oldRelief,float[] newRelief,float[] ground,short[] water) {
        float[] distance=distanceToWater(hydrology,x0,z0,spacing,size,water);
        for(int j=0;j<size;j++) for(int i=0;i<size;i++) {
            int n=j*size+i;
            double change=newRelief[n]-oldRelief[n];
            if(Math.abs(change)<.00001 || ground[n]<65 || water[n]!=0)continue;
            double free=Math.max(0,distance[n]/1.083-3*spacing);
            if(free<=0)continue;
            // Smooth release over the first 48 blocks, then at most .95
            // vertical blocks of additional correction per horizontal block.
            double cap=.95*free*TerrainNoise.smooth(0,48,free);
            double bounded=Math.copySign(Math.min(Math.abs(change),cap),change);
            ground[n]=(float)Math.max(65,ground[n]+bounded);
        }
    }
}
