package dev.terraalpina.terrain;

import java.io.*;
import java.util.Locale;
import java.nio.file.*;

/** Outputs identical raw 4-block grids from baseline or candidate classpaths; no game UI needed. */
public final class PocketBayColumns {
 public static void main(String[] args)throws Exception{
    Locale.setDefault(Locale.ROOT);
    Path out=Files.createDirectories(Path.of(args[0]));
    for(String line:Files.readAllLines(Path.of(args[1]))){
      if(!line.startsWith("BAY "))continue;
      String[] a=line.split("\\s+");long seed=Long.parseLong(a[1]);int cx=(int)Math.round(Double.parseDouble(a[4])),cz=(int)Math.round(Double.parseDouble(a[5]));
      var t=new TerrainGenerator(seed,new WorldgenConfig(WorldgenConfig.Quality.STANDARD,16,17));
      String stem=seed+"_"+cx+"_"+cz;
      try(var d=new DataOutputStream(new BufferedOutputStream(Files.newOutputStream(out.resolve(stem+".bin"))))){
        for(int j=-96;j<=96;j++)for(int i=-96;i<=96;i++){int x=cx+4*i,z=cz+4*j;var r=t.regionAt(x,z);d.writeShort((int)Math.floor(r.heightAt(x,z)));d.writeShort(r.waterAt(x,z));}
      }
      System.out.println("Saved "+stem);
    }
 }
}
