package dev.terraalpina.performance;

import java.util.AbstractList;
import java.util.List;
import java.util.RandomAccess;
import java.util.concurrent.*;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.core.BlockPos;

/** Minecraft 26.3's original ring candidates and forks, with exact biome selection on demand.
 * Immutable order. In Minecraft's surface resolver the +/-112 block search around (16*c+8)
 * can finish in chunks c-7...c+7, including negative axes. No approximate biome query.
 */
public final class DeferredRingPositions extends AbstractList<ChunkPos> implements RandomAccess {
    public interface Refine { ChunkPos resolve(int x,int z,RandomSource random); }
    private static final int REACH=7;
    private final int[] cx,cz;
    private final FutureTask<ChunkPos>[] resolved;
    private final java.util.concurrent.atomic.AtomicInteger surveyCount=new java.util.concurrent.atomic.AtomicInteger();
    public int resolvedCount(){return surveyCount.get();}
    @SuppressWarnings("unchecked")
    public DeferredRingPositions(long seed,int distance,int count,int spread,Refine refine) {
        cx=new int[count];cz=new int[count];
        resolved=(FutureTask<ChunkPos>[])new FutureTask<?>[count];
        RandomSource random=RandomSource.create(seed);
        double angle=random.nextDouble()*Math.PI*2.0;
        int inRing=0,ring=0;
        for(int i=0;i<count;i++) {
            double radius=4*distance+distance*ring*6+(random.nextDouble()-.5)*(distance*2.5);
            final int x=cx[i]=(int)Math.round(Math.cos(angle)*radius);
            final int z=cz[i]=(int)Math.round(Math.sin(angle)*radius);
            final RandomSource fork=random.fork();
            resolved[i]=new FutureTask<>(()->{surveyCount.incrementAndGet();return refine.resolve(x,z,fork);});
            angle+=Math.PI*2.0/spread;
            if(++inRing==spread){++ring;inRing=0;spread+=2*spread/(ring+1);
                spread=Math.min(spread,count-i);angle+=random.nextDouble()*Math.PI*2.0;}
        }
    }
    public int size(){return cx.length;}
    @Override public ChunkPos get(int i) {
        FutureTask<ChunkPos> f=resolved[i];f.run(); // one caller computes on its own thread; no executor starvation
        boolean interrupted=false;
        try {for(;;)try{return f.get();}catch(InterruptedException wait){interrupted=true;}
             catch(ExecutionException e){Throwable cause=e.getCause();if(cause instanceof Error error)throw error;
                if(cause instanceof RuntimeException err)throw err;throw new CompletionException(cause);}}
        finally{if(interrupted)Thread.currentThread().interrupt();}
    }
    @Override public boolean contains(Object o){
        if(!(o instanceof ChunkPos c))return false;
        int x=c.x(),z=c.z();
        for(int i=0;i<cx.length;i++) if(Math.abs((long)x-cx[i])<=REACH&&Math.abs((long)z-cz[i])<=REACH&&get(i).equals(c))return true;
        return false;
    }
    /** Lower bound to vanilla's (middleX,32,middleZ). Used only after a real valid structure was found.
     * Original iteration order and every possible improvement, including equal-distance tie policy, are preserved. */
    public double minimumDistSqr(int i,BlockPos from){
        long x=Math.max(0,Math.abs(16L*cx[i]+8-from.getX())-16*REACH);
        long z=Math.max(0,Math.abs(16L*cz[i]+8-from.getZ())-16*REACH);
        long y=32L-from.getY();
        return x*(double)x+y*(double)y+z*(double)z;
    }
}
