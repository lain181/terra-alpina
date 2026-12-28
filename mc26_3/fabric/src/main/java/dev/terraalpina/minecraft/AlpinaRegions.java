package dev.terraalpina.minecraft;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.terraalpina.terrain.CaveEnvironment;
import dev.terraalpina.terrain.KarstCaves;
import java.util.Optional;
import java.util.stream.Stream;
import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;

record AlpinaRegions(AlpinaRegions.Surface surface, AlpinaRegions.Underground underground) {
   static final byte MAGMA_CAVE = 10;
   static final byte FUNGAL_CAVE = 11;
   static final byte ICE_CAVE = 12;
   static final byte BASALT_CAVE = 14;
   static final Codec<AlpinaRegions> CODEC = RecordCodecBuilder.create(
      var0 -> var0.group(
            AlpinaRegions.Surface.CODEC.fieldOf("surface").forGetter(AlpinaRegions::surface),
            AlpinaRegions.Underground.CODEC.fieldOf("underground").forGetter(AlpinaRegions::underground)
         )
         .apply(var0, AlpinaRegions::new)
   );

   static double caveMoisture(long var0, int var2, int var3) {
      return CaveEnvironment.moisture(var0, var2, var3);
   }

   static byte caveMaterial(byte var0, int var1, int var2, double var3, boolean var5, boolean var6) {
      return CaveEnvironment.material(var0, var1, var2, var3, var5, var6);
   }

   record CaveVariety(Holder<Biome> fungal, Holder<Biome> ice, Holder<Biome> basalt) {
      static final Codec<AlpinaRegions.CaveVariety> CODEC = RecordCodecBuilder.create(
         var0 -> var0.group(
               Biome.CODEC.fieldOf("fungal").forGetter(AlpinaRegions.CaveVariety::fungal),
               Biome.CODEC.fieldOf("ice").forGetter(AlpinaRegions.CaveVariety::ice),
               Biome.CODEC.fieldOf("basalt").forGetter(AlpinaRegions.CaveVariety::basalt)
            )
            .apply(var0, AlpinaRegions.CaveVariety::new)
      );
   }

   record Column(Holder<Biome> surface, int top, double moisture, int bottom, byte[] material, byte[] themes, int deepBand) {
      byte at(int var1) {
         return var1 >= 0 && var1 < this.material.length ? this.material[var1] : 0;
      }

      byte themeAt(int var1) {
         return var1 >= 0 && var1 < this.themes.length ? this.themes[var1] : 0;
      }
   }

   record Surface(
      Holder<Biome> birch,
      Holder<Biome> flowers,
      Holder<Biome> oldGrowth,
      Holder<Biome> windswept,
      Holder<Biome> snowfield,
      Optional<AlpinaRegions.SurfaceVariety> variety
   ) {
      static final Codec<AlpinaRegions.Surface> CODEC = RecordCodecBuilder.create(
         var0 -> var0.group(
               Biome.CODEC.fieldOf("birch").forGetter(AlpinaRegions.Surface::birch),
               Biome.CODEC.fieldOf("flowers").forGetter(AlpinaRegions.Surface::flowers),
               Biome.CODEC.fieldOf("old_growth").forGetter(AlpinaRegions.Surface::oldGrowth),
               Biome.CODEC.fieldOf("windswept").forGetter(AlpinaRegions.Surface::windswept),
               Biome.CODEC.fieldOf("snowfield").forGetter(AlpinaRegions.Surface::snowfield),
               AlpinaRegions.SurfaceVariety.CODEC.optionalFieldOf("variety").forGetter(AlpinaRegions.Surface::variety)
            )
            .apply(var0, AlpinaRegions.Surface::new)
      );

      Stream<Holder<Biome>> biomes() {
         return Stream.concat(
            Stream.of(this.birch, this.flowers, this.oldGrowth, this.windswept, this.snowfield),
            this.variety.stream().flatMap(var0 -> Stream.of(var0.matureBirch(), var0.cherry(), var0.scree()))
         );
      }
   }

   record SurfaceVariety(Holder<Biome> matureBirch, Holder<Biome> cherry, Holder<Biome> scree) {
      static final Codec<AlpinaRegions.SurfaceVariety> CODEC = RecordCodecBuilder.create(
         var0 -> var0.group(
               Biome.CODEC.fieldOf("mature_birch").forGetter(AlpinaRegions.SurfaceVariety::matureBirch),
               Biome.CODEC.fieldOf("cherry").forGetter(AlpinaRegions.SurfaceVariety::cherry),
               Biome.CODEC.fieldOf("scree").forGetter(AlpinaRegions.SurfaceVariety::scree)
            )
            .apply(var0, AlpinaRegions.SurfaceVariety::new)
      );
   }

