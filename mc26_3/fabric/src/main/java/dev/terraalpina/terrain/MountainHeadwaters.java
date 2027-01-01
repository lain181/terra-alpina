package dev.terraalpina.terrain;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** First-order mountain burns, routed upstream from existing river water.
 * Validate the complete profile on finished inherited terrain and only then
 * expose immutable world-coordinate columns at block resolution. */
final class MountainHeadwaters {
   private static final int CELL=RiverNetwork.HEADWATER_CELL, STEP=8, MAX_STEPS=55;
   private static final int HALO=16, REACH=MAX_STEPS*STEP+HALO;
   private static final int[] DX={1,-1,0,0}, DZ={0,0,1,-1};
   interface Base { RegionMap at(int x,int z); }
   record Column(double height,int water) {}
   record Station(double x,double z,double level,double width,double arc) {}
   record Path(List<Station> stations,Map<Long,Column> columns,int rise,int wet,int falls,
               int minX,int minZ,int maxX,int maxZ) {}
   private static final Path EMPTY=new Path(List.of(),Map.of(),0,0,0,0,0,-1,-1);
   private final long seed;
   private final Base base;
   private final RegionCache<Path> paths;
   MountainHeadwaters(long seed,Base base) {
      this.seed=seed;this.base=base;this.paths=new RegionCache<>(128,this::build);
   }
   static long key(int x,int z){return ((long)x<<32)|(z&0xffffffffL);}
   private static int x(long k){return (int)(k>>32);}
   private static int z(long k){return (int)k;}
   private double ground(int x,int z){return base.at(x,z).heightAt(x,z);}
   private int wet(int x,int z){var r=base.at(x,z);int w=r.waterAt(x,z);return w>Math.floor(r.heightAt(x,z))?w:0;}
   private double ground(double x,double z){return ground((int)Math.round(x),(int)Math.round(z));}

   static final class Overlay {
      final int minX,minZ,maxX,maxZ,stride;
      final Column[] data;
      Overlay(Map<Long,Column> all) {
         int loX=Integer.MAX_VALUE,loZ=loX,hiX=Integer.MIN_VALUE,hiZ=hiX;
         for(long k:all.keySet()){loX=Math.min(loX,x(k));hiX=Math.max(hiX,x(k));loZ=Math.min(loZ,z(k));hiZ=Math.max(hiZ,z(k));}
         minX=loX;maxX=hiX;minZ=loZ;maxZ=hiZ;stride=hiX-loX+1;
         data=new Column[stride*(hiZ-loZ+1)];
         for(var e:all.entrySet())data[(z(e.getKey())-minZ)*stride+x(e.getKey())-minX]=e.getValue();
      }
      Column get(int x,int z){return x<minX||x>maxX||z<minZ||z>maxZ?null:data[(z-minZ)*stride+x-minX];}
   }

   Overlay overlay(int rx,int rz) {
      int minX=rx*512-HALO,minZ=rz*512-HALO,maxX=rx*512+511+HALO,maxZ=rz*512+511+HALO;
      Map<Long,Column> all=new HashMap<>();
      for(int cz=Math.floorDiv(minZ-REACH-620,CELL);cz<=Math.floorDiv(maxZ+REACH+620,CELL);cz++)
         for(int cx=Math.floorDiv(minX-REACH-620,CELL);cx<=Math.floorDiv(maxX+REACH+620,CELL);cx++) {
            var anchors=RiverNetwork.forSeed(seed).headwaterAnchors(cx,cz);
            boolean near=false;
            for(var a:anchors)if(a.x()>=minX-REACH&&a.x()<=maxX+REACH&&a.z()>=minZ-REACH&&a.z()<=maxZ+REACH){near=true;break;}
            if(!near)continue;
            Path p=paths.get(cx,cz);
            if(p==EMPTY||p.maxX<minX||p.minX>maxX||p.maxZ<minZ||p.minZ>maxZ||shadowed(cx,cz,p))continue;
            for(var e:p.columns.entrySet()){
               int x=x(e.getKey()),z=z(e.getKey());
               if(x>=minX&&x<=maxX&&z>=minZ&&z<=maxZ)all.putIfAbsent(e.getKey(),e.getValue());
            }
         }
      return all.isEmpty()?null:new Overlay(all);
   }

