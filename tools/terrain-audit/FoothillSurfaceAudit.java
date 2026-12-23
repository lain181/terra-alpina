package dev.terraalpina.minecraft;

import dev.terraalpina.terrain.ClimateEngine;
import dev.terraalpina.terrain.RegionMap;
import dev.terraalpina.terrain.TerrainGenerator;
import dev.terraalpina.terrain.TerrainNoise;
import dev.terraalpina.terrain.WorldgenConfig;
import net.minecraft.SharedConstants;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.state.BlockState;
import java.io.PrintWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

/** Real Fabric surface blocks before biome decorations; same recipe on A and B. */
public final class FoothillSurfaceAudit {
   public static void main(String[] args) throws Exception {
      SharedConstants.tryDetectVersion();
      Bootstrap.bootStrap();
      long seed = Long.parseLong(args[0]);
      int gen = Integer.parseInt(args[1]);
      var terrain = new TerrainGenerator(seed, new WorldgenConfig(WorldgenConfig.Quality.STANDARD,56,gen));
      var climate = new ClimateEngine(seed, Math.min(6,gen));
      try (var out = new PrintWriter(Files.newBufferedWriter(Path.of(args[2])))) {
         out.println("site,x,z,y,w,shore,slope,sw,vw,old_margin,snowline,block");
         for (int i=3;i<args.length;i+=4) {
            int x = Integer.parseInt(args[i]), z = Integer.parseInt(args[i+1]);
            int half = Integer.parseInt(args[i+2]), step = Integer.parseInt(args[i+3]);
            for (int j=z-half;j<=z+half;j+=step) {
               for (int k=x-half;k<=x+half;k+=step) {
                  column(out,(i-3)/4,terrain,climate,seed,k,j);
               }
            }
         }
      }
   }

   static void column(PrintWriter out,int site,TerrainGenerator t,ClimateEngine c,long seed,int x,int z) {
      RegionMap r=t.regionAt(x,z);
      int y=SurfaceGenerator.rockTop(r,x,z), w=r.waterAt(x,z);
      double sw=r.scottishWeightAt(x,z),vw=r.volcanicWeightAt(x,z),s=r.slopeAt(x,z);
      boolean scottishPath=sw>.001||vw>.001;
      BlockState skin=scottishPath ? ScottishSurface.skin(r,c,seed,x,z,y,w,sw,vw) : SurfaceGenerator.skin(r,c,seed,x,z,y,w);
      int d=SurfaceGenerator.bedrockDepth(seed,x,z), strata=c.layered() ? SurfaceGenerator.strataAt(r,c,seed,x,z,y,skin) : SurfaceGenerator.NO_STRATA;
      BlockState block=scottishPath ? ScottishSurface.ground(skin,0,y,y,seed,x,z,d,-64,strata,sw,vw):SurfaceGenerator.ground(skin,0,y,d,-64,strata);
      double macro=TerrainNoise.sample(seed+617,x,z,37), cv=r.curvatureAt(x,z),asp=r.aspectAt(x,z);
      double grain=TerrainNoise.unit(TerrainNoise.hash((seed+7031)^(y*341873128712L),x,z));
      double border=0.28*TerrainNoise.sample(seed+7001,x,z,28)+0.16*TerrainNoise.sample(seed+7002,x,z,9)+0.12*(grain-.5);
      double limit=TerrainNoise.lerp(1.06,0.86,TerrainNoise.smooth(230.0,340.0,y))+.14*macro+Math.clamp(-cv*.14,-.14,.16)+asp*.07;
      if(scottishPath && sw+vw+border>=.48) {
         limit=vw/Math.max(.001,sw+vw)+border*.45>=.50 ? .62 :
            TerrainNoise.lerp(.68,.54,TerrainNoise.smooth(110.0,210.0,y))+.08*TerrainNoise.sample(seed+7019,x,z,15)+.06*(grain-.5);
      }
      double localSnow=ScottishSurface.effectiveSnowLine(c,x,z,Math.min(1,sw+vw))-Math.clamp(-cv*28-r.detailAt(x,z)*6,-44,82)+asp*22+7*macro;
      out.printf(Locale.ROOT,"%d,%d,%d,%d,%d,%d,%.4f,%.4f,%.4f,%.4f,%.2f,%s%n",site,x,z,y,w,r.shoreLevelAt(x,z),s,sw,vw,s-limit,localSnow,BuiltInRegistries.BLOCK.getKey(block.getBlock()));
   }
}
