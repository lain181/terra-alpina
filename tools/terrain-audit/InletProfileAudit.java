package dev.terraalpina.terrain;
import java.util.Locale;
/** Measure FINISHED world columns: bank-to-bank tidal widths and dry upper-valley sections.
 * Plain sea-level wetness is not a connectivity proof; the dedicated flow audit is separate. */
public class InletProfileAudit {
  static int[] width(TerrainGenerator t,int x,int z,int lo,int hi){
    int bestL=0,bestR=-1,nearest=Integer.MAX_VALUE,start=lo;
    boolean active=false;
    for(int q=lo;q<=hi+1;q++){RegionMap r=t.regionAt(x,q);boolean wet=q<=hi&&r.waterAt(x,q)==64&&r.heightAt(x,q)<64;
      if(wet&&!active)start=q;
      if(!wet&&active){int d=Math.abs((start+q-1)/2-z);if(d<nearest){nearest=d;bestL=start;bestR=q-1;}}active=wet;
    }
    return new int[]{bestL,bestR};
  }
  static double h(TerrainGenerator t,int x,int z){return t.regionAt(x,z).heightAt(x,z);}
  public static void main(String[] args){Locale.setDefault(Locale.ROOT);
    var t=new TerrainGenerator(77777,new WorldgenConfig(WorldgenConfig.Quality.STANDARD,56,17));
    int prev=-1400,minW=10000,maxW=0;boolean gates=Boolean.getBoolean("terrain.alpha4.gates");
    for(int x=4240;x<=5520;x+=80){
      int[] e=width(t,x,prev,-2500,-850);int span=e[1]-e[0]+1;
      if(span==0)throw new AssertionError("Inner-inlet cross section no longer wet at "+x);prev=(e[0]+e[1])/2;
      if(x>=4640&&x<=4880){minW=Math.min(minW,span);maxW=Math.max(maxW,span);}
      System.out.printf("77777 inlet x=%d centreZ=%d width=%d centreDepth=%.2f wallsBeyond160=%.1f/%.1f%n",x,prev,span,64-h(t,x,prev),h(t,x,e[0]-160)-64,h(t,x,e[1]+160)-64);
    }
    if(gates&&maxW-minW<32)throw new AssertionError("Mid-basin pinch/pocket lost; widths uniform to within two survey pixels");
    int wet=0;for(int[] q:new int[][]{{4178,-1236},{4131,-1137},{4084,-1037},{4036,-938},{3990,-838}}){
      int x=q[0],z=q[1];double floor=h(t,x,z);if(t.regionAt(x,z).waterAt(x,z)>floor)wet++;
      System.out.printf("dry x=%d z=%d floor=%.2f lateralRise=%.2f/%.2f%n",x,z,floor,h(t,x-145,z-68)-floor,h(t,x+145,z+68)-floor);
    }
    // Same physical coordinates through different 512-block cache regions in the changed inlet.
    int seamN=0;double worst=0;
    for(int x:new int[]{4096,4608,5120})for(int z=-1824;z<=-960;z+=24){
      var l=t.regionAt(x-1,z);var r=t.regionAt(x,z);worst=Math.max(worst,Math.abs(l.heightAt(x,z)-r.heightAt(x,z)));
      if(l.waterAt(x,z)!=r.waterAt(x,z))throw new AssertionError("Mismatched inlet water at east/west boundary");seamN++;
    }
    for(int z:new int[]{-1536,-1024})for(int x=3920;x<=5440;x+=32){
      var l=t.regionAt(x,z-1);var r=t.regionAt(x,z);worst=Math.max(worst,Math.abs(l.heightAt(x,z)-r.heightAt(x,z)));
      if(l.waterAt(x,z)!=r.waterAt(x,z))throw new AssertionError("Mismatched inlet water at north/south boundary");seamN++;
    }
    System.out.printf("inlet seam positions=%d maxDelta=%.7f%n",seamN,worst);if(worst>.02)throw new AssertionError("Inlet seam");
    if(gates&&wet!=0)throw new AssertionError("Tidal slot intruded into dry head valley");
  }
}
