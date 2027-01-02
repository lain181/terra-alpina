package terraqa;
import java.util.*;
import java.io.*;
import java.nio.file.*;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import dev.terraalpina.terrain.*;
public final class SurfaceProbe implements ModInitializer {
 public void onInitialize(){ServerLifecycleEvents.SERVER_STARTED.register(server->{try{
   var level=server.overworld();var src=level.getChunkSource();
   if(level.getSeed()!=Long.getLong("terra.test.seed",654L))throw new AssertionError("wrong seed "+level.getSeed());
   if(!src.getGenerator().getClass().getName().contains("AlpinaChunkGenerator"))throw new AssertionError("wrong preset "+src.getGenerator());
   long t0=System.nanoTime();var coords=List.of(new int[]{0,0},new int[]{1408,304},new int[]{1440,320},new int[]{1472,320},new int[]{1520,336},new int[]{1808,672});
   int n=0;
   try(var out=Files.newBufferedWriter(Path.of("surface.tsv"))){
    out.write("x\tz\tground\ty\tbiome\tblock\tstatus\n");
    for(var v:coords){int ox=v[0],oz=v[1];var chunk=src.getChunk(ox>>4,oz>>4,ChunkStatus.FULL,true);
      for(int z=oz+2;z<oz+16;z+=4)for(int x=ox+2;x<ox+16;x+=4){
       int h=chunk.getHeight(Heightmap.Types.OCEAN_FLOOR,x,z),y=chunk.getHeight(Heightmap.Types.WORLD_SURFACE,x,z);
       var holder=chunk.getNoiseBiome(x>>2,Math.max(h,y)>>2,z>>2);
       var b=chunk.getBlockState(new BlockPos(x,y,z));
       out.write(x+"\t"+z+"\t"+h+"\t"+y+"\t"+holder.unwrapKey().orElseThrow().identifier()+"\t"+b+"\t"+chunk.getPersistedStatus()+"\n");
       if(!chunk.getPersistedStatus().equals(ChunkStatus.FULL))throw new AssertionError("not FULL "+chunk.getPersistedStatus());
       n++;
      }out.flush();System.out.println("ALPINA-CHECK loaded FULL at "+ox+","+oz);
    }
   }
   if(n!=96)throw new AssertionError("expected 96 measured columns");
   System.out.println("ALPINA-CHECK SUCCESS native seed="+level.getSeed()+" "+src.getGenerator().getClass().getSimpleName()+" "+n+" columns "+((System.nanoTime()-t0)/1e9)+" seconds");
 }catch(Throwable t){System.err.println("ALPINA-CHECK ERROR "+t);t.printStackTrace();}});}
}
