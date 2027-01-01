package dev.terraalpina.minecraft.tree;
import java.util.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.*;
import net.minecraft.world.level.levelgen.feature.Feature;
/** Pure geometry/registry checks. Three donor masks per species, eight transformations, all legal heights. */
public final class FieldAudit{
 static final List<String> F=List.of("ridge_pine","open_pine","crowned_pine","village_pine","valley_birch","bent_birch","valley_aspen","golden_poplar","autumn_larch","golden_larch","meadow_oak","autumn_maple");
 static final List<String> S=List.of("alpine_spruce","dense_spruce","tower_spruce","young_spruce","branched_spruce","slope_conifer","windswept_conifer");
 static ResourceKey<Feature> k(String id){return ResourceKey.create(Registries.FEATURE,Identifier.fromNamespaceAndPath("terra_alpina",id));}
 static void ck(boolean ok,String msg){if(!ok)throw new AssertionError(msg);}
 public static void main(String[] args){
  int checks=0,profiles=0;Set<Integer> tags=new HashSet<>();
  for(int g=1;g<=31;g++){
   List<String> all=new ArrayList<>(F);all.addAll(S);all.add("mountain_cherry");all.add("unknown_tree");all.add("village_spruce");
   for(String n:all){
    boolean changed=F.contains(n),spruce=S.contains(n);
    String suffix=g>=28&&changed?"_field":g>=28&&spruce?"_stand":g>=22&&spruce?"_clean":g>=18&&(spruce||changed&&!n.equals("village_pine"))?"_ecology":"";
    ck(WoodlandTreeKeys.forGeneration(k(n),g).equals(k(n+suffix)),"routing "+n+" at "+g);checks++;
   }
  }
  for(var f:SilvaShape.Form.values())for(int h=7;h<=48;h++)for(int s=0;s<32;s++){
   var pr=SilvaShape.profile(f,h,s);ck(pr.equals(SilvaShape.profile(f,h,s)),"nondeterministic");
   for(int y=pr.crownStart();y<=pr.stemTop();y++)tags.add(pr.token(y));profiles++;
  }
  for(var f:SilvaShape.Form.values()){
   int bark=0;for(int sample=0;sample<1200;sample++)if(SilvaShape.profile(f,19,sample).solidFoot())bark++;
   ck(bark>=400&&bark<=1100,"missing stem variety "+f+" "+bark+"/1200");
   System.out.println("Mature bark / 1200 seeds: "+f+" "+bark);
  }
  net.minecraft.SharedConstants.tryDetectVersion();
  net.minecraft.server.Bootstrap.bootStrap();
  for(var f:CleanConiferShape.Form.values()){
   int bark=0;for(int sample=0;sample<1200;sample++)if(WoodlandTrunk.naturallyBarkedSpruce(f,19,sample))bark++;
   ck(bark>=200&&bark<=1050,"missing spruce base variation "+f+" "+bark+"/1200");
   System.out.println("Spruce bark / 1200 seeds: "+f+" "+bark);
  }
  var zero=new WoodlandShape.Point(0,0,0); long points=0;
  for(int tag:tags){
   var slice=SilvaShape.slice(tag);Set<WoodlandShape.Point> want=new HashSet<>(slice);
   ck(!want.contains(zero)&&want.size()==slice.size(),"duplicate local mask");Set<WoodlandShape.Point> seen=new HashSet<>();ArrayDeque<WoodlandShape.Point> q=new ArrayDeque<>();q.add(zero);
   for(int i=1;i<=6&&!q.isEmpty();i++)for(int todo=q.size();todo-->0;){
    var a=q.remove();for(var d:WoodlandShape.DIRECTIONS){var p=a.add(d);if(want.contains(p)&&seen.add(p))q.add(p);}
   }
   ck(seen.equals(want),"unsupported mask "+tag);points+=want.size();
  }
  System.out.printf("PASS: %d routes, %d profiles, %d transformed slices, %d supported leaf coordinates%n",checks,profiles,tags.size(),points);
 }
}
