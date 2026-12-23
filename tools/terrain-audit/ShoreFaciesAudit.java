package dev.terraalpina.minecraft;
import dev.terraalpina.terrain.*;
import java.util.*;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.state.BlockState;

/** Actual dry top-block palette, not a biome map. Arguments: seed, followed by cx cz radius triplets. */
public final class ShoreFaciesAudit {
 public static void main(String[] args){
  SharedConstants.tryDetectVersion();Bootstrap.bootStrap();
  long seed=Long.parseLong(args[0]);var t=new TerrainGenerator(seed,new WorldgenConfig(WorldgenConfig.Quality.STANDARD,56,17));
  var c=new ClimateEngine(seed,6);for(int i=1;i<args.length;i+=3)scan(t,c,seed,Integer.parseInt(args[i]),Integer.parseInt(args[i+1]),Integer.parseInt(args[i+2]));
 }
 static void scan(TerrainGenerator t,ClimateEngine c,long seed,int cx,int cz,int rad){
  int[] n=new int[3];int wet=0,wetChanged=0,total=0;TreeSet<String> sites=new TreeSet<>();
  Map<Long,Integer> centers=new HashMap<>();
  for(int z=cz-rad;z<=cz+rad;z+=2)for(int x=cx-rad;x<=cx+rad;x+=2){
    var r=t.regionAt(x,z);int y=SurfaceGenerator.rockTop(r,x,z),w=r.waterAt(x,z);
    if(w>y)wet++;if(y<63||y>68)continue;
    double sw=r.scottishWeightAt(x,z),vw=r.volcanicWeightAt(x,z);
    BlockState sk=sw>.001||vw>.001?ScottishSurface.skin(r,c,seed,x,z,y,w,sw,vw):SurfaceGenerator.skin(r,c,seed,x,z,y,w);
    int d=SurfaceGenerator.bedrockDepth(seed,x,z),strata=c.layered()?SurfaceGenerator.strataAt(r,c,seed,x,z,y,sk):SurfaceGenerator.NO_STRATA;
    BlockState a=sw>.001||vw>.001?ScottishSurface.ground(sk,0,y,y,seed,x,z,d,-64,strata,sw,vw):SurfaceGenerator.ground(sk,0,y,d,-64,strata);
    BlockState b=ShoreMicrofacies.skin(t,r,c,seed,x,z,y,w,sw,vw,a);total++;if(a==b)continue;
    int k=MarinePocketFrame.facies(t,seed,x,z);n[k]++;
    if(w>y)wetChanged++;
    long cell=((long)(x>>5)<<32)|(z>>5&0xffffffffL);if(!centers.containsKey(cell)){
        centers.put(cell,k);sites.add(String.format(Locale.ROOT,"SITE,%d,%d,%d,%d,%d,%s,%s",k,seed,x,y,z,BuiltInRegistries.BLOCK.getKey(a.getBlock()),BuiltInRegistries.BLOCK.getKey(b.getBlock())));
    }
  }
  System.out.printf("AREA,%d,%d,%d,%d,sampled=%d,wet=%d,nearSea=%d,joint=%d,shingle=%d,wetChanged=%d%n",seed,cx,cz,rad,(rad+1)*(rad+1),wet,total,n[1],n[2],wetChanged);
  if(wetChanged!=0)throw new AssertionError("Replaced an underwater block");
  for(String site:sites)System.out.println(site);
 }
}
