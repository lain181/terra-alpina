package dev.terraalpina.terrain;

/**
 * An underwater-only height overlay on the inherited wet footprint. A sounding
 * grid connects each pocket to a broad offshore witness through real, already
 * submerged cells. Inland hydrology columns never enter this graph.
 */
final class MarineDepth {
    private static final int SEA=BiomeClimate.SEA_LEVEL, CELL=320, BOUND=170;
    private static final int PAD=192;
    private static final Site NONE = new Site(0,0,0,0,1,1,0,0,0,0,1,null);
    private final long seed;
    private final int spacing;
    private final TerrainGenerator terrain;
    private final MarineShelf shelf;
    private final RegionCache<Site> sites=new RegionCache<>(96,this::build);

    MarineDepth(long seed,int spacing,TerrainGenerator terrain) {
        this.seed=seed;this.spacing=spacing;this.terrain=terrain;
        this.shelf=terrain.generation()>=WorldgenConfig.CONTINENTAL_SHELF ? new MarineShelf(seed,spacing,terrain) : null;
    }

    private record Site(double x,double z,double dx,double dz,double len,double width,double depth,
                        double phase,int gx,int gz,int n,byte[] wet) {
        private double allowed(int i,int j) {
            return i>=0&&j>=0&&i<n&&j<n&&wet[j*n+i]==2 ? 1:0;
        }
        double margin(double px,double pz,int step) {
            // Gate the actual containing lattice cell first. Smooth transitions
            // inside it over its four faces without crossing a disconnected cell.
            double sx=(px-gx)/step,sz=(pz-gz)/step;
            int x0=(int)Math.floor(sx),z0=(int)Math.floor(sz);
            if(allowed(x0,z0)==0)return 0;
            double xd=sx-x0,zd=sz-z0,m=1;
            if(allowed(x0-1,z0)==0)m*=TerrainNoise.smooth(0,1,xd);
            if(allowed(x0+1,z0)==0)m*=TerrainNoise.smooth(0,1,1-xd);
            if(allowed(x0,z0-1)==0)m*=TerrainNoise.smooth(0,1,zd);
            if(allowed(x0,z0+1)==0)m*=TerrainNoise.smooth(0,1,1-zd);
            return m;
        }
        boolean habitat(double px,double pz,int step) {
            double qx=px-x,qz=pz-z;
            double u=(qx*dx+qz*dz)/len,v=(qz*dx-qx*dz)/width;
            return u*u+v*v<.90 && margin(px,pz,step)>.66;
        }
        double delta(double px,double pz,int step) {
            double qx=px-x,qz=pz-z;
            double u=(qx*dx+qz*dz)/len,v=(qz*dx-qx*dz)/width;
            double r=u*u+v*v;
            if(r>=1)return 0;
            double guard=margin(px,pz,step);
            if(guard==0)return 0;
            double edge=1-TerrainNoise.smooth(.34,1,r);
            // An uneven overdeepened central bowl, with a shallower tilted rock
            // sill on one end and a pair of flanking ribs. No groove at site edges.
            double axisCurve=.16*u*u-.10*u+.07*phase;
            double vv=v-axisCurve;
            double basin=(u+.22)*(u+.22)/.87+vv*vv/.54;
            double bowl=1-TerrainNoise.smooth(.04,1,basin);
            double sillAxis=.46+.23*v+.11*phase+.07*v*v;
            double sill=1-TerrainNoise.smooth(.055,.25,Math.abs(u-sillAxis));
            double ribAxis=.52+.17*u+.08*phase;
            double rib=1-TerrainNoise.smooth(.030,.18,Math.abs(Math.abs(vv)-ribAxis));
            double stagger=TerrainNoise.smooth(-.62,.12,u + .33*v);
            return guard*edge*(-depth*bowl*(1-.83*sill)+5.0*sill+3.8*rib*stagger);
        }
    }

