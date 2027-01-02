package dev.terraalpina.terrain;

/** Inland counterpart of the Atlantic heath and volcanic provinces.
 * Geography is world-space; no circular region, spawn-distance or biome edge cutoff.
 * The old watershed, coastal geomorphology and thermal basins own their existing beds.
 * This opt-in gen20 pass distributes moderate, rounded inland forest ridges and shoulders
 * exclusively over the dry terrain outside those supports. */
final class MaritimeMountains {
    private static final int WATER_REACH = 256;
    private static final long SALT = 78300L;
    private static final int TILE=128;
    private final long seed;
    private final boolean catchment;
    private final int spacing,tileNodes;
    private final RegionCache<byte[]> routedSupport;
    MaritimeMountains(long seed,int spacing,int cacheRegions) {
        this(seed,spacing,cacheRegions,false);
    }
    MaritimeMountains(long seed,int spacing,int cacheRegions,boolean catchment){
        this.catchment=catchment;
        this.seed=seed;
        this.spacing=spacing;
        this.tileNodes=TILE/spacing;
        // Exact immutable world-grid flags only (not the resulting RegionMap
        // or any region-dependent raster). Adjacent enlarged stencils overlap
        // substantially; reuse these flags at identical integer coordinates.
        this.routedSupport=new RegionCache<>(Math.clamp(cacheRegions*24,256,2048),this::supportTile);
    }

    private byte[] supportTile(int tx,int tz) {
        byte[] mask=new byte[tileNodes*tileNodes];
        for(int j=0;j<tileNodes;j++)for(int i=0;i<tileNodes;i++) {
            int x=tx*TILE+i*spacing,z=tz*TILE+j*spacing;
            boolean wet=BiomeClimate.oceanWeight(seed,x,z)>.001
                || WorldHeightField.riverWaterLevelAt(seed,x,z)>0;
            if(!wet && BiomeClimate.volcanicHighlandWeight(seed,x,z)>.45)
                wet=WorldHeightField.geothermalBasinMask(seed,x,z)>.16;
            if(wet)mask[j*tileNodes+i]=1;
        }
        return mask;
    }

    /** Fraction of equivalent climatic land moving away from the coastal habitat.
     * Continentalness is the same warped, continuous field used by the ocean.
     * The broad weather perturbation gives different inland reaches along headlands
     * and deep glens without creating another province-scale ring. */
    static double inland(long seed,double x,double z) {
        return inland(seed,x,z,false);
    }
    static double inland(long seed,double x,double z,boolean modern){
        double c=BiomeClimate.continentalness(seed,x,z);
        double weather=.062*TerrainNoise.sample(seed+SALT+1,x,z,2300)
                      +.027*TerrainNoise.sample(seed+SALT+2,x,z,780);
        double coast=TerrainNoise.smooth(.085,.325,c+weather);
        return coast*(1-SpawnProvince.lock(seed,x,z,modern));
    }

    static double strength(long seed,double x,double z,double[] p) {
        return strength(seed,x,z,p,false);
    }
    static double strength(long seed,double x,double z,double[] p,boolean modern){
        double total=p[1]+p[3];
        if(total<.001)return 0;
        double f=inland(seed,x,z,modern);
        if(f<=.001)return 0;
        // Sulfur fields and rare volcanic cores remain recognizable inland.
        double thermal=p[3]>.12 ? WorldHeightField.geothermalBasinMask(seed,x,z) : 0;
        double thermalRetain=1-TerrainNoise.smooth(.06,.27,thermal);
        double ancientVolcano=TerrainNoise.smooth(.48,.78,TerrainNoise.sample(seed+SALT+3,x,z,1500));
        return f*(p[1]+p[3]*thermalRetain*(1-.88*ancientVolcano));
    }

    /** Reallocate only the converted mass, keeping partition-of-unity. No new
     * biome or climate class. The existing boreal ecology grows pine/spruce
     * and forest understory while the old exposed profiles retain rock. */
    static void ecology(long seed,double x,double z,double conversion,double[] p) {
        ecology(seed,x,z,conversion,p,false);
    }
    static void ecology(long seed,double x,double z,double conversion,double[] p,boolean modern){
        double s=p[1],v=p[3],total=s+v;
        if(total<=1e-8||conversion<=0)return;
        // strength's thermal protection belongs to the volcanic portion.
        double movedS=Math.min(s,inland(seed,x,z,modern)*s);
        movedS=Math.min(conversion,movedS);
        double movedV=Math.min(v,Math.max(0,conversion-movedS));
        p[1]-=movedS;p[3]-=movedV;p[2]+=movedS+movedV;
    }

