package dev.terraalpina.terrain;
import java.io.*;import java.util.*;import java.lang.reflect.*;
/** Enumerate final accepted basins per ownership cell, never count raw RNG wins. */
public class LakeCensus {
 static Object prop(Object target,String n)throws Exception{var f=target.getClass().getDeclaredField(n);f.setAccessible(true);return f.get(target);}
 static Method test;
 static boolean veto(GlacialLakes g,GlacialLakes.Lake l)throws Exception{return l.width()!=0&&(boolean)test.invoke(g,l);}
 static PrintStream out;static long seed;
 static void lake(String route,int a,int b,GlacialLakes.Lake l){
   if(l.width()==0)return;long wet=0;int xi=-1,zi=-1;double dep=0;float[] bed=l.bed();for(int i=0;i<bed.length;i++){if(Float.isFinite(bed[i])&&bed[i]<l.level()){wet++;double d=l.level()-bed[i];if(d>dep){dep=d;xi=i%l.width();zi=i/l.width();}}}
   if(wet==0)return; long area=wet*l.spacing()*l.spacing();
   out.printf(Locale.ROOT,"%d\t%s\t%d\t%d\t%d\t%d\t%d\t%d\t%d\t%d\t%d\t%.2f%n",seed,route,a,b,l.x()+xi*l.spacing(),l.z()+zi*l.spacing(),l.x()+(l.width()/2)*l.spacing(),l.z()+(l.rows()/2)*l.spacing(),l.level(),area,l.spacing(),dep);
 }
 @SuppressWarnings("unchecked")
 public static void main(String[] args)throws Exception{
   int gen=Integer.parseInt(args[0]);seed=Long.parseLong(args[1]);int m=Integer.parseInt(args[2]);out=new PrintStream(new BufferedOutputStream(new FileOutputStream(args[3])),true);
   test=GlacialLakes.class.getDeclaredMethod("touchesCustomHydro",GlacialLakes.Lake.class);test.setAccessible(true);var t=new TerrainGenerator(seed,new WorldgenConfig(WorldgenConfig.Quality.STANDARD,64,gen));
   var g=(GlacialLakes)prop(t,"hydrology");var local=(RegionCache<GlacialLakes.Lake>)prop(g,"basins");var ex=(ExpandedLakes)prop(g,"expanded");Object extra=gen<30?null:prop(g,"infill");
   Method xm=null,xj=null,xs=null;if(extra!=null){Class<?> c=extra.getClass();xm=c.getDeclaredMethod("mega",int.class,int.class);xj=c.getDeclaredMethod("major",int.class,int.class);xs=c.getDeclaredMethod("regular",int.class,int.class);}
   out.println("seed\troute\tcellX\tcellZ\tx\tz\tcenterX\tcenterZ\tlevel\tarea\tstep\tmaxDepth");
   long start=System.nanoTime();
   for(int bz=-m;bz<m;bz++)for(int bx=-m;bx<m;bx++){
    var mega=ex.megaAt(bx,bz).lake();lake("mega",bx,bz,mega);
    if(extra!=null)lake("+mega",bx,bz,(GlacialLakes.Lake)xm.invoke(extra,bx,bz));
    for(int j=0;j<2;j++)for(int i=0;i<2;i++){
     int gx=bx*2+i,gz=bz*2+j;var major=ex.largeAt(gx,gz);var maj=major.lake();if(veto(g,maj))maj=GlacialLakes.Lake.EMPTY;lake("major",gx,gz,maj);
     if(extra!=null)lake("+major",gx,gz,(GlacialLakes.Lake)xj.invoke(extra,gx,gz));
     for(int v=0;v<2;v++)for(int u=0;u<2;u++){
      int cx=gx*2+u,cz=gz*2+v;var rf=ex.riftAt(cx,cz).lake();if(veto(g,rf))rf=GlacialLakes.Lake.EMPTY;lake("rift",cx,cz,rf);
      var l=local.get(cx,cz);if(!veto(g,l)&&!maj.overlaps(l,56)&&!rf.overlaps(l,48)&&!mega.overlaps(l,80))lake("regular",cx,cz,l);
      if(extra!=null)lake("+regular",cx,cz,(GlacialLakes.Lake)xs.invoke(extra,cx,cz));
     }
    }
    System.err.printf("%d/%d seed %d %d,%d %.1fs%n",gen,m,seed,bx,bz,(System.nanoTime()-start)/1e9);
   }
   lake("starter",0,0,local.get(Integer.MIN_VALUE,0));out.close();
 }
}
