package dev.terraalpina.terrain;
import java.util.*;
import java.lang.management.*;
public final class RiverPerfProbe {
    static long digest=17,samples,wet,near;static final double SENT=0x1.345p101;
    static void sum(double v){long n=Double.doubleToRawLongBits(v);digest=(digest^n)*0x100000001b3L;}
    static void doSample(RiverNetwork net,double x,double z,double[] v){
        Arrays.fill(v,SENT);net.sample(x,z,v);for(double d:v)sum(d);
        if(Double.isFinite(v[0])&&v[0]<96)++near;
        if(v.length>5&&v[5]!=SENT&&Double.isFinite(v[5]))++wet;++samples;
    }
    public static void main(String[] args) {
        long seed=Long.parseLong(args[0]);int areaId=seed==654?0:1;
        ThreadMXBean bean=ManagementFactory.getThreadMXBean();long start=bean.getCurrentThreadCpuTime(), wall=System.nanoTime();
        RiverNetwork rn=RiverNetwork.forSeed(seed);
        double[][] buffers={new double[5],new double[6],new double[7],new double[9],new double[10],new double[12]};
        int[][] coords=areaId==0?new int[][]{{0,0},{-17408,7168}}:new int[][]{{-2304,-7168},{-1536,-6656}};
        for(int[] at:coords){
            long b=bean.getCurrentThreadCpuTime();long prev=samples;
            for(int i=0;i<36;i++){int x=at[0]+(i%6-3)*64,z=at[1]+(i/6-3)*64;doSample(rn,x,z,buffers[5]);}
            for(int pass=0;pass<4;pass++)for(int dz=-130;dz<=130;dz+=3)for(int dx=-129;dx<=129;dx+=3){
                int x=at[0]+dx,z=at[1]+dz;
                for(int t=0;t<6;t++)doSample(rn,x,z,buffers[(pass+t)%6]);
                if((dx & 3)==1)doSample(rn,x+0.125,z-0.25,buffers[5]);
            }
            System.out.printf("site=%d,%d probes=%d cpuMs=%d aggregate=%016x%n",at[0],at[1],samples-prev,(bean.getCurrentThreadCpuTime()-b)/1000000,digest);
        }
        // Independent real regional solver: watershed, erosion, macro shoreline, wet and dry columns.
        var terrain=new TerrainGenerator(seed,new WorldgenConfig(WorldgenConfig.Quality.STANDARD,64,28));
        int x0=coords[1][0],z0=coords[1][1]; long before=bean.getCurrentThreadCpuTime();
        var tile=terrain.regionAt(x0,z0);
        for(int z=z0;z<z0+512;z+=4)for(int x=x0;x<x0+512;x+=4){
          var m=terrain.regionAt(x,z);sum(m.heightAt(x,z));sum(m.waterAt(x,z));sum(m.marinePassageCell(x,z)?1:0);sum(m.headwaterChannelAt(x,z)?1:0);
        }
        System.out.printf("seed=%d probes=%d near=%d finiteStage=%d digest=%016x regionalCpuMs=%d totalCpuMs=%d elapsedMs=%d%n",seed,samples,near,wet,digest,(bean.getCurrentThreadCpuTime()-before)/1000000,(bean.getCurrentThreadCpuTime()-start)/1000000,(System.nanoTime()-wall)/1000000);
    }
}
