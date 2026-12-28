package dev.terraalpina.minecraft.tree;
import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.levelgen.feature.Feature;
public final class ClassicTreeRoutingAudit {
  static ResourceKey<Feature> key(String name) { return ResourceKey.create(Registries.FEATURE, Identifier.fromNamespaceAndPath("terra_alpina",name)); }
  public static void main(String[] args) {
    var names=List.of("alpine_spruce", "branched_spruce", "dense_spruce", "young_spruce", "tower_spruce",
       "ridge_pine", "open_pine", "crowned_pine", "valley_birch", "bent_birch",
       "windswept_conifer", "slope_conifer", "autumn_larch", "golden_larch",
       "meadow_oak", "autumn_maple", "golden_poplar", "valley_aspen");
    int n=0;
    for(int g=1;g<=26;g++) {
      for(String name:names) {
        var actual=WoodlandTreeKeys.forGeneration(key(name), g);
        boolean redesign = name.endsWith("_spruce") || name.equals("windswept_conifer") || name.equals("slope_conifer");
        var expected=key(name+(g>=22 && redesign ? "_clean" : g>=18 ? "_ecology" : ""));
        if(!actual.equals(expected)) throw new AssertionError(g+" "+name+" "+actual);
        n++;
      }
      if(!WoodlandTreeKeys.forGeneration(key("unlisted"),g).equals(key("unlisted"))) throw new AssertionError("unlisted");
      n++;
    }
    System.out.println("PASS "+n+" native ResourceKey routing assertions, 7 clean spruce choices, 11 preserved families, 26 generations");
  }
}
