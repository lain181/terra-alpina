package dev.terraalpina.terrain;
import java.util.*;
import java.nio.file.*;
/** 4-connected components with no diagonal shortcuts; don't call border-truncated land patches islands. */
public class SeaAudit {
    static int[] components(boolean[] mask,int n) {
        boolean[] seen=new boolean[mask.length];int[] queue=new int[mask.length];int count=0,borderCells=0,largest=0,interior=0,interiorCells=0;
        for(int i=0;i<mask.length;i++) if(mask[i]&&!seen[i]){
            int k=0,end=1;queue[0]=i;seen[i]=true;boolean border=false;
            while(k<end){
                int v=queue[k++],x=v%n,z=v/n;
                if(x==0||x==n-1||z==0||z==n-1)border=true;
                if(x>0&&!seen[v-1]&&mask[v-1]){seen[v-1]=true;queue[end++]=v-1;}
                if(x<n-1&&!seen[v+1]&&mask[v+1]){seen[v+1]=true;queue[end++]=v+1;}
                if(z>0&&!seen[v-n]&&mask[v-n]){seen[v-n]=true;queue[end++]=v-n;}
                if(z<n-1&&!seen[v+n]&&mask[v+n]){seen[v+n]=true;queue[end++]=v+n;}
            }
            count++;if(border)borderCells+=end;else{interior++;interiorCells+=end;}
            largest=Math.max(largest,end);
        }
        return new int[]{count,borderCells,largest,interior,interiorCells};
    }
    public static void main(String[] args) {
        Locale.setDefault(Locale.ROOT);
        long[] seeds={77777,12345,2026,87923,-44791};
        int total=0,macroSea=0,edgeSea=0,actualDry=0,seaWet=0,otherWet=0,checked=0;
        for(long seed:seeds){
            int n=193;boolean[] mask=new boolean[n*n];int wet=0;
            for(int j=0;j<n;j++)for(int i=0;i<n;i++){
                boolean ocean=BiomeClimate.oceanWeight(seed,(i-n/2)*192,(j-n/2)*192)>.50;
                mask[j*n+i]=ocean;if(ocean)wet++;
            }
            int[] c=components(mask,n);total+=n*n;macroSea+=wet;edgeSea+=c[1];
            System.out.printf("macro %d: ocean %.1f%%, edge-connected %.1f%% of marine cells, biggest basin %.0f km2%n",seed,100.*wet/(n*n),100.*c[1]/wet,c[2]*192.*192/1e6);
            // Equal-area strata, one jittered coordinate per cell. Sparse columns estimate cover, not connectivity.
            var g=new TerrainGenerator(seed,new WorldgenConfig(WorldgenConfig.Quality.STANDARD,8,17));
            int strata=(args.length>0)?Integer.parseInt(args[0]):6,span=36864/strata;
            var rng=new SplittableRandom(seed^17390129);int[] land=new int[3];
            for(int j=0;j<strata;j++)for(int i=0;i<strata;i++){
                int x=-18432+i*span+rng.nextInt(span),z=-18432+j*span+rng.nextInt(span);
                var rm=g.regionAt(x,z);double h=rm.heightAt(x,z);int w=rm.waterAt(x,z);
                int kind=w<=h?0:(w==BiomeClimate.SEA_LEVEL&&BiomeClimate.oceanWeight(seed,x,z)>0.02?1:2);
                land[kind]++;
            }
            actualDry+=land[0];seaWet+=land[1];otherWet+=land[2];checked+=strata*strata;
            System.out.printf("resolved %d: dry/marine-candidate/other-water %s%n",seed,Arrays.toString(land));
        }
        System.out.printf("macro ocean edge-connected %.2f%% over 5 finite windows; resolved %d strata dry %.1f%% sea-level marine-candidate %.1f%% inland/other wet %.1f%%%n",100.*edgeSea/macroSea,checked,100.*actualDry/checked,100.*seaWet/checked,100.*otherWet/checked);
    }
}
