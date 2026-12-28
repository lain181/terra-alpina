package dev.terraalpina.minecraft.tree;
import java.util.*;

/** Exercise the actual shipped profile/slice code. No mocks, no Minecraft assets needed. */
public final class CleanConiferAudit {
 static void require(boolean ok,String msg){if(!ok)throw new AssertionError(msg);}
 public static void main(String[] args) {
  int profiles=0,points=0;var seen=new HashSet<Integer>();var shapes=new HashSet<Integer>();
  for(var form:CleanConiferShape.Form.values()) for(int i=0;i<192;i++){
   int h=7+i%42;long seed=-81_329_913_739L+23_794_776_543L*i;
   var p=CleanConiferShape.profile(form,h,seed);
   require(p.equals(CleanConiferShape.profile(form,h,seed)),"nondeterministic profile");
   require(p.bare()>=1&&p.bare()<=2&&p.treeHeight()==h,"wrong bounds");
   shapes.add(p.pattern());
   for(int y=p.bare();y<=p.stemTop();y++){
    int tag=p.token(y);
    require(CleanConiferShape.matches(tag),"legacy ID collision");
    if(!seen.add(tag))continue;
    var wanted=new HashSet<>(CleanConiferShape.slice(tag));
    var q=new ArrayDeque<WoodlandShape.Point>();var o=new WoodlandShape.Point(0,0,0);q.add(o);
    var reached=new HashMap<WoodlandShape.Point,Integer>();reached.put(o,0);
    while(!q.isEmpty()){var from=q.remove();int d=reached.get(from);
     for(var side:WoodlandShape.DIRECTIONS){
      var next=from.add(side);
      if(d<6&&wanted.contains(next)&&!reached.containsKey(next)){reached.put(next,d+1);q.addLast(next);}
     }
    }
    require(reached.size()==wanted.size()+1,"detached/decaying leaves "+p+" "+y);
    for(var d:List.of(new WoodlandShape.Point(1,0,0),new WoodlandShape.Point(-1,0,0),new WoodlandShape.Point(0,0,1),new WoodlandShape.Point(0,0,-1)))
     require(wanted.contains(d),"exposed wood wall");
    if(y==p.stemTop()){
     int top=h-1-y;
     require(wanted.stream().filter(v->v.y()==top).count()==1&&wanted.contains(new WoodlandShape.Point(0,top,0)),"spike");
    }
    points+=wanted.size();
   }
   profiles++;
  }
  require(shapes.size()==13,"not every mask reachable: "+shapes);
  System.out.println("PASS "+profiles+" growth profiles; "+shapes.size()+" artistic outlines; "+seen.size()+" distinct transformed slices; "+points+" validated foliage voxels; zero lateral wood, gaps in leaf support or exposed side walls.");
 }
}
