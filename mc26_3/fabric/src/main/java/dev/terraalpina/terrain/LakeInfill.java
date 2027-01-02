package dev.terraalpina.terrain;

/** Gen30: optional inland catchments laid out AFTER every Gen29 lake has
 * reserved its exact footprint. No dynamic chunk reads or generation retries.
 * Cache dependencies form a DAG: regular -> major -> mega -> legacy only. */
final class LakeInfill {
    private static final int CELL=2304, DISTRICT=CELL*2, COUNTRY=CELL*4, GAP=160;
    private static final GlacialLakes.Lake NONE=GlacialLakes.Lake.EMPTY;
    private final long seed;
    private final GlacialLakes owner;
    private final ExpandedLakes baseline;
    private final RegionCache<GlacialLakes.Lake> oldSmall,mega,major,regular;
    private final int homeX,homeZ;
    private final WorldHeightField coast;
    private final HeightField.Area terrain;
    LakeInfill(long seed,GlacialLakes owner,ExpandedLakes ex,RegionCache<GlacialLakes.Lake> local,int hx,int hz,HeightField.Area heights){
        terrain=heights;coast=heights instanceof WorldHeightField w?w:null;
        this.seed=seed;this.owner=owner;this.baseline=ex;this.oldSmall=local;this.homeX=hx;this.homeZ=hz;
        mega=new RegionCache<>(8,this::makeMega);major=new RegionCache<>(24,this::makeMajor);regular=new RegionCache<>(48,this::makeRegular);
    }
    GlacialLakes.Lake mega(int x,int z){return mega.get(x,z);}
    GlacialLakes.Lake major(int x,int z){return major.get(x,z);}
    GlacialLakes.Lake regular(int x,int z){return regular.get(x,z);}
    private long id(long salt,int x,int z){return TerrainNoise.hash(seed^salt,x,z);}
    static boolean site(long seed,int x,int z){
        return BiomeClimate.oceanWeight(seed,x,z)<=.02 && WorldHeightField.riverValleyMask(seed,x,z)<=.12;
    }
    // Lake rectangles contain many empty bay/island corners. Only veto a
    // corner overlap if the wet bed or authored dry rim really approaches.
    // 32-block bins conservatively include their cells' full width.
    private static boolean near(GlacialLakes.Lake a,GlacialLakes.Lake b){
        if(!a.overlaps(b,GAP))return false;
        if((long)a.width()*a.rows()>(long)b.width()*b.rows()){var t=a;a=b;b=t;}
        final int tile=32,gap=GAP/tile+1,ox=Math.floorDiv(a.x(),tile),oz=Math.floorDiv(a.z(),tile);
        int w=Math.floorDiv(a.x()+(a.width()-1)*a.spacing(),tile)-ox+1,h=Math.floorDiv(a.z()+(a.rows()-1)*a.spacing(),tile)-oz+1;
        int stride=w+1;int[] prefix=new int[stride*(h+1)];
        for(int j=0;j<a.rows();j++)for(int i=0;i<a.width();i++){int k=j*a.width()+i;
            if(Float.isFinite(a.bed()[k])||(a.rim()!=null&&Float.isFinite(a.rim()[k])))prefix[(Math.floorDiv(a.z()+j*a.spacing(),tile)-oz+1)*stride+Math.floorDiv(a.x()+i*a.spacing(),tile)-ox+1]=1;}
        for(int j=1;j<=h;j++){int run=0;for(int i=1;i<=w;i++){run+=prefix[j*stride+i];prefix[j*stride+i]=run+prefix[(j-1)*stride+i];}}
        for(int j=0;j<b.rows();j++){int q=Math.floorDiv(b.z()+j*b.spacing(),tile)-oz;
            int y0=Math.max(0,q-gap),y1=Math.min(h,q+gap+1);if(y1<=y0)continue;
            for(int i=0;i<b.width();i++){int k=j*b.width()+i;if(!Float.isFinite(b.bed()[k])&&(b.rim()==null||!Float.isFinite(b.rim()[k])))continue;
                int u=Math.floorDiv(b.x()+i*b.spacing(),tile)-ox,l=Math.max(0,u-gap),r=Math.min(w,u+gap+1);
                if(r>l&&prefix[y1*stride+r]-prefix[y0*stride+r]-prefix[y1*stride+l]+prefix[y0*stride+l]>0)return true;}}
        return false;
    }
    private boolean old(GlacialLakes.Lake a,GlacialLakes.Lake b){return a.overlaps(b,GAP)&&!owner.touchesCustomHydro(b)&&near(a,b);}
    private boolean collides(GlacialLakes.Lake lake,int tier){
        int x0=lake.x()-GAP,z0=lake.z()-GAP,x1=lake.x()+(lake.width()-1)*lake.spacing()+GAP,z1=lake.z()+(lake.rows()-1)*lake.spacing()+GAP;
        if(homeX>=x0-704&&homeX<=x1+704&&homeZ>=z0-704&&homeZ<=z1+704)return true;
        for(int z=Math.floorDiv(z0,COUNTRY);z<=Math.floorDiv(z1,COUNTRY);z++)for(int x=Math.floorDiv(x0,COUNTRY);x<=Math.floorDiv(x1,COUNTRY);x++){
            if(near(lake,baseline.megaAt(x,z).lake())||(tier<3&&near(lake,mega(x,z))))return true;
        }
        for(int z=Math.floorDiv(z0,DISTRICT);z<=Math.floorDiv(z1,DISTRICT);z++)for(int x=Math.floorDiv(x0,DISTRICT);x<=Math.floorDiv(x1,DISTRICT);x++){
            if(old(lake,baseline.largeAt(x,z).lake())||(tier<2&&near(lake,major(x,z))))return true;
        }
        for(int z=Math.floorDiv(z0,CELL);z<=Math.floorDiv(z1,CELL);z++)for(int x=Math.floorDiv(x0,CELL);x<=Math.floorDiv(x1,CELL);x++){
            if(old(lake,oldSmall.get(x,z))||old(lake,baseline.riftAt(x,z).lake()))return true;
        }
        return false;
    }
    private boolean valid(GlacialLakes.Lake l,int x,int z,int span,int tier){
        if(l.width()==0||l.level()<=BiomeClimate.SEA_LEVEL+1)return false;
        int x0=x*span,z0=z*span,step=l.spacing(),w=l.width(),h=l.rows();
        // Bounds include the dry rim. Equal-tier adjacent sites never touch;
        // higher tiers and every original footprint are explicitly reserved.
        if(l.x()<x0+80||l.z()<z0+80||l.x()+(w-1)*step>=x0+span-80||l.z()+(h-1)*step>=z0+span-80)return false;
        if(collides(l,tier))return false;
        // The original first lake and spawn valley remain untouched. This is a
        // rejection of the whole additional basin, never a clip against a circle.
        int du=Math.max(0,Math.max(l.x(),-(l.x()+(w-1)*step))),dv=Math.max(0,Math.max(l.z(),-(l.z()+(h-1)*step)));
        if(Math.hypot(du,dv)<800)return false;
        HeightField original=terrain.forArea(l.x()-32,l.z()-32,l.x()+(w-1)*step+32,l.z()+(h-1)*step+32);
        // Check coast, volcanic water and routed river influence on every wet
        // sample, including the originally rejected cold/boreal ordinary sites.
        // At the perimeter also test the outer 32 blocks to protect the shore.
        for(int j=0;j<h;j++)for(int i=0;i<w;i++){
            int k=j*w+i;if(!Float.isFinite(l.bed()[k]))continue;
            int px=l.x()+i*step,pz=l.z()+j*step;
            // MEGA already passed ExpandedLakes.inland on every wet node and
            // two surrounding rows. Do not redo that costly second flood scan.
            if(tier<3 && !site(seed,px,pz))return false;
            // A volcanic province is not itself a body of water. Protect the
            // physical elevations at which the generator puts thermal pools.
            if((i%Math.max(1,32/step)==0)&&(j%Math.max(1,32/step)==0)
                && WorldHeightField.geothermalBasinMask(seed,px,pz)>.16
                && original.elevation(px,pz)<BiomeClimate.SULFUR_POOL_WATER+5) return false;
            if(coast!=null && coast.troughs!=null && (i%Math.max(1,64/step)==0)&&(j%Math.max(1,64/step)==0)
                && coast.troughs.inlet(px,pz)>.43)return false;
            if(tier<3 && (i==0||j==0||i+1==w||j+1==h||!Float.isFinite(l.bed()[k-1])||!Float.isFinite(l.bed()[k+1])||!Float.isFinite(l.bed()[k-w])||!Float.isFinite(l.bed()[k+w]))){
                for(int dz=-32;dz<=32;dz+=32)for(int dx=-32;dx<=32;dx+=32)if((dx!=0||dz!=0)&&!site(seed,px+dx,pz+dz))return false;
            }
        }
        return true;
    }
    private GlacialLakes.Lake makeMega(int x,int z){
        long salt=id(0x514cab2fL,x,z);
        if(TerrainNoise.unit(salt)>=.91||baseline.megaAt(x,z).lake().width()>0)return NONE;
        var l=baseline.supplement(x,z,COUNTRY,ExpandedLakes.Profile.MEGA,salt,b->valid(b,x,z,COUNTRY,3));
        if(l.width()!=0||TerrainNoise.unit(TerrainNoise.hash(salt,33,76))>.48)return l;
        long alt=TerrainNoise.hash(salt,47,402);
        return baseline.supplement(x,z,COUNTRY,ExpandedLakes.Profile.MEGA,alt,b->valid(b,x,z,COUNTRY,3));
    }
    private GlacialLakes.Lake makeMajor(int x,int z){
        long salt=id(0x514cab3eL,x,z);if(TerrainNoise.unit(salt)>=.58)return NONE;
        var current=baseline.largeAt(x,z).lake();
        if(current.width()>0){
            if(!owner.touchesCustomHydro(current)) return NONE;
            if(valid(current,x,z,DISTRICT,2))return current;
        }
        var p=TerrainNoise.unit(TerrainNoise.hash(salt,163,29))<.62?ExpandedLakes.Profile.GIANT:ExpandedLakes.Profile.LARGE;
        return baseline.supplement(x,z,DISTRICT,p,salt,l->valid(l,x,z,DISTRICT,2));
    }
    private GlacialLakes.Lake makeRegular(int x,int z){
        long salt=id(0x514cab4dL,x,z);if(TerrainNoise.unit(salt)>=.51)return NONE;
        var a=oldSmall.get(x,z); var b=baseline.riftAt(x,z).lake();
        for(var l:new GlacialLakes.Lake[]{a,b})if(l.width()>0&&owner.touchesCustomHydro(l)&&valid(l,x,z,CELL,1))return l;
        // Do not force another lake into a cell with an occupied local basin.
        if((a.width()>0&&!owner.touchesCustomHydro(a))||(b.width()>0&&!owner.touchesCustomHydro(b)))return NONE;
        return baseline.supplement(x,z,CELL,ExpandedLakes.Profile.RIFT,salt,l->valid(l,x,z,CELL,1));
    }
    void carve(int x,int z,int step,int n,float[] ground,short[] water){
        int extent=step*(n-1);
        // A complete grid inside the protected starter valley cannot touch any
        // extra basin: do not calculate four distant water districts for spawn.
        if(Math.hypot(Math.max(Math.abs((double)x),Math.abs((double)x+extent)),Math.max(Math.abs((double)z),Math.abs((double)z+extent)))<800)return;
        for(int tier=3;tier>=1;tier--){
            int d=tier==3?COUNTRY:tier==2?DISTRICT:CELL;
            int mx=Math.floorDiv(x+(n-1)*step,d),mz=Math.floorDiv(z+(n-1)*step,d);
            for(int vz=Math.floorDiv(z,d);vz<=mz;vz++)for(int ux=Math.floorDiv(x,d);ux<=mx;ux++){
                GlacialLakes.Lake l=tier==3?mega(ux,vz):tier==2?major(ux,vz):regular(ux,vz);
                if(l.width()>0)l.copyTo(x,z,step,n,ground,water);
            }
        }
    }
}
