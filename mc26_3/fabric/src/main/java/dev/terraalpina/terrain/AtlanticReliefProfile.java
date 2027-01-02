package dev.terraalpina.terrain;

/** Atlantic hill country is not miniature Alpine terrain. Gen24 preserves the
 * inherited ridge axes, valleys, lake/river stages and coastline. It broadens
 * middle shoulders with a monotone height curve, and eases the highest
 * inherited profiles. Distinctive, elongated, broken strata are a bounded
 * subsidiary relief; they do not form a ring or a new mound at a cell border. */
public final class AtlanticReliefProfile {
    private static final long SALT=81700L;
    private static final int GRID=64;
    private AtlanticReliefProfile() {}

    // Physical region geography, not the reallocated vegetation cover. The
    // former Atlantic land converted into inland forest remains part of its
    // mountain system. Pure Alpine territory and boreal lowlands stay exact.
    static double geography(long seed,double x,double z,double[] p) {
        return geography(seed,x,z,p,false);
    }
    static double geography(long seed,double x,double z,double[] p,boolean modern){
        SpawnProvince.weights(seed,x,z,p,modern);
        double atlantic=TerrainNoise.smooth(.43,.88,p[1]+p[3]);
        if(atlantic<=0)return 0;
        double volcanic=p[3]>.35?WorldHeightField.geothermalBasinMask(seed,x,z):0;
        return atlantic*(1-SpawnProvince.lock(seed,x,z,modern))*
            (1-TerrainNoise.smooth(.025,.16,volcanic));
    }

    /** Fixed world-oriented samples. No per-region random seed or recentering.
     * Coarse interpolation avoids repeatedly recomputing the same climate on
     * every block or letting tiny geographic changes create rock confetti. */
    static final class Field {
        private final int x0,z0,width;
        private final float[] weights;
        Field(long seed,int left,int top,int right,int bottom) {
            this(seed,left,top,right,bottom,false);
        }
        Field(long seed,int left,int top,int right,int bottom,boolean modern){
            x0=Math.floorDiv(left,GRID)*GRID;z0=Math.floorDiv(top,GRID)*GRID;
            width=Math.max((right-x0)/GRID+2,(bottom-z0)/GRID+2);
            weights=new float[width*width];double[] p=new double[4];
            for(int j=0;j<width;j++)for(int i=0;i<width;i++)
                weights[j*width+i]=(float)geography(seed,x0+i*GRID,z0+j*GRID,p,modern);
        }
        double at(double x,double z) {
            double px=(x-x0)/GRID,pz=(z-z0)/GRID;
            int ix=Math.clamp((long)Math.floor(px),0,width-2),iz=Math.clamp((long)Math.floor(pz),0,width-2);
            double fx=Math.clamp(px-ix,0,1),fz=Math.clamp(pz-iz,0,1);
            int k=iz*width+ix;
            return TerrainNoise.lerp(TerrainNoise.lerp(weights[k],weights[k+1],fx),
                TerrainNoise.lerp(weights[k+width],weights[k+width+1],fx),fz);
        }
    }

    /** Exact squared clearance from the inherited headwater raster. The
     * previous per-column 25x25 probe becomes a single immutable indexed read.
     * Same clipped overlay, same radius and integer distance, no approximated
     * river geometry. */
    static final class RouteGuard {
        private final int x0,z0,w,h;
        private final byte[] nearest;
        RouteGuard(MountainHeadwaters.Overlay source) {
            x0=source.minX-12;z0=source.minZ-12;
            w=source.maxX-source.minX+25;h=source.maxZ-source.minZ+25;
            nearest=new byte[w*h];java.util.Arrays.fill(nearest,(byte)144);
            for(int j=source.minZ;j<=source.maxZ;j++)for(int i=source.minX;i<=source.maxX;i++) {
                if(source.get(i,j)==null)continue;
                int x=i-x0,z=j-z0;
                for(int dz=-12;dz<=12;dz++)for(int dx=-12;dx<=12;dx++){
                    int q=dx*dx+dz*dz;if(q>=144)continue;
                    int at=(z+dz)*w+x+dx;
                    if(q<Byte.toUnsignedInt(nearest[at]))nearest[at]=(byte)q;
                }
            }
        }
        double at(int x,int z) {
            int i=x-x0,j=z-z0;
            if(i<0||j<0||i>=w||j>=h)return 1;
            return TerrainNoise.smooth(9,144,Byte.toUnsignedInt(nearest[j*w+i]));
        }
    }

