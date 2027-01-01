package dev.terraalpina.terrain;
import java.lang.reflect.*;import java.util.*;
public class LakeSurvey {
 static Object field(Object o,String n)throws Exception {var f=o.getClass().getDeclaredField(n);f.setAccessible(true);return f.get(o);}
 static boolean rejected(GlacialLakes g,GlacialLakes.Lake l)throws Exception{var m=GlacialLakes.class.getDeclaredMethod("touchesCustomHydro",GlacialLakes.Lake.class);m.setAccessible(true);return (boolean)m.invoke(g,l);}
 static void report(long seed,String label,GlacialLakes.Lake l){
   int w=l.width(),h=l.rows();if(w==0)return;
   boolean[] seen=new boolean[w*h];int components=0,wet=0,largest=0,border=0,steep=0;double max=0;
   for(int i=0;i<seen.length;i++)if(!Float.isNaN(l.bed()[i])){wet++;max=Math.max(max,l.level()-l.bed()[i]);
    for(int j:new int[]{i%w>0?i-1:-1,i%w<w-1?i+1:-1,i>=w?i-w:-1,i+w<seen.length?i+w:-1})if(j>=0&&Float.isNaN(l.bed()[j])){border++;if(l.level()-l.bed()[i]>4)steep++;}
    if(seen[i])continue;components++;ArrayList<Integer> q=new ArrayList<>();q.add(i);seen[i]=true;
    for(int k=0;k<q.size();k++){int a=q.get(k);for(int j:new int[]{a%w>0?a-1:-1,a%w<w-1?a+1:-1,a>=w?a-w:-1,a+w<seen.length?a+w:-1})if(j>=0&&!seen[j]&&!Float.isNaN(l.bed()[j])){seen[j]=true;q.add(j);}}
    largest=Math.max(largest,q.size());
   }
   System.out.printf("seed=%d %s xz=%d,%d size=%dx%d grid=%d Y=%d wet=%d components=%d islands=%d depthMax=%.2f steepShore=%d/%d%n",seed,label,l.x(),l.z(),w,h,l.spacing(),l.level(),wet,components,wet-largest,max,steep,border);
 }
 @SuppressWarnings("unchecked")
 public static void main(String[] args)throws Exception{
 long seed=Long.parseLong(args[0]);int gen=Integer.parseInt(args[1]);var t=new TerrainGenerator(seed,new WorldgenConfig(WorldgenConfig.Quality.STANDARD,32,gen));
 var g=(GlacialLakes)field(t,"hydrology");var base=(RegionCache<GlacialLakes.Lake>)field(g,"basins");var ex=(ExpandedLakes)field(g,"expanded");
 report(seed,"home",base.get(Integer.MIN_VALUE,0));
 for(String a:Arrays.copyOfRange(args,2,args.length)){String[] b=a.split(",");int x=Integer.parseInt(b[0]),z=Integer.parseInt(b[1]);var l=base.get(x,z);if(!rejected(g,l))report(seed,"local "+a,l);
 l=ex.riftAt(x,z).lake();if(!rejected(g,l))report(seed,"rift "+a,l);l=ex.largeAt(Math.floorDiv(x,2),Math.floorDiv(z,2)).lake();if(!rejected(g,l))report(seed,"large "+a,l);
 l=ex.megaAt(Math.floorDiv(x,4),Math.floorDiv(z,4)).lake();if(!rejected(g,l))report(seed,"mega "+a,l);}
 }
}
