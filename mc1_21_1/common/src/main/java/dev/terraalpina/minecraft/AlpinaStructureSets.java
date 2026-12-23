package dev.terraalpina.minecraft;

import java.util.Optional;
import java.util.stream.Stream;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Holder.Reference;
import net.minecraft.core.HolderSet.Named;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.levelgen.structure.StructureSet;

record AlpinaStructureSets(HolderLookup<StructureSet> source, ResourceKey<StructureSet> excluded) implements HolderLookup<StructureSet> {
   private static final ResourceKey<StructureSet> VANILLA_TRIALS = ResourceKey.create(
      Registries.STRUCTURE_SET, ResourceLocation.withDefaultNamespace("trial_chambers")
   );
   private static final ResourceKey<StructureSet> ALPINE_TRIALS = ResourceKey.create(
      Registries.STRUCTURE_SET, ResourceLocation.fromNamespaceAndPath("terra_alpina", "trial_chambers")
   );

   static HolderLookup<StructureSet> replaceTrials(HolderLookup<StructureSet> source) {
      return (HolderLookup<StructureSet>)(source.get(ALPINE_TRIALS).isPresent() ? new AlpinaStructureSets(source, VANILLA_TRIALS) : source);
   }

   static HolderLookup<StructureSet> useVanillaTrials(HolderLookup<StructureSet> source) {
      return new AlpinaStructureSets(source, ALPINE_TRIALS);
   }

   public Stream<Reference<StructureSet>> listElements() {
      return this.source.listElements().filter(set -> !set.is(this.excluded));
   }

   public Stream<Named<StructureSet>> listTags() {
      return this.source.listTags();
   }

   public Optional<Reference<StructureSet>> get(ResourceKey<StructureSet> key) {
      return this.source.get(key);
   }

   public Optional<Named<StructureSet>> get(TagKey<StructureSet> tag) {
      return this.source.get(tag);
   }
}
