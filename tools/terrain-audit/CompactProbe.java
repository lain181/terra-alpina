package dev.terraalpina.terrain;

import java.io.*;
import java.util.*;

public final class CompactProbe {
    public static void main(String[] args) throws Exception {
        long seed=Long.parseLong(args[0]);
        int x0=Integer.parseInt(args[1]), z0=Integer.parseInt(args[2]);
        int radius=Integer.parseInt(args[3]), step=Integer.parseInt(args[4]);
        var old=new TerrainGenerator(seed,new WorldgenConfig(WorldgenConfig.Quality.STANDARD,56,21));
        var now=new TerrainGenerator(seed,new WorldgenConfig(WorldgenConfig.Quality.STANDARD,56,22));
        double[] rv=new double[6];
        int n=0,wetChange=0,both=0,stage=0,riverErr=0,landSlopesChanged=0,changed=0;
        double maxDelta=0,maxSeam=0;
        try(var out=new PrintWriter(new BufferedWriter(new FileWriter(args[5])))){
            out.println("x,z,old,new,oldwater,newwater,ocean,river,old_slope,new_slope");
            for(int z=z0-radius;z<=z0+radius;z+=step)for(int x=x0-radius;x<=x0+radius;x+=step) {
                var a=old.regionAt(x,z);var b=now.regionAt(x,z);
                double ha=a.heightAt(x,z),hb=b.heightAt(x,z);
                int wa=a.waterAt(x,z),wb=b.waterAt(x,z);
                double sw=BiomeClimate.oceanWeight(seed,x,z);
                boolean waWet=wa>Math.floor(ha), wbWet=wb>Math.floor(hb);
                RiverNetwork.forSeed(seed).sample(x,z,rv);
                boolean controlled=rv[0]<rv[1]*1.3 || rv[2]>.5 || waWet&&wa!=64;
                double beforeSlope=a.slopeAt(x,z),afterSlope=b.slopeAt(x,z);
                n++; if(waWet!=wbWet)wetChange++; if(waWet&&wbWet){both++;if(wa!=wb)stage++;}
                if(controlled&&(wa!=wb||waWet!=wbWet||waWet&&ha!=hb))riverErr++;
                if(ha!=hb)changed++;
                maxDelta=Math.max(maxDelta,Math.abs(ha-hb));
                if(!waWet&&!wbWet&&beforeSlope<.6&&afterSlope>=.6)landSlopesChanged++;
                if((x&511)==0)maxSeam=Math.max(maxSeam,Math.abs(hb-now.regionAt(x-1,z).heightAt(x,z)));
                if((z&511)==0)maxSeam=Math.max(maxSeam,Math.abs(hb-now.regionAt(x,z-1).heightAt(x,z)));
                out.printf(Locale.ROOT,"%d,%d,%.5f,%.5f,%d,%d,%.4f,%b,%.4f,%.4f%n",x,z,ha,hb,wa,wb,sw,controlled,beforeSlope,afterSlope);
            }
        }
        System.out.printf(Locale.ROOT,"seed=%d N=%d changed=%d maxDelta=%.3f wetChange=%d bothWet=%d stageChanged=%d riverOrRaisedLakeMismatch=%d newlySteepDry=%d seamMax=%.8f%n",seed,n,changed,maxDelta,wetChange,both,stage,riverErr,landSlopesChanged,maxSeam);
    }
}
