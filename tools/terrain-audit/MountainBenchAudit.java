package dev.terraalpina.terrain;
import java.util.Locale;
/** Actual STANDARD terrain; run with the two JARs before the audit classes on their classpaths.
 * Example sites are diagnostics, not fixed locations in the runtime algorithm. */
public final class MountainBenchAudit {
    static double h(TerrainGenerator t,int x,int z){return t.regionAt(x,z).heightAt(x,z);}
    public static void main(String[] args) {
        Locale.setDefault(Locale.ROOT);
        int[] seeds={77777,12345};int[][][] sites={{{-2686,7672,1,-1},{-2532,7394,1,-1},{-2784,7640,1,-1}},{{6634,-6280,1,1},{6332,-6398,-1,-1}}};
        int successes=0,count=0;
        for(int p=0;p<seeds.length;p++){
            var terrain=new TerrainGenerator(seeds[p],new WorldgenConfig(WorldgenConfig.Quality.STANDARD,56,17));
            for(int[] s:sites[p]){
                int x=s[0],z=s[1],vx=s[2],vz=s[3]; double lo=1e9,hi=-1e9,centre=h(terrain,x,z);
                int dry=0;
                for(int j=-2;j<=2;j++)for(int i=-2;i<=2;i++){double a=h(terrain,x+i,z+j);lo=Math.min(lo,a);hi=Math.max(hi,a);if(terrain.regionAt(x+i,z+j).waterAt(x+i,z+j)<=a)dry++;}
                double toe=1e9;for(int t=6;t<=18;t++)toe=Math.min(toe,h(terrain,x+t*vx,z+t*vz));
                int len=1;for(int sign:new int[]{-1,1})for(int t=1;t<=22;t++){
                    double a=h(terrain,x+t*vx*sign,z+t*vz*sign);
                    if(Math.abs(a-centre)>1.75)break;len++;
                }
                System.out.printf("seed=%d x=%d z=%d y=%.2f footprint=%.2f, dry=%d/25, tread span=%.1f, lower toe=%.1f below%n",
                  seeds[p],x,z,centre,hi-lo,dry,(len-1)*Math.hypot(vx,vz),centre-toe);
                if(hi-lo<=1.65 && dry==25 && centre-toe>5 && len>=5)successes++;count++;
            }
            int cx=p==0?-3072:6656,cz=p==0?7578:-6280;double worst=0;int samples=0;
            for(int d=-200;d<=200;d++){int zz=cz+d;
                var a=terrain.regionAt(cx-1,zz);var b=terrain.regionAt(cx,zz);
                worst=Math.max(worst,Math.abs(a.heightAt(cx,zz)-b.heightAt(cx,zz)));
                if(a.waterAt(cx,zz)!=b.waterAt(cx,zz))throw new AssertionError("water seam");samples++;
            }
            System.out.printf("overlap %d positions=%d maxDelta=%.8f%n",seeds[p],samples,worst);if(worst>.001)throw new AssertionError("shelf seam");
        }
        if(Boolean.getBoolean("terrain.alpha5.gates") && successes!=count)throw new AssertionError("Lost physically useful dry shelves: "+successes+"/"+count);
    }
}
