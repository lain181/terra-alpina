package dev.terraalpina.terrain;
import java.lang.reflect.*;import java.util.*;import java.io.*;
/** Actual final terrain and block-water check, including the coarse-grid seams. */
public class BasinCoherenceAudit {
 static Object field(Object o,String n)throws Exception{var f=o.getClass().getDeclaredField(n);f.setAccessible(true);return f.get(o);}
 @SuppressWarnings("unchecked")
 static GlacialLakes.Lake lake(TerrainGenerator t,String kind,int cx,int cz)throws Exception{
   var g=(GlacialLakes)field(t,"hydrology");
   if(kind.equals("home"))return ((RegionCache<GlacialLakes.Lake>)field(g,"basins")).get(Integer.MIN_VALUE,0);
   var ex=(ExpandedLakes)field(g,"expanded");
   return switch(kind){case "rift"->ex.riftAt(cx,cz).lake();case "large"->ex.largeAt(cx,cz).lake();case "mega"->ex.megaAt(cx,cz).lake();default->((RegionCache<GlacialLakes.Lake>)field(g,"basins")).get(cx,cz);};
 }
 static int[] dx={1,-1,0,0},dz={0,0,1,-1};
 record Stats(int wet,int components,int largest,int openFaces,int steepEdges,double shelfMean,double midMean,double deepMean,int shoreSamples,int midSamples,int deepSamples,double maxDepth){}
 static Stats metrics(double[] h,int[] w,int nx,int nz,int level,int step){
   int n=h.length,wet=0,comps=0,largest=0,open=0,steep=0,sn=0,mn=0,dn=0;double sum=0,mids=0,deeps=0,max=0;
   boolean[] flooded=new boolean[n],seen=new boolean[n];
   for(int i=0;i<n;i++)if(w[i]==level&&w[i]>Math.floor(h[i])){flooded[i]=true;wet++;max=Math.max(max,level-h[i]);}
   int[] q=new int[n];float[] dist=new float[n];Arrays.fill(dist,Float.POSITIVE_INFINITY);
   for(int i=0;i<n;i++)if(flooded[i]){
    int x=i%nx,z=i/nx;
    for(int k=0;k<4;k++){int xx=x+dx[k],zz=z+dz[k];if(xx<0||zz<0||xx>=nx||zz>=nz)continue;int j=zz*nx+xx;
     if(!flooded[j]){dist[i]=step*.5f;if(Math.floor(h[j])<level && w[j]!=level)open++;if(level-h[i]>4)steep++;}
    }
    if(!seen[i]){int tail=1;q[0]=i;seen[i]=true;comps++;
     for(int k=0;k<tail;k++){int at=q[k],ax=at%nx,az=at/nx;for(int d=0;d<4;d++){int xx=ax+dx[d],zz=az+dz[d];if(xx<0||zz<0||xx>=nx||zz>=nz)continue;int j=zz*nx+xx;if(flooded[j]&&!seen[j]){seen[j]=true;q[tail++]=j;}}}
     largest=Math.max(largest,tail);}
   }
   for(int z=1;z<nz-1;z++)for(int x=1;x<nx-1;x++){int i=z*nx+x;dist[i]=Math.min(dist[i],Math.min(dist[i-1],dist[i-nx])+step);}
   for(int z=nz-2;z>=1;z--)for(int x=nx-2;x>=1;x--){int i=z*nx+x;dist[i]=Math.min(dist[i],Math.min(dist[i+1],dist[i+nx])+step);}
   for(int i=0;i<n;i++)if(flooded[i]){
    double depth=level-h[i];if(dist[i]<20){sn++;sum+=depth;}else if(dist[i]<60){mn++;mids+=depth;}else if(dist[i]<100){dn++;deeps+=depth;}
   }
   return new Stats(wet,comps,largest,open,steep,sum/Math.max(1,sn),mids/Math.max(1,mn),deeps/Math.max(1,dn),sn,mn,dn,max);
 }
 public static void main(String[] args)throws Exception{
   Locale.setDefault(Locale.ROOT);
   long s=Long.parseLong(args[0]);String kind=args[1];int cx=Integer.parseInt(args[2]),cz=Integer.parseInt(args[3]);String out=args[4];int step=Integer.parseInt(args[5]);
   var old=new TerrainGenerator(s,new WorldgenConfig(WorldgenConfig.Quality.STANDARD,48,21));var now=new TerrainGenerator(s,new WorldgenConfig(WorldgenConfig.Quality.STANDARD,48,22));
   var a=lake(old,kind,cx,cz);var b=lake(now,kind,cx,cz);if(a.width()==0||b.width()==0||a.level()!=b.level())throw new AssertionError("Lake absent or stage changed");
   int x0=Math.min(a.x(),b.x())-16,z0=Math.min(a.z(),b.z())-16;
   int x1=Math.max(a.x()+a.spacing()*(a.width()-1),b.x()+b.spacing()*(b.width()-1))+16;
   int z1=Math.max(a.z()+a.spacing()*(a.rows()-1),b.z()+b.spacing()*(b.rows()-1))+16;
   int nx=(x1-x0)/step+1,nz=(z1-z0)/step+1,n=nx*nz;
   double[] h0=new double[n],h1=new double[n];int[] w0=new int[n],w1=new int[n];
   int seam=0,badSeam=0,changed=0,wetChange=0,deepChanged=0,shoreX=0,shoreZ=0,deepX=0,deepZ=0;double maxChange=0,deep=0;
   try(var csv=new PrintWriter(out+".csv")){csv.println("x,z,base,after,oldwater,water");
    for(int j=0;j<nz;j++)for(int i=0;i<nx;i++){
     int x=x0+i*step,z=z0+j*step,k=j*nx+i;var m0=old.regionAt(x,z);var m1=now.regionAt(x,z);
     h0[k]=m0.heightAt(x,z);h1[k]=m1.heightAt(x,z);w0[k]=m0.waterAt(x,z);w1[k]=m1.waterAt(x,z);
     if(Double.doubleToLongBits(h0[k])!=Double.doubleToLongBits(h1[k])||w0[k]!=w1[k])changed++;
     boolean wet0=w0[k]==a.level()&&w0[k]>Math.floor(h0[k]),wet1=w1[k]==a.level()&&w1[k]>Math.floor(h1[k]);
     if(wet0!=wet1)wetChange++;
     if(wet0&&wet1){
      double delta=h1[k]-h0[k];if(Math.abs(delta)>maxChange){maxChange=Math.abs(delta);shoreX=x;shoreZ=z;}
      if(a.level()-h1[k]>deep){deep=a.level()-h1[k];deepX=x;deepZ=z;}
      if(a.level()-h0[k]>60&&Math.abs(delta)>.001)deepChanged++;
     }
     if(Math.floorMod(x,512)==0){var q=now.regionAt(x-1,z);seam++;if(q.waterAt(x,z)!=w1[k]||Math.abs(q.heightAt(x,z)-h1[k])>1e-5)badSeam++;}
     if(Math.floorMod(z,512)==0){var q=now.regionAt(x,z-1);seam++;if(q.waterAt(x,z)!=w1[k]||Math.abs(q.heightAt(x,z)-h1[k])>1e-5)badSeam++;}
     if(i%Math.max(1,4/step)==0&&j%Math.max(1,4/step)==0)csv.printf("%d,%d,%.4f,%.4f,%d,%d%n",x,z,h0[k],h1[k],wet0?w0[k]:0,wet1?w1[k]:0);
    }
   }
   Stats p=metrics(h0,w0,nx,nz,a.level(),step),q=metrics(h1,w1,nx,nz,b.level(),step);
   System.out.printf("seed=%d kind=%s stage=%d bbox=%d,%d..%d,%d cols=%d step=%d changed=%d wetDeltaCols=%d seamPairs=%d bad=%d deepChanged=%d maxDelta=%.3f at=%d,%d deepest=%.2f at=%d,%d%n",s,kind,a.level(),x0,z0,x1,z1,n,step,changed,wetChange,seam,badSeam,deepChanged,maxChange,shoreX,shoreZ,deep,deepX,deepZ);
   System.out.println("before "+p);System.out.println("after  "+q);
   if(q.components()!=1 || q.openFaces()>p.openFaces() || badSeam!=0)throw new AssertionError("Lake coherence or seam regression");
   if(q.wet()<p.wet()*.90||q.wet()>p.wet()*1.10)throw new AssertionError("Unexpected >10% footprint change");
 }
}
