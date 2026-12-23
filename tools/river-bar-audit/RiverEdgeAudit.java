package dev.terraalpina.minecraft;
import java.io.*;
import java.util.Locale;
import dev.terraalpina.terrain.*;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Blocks;

/** Exact reviewer grid. Bound axial run length of the existing turf outline and preserve the
 * mineral-only invariant. Also writes every pre/post material for independent panels. */
public final class RiverEdgeAudit {
  static int maxRun(boolean[][] mask) {
    int m=0,n=mask.length;
    for(int dir=0;dir<2;dir++)for(int i=1;i<n;i++){
      int run=0;
      for(int j=0;j<n;j++){
        boolean a=dir==0?mask[i][j]:mask[j][i],b=dir==0?mask[i-1][j]:mask[j][i-1];
        run=a!=b?run+1:0;m=Math.max(run,m);
      }
    }
    return m;
  }
  public static void main(String[] args)throws Exception{
    Locale.setDefault(Locale.ROOT);SharedConstants.tryDetectVersion();Bootstrap.bootStrap();
    long seed=77777;var t=new TerrainGenerator(seed,new WorldgenConfig(WorldgenConfig.Quality.STANDARD,56,17));
    var climate=new ClimateEngine(seed,6);int n=101,delta=0,damaged=0;
    boolean[][] old=new boolean[n][n],next=new boolean[n][n];
    try(var out=new PrintWriter(new File(args[0]),"UTF-8")){
      out.println("x,z,y,stage,before,after");
      for(int iz=0;iz<n;iz++)for(int ix=0;ix<n;ix++){
        int x=6847+ix,z=-5728+iz;var r=t.regionAt(x,z);
        int y=SurfaceGenerator.rockTop(r,x,z),water=r.waterAt(x,z);
        double sw=r.scottishWeightAt(x,z),vw=r.volcanicWeightAt(x,z);
        var a=RiverBarAudit.top(r,climate,seed,x,z,y,water,sw,vw);
        var b=RiverBarMaterials.skin(r,climate,seed,x,z,y,water,sw,vw,a);
        old[ix][iz]=a.is(Blocks.GRASS_BLOCK);next[ix][iz]=b.is(Blocks.GRASS_BLOCK);
        if(a!=b)delta++;if(old[ix][iz]!=next[ix][iz])damaged++;
        out.printf("%d,%d,%d,%d,%s,%s%n",x,z,y,water,RiverBarAudit.id(a),RiverBarAudit.id(b));
      }
    }
    int ma=maxRun(old),mb=maxRun(next);
    System.out.printf("bank grid %dx%d changed=%d grass-flips=%d longest turf edge before=%d after=%d%n",n,n,delta,damaged,ma,mb);
    if(delta==0||damaged!=0||ma!=mb)throw new AssertionError("Turf shape is not the unchanged baseline or mineral lens absent");
  }
}
