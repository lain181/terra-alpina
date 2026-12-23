package dev.terraalpina.terrain;

/** Positive tests: merely not labelling a dry cell as ocean does NOT preserve a lake. */
public final class ShelteredWaterRegression {
 public static void main(String[] args) {
   for(int[] s:new int[][]{{77777,5090,1986},{2026,-9302,-9382}}){
     var g=new TerrainGenerator(s[0],new WorldgenConfig(WorldgenConfig.Quality.STANDARD,56,17));
     var r=g.regionAt(s[1],s[2]);int w=r.waterAt(s[1],s[2]);double h=r.heightAt(s[1],s[2]);
     System.out.printf(java.util.Locale.ROOT,"enclosed lake %d (%d,%d) bed=%.3f water=%d%n",s[0],s[1],s[2],h,w);
     if(w!=64||h>=w||CoastalHabitat.marine(g,s[1],s[2]))throw new AssertionError("Sheltered closed water not preserved");
   }
 }
}