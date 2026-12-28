package dev.terraalpina.minecraft.tree;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Test graph/leaf support with narrow branches excluded as log anchors. */
public final class BotanicAudit {
   static final WoodlandShape.Point ROOT = new WoodlandShape.Point(0,0,0);
   public static void main(String[] args) {
      int total=0, woods=0, twigs=0, foliage=0, widest=0;
      for (WoodlandShape.Form form: WoodlandShape.Form.values()) {
         int minTwig=9999, maxTwig=0, minLeaf=9999, maxLeaf=0, minWidth=9999, maxWidth=0;
         for(int i=0;i<160;i++) {
            int h = switch(form) {
               case TOWER -> 27+i%16; case PINE,OPEN_PINE -> 20+i%15; case YOUNG,WIND -> 11+i%10;
               case BROADLEAF -> 16+i%12; default -> 15+i%13;
            };
            long seed = 267838030863L*i-2194021359483L;
            WoodlandShape.BotanicPlan model=WoodlandShape.botanicPlan(form,h,seed,-.75);
            must(model.equals(WoodlandShape.botanicPlan(form,h,seed,-.75)), "nondeterministic plan");
            Set<WoodlandShape.Point> skeleton=new HashSet<>();
            for(var log:model.shape().logs()) {
               var p=log.point(); must(log.parent()==null ? p.equals(ROOT) : skeleton.contains(log.parent())&&dist(p,log.parent())==1,"unrooted skeleton");
               must(skeleton.add(p),"duplicate wood");
               must(p.y()>=0 && p.y()<h,"height bound");
            }
            Set<WoodlandShape.Point> solid=new HashSet<>(skeleton); solid.removeAll(model.twigs());
            must(solid.contains(ROOT)&&skeleton.containsAll(model.twigs()),"invalid twigs");
            for(var a:model.shape().anchors())must(solid.contains(a.point()),"nonlog anchor");
            Set<WoodlandShape.Point> leaves=leaves(model,skeleton,seed);
            Map<WoodlandShape.Point,Integer> reached=distances(solid,leaves);
            for(var p:leaves)must(reached.containsKey(p)&&reached.get(p)<=6,"unsupported foliage");
            must(!leaves.isEmpty(),"no foliage");
            int w=leaves.stream().mapToInt(p->Math.max(Math.abs(p.x()),Math.abs(p.z()))).max().orElseThrow();
            must(w<=12,"oversized crown");
            if(form==WoodlandShape.Form.TOWER || form==WoodlandShape.Form.SPRUCE) {
               int low=radius(leaves,h/5,h/2), high=radius(leaves,h-4,h+3);
               must(low>high && radius(leaves,h-2,h+3)>0,"bad spruce proportions");
            }
            if(h>=27 && (form==WoodlandShape.Form.TOWER || form==WoodlandShape.Form.SPRUCE || form==WoodlandShape.Form.OPEN_PINE || form==WoodlandShape.Form.PINE) || form==WoodlandShape.Form.BROADLEAF && h>=17) {
               long base=solid.stream().filter(p->p.y()==0).count();
               long mid=java.util.stream.IntStream.rangeClosed(h/3,h/2).mapToLong(y->solid.stream().filter(p->p.y()==y&&Math.abs(p.x())<=1&&Math.abs(p.z())<=1).count()).min().orElseThrow();
               must(base>=4&&mid<base,"missing trunk taper");
            }
            // Obstructions are considered in parent order as in actual placer.
            Set<WoodlandShape.Point> surviving=new HashSet<>();
            for(var log:model.shape().logs()) {
               var p=log.point();
               if(log.parent()!=null&&!surviving.contains(log.parent()))continue;
               if(p.x()==2 && p.y()>1 || log.rootedFlare()&&p.z()>0)continue; // a vertical rock wall and a drop-off
               surviving.add(p);
               must(log.parent()==null||surviving.contains(log.parent()),"floating blocked wood");
            }
            Set<WoodlandShape.Point> survivingLogs=new HashSet<>(surviving); survivingLogs.removeAll(model.twigs());
            // Simulate obstacle-aware foliage BFS with the same leaf path rules.
            Set<WoodlandShape.Point> survivedLeaves=leaves(model,surviving,seed);
            var survivingDistances=distances(survivingLogs,survivedLeaves);
            for(var p:survivedLeaves)must(survivingDistances.getOrDefault(p,99)<=6,"pruned tree unsupported leaves");
            total++; woods+=solid.size(); twigs+=model.twigs().size(); foliage+=leaves.size(); widest=Math.max(widest,w);
            minTwig=Math.min(minTwig,model.twigs().size());maxTwig=Math.max(maxTwig,model.twigs().size());
            minLeaf=Math.min(minLeaf,leaves.size());maxLeaf=Math.max(maxLeaf,leaves.size());minWidth=Math.min(minWidth,w);maxWidth=Math.max(maxWidth,w);
         }
         System.out.printf("%s: narrow branches %d–%d; leaves %d–%d; reach %d–%d%n",form,minTwig,maxTwig,minLeaf,maxLeaf,minWidth,maxWidth);
      }
      System.out.printf("PASS %d trees, %d real logs, %d narrow woody segments, %d supported leaves, widest crown radius %d%n",total,woods,twigs,foliage,widest);
   }
   static int dist(WoodlandShape.Point a, WoodlandShape.Point b) { return a.offset(-b.x(),-b.y(),-b.z()).distance(); }
   static int radius(Set<WoodlandShape.Point> s,int a,int b) {return s.stream().filter(p->p.y()>=a&&p.y()<=b).mapToInt(p->Math.max(Math.abs(p.x()),Math.abs(p.z()))).max().orElse(0);}
   static Set<WoodlandShape.Point> leaves(WoodlandShape.BotanicPlan model, Set<WoodlandShape.Point> skeleton,long seed) {
      Set<WoodlandShape.Point> all=new HashSet<>();
      for(var a:model.shape().anchors()) {
         if(!skeleton.contains(a.point()))continue;
         Set<WoodlandShape.Point> tuft=new HashSet<>(WoodlandShape.tuft(a.token(),seed+a.token()*381821L+a.point().hashCode()));
         ArrayDeque<WoodlandShape.Point> q=new ArrayDeque<>();Map<WoodlandShape.Point,Integer> seen=new HashMap<>();q.add(ROOT);seen.put(ROOT,0);
         while(!q.isEmpty()) {
            var p=q.remove(); int d=seen.get(p)+1; if(d>6)continue;
            for(var dir:WoodlandShape.DIRECTIONS) {
               var n=p.add(dir); if(!tuft.contains(n)||seen.containsKey(n))continue;
               var position=a.point().add(n);
               if(model.twigs().contains(position)&&skeleton.contains(position))continue; // a fence is not a log or valid leaf spot
               if(!skeleton.contains(position))all.add(position);
               seen.put(n,d);q.add(n);
            }
         }
      }
      return all;
   }
   static Map<WoodlandShape.Point,Integer> distances(Set<WoodlandShape.Point> wood, Set<WoodlandShape.Point> leaf) {
      Map<WoodlandShape.Point,Integer> seen=new HashMap<>();ArrayDeque<WoodlandShape.Point> q=new ArrayDeque<>();for(var p:wood){q.add(p);seen.put(p,0);}
      while(!q.isEmpty()) {var p=q.remove();int d=seen.get(p)+1;if(d>6)continue;for(var dir:WoodlandShape.DIRECTIONS){var n=p.add(dir);if(leaf.contains(n)&&seen.putIfAbsent(n,d)==null)q.add(n);}}
      return seen;
   }
   static void must(boolean c,String message){if(!c)throw new AssertionError(message);}
}
