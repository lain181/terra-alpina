package dev.terraalpina.minecraft.tree;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SplittableRandom;

/**
 * Seeded, voxel-first woodland architecture. Logs form a rooted face-connected
 * graph; foliage grows on the outer parts of real boughs, never as a whole crown shell.
 * No biome reads, world writes, additional blocks, or per-world mutable state.
 */
final class WoodlandShape {
   private static final double TAU = Math.PI * 2.0;
   private static final double GOLDEN_ANGLE = 2.399963229728653;
   private static final int MAX_LOG_REACH = 6;
   private static final int MAX_LEAF_DISTANCE = 6;
   private static final Point ROOT = new Point(0, 0, 0);

   enum Form { SPRUCE, TOWER, YOUNG, PINE, OPEN_PINE, BIRCH, WIND, LARCH, BROADLEAF }
   enum Axis { X, Y, Z }
   enum Kind { NEEDLE, PINE, BIRCH, BROADLEAF, TIP, NEEDLE_FAN, PINE_FAN, BIRCH_SPRAY, OAK_SPRAY }

   record Point(int x, int y, int z) {
      Point add(Point p) { return new Point(x + p.x, y + p.y, z + p.z); }
      Point offset(int dx, int dy, int dz) { return new Point(x + dx, y + dy, z + dz); }
      int distance() { return Math.abs(x) + Math.abs(y) + Math.abs(z); }
   }
   record Log(Point point, Point parent, Axis axis, boolean rootedFlare) {}
   record Anchor(Point point, Kind kind, int size, int heading) {
      int token() { return kind.ordinal() * 64 + size * 16 + heading; }
   }
   record Plan(List<Log> logs, List<Anchor> anchors) {}
   record BotanicPlan(Plan shape, Set<Point> twigs) {}
   static final List<Point> DIRECTIONS = List.of(
      new Point(1, 0, 0), new Point(-1, 0, 0), new Point(0, 1, 0),
      new Point(0, -1, 0), new Point(0, 0, 1), new Point(0, 0, -1)
   );
   private static final List<Point> LEAF_CANDIDATES = leafCandidates();
   private static final List<Kind> KINDS = List.of(Kind.values());

   private WoodlandShape() {}

   static Plan plan(Form form, int height, long seed, double wind) {
      int h = Math.clamp(height, 3, 48);
      return new Builder(form, h, seed, wind, false).grow();
   }

   /** Generation 22 uses the same deterministic graph format but a new growth profile. */
   static BotanicPlan botanicPlan(Form form, int height, long seed, double wind) {
      Builder builder = new Builder(form, Math.clamp(height, 3, 48), seed, wind, true);
      Plan shape = builder.grow();
      // Large lower stem, forks and terminal foliage anchors remain solid wood.
      // Slender distal branches become narrow real fence posts/rails. Never
      // put a fence at an anchor: vanilla leaf distances must start at logs.
      Set<Point> protectedWood = new HashSet<>(builder.stemPoints);
      Set<Point> anchors = new HashSet<>();
      Map<Point, Integer> children = new HashMap<>();
      for (Anchor a : shape.anchors) anchors.add(a.point);
      for (Log log : shape.logs) if (log.parent != null) children.merge(log.parent, 1, Integer::sum);
      Set<Point> twigs = new HashSet<>();
      for (Log log : shape.logs) {
         Point p = log.point;
         if (p.y < 3 || log.rootedFlare || protectedWood.contains(p) || anchors.contains(p)
            || children.getOrDefault(p, 0) > 1) continue;
         Point leader = builder.leader[Math.min(p.y, builder.h - 1)];
         int radial = Math.abs(p.x - leader.x) + Math.abs(p.z - leader.z);
         boolean slender = radial >= (form == Form.BROADLEAF ? 3 : 2);
         if (slender && unit(mix(seed ^ voxelHash(p) ^ 0x5C71A8L)) < (form == Form.BIRCH ? .89 : .73)) {
            twigs.add(p);
         }
      }
      return new BotanicPlan(shape, Set.copyOf(twigs));
   }