    /** Broad curved strike and secondary spurs. Compress extreme inherited
     * peaks at an increasing rate, rather than clipping to a flat snowline. */
    double mountain(long x,long z,double old) {
        double warpX=x+105*TerrainNoise.sample(seed+SALT+10,x,z,620);
        double warpZ=z+105*TerrainNoise.sample(seed+SALT+11,x,z,730);
        double angle=1.5*TerrainNoise.sample(seed+SALT+12,x,z,2800);
        double cs=Math.cos(angle),sn=Math.sin(angle);
        // Rotate the individual sampling frame (not the world coordinate about
        // origin): coherent curvature comes from warped x/z, with a fixed strike.
        double along=.86*warpX+.51*warpZ;
        double across=-.51*warpX+.86*warpZ;
        double bend=85*sn+32*cs;
        double spine = TerrainNoise.sample(seed+SALT+13,along+bend,(across-bend)*1.80,720);
        double branch= TerrainNoise.sample(seed+SALT+14,(along+bend)*.86,across-bend,310);
        double ridge=1-Math.sqrt(spine*spine+.036);
        double spur=1-Math.sqrt(branch*branch+.052);
        double shoulder=TerrainNoise.smooth(-.52,.62,TerrainNoise.sample(seed+SALT+15,warpX,warpZ,1150));
        double ridgeRelief=12+108*ridge*ridge*(.28+.72*shoulder)+24*spur*spur;
        double raw=74+.83*Math.max(0,old-74)+ridgeRelief;
        if(raw>185) {
            double q=raw-185;
            raw=185+q/(1+q/122);
        }
        // Subtle shorter lithic ribbing on inherited medium and high ground.
        raw += TerrainNoise.smooth(128,194,raw)*5*
            TerrainNoise.sample(seed+SALT+16,along,across*1.55,110);
        return Math.max(70,raw);
    }

    private float[] waterDistance(RegionalHydrology hydrology,int x0,int z0,int spacing,int size) {
        int pad=(WATER_REACH+spacing-1)/spacing;
        int n=size+2*pad;
        short[] lakes=new short[n*n];
        hydrology.carveLakes(x0-pad*spacing,z0-pad*spacing,spacing,n,new float[n*n],lakes);
        float[] d=new float[n*n];
        int startX=x0-pad*spacing,startZ=z0-pad*spacing;
        int tx0=Math.floorDiv(startX,TILE),tz0=Math.floorDiv(startZ,TILE);
        int tx1=Math.floorDiv(startX+(n-1)*spacing,TILE),tz1=Math.floorDiv(startZ+(n-1)*spacing,TILE);
        for(int tz=tz0;tz<=tz1;tz++)for(int tx=tx0;tx<=tx1;tx++){
            byte[] mask=routedSupport.get(tx,tz);
            int i0=(tx*TILE-startX)/spacing,j0=(tz*TILE-startZ)/spacing;
            for(int j=Math.max(0,j0);j<Math.min(n,j0+tileNodes);j++)
                for(int i=Math.max(0,i0);i<Math.min(n,i0+tileNodes);i++) {
                    int k=j*n+i;
                    d[k]=lakes[k]!=0||mask[(j-j0)*tileNodes+i-i0]!=0?0:WATER_REACH;
                }
        }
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

    /** Protect even the dry corners of a wet bilinear cell, plus one additional
     * node for the detail classifier's height stencil. This uses the fixed halo,
     * not the width of the owning tile. */
    private static boolean wetSupport(short[] water,int size,int x,int z) {
        for(int j=Math.max(0,z-2);j<=Math.min(size-1,z+2);j++)
            for(int i=Math.max(0,x-2);i<=Math.min(size-1,x+2);i++)
                if(water[j*size+i]!=0)return true;
        return false;
    }

    float[] apply(RegionalHydrology hydrology,MountainFoothills foothills,int x0,int z0,int spacing,int size,float[] ground,short[] water) {
        float[] mask=new float[size*size];double[] p=new double[4];
        boolean any=false;
        for(int j=0;j<size;j++)for(int i=0;i<size;i++) {
            int n=j*size+i, x=x0+i*spacing,z=z0+j*spacing;
            if(ground[n]<=65||wetSupport(water,size,i,j))continue;
            SpawnProvince.weights(seed,x,z,p,catchment);
            double f=strength(seed,x,z,p,catchment);
            // Respect the pre-existing gen19 ridge-following foothill envelope.
            // Use its existing terrain-weighted transition, not a new radius or ring.
            if(foothills!=null)f*=1-foothills.retention(x,z)*TerrainNoise.smooth(120,180,ground[n]);
            if(f<=.001)continue;
            mask[n]=(float)f;any=true;
        }
        if(!any)return mask;
        float[] distance=waterDistance(hydrology,x0,z0,spacing,size);
        for(int j=0;j<size;j++)for(int i=0;i<size;i++) {
            int n=j*size+i;
            if(mask[n]<=0)continue;
            double free=Math.max(0,distance[n]/1.083-3*spacing);
            double release=TerrainNoise.smooth(0,64,free);
            double f=mask[n]*release;
            mask[n]=(float)f;
            if(f<=.000001)continue;
            // Keep the new dry slope below .78 blocks per horizontal block
            // of available clearance. Original terrain stays at every wet node.
            double desired=f*(mountain(x0+(long)i*spacing,z0+(long)j*spacing,ground[n])-ground[n]);
            double cap=.78*free*release;
            ground[n]=(float)Math.max(65,ground[n]+Math.copySign(Math.min(Math.abs(desired),cap),desired));
        }
        return mask;
    }
}
