package dev.terraalpina.terrain;

/** Local, dipping, discontinuous beds exposed on middle mountain flanks.
 * The contact is measured in world space within a finite lens. There is no global
 * quantisation of Y, forced tree, heightmap lookup outside the region, or wetland change. */
final class BedrockBenches {
    private static final int CELL=176;
    private static final ThreadLocal<Neighborhood> LOCAL=ThreadLocal.withInitial(Neighborhood::new);
    private static final class Lens {
        final double x,z,u,v,len,across,bend,dipU,dipV,base,gap,thick,curl;
        Lens(long seed,int cx,int cz,StructuralFabric.Sample fabric){
            long k=TerrainNoise.hash(seed+902783L,cx,cz);
            x=(cx+.18+.64*r(k,0))*CELL;z=(cz+.18+.64*r(k,1))*CELL;
            StructuralFabric.sample(seed,x,z,fabric);
            double angle=(r(k,2)-.5)*.8,cs=Math.cos(angle),sn=Math.sin(angle);
            u=fabric.axisX*cs-fabric.axisZ*sn;v=fabric.axisX*sn+fabric.axisZ*cs;
            len=91+67*r(k,3);across=33+42*r(k,4);bend=(r(k,5)-.5)*39;
            dipU=(r(k,6)-.5)*.085;dipV=(r(k,7)-.5)*.15;
            base=91+64*r(k,8);gap=48+37*r(k,9);thick=4.4+3.1*r(k,10);curl=(r(k,11)-.5)*.7;
        }
        private static double r(long k,int i){return TerrainNoise.unit(TerrainNoise.hash(k,i,139));}
    }
    private static final class Neighborhood {
        long seed;boolean valid;int x,z;
        final Lens[] ring=new Lens[256],local=new Lens[9];
        final long[] keys=new long[256];final boolean[] used=new boolean[256];
        final StructuralFabric.Sample fabric=new StructuralFabric.Sample();
        void load(long s,int a,int b){
            if(valid&&seed==s&&x==a&&z==b)return;
            if(!valid||s!=seed){java.util.Arrays.fill(used,false);seed=s;}
            x=a;z=b;valid=true;
            for(int j=-1,n=0;j<=1;j++)for(int i=-1;i<=1;i++,n++){
                int cx=a+i,cz=b+j;long key=((long)cx<<32)|(cz&0xffffffffL);
                int ix=(cx*37+cz*91)&255;
                if(!used[ix]||keys[ix]!=key){
                    used[ix]=true;keys[ix]=key;long k=TerrainNoise.hash(s+828119L,cx,cz);
                    ring[ix]=TerrainNoise.unit(k)<.19?null:new Lens(s,cx,cz,fabric);
                }
                local[n]=ring[ix];
            }
        }
    }
    /** Input h is the original detailed top; only soil-eligible dry mountain flanks
     * enter here. Compress the upper weathered ledge, recover faster below to leave
     * a rock riser. Weighted overlap prevents winner-switch seams. */
    static double sculpt(long seed,double x,double z,double h,double baseH,double slope,
                         double sw,double bw,double vw){
        if(baseH<=107||baseH>=337||slope<=.28||slope>=2.10||bw+vw>.91)return h;
        double domain=TerrainNoise.smooth(107,132,baseH)*(1-TerrainNoise.smooth(276,337,baseH))
              *TerrainNoise.smooth(.28,.48,slope)*(1-TerrainNoise.smooth(1.60,2.1,slope))
              *(1-TerrainNoise.smooth(.32,.91,bw+vw));
        if(domain<.0005)return h;
        Neighborhood neigh=LOCAL.get();neigh.load(seed,(int)Math.floor(x/CELL),(int)Math.floor(z/CELL));
        double wsum=0,delta=0;
        for(Lens l:neigh.local){
            if(l==null)continue;double dx=x-l.x,dz=z-l.z;
            if(Math.abs(dx)>173||Math.abs(dz)>173)continue;
            double a=dx*l.u+dz*l.v;if(Math.abs(a)>=l.len)continue;
            double s=a/l.len,b=-dx*l.v+dz*l.u-l.bend*s*s;
            double rad=s*s+(b/l.across)*(b/l.across);
            if(rad>=1)continue;
            double envelope=1-TerrainNoise.smooth(.48,1,rad);
            double datum=l.base + l.dipU*a + l.dipV*b + l.curl*s*s*3;
            // Each lens has its own pair/triplet of beds; higher beds pinch on a
            // different side of the outcrop; unrelated hills do not share one datum.
            int k=(int)Math.floor((h-datum)/l.gap+.5);if(k<0 || k>3)continue;
            double ledge=datum+k*l.gap+(k==2?l.curl*8:0);
            double d=h-ledge,thick=l.thick*(1+.16*s-.045*k);
            double fall=d<0?6.8:12.5;
            if(Math.abs(d)>=thick+fall)continue;
            double mask=envelope*(1-TerrainNoise.smooth(thick,thick+fall,Math.abs(d)));
            wsum+=mask;delta-=mask*.976*d;
        }
        return h+domain*delta/Math.max(1,wsum);
    }
    private BedrockBenches(){}
}