    /** Per-thread exact column terms; preserve floating arithmetic order when
     * varying y down a rock face. This avoids repeating five coordinate-only
     * noise evaluations for every subsurface block. */
    private static final ThreadLocal<RibCache> RIB_CACHE=ThreadLocal.withInitial(RibCache::new);
    private static final class RibCache {
        final static int N=4096;
        final boolean[] valid=new boolean[N];
        final long[] seeds=new long[N],xs=new long[N],zs=new long[N];
        final double[] strike=new double[N],aTerm=new double[N],n4=new double[N],n5=new double[N];
        int slot(long seed,double x,double z) {
            long xx=Double.doubleToLongBits(x),zz=Double.doubleToLongBits(z);
            int k=Double.hashCode(x)*0x9e3779b9^Integer.rotateLeft(Double.hashCode(z)*0x85ebca6b,13)^(int)seed;
            k=(k^(k>>>16))&(N-1);
            if(!valid[k]||seeds[k]!=seed||xs[k]!=xx||zs[k]!=zz) {
                double bend=24*TerrainNoise.sample(seed+SALT+1,x,z,310);
                double a=.90*x+.435*z,b=-.435*x+.90*z;
                double discontinuity=.65*TerrainNoise.sample(seed+SALT+2,a+bend,(b-bend)*2.1,220)
                                     +.35*TerrainNoise.sample(seed+SALT+3,a,(b-bend)*1.6,63);
                strike[k]=TerrainNoise.smooth(-.32,.30,discontinuity);
                aTerm[k]=.034*a;
                n4[k]=16*TerrainNoise.sample(seed+SALT+4,x,z,180);
                n5[k]=5*TerrainNoise.sample(seed+SALT+5,x,z,38);
                valid[k]=true;seeds[k]=seed;xs[k]=xx;zs[k]=zz;
            }
            return k;
        }
    }

    /** Main height transfer is strictly increasing for every fixed blend.
     * Low floors below 116 remain geometrically unchanged; shoulder gain and
     * upper compression have bounded first derivatives, with no hard cap. */
    static double broad(double h) {
        return 15*TerrainNoise.smooth(116,166,h)*(1-TerrainNoise.smooth(175,255,h))
            -22*TerrainNoise.smooth(235,365,h);
    }

    /** Curved fracture line/stratigraphic exposure. Anisotropy follows the
     * same world-scale strike through many adjoining hills; local fields
     * interrupt individual ledges rather than creating smooth circular rims. */
    public static double ribs(long seed,double x,double z,double h) {
        RibCache cache=RIB_CACHE.get();int k=cache.slot(seed,x,z);
        double phase=h+cache.aTerm[k]+cache.n4[k]+cache.n5[k];
        double band=Math.cos(phase*.203);
        double rib=TerrainNoise.smooth(.24,.83,band);
        return cache.strike[k]*rib;
    }

    static double correction(long seed,double x,double z,double h,double weight) {
        if(h<=116||weight<=.00001)return 0;
        double alpineRib=1.35*(2*ribs(seed,x,z,h)-1)*
            TerrainNoise.smooth(120,156,h)*(1-TerrainNoise.smooth(370,420,h));
        return weight*(broad(h)+alpineRib);
    }

    /** Coherent lower glen woodland clusters. Sparse moor, sheltered groves,
     * and sunny grass breaks vary over a few hundred blocks, not one-column
     * coin flips. Slope, tree line and shore protections still gate placement. */
    public static double woodland(long seed,int x,int z,double h,double slope,double curvature,double snow,double sea) {
        double bend=35*TerrainNoise.sample(seed+SALT+10,x,z,340);
        double a=.90*x+.435*z, b=-.435*x+.90*z;
        double stand=.70*TerrainNoise.sample(seed+SALT+11,a+bend,(b-bend)*1.7,310)
                     +.30*TerrainNoise.sample(seed+SALT+12,x,z,102);
        double hollow=Math.clamp(-curvature*.11,-.2,.22);
        double shelter=stand+hollow+.17*BiomeClimate.moisture(seed,x,z);
        return TerrainNoise.smooth(-.08,.46,shelter)
            *(1-TerrainNoise.smooth(.34,.71,slope))
            *(1-TerrainNoise.smooth(snow-88,snow-37,h))
            *(1-.72*TerrainNoise.smooth(.08,.50,sea));
    }
}
