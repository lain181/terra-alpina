package dev.terraalpina.terrain;

import java.lang.reflect.Method;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;

/** Runs only the real 26.3 Fabric terrain implementation; no Minecraft install, UI or downloads.
 * JAVA_HOME=JDK25 python tools/terrain-audit/run.py [output directory]. */
public final class NaturalTerrainAudit {
    static final long[] SEEDS={77777,12345,2026,87923,-44791};
    static final int[] COLORS={0xa2aabe,0x799353,0x486f55,0xaa8760,0x416fa1};
    static Method river,coast;
    static {try{
        river=WorldHeightField.class.getDeclaredMethod("applyContinentalRivers",long.class,double.class,double.class,double.class,double.class,double[].class,double[].class);
        coast=WorldHeightField.class.getDeclaredMethod("applyOceanCoast",long.class,double.class,double.class,double.class,double[].class,double[].class);
        river.setAccessible(true);coast.setAccessible(true);
    }catch(Exception e){throw new ExceptionInInitializerError(e);}}
    static void check(boolean ok,String msg){if(!ok)throw new AssertionError(msg);}
    static double quant(List<Double> v,double p){Collections.sort(v);return v.get((int)((v.size()-1)*p));}
    static void macro(Path out)throws Exception{
        long[] all=new long[5]; long same=0,neighbors=0,ecotone=0,landN=0;double[] w=new double[4];
        int n=193,step=192;
        for(long seed:SEEDS){
            long[] each=new long[5]; int[][] ids=new int[n][n];
            BufferedImage img=new BufferedImage(n,n,BufferedImage.TYPE_INT_RGB);
            for(int j=0;j<n;j++)for(int i=0;i<n;i++){
                int x=(i-n/2)*step,z=(j-n/2)*step;
                BiomeClimate.provinceWeights(seed,x,z,w);
                check(Math.abs(w[0]+w[1]+w[2]+w[3]-1)<1e-8,"province sum");int k=0;
                for(int l=1;l<4;l++)if(w[l]>w[k])k=l;
                if(x*x+z*z<1000*1000)check(w[0]==1,"spawn core");
                if(BiomeClimate.oceanWeight(seed,x,z)>.5)k=4;
                if(k!=4){landN++;if(w[k]<.8)ecotone++;}
                ids[j][i]=k;each[k]++;all[k]++;img.setRGB(i,j,COLORS[k]);
                if(i>0&&k<4&&ids[j][i-1]<4){neighbors++;if(k==ids[j][i-1])same++;}
                if(j>0&&k<4&&ids[j-1][i]<4){neighbors++;if(k==ids[j-1][i])same++;}
            }
            System.out.printf("macro seed=%d count=%s%n",seed,Arrays.toString(each));
            if(out!=null)ImageIO.write(img,"png",out.resolve("macro-"+seed+".png").toFile());
        }
        if (Boolean.getBoolean("terrain.gates")) {
            double land=landN/(double)(landN+all[4]);
            check(land>=.75 && land<=.85,"fixed-sample continental balance");
            for(int i=0;i<4;i++)check(all[i]/(double)landN>.15&&all[i]/(double)landN<.37,"province collapsed or consumed land");
            check(same/(double)neighbors>.88,"adjacent land incoherent");
        }
        System.out.printf("dominant land only Alpine/Scottish/Boreal/Volcanic (pct): %.2f %.2f %.2f %.2f; ocean proxy all: %.2f; adjacent land agreement: %.2f; mixed land: %.2f%n",100.*all[0]/landN,100.*all[1]/landN,100.*all[2]/landN,100.*all[3]/landN,100.*all[4]/(landN+all[4]),100.*same/neighbors,100.*ecotone/landN);
    }
    static void transects()throws Exception{
        // Stress test high-valley crossings independent of their frequency. Not a real-world frequency estimate.
        List<Double> banks=new ArrayList<>();double steepest=0;long cnt=0,all=0;
        for(long seed:SEEDS)for(int sw:new int[]{10,20,36})for(int relief:new int[]{40,100,180}){
            double[] w={.1,.5,.3,.1},rv={0,sw,0,0,.4};double prev=0,max=0;
            for(int d=0;d<sw*10+150;d+=2){rv[0]=d;double h=(double)river.invoke(null,seed,7300.+d,9000.,80.+relief,80.,w,rv);
                check(Double.isFinite(h),"river finite");if(d!=0){double slope=Math.abs(h-prev)/2;max=Math.max(max,slope);if(slope>1.732)cnt++;all++;}prev=h;}
            banks.add(max);steepest=Math.max(steepest,max);
        }
        if(Boolean.getBoolean("terrain.gates"))check(quant(banks,.95)<2.0,"routine high-incision transects became near-vertical again");
        System.out.printf("river transects=%d: p50 and p95 of worst cross-bank rise/run %.3f %.3f; max %.3f; samples above 60 deg %.2f%%%n",banks.size(),quant(banks,.5),quant(banks,.95),steepest,100.*cnt/all);
    }
    static void region(Path out,long seed,int cx,int cz)throws Exception{
        TerrainGenerator g=new TerrainGenerator(seed,new WorldgenConfig(WorldgenConfig.Quality.STANDARD,32,17));
        List<Double> slopes=new ArrayList<>(),seams=new ArrayList<>();int n=81,step=8;
        BufferedImage img=new BufferedImage(n,n,BufferedImage.TYPE_INT_RGB);
        double lo=1e9,hi=-1e9;int flooded=0;
        for(int j=0;j<n;j++)for(int i=0;i<n;i++){int x=cx+(i-n/2)*step,z=cz+(j-n/2)*step;
            RegionMap r=g.regionAt(x,z);double h=r.heightAt(x,z);int water=r.waterAt(x,z);
            double hx=g.regionAt(x+1,z).heightAt(x+1,z),hz=g.regionAt(x,z+1).heightAt(x,z+1);double s=Math.hypot(hx-h,hz-h);
            check(Double.isFinite(h)&&Double.isFinite(s),"finite");lo=Math.min(lo,h);hi=Math.max(hi,h);
            if(water>h)flooded++;else slopes.add(s);
            if(Math.floorMod(x,512)==0){double other=g.regionAt(x-1,z).heightAt(x,z);seams.add(Math.abs(h-other));}
            int shade=(int)Math.clamp(112+(h-64)*.6+(hx-h-hz+h)*28,25,244);
            img.setRGB(i,j,water>h?0x386788:(shade<<16|shade<<8|shade));
        }
        if(Boolean.getBoolean("terrain.gates")&&!seams.isEmpty())check(quant(seams,1)<0.20,"discontinuity in overlapping region outputs");
        System.out.printf("region %d (%d,%d) heights %.1f..%.1f, flooded %.1f%%, dry slopes p50/p95 %.3f/%.3f, duplicate-region-edge max %.4f%n",seed,cx,cz,lo,hi,100.*flooded/(n*n),slopes.isEmpty()?0:quant(slopes,.5),slopes.isEmpty()?0:quant(slopes,.95),seams.isEmpty()?0:quant(seams,1));
        if(out!=null)ImageIO.write(img,"png",out.resolve("relief-"+seed+"-"+cx+"-"+cz+".png").toFile());
    }
    public static void main(String[] args)throws Exception{
        Locale.setDefault(Locale.ROOT);Path p=args.length==0?null:Files.createDirectories(Path.of(args[0]));macro(p);transects();
        region(p,77777,-3328,5376);region(p,12345,6656,-6144);region(p,2026,-8704,-7680);
    }
}
