package dev.terraalpina.minecraft.tree;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class ShapeAudit {
   private static final WoodlandShape.Point ROOT = new WoodlandShape.Point(0, 0, 0);

   public static void main(String[] args) {
      int total = 0;
      int logsTotal = 0, leafTotal = 0, widest = 0, leafDistance = 0;
      for (WoodlandShape.Form form : WoodlandShape.Form.values()) {
         Set<Integer> shapes = new HashSet<>();
         int least = Integer.MAX_VALUE, most = 0, maxRadius = 0, minWood = 100000, maxWood = 0;
         for (int i = 0; i < 160; i++) {
            int height = switch (form) {
               case TOWER -> 24 + i % 19;
               case YOUNG, WIND -> 11 + i % 10;
               case BROADLEAF -> 12 + i % 10;
               case OPEN_PINE -> 20 + i % 15;
               default -> 15 + i % 13;
            };
            long seed = 267838030863L * i - 2194021359483L;
            WoodlandShape.Plan plan = WoodlandShape.plan(form, height, seed, -0.75);
            ensure(i != 0 || plan.equals(WoodlandShape.plan(form, height, seed, -0.75)), "nondeterministic plan");
            Set<WoodlandShape.Point> wood = new LinkedHashSet<>();
            for (WoodlandShape.Log log : plan.logs()) {
               ensure(wood.add(log.point()), "duplicated log");
               if (log.parent() == null) {
                  ensure(log.point().equals(ROOT), "log without parent");
               } else {
                  WoodlandShape.Point a=log.point(), b=log.parent();
                  ensure(wood.contains(b) && a.offset(-b.x(), -b.y(), -b.z()).distance() == 1, "disconnected log");
               }
               ensure(log.point().y() >= 0 && log.point().y() < height, "log exceeds height");
               ensure(!log.rootedFlare() || log.point().y() == 0, "root needs ground but not at ground");
            }
            Set<WoodlandShape.Point> leaves = new HashSet<>();
            for (WoodlandShape.Anchor a : plan.anchors()) {
               ensure(wood.contains(a.point()), "floating attachment");
               for (WoodlandShape.Point p : WoodlandShape.tuft(a.token(), seed + a.token() * 381821L + a.point().hashCode())) {
                  WoodlandShape.Point q = a.point().add(p);
                  if (!wood.contains(q)) {
                     leaves.add(q);
                  }
               }
            }
            ensure(!leaves.isEmpty(), "bare tree");
            if (form == WoodlandShape.Form.TOWER || form == WoodlandShape.Form.SPRUCE) {
               ensure(leafRadius(leaves, height / 5, height / 2) > leafRadius(leaves, height - 4, height + 3),
                  "upright spruce lost its tapered silhouette");
               ensure(leafRadius(leaves, height - 2, height + 3) > 0, "bare spruce apex");
               if (height >= 22) {
                  ensure(plan.logs().stream().filter(WoodlandShape.Log::rootedFlare).count() >= 2,
                     "mature spruce has no visible root flare candidate");
               }
            }
            Map<WoodlandShape.Point, Integer> dist = leafDistances(wood, leaves);
            ensure(dist.size() == wood.size() + leaves.size(), "unsupported foliage island");
            for (WoodlandShape.Point p : leaves) {
               ensure(dist.get(p) <= 6, "foliage farther than vanilla support range");
               leafDistance = Math.max(leafDistance, dist.get(p));
               ensure(p.y() <= height + 3 && p.y() >= 0, "leaf vertical bounds");
               int radius = Math.max(Math.abs(p.x()), Math.abs(p.z()));
               ensure(radius <= 10, "crown outside intended footprint");
               maxRadius = Math.max(maxRadius, radius);
            }
            shapes.add(plan.hashCode());
            least = Math.min(least, leaves.size());
            most = Math.max(most, leaves.size());
            minWood = Math.min(minWood, wood.size());
            maxWood = Math.max(maxWood, wood.size());
            total++;
            logsTotal += wood.size();
            leafTotal += leaves.size();
         }
         ensure(shapes.size() == 160, "repeated architecture");
         widest = Math.max(widest, maxRadius);
         System.out.printf("%-10s 160 distinct trees  wood %3d–%3d  leaves %3d–%4d  crown max axis reach %d%n",
            form, minWood, maxWood, least, most, maxRadius);
      }
      System.out.printf("PASS: %d trees, %d face-connected logs, %d supported leaves, widest axis reach %d, largest leaf distance %d%n",
         total, logsTotal, leafTotal, widest, leafDistance);
   }

   private static int leafRadius(Set<WoodlandShape.Point> leaves, int minY, int maxY) {
      return leaves.stream().filter(p -> p.y() >= minY && p.y() <= maxY)
         .mapToInt(p -> Math.max(Math.abs(p.x()), Math.abs(p.z())))
         .max().orElse(0);
   }

   private static Map<WoodlandShape.Point, Integer> leafDistances(
      Set<WoodlandShape.Point> wood, Set<WoodlandShape.Point> leaves
   ) {
      Map<WoodlandShape.Point, Integer> dist = new HashMap<>(wood.size() + leaves.size());
      ArrayDeque<WoodlandShape.Point> q = new ArrayDeque<>();
      for (WoodlandShape.Point p : wood) {
         q.add(p);
         dist.put(p, 0);
      }
      while (!q.isEmpty()) {
         WoodlandShape.Point p = q.removeFirst();
         int d = dist.get(p) + 1;
         for (WoodlandShape.Point next : WoodlandShape.DIRECTIONS) {
            WoodlandShape.Point offset = p.add(next);
            if (leaves.contains(offset) && dist.putIfAbsent(offset, d) == null) {
               q.addLast(offset);
            }
         }
      }
      return dist;
   }

   private static void ensure(boolean p, String message) {
      if (!p) throw new AssertionError(message);
   }
}
