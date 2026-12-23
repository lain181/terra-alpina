package dev.terraalpina.terrain;

import java.lang.ref.WeakReference;

/** Short, discontinuous material lenses on the existing final swash line. No surfaces,
 * levels, biome queries, chunk loads or generated blocks are written here. */
public final class MarinePocketFrame {
    private static final int SEA=BiomeClimate.SEA_LEVEL, CELL=24;
    private static final int[] OFFSHORE_DISTANCES={7,16,30,54,94,152,232,344};
    private static final Frame NONE=new Frame(0,0,0,0,0);
    private record Frame(int kind,double tx,double tz,double length,double width) {}
    private static final class Cache {
        WeakReference<TerrainGenerator> owner=new WeakReference<>(null);
        long[] keys=new long[512]; Frame[] frames=new Frame[512];
        final double[] river=new double[6];
    }
    private static final ThreadLocal<Cache> CACHE=ThreadLocal.withInitial(Cache::new);
    private MarinePocketFrame(){}
    private static boolean wet(TerrainGenerator t,int x,int z){
        var r=t.regionAt(x,z);return r.waterAt(x,z)==SEA && r.heightAt(x,z)<SEA;
    }
    private static double h(TerrainGenerator t,int x,int z){return t.regionAt(x,z).heightAt(x,z);}
    private static int plus(double a){return (int)Math.round(a);}
    static boolean offshore(TerrainGenerator t,long seed,int x,int z,double nx,double nz){
        // A short closed pond may have the sea-level stage too. Demand immersed transects
        // through open coast and the same connectivity rule as surface biome selection.
        int lastX=x,lastZ=z;
        for(int d:OFFSHORE_DISTANCES){
            lastX=plus(x+d*nx);lastZ=plus(z+d*nz);
            if(!wet(t,lastX,lastZ))return false;
        }
        return BiomeClimate.oceanWeight(seed,lastX,lastZ)>.55 && CoastalHabitat.marine(t,lastX,lastZ);
    }
    private static int pos(long s,int c,int k){return c*CELL+4+(int)Long.remainderUnsigned(s>>>k,16);}
    private static Frame get(TerrainGenerator t,long s,int i,int j,int x,int z,Cache c){
        long key=((long)i<<32)|(j&0xffffffffL);int k=((i*0x9e3779b9)^Integer.rotateLeft(j*0x85ebca6b,13))>>>23;
        if(c.frames[k]!=null && c.keys[k]==key)return c.frames[k];
        double y=h(t,x,z); Frame f=NONE;
        if(y>=SEA-.3 && y<=SEA+3.9 && BiomeClimate.oceanWeight(s,x,z)>.105){
            // The stencil is centred on the physical candidate and sampled via its real owner.
            double gx=h(t,x-12,z)-h(t,x+12,z), gz=h(t,x,z-12)-h(t,x,z+12),g=Math.hypot(gx,gz);
            if(g>.55){
                double nx=gx/g,nz=gz/g;int qx=x,qz=z;boolean onWater=false;
                for(int d=0;d<=28;d+=3){qx=plus(x+d*nx);qz=plus(z+d*nz);if(wet(t,qx,qz)){onWater=true;break;}}
                if(onWater && offshore(t,s,qx,qz,nx,nz)){
                    RiverNetwork.forSeed(s).sample(x,z,c.river);
                    if(c.river[0]>4*c.river[1]+48 && c.river[3]<.02){
                        var b=t.coastalPocketAt(x,z);
                        boolean pocket=b!=null && Math.abs((x-b.x())*(-b.nz())+(z-b.z())*b.nx())<.86*b.width()
                            && Math.abs((x-b.x())*b.nx()+(z-b.z())*b.nz())<b.retreat()+40
                            && nx*b.nx()+nz*b.nz()>.38;
                        double back=h(t,plus(x-48*nx),plus(z-48*nz))-SEA;
                        // Sheltered sedimentary pockets and exposed rock are incompatible facies.
                        boolean soft=pocket && g<7.5 && back<13.0;
                        boolean hard=!pocket && back>4 && g<18 && t.inletAt(x,z)<.06;
                        if(soft||hard){
                            long hash=TerrainNoise.hash(s+82931L,i,j);double u=TerrainNoise.unit(hash);
                            double tx=-nz,tz=nx;
                            if(hard){double angle=((hash&1)==0?1:-1)*(.13+.33*u);
                                tx=-nz*Math.cos(angle)+nx*Math.sin(angle);tz=nx*Math.cos(angle)+nz*Math.sin(angle);}
                            f=new Frame(soft?2:1,tx,tz,soft?5+9*u:3+6*u,
                                soft?1.7+.9*u:.58+.45*u);
                        }
                    }
                }
            }
        }
        c.keys[k]=key;c.frames[k]=f;return f;
    }
    /** 0=unmodified, 1=joint on exposed platform, 2=shingle lens. Call only for dry
     * existing mineral substrate close to sea level; no surface height is changed. */
    public static int facies(TerrainGenerator t,long seed,int x,int z){
        Cache c=CACHE.get();if(c.owner.get()!=t){c.owner=new WeakReference<>(t);java.util.Arrays.fill(c.frames,null);}
        for(int j=Math.floorDiv(z-14,CELL);j<=Math.floorDiv(z+14,CELL);j++)
            for(int i=Math.floorDiv(x-14,CELL);i<=Math.floorDiv(x+14,CELL);i++){
                long hash=TerrainNoise.hash(seed+82631L,i,j);int ax=pos(hash,i,0),az=pos(hash,j,19);
                int dx=x-ax,dz=z-az;if(dx*dx+dz*dz>196)continue;
                Frame f=get(t,seed,i,j,ax,az,c);if(f==NONE)continue;
                double along=dx*f.tx+dz*f.tz,across=dz*f.tx-dx*f.tz,frac=along/f.length;
                if(Math.abs(frac)>=1)continue;
                // Pinch at each end. Gentle bow follows the local swash tangent, not a grid line.
                across-=.42*(1-frac*frac);
                if(across*across<f.width*f.width*(1-frac*frac))return f.kind;
            }
        return 0;
    }
}