    double floor(double x,double z,double inherited) {
        if(shelf!=null)return shelf.floor(x,z,inherited);
        double lower=0,raise=0;
        for(int j=Math.floorDiv((int)Math.floor(z-BOUND),CELL);j<=Math.floorDiv((int)Math.floor(z+BOUND),CELL);j++) {
            for(int i=Math.floorDiv((int)Math.floor(x-BOUND),CELL);i<=Math.floorDiv((int)Math.floor(x+BOUND),CELL);i++) {
                Site s=sites.get(i,j);
                if(s==NONE)continue;
                double change=s.delta(x,z,spacing);
                lower=Math.min(lower,change);
                raise=Math.max(raise,change);
            }
        }
        double d=lower+raise;
        if(Math.abs(d)<.15)return inherited;
        return Math.clamp(inherited+d,Math.min(inherited,-30),SEA-8.0);
    }

    boolean habitat(int x,int z) {
        if(shelf!=null) {
            if(shelf.habitat(x,z))return true;
            // Keep the legacy *habitat proof only* in traced narrow fjords.
            // Their offshore-connected thalweg can exceed the new shelf's
            // bounded witness distance. Never reinstate the legacy height
            // overlay; nor run its site search over ordinary open water.
            if(terrain.inletAt(x,z)<=.55)return false;
        }
        for(int j=Math.floorDiv(z-BOUND,CELL);j<=Math.floorDiv(z+BOUND,CELL);j++) {
            for(int i=Math.floorDiv(x-BOUND,CELL);i<=Math.floorDiv(x+BOUND,CELL);i++) {
                Site s=sites.get(i,j);
                if(s!=NONE && s.habitat(x,z,spacing))return true;
            }
        }
        return false;
    }

    private static double roll(long salt,int i) {
        return TerrainNoise.unit(TerrainNoise.hash(salt,i,561));
    }

    private boolean marineCell(int x,int z) {
        // Only raw inherited raster values; calling heightAt here would recurse
        // through this site cache and mix generation order with classification.
        return terrain.regionAt(x,z).deepMarineCell(x,z);
    }

    private boolean passage(int x,int z) {
        return terrain.regionAt(x,z).marinePassageCell(x,z);
    }

    private boolean offshoreWitness(int x,int z) {
        if(BiomeClimate.oceanWeight(seed,x,z)<.87)return false;
        int r=48;
        for(int pz=z-r;pz<=z+r;pz+=spacing)for(int px=x-r;px<=x+r;px+=spacing)
            if(!marineCell(px,pz))return false;
        return true;
    }

    private boolean connectedInlet(int x,int z,int x0,int z0,int n,byte[] wet) {
        // A fjord may be too narrow for a local open-water square. Follow its
        // actual pre-existing thalweg to an offshore witness instead, testing
        // four-connected wet cells at every step. A dry sill fails the test.
        CoastalTroughs.Reach[] reaches=terrain.coastalReachesAt(x,z);
        if(reaches==null)return false;
        for(CoastalTroughs.Reach reach:reaches) {
            int oldX=0,oldZ=0,probeX=Integer.MIN_VALUE,probeZ=Integer.MIN_VALUE;
            int attempts=0;
            boolean started=false;
            for(int i=1;i<reach.x.length;i++) {
                double ax=reach.x[i-1],az=reach.z[i-1];
                double dx=reach.x[i]-ax,dz=reach.z[i]-az;
                int steps=(int)Math.ceil(Math.hypot(dx,dz)/(spacing*.44));
                boolean stop=false;
                for(int s=0;s<=steps;s++) {
                    double t=s/(double)steps;
                    int wx=(int)Math.floor((ax+t*dx)/spacing)*spacing;
                    int wz=(int)Math.floor((az+t*dz)/spacing)*spacing;
                    if(started&&wx==oldX&&wz==oldZ)continue;
                    if(!passage(wx,wz)) {
                        if(started){stop=true;break;}
                        continue;
                    }
                    if(!started) {
                        if(attempts>=12 || BiomeClimate.oceanWeight(seed,wx,wz)<.87)continue;
                        if(attempts>0 && Math.max(Math.abs(wx-probeX),Math.abs(wz-probeZ))<48)continue;
                        probeX=wx;probeZ=wz;attempts++;
                        if(!offshoreWitness(wx,wz))continue;
                        started=true;
                    } else if(wx!=oldX && wz!=oldZ && !passage(wx,oldZ) && !passage(oldX,wz)) {
                        stop=true;break;
                    }
                    oldX=wx;oldZ=wz;
                    int ix=(wx-x0)/spacing,iz=(wz-z0)/spacing;
                    if(wx>=x0&&wz>=z0&&ix<n&&iz<n&&wet[iz*n+ix]==2)return true;
                }
                if(stop)break;
            }
        }
        return false;
    }

