package dev.terraalpina.terrain;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.atomic.AtomicReferenceArray;

final class RegionCache<T> {
   private final int capacity;
   private final RegionCache.Builder<T> builder;
   private final LinkedHashMap<Long, T> completed = new LinkedHashMap<>(16, 0.75F, true);
   private final Map<Long, FutureTask<T>> pending = new HashMap<>();
   private final AtomicReferenceArray<RegionCache.Entry<T>> l1;
   private final int l1Mask;

   RegionCache(int var1, RegionCache.Builder<T> var2) {
      this.capacity = var1;
      this.builder = var2;
      int var3 = Math.max(64, Math.min(2048, var1 * 4));
      int var4 = Integer.highestOneBit(var3 - 1) << 1;
      this.l1 = new AtomicReferenceArray<>(var4);
      this.l1Mask = var4 - 1;
   }

   private int slot(long var1) {
      int var3 = (int)(var1 ^ var1 >>> 32);
      var3 ^= var3 >>> 16;
      var3 *= -2048144789;
      var3 ^= var3 >>> 13;
      return var3 & this.l1Mask;
   }

   T get(int var1, int var2) {
      long var3 = (long)var1 << 32 | var2 & 4294967295L;
      int var5 = this.slot(var3);
      RegionCache.Entry<T> var6 = this.l1.getAcquire(var5);
      if (var6 != null && var6.key == var3) {
         return var6.value;
      } else {
         FutureTask<T> var7;
         boolean var8;
         synchronized (this) {
            T var10 = this.completed.get(var3);
            if (var10 != null) {
               this.l1.setRelease(var5, new RegionCache.Entry<>(var3, var10));
               return var10;
            }

            var7 = this.pending.get(var3);
            var8 = var7 == null;
            if (var8) {
               var7 = new FutureTask<>(() -> this.builder.build(var1, var2));
               this.pending.put(var3, var7);
            }
         }

         if (!var8) {
            return await(var7);
         } else {
            T var30;
            try {
               var7.run();
               T var9 = await(var7);
               synchronized (this) {
                  this.completed.put(var3, var9);
                  if (var9 != null) {
                     this.l1.setRelease(var5, new RegionCache.Entry<>(var3, var9));
                  }

                  if (this.completed.size() > this.capacity) {
                     var it = this.completed.entrySet().iterator();
                     if (it.hasNext()) {
                        Map.Entry<Long, T> var11 = it.next();
                        it.remove();
                        long var12 = var11.getKey();
                        int var14 = this.slot(var12);
                        RegionCache.Entry<T> var15 = this.l1.getAcquire(var14);
                        if (var15 != null && var15.key == var12) {
                           this.l1.compareAndSet(var14, var15, null);
                        }
                     }
                  }
               }

               var30 = var9;
            } finally {
               synchronized (this) {
                  this.pending.remove(var3);
               }
            }

            return (T)var30;
         }
      }
   }

   private static <T> T await(FutureTask<T> var0) {
      boolean var1 = false;

      try {
         while (true) {
            try {
               return (T)var0.get();
            } catch (InterruptedException var12) {
               var1 = true;
            } catch (ExecutionException var13) {
               Throwable cause = Objects.requireNonNull(var13.getCause());
               if (cause instanceof RuntimeException runtime) {
                  throw runtime;
               } else if (cause instanceof Error err) {
                  throw err;
               } else {
                  throw new IllegalStateException(cause);
               }
            }
         }
      } finally {
         if (var1) {
            Thread.currentThread().interrupt();
         }
      }
   }

   @FunctionalInterface
   interface Builder<T> {
      T build(int var1, int var2);
   }

   private record Entry<T>(long key, T value) {
   }
}