   /**
    * The result is parent-first with a face-connected path to the wood anchor.
    * Each leaf is within six steps even after a crown's outer holes are removed.
    */
   static List<Point> tuft(int token, long seed) {
      int kindIndex = token / 64;
      if (token < 0 || kindIndex >= KINDS.size()) {
         return List.of();
      }
      Kind kind = KINDS.get(kindIndex);
      int size = (token & 63) / 16;
      int heading = token & 15;
      double angle = heading * TAU / 16.0;
      double ca = Math.cos(angle), sa = Math.sin(angle);
      double[] dims = switch (kind) {
         // elongation along the bough, cross-section, upper/lower height, outward shift
         case NEEDLE -> new double[]{1.65 + 0.44 * size, 1.18 + 0.25 * size, 1.08 + 0.32 * size, 0.98 + 0.25 * size, 0.47};
         case PINE -> new double[]{1.78 + 0.48 * size, 1.35 + 0.34 * size, 1.53 + 0.31 * size, 1.0 + 0.13 * size, 0.52};
         case BIRCH -> new double[]{1.53 + 0.37 * size, 1.29 + 0.28 * size, 1.13 + 0.20 * size, 1.55 + 0.47 * size, 0.38};
         case BROADLEAF -> new double[]{1.83 + 0.49 * size, 1.55 + 0.37 * size, 1.55 + 0.38 * size, 1.17 + 0.20 * size, 0.37};
         case TIP -> new double[]{1.15 + 0.14 * size, 1.15 + 0.14 * size, 2.10 + 0.18 * size, 0.85, 0.0};
         case NEEDLE_FAN -> new double[]{1.85 + .49*size, 1.35 + .35*size, .95 + .27*size, .94 + .24*size, .56};
         case PINE_FAN -> new double[]{1.88 + .53*size, 1.65 + .44*size, 1.20 + .29*size, .88 + .18*size, .47};
         case BIRCH_SPRAY -> new double[]{1.36 + .42*size, 1.20 + .31*size, .95 + .19*size, 1.67 + .43*size, .38};
         case OAK_SPRAY -> new double[]{1.84 + .49*size, 1.70 + .43*size, 1.42 + .37*size, 1.26 + .24*size, .38};
      };
      double side = (unit(mix(seed ^ 0x5282L)) - 0.5) * 0.48;
      double variation = (unit(mix(seed ^ 0x3977L)) - 0.5) * 0.22;
      Set<Point> wanted = new HashSet<>();
      wanted.add(ROOT);
      for (Point p : LEAF_CANDIDATES) {
         double along = p.x * ca + p.z * sa;
         double across = -p.x * sa + p.z * ca;
         double length = (along - dims[4]) / dims[0];
         double spread = (across - side) / dims[1];
         double y = kind == Kind.TIP ? p.y - 0.40 : p.y;
         double vertical = y / (y >= 0.0 ? dims[2] : dims[3]);
         double sideRough = unit(mix(seed ^ voxelHash(p)));
         double distance = length * length + spread * spread + vertical * vertical;
         boolean spray = kind.ordinal() >= Kind.NEEDLE_FAN.ordinal();
         boolean rim = sideRough > (spray ? 0.32 : 0.25) || distance < (spray ? 0.49 : 0.60);
         if (rim && distance < 0.93 + variation + 0.26 * (sideRough - 0.5)) {
            wanted.add(p);
         }
      }
      // BFS through the intended material, not proximity alone: diagonal contacts
      // do not carry vanilla leaf distance, nor do floating islands.
      List<Point> ordered = new ArrayList<>(wanted.size());
      Map<Point, Integer> reached = new HashMap<>(wanted.size());
      ordered.add(ROOT);
      reached.put(ROOT, 0);
      for (int i = 0; i < ordered.size(); i++) {
         Point from = ordered.get(i);
         int distance = reached.get(from) + 1;
         if (distance > MAX_LEAF_DISTANCE) {
            continue;
         }
         for (Point delta : DIRECTIONS) {
            Point next = from.add(delta);
            if (wanted.contains(next) && reached.putIfAbsent(next, distance) == null) {
               ordered.add(next);
            }
         }
      }
      return ordered.subList(1, ordered.size());
   }

