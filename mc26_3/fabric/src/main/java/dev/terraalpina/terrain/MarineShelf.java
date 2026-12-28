package dev.terraalpina.terrain;

import java.util.Arrays;

/**
 * Continuous gen25 continental shelf. The legacy ocean mesh decides where sea
 * exists; this is only a redistribution of its already submerged bed.
 *
 * The bounded mask is on the physical world lattice. A broad offshore witness
 * can reach a floor cell only through the inherited marine component, never
 * through a river, thermal pool, island or freshwater divide. Both distance
 * fields have finite support smaller than the tile halo; cache/tile order is
 * therefore not a source of geology.
 */
final class MarineShelf {
    private static final int SEA=BiomeClimate.SEA_LEVEL, TILE=512, HALO=288;
    private static final int CLEAR_LIMIT=1280, WITNESS_CLEARANCE=720;
    private static final int PATH_LIMIT=1920;
    private static final double MAX_BLEND=.96;
    private final long seed;
    private final int step;
    private final TerrainGenerator terrain;
    private final double cos,sin;
    private final RegionCache<Support> cache=new RegionCache<>(96,this::build);

    MarineShelf(long seed,int spacing,TerrainGenerator terrain) {
        this.seed=seed;
        this.step=spacing;
        this.terrain=terrain;
        double angle=Math.PI*TerrainNoise.unit(TerrainNoise.hash(seed+859711L,17,0));
        cos=Math.cos(angle); sin=Math.sin(angle);
    }

    private record Support(int n,int step,short[] clearance,short[] reach) {
        double get(short[] data,double x,double z) {
            double px=x/step,pz=z/step;
            int ix=Math.min(n-2,(int)Math.floor(px)),iz=Math.min(n-2,(int)Math.floor(pz));
            double fx=px-ix,fz=pz-iz;
            int i=iz*n+ix;
            return TerrainNoise.lerp(TerrainNoise.lerp(data[i],data[i+1],fx),
                TerrainNoise.lerp(data[i+n],data[i+n+1],fx),fz)*.1;
        }
        double clearance(double x,double z){return get(clearance,x,z);}
        double reach(double x,double z){return get(reach,x,z);}
    }

    /** Separate physical terrain from the visual randomness of the old bowl placement. */
    double floor(double x,double z,double inherited) {
        int tx=Math.floorDiv((int)Math.floor(x),TILE),tz=Math.floorDiv((int)Math.floor(z),TILE);
        double px=x-(double)tx*TILE,pz=z-(double)tz*TILE;
        Support support=cache.get(tx,tz);
        // Keep the intricate shoreline, natural rock islets, and shallower glacial
        // valley walls. In the actual open sea approach one continuous broad profile.
        double blend=MAX_BLEND*TerrainNoise.smooth(16,112,support.clearance(px,pz))
            *(1-TerrainNoise.smooth(112,192,support.reach(px,pz)));
        if(blend<=0)return inherited;
        double continent=BiomeClimate.macroContinentalness(seed,x,z);
        double depth=20.0+27.0*TerrainNoise.smooth(-.12,-.64,continent)
            +4.0*TerrainNoise.sample(seed+859721L,x,z,2500.0)
            +.85*TerrainNoise.sample(seed+859723L,x,z,650.0);

        // A single warped regional fabric, not a population of local bowls. Its
        // major axis is ~7x its minor axis and the independent large-scale gate
        // leaves most of the shelf/lower basin free of any trench.
        double along=x*cos+z*sin, across=z*cos-x*sin;
        double bend=150.0*TerrainNoise.sample(seed+859727L,x,z,1900.0);
        double line=TerrainNoise.sample(seed+859729L,along/2000.0,(across+bend)/280.0,1.0);
        double gate=TerrainNoise.smooth(.18,.48,TerrainNoise.sample(seed+859731L,x,z,3200.0));
        double trough=TerrainNoise.smooth(-.40,-.73,line)*gate
            *TerrainNoise.smooth(-.20,-.41,continent);
        double target=SEA-depth-13.0*trough;
        // Both endpoints are strictly below the inherited water stage.
        return TerrainNoise.lerp(inherited,Math.clamp(target,-20,SEA-9.0),blend);
    }

