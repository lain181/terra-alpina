package dev.terraalpina.minecraft;
import java.nio.file.*;
import java.util.*;
import java.io.*;
import java.lang.reflect.Constructor;
import com.google.gson.*;
import dev.terraalpina.terrain.*;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.*;
import net.minecraft.world.level.biome.Biome;

/** Call the mod's actual surface resolve() on real heights and keyed Minecraft holders.
 * Biome content/decorations are not instantiated: no server world, rendering or network required. */
public class BiomeLayoutSurvey {
    static final HolderOwner<Biome> owner=new HolderOwner<>(){};
    static final Map<String,Holder<Biome>> holders=new HashMap<>();
    static Holder<Biome> h(JsonObject obj,String field){
        String name=obj.get(field).getAsString();return holders.computeIfAbsent(name,k->Holder.Reference.createStandAlone(owner,
            ResourceKey.create(Registries.BIOME,Identifier.parse(k))));
    }
    static Object construct(String nested,Object... args)throws Exception{
        Class<?> c=Class.forName("dev.terraalpina.minecraft.AlpinaBiomeSource"+nested);
        Constructor<?> k=Arrays.stream(c.getDeclaredConstructors()).filter(t->t.getParameterCount()==args.length).findFirst().orElseThrow();
        k.setAccessible(true);return k.newInstance(args);
    }
    static AlpinaBiomeSource make(JsonObject src,boolean active)throws Exception{
        JsonObject lb=src.getAsJsonObject("lake_bands"),rs=src.getAsJsonObject("regions").getAsJsonObject("surface"),v=rs.getAsJsonObject("variety"),p=src.getAsJsonObject("landscape_biomes");
        var bands=construct("$LakeBands",h(lb,"shelf"),h(lb,"shallows"),h(lb,"open"),h(lb,"deep"),h(lb,"basin"));
        var variety=new AlpinaRegions.SurfaceVariety(h(v,"mature_birch"),h(v,"cherry"),h(v,"scree"));
        var surface=new AlpinaRegions.Surface(h(rs,"birch"),h(rs,"flowers"),h(rs,"old_growth"),h(rs,"windswept"),h(rs,"snowfield"),Optional.of(variety));
        var regions=new AlpinaRegions(surface,null); // surface-only: underground resolver is not invoked
        var palette=construct("$LandscapePalette",h(p,"sea"),h(p,"deep_sea"),h(p,"rocky_shore"),h(p,"river"),h(p,"volcanic"));
        return (AlpinaBiomeSource)construct("",WorldgenConfig.Quality.STANDARD,64,17,h(src,"plains"),h(src,"forest"),h(src,"taiga"),h(src,"meadow"),h(src,"grove"),
            h(src,"rock"),h(src,"summit"),h(src,"lake"),Optional.of(bands),Optional.of(regions),Optional.of(h(src,"scottish_highlands")),active?Optional.of(palette):Optional.empty());
    }
    static String id(Holder<Biome> holder){return holder.unwrapKey().orElseThrow().identifier().toString();}
    public static void main(String[] args)throws Exception{
        SharedConstants.tryDetectVersion();Bootstrap.bootStrap();Locale.setDefault(Locale.ROOT);
        JsonObject src=JsonParser.parseString(Files.readString(Path.of(args[0]))).getAsJsonObject().getAsJsonObject("dimensions").getAsJsonObject("minecraft:overworld").getAsJsonObject("generator").getAsJsonObject("biome_source");
        Path out=Files.createDirectories(Path.of(args[1]));
        int[][] windows={{77777,7168,-2560},{2026,-8704,-7680},{12345,6656,-6144},{77777,-3328,5376},{2026,7680,4096}};
        for(int[] w:windows){
            var before=make(src,false);var after=make(src,true);
            long seed=w[0];var terrain=new TerrainGenerator(seed,new WorldgenConfig(WorldgenConfig.Quality.STANDARD,64,17));
            var climate=new ClimateEngine(seed,6);var world=new AlpinaBiomeSource.WorldTerrain(seed,terrain,climate,null,null);
            Path file=out.resolve(seed+"_"+w[1]+"_"+w[2]+".csv");
            try(PrintWriter f=new PrintWriter(Files.newBufferedWriter(file))){
                f.println("x,z,height,water,sea_weight,shore_slope,river_mask,old_id,new_id");
                int step=16,n=97;
                for(int j=0;j<n;j++)for(int i=0;i<n;i++){
                    int x=w[1]+(i-n/2)*step+2,z=w[2]+(j-n/2)*step+2;
                    var r=terrain.regionAt(x,z);String old=id(before.resolve(world,r,x,z)),next=id(after.resolve(world,r,x,z));
                    f.printf("%d,%d,%.3f,%d,%.4f,%.4f,%.4f,%s,%s%n",x,z,r.heightAt(x,z),r.waterAt(x,z),BiomeClimate.oceanWeight(seed,x,z),r.slopeAt(x,z),WorldHeightField.riverValleyMask(seed,x,z),old,next);
                }
            }
            System.out.printf("Wrote %s%n",file.getFileName());
        }
    }
}
