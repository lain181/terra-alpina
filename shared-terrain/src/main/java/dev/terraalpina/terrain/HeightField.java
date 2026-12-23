package dev.terraalpina.terrain;

@FunctionalInterface
interface HeightField {
   double elevation(int var1, int var2);

   @FunctionalInterface
   public interface Area {
      HeightField forArea(int var1, int var2, int var3, int var4);

      default void finishGrid(int x, int z, int spacing, int width, float[] elevations) {
      }
   }
}
