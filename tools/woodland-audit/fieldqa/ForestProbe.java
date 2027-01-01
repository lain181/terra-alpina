package dev.terraalpina.qa;
import java.io.*;
import java.util.*;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.*;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

public final class ForestProbe implements ModInitializer {
  static ResourceKey<Feature> key(String s){return ResourceKey.create(Registries.FEATURE,Identifier.fromNamespaceAndPath("terra_alpina",s));}
  static final List<String> F=List.of("ridge_pine","open_pine","crowned_pine","village_pine","valley_birch","bent_birch","valley_aspen","golden_poplar","autumn_larch","golden_larch","meadow_oak","autumn_maple");
  public void onInitialize(){ServerLifecycleEvents.SERVER_STARTED.register(s->{
    try(var out=new PrintWriter("specimens.tsv"); var stats=new PrintWriter("placements.tsv")){
      var w=s.overworld();var reg=w.registryAccess().lookupOrThrow(Registries.FEATURE);long nanos=0;int total=0;
      // This is a private synthetic flat test plot, not code distributed with the mod.
      boolean baseline=Boolean.getBoolean("forest.baseline");
      var spruce=List.of("alpine_spruce","dense_spruce","tower_spruce","young_spruce","branched_spruce","slope_conifer","windswept_conifer");
      long[][] selected=new long[2][7];
      for(int row=baseline?5:0;row<(baseline?6:13);row++)for(int col=0;col<((row==4||row==5||row>=8)?7:F.size());col++){
        String id=(row==5||row>=8?spruce.get(col):row==4?List.of("alpine_spruce","dense_spruce","tower_spruce","golden_poplar","ridge_pine","valley_birch","valley_aspen").get(col):F.get(col));
        String suff=row>=11?"_clean":row>=8?"_stand":row==5?"_clean":row<3||row>=6?"_field":row==3?(id.equals("village_pine")?"":"_ecology"):col<3?"_clean":"_field";String feature=id+suff;
        int x=col*32+15,z=row*32+15,y=110;
        // Exact chunk-border test coordinates x=z=15 mod 16; every wide crown crosses a border.
        for(int dx=-7;dx<=7;dx++)for(int dz=-7;dz<=7;dz++)w.setBlock(new BlockPos(x+dx,y-1,z+dz),Blocks.GRASS_BLOCK.defaultBlockState(),2);
        // Keep a real stone column in the expected crown, testing that the feature never overgrows it.
        if(row==4&&col>=3)for(int yy=y+3;yy<=y+38;yy++)w.setBlock(new BlockPos(x+(col==3?1:4),yy,z),Blocks.STONE.defaultBlockState(),2);
        var pos=new BlockPos(x,y,z);long before=System.nanoTime();
        long seed=row>=11?selected[row-11][col]:654L+(row==3?0:row==8?5:row)*47157L+col*13L;
        boolean placed=reg.getOrThrow(key(feature)).value().place(w,w.getChunkSource().getGenerator(),RandomSource.create(seed),pos);
        if(row==6 || row==7 || row==9 || row==10){
          // Dedicated side-by-side natural draws: sample real feature seeds until each species
          // has one ordinary bark base and one post base. Rows 0–2 are the unfiltered sample.
          int attempts=0;boolean wantBark=row==6||row==9;
          while(!placed || w.getBlockState(pos).is(BlockTags.LOGS)!=wantBark){
            if(++attempts>96)throw new AssertionError("no mixed stem for "+feature+" row="+row);
            for(int dy=0;dy<45;dy++)for(int dx=-6;dx<=6;dx++)for(int dz=-6;dz<=6;dz++){
              var bp=pos.offset(dx,dy,dz);if(!w.getBlockState(bp).isAir())w.setBlock(bp,Blocks.AIR.defaultBlockState(),2);
            }
            placed=reg.getOrThrow(key(feature)).value().place(w,w.getChunkSource().getGenerator(),RandomSource.create(seed+attempts*179L),pos);
          }
          if(row==9 || row==10)selected[row-9][col]=seed+attempts*179L;
        }
        nanos+=System.nanoTime()-before; if(row==4&&col==3){
          if(placed||!w.getBlockState(pos).isAir())throw new AssertionError("expected refusal on obstructed centre");
          System.out.println("FOREST PROBE PASS refused obstructed poplar at "+pos);
          continue;
        }
        if(!placed)throw new AssertionError("not placed "+feature+" row="+row);
        if(row==4&&col>=3)for(int yy=y+3;yy<=y+38;yy++)if(!w.getBlockState(new BlockPos(x+(col==3?1:4),yy,z)).is(Blocks.STONE))throw new AssertionError("overwrote stone");
        stats.printf("%d\t%s\t%d\t%d\t%d%n",row,feature,x,y,z);total++;
        for(int dy=0;dy<48;dy++)for(int dx=-12;dx<=12;dx++)for(int dz=-12;dz<=12;dz++){
          BlockState b=w.getBlockState(pos.offset(dx,dy,dz)); if(!b.is(BlockTags.LOGS)&&!b.is(BlockTags.LEAVES)&&!b.is(BlockTags.WOODEN_FENCES))continue;
          String bi=BuiltInRegistries.BLOCK.getKey(b.getBlock()).toString();
          String d=b.hasProperty(BlockStateProperties.DISTANCE)?String.valueOf(b.getValue(BlockStateProperties.DISTANCE)):"";
          boolean pers=b.hasProperty(BlockStateProperties.PERSISTENT)&&b.getValue(BlockStateProperties.PERSISTENT);
          String axis=b.hasProperty(BlockStateProperties.AXIS)?b.getValue(BlockStateProperties.AXIS).getName():"";
          out.printf("%d\t%s\t%d\t%d\t%d\t%s\t%s\t%s\t%s%n", row,feature,dx,dy,dz,bi,d,pers,axis);
        }
      }
      if(Boolean.getBoolean("forest.bench"))BenchTrees.run(w);
      out.flush();stats.flush();w.getChunkSource().save(true);
      System.out.println("FOREST PROBE PASS native placements="+total+" msInPlacement="+nanos/1000000);
    }catch(Exception e){throw new RuntimeException(e);}
  });}
}
