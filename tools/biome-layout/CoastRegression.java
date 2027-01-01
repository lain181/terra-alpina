package dev.terraalpina.minecraft;
import java.nio.file.*;
import com.google.gson.*;
import dev.terraalpina.terrain.*;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;

/** Recurrence tests taken from actual sampled counterexamples; stages the real surface resolver. */
public final class CoastRegression {
  static void check(AlpinaBiomeSource src, AlpinaBiomeSource.WorldTerrain world, int x,int z, String expected) {
    var r=world.terrain().regionAt(x,z);
    String id=BiomeLayoutSurvey.id(src.resolve(world,r,x,z));
    boolean flooded=r.waterAt(x,z)>r.heightAt(x,z);
    boolean ok=switch(expected){
      case "dry-inland" -> !flooded && !id.equals("minecraft:stony_shore");
      case "lake" -> flooded && id.startsWith("terra_alpina:lake_");
      case "sea" -> flooded && id.endsWith("cold_ocean");
      case "shore" -> !flooded && id.equals("minecraft:stony_shore");
      default -> false;
    };
    if(!ok)throw new AssertionError(world.seed()+" "+x+","+z+" expected "+expected+" got "+id+" flooded="+flooded);
    System.out.println(world.seed()+" "+x+","+z+" "+id);
  }
  static AlpinaBiomeSource.WorldTerrain world(long seed){return new AlpinaBiomeSource.WorldTerrain(seed,new TerrainGenerator(seed,new WorldgenConfig(WorldgenConfig.Quality.STANDARD,64,17)),new ClimateEngine(seed,6),null,null);}
  public static void main(String[] args)throws Exception{
    SharedConstants.tryDetectVersion();Bootstrap.bootStrap();
    var json=JsonParser.parseString(Files.readString(Path.of(args[0]))).getAsJsonObject().getAsJsonObject("dimensions").getAsJsonObject("minecraft:overworld").getAsJsonObject("generator").getAsJsonObject("biome_source");
    var src=BiomeLayoutSurvey.make(json,true);var a=world(77777);var b=world(2026);
    check(src,a,4562,482,"dry-inland");check(src,a,7314,-3406,"dry-inland");
    check(src,a,5090,1986,"lake");check(src,b,-9302,-9382,"lake");
    // The river pass drowned the former edge at 9074,-4494. The functioning dry shore moved 36 blocks.
    check(src,a,9074,-4494,"sea");check(src,a,9106,-4510,"shore");check(src,a,9970,-3262,"sea");
    // Interleaving worlds and resolving the same lake after an offshore call must not change its category.
    check(src,b,-9302,-9382,"lake");check(src,a,5090,1986,"lake");
  }
}
