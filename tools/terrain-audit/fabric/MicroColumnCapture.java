package dev.terraalpina.minecraft;

import dev.terraalpina.terrain.*;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.GZIPOutputStream;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.block.state.BlockState;

/** Exercise the production getBaseColumn without opening a world or reading user data.
 * Absent biome holders are intentionally not resolved: registry/decoration belong to
 * the real Fabric smoke. Pointwise full columns are saved, not merely a hash. */
public final class MicroColumnCapture {
    public static void main(String[] args)throws Exception {
        SharedConstants.tryDetectVersion(); Bootstrap.bootStrap();
        var bc=AlpinaBiomeSource.class.getDeclaredConstructors()[0];bc.setAccessible(true);
        var gc=AlpinaChunkGenerator.class.getDeclaredConstructors()[0];gc.setAccessible(true);
        var access=LevelHeightAccessor.create(-64,768);
        Path folder=Path.of(args[0]);Files.createDirectories(folder);
        var pal=new LinkedHashMap<String,Integer>();var stateIds=new IdentityHashMap<BlockState,Integer>();
        var bySeed=new HashMap<Long,AlpinaChunkGenerator>();long n=0;
        for(String row:Files.readAllLines(Path.of(args[1]))) {
            if(row.isBlank()||row.startsWith("#"))continue;
            String[] f=row.trim().split("\\s+");String label=f[0];long seed=Long.parseLong(f[1]);
            int x0=Integer.parseInt(f[2]),z0=Integer.parseInt(f[3]),width=Integer.parseInt(f[4]),step=Integer.parseInt(f[5]);
            var generator=bySeed.get(seed);
            if(generator==null){Object[] params={WorldgenConfig.Quality.STANDARD,56,Integer.parseInt(args[2]),null,null,null,null,null,null,null,null,Optional.empty(),Optional.empty(),Optional.empty(),Optional.empty()};
                var bs=(AlpinaBiomeSource)bc.newInstance(params);bs.bind(seed);generator=(AlpinaChunkGenerator)gc.newInstance(bs,CaveMode.ALPINA);bySeed.put(seed,generator);}
            long timer=System.nanoTime();boolean reverse=args.length>3&&args[3].equals("reverse");
            try(var out=new DataOutputStream(new BufferedOutputStream(new GZIPOutputStream(Files.newOutputStream(folder.resolve(label+".bin.gz")))))){
                out.writeInt(width);out.writeInt(step);out.writeInt(x0);out.writeInt(z0);
                for(int i=0;i<width*width;i++){int j=reverse?width*width-1-i:i,x=x0+step*(j%width),z=z0+step*(j/width);
                    var col=generator.getBaseColumn(x,z,access,null);
                    int floor=generator.getBaseHeight(x,z,Heightmap.Types.OCEAN_FLOOR_WG,access,null)-1;
                    int surface=generator.getBaseHeight(x,z,Heightmap.Types.WORLD_SURFACE_WG,access,null)-1;
                    out.writeInt(j);out.writeShort(floor);out.writeShort(surface);
                    int last=-1,run=0;
                    for(int y=-64;y<704;y++){
                       BlockState v=col.getBlock(y);Integer cached=stateIds.get(v);
                       if(cached==null){String name=BuiltInRegistries.BLOCK.getKey(v.getBlock()).toString();int bracket=v.toString().indexOf(\u0027[\u0027);if(bracket>=0)name+=v.toString().substring(bracket);cached=pal.computeIfAbsent(name,k->pal.size());stateIds.put(v,cached);}int id=cached;
                       if(id!=last&&run>0){out.writeShort(run);out.writeShort(last);run=0;}last=id;run++;}
                    out.writeShort(run);out.writeShort(last);out.writeShort(0);n++;
                }
            }
            System.out.printf(Locale.ROOT,"%s %d columns in %.2fs%n",label,width*width,(System.nanoTime()-timer)/1e9);
        }
        try(var w=Files.newBufferedWriter(folder.resolve("palette.tsv"))){for(var e:pal.entrySet())w.write(e.getValue()+"\t"+e.getKey()+"\n");}
        System.out.println("Captured "+n+" complete pre-decoration columns.");
    }
}