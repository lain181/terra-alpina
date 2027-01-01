package dev.terraalpina.terrain;

/** Regional, unoriented bedrock fabric. Basis phases are anchored separately BEFORE blending:
 * rotating enormous global X/Z or interpolating signed angles would create wrap seams.
 * Values are dimensionless model controls; neither a DEM nor a tectonic simulation. */
final class StructuralFabric {
    private static final int PATCH = 5632;
    private static final ThreadLocal<Anchors> LOCAL = ThreadLocal.withInitial(Anchors::new);
    static final class Sample {
        double axisX, axisZ, coherence, rib, ribbon;
    }
    private static final class Anchors {
        long seed; int ix, iz; boolean valid;
        final double[] ux=new double[4], uz=new double[4], c2=new double[4], s2=new double[4];
        final long[] phase=new long[4];
        void load(long s,int x,int z) {
            if(valid && s==seed && x==ix && z==iz) return;
            seed=s; ix=x; iz=z; valid=true;
            for(int i=0;i<4;i++) {
                long id=TerrainNoise.hash(s+2038731L,x+(i&1),z+(i>>1));
                double a=Math.PI*TerrainNoise.unit(id);
                ux[i]=StrictMath.cos(a); uz[i]=StrictMath.sin(a);
                c2[i]=ux[i]*ux[i]-uz[i]*uz[i]; s2[i]=2*ux[i]*uz[i];
                phase[i]=TerrainNoise.hash(id,39,71);
            }
        }
    }
    static void sample(long seed,double x,double z,Sample out) {
        int ix=(int)Math.floor(x/PATCH), iz=(int)Math.floor(z/PATCH);
        double lx=x-((double)ix)*PATCH,lz=z-((double)iz)*PATCH;
        double fx=TerrainNoise.smooth(0,PATCH,lx),fz=TerrainNoise.smooth(0,PATCH,lz);
        Anchors a=LOCAL.get();a.load(seed,ix,iz);
        double cx=0,cz=0,rib=0,ribbon=0;
        for(int i=0;i<4;i++) {
            double w=((i&1)==0?1-fx:fx)*((i>>1)==0?1-fz:fz);
            if(w==0)continue;
            double dx=lx-(i&1)*PATCH,dz=lz-(i>>1)*PATCH;
            double along=dx*a.ux[i]+dz*a.uz[i], cross=-dx*a.uz[i]+dz*a.ux[i];
            // Broad changes in strike and narrower resistant bands; no global parallel stripes.
            double bend=88*TerrainNoise.sample(a.phase[i]+5,along,cross*.44,730);
            double field=TerrainNoise.sample(a.phase[i],along*.19,cross+bend,193);
            rib+=w*field;
            ribbon+=w*TerrainNoise.smooth(-.23,.58,field);
            cx+=w*a.c2[i];cz+=w*a.s2[i];
        }
        double norm=Math.sqrt(cx*cx+cz*cz);
        out.coherence=norm; out.rib=rib;out.ribbon=ribbon;
        if(norm<1e-12){out.axisX=1;out.axisZ=0;return;}
        out.axisX=Math.sqrt(Math.max(0,.5+.5*cx/norm));
        out.axisZ=Math.copySign(Math.sqrt(Math.max(0,.5-.5*cx/norm)),cz);
    }
    private StructuralFabric(){}
}