   // Earlier source cell wins rare overlap globally, not separately per region.
   private boolean shadowed(int cx,int cz,Path p) {
      for(int zz=Math.floorDiv(p.minZ-REACH-620,CELL);zz<=Math.floorDiv(p.maxZ+REACH+620,CELL);zz++)
         for(int xx=Math.floorDiv(p.minX-REACH-620,CELL);xx<=Math.floorDiv(p.maxX+REACH+620,CELL);xx++){
         if(zz>cz||zz==cz&&xx>=cx)continue;
         boolean near=false;
         for(var a:RiverNetwork.forSeed(seed).headwaterAnchors(xx,zz))
            if(a.x()>=p.minX-REACH&&a.x()<=p.maxX+REACH&&a.z()>=p.minZ-REACH&&a.z()<=p.maxZ+REACH){near=true;break;}
         if(!near)continue;
         Path q=paths.get(xx,zz);
         if(q!=EMPTY&&q.maxX>=p.minX&&q.minX<=p.maxX&&q.maxZ>=p.minZ&&q.minZ<=p.maxZ)return true;
      }
      return false;
   }
   Path inspect(int cx,int cz){Path p=paths.get(cx,cz);return p==EMPTY||shadowed(cx,cz,p)?EMPTY:p;}
   private Path build(int cx,int cz) {
      var anchors=RiverNetwork.forSeed(seed).headwaterAnchors(cx,cz);
      if(anchors.isEmpty())return EMPTY;
      for(var a:anchors) {
         int x=(int)Math.round(a.x()),z=(int)Math.round(a.z()),level=wet(x,z);
         if(level<64||level>110||BiomeClimate.oceanWeight(seed,x,z)>.01
             ||BiomeClimate.volcanicHighlandWeight(seed,x,z)>.30)continue;
         double[] headings={0, .55,-.55,1.05,-1.05,1.55,-1.55};
         for(double offset:headings) {
            Path p=trace(x,z,level,a.upstreamBearing()+offset);
            if(p!=EMPTY)return p;
         }
      }
      return EMPTY;
   }

   private Path trace(int x0,int z0,int startLevel,double bearing) {
      List<Station> line=new ArrayList<>();
      line.add(new Station(x0,z0,startLevel,5.3,0));
      double x=x0,z=z0,dir=bearing,h=ground(x,z),lastLevel=startLevel,arc=0;
      boolean dry=false;int dryCount=0;
      for(int i=1;i<=MAX_STEPS;i++) {
         double best=Double.POSITIVE_INFINITY,bx=0,bz=0,bdir=0,bh=0,bl=0;
         boolean bDry=false;
         for(int j=-3;j<=3;j++) {
            double theta=dir+j*.23;
            if(Math.cos(theta-bearing)<.12)continue;
            double ux=Math.cos(theta),uz=Math.sin(theta),nx=x+STEP*ux,nz=z+STEP*uz;
            int ix=(int)Math.round(nx),iz=(int)Math.round(nz);
            if(BiomeClimate.oceanWeight(seed,nx,nz)>.012 || BiomeClimate.volcanicHighlandWeight(seed,nx,nz)>.32
                || nx*nx+nz*nz<1550.0*1550.0)continue;
            boolean fold=false;
            for(int k=0;k<line.size()-3;k++)if(Math.hypot(line.get(k).x-nx,line.get(k).z-nz)<15){fold=true;break;}
            if(fold)continue;
            int w=wet(ix,iz);double nh=ground(ix,iz);
            boolean ndry=w==0;
            if(dry&&!ndry || !ndry && w!=startLevel || ndry && nh<lastLevel-2.0 || ndry && nh-h>12.0)continue;
            double nextLevel=ndry?Math.max(lastLevel,Math.floor(nh)-1):startLevel;
            if(nextLevel-lastLevel>8 || nextLevel>320 || ndry && nh-lastLevel<-1.5)continue;
            double sideA=ground(nx-uz*12,nz+ux*12),sideB=ground(nx+uz*12,nz-ux*12);
            double hollow=Math.clamp(Math.min(sideA,sideB)-nh,-8,8);
            double dh=nh-h;
            double score=(ndry?Math.abs(dh-3.1)*.52:2.5)-.38*hollow+Math.abs(j)*.34
                +.70*(1-Math.cos(theta-bearing))-.025*nh;
            if(!dry&&ndry)score-=3.5;
            if(dry&&dh<-.3)score+=3.0;
            if(score<best){best=score;bx=nx;bz=nz;bdir=theta;bh=nh;bl=nextLevel;bDry=ndry;}
         }
         if(!Double.isFinite(best))break;
         arc+=Math.hypot(bx-x,bz-z);x=bx;z=bz;dir=bdir;h=bh;lastLevel=bl;
         dry=bDry;if(dry)dryCount++;
         line.add(new Station(x,z,bl,Math.max(2.35,5.3-arc/105),arc));
         if(dryCount>=15 && lastLevel-startLevel>=42 && i>=30)break;
      }
      if(dryCount<13 || lastLevel-startLevel<19 || lastLevel<101)return EMPTY;
      for(int end=line.size();end>=Math.max(14,line.size()-8);end-=3) {
         List<Station> part=new ArrayList<>(end);
         double arcEnd=line.get(end-1).arc;
         for(int k=0;k<end;k++){
            var a=line.get(k);
            part.add(new Station(a.x,a.z,a.level,TerrainNoise.lerp(5.3,1.95,Math.pow(a.arc/arcEnd,.82)),a.arc));
         }
         if(part.get(end-1).level-startLevel<19)break;
         Path p=paint(part,startLevel);
         if(p!=EMPTY)return p;
      }
      return EMPTY;
   }

