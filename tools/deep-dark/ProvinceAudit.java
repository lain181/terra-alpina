package dev.terraalpina.minecraft;
import dev.terraalpina.terrain.*;
/** Java-only invariants plus optional probe of real terrain/cave plan for a short native witness. */
public final class ProvinceAudit {
 public static void main(String[] args){
  long seed=args.length==0?12345:Long.parseLong(args[0]); long bands=0, eligible=0, total=0, city=0;
  for (int z=-2046;z<=2046;z+=8) for(int x=-2046;x<=2046;x+=8){
   int b=DeepDarkProvince.band(seed,x,z,112,0);if(b!=DeepDarkProvince.band(seed,x,z,112,0))throw new AssertionError("unstable");
   if(DeepDarkProvince.band(seed,x,z,50,63)!=0 || DeepDarkProvince.band(seed,x,z,61,63)!=0)throw new AssertionError("surface-water overlap");
   if(b!=0){bands++;if(DeepDarkProvince.contains(b,-26))city++;}
   for(int y=-62;y<=66;y+=4){boolean in=DeepDarkProvince.contains(b,y);if(in&&(y<-52||y>-10))throw new AssertionError("depth");if(in)eligible++;total++;}
  }
  System.out.printf("seed=%d, deep_bands=%d/262144, allowed_at_city_y=%d, occupied_quarts=%d/%d%n",seed,bands,city,eligible,total);
  if(bands<=1600||bands>=70000||city==0)throw new AssertionError("prevalence");
  if(args.length<2)return;
  var config=new WorldgenConfig(WorldgenConfig.Quality.STANDARD,16,WorldgenConfig.LAKE_FLANKS);
  var t=new TerrainGenerator(seed,config);var c=new KarstCaves(seed,t,16,true,true,true,true,true);
  // Search outward over actual underground karst cavities; use top height+hydrology and body check, not a guessed site.
  int span=Integer.parseInt(args[1]), wanted=args.length<3?1:Integer.parseInt(args[2]); int shown=0;
  for(int ring=0;ring<span;ring+=16)for(int z=-ring;z<=ring;z+=16)for(int x=-ring;x<=ring;x+=16){
   if(Math.abs(z)!=ring&&Math.abs(x)!=ring)continue;int bx=x+6,bz=z+6;
   int approx=DeepDarkProvince.band(seed,bx,bz,120,0);if(!DeepDarkProvince.contains(approx,-30)||!DeepDarkProvince.contains(approx,-38))continue;
   var r=t.regionAt(bx,bz);int roof=(int)Math.floor(r.heightAt(bx,bz)), w=r.waterAt(bx,bz);
   int b=DeepDarkProvince.band(seed,bx,bz,roof,w);if(!DeepDarkProvince.contains(b,-30)||!DeepDarkProvince.contains(b,-38))continue;
   var plan=c.plan(x,z);if(plan.isEmpty()||plan.top()<-48||plan.bottom()>-19)continue;
   byte[] m=new byte[47];plan.column(bx,bz,roof-15,roof-15,-55,-9,m);
   for(int i=1;i<m.length-3;i++)if(m[i]!=0&&m[i]!=4&&m[i]<5&&m[i+1]==m[i]&&m[i+2]==m[i]&&m[i-1]==0&&DeepDarkProvince.contains(b,-55+i)){
    System.out.printf("candidate %d %d %d roof=%d water=%d raw=%d%n",bx,-55+i,bz,roof,w,m[i]);
    if(++shown>=wanted)return;break;
   }
  }
 }
}