    boolean habitat(int x,int z) {
        int tx=Math.floorDiv(x,TILE),tz=Math.floorDiv(z,TILE);
        Support s=cache.get(tx,tz);
        int px=Math.floorMod(x,TILE),pz=Math.floorMod(z,TILE);
        // Depth, solid substrate, source water, and patch stand noise are checked
        // separately by MarineFlora, just as on gen24. Habitat now spans real
        // connected shelves rather than the rims of a random pit.
        return s.clearance(px,pz)>=step && s.reach(px,pz)<176;
    }

    private Support build(int rx,int rz) {
        final int h=HALO/step,n=(TILE+2*HALO)/step+1,core=TILE/step+1;
        final int gx=rx*TILE-HALO,gz=rz*TILE-HALO;
        int len=n*n, straight=10*step, diagonal=14*step;
        short[] clear=new short[len], path=new short[len];
        boolean[] wet=new boolean[len];
        Arrays.fill(path,(short)PATH_LIMIT);
        // Only query the completed raw lake/ocean/river raster. In particular,
        // never call heightAt or any of this shelf from its own support builder.
        for(int j=0;j<n;j++) {
            int z=gz+j*step,owner=Integer.MIN_VALUE;
            RegionMap region=null;
            for(int i=0;i<n;i++) {
                int x=gx+i*step,ox=Math.floorDiv(x,TILE);
                if(owner!=ox){region=terrain.marineRasterAt(x,z);owner=ox;}
                int k=j*n+i;
                wet[k]=region.deepMarineCell(x,z);
                clear[k]=(short)(wet[k]?CLEAR_LIMIT:0);
            }
        }
        // Eight-neighbour chamfer distance to the first non-marine cell.
        // Clipped at 128 blocks, this depends solely on the 128-block vicinity.
        for(int j=0;j<n;j++)for(int i=0;i<n;i++) {
            int k=j*n+i,v=clear[k];
            if(i>0)v=Math.min(v,clear[k-1]+straight);
            if(j>0) {
                v=Math.min(v,clear[k-n]+straight);
                if(i>0)v=Math.min(v,clear[k-n-1]+diagonal);
                if(i<n-1)v=Math.min(v,clear[k-n+1]+diagonal);
            }
            clear[k]=(short)v;
        }
        for(int j=n-1;j>=0;j--)for(int i=n-1;i>=0;i--) {
            int k=j*n+i,v=clear[k];
            if(i<n-1)v=Math.min(v,clear[k+1]+straight);
            if(j<n-1) {
                v=Math.min(v,clear[k+n]+straight);
                if(i>0)v=Math.min(v,clear[k+n-1]+diagonal);
                if(i<n-1)v=Math.min(v,clear[k+n+1]+diagonal);
            }
            clear[k]=(short)v;
        }

        // Every witness has at least a 96x96 square of inherited deep sea in
        // its component and a clear ocean climate. Multi-source BFS finds its
        // shortest FOUR-connected route to each potential shelf column.
        int[] queue=new int[len];int tail=0;
        for(int j=0;j<n;j++)for(int i=0;i<n;i++) {
            int k=j*n+i;
            if(clear[k]>=WITNESS_CLEARANCE && BiomeClimate.oceanWeight(seed,gx+i*step,gz+j*step)>=.87) {
                path[k]=0;queue[tail++]=k;
            }
        }
        for(int k=0;k<tail;k++) {
            int at=queue[k],ix=at%n,iz=at/n,d=path[at]+straight;
            if(d>=PATH_LIMIT)continue;
            if(ix>0 && wet[at-1] && path[at-1]>d){path[at-1]=(short)d;queue[tail++]=at-1;}
            if(ix<n-1 && wet[at+1] && path[at+1]>d){path[at+1]=(short)d;queue[tail++]=at+1;}
            if(iz>0 && wet[at-n] && path[at-n]>d){path[at-n]=(short)d;queue[tail++]=at-n;}
            if(iz<n-1 && wet[at+n] && path[at+n]>d){path[at+n]=(short)d;queue[tail++]=at+n;}
        }
        // 192-block route + 72-block witness proof + lattice corner are shorter
        // than the 288-block halo, so no tile edge can truncate a live path.
        short[] outClear=new short[core*core],outPath=new short[core*core];
        for(int j=0;j<core;j++) {
            System.arraycopy(clear,(h+j)*n+h,outClear,j*core,core);
            System.arraycopy(path,(h+j)*n+h,outPath,j*core,core);
        }
        return new Support(core,step,outClear,outPath);
    }
}
