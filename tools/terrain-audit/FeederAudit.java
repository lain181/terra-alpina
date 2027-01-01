package dev.terraalpina.terrain;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Tests one-to-trunk topology and the actual generated column at every reach vertex. */
public final class FeederAudit {
   static void require(boolean ok,String message){if(!ok)throw new AssertionError(message);}
   public static void main(String[] args) throws Exception {
      Locale.setDefault(Locale.ROOT);
      int total=0,dry=0,rises=0,samples=0,gaps=0,wetJoins=0,dryCross=0;
      long[] seeds=Boolean.getBoolean("terrain.holdout")? new long[]{271828,-193011,117}:new long[]{12345,2026,77777};
      for(long seed:seeds){
         var terrain=new TerrainGenerator(seed,new WorldgenConfig(WorldgenConfig.Quality.STANDARD,16,17));
         var rn=RiverNetwork.forSeed(seed); var trunks=rn.collectRiversInRange(9000);
         List<RiverNetwork.RiverPath> feeds=new ArrayList<>();
         try{
            var m=RiverNetwork.class.getDeclaredMethod("collectTributariesInRange",int.class);
            @SuppressWarnings("unchecked") var f=(List<RiverNetwork.RiverPath>)m.invoke(rn,7500);
            feeds=f;
         }catch(NoSuchMethodException absent){if(!Boolean.getBoolean("terrain.baseline"))throw absent;}
         System.out.printf("seed=%d trunks=%d feeders=%d%n",seed,trunks.size(),feeds.size());
         for(var f:feeds){
            total++;var xs=f.xs();var zs=f.zs();int end=xs.length-1, matched=0;
            for(var p:trunks)for(int j=1;j<p.xs().length-1;j++){
               if(p.xs()[j]==xs[end]&&p.zs()[j]==zs[end])matched++;
            }
            require(matched==1,"Feeder does not end at exactly one interior trunk vertex");
            int prevW=-1;int runDry=0,localDry=0,localUp=0;double startStage=Double.NaN,endStage=Double.NaN;
            for(int j=0;j<=4*end;j++){
               int k=Math.min(end-1,j/4);double t=j/4.0-k;
               int x=(int)Math.round(xs[k]+(xs[k+1]-xs[k])*t),z=(int)Math.round(zs[k]+(zs[k+1]-zs[k])*t);
               var v=new double[6];rn.sample(x,z,v);var r=terrain.regionAt(x,z);int w=r.waterAt(x,z);
               require(v[0]<v[1] && Double.isFinite(v[5]),"Centreline absent from tile sample at "+x+","+z);
               if(j==0)startStage=v[5];if(j==4*end)endStage=v[5];
               if(w>Math.floor(r.heightAt(x,z))){if(prevW>=0&&w>prevW){rises++;localUp++;System.out.printf("RISE seed=%d x=%d z=%d step=%d prev=%d w=%d ideal=%.3f halfW=%.1f%n",seed,x,z,j,prevW,w,v[5],v[1]);}prevW=w;runDry=0;if(j==4*end)wetJoins++;}
               else{
                  dry++;localDry++;prevW=-1;if(++runDry==2)gaps++;
                  double dx=xs[k+1]-xs[k],dz=zs[k+1]-zs[k],len=Math.hypot(dx,dz);boolean bypass=false;
                  for(int d=(int)(-v[1]*1.6);d<=v[1]*1.6;d++){
                     int xx=(int)Math.round(x-d*dz/len),zz=(int)Math.round(z+d*dx/len);var q=terrain.regionAt(xx,zz);
                     if(q.waterAt(xx,zz)>Math.floor(q.heightAt(xx,zz))){bypass=true;break;}
                  }
                  if(!bypass){dryCross++;System.out.printf("dry cross-section seed=%d x=%d z=%d%n",seed,x,z);}
               }
               samples++;
            }
            require(startStage>=endStage-0.1,"Reverse feeder hydraulic grade");
            System.out.printf("join seed=%d x=%.1f z=%.1f length=%d rawStage=%.2f->%.2f dry=%d uphill=%d%n",seed,xs[end],zs[end],37*end,startStage,endStage,localDry,localUp);
         }
      }
      System.out.printf("total=%d waterSamples=%d dryCentres=%d consecutiveDrySpans=%d wetJoins=%d roundedWaterRises=%d dryCrossSections=%d%n",total,samples,dry,gaps,wetJoins,rises,dryCross);
      if(!Boolean.getBoolean("terrain.baseline"))require(total>0&&wetJoins==total&&gaps==0&&rises==0&&dryCross==0,"Feeder connectivity/water regression");
   }
}
