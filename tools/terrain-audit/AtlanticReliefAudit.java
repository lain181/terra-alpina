package dev.terraalpina.terrain;
import java.io.*;
import java.nio.file.*;
import java.util.*;

/** A/B real RegionMap terrain after headwaters. Coarse priority flood locates
 * suspect traps for subsequent native-block-resolution local checks. */
public final class AtlanticReliefAudit {
 record Cell(int i,double h){}
 record Trap(int x,int z,double before,double after){}
 static double[] spill(double[] h,boolean[] wet,int n){
   var out=new double[h.length];Arrays.fill(out,Double.POSITIVE_INFINITY);
   var q=new PriorityQueue<Cell>(Comparator.comparingDouble(Cell::h));
   for(int z=0;z<n;z++)for(int x=0;x<n;x++){
     int i=z*n+x;if(z==0||x==0||z==n-1||x==n-1||wet[i]){out[i]=h[i];q.add(new Cell(i,h[i]));}
   }
   while(!q.isEmpty()){
     Cell c=q.remove();if(c.h>out[c.i])continue;int z=c.i/n,x=c.i%n;
     for(int dz=-1;dz<=1;dz++)for(int dx=-1;dx<=1;dx++)if(dx!=0||dz!=0){
       int j=z+dz,k=x+dx;if(j<0||j>=n||k<0||k>=n)continue;int i=j*n+k;
       double v=Math.max(c.h,h[i]);if(v<out[i]){out[i]=v;q.add(new Cell(i,v));}
     }
   }
   for(int i=0;i<out.length;i++)out[i]-=h[i];return out;
 }
 static void scan(long seed,int cx,int cz,int r,int step,Path file,WorldgenConfig.Quality quality) throws Exception {
   var a=new TerrainGenerator(seed,new WorldgenConfig(quality,48,23));
   var b=new TerrainGenerator(seed,new WorldgenConfig(quality,48,24));
   int n=r*2/step+1;
   double[] old=new double[n*n],now=new double[n*n];boolean[] wet0=new boolean[n*n],wet1=new boolean[n*n];
   int changed=0,wet=0,err=0,stageDry=0,nonTarget=0,nonTargetChange=0,steep0=0,steep1=0,broad0=0,broad1=0,spills=0,thermal=0,thermalChange=0;
   double max=0,abs=0;
   try(PrintWriter csv=new PrintWriter(Files.newBufferedWriter(file))){
     csv.println("x,z,h0,h1,w0,w1,weight,sw,vw,bw,g0,g1,rib,stand,thermal");
     for(int j=0;j<n;j++)for(int i=0;i<n;i++){
       int z=cz-r+j*step,x=cx-r+i*step,k=j*n+i;
       RegionMap aa=a.regionAt(x,z),bb=b.regionAt(x,z);
       double h=aa.heightAt(x,z),t=bb.heightAt(x,z);int w=aa.waterAt(x,z),v=bb.waterAt(x,z);
       old[k]=h;now[k]=t;wet0[k]=w>h;wet1[k]=v>t;
       if(w>h)wet++;
       if(w!=v||wet0[k]!=wet1[k]||w>0&&Double.doubleToLongBits(h)!=Double.doubleToLongBits(t))err++;
       if(w>0&&w<=h)stageDry++;
       double change=Math.abs(t-h);if(change>1e-6)changed++;max=Math.max(max,change);abs+=change;
       double f=bb.atlanticReliefWeight(x,z);
       if(f<=.00001){nonTarget++;if(change>1e-6)nonTargetChange++;}
       double sw=aa.scottishWeightAt(x,z),vw=aa.volcanicWeightAt(x,z),bw=aa.borealPlainWeightAt(x,z);
       double g0=aa.slopeAt(x,z),g1=bb.slopeAt(x,z);
       double therm=vw>.15?WorldHeightField.geothermalBasinMask(seed,x,z):0;
       if(therm>.16){thermal++;if(change>1e-6)thermalChange++;}
       if(!wet0[k] && f>.2){
         if(g0>.95)steep0++;if(g1>.95)steep1++;if(g0<.50&&h>125)broad0++;if(g1<.50&&t>125)broad1++;
         // Check actual immediately adjacent inherited water even on a coarse
         // map survey (exact region owner, not clamped halo).
         for(int d=0;d<4;d++){
           int xx=x+(d==0?1:d==1?-1:0),zz=z+(d==2?1:d==3?-1:0);
           var q=a.regionAt(xx,zz);int stage=q.waterAt(xx,zz);
           if(stage>q.heightAt(xx,zz)&&h>=stage&&t<stage)spills++;
         }
       }
       double rib=f>.2?AtlanticReliefProfile.ribs(seed,x,z,t):0;
       double stand=f>.2?AtlanticReliefProfile.woodland(seed,x,z,t,g1,bb.curvatureAt(x,z),330,bb.coastalSeaWeightAt(x,z)):0;
       csv.printf(Locale.ROOT,"%d,%d,%.5f,%.5f,%d,%d,%.5f,%.4f,%.4f,%.4f,%.5f,%.5f,%.5f,%.5f,%.5f%n",x,z,h,t,w,v,f,sw,vw,bw,g0,g1,rib,stand,therm);
     }
   }
   double[] d0=spill(old,wet0,n),d1=spill(now,wet1,n);
   ArrayList<Trap> traps=new ArrayList<>();
   int pad=Math.max(2,32/step);
   for(int j=pad;j<n-pad;j++)for(int i=pad;i<n-pad;i++){
     int k=j*n+i;if(!wet0[k]&&d0[k]<1&&d1[k]>4)traps.add(new Trap(cx-r+i*step,cz-r+j*step,d0[k],d1[k]));
   }
   traps.sort(Comparator.comparingDouble(Trap::after).reversed());
   int seams=0;double worst=0;
   for(int z=(cz-r)&~511;z<=cz+r;z+=512)for(int x=(cx-r)&~511;x<=cx+r;x+=512)for(int p=8;p<512;p+=64)for(int axis=0;axis<2;axis++){
     int xx=x+(axis==0?0:p),zz=z+(axis==0?p:0);
     var a0=a.regionAt(xx-(axis==0?1:0),zz-(axis==0?0:1));var a1=a.regionAt(xx,zz);
     var b0=b.regionAt(xx-(axis==0?1:0),zz-(axis==0?0:1));var b1=b.regionAt(xx,zz);
     worst=Math.max(worst,Math.abs((b0.heightAt(xx,zz)-b1.heightAt(xx,zz))-(a0.heightAt(xx,zz)-a1.heightAt(xx,zz))));seams++;
   }
   System.out.printf(Locale.ROOT,"seed=%d site=%d,%d %s samples=%d changed=%d maxDelta=%.3f meanAbs=%.3f wet=%d stageDry=%d hydrologyErr=%d spills=%d nonAtlantic=%d changed=%d thermal=%d changed=%d steep %d->%d broad %d->%d seams=%d max=%.6f coarseTrapCandidates=%d%n",seed,cx,cz,quality,n*n,changed,max,abs/(n*n),wet,stageDry,err,spills,nonTarget,nonTargetChange,thermal,thermalChange,steep0,steep1,broad0,broad1,seams,worst,traps.size());
   for(int i=0;i<Math.min(16,traps.size());i++)System.out.println("TRAP "+seed+" "+traps.get(i));
   if(err!=0||spills!=0||nonTargetChange!=0||worst>1e-5)throw new AssertionError("water or seam regression");
 }
 public static void main(String[] args)throws Exception{scan(Long.parseLong(args[0]),Integer.parseInt(args[1]),Integer.parseInt(args[2]),Integer.parseInt(args[3]),Integer.parseInt(args[4]),Path.of(args[5]),WorldgenConfig.Quality.valueOf(args[6]));}
}
