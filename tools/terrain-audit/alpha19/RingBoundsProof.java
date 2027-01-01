import dev.terraalpina.performance.DeferredRingPositions;import java.util.*;import java.util.concurrent.*;
import net.minecraft.core.BlockPos;import net.minecraft.world.level.ChunkPos;
public final class RingBoundsProof {
    static void check(boolean b,String label){if(!b)throw new AssertionError(label);}
    public static void main(String[] args)throws Exception{
        int membership=0,distances=0;var r=new java.util.Random(100350L);
        for(int idx=0;idx<25;idx++){
            long seed=r.nextLong();int spread=1+r.nextInt(8),n=20+r.nextInt(500),d=2+r.nextInt(70);
            var l=new DeferredRingPositions(seed,d,n,spread,(x,z,fork)->new ChunkPos(x+fork.nextInt(15)-7,z+fork.nextInt(15)-7));
            var oracle=new ArrayList<ChunkPos>(l);for(int i=0;i<2000;i++){
              var near=oracle.get(r.nextInt(n));var c=new ChunkPos(near.x()+r.nextInt(9)-4,near.z()+r.nextInt(9)-4);
              check(l.contains(c)==oracle.contains(c),"index membership");membership++;
              BlockPos at=new BlockPos(r.nextInt(80000)-40000,r.nextInt(1024)-512,r.nextInt(80000)-40000);
              int best=-1,fast=-1;var a=new ArrayList<Integer>();var b=new ArrayList<Integer>();
              double dist=Double.POSITIVE_INFINITY,jdist=dist;for(int k=0;k<n;k++){
                  var cp=oracle.get(k);var pos=new BlockPos(cp.getMiddleBlockX(),32,cp.getMiddleBlockZ());double v=pos.distSqr(at);
                  check(l.minimumDistSqr(k,at)<=v,"distance lower bound");distances++;
                  if(v<dist){a.add(k);if(k%13!=0){best=k;dist=v;}}
                  if(!(fast>=0 && l.minimumDistSqr(k,at)>=jdist)&&v<jdist){b.add(k);if(k%13!=0){fast=k;jdist=v;}}
              }
              check(best==fast&&a.equals(b),"distance tie/vanilla side effects");
            }
        }
        var c=new java.util.concurrent.atomic.AtomicInteger();var slow=new DeferredRingPositions(42,32,128,3,(x,z,f)->{c.incrementAndGet();try{Thread.sleep(100);}catch(Exception e){}return new ChunkPos(x,z);});
        check(!slow.contains(new ChunkPos(0,0))&&c.get()==0,"origin should resolve no far rings");
        try(var pool=Executors.newFixedThreadPool(12)){var futures=new ArrayList<Future<ChunkPos>>();for(int i=0;i<48;i++)futures.add(pool.submit(()->slow.get(0)));var truth=futures.getFirst().get();for(var a:futures)check(truth.equals(a.get()),"shared result");}
        check(c.get()==1,"concurrency exactly once");
        System.out.printf("PASS 25 seeds, %d membership cases, %d lower-bound cases + identical candidate call order (skipReferenced side effects), 48 concurrent queries single execution, zero rings evaluated at origin.%n",membership,distances);
    }
}
