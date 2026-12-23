package dev.terraalpina.terrain;

/** Sheltered, low-gradient beach between two more resistant projecting headlands.
 * Classification uses the existing terrain, not a circular stamp at a coast-noise maximum.
 * General geomorphological model: US NPS, "Rocky Coast Landforms", pocket beaches.
 * No claim to simulate waves, transport sediment or assign substrate block IDs. */
final class SedimentaryCoast {
    static final int CELL=1536;
    private static final Bay NONE=new Bay(0,0,1,0,1,1,0);
    private final long seed;
    private final HeightField.Area original;
    private final CoastalTroughs troughs;
    private final RegionCache<Bay> sites;
    SedimentaryCoast(long seed,HeightField.Area original,CoastalTroughs troughs){
        this.seed=seed;this.original=original;this.troughs=troughs;sites=new RegionCache<>(192,this::site);
    }
    record Bay(double x,double z,double nx,double nz,double width,double retreat,double skew) {
        double bed(double px,double pz,double h){
            double dx=px-x,dz=pz-z,along=(-dx*nz+dz*nx)/width,sea=dx*nx+dz*nz;
            if(Math.abs(along)>=1 || sea>112 || sea< -retreat-45)return h;
            // Shores on either side are pinned. The retreating centre and inherited
            // grade form a shallow amphitheatre, not a drowned trough with a sill.
            double hollow=(1-along*along)*(1+.20*skew*along);
            double bench=64-(sea+retreat*hollow)/17.0;
            double mask=(1-TerrainNoise.smooth(.63,1,Math.abs(along)))
                       *(1-TerrainNoise.smooth(68,112,sea))
                       *TerrainNoise.smooth(-retreat-45,-retreat-15,sea)
                       *(1-TerrainNoise.smooth(74,83,h))*TerrainNoise.smooth(53,58,h);
            return Math.fma(mask,Math.min(h,Math.clamp(bench,56.5,72.0))-h,h);
        }
    }
    double bed(double x,double z,double h){
        if(x*x+z*z<3200.0*3200 )return h;
        int cx=Math.floorDiv((int)Math.floor(x),CELL),cz=Math.floorDiv((int)Math.floor(z),CELL);
        // All accepted pockets taper completely inside their owner cell.
        Bay b=sites.get(cx,cz);return b==NONE?h:b.bed(x,z,h);
    }
    Bay inspect(int cx,int cz){Bay b=sites.get(cx,cz);return b==NONE?null:b;}
    private double sea(double x,double z){return BiomeClimate.oceanWeight(seed,x,z);}
    private static double elev(HeightField f,double x,double z){return f.elevation((int)Math.round(x),(int)Math.round(z));}
    private Bay site(int cx,int cz){
        double x0=cx*(double)CELL,z0=cz*(double)CELL;long salt=TerrainNoise.hash(seed+37191L,cx,cz);
        if(TerrainNoise.unit(salt)<.25 || Math.hypot(x0+CELL*.5,z0+CELL*.5)<4000)return NONE;
        HeightField f=null;
        // Jittered candidates, entirely static across tiles and generation order.
        for(int i=0;i<25;i++){
            double x=x0+300+(i%5)*225+(TerrainNoise.unit(TerrainNoise.hash(salt,i,1))-.5)*100;
            double z=z0+300+(i/5)*225+(TerrainNoise.unit(TerrainNoise.hash(salt,i,2))-.5)*100;
            double sw=sea(x,z);if(sw<.18||sw>.62)continue;
            double nx=sea(x+120,z)-sea(x-120,z),nz=sea(x,z+120)-sea(x,z-120),norm=Math.hypot(nx,nz);
            if(norm<.08)continue;nx/=norm;nz/=norm;
            if(sea(x+nx*510,z+nz*510)<.72 || sea(x+nx*740,z+nz*740)<.72)continue;
            // Don't change a known estuary or the floor/shoulder of a glacial inlet.
            if(troughs.inlet(x,z)>.001)continue;
            double[] v=new double[6];RiverNetwork.forSeed(seed).sample(x,z,v);
            if(v[0]<8*v[1]+160)continue;
            if(f==null)f=original.forArea((int)x0-1024,(int)z0-1024,(int)x0+CELL+1024,(int)z0+CELL+1024);
            // First actual dry-to-wet crossing, verified through a contiguous offshore
            // transect rather than assuming every cell with sea-level water is marine.
            double lo=-180,hi=180;
            if(elev(f,x+nx*lo,z+nz*lo)<65 || elev(f,x+nx*hi,z+nz*hi)>61.8)continue;
            for(int j=0;j<7;j++){double m=(lo+hi)*.5;if(elev(f,x+nx*m,z+nz*m)>=64)lo=m;else hi=m;}
            double bx=x+nx*hi,bz=z+nz*hi;
            double guard=Math.min(Math.min(bx-x0,x0+CELL-bx),Math.min(bz-z0,z0+CELL-bz));
            if(guard<285 || Math.hypot(bx,bz)<3700 || troughs.inlet(bx,bz)>.001)continue;
            double half=160+55*TerrainNoise.unit(TerrainNoise.hash(salt,i,3));
            double inner=elev(f,bx-95*nx,bz-95*nz);
            if(inner<65.5||inner>77.5)continue;
            boolean marine=true;for(int d=20;d<=600;d+=20){
                if(elev(f,bx+nx*d,bz+nz*d)>63.3){marine=false;break;}
            }
            if(!marine||sea(bx+nx*600,bz+nz*600)<.72)continue;
            // Positive relief on both sides of the actual swash line. Open straight
            // beaches, barriers fronting lagoons and uniform shelves do not qualify.
            double left=elev(f,bx-nz*half,bz+nx*half),right=elev(f,bx+nz*half,bz-nx*half);
            if(Math.min(left,right)<65.0 || Math.max(left,right)<67.0)continue;
            for(int side=-1;side<=1;side++){
                double px=bx-side*nz*half*.72-45*nx,pz=bz+side*nx*half*.72-45*nz;
                RiverNetwork.forSeed(seed).sample(px,pz,v);
                if(v[0]<8*v[1]+135||troughs.inlet(px,pz)>.001){marine=false;break;}
                if(elev(f,px-85*nx,pz-85*nz)<64.5){marine=false;break;}
            }
            if(marine)return new Bay(bx,bz,nx,nz,half,52+28*TerrainNoise.unit(TerrainNoise.hash(salt,i,4)),
                Math.clamp((left-right)/9,-1,1));
        }
        return NONE;
    }
}
