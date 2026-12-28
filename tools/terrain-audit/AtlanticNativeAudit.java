package dev.terraalpina.minecraft;
import dev.terraalpina.terrain.*;
import java.util.*;import java.io.*;import java.nio.file.*;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Native selectors invoked by actual chunk fill, not a texture mock-up or
 * gameplay screenshot. Sample the correct A/B Y of each inherited column. */
public class AtlanticNativeAudit {
 static String id(BlockState b){return BuiltInRegistries.BLOCK.getKey(b.getBlock()).toString().replace("minecraft:","");}
 static BlockState top(TerrainGenerator t,RegionMap r,ClimateEngine c,long seed,int x,int z,int y,int w,double sw,double vw){
    BlockState b=CliffTalus.originalGround(r,c,seed,x,z,y,w,sw,vw);
    return ColumnMicrodetails.top(t,r,c,seed,x,z,y,w,sw,vw,b);
 }
 static boolean green(BlockState b){return b.is(Blocks.GRASS_BLOCK)||b.is(Blocks.MOSS_BLOCK);}
 static boolean dark(BlockState b){return b.is(Blocks.BASALT)||b.is(Blocks.SMOOTH_BASALT)||b.is(Blocks.BLACKSTONE)||b.is(Blocks.DEEPSLATE)||b.is(Blocks.COBBLED_DEEPSLATE);}
 static boolean rock(BlockState b){return dark(b)||b.is(Blocks.STONE)||b.is(Blocks.ANDESITE)||b.is(Blocks.TUFF)||b.is(Blocks.GRANITE)||b.is(Blocks.DIORITE)||b.is(Blocks.COBBLESTONE)||b.is(Blocks.MOSSY_COBBLESTONE)||b.is(Blocks.GRAVEL);}
 static void scan(long seed,int cx,int cz,int r,int step,Path result)throws Exception{
    var a=new TerrainGenerator(seed,new WorldgenConfig(WorldgenConfig.Quality.STANDARD,56,23));var b=new TerrainGenerator(seed,new WorldgenConfig(WorldgenConfig.Quality.STANDARD,56,24));
    var ca=new ClimateEngine(seed,23,a);var cb=new ClimateEngine(seed,24,b);
    int n=0,wet=0,green0=0,green1=0,gray0=0,gray1=0,dark0=0,dark1=0,snow0=0,snow1=0,steep0=0,steep1=0,wetMat=0,thermal=0,thermalMat=0,changed=0,snowVolc0=0,snowVolc1=0;
    var cover0=new TreeMap<String,Integer>();var cover1=new TreeMap<String,Integer>();
    try(PrintWriter csv=new PrintWriter(Files.newBufferedWriter(result))){
       csv.println("x,z,y0,y1,w0,w1,weight,material0,material1,slope0,slope1,sw,vw,bw,cover0,cover1,stand");
       for(int z=cz-r;z<=cz+r;z+=step)for(int x=cx-r;x<=cx+r;x+=step){
          RegionMap ra=a.regionAt(x,z),rb=b.regionAt(x,z);
          int y0=SurfaceGenerator.rockTop(ra,x,z),y1=SurfaceGenerator.rockTop(rb,x,z),w0=ra.waterAt(x,z),w1=rb.waterAt(x,z);
          double sw0=ra.scottishWeightAt(x,z),vw0=ra.volcanicWeightAt(x,z),sw1=rb.scottishWeightAt(x,z),vw1=rb.volcanicWeightAt(x,z),bw=rb.borealPlainWeightAt(x,z);
          BlockState m0=top(a,ra,ca,seed,x,z,y0,w0,sw0,vw0),m1=top(b,rb,cb,seed,x,z,y1,w1,sw1,vw1);
          double f=rb.atlanticReliefWeight(x,z),g0=ra.slopeAt(x,z),g1=rb.slopeAt(x,z);
          if(m0!=m1)changed++;
          if(w0>y0){wet++;if(m0!=m1)wetMat++;}
          if(vw0>.35 && WorldHeightField.geothermalBasinMask(seed,x,z)>.16){thermal++;if(m0!=m1)thermalMat++;}
          if(w0<=y0 && f>.2){
             if(green(m0))green0++;if(green(m1))green1++;
             if(rock(m0)&&!dark(m0))gray0++;if(rock(m1)&&!dark(m1))gray1++;
             if(dark(m0))dark0++;if(dark(m1))dark1++;
             if(m0.is(Blocks.SNOW_BLOCK))snow0++;if(m1.is(Blocks.SNOW_BLOCK))snow1++;
             if(g0>.95&&rock(m0))steep0++;if(g1>.95&&rock(m1))steep1++;
          }
          String k0="NA",k1="NA";
          if(Math.floorMod(x-(cx-r),step*2)==0&&Math.floorMod(z-(cz-r),step*2)==0){
             k0=LandscapeEcology.cover(seed,ca,a,ra,x,z,ra.heightAt(x,z),w0).name();
             k1=LandscapeEcology.cover(seed,cb,b,rb,x,z,rb.heightAt(x,z),w1).name();
             cover0.merge(k0,1,Integer::sum);cover1.merge(k1,1,Integer::sum);
          }
          double stand=f>.2?AtlanticReliefProfile.woodland(seed,x,z,y1,g1,rb.curvatureAt(x,z),ScottishSurface.effectiveSnowLine(cb,x,z,sw1),rb.coastalSeaWeightAt(x,z)):0;
          csv.printf(Locale.ROOT,"%d,%d,%d,%d,%d,%d,%.5f,%s,%s,%.4f,%.4f,%.4f,%.4f,%.4f,%s,%s,%.5f%n",x,z,y0,y1,w0,w1,f,id(m0),id(m1),g0,g1,sw1,vw1,bw,k0,k1,stand);n++;
       }
    }
    System.out.printf(Locale.ROOT,"seed=%d site=%d,%d n=%d changedMaterials=%d green %d->%d grey %d->%d dark %d->%d snow %d->%d steepRock %d->%d wet=%d changedWetMaterial=%d thermal=%d changedThermalMaterial=%d%n",seed,cx,cz,n,changed,green0,green1,gray0,gray1,dark0,dark1,snow0,snow1,steep0,steep1,wet,wetMat,thermal,thermalMat);
    System.out.println("cover "+cover0+" -> "+cover1);
 }
 public static void main(String[] args)throws Exception{
    SharedConstants.tryDetectVersion();Bootstrap.bootStrap();
    scan(Long.parseLong(args[0]),Integer.parseInt(args[1]),Integer.parseInt(args[2]),Integer.parseInt(args[3]),Integer.parseInt(args[4]),Path.of(args[5]));
 }
}
