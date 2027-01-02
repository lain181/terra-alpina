package dev.terraalpina.terrain;

/** Gen29. A valley-aligned country with two lateral catchments. Distance
 * is measured to bent valley axes, NOT distance to spawn. There is no chosen
 * circle on which a biome must end. Underlying climate often continues out of
 * the catchment without any border at all. No regions/chunks are sampled. */
final class SpawnProvince {
    private SpawnProvince() {}
    private static final ThreadLocal<Field> LOCAL=ThreadLocal.withInitial(Field::new);
    private static final class Field {
        boolean bound;
        long seed;
        double ux,uz,tail,head,side,wing,root,width,bend0;
        final long[] xs=new long[512], zs=new long[512];
        final byte[] valid=new byte[512]; // bit 1 exact affinity; bit 2 exact weights
        final double[] affinity=new double[512];
        final double[][] weights=new double[4][512];
        int slot(double x,double z){
            long a=Double.doubleToRawLongBits(x),b=Double.doubleToRawLongBits(z);
            int h=(int)(a^(a>>>32))*0x85ebca6b^Integer.rotateLeft((int)(b^(b>>>32))*0xc2b2ae35,13);
            int i=((h^(h>>>16))*0x7feb352d)>>>23;
            if(xs[i]!=a||zs[i]!=b){xs[i]=a;zs[i]=b;valid[i]=0;}return i;
        }
        void bind(long s) {
            if(bound && seed==s)return;
            seed=s;bound=true;java.util.Arrays.fill(valid,(byte)0);
            GlacialValley v=GlacialValley.fromSeed(s);ux=v.ux();uz=v.uz();
            tail=480+680*u(1);head=1050+740*u(2);
            side=u(3)<.5?-1:1;wing=740+930*u(4);root=-140+530*u(5);
            width=710+200*u(6);bend0=TerrainNoise.sample1D(s+118301,0,1360);
        }
        double u(long salt){return TerrainNoise.unit(TerrainNoise.hash(seed+118300,salt,17));}
    }
    // Compact soft union. The envelope and first derivative agree at the join.
    private static double join(double a,double b){
        double k=.32,t=Math.max(k-Math.abs(a-b),0)/k;
        return Math.min(a,b)-.25*k*t*t;
    }
    private static double strand(double a,double b,double ax,double az,double bx,double bz,double width){
        double dx=bx-ax,dz=bz-az,t=Math.clamp(((a-ax)*dx+(b-az)*dz)/(dx*dx+dz*dz),0,1);
        double vx=a-(ax+t*dx),vz=b-(az+t*dz);
        return Math.sqrt(vx*vx+vz*vz)/width;
    }
    // The square is only an early-out enclosing the finite support, with a
    // generous margin even at both noise extrema. No field changes at this box.
    static double affinity(long seed,double x,double z){
        if(Math.abs(x)>5600||Math.abs(z)>5600)return 0;
        Field f=LOCAL.get();f.bind(seed);
        int i=f.slot(x,z);
        if((f.valid[i]&1)!=0)return f.affinity[i];
        double value=raw(f,seed,x,z);
        f.valid[i]|=1;return f.affinity[i]=value;
    }
    private static double raw(Field f,long seed,double x,double z){
        double along=x*f.ux+z*f.uz,cross=z*f.ux-x*f.uz;
        double bend=215*(TerrainNoise.sample1D(seed+118301,along,1360)-f.bend0);
        double low=TerrainNoise.sample(seed+118302,x,z,1180);
        double fine=TerrainNoise.sample(seed+118303,x,z,500);
        double b=cross-bend;
        double main=strand(along,b,-f.tail,0,f.head,0,f.width);
        double side=strand(along,b,f.root,0,f.root+495,f.side*f.wing,.75*f.width);
        double back=strand(along,b,-.5*f.tail,0,-f.tail-405,-f.side*660,.66*f.width);
        double q=join(join(main,side),back)-.19*low-.075*fine;
        return 1-TerrainNoise.smooth(.53,2.08,q);
    }
    static double lock(long seed,double x,double z,boolean modern){
        return modern?affinity(seed,x,z):BiomeClimate.spawnLock(x,z);
    }
    static void weights(long seed,double x,double z,double[] p,boolean modern){
        if(!modern){BiomeClimate.provinceWeights(seed,x,z,p);return;}
        Field f=LOCAL.get();f.bind(seed);int i=f.slot(x,z);
        if((f.valid[i]&2)!=0){for(int j=0;j<4;j++)p[j]=f.weights[j][i];return;}
        double a=affinity(seed,x,z);
        if(a==1){p[0]=1;p[1]=p[2]=p[3]=0;}else{
        // At zero influence use the identical climate competition from Gen28
        // outside the old artificially boosted ring. Mix PARTITIONS, not raw
        // scores: a narrow winner-takes-all band must not compress the foothills.
        BiomeClimate.scoreWeights(seed,x,z,0,p);
        if(a>0){p[0]+=a*(1-p[0]);for(int j=1;j<4;j++)p[j]*=1-a;}
        }
        for(int j=0;j<4;j++)f.weights[j][i]=p[j];f.valid[i]|=2;
    }
    private static final ThreadLocal<double[]> TMP=ThreadLocal.withInitial(()->new double[4]);
    static double weight(long seed,double x,double z,int index,boolean modern){
        double[] p=TMP.get();weights(seed,x,z,p,modern);return p[index];
    }
    /** Biome IDs are discrete. Hand the two palettes over in connected stands,
     * not on the same isocontour over hundreds of blocks. */
    static boolean alpineStand(long seed,int x,int z,double alpine,double grade,double crown){
        if(alpine>=.9)return true;if(alpine<=.12)return false;
        double land=.37*TerrainNoise.sample(seed+118311,x,z,335)
                  +.12*TerrainNoise.sample(seed+118312,x,z,119);
        return alpine>.51+land-.06*TerrainNoise.smooth(.22,.85,grade)+.035*Math.tanh(crown/7);
    }
}
