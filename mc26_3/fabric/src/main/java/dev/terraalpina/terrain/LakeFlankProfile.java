package dev.terraalpina.terrain;

/** A bounded dry-land relief adjustment around broad inland lake bodies.
 * Sources use the canonical inherited water raster, not region-local distance
 * or random stamps. The distance is world-aligned, tapering over hundreds of
 * blocks. Water-bearing cells, marine floor and actual headwater paths are
 * handled by the enclosing RegionMap without changing inherited hydrology. */
final class LakeFlankProfile {
    private static final int GRID=16, RANGE=448, MARGIN=32;
    interface Raster { RegionMap at(int x,int z); }
    private LakeFlankProfile() {}
    static final class Field {
        final int x0,z0,w;
        final float[] strength,level;
        Field(long seed,int rx,int rz,Raster raster) {
            x0=rx*512-MARGIN;z0=rz*512-MARGIN;w=(512+2*MARGIN)/GRID+1;
            strength=new float[w*w];level=new float[w*w];
            // Every owner uses identical globally aligned samples; the complete
            // kernel support is available even for a query in a shared halo.
            int r=RANGE/GRID, pad=r+1, n=w+2*pad;
            short[] water=new short[n*n];
            for(int j=0;j<n;j++)for(int i=0;i<n;i++) {
                int x=x0+(i-pad)*GRID,z=z0+(j-pad)*GRID;
                RegionMap a=raster.at(x,z);int stage=a.waterAt(x,z);
                if(stage>BiomeClimate.SEA_LEVEL && a.lakeRasterHeight(x,z)<stage-1)
                    water[j*n+i]=(short)stage;
            }
            // A cross of same-stage water 32 blocks wide, plus a wet centre,
            // distinguishes a body of water from a normal narrow graded river.
            for(int j=1;j<n-1;j++)for(int i=1;i<n-1;i++) {
                int a=j*n+i,stage=water[a];
                if(stage==0||water[a-1]!=stage||water[a+1]!=stage||water[a-n]!=stage||water[a+n]!=stage)continue;
                int sx=i-pad,sz=j-pad;
                int wx=x0+sx*GRID,wz=z0+sz*GRID;
                // Custom river and thermal basins use a different physical
                // model; they must never be treated as lake shore sources.
                if(WorldHeightField.riverValleyMask(seed,wx,wz)>.02 ||
                   BiomeClimate.volcanicHighlandWeight(seed,wx,wz)>.22)continue;
                for(int z=Math.max(0,sz-r);z<=Math.min(w-1,sz+r);z++)for(int x=Math.max(0,sx-r);x<=Math.min(w-1,sx+r);x++) {
                    int d=(x-sx)*(x-sx)+(z-sz)*(z-sz);if(d>=r*r)continue;
                    float s=(float)(1-TerrainNoise.smooth(80.0*80.0,RANGE*(double)RANGE,d*(double)GRID*GRID));
                    int k=z*w+x;
                    if(s>strength[k]) {strength[k]=s;level[k]=AlpineReliefProfile.stage(stage)*s;}
                }
            }
        }
        private double interp(float[] a,double px,double pz) {
            int i=Math.clamp((long)Math.floor(px),0,w-2),j=Math.clamp((long)Math.floor(pz),0,w-2);
            double fx=Math.clamp(px-i,0,1),fz=Math.clamp(pz-j,0,1);int k=j*w+i;
            return TerrainNoise.lerp(TerrainNoise.lerp(a[k],a[k+1],fx),TerrainNoise.lerp(a[k+w],a[k+w+1],fx),fz);
        }
        double correction(double x,double z,double h) {
            double px=(x-x0)/GRID,pz=(z-z0)/GRID,s=interp(strength,px,pz);
            if(s<=0.00001)return 0;
            double excess=h-interp(level,px,pz)/s;
            // C1 soft entry and bounded cut, derivative never steeper than
            // inherited with a fixed local lake stage. Max ~14 blocks, no
            // artificial terrace, and elevated rocky ridges retain detail.
            if(excess<=2)return 0;
            double e=excess-2;
            double cut=14.0*(1-Math.exp(-e/72.0))*TerrainNoise.smooth(0,8,e);
            return -s*cut;
        }
    }
}
