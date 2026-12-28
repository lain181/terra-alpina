package dev.terraalpina.minecraft.tree;
import java.security.MessageDigest;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;
import java.util.Comparator;
public final class ClassicShapeDigest{
 public static void main(String[] args) throws Exception {
   MessageDigest d=MessageDigest.getInstance("SHA-256");int count=0;
   for(var f:WoodlandShape.Form.values()) for(int i=0;i<160;i++){
     long seed=267838030863L*i-2194021359483L;
     int h=12+i%30;var p=WoodlandShape.plan(f,h,seed,-0.75);
     d.update((f.name()+"/"+i+"/"+p.logs()+"/"+p.anchors()).getBytes(StandardCharsets.UTF_8));
     for(var a:p.anchors()){
       var t=WoodlandShape.tuft(a.token(),seed+a.token()*381821L+a.point().hashCode()).stream().sorted(Comparator.comparingInt(WoodlandShape.Point::x).thenComparingInt(WoodlandShape.Point::y).thenComparingInt(WoodlandShape.Point::z)).toList();
       d.update(t.toString().getBytes(StandardCharsets.UTF_8));
     }
     count++;
   }
   System.out.println(count+" trees: "+HexFormat.of().formatHex(d.digest()));
 }
}