    private Site build(int i,int j) {
        long salt=TerrainNoise.hash(seed+859193L,i,j);
        if(roll(salt,0)<.24)return NONE;
        double x=(i+.5)*CELL+124*(roll(salt,1)-.5);
        double z=(j+.5)*CELL+124*(roll(salt,2)-.5);
        int sx=(int)Math.floor(x/spacing)*spacing,sz=(int)Math.floor(z/spacing)*spacing;
        double sea=BiomeClimate.oceanWeight(seed,x,z);
        double inlet=sea>.87?0:terrain.inletAt(sx,sz);
        if(sea<.32 && inlet<.55)return NONE;
        if(!marineCell(sx,sz))return NONE;

        // Follow the offshore bathymetric trend, but allow a modest seeded
        // obliquity so neighbouring features do not share one false compass axis.
        double gx=BiomeClimate.continentalness(seed,x+104,z)-BiomeClimate.continentalness(seed,x-104,z);
        double gz=BiomeClimate.continentalness(seed,x,z+104)-BiomeClimate.continentalness(seed,x,z-104);
        double angle=Math.hypot(gx,gz)<.012 ? 2*Math.PI*roll(salt,3)
            : Math.atan2(-gz,-gx)+.60*(roll(salt,3)-.5);
        double len=114+48*roll(salt,4),width=62+38*roll(salt,5);
        int x0=sx-PAD,z0=sz-PAD,n=2*PAD/spacing+1;
        double dx=Math.cos(angle),dz=Math.sin(angle);
        byte[] wet=new byte[n*n];
        for(int zz=0;zz<n;zz++)for(int xx=0;xx<n;xx++) {
            int wx=x0+xx*spacing,wz=z0+zz*spacing;
            if(marineCell(wx,wz))wet[zz*n+xx]=1;
        }

        // Every connected lattice cell has four inherited sea-source corners
        // and a wholly submerged bilinear floor. Shared faces therefore give a
        // continuous old seabed path; nearby but separated ponds do not qualify.
        int[] queue=new int[wet.length];
        int centre=(PAD/spacing)*(n+1),tail=0;
        if(wet[centre]!=1)return NONE;
        wet[centre]=2;queue[tail++]=centre;
        for(int k=0;k<tail;k++) {
            int a=queue[k],ax=a%n,az=a/n;
            if(ax>0&&wet[a-1]==1){wet[a-1]=2;queue[tail++]=a-1;}
            if(ax+1<n&&wet[a+1]==1){wet[a+1]=2;queue[tail++]=a+1;}
            if(az>0&&wet[a-n]==1){wet[a-n]=2;queue[tail++]=a-n;}
            if(az+1<n&&wet[a+n]==1){wet[a+n]=2;queue[tail++]=a+n;}
        }
        if(tail*spacing*spacing<14500)return NONE;
        // A 96x96 open-water witness must lie in the same component, well clear
        // of a river mouth or tiny enclosed sea-level cut. Test only a bounded
        // fixed set of eligible soundings and otherwise keep the old floor.
        int r=48/spacing;
        boolean witness=false;
        for(int iz=r;iz<n-r&&!witness;iz+=r)for(int ix=r;ix<n-r&&!witness;ix+=r) {
            int a=iz*n+ix,wx=x0+ix*spacing,wz=z0+iz*spacing;
            if(wet[a]!=2 || BiomeClimate.oceanWeight(seed,wx,wz)<.87)continue;
            witness=true;
            square:for(int rz=iz-r;rz<=iz+r;rz++)for(int rx=ix-r;rx<=ix+r;rx++) {
                if(wet[rz*n+rx]!=2){witness=false;break square;}
            }
        }
        if(!witness && (inlet<.55 || !connectedInlet(sx,sz,x0,z0,n,wet)))return NONE;
        return new Site(x,z,dx,dz,len,width,15+17*roll(salt,6),2*roll(salt,7)-1,x0,z0,n,wet);
    }
}