   private Path paint(List<Station> line,int startLevel) {
      int minX=Integer.MAX_VALUE,minZ=minX,maxX=Integer.MIN_VALUE,maxZ=maxX;
      for(var a:line){minX=Math.min(minX,(int)Math.floor(a.x)-14);minZ=Math.min(minZ,(int)Math.floor(a.z)-14);
         maxX=Math.max(maxX,(int)Math.ceil(a.x)+14);maxZ=Math.max(maxZ,(int)Math.ceil(a.z)+14);}
      Map<Long,Column> cols=new HashMap<>();
      int wetCount=0;
      for(int z=minZ;z<=maxZ;z++)for(int x=minX;x<=maxX;x++) {
         double nearest=Double.POSITIVE_INFINITY,t=0;Station a=null,b=null;
         for(int i=1;i<line.size();i++) {
            var p=line.get(i-1);var q=line.get(i);
            double dx=q.x-p.x,dz=q.z-p.z,tt=Math.clamp(((x-p.x)*dx+(z-p.z)*dz)/(dx*dx+dz*dz),0,1);
            double d=Math.hypot(x-p.x-tt*dx,z-p.z-tt*dz);
            if(d<nearest){nearest=d;t=tt;a=p;b=q;}
         }
         if(a==null||nearest>13)continue;
         int existing=wet(x,z);double old=ground(x,z);
         if(existing>0)continue;
         double width=TerrainNoise.lerp(a.width,b.width,t);
         double arc=TerrainNoise.lerp(a.arc,b.arc,t);
         width*=.94+.10*Math.sin(arc*.21)+.05*TerrainNoise.sample(seed+13391L,x,z,28);
         double drop=b.level-a.level;
         double u=drop>=3?TerrainNoise.smooth(.19,.81,t):t;
         int level=(int)Math.round(TerrainNoise.lerp(a.level,b.level,u));
         double core=width,shoulder=width+6.0;
         if(nearest>shoulder)continue;
         double depth=1.6+1.1*(1-TerrainNoise.smooth(0,core,nearest));
         if(nearest<=core) {
            double bed=level-depth;
            if(old-bed>12 || bed-old>1.5)return EMPTY;
            cols.put(key(x,z),new Column(bed,level));wetCount++;
         } else {
            double target=Math.max(base.at(x,z).waterAt(x,z),TerrainNoise.lerp(level+0.65,old,TerrainNoise.smooth(core,shoulder,nearest)));
            if(Math.abs(target-old)>7)return EMPTY;
            if(Math.abs(target-old)>.05)cols.put(key(x,z),new Column(target,0));
         }
      }
      int falls=0;Map<Long,Column> bank=new HashMap<>();
      for(var e:cols.entrySet()) {
         var c=e.getValue();if(c.water==0)continue;
         int x=x(e.getKey()),z=z(e.getKey());
         int crest=c.water;
         for(int d=0;d<4;d++){
            var n=cols.get(key(x+DX[d],z+DZ[d]));
            if(n!=null)crest=Math.max(crest,n.water);
         }
         for(int d=0;d<4;d++) {
            int nx=x+DX[d],nz=z+DZ[d];long k=key(nx,nz);
            var n=cols.get(k);int oldWet=wet(nx,nz);
            if(oldWet>0) {
               if(oldWet!=startLevel || Math.abs(c.water-oldWet)>2)return EMPTY;
               continue;
            }
            if(n!=null && n.water>0) {
               int jump=c.water-n.water;
               if(Math.abs(jump)>3)return EMPTY;
               if(jump>=2)falls++;
               continue;
            }
            double have= n==null ? ground(nx,nz):n.height;
            if(have<crest) {
               double old=ground(nx,nz);
               if(crest-old>3.0)return EMPTY;
               var prev=bank.get(k);
               bank.put(k,new Column(Math.max(crest,prev==null?have:prev.height),0));
            }
         }
      }
      cols.putAll(bank);
      List<Long> queue=new ArrayList<>();
      java.util.HashSet<Long> seen=new java.util.HashSet<>();
      for(var e:cols.entrySet())if(e.getValue().water>0) {
         int x=x(e.getKey()),z=z(e.getKey());
         for(int d=0;d<4;d++)if(wet(x+DX[d],z+DZ[d])==startLevel&&e.getValue().water>=startLevel){if(seen.add(e.getKey()))queue.add(e.getKey());break;}
      }
      for(int i=0;i<queue.size();i++) {
         long k=queue.get(i);
         for(int d=0;d<4;d++) {
            long n=key(x(k)+DX[d],z(k)+DZ[d]);var c=cols.get(n);
            if(c!=null&&c.water>=cols.get(k).water&&seen.add(n))queue.add(n);
         }
      }
      if(seen.size()!=wetCount||wetCount<300||falls<5)return EMPTY;
      return new Path(List.copyOf(line),Map.copyOf(cols),(int)(line.getLast().level-startLevel),wetCount,falls,minX,minZ,maxX,maxZ);
   }
}