   private static List<Point> leafCandidates() {
      List<Point> points = new ArrayList<>();
      for (int y = -3; y <= 3; y++) {
         for (int z = -4; z <= 4; z++) {
            for (int x = -4; x <= 4; x++) {
               Point p = new Point(x, y, z);
               if (p.distance() != 0 && p.distance() <= MAX_LEAF_DISTANCE) {
                  points.add(p);
               }
            }
         }
      }
      points.sort(Comparator.comparingInt(Point::distance));
      return List.copyOf(points);
   }

   private static long voxelHash(Point p) {
      return (long)p.x * 0x632BE59BD9B4E019L ^ (long)p.y * 0x9E3779B97F4A7C15L ^ (long)p.z * 0xD6E8FEB86659FD93L;
   }
   private static long mix(long v) {
      v = (v ^ (v >>> 30)) * 0xBF58476D1CE4E5B9L;
      v = (v ^ (v >>> 27)) * 0x94D049BB133111EBL;
      return v ^ (v >>> 31);
   }
   private static double unit(long bits) { return (bits >>> 11) * 0x1.0p-53; }
   private static int heading(double angle) { return Math.floorMod((int)Math.round(angle * 16.0 / TAU), 16); }
   private static int clampReach(int c) { return Math.clamp(c, -MAX_LOG_REACH, MAX_LOG_REACH); }

   private static final class Builder {
      private final Form form;
      private final int h;
      private final SplittableRandom r;
      private final double phase;
      private final double sway;
      private final double wind;
      private final LinkedHashMap<Point, Log> logs = new LinkedHashMap<>();
      private final LinkedHashMap<Point, Anchor> anchors = new LinkedHashMap<>();
      private final Point[] leader;
      private final boolean botanic;
      private final Set<Point> stemPoints = new HashSet<>();

      Builder(Form form, int h, long seed, double wind, boolean botanic) {
         this.form = form;
         this.h = h;
         this.botanic = botanic;
         this.r = new SplittableRandom(seed);
         this.phase = r.nextDouble(TAU);
         this.wind = wind;
         this.sway = form == Form.WIND ? wind : phase + r.nextDouble(-0.65, 0.65);
         this.leader = new Point[h];
      }

      Plan grow() {
         logs.put(ROOT, new Log(ROOT, null, Axis.Y, false));
         leader[0] = ROOT;
         stem();
         if (botanic) stemPoints.addAll(logs.keySet());
         if (h < 5) {
            anchor(leader[h - 1], Kind.TIP, 0, phase);
            return new Plan(List.copyOf(logs.values()), List.copyOf(anchors.values()));
         }
         if (botanic) growButtress(); else roots();
         switch (form) {
            case SPRUCE, TOWER, YOUNG, WIND, LARCH -> conifer();
            case PINE, OPEN_PINE -> pine();
            case BIRCH, BROADLEAF -> broadleaf();
         }
         return new Plan(List.copyOf(logs.values()), List.copyOf(anchors.values()));
      }

      private void stem() {
         double lean = switch (form) {
            case WIND -> 2.1 + r.nextDouble(1.0);
            case BIRCH, OPEN_PINE, BROADLEAF -> (h >= 12 ? 0.9 : 0.35) + r.nextDouble(1.7);
            case PINE -> 0.55 + r.nextDouble(1.2);
            default -> r.nextDouble(1.3);
         };
         for (int y = 1; y < h; y++) {
            double f = y / (h - 1.0);
            double off = lean * Math.pow(f, form == Form.WIND ? 1.18 : 1.72);
            double wiggle = (form == Form.BIRCH || form == Form.OPEN_PINE) ? 0.42 * Math.sin(f * 3.8) : 0.0;
            int x = (int)Math.round(off * Math.cos(sway) - wiggle * Math.sin(sway));
            int z = (int)Math.round(off * Math.sin(sway) + wiggle * Math.cos(sway));
            leader[y] = connect(leader[y - 1], new Point(x, y, z), false, true);
         }
      }

