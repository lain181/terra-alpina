package dev.terraalpina.minecraft;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
/** Test-only Fabric entry point, not part of the playable mod. Run inside a vanilla flat
 * server to test the six actual decoded presets independently of slow full terrain synthesis. */
public final class NativeResolverProbe implements ModInitializer {
 public void onInitialize(){
  ServerLifecycleEvents.SERVER_STARTED.register(server->{
   try {
    var access=server.registryAccess();
    var presets=access.lookupOrThrow(Registries.WORLD_PRESET);
    long seed=12345;
    for(String id:new String[]{"alpine","alpine_caves_off","alpine_caves_reduced","alpine_caves_vanilla","alpine_fast","alpine_high"}){
     var preset=presets.getOrThrow(ResourceKey.create(Registries.WORLD_PRESET,Identifier.fromNamespaceAndPath("terra_alpina",id))).value();
     var gen=preset.createWorldDimensions().overworld();
     var src=(AlpinaBiomeSource)gen.getBiomeSource();boolean active=!id.equals("alpine_caves_off"); boolean contains=src.possibleBiomes().stream().anyMatch(h->h.is(Biomes.DEEP_DARK));
     if(contains!=active)throw new AssertionError(id+" possibleBiomes");
     gen.validate();  // force the native FeatureSorter rather than trusting raw biome JSON
     if(active) {
      var holder=access.lookupOrThrow(Registries.BIOME).getOrThrow(Biomes.DEEP_DARK);
      var names=gen.getBiomeGenerationSettings(holder).features().stream().flatMap(step->step.stream())
        .map(h->h.unwrapKey().orElseThrow().identifier().toString()).collect(java.util.stream.Collectors.toSet());
      if(!names.containsAll(java.util.Set.of("minecraft:sculk_vein","minecraft:sculk_patch_deep_dark")))
       throw new AssertionError(id+" filtered out sculk placed features");
      System.out.println("FEATURE_PROBE "+id+" validated: sculk_vein + sculk_patch_deep_dark");
     }
     System.out.println("REGISTRY_PROBE "+id+" possibleDeepDark="+contains);
     if(Boolean.getBoolean("alpina.test.featuresOnly") || !id.equals("alpine")&&!id.equals("alpine_caves_off"))continue;
     src.bind(seed);
     var sampler=server.overworld().getChunkSource().randomState().createClimateSampler(SamplerContext.EMPTY_UNCACHED);
     var one=src.createResolver(sampler);
     int qx=150>>2,qz=102>>2;
     var chunk=src.createResolverForChunk(sampler,qx&~3,-16,qz&~3,4,96,4);
     for(int y:new int[]{-62,-35,-34,15,84}){
      var a=one.getNoiseBiome(qx,y>>2,qz);var b=chunk.getNoiseBiome(qx,y>>2,qz);boolean deep=a.is(Biomes.DEEP_DARK);
      if(a!=b||deep!=(active&&(y==-35||y==-34)))throw new AssertionError(id+" y="+y+" direct="+a+" cache="+b);
      System.out.println("RESOLVER_PROBE "+id+" x=150 y="+y+" z=102 "+a.unwrapKey().orElseThrow().identifier());
     }
    }
    System.out.println("DEEP_DARK_NATIVE_RESOLVERS_PASS");
   } catch(Throwable t){t.printStackTrace();System.out.println("DEEP_DARK_NATIVE_RESOLVERS_FAIL");}
   server.halt(false);
  });
 }
}
