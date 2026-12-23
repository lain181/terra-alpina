package dev.terraalpina.terrain;

import java.lang.ref.WeakReference;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.LinkedHashMap;

/** Conservative, bounded sea-level connectivity for habitat names. Never changes water or makes chunks.
 * A small fully enclosed body is a lake. Large, unresolved or linked bodies keep the previous marine classification.
 * A globally aligned 8-block lattice avoids tile-centred horizons. Touching a budget means 'unknown/open',
 * not 'proved connected to the world ocean'. Very narrow unsampled inlets remain a limitation. */
final class CoastalHabitat {
    private static final int GRID=8, MAX_NODES=1450, MAX_SPAN=480;
    private static final ThreadLocal<Cache> LOCAL=ThreadLocal.withInitial(Cache::new);
    private static final class Cache {
        WeakReference<TerrainGenerator> owner=new WeakReference<>(null);
        final LinkedHashMap<Long,Boolean> answers=new LinkedHashMap<>(8192,.75f,true);
        final long[] keys=new long[512];final double[] depth=new double[512];
        void reset(TerrainGenerator t){owner=new WeakReference<>(t);answers.clear();java.util.Arrays.fill(keys,Long.MIN_VALUE);}
        void put(long k,boolean v){answers.put(k,v);if(answers.size()>16384)answers.remove(answers.keySet().iterator().next());}
    }
    private static Cache forTerrain(TerrainGenerator t){Cache c=LOCAL.get();if(c.owner.get()!=t)c.reset(t);return c;}
    // Many adjacent quart columns share the same 48-block spline knots. Never regenerate a neighbour
    // or repeat its height calculation for each of the 16 spline taps on a warm coastal chunk.
    static double sounding(TerrainGenerator t,int x,int z){
        Cache c=forTerrain(t);long k=key(x,z);int slot=((x*0x9E3779B9)^Integer.rotateLeft(z*0x85EBCA6B,15))>>>23;
        if(c.keys[slot]!=k){c.depth[slot]=Math.clamp(BiomeClimate.SEA_LEVEL-t.regionAt(x,z).heightAt(x,z),0,64);c.keys[slot]=k;}
        return c.depth[slot];
    }
    private static long key(int x,int z){return ((long)x<<32)|(z&0xffffffffL);}
    private static boolean wet(TerrainGenerator t,int x,int z){RegionMap r=t.regionAt(x,z);return r.waterAt(x,z)==BiomeClimate.SEA_LEVEL && r.heightAt(x,z)<BiomeClimate.SEA_LEVEL;}
    // A caller has already checked that the actual query is submerged at sea level.
    static boolean marine(TerrainGenerator t,int x,int z) {
        Cache c=forTerrain(t);
        int nx=Math.floorDiv(x+(GRID-1)/2,GRID)*GRID,nz=Math.floorDiv(z+(GRID-1)/2,GRID)*GRID;
        Boolean nearby=c.answers.get(key(nx,nz));if(nearby!=null&&wet(t,(nx+x)>>1,(nz+z)>>1))return nearby;
        int a=Math.floorDiv(x,GRID)*GRID,b=Math.floorDiv(z,GRID)*GRID,qx=0,qz=0,best=999;
        // Prefer the nearest connected sounding; never jump across a tiny island or dry bank.
        for(int j=0;j<=1;j++)for(int i=0;i<=1;i++){int xx=a+i*GRID,zz=b+j*GRID;
            int d=(xx-x)*(xx-x)+(zz-z)*(zz-z);
            if(d<best&&wet(t,xx,zz)&&wet(t,(xx+x)>>1,(zz+z)>>1)){qx=xx;qz=zz;best=d;}
        }
        if(best==999)return true; // insufficient support to reclassify this tiny wet patch
        long first=key(qx,qz);Boolean hit=c.answers.get(first);if(hit!=null)return hit;
        var q=new ArrayDeque<Long>();var active=new HashSet<Long>();var tried=new HashSet<Long>();
        q.add(first);active.add(first);tried.add(first);int minX=qx,maxX=qx,minZ=qz,maxZ=qz;boolean open=false;
        walk: while(!q.isEmpty()){
            long k=q.removeFirst();int kx=(int)(k>>32),kz=(int)k;minX=Math.min(minX,kx);maxX=Math.max(maxX,kx);minZ=Math.min(minZ,kz);maxZ=Math.max(maxZ,kz);
            if(active.size()>MAX_NODES||maxX-minX>MAX_SPAN||maxZ-minZ>MAX_SPAN){open=true;break;}
            for(int d=0;d<4;d++){
                int xx=kx+(d==0?GRID:d==1?-GRID:0),zz=kz+(d==2?GRID:d==3?-GRID:0);long kk=key(xx,zz);
                if(tried.contains(kk))continue;
                if(!wet(t,xx,zz)){tried.add(kk);continue;}
                if(!wet(t,(xx+kx)>>1,(zz+kz)>>1))continue; // do not rule out another valid incoming edge
                tried.add(kk);active.add(kk);
                Boolean known=c.answers.get(kk);if(known!=null){open=known;break walk;}
                q.addLast(kk);
            }
        }
        for(long k:active)c.put(k,open);
        return open;
    }
    private CoastalHabitat(){}
}