      /** Stepped stem cross sections, oriented by stem growth. No square 3x3 pillar. */
      private void growButtress() {
         if (h < 12 || form == Form.WIND || form == Form.YOUNG) return;
         int axis = Math.floorMod((int)Math.round(phase * 2.0 / Math.PI), 4);
         // The cardinal side of the nearest angular quadrant.
         Point[] around = {new Point(1,0,0), new Point(0,0,1), new Point(-1,0,0), new Point(0,0,-1)};
         Point a = around[axis]; Point b = around[(axis+1)&3];
         boolean big = h >= 27 && (form == Form.SPRUCE || form == Form.TOWER || form == Form.PINE || form == Form.OPEN_PINE)
            || h >= 17 && form == Form.BROADLEAF;
         int first = Math.max(2, (int)Math.round(h * (form == Form.BROADLEAF ? .27 : big ? .14 : .075)));
         int second = big ? Math.max(1, first / 2) : 1;
         // Root at surface only. Every extension has a rooted parent, including
         // later taper ribs; on a rocky ledge the unsupported side disappears.
         Point fa = connect(ROOT, ROOT.add(a), true, false), fb = connect(ROOT, ROOT.add(b), true, false);
         Point d = null;
         if (big) d = connect(fa, fa.add(b), true, false);
         for (int y = 1; y <= first; y++) {
            Point target = leader[y].add(a);
            fa = connect(fa, target, false, true);
         }
         for (int y = 1; y <= second; y++) fb = connect(fb, leader[y].add(b), false, true);
         if (d != null) for (int y = 1; y <= Math.max(1, second-1); y++) d = connect(d, leader[y].add(a).add(b), false, true);
         if (big || r.nextDouble() < .45) connect(ROOT.add(a), ROOT.add(a).add(a), true, false);
         if (big && r.nextDouble() < .62) connect(ROOT, ROOT.add(around[(axis+2)&3]), true, false);
         stemPoints.addAll(logs.keySet());
      }

      private void roots() {
         if (h < 13) {
            return;
         }
         boolean elderSpruce = h >= 22 && (form == Form.TOWER || form == Form.SPRUCE);
         int n = h >= 22 ? 2 + r.nextInt(2) : (r.nextDouble() < 0.65 ? 1 : 0);
         int start = r.nextInt(4);
         int[] dx = {1, 0, -1, 0};
         int[] dz = {0, 1, 0, -1};
         for (int i = 0; i < n; i++) {
            int k = (start + i + (i == 1 && n == 2 ? 1 : 0)) & 3;
            Point foot = ROOT.offset(dx[k], 0, dz[k]);
            connect(ROOT, foot, true, false);
            // Prominent roots are rare and staggered: never a square 3x3 stump.
            if (i == 0 && ((h >= 24 && r.nextDouble() < 0.53) || elderSpruce)) {
               connect(foot, foot.offset(dx[k], 0, dz[k]), true, false);
            }
            if (i == 0 && ((h >= 19 && r.nextDouble() < 0.66) || elderSpruce)) {
               connect(foot, foot.offset(0, elderSpruce && h >= 28 ? 2 : 1, 0), false, true);
            }
         }
      }

