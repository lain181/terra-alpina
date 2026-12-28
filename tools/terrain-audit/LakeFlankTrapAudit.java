package dev.terraalpina.terrain;
import java.nio.file.*;import java.util.*;
public class LakeFlankTrapAudit {
 static final int R=96,N=2*R+1;
 record Cell(int i,double h){}
 static double[] spill(double[] h,boolean[] wet) {
  double[] out=new double[h.length];Arrays.fill(out,Double.POSITIVE_INFINITY);
  PriorityQueue<Cell> q=new PriorityQueue<>(Comparator.comparingDouble(Cell::h));
  for(int z=0;z<N;z++)for(int x=0;x<N;x++){int i=z*N+x;
    if(z==0||x==0||z==N-1||x==N-1||wet[i]){out[i]=h[i];q.add(new Cell(i,h[i]));}}
  while(!q.isEmpty()){
   var c=q.remove();int z=c.i/N,x=c.i%N;if(c.h>out[c.i])continue;
   for(int dz=-1;dz<=1;dz++)for(int dx=-1;dx<=1;dx++){
    if(dx==0&&dz==0)continue;int j=z+dz,k=x+dx;
    if(j<0||j>=N||k<0||k>=N)continue;
    int i=j*N+k;double v=Math.max(c.h,h[i]);
    if(v<out[i]){out[i]=v;q.add(new Cell(i,v));}
   }
  }
  for(int i=0;i<out.length;i++)out[i]-=h[i];return out;
 }
 public static void main(String[] args)throws Exception{
  String last="";TerrainGenerator old=null,now=null;int flags=0;double worst=0;
  for(String line:Files.readAllLines(Path.of(args[0]))) {
   var v=line.split(" ");String name=v[0];long seed=Long.parseLong(v[1]);var quality=WorldgenConfig.Quality.valueOf(v[2]);int cx=Integer.parseInt(v[3]),cz=Integer.parseInt(v[4]);
   if(!last.equals(name)){old=new TerrainGenerator(seed,new WorldgenConfig(quality,64,25));now=new TerrainGenerator(seed,new WorldgenConfig(quality,64,26));last=name;}
   double[] a=new double[N*N],b=new double[a.length];boolean[] wetA=new boolean[a.length],wetB=new boolean[a.length];int[] stage=new int[a.length];int waterErr=0;
   for(int z=0;z<N;z++)for(int x=0;x<N;x++){
    int i=z*N+x,wx=cx+x-R,wz=cz+z-R;var ra=old.regionAt(wx,wz);var rb=now.regionAt(wx,wz);
    a[i]=ra.heightAt(wx,wz);b[i]=rb.heightAt(wx,wz);
    int wa=ra.waterAt(wx,wz),wb=rb.waterAt(wx,wz);stage[i]=wa;
    wetA[i]=wa>a[i];wetB[i]=wb>b[i];
    if(wa!=wb||wetA[i]!=wetB[i]||wa>0&&Double.doubleToLongBits(a[i])!=Double.doubleToLongBits(b[i]))waterErr++;
   }
   double[] sa=spill(a,wetA),sb=spill(b,wetB);int center=R*N+R;
   double[] af=a.clone(),bf=b.clone();
   for(int i=0;i<af.length;i++){af[i]=Math.floor(af[i]);bf[i]=Math.floor(bf[i]);}
   double[] fa=spill(af,wetA),fb=spill(bf,wetB);int blockNew=0,spills=0;double worstWorsening=0;
   for(int z=16;z<N-16;z++)for(int x=16;x<N-16;x++){
     int i=z*N+x;
     if(!wetA[i]&&fa[i]<1&&fb[i]>4)blockNew++;
     if(!wetA[i]) {
       worstWorsening=Math.max(worstWorsening,fb[i]-fa[i]);
       for(int d:new int[]{-1,1,-N,N})if(wetA[i+d]&&af[i]>=stage[i+d]&&bf[i]<stage[i+d])spills++;
     }
   }
   int created=0,wx=0,wz=0;double max=0;
   // Actual 1-block priority flood. Ignore the outer 16 blocks so the
   // subwindow boundary does not manufacture a site-specific spill.
   for(int z=16;z<N-16;z++)for(int x=16;x<N-16;x++){
    int i=z*N+x;
    if(!wetA[i]&&sa[i]<.5&&sb[i]>4){
      created++;if(sb[i]>max){max=sb[i];wx=cx+x-R;wz=cz+z-R;}
    }
   }
   if(sa[center]<.5&&sb[center]>4||blockNew>0||waterErr!=0||spills!=0)flags++;
   worst=Math.max(worst,max);
   System.out.printf(Locale.ROOT,"%s center (%d,%d) actual 1block spill %.3f→%.3f; new >4m fine cells %d; integer-block new >4m %d, max block spill worsening %.3f, waterErr %d, adjacentSpills %d%n",name,cx,cz,sa[center],sb[center],created,blockNew,worstWorsening,waterErr,spills);
  }
  System.out.printf(Locale.ROOT,"center flags %d, worst verified local depression %.3f%n",flags,worst);
  if(flags>0||worst>0)throw new AssertionError("new dry enclosure");
 }
}
