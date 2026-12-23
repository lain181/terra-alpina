package dev.terraalpina.terrain;

import java.util.ArrayList;

/** Rare drowned bedrock valleys. A finite, immutable reach is seeded on a real
 * continental shore, extended DOWN to a continuous offshore climate shelf and
 * UP a locally low route between glacial shoulders. No per-column pathfinding,
 * no tile-centred shape or extra noise multiplied by absolute world coordinates. */
final class CoastalTroughs {
    static final int CELL=4096, TILE=512;
    private static final Reach[] NONE={};
    private final long seed;
    private final GlacialRanges ranges;
    private final RegionCache<Reach[]> sites=new RegionCache<>(96,this::build);
    private final RegionCache<Reach[]> tiles=new RegionCache<>(192,this::tile);
    CoastalTroughs(long seed,GlacialRanges ranges){this.seed=seed;this.ranges=ranges;}
    static final class Reach {
        final double[] x,z,r,bed,lhs,rhs;
        final long salt;
        final double x0,x1,z0,z1;
        Reach(double[] x,double[] z,double[] r,double[] bed,double[] lhs,double[] rhs,long salt) {
            this.x=x;this.z=z;this.r=r;this.bed=bed;this.lhs=lhs;this.rhs=rhs;this.salt=salt;
            double a=1e20,b=-a,c=a,d=b;
            for(int i=0;i<x.length;i++){a=Math.min(a,x[i]-r[i]*2.33);b=Math.max(b,x[i]+r[i]*2.33);c=Math.min(c,z[i]-r[i]*2.33);d=Math.max(d,z[i]+r[i]*2.33);}
            x0=a;x1=b;z0=c;z1=d;
        }
        // Rounded bed and shoulders. The tightest bed target (rather than
        // latest segment) wins where two smooth reach capsules overlap.
        double apply(double px,double pz,double h,boolean weight) {
            if(px<x0||px>x1||pz<z0||pz>z1)return weight?0:h;
            double ans=weight?0:h;double texture=TerrainNoise.sample(salt+27,px,pz,145),broad=TerrainNoise.sample(salt+39,px,pz,395);
            for(int i=1;i<x.length;i++) {
                double dx=x[i]-x[i-1],dz=z[i]-z[i-1];
                double projection=((px-x[i-1])*dx+(pz-z[i-1])*dz)/(dx*dx+dz*dz);
                double t=Math.clamp(projection,0,1);
                double ex=px-x[i-1]-t*dx,ez=pz-z[i-1]-t*dz;
                double w=Math.fma(t,r[i]-r[i-1],r[i-1]);
                double[] side=(dx*ez-dz*ex)>0?lhs:rhs;
                w*=Math.fma(t,side[i]-side[i-1],side[i-1])*(1+.036*texture+.04*broad);
                // Broad dry shoulders grade into the adjoining terrain beyond the wet U-floor.
                double outer=1.32*w;if(ex*ex+ez*ez>=outer*outer)continue;
                double u=Math.sqrt(ex*ex+ez*ez)/w,blend=1-TerrainNoise.smooth(.39,1.32,u);
                if(i==x.length-1)blend*=1-TerrainNoise.smooth(0,1,t);
                double floor=Math.fma(t,bed[i]-bed[i-1],bed[i-1])+20*u*u+29*TerrainNoise.smooth(.56,1.32,u)+2.4*broad+1.4*texture;
                // Do not project the lowest floor of a rounded segment end uphill
                // into a shallower segment or over the tidal threshold.
                if(projection>1)floor+=Math.min(.85,projection-1)*Math.max(0,bed[i]-bed[i-1]);
                if(weight)ans=Math.max(ans,blend*(1-TerrainNoise.smooth(62,80,floor)));
                else ans=Math.min(ans,Math.fma(blend,Math.min(h,floor)-h,h));
            }
            return ans;
        }
    }
    private static double elev(HeightField field,double x,double z){return field.elevation((int)Math.round(x),(int)Math.round(z));}
    private double cont(double x,double z){return BiomeClimate.continentalness(seed,x,z);}
    private static double rnd(long salt,int i){return TerrainNoise.unit(TerrainNoise.hash(salt,i,481));}
    private Reach[] build(int cx,int cz){
        long salt=TerrainNoise.hash(seed+374833L,cx,cz);
        if(rnd(salt,23)<.22)return NONE;
        double bx=0,bz=0,best=1;
        // Jittered contenders within the middle of the owner cell; never a lattice outline.
        for(int i=0;i<12;i++){
            double x=(cx+.5)*CELL+(rnd(salt,2*i+62)-.5)*2450;
            double z=(cz+.5)*CELL+(rnd(salt,2*i+63)-.5)*2450;
            double score=Math.abs(cont(x,z)+.085);
            if(score<best){best=score;bx=x;bz=z;}
        }
        if(best>.075||bx*bx+bz*bz<4900.0*4900.0)return NONE;
        double[] provinces=new double[4];BiomeClimate.provinceWeights(seed,bx,bz,provinces);
        if(provinces[0]+provinces[1]+.65*provinces[3]<.60)return NONE;
        double dx=cont(bx+224,bz)-cont(bx-224,bz),dz=cont(bx,bz+224)-cont(bx,bz-224);
        double norm=Math.hypot(dx,dz);if(norm<.021)return NONE;dx/=norm;dz/=norm;
        // Continue well beyond the apparent shore. An isolated soft depression
        // without an outward marine run cannot nominate a trough.
        int out=0;
        for(int k=1;k<=8;k++){double d=240*k;
            if(cont(bx-d*dx,bz-d*dz)<-.255 && cont(bx-(d+290)*dx,bz-(d+290)*dz)<-.25){out=k;break;}
        }
        if(out==0)return NONE;
        int n=6+(int)(rnd(salt,2)*4);
        if(cont(bx+n*185*dx,bz+n*185*dz)<-.025)return NONE;
        int margin=3350;
        HeightField field=ranges.forArea((int)bx-margin,(int)bz-margin,(int)bx+margin,(int)bz+margin);
        double peak=0,total=0;
        for(int k=1;k<=4;k++){double x=bx+k*240*dx,z=bz+k*240*dz;
            double flank=Math.max(elev(field,x-310*dz,z+310*dx),elev(field,x+310*dz,z-310*dx));
            peak=Math.max(peak,flank);total+=flank;
        }
        if(peak<131||total/4<103)return NONE; // no cutting a grand fjord in an outwash plain
        // Preserve the established alluvial mouth if a large routed trunk already drains this outlet.
        double[] rv=new double[6];RiverNetwork.forSeed(seed).sample(bx,bz,rv);
        if(rv[4]>.68 && rv[0]<rv[1]*6+170)return NONE;
        double width=200+120*rnd(salt,33);
        int headNodes=4;
        int count=out+n+2+headNodes;double[] xx=new double[count],zz=new double[count],ww=new double[count],bb=new double[count];
        for(int j=0;j<=out;j++){
            double q=(double)j/out,dist=(out-j)*240;
            double bend=(rnd(salt,35)-.5)*240*Math.sin(Math.PI*q)*Math.sin(Math.PI*q);
            xx[j]=bx-dist*dx-bend*dz;zz[j]=bz-dist*dz+bend*dx;ww[j]=width*(1.12-.12*q);bb[j]=35+7*q;
        }
        double x=bx,z=bz,ux=dx,uz=dz,bend=0;
        for(int j=1;j<=n+1+headNodes;j++){
            double bestCost=Double.POSITIVE_INFINITY,sx=0,sz=0,turn=0;
            for(int d=-2;d<=2;d++){
                double a=d*.23,co=Math.cos(a),si=Math.sin(a),tx=ux*co-uz*si,tz=ux*si+uz*co;
                if(tx*dx+tz*dz<(j<=n+1?.39:.10))continue;
                double px=x+220*tx,pz=z+220*tz;
                // Prefer a lower passage relative to BOTH shoulders, not simply low altitude.
                double centre=elev(field,px,pz),left=elev(field,px-230*tz,pz+230*tx),right=elev(field,px+230*tz,pz-230*tx);
                double cost=.64*centre-.36*Math.min(left,right)+20*a*a+14*(a-bend)*(a-bend)+16*(1-tx*dx-tz*dz);
                if(j>n+1) {
                    // Follow topographic position, not a compass heading, after the sea ends.
                    // A lone low wall is not a reason to manufacture a second one on a plain.
                    cost+=.34*(centre-.5*(left+right))+.22*Math.max(0,centre-elev(field,x,z)-20);
                }
                if(cost<bestCost){bestCost=cost;sx=tx;sz=tz;turn=a;}
            }
            ux=sx;uz=sz;bend=turn;x+=220*ux;z+=220*uz;
            int k=out+j;double q=(double)j/(n+1);
            xx[k]=x;zz[k]=z;ww[k]=width*(1-.44*TerrainNoise.smooth(.16,.88,q));
            bb[k]=42+17*Math.min(1,q)+28*TerrainNoise.smooth(.66,1,q);
            // Join the intertidal head to a shallow DRY floor. No continuous sea trench
            // under the landward reach; high banks fade where side relief is absent.
            int remaining=n+1-j;
            if(remaining==2)bb[k]=58;
            if(remaining==1)bb[k]=75;
            if(remaining==0)bb[k]=79;
            if(j>n+1){double head=(double)(j-n-1)/headNodes;
                ww[k]=width*(.63-.23*head);
                bb[k]=79+19*head+24*head*head;}
        }
        // Continue beyond the tide line to sample the dry upper valley and its adjoining shoulders.
        double[] left=new double[count],right=new double[count],axisHeight=new double[count];
        for(int i=0;i<count;i++)axisHeight[i]=elev(field,xx[i],zz[i]);
        for(int i=Math.max(1,out-1);i<count-1;i++){
            int p=Math.max(0,i-2),q=Math.min(count-1,i+2);
            // Rock steps alternate with overdeepened basins. Relief is measured along
            // this valley, not by an absolute rock altitude shared by a whole province.
            double reference=.5*(axisHeight[p]+axisHeight[q]);
            double lip=Math.tanh((axisHeight[i]-reference)/73);
            double waterZone=(1-TerrainNoise.smooth(53,63,bb[i]))*TerrainNoise.smooth(out-3,out+1,i);
            bb[i]+=waterZone*(6.4*lip-2.7); // below tide even on a rock bar in the wet trunk
            ww[i]*=1-waterZone*.26*lip;
        }
        for(int i=0;i<count;i++){
            int a=Math.max(0,i-1),b=Math.min(count-1,i+1);double vx=xx[b]-xx[a],vz=zz[b]-zz[a],l=Math.hypot(vx,vz);
            vx/=l;vz/=l;double arm=ww[i]*1.08;
            for(int side:new int[]{-1,1}){
                double px=xx[i]-side*arm*vz,pz=zz[i]+side*arm*vx;
                // Low re-entrants expand independently on either shore. Resistant high
                // spurs are left in the valley rather than hidden under a constant-width stencil.
                double h1=elev(field,px,pz);
                double h2=elev(field,xx[i]-side*2.15*arm*vz,zz[i]+side*2.15*arm*vx);
                double core=axisHeight[i];
                // A lateral depression that continues into the upland can form a
                // broad recess. A ridge/spur remains a projecting dry headland.
                double recess=Math.tanh((core-(.62*h1+.38*h2))/86);
                double spur=Math.tanh((h1-.5*(core+h2))/60);
                double exposed=TerrainNoise.smooth(out-2,out+2,i);
                double broadBank=Math.clamp(.99+.46*recess-.24*spur,.56,1.50);
                double rock=.52*TerrainNoise.smooth(82,222,h1)+.27*(.5+.5*TerrainNoise.sample(salt+191,px,pz,250))+.21*(.5+.5*TerrainNoise.sample(salt+193,px,pz,625));
                (side>0?left:right)[i]=TerrainNoise.lerp(1.57-1.10*rock,broadBank,exposed);
            }
        }
        return new Reach[]{new Reach(xx,zz,ww,bb,left,right,salt)};
    }
    private Reach[] tile(int tx,int tz){
        int cx=Math.floorDiv(tx*TILE,CELL),cz=Math.floorDiv(tz*TILE,CELL);ArrayList<Reach> ls=null;
        double x=tx*(double)TILE,z=tz*(double)TILE;
        for(int b=cz-1;b<=cz+1;b++)for(int a=cx-1;a<=cx+1;a++)for(Reach h:sites.get(a,b))
            if(h.x1>=x&&h.x0<=x+TILE&&h.z1>=z&&h.z0<=z+TILE){if(ls==null)ls=new ArrayList<>(2);ls.add(h);}
        return ls==null?NONE:ls.toArray(Reach[]::new);
    }
    Reach[] reaches(int cellX,int cellZ){return sites.get(cellX,cellZ);}
    private Reach[] nearby(double x,double z){
        // Candidate anchors are >=4900 blocks from origin. The longest upstream
        // reach including the dry head is at most 3080 blocks plus its sidewall.
        if(x*x+z*z<1100.0*1100.0)return NONE;
        return tiles.get(Math.floorDiv((int)Math.floor(x),TILE),Math.floorDiv((int)Math.floor(z),TILE));}
    double bed(double x,double z,double original){double v=original;for(Reach r:nearby(x,z))v=Math.min(v,r.apply(x,z,original,false));return v;}
    double inlet(double x,double z){double v=0;for(Reach r:nearby(x,z))v=Math.max(v,r.apply(x,z,0,true));return v;}
}
