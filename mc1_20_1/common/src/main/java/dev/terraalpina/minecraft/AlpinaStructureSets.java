package dev.terraalpina.minecraft;

import net.minecraft.core.HolderLookup;
import net.minecraft.world.level.levelgen.structure.StructureSet;

final class AlpinaStructureSets {
   private AlpinaStructureSets() {
   }

   static HolderLookup<StructureSet> replaceTrials(HolderLookup<StructureSet> base) {
      return base;
   }

   static HolderLookup<StructureSet> useVanillaTrials(HolderLookup<StructureSet> base) {
      return base;
   }
}
