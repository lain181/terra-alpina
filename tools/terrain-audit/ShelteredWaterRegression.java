package dev.terraalpina.terrain;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Locale;
/** Positive tests: merely not labelling a dry cell as ocean does NOT preserve a lake. */
public final class ShelteredWaterRegression {
 static long key(int x,int z){return ((long)x<<32)|(z&0xffffffffL);}
 public static void main(String[] args) {
   for(int[] s:new int[][]{{77777,5090,1986},{2026,-9302,-9382}}){
     var g=new TerrainGenerator(s[0],new WorldgenConfig(WorldgenConfig.Quality.STANDARD,56,17));
     var r=g.regionAt(s[1],s[2]);int w=r.waterAt(s[1],s[2]);double h=r.heightAt(s[1],s[2]);
     if(w!=64||h>=w||CoastalHabitat.marine(g,s[1],s[2]))throw new AssertionError("Sheltered closed water not preserved");
     var queue=new ArrayDeque<Long>();var seen=new HashSet<Long>();queue.add(key(s[1],s[2]));seen.add(queue.peek());
     int wet=0,deep=0;double bottom=h;long waterBlocks=0;
     while(!queue.isEmpty()){
       long k=queue.removeFirst();int x=(int)(k>>32),z=(int)k;var a=g.regionAt(x,z);int surf=a.waterAt(x,z);double bed=a.heightAt(x,z);
       if(surf!=64||surf<=bed)continue;
       if(++wet>100000||Math.max(Math.abs(x-s[1]),Math.abs(z-s[2]))>520)throw new AssertionError("Escaped closed control basin");
       int d=surf-(int)Math.floor(bed);waterBlocks+=d;if(d>=3)deep++;bottom=Math.min(bottom,bed);
       for(int dz=-1;dz<=1;dz++)for(int dx=-1;dx<=1;dx++)if(dx!=0||dz!=0){long v=key(x+dx,z+dz);if(seen.add(v))queue.addLast(v);}
     }
     System.out.printf(Locale.ROOT,"enclosed lake %d (%d,%d) bed=%.3f water=%d area=%d depth>=3 in %d columns minBed=%.2f water-block intervals=%d%n",s[0],s[1],s[2],h,w,wet,deep,bottom,waterBlocks);
     if(wet<(s[0]==77777?40000:2500)||deep<250)throw new AssertionError("Protect the body, not a shallow sentinel pixel");
   }
 }
}