      private void conifer() {
         boolean windTree = form == Form.WIND;
         boolean young = form == Form.YOUNG;
         boolean tower = form == Form.TOWER;
         boolean larch = form == Form.LARCH;
         boolean upright = !young && !windTree && !larch;
         int start = Math.max(2, (int)Math.round(h * (
            windTree ? 0.30 + r.nextDouble(0.10)
               : upright ? (botanic ? 0.17 + r.nextDouble(0.10) : 0.13 + r.nextDouble(0.085))
               : young ? 0.16 + r.nextDouble(0.11) : 0.23 + r.nextDouble(0.16)
         )));
         int tier = 0;
         double width = botanic && !windTree ? (tower ? Math.clamp(h*.14, 4.0, 6.0)
               : young ? Math.clamp(h*.18, 2.2, 3.4) : larch ? Math.clamp(h*.17, 3.0, 5.2)
               : Math.clamp(h*.16, 3.4, 5.5)) * r.nextDouble(.86,1.14)
            : (tower ? 4.85 : young ? 2.95 : larch ? 3.70 : 4.28) * r.nextDouble(0.87, 1.13);
         int lastTier = -10;
         int stride = upright ? Math.max(2, (int)Math.round((h - start - 1) / 8.0)) : 2;
         for (int y = start; y < h - 1; y += stride + (r.nextDouble() < (larch ? 0.58 : 0.40) ? 1 : 0)) {
            double f = (y - start) / Math.max(1.0, h - start - 1.0);
            double taper = Math.pow(1.03 - 0.97 * f, botanic && upright ? .96 : .87);
            int arms = upright
               ? (f < 0.37 ? 4 : f < 0.75 ? 3 : 2)
               : young || windTree ? (f > 0.60 ? 1 : 2) : (f < 0.60 && r.nextDouble() < 0.37 ? 3 : 2);
            double whorl = phase + tier * GOLDEN_ANGLE + r.nextDouble(-0.24, 0.24);
            for (int arm = 0; arm < arms; arm++) {
               double angle = whorl + arm * TAU / arms + r.nextDouble(-0.45, 0.45);
               if (windTree) {
                  if (arm == 1 && r.nextDouble() < 0.44) {
                     continue;
                  }
                  angle = wind + (arm == 0 ? 1.0 : -1.0) * r.nextDouble(0.12, 0.92);
               }
               int yy = Math.clamp(y + (arm == 1 && r.nextBoolean() ? 1 : 0), start, h - 2);
               double length = (0.65 + width * taper) * r.nextDouble(upright ? 0.79 : 0.76, 1.17);
               if (windTree) {
                  length *= arm == 0 ? 1.13 : 0.76;
               }
               int size = upright ? (f > 0.77 ? 1 : f > 0.44 ? 2 : 3) : (f > 0.68 || young ? 1 : 2);
               limb(leader[yy], angle, length, f > 0.55 ? 0.70 : botanic ? .30 : 0.05, f < 0.52 ? (botanic ? 1.25 : .92) : 0.22,
                  botanic ? Kind.NEEDLE_FAN : Kind.NEEDLE, size, tower && f < 0.70 || (!young && r.nextDouble() < 0.64));
            }
            if (upright && f > 0.53) {
               // Keep the tightening upper whorls attached to a proper spire.
               // The lower stubs remain visible from beneath.
               anchor(leader[y], Kind.NEEDLE, f < 0.75 ? 2 : 1, whorl + 1.7);
            }
            lastTier = y;
            tier++;
         }
         if (h >= 15 && r.nextDouble() < (windTree ? 0.70 : 0.47)) {
            int y = Math.max(2, start - 2 - r.nextInt(2));
            deadStub(leader[y], windTree ? wind + Math.PI : phase + 1.7);
         }
         if (h - lastTier > 3 && h > 5) {
            limb(leader[h - 3], phase + tier * GOLDEN_ANGLE, 1.5, 0.55, 0.05, Kind.NEEDLE, 0, false);
         }
         if (upright) {
            anchor(leader[h - 3], Kind.NEEDLE, 1, phase + tier * GOLDEN_ANGLE);
         }
         anchor(leader[h - 1], Kind.TIP, upright ? 1 : 0, phase);
      }

