package dev.terraalpina.terrain;

/** Depositional geometry, not an extra river network. Stage, drainage route and source lakes
 * are never moved. Parameters 6..9 only exist in the rendering sampler; older consumers
 * retain the old array contract. Signed curvature >0 means a bend towards river left. */
final class FloodplainGeometry {
    static final class Station {
        final double turn,mobility;
        Station(double turn,double mobility) { this.turn=turn;this.mobility=mobility; }
    }
    static double width(double hw,double[] v) {
        double t=v[6],m=v[7],in=t*Math.clamp(v[8]/Math.max(1,hw*.8),-1,1);
        // Straighter lower-grade reaches spread out. The outside of a strong bend scours;
        // the inside bank grows a bar and encroaches on the channel.
        return hw*(1+m*(.20-.16*Math.abs(t)-.36*in));
    }
    static double depthShift(double[] v,double width) {
        double t=v[6],in=t*Math.clamp(v[8]/Math.max(1,width*.7),-1,1);
        return v[7]*(4.5*Math.abs(t)-1.55-2.9*in);
    }
    static double sculpt(double h,double river,double[] v) {
        double hw=v[1],d=v[0];
        if(d>hw*6.8+32 || v[2]>.001 || v[3]>.05)return h;
        double q=d/hw,relative=h-river;
        double inner=v[6]*Math.clamp(v[8]/Math.max(1,hw),-1,1);
        // A single remnant low bench on wide inside bends, not height-quantized terraces.
        // Leave upland walls, outer cutbanks and ordinary low plains alone.
        double bench=v[7]*Math.max(0,inner)*TerrainNoise.smooth(1.05,1.8,q)
            *(1-TerrainNoise.smooth(3.2,5.1,q))*TerrainNoise.smooth(4,9,relative)
            *(1-TerrainNoise.smooth(24,44,relative));
        double ledge=river+4.0+1.15*Math.min(4,q);
        h-=.78*bench*Math.max(0,h-ledge);
        // The small alluvial fan lies below the break in tributary grade. Deposit on low
        // floodplain only; keep water paths open and never deposit on intact rock slopes.
        double fan=v[9]*TerrainNoise.smooth(.90,1.7,q)*TerrainNoise.smooth(.6,3,relative)
            *(1-TerrainNoise.smooth(24,44,relative));
        return h+fan;
    }
    static final class Fan {
        final double x,z,ux,uz,length,radius,load;
        Fan(double x,double z,double ux,double uz,double length,double load){
            this.x=x;this.z=z;this.ux=ux;this.uz=uz;this.length=length;this.load=load;
            this.radius=length*1.12+28;
        }
        double relief(double px,double pz){
            double dx=px-x,dz=pz-z,a=dx*ux+dz*uz;
            if(a<=0||a>=length*1.10)return 0;
            double cross=Math.abs(dx*uz-dz*ux),f=a/length,w=8+(.44*length)*f;
            if(cross>=w)return 0;
            // Width spreads downstream; deposit thickness fades away before the far bank.
            return load*TerrainNoise.smooth(0,.20,f)*(1-TerrainNoise.smooth(.47,1.1,f))
                *(1-TerrainNoise.smooth(.16*w,w,cross));
        }
    }
    private FloodplainGeometry(){}
}
