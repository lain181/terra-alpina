package dev.terraalpina.terrain;

/** Longitudinal real water, not the idealised river spline. A dry centre may be a bar;
 * search the transverse section rather than counting a single bare sample as a broken river. */
public final class RiverGradeRegression {
 static void require(boolean v,String s){if(!v)throw new AssertionError(s);}
 public static void main(String[] args){
  int wet=0, bars=0,ups=0,gaps=0;
  for(long seed:new long[]{12345,2026,77777}){
   var t=new TerrainGenerator(seed,new WorldgenConfig(WorldgenConfig.Quality.STANDARD,48,17));
   var network=RiverNetwork.forSeed(seed);double[] rv=new double[6];
   for(var path:network.collectRiversInRange(7500)){
    var xx=path.xs();var zz=path.zs();int last=-1;
    for(int i=0;i<xx.length;i+=3){
     int x=(int)Math.round(xx[i]),z=(int)Math.round(zz[i]);
     if(Math.abs(x)>11000||Math.abs(z)>11000){last=-1;continue;}
     var r=t.regionAt(x,z);int w=r.waterAt(x,z);
     if(w>r.heightAt(x,z)){if(last>=0&&w>last)ups++;last=w;wet++;continue;}
     last=-1;bars++;network.sample(x,z,rv);int a=Math.max(0,i-1),b=Math.min(i+1,xx.length-1);
     double dx=xx[b]-xx[a],dz=zz[b]-zz[a],l=Math.max(1,Math.hypot(dx,dz));boolean bypass=false;
     for(int d=(int)(-rv[1]*1.6);d<=rv[1]*1.6;d+=4){
      int qx=(int)Math.round(x-d*dz/l),qz=(int)Math.round(z+d*dx/l);var q=t.regionAt(qx,qz);
      if(q.waterAt(qx,qz)>q.heightAt(qx,qz)){bypass=true;break;}
     }
     if(!bypass)gaps++;
    }
   }
   if(seed==12345){
    var a=t.regionAt(7400,-6478);var b=t.regionAt(4411,-6515);int up=a.waterAt(7400,-6478),down=b.waterAt(4411,-6515);
    require(up>a.heightAt(7400,-6478)&&down>b.heightAt(4411,-6515)&&up>=down,"Known river rises downstream: "+up+" -> "+down);
   }
  }
  System.out.printf("River profiles: %d submerged centres, %d dry centres, %d sampled rises, %d dry cross-sections%n",wet,bars,ups,gaps);
  require(wet>0&&ups==0&&gaps==0,"Fixed-seed river profile mismatch");
 }
}