      private void pine() {
         boolean wide = form == Form.OPEN_PINE;
         int start = Math.max(2, (int)(h * (botanic ? (wide ? r.nextDouble(.48,.63) : r.nextDouble(.52,.67))
             : wide ? r.nextDouble(0.49, 0.60) : r.nextDouble(0.43, 0.55))));
         int tiers = h >= 22 ? (botanic ? 6 : 5) : 4;
         int oldY = 0;
         double maxLength = (botanic ? Math.clamp(h*(wide ? .22 : .18),3.6,7.0) : wide ? 5.4 : 4.6) * r.nextDouble(0.78, 1.12);
         for (int t = 0; t < tiers; t++) {
            double f = t / (double)(tiers - 1);
            int candidate = (int)Math.round(start + f * (h - 4.0 - start) + r.nextDouble(-0.4, 0.7));
            int y = Math.max(oldY + 1, Math.clamp(candidate, start, h - 2));
            if (y >= h - 1) {
               break;
            }
            oldY = y;
            double length = maxLength * (0.77 + 0.32 * Math.sin(f * 2.58)) * (1.0 - 0.42 * f);
            int arms = t >= 3 || r.nextDouble() < 0.42 ? 1 : 2;
            for (int arm = 0; arm < arms; arm++) {
               double angle = phase + t * GOLDEN_ANGLE + arm * (2.47 + r.nextDouble(0.64)) + r.nextDouble(-0.40, 0.40);
               limb(leader[y], angle, length * r.nextDouble(0.81, 1.22), 0.9 + r.nextDouble(1.35),
                  t == 0 ? 0.28 : 0.02, botanic ? Kind.PINE_FAN : Kind.PINE, t < 3 && wide ? 3 : 2, t < 3 || botanic);
            }
         }
         if (start > 4 && r.nextDouble() < 0.65) {
            deadStub(leader[start - 2 - r.nextInt(2)], phase - 0.62);
         }
         anchor(leader[h - 1], botanic ? Kind.PINE_FAN : Kind.PINE, wide ? 2 : 1, phase + 0.48);
      }

      private void broadleaf() {
         boolean birch = form == Form.BIRCH;
         int start = Math.clamp((int)(h * (birch ? r.nextDouble(0.38, 0.52) : r.nextDouble(0.30, 0.42))), 2, h - 2);
         int tier = 0;
         Kind leaves = botanic ? (birch ? Kind.BIRCH_SPRAY : Kind.OAK_SPRAY) : birch ? Kind.BIRCH : Kind.BROADLEAF;
         for (int y = start; y < h - 1; y += 2 + r.nextInt(2)) {
            double f = (y - start) / (double)Math.max(1, h - start - 1);
            double width = (botanic ? Math.clamp(h*(birch ? .19 : .37), birch ? 2.5 : 4.5, birch ? 4.6 : 7.5) : birch ? 3.45 : 4.75) * Math.sin((0.20 + 0.68 * f) * Math.PI);
            int arms = y <= start + 5 && (!birch || r.nextDouble() < 0.67) ? 2 : 1;
            for (int arm = 0; arm < arms; arm++) {
               double angle = phase + tier * GOLDEN_ANGLE + arm * r.nextDouble(2.42, 3.61) + r.nextDouble(-0.31, 0.31);
               double rise = 0.72 + (birch ? 2.35 : 1.62) * r.nextDouble(0.45, 1.0);
               limb(leader[y], angle, (0.77 + width) * r.nextDouble(0.74, 1.20), rise, 0.0,
                  leaves, botanic && birch && tier % 3 != 0 ? 2 : 3, tier < 2 || r.nextDouble() < (birch ? 0.45 : 0.77));
            }
            tier++;
         }
         // Some birches fork into a slimmer rising leader, rather than a duplicated stem.
         if (birch && h >= 15 && r.nextDouble() < 0.40) {
            int y = Math.max(3, start - 2);
            limb(leader[y], phase - 1.07, r.nextDouble(2.15, 3.2), h * 0.35, 0.0, leaves, 1, true);
         }
         anchor(leader[h - 1], leaves, 1, phase + 1.24);
      }

      private void deadStub(Point origin, double angle) {
         Point goal = origin.offset((int)Math.round(Math.cos(angle)), 0, (int)Math.round(Math.sin(angle)));
         connect(origin, goal, false, false);
      }

