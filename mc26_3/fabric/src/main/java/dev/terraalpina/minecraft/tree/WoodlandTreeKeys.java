package dev.terraalpina.minecraft.tree;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.levelgen.feature.Feature;

/** Route only explicitly redesigned wild trees in the ecosystem generation. */
public final class WoodlandTreeKeys {
   private static final Map<ResourceKey<Feature>, ResourceKey<Feature>> ECOLOGY = variants("_ecology");

   private static final Map<ResourceKey<Feature>, ResourceKey<Feature>> CLEAN = cleanConifers("_clean");
   private static final Map<ResourceKey<Feature>,ResourceKey<Feature>> STAND = cleanConifers("_stand");

   private static final Map<ResourceKey<Feature>, ResourceKey<Feature>> FIELD = fieldTrees();

   private static Map<ResourceKey<Feature>, ResourceKey<Feature>> fieldTrees() {
      Map<ResourceKey<Feature>, ResourceKey<Feature>> result = new HashMap<>();
      for (String id : new String[]{"ridge_pine","open_pine","crowned_pine","village_pine","valley_birch","bent_birch","valley_aspen","golden_poplar","autumn_larch","golden_larch","meadow_oak","autumn_maple"})
         result.put(key(id), key(id + "_field"));
      return Map.copyOf(result);
   }

   private static Map<ResourceKey<Feature>, ResourceKey<Feature>> cleanConifers(String suffix) {
      Map<ResourceKey<Feature>, ResourceKey<Feature>> result = new HashMap<>();
      for (String name : new String[]{"alpine_spruce","branched_spruce","dense_spruce","young_spruce",
         "tower_spruce","windswept_conifer","slope_conifer"})
         result.put(key(name), key(name + suffix));
      return Map.copyOf(result);
   }

   private WoodlandTreeKeys() {}

   public static ResourceKey<Feature> forEcosystems(ResourceKey<Feature> old, boolean ecosystems) {
      return ecosystems ? ECOLOGY.getOrDefault(old, old) : old;
   }

   public static ResourceKey<Feature> forGeneration(ResourceKey<Feature> old, int generation) {
      // Alpha18 uses Gen28. Old saves serialized with earlier generations retain their exact routing.
      // Same spruce geometry as before. Gen28 also allows natural-width bark at the foot.
      if (generation >= 28) {
         var spruce = STAND.get(old);
         if (spruce != null) return spruce;
         var field = FIELD.get(old);
         if (field != null) return field;
      }
      if (generation >= 22) {
         var clean = CLEAN.get(old);
         if (clean != null) return clean;
      }
      return forEcosystems(old, generation >= 18);
   }

   private static Map<ResourceKey<Feature>, ResourceKey<Feature>> variants(String suffix) {
      Map<ResourceKey<Feature>, ResourceKey<Feature>> result = new HashMap<>();
      for (String id : new String[]{
         "alpine_spruce", "branched_spruce", "dense_spruce", "young_spruce", "tower_spruce",
         "ridge_pine", "open_pine", "crowned_pine", "valley_birch", "bent_birch",
         "windswept_conifer", "slope_conifer", "autumn_larch", "golden_larch",
         "meadow_oak", "autumn_maple", "golden_poplar", "valley_aspen"
      }) {
         result.put(key(id), key(id + suffix));
      }
      return Map.copyOf(result);
   }

   private static ResourceKey<Feature> key(String name) {
      return ResourceKey.create(Registries.FEATURE, Identifier.fromNamespaceAndPath("terra_alpina", name));
   }
}
