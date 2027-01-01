package dev.terraalpina.qa;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
/** Local warmed GameTest only. Compare exact feature.place calls, not setup or regeneration of a whole biome. */
final class BenchTrees {
 static void run(ServerLevel w){
  int x=496,z=48,y=110;var base=new BlockPos(x,y,z);
  var registry=w.registryAccess().lookupOrThrow(Registries.FEATURE);
  for(int dx=-10;dx<=10;dx++)for(int dz=-10;dz<=10;dz++)w.setBlock(base.offset(dx,-1,dz),Blocks.GRASS_BLOCK.defaultBlockState(),2);
  List<Long> a=new ArrayList<>(),b=new ArrayList<>();int pair=0;
  for(int pass=0;pass<6;pass++)for(int i=0;i<ForestProbe.F.size();i++){
    String original=ForestProbe.F.get(i);
    for(int half=0;half<2;half++){
      boolean newer=((pair+half)&1)==0;String name=original+(newer?"_field":i==3?"":"_ecology");
      var feature=registry.getOrThrow(ForestProbe.key(name)).value();var rng=RandomSource.create(654L+pass*37+i*451);
      long t=System.nanoTime();boolean ok=feature.place(w,w.getChunkSource().getGenerator(),rng,base);long ns=System.nanoTime()-t;
      if(!ok)throw new AssertionError("bench placement "+name);
      if(pass>=2)(newer?b:a).add(ns);
      for(int dy=0;dy<45;dy++)for(int dx=-10;dx<=10;dx++)for(int dz=-10;dz<=10;dz++){
        var p=base.offset(dx,dy,dz);if(!w.getBlockState(p).isAir())w.setBlock(p,Blocks.AIR.defaultBlockState(),2);
      }
    } pair++;
  }
  Collections.sort(a);Collections.sort(b);System.out.println("FOREST BENCH N="+a.size()+"+ "+b.size()+" native place median(us) old="+a.get(a.size()/2)/1000+" new="+b.get(b.size()/2)/1000+"  p90(us) old="+a.get(a.size()*9/10)/1000+" new="+b.get(b.size()*9/10)/1000);
 }
}