      private void limb(Point origin, double angle, double length, double rise, double droop, Kind kind, int size, boolean fork) {
         Point tip = origin;
         Point elbow = origin;
         int steps = Math.max(2, (int)Math.ceil(Math.max(length, rise) * 1.45));
         double skew = r.nextDouble(-0.50, 0.50);
         for (int i = 1; i <= steps; i++) {
            double f = i / (double)steps;
            double arc = angle + skew * f * f;
            int x = reach(origin.x + (int)Math.round(Math.cos(arc) * length * f));
            int z = reach(origin.z + (int)Math.round(Math.sin(arc) * length * f));
            int y = Math.clamp(origin.y + (int)Math.round(rise * f * f - droop * Math.sin(Math.PI * f)), 1, h - 1);
            tip = connect(tip, new Point(x, y, z), false, false);
            if (f <= (botanic ? .62 : .67)) {
               elbow = tip;
            }
         }
         if (tip.equals(origin)) {
            return;
         }
         anchor(tip, kind, size, angle + skew);
         if (botanic && length >= 4.4 && !elbow.equals(origin) && !elbow.equals(tip)) {
            // Secondary small foliage sprays and bends give a visible branching
            // skeleton beneath the canopy instead of a single blocky cloud.
            double sideAngle=angle + .96*(r.nextBoolean()?1:-1);
            Point sidePoint=elbow.offset((int)Math.round(Math.cos(sideAngle)*1.8), kind==Kind.BIRCH_SPRAY ? -1 : 0,
               (int)Math.round(Math.sin(sideAngle)*1.8));
            Point twig=connect(elbow, new Point(reach(sidePoint.x), Math.max(1,sidePoint.y),reach(sidePoint.z)), false, false);
            if(!twig.equals(elbow)) anchor(twig,kind,Math.max(0,size-1),sideAngle);
         }
         if (length >= 3.4 && !elbow.equals(origin) && !elbow.equals(tip)) {
            double shoot = angle + (r.nextBoolean() ? 1.0 : -1.0) * r.nextDouble(0.56, 1.01);
            if (fork) {
               double spread = Math.max(1.45, length * r.nextDouble(0.40, 0.60));
               int x = reach(elbow.x + (int)Math.round(Math.cos(shoot) * spread));
               int z = reach(elbow.z + (int)Math.round(Math.sin(shoot) * spread));
               int y = Math.clamp(elbow.y + (kind == Kind.BIRCH || kind == Kind.BROADLEAF || kind == Kind.BIRCH_SPRAY || kind == Kind.OAK_SPRAY ? 1 : r.nextInt(-1, 1)), 1, h - 1);
               Point forkTip = connect(elbow, new Point(x, y, z), false, false);
               if (!forkTip.equals(elbow)) {
                  anchor(forkTip, kind, Math.max(0, size - 1), shoot);
               }
            } else if (r.nextDouble() < 0.54) {
               anchor(elbow, kind, Math.max(0, size - 1), shoot);
            }
         }
      }

      private int reach(int c) { return botanic ? Math.clamp(c, -8, 8) : clampReach(c); }

      private Point connect(Point from, Point to, boolean soil, boolean verticalFirst) {
         Point p = from;
         while (!p.equals(to)) {
            int dx = to.x - p.x, dy = to.y - p.y, dz = to.z - p.z;
            Axis axis = dy != 0 && (verticalFirst || Math.abs(dy) > Math.max(Math.abs(dx), Math.abs(dz)))
               ? Axis.Y : dx != 0 && Math.abs(dx) >= Math.abs(dz) ? Axis.X : dz != 0 ? Axis.Z : Axis.Y;
            Point q = switch (axis) {
               case X -> p.offset(Integer.signum(dx), 0, 0);
               case Y -> p.offset(0, Integer.signum(dy), 0);
               case Z -> p.offset(0, 0, Integer.signum(dz));
            };
            logs.putIfAbsent(q, new Log(q, p, axis, soil));
            p = q;
         }
         return p;
      }

      private void anchor(Point pos, Kind kind, int size, double angle) {
         Anchor a = new Anchor(pos, kind, size, heading(angle));
         anchors.merge(pos, a, (old, next) -> old.size >= next.size ? old : next);
      }
   }
}
