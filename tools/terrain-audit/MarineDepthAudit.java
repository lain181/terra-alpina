package dev.terraalpina.terrain;

import java.io.PrintWriter;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Locale;

/** Paired real Alpha 6 and gen18 terrain probes. Not an image or a biome proxy. */
public final class MarineDepthAudit {
    private static final WorldgenConfig.Quality QUALITY=WorldgenConfig.Quality.STANDARD;
    private static final int SEA=BiomeClimate.SEA_LEVEL;
    private static final int[][] DELTAS={{1,0},{-1,0},{0,1},{0,-1}};
    private static TerrainGenerator terrain(long seed,int generation) {
        return new TerrainGenerator(seed,new WorldgenConfig(QUALITY,64,generation));
    }
    private static long key(int x,int z){return ((long)x<<32)|(z&0xffffffffL);}
    private static void mismatch(String kind,long seed,int x,int z) {
        throw new AssertionError(kind+" seed="+seed+" x="+x+" z="+z);
    }
    private static double inspect(TerrainGenerator old,TerrainGenerator neu,long s,int x,int z,PrintWriter csv) {
        var a=old.regionAt(x,z);var b=neu.regionAt(x,z);
        var h0=a.heightAt(x,z);var h1=b.heightAt(x,z);var w0=a.waterAt(x,z);var w1=b.waterAt(x,z);
        if(w0!=w1 || (w0>h0)!=(w1>h1))mismatch("water stage/footprint changed",s,x,z);
        if(h0!=h1 && (w0!=SEA || !b.deepMarineCell(x,z) || h0>55 || h1>56))
            mismatch("protected terrain changed",s,x,z);
        if(csv!=null)csv.printf(Locale.ROOT,"%d,%d,%.5f,%.5f,%d,%d%n",x,z,h0,h1,w0,b.deepMarineCell(x,z)?1:0);
        return h1-h0;
    }
    private static void square(long s,int cx,int cz,int extent,int step,String csvPath) throws Exception {
        var old=terrain(s,17);var neu=terrain(s,18);
        int n=0,wet=0,lower=0,raise=0,deepX=cx,deepZ=cz;double min=0,max=0;
        try(PrintWriter csv=csvPath==null?null:new PrintWriter(csvPath)) {
            if(csv!=null)csv.println("x,z,baseline,changed,water,marine_source");
            for(int z=cz-extent;z<=cz+extent;z+=step)for(int x=cx-extent;x<=cx+extent;x+=step) {
                double d=inspect(old,neu,s,x,z,csv);n++;
                var r=old.regionAt(x,z);if(r.heightAt(x,z)<r.waterAt(x,z))wet++;
                if(d<0)lower++;
                if(d>0)raise++;
                if(d<min){min=d;deepX=x;deepZ=z;}
                max=Math.max(max,d);
            }
        }
        var a=old.regionAt(deepX,deepZ);var b=neu.regionAt(deepX,deepZ);
        System.out.printf(Locale.ROOT,"seed=%d centre=(%d,%d) extent=%d step=%d columns=%d wet=%d lower=%d raise=%d minDelta=%+.2f maxDelta=%+.2f strongest=(%d,%d) bed=%.2f -> %.2f%n",
            s,cx,cz,extent,step,n,wet,lower,raise,min,max,deepX,deepZ,a.heightAt(deepX,deepZ),b.heightAt(deepX,deepZ));
    }
    private static void lake(long s,int x0,int z0) {
        var old=terrain(s,17); var neu=terrain(s,18);
        var q=new ArrayDeque<Long>();var seen=new HashSet<Long>();
        q.add(key(x0,z0));seen.add(key(x0,z0));int wet=0,visited=0;
        while(!q.isEmpty()) {
            long p=q.removeFirst();int x=(int)(p>>32),z=(int)p;
            var a=old.regionAt(x,z);double h=a.heightAt(x,z);int w=a.waterAt(x,z);
            if(inspect(old,neu,s,x,z,null)!=0)mismatch("closed-lake bottom or bank changed",s,x,z);
            visited++;
            if(w!=SEA||h>=SEA)continue;
            if(++wet>100000 || Math.max(Math.abs(x-x0),Math.abs(z-z0))>520)
                mismatch("control area is not closed",s,x,z);
            for(int[] d:DELTAS) {
                long t=key(x+d[0],z+d[1]);
                if(seen.add(t))q.addLast(t);
            }
        }
        if(wet<2500)mismatch("control lake was not traversed",s,x0,z0);
        System.out.printf("closed lake %d (%d,%d) wet=%d, %d positions unchanged including dry boundary%n",s,x0,z0,wet,visited);
    }
    private static void order(long s,int x0,int z0) {
        var forward=terrain(s,18);var reverse=terrain(s,18);
        int n=1025;double[] h=new double[n];int[] w=new int[n];
        for(int i=0;i<n;i++) {
            int x=x0+i-512,z=z0+(i%17)-8;var m=forward.regionAt(x,z);
            h[i]=m.heightAt(x,z);w[i]=m.waterAt(x,z);
        }
        int changed=0;
        var old=terrain(s,17);
        for(int i=n-1;i>=0;i--) {
            int x=x0+i-512,z=z0+(i%17)-8;var m=reverse.regionAt(x,z);
            if(m.heightAt(x,z)!=h[i] || m.waterAt(x,z)!=w[i])mismatch("sampling order changed",s,x,z);
            if(h[i]!=old.regionAt(x,z).heightAt(x,z))changed++;
        }
        if(changed==0)mismatch("order test did not intersect relief",s,x0,z0);
        System.out.printf("reverse order + region boundaries, %d positions identical, %d alpha7 seabed positions in transect%n",n,changed);
    }
    private static void seams(long s,int x0,int z0) {
        var old=terrain(s,17);var now=terrain(s,18);
        int sx=Math.floorDiv(x0,512)*512,sz=Math.floorDiv(z0,512)*512;
        int n=0,altered=0;double worst=0,oldWorst=0;
        for(int edge=0;edge<2;edge++)for(int k=-192;k<=192;k++) {
            int x=edge==0?sx:x0+k,z=edge==0?z0+k:sz;
            int dx=edge==0?1:0,dz=edge==0?0:1;
            var a=old.regionAt(x-dx,z-dz);var b=old.regionAt(x,z);
            var p=now.regionAt(x-dx,z-dz);var q=now.regionAt(x,z);
            double alpha6=Math.abs(a.heightAt(x,z)-b.heightAt(x,z));
            double alpha7=Math.abs(p.heightAt(x,z)-q.heightAt(x,z));
            if(alpha7>alpha6+1e-8 || p.waterAt(x,z)!=q.waterAt(x,z))
                mismatch("new mismatch at shared edge",s,x,z);
            if(q.heightAt(x,z)!=b.heightAt(x,z))altered++;
            worst=Math.max(worst,alpha7);oldWorst=Math.max(oldWorst,alpha6);n++;
        }
        if(altered==0)mismatch("seam test did not intersect relief",s,x0,z0);
        System.out.printf("edge-owner comparison: %d points, %d changed seabed; worst old %.8f/new %.8f%n",
            n,altered,oldWorst,worst);
    }

    public static void main(String[] args) throws Exception {
        switch(args[0]) {
            case "square" -> square(Long.parseLong(args[1]),Integer.parseInt(args[2]),Integer.parseInt(args[3]),
                    Integer.parseInt(args[4]),Integer.parseInt(args[5]),args.length>6?args[6]:null);
            case "lake" -> lake(Long.parseLong(args[1]),Integer.parseInt(args[2]),Integer.parseInt(args[3]));
            case "order" -> order(Long.parseLong(args[1]),Integer.parseInt(args[2]),Integer.parseInt(args[3]));
            case "seams" -> seams(Long.parseLong(args[1]),Integer.parseInt(args[2]),Integer.parseInt(args[3]));
            default -> throw new IllegalArgumentException(args[0]);
        }
    }
}
