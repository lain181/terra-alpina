package dev.terraalpina.terrain;
import java.io.*;import java.util.*;import java.util.concurrent.*;
/** Samples release classes, not an independent artistic reconstruction. */
public final class CatchmentAudit {
  static final double[] p=new double[4];
  static double alpha(long s,double x,double z,boolean n){SpawnProvince.weights(s,x,z,p,n);return p[0];}
  static double qt(double[] a,double q){Arrays.sort(a);return a[(int)((a.length-1)*q)];}
  public static void main(String[] a)throws Exception{
    String dir=a[0];
    for(long s:new long[]{654,88599380,12345,486,42,1,11,0,-989,9982863,9057,31415}){
      // Every sampled block near the actual spawn must be Alpine, no holes.
      for(int x=-96;x<=96;x+=4)for(int z=-96;z<=96;z+=4)if(alpha(s,x,z,true)!=1)throw new AssertionError("spawn "+s+" "+x+","+z);
      for(boolean modern:new boolean[]{false,true}){
        ArrayList<Double> band=new ArrayList<>(),mid=new ArrayList<>();double[] shape=new double[144];double maxStep=0,max=0;int argx=0,argz=0;double minMid=1e20,maxMid=0;
        for(int i=0;i<144;i++){double t=i*Math.PI/72,c=Math.cos(t),d=Math.sin(t);int r90=-1,r50=-1,r10=-1,ra=-1;double last=1;
          for(int r=0;r<=5000;r+=8){double x=r*c,z=r*d;double aw=alpha(s,x,z,modern);
            if(Math.abs(1-(p[0]+p[1]+p[2]+p[3]))>1e-9||Arrays.stream(p).min().getAsDouble()<-.000000001)throw new AssertionError("weights");
            if(r90<0&&aw<=.9)r90=r;if(r50<0&&aw<=.5)r50=r;if(r10<0&&aw<=.1)r10=r;
            double f=modern?SpawnProvince.affinity(s,x,z):BiomeClimate.spawnLock(x,z);if(ra<0&&f<=.5)ra=r;
            if(last-aw>max&&r>800&&r<2200){max=last-aw;argx=(int)Math.round(x);argz=(int)Math.round(z);}
            if(r>=600&&r<=2600)maxStep=Math.max(maxStep,Math.abs(aw-last));last=aw;
          }
          if(r10>=0){band.add((double)(r10-r90));mid.add((double)r50);minMid=Math.min(minMid,r50);maxMid=Math.max(maxMid,r50);}shape[i]=ra;
        }
        double[] v=band.stream().mapToDouble(Double::doubleValue).toArray();
        System.out.printf(Locale.ROOT,"seed=%d gen=%d completeRays=%d 90to10med=%s boundary50=%s..%s affinity50=%.0f..%.0f maxStep8=%.3f example=(%d,%d)%n",s,modern?29:28,v.length,v.length>0?""+qt(v,.5):"-",v.length>0?""+minMid:"-",v.length>0?""+maxMid:"-",qt(shape,0),qt(shape,1),maxStep,argx,argz);
      }
      if(s==1||s==654||s==88599380||s==12345||s==486||s==42)try(var out=new DataOutputStream(new BufferedOutputStream(new FileOutputStream(dir+"/climate-"+s+".bin")))){
        for(int z=-3584;z<=3584;z+=16)for(int x=-3584;x<=3584;x+=16){
          for(boolean m:new boolean[]{false,true}){SpawnProvince.weights(s,x,z,p,m);for(double w:p)out.writeByte((int)Math.round(w*255));out.writeByte((int)Math.round(255*SpawnProvince.lock(s,x,z,m)));}
        }
      }
    }
    // Interleave different seeds at identical, fractional, negative, and remote coordinates.
    for(int i=0;i<20000;i++){double x=(i%29*191.5-2600),z=i%37*141.125-2500;double first=alpha(654,x,z,true);alpha(88599380,x,z,true);if(Double.doubleToLongBits(first)!=Double.doubleToLongBits(alpha(654,x,z,true)))throw new AssertionError("cross-seed cache");}
  }
}