   record Underground(
      Holder<Biome> desert, Holder<Biome> moss, Holder<Biome> amethyst, Holder<Biome> lake, Holder<Biome> magma, Optional<AlpinaRegions.CaveVariety> variety,
      Optional<Holder<Biome>> deepDark
   ) {
      static final Codec<AlpinaRegions.Underground> CODEC = RecordCodecBuilder.create(
         var0 -> var0.group(
               Biome.CODEC.fieldOf("sunken_dunes").forGetter(AlpinaRegions.Underground::desert),
               Biome.CODEC.fieldOf("moss_terraces").forGetter(AlpinaRegions.Underground::moss),
               Biome.CODEC.fieldOf("amethyst_faults").forGetter(AlpinaRegions.Underground::amethyst),
               Biome.CODEC.fieldOf("underground_lakes").forGetter(AlpinaRegions.Underground::lake),
               Biome.CODEC.fieldOf("magma_calderas").forGetter(AlpinaRegions.Underground::magma),
               AlpinaRegions.CaveVariety.CODEC.optionalFieldOf("variety").forGetter(AlpinaRegions.Underground::variety),
               Biome.CODEC.optionalFieldOf("deep_dark").forGetter(AlpinaRegions.Underground::deepDark)
            )
            .apply(var0, AlpinaRegions.Underground::new)
      );

      Stream<Holder<Biome>> biomes() {
         return Stream.concat(
            Stream.concat(Stream.of(this.desert, this.moss, this.amethyst, this.lake, this.magma), this.deepDark.stream()),
            this.variety.stream().flatMap(var0 -> Stream.of(var0.fungal(), var0.ice(), var0.basalt()))
         );
      }

      AlpinaRegions.Column column(Holder<Biome> var1, long var2, int var4, int var5, int var6, int var7, KarstCaves.Plan var8) {
         int band = this.deepDark.isPresent() ? DeepDarkProvince.band(var2, var4, var5, var6, var7) : 0;
         double var9 = AlpinaRegions.caveMoisture(var2, var4, var5);
         if (var8.isEmpty()) {
            return new AlpinaRegions.Column(var1, var6, var9, 0, new byte[0], null, band);
         } else {
            int var11 = var8.bottom();
            int var12 = var6 - (var7 > 0 && var7 >= var6 - 3 ? 28 : 15);
            int var13 = Math.min(var8.top(), var12);
            if (var11 > var13) {
               return new AlpinaRegions.Column(var1, var6, var9, 0, new byte[0], null, band);
            } else {
               byte[] var14 = new byte[var13 - var11 + 1];
               var8.column(var4, var5, var12, var12, var11, var13, var14);
               return new AlpinaRegions.Column(var1, var6, var9, var11, var14, var8.scenic() ? var8.thematicColumn(var4, var5, var11, var14) : null, band);
            }
         }
      }

      Holder<Biome> resolve(AlpinaRegions.Column var1, int var2) {
         if (DeepDarkProvince.contains(var1.deepBand(), var2)) return this.deepDark.orElseThrow();
         int var3 = var1.top() - var2;
         if (!(var3 < 22.0 + 6.0 * var1.moisture()) && var1.material().length != 0) {
            int var4 = var2 - var1.bottom();
            byte var5 = var1.at(var4);
            if (var1.themes() != null) {
               byte var6 = var1.themeAt(var4);
               if (var6 == 0) {
                  var6 = var1.themeAt(var4 + 4);
               }

               if (var6 == 0) {
                  var6 = var1.themeAt(var4 - 4);
               }

               return var6 == 0 ? var1.surface() : this.byTheme(var6);
            } else if (var5 == 20 || var5 == 21 || var1.at(var4 - 4) == 20 || var1.at(var4 - 8) == 20) {
               return this.magma;
            } else if (var5 != 4 && var1.at(var4 - 4) != 4 && var1.at(var4 - 8) != 4) {
               if (var5 == 0 || var5 >= 5) {
                  var5 = var1.at(var4 + 4);
                  if (var5 == 0) {
                     var5 = var1.at(var4 - 4);
                  }
               }

               return var5 != 0 && var5 < 5
                  ? this.byTheme(AlpinaRegions.caveMaterial(var5, var2, var3, var1.moisture(), this.variety.isPresent(), this.variety.isPresent()))
                  : var1.surface();
            } else {
               return this.lake;
            }
         } else {
            return var1.surface();
         }
      }

      private Holder<Biome> byTheme(byte var1) {
         return switch (var1) {
            case 2 -> this.moss;
            case 3 -> this.amethyst;
            case 4 -> this.lake;
            default -> this.desert;
            case 10, 20, 21 -> this.magma;
            case 11 -> (Holder)this.variety.map(AlpinaRegions.CaveVariety::fungal).orElse(this.moss);
            case 12 -> (Holder)this.variety.map(AlpinaRegions.CaveVariety::ice).orElse(this.desert);
            case 14 -> (Holder)this.variety.map(AlpinaRegions.CaveVariety::basalt).orElse(this.magma);
         };
      }
   }
}
