package terraqa;
import java.io.*;
import java.nio.file.*;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.tags.FluidTags;
/** Check physical blocks in FULL chunks, not hydrology's proposed/virtual water. */
public final class LakeProbe implements ModInitializer {
 public void onInitialize(){ServerLifecycleEvents.SERVER_STARTED.register(server->{try{
  var world=server.overworld();var chunks=world.getChunkSource();long seed=world.getSeed();
  if(seed!=Long.getLong("terra.test.seed",654L)||!chunks.getGenerator().getClass().getName().endsWith(".AlpinaChunkGenerator"))throw new AssertionError("unexpected seed or generator");
  int count=0;
  try(var out=Files.newBufferedWriter(Path.of("lake-surface.tsv"))){
   out.write("label\tx\tz\ttargetStage\tsurfaceY\twaterAtStageMinus1\tblockBelowStage\tbiome\tstatus\n");
   for(String line:Files.readAllLines(Path.of("samples.tsv"))){
    if(line.isBlank()||line.startsWith("#"))continue;String[] a=line.trim().split("\\s+");int x=Integer.parseInt(a[1]),z=Integer.parseInt(a[2]),y=Integer.parseInt(a[3]);
    var c=chunks.getChunk(x>>4,z>>4,ChunkStatus.FULL,true);int top=c.getHeight(Heightmap.Types.WORLD_SURFACE,x,z);
    var s=c.getBlockState(new BlockPos(x,y-1,z));boolean wet=s.getFluidState().is(FluidTags.WATER);var bh=c.getNoiseBiome(x>>2,Math.max(top,y)>>2,z>>2);
    if(!c.getPersistedStatus().equals(ChunkStatus.FULL))throw new AssertionError("wrong chunk status");
    out.write(a[0]+"\t"+x+"\t"+z+"\t"+y+"\t"+top+"\t"+wet+"\t"+s+"\t"+bh.unwrapKey().orElseThrow().identifier()+"\t"+c.getPersistedStatus()+"\n");out.flush();
    if(a[4].equals("wet")&&(!wet||top<y-1||top>y+2))throw new AssertionError("water missing at "+a[0]+": "+s+", surface "+top);
    if(a[4].equals("dry")&&wet)throw new AssertionError("unexpected water "+a[0]);
    count++;
   }
  }
  if(count<1)throw new AssertionError("no samples");
  System.out.println("LAKE-CHECK SUCCESS native seed="+seed+" points="+count+" generator="+chunks.getGenerator().getClass().getSimpleName());
 }catch(Throwable t){System.err.println("LAKE-CHECK ERROR "+t);t.printStackTrace();}});}
}
