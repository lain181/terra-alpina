package dev.terraalpina.terrain;
/** Two actual final surface points with all three sampling-quality settings. */
public final class PresetPoints {
 public static void main(String[] a) {
  int x=-14128,z=16864;
  for (var q:WorldgenConfig.Quality.values()) {
    var t=new TerrainGenerator(1,new WorldgenConfig(q,24,30));
    var r=t.regionAt(x,z);double h=r.heightAt(x,z);int water=r.waterAt(x,z);
    var home=t.regionAt(-736,-184);double hh=home.heightAt(-736,-184);int hw=home.waterAt(-736,-184);
    if(!Double.isFinite(h)||!Double.isFinite(hh)||hw<=hh)throw new AssertionError("missing starter or invalid terrain at "+q);
    System.out.printf(java.util.Locale.ROOT,"%s\t%d\t%.2f\t%d\t%.2f%n",q,water,h,hw,hh);
  }
 }
}
