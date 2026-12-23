package dev.terraalpina.terrain;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;

/**
 * Builds a continuous cave field in world coordinates. Each cell contains a walkable network,
 * with a large chamber, three branches and a surveyed route to the surface where possible.
 */
public final class KarstCaves {
    public static final byte LIMESTONE = 1;
    public static final byte LUSH = 2;
    public static final byte CRYSTAL = 3;
    public static final byte WATER = 4;
    public static final byte BASIN = 5;
    public static final byte LAKE_ROCK = 6;
    public static final byte LAKE_SILT = 7;
    public static final byte LAKE_GRAVEL = 8;
    public static final byte BASALT_SHORE = 18;
    public static final byte TRAVERTINE = 19;
    public static final byte LAVA = 20;
    public static final byte MAGMA_CRUST = 21;

    private static final int LEGACY_CELL = 384;
    private static final int LEGACY_JITTER = 44;
    private static final int COLOSSAL_CELL = 1008;
    private static final int LINKED_CELL = 752;
    private static final int COLOSSAL_JITTER = 96;
    private static final int HALL_SURVEY_RADIUS = 128;
    private static final int LOWEST = -52;
    private static final long SALT = 0x39bfed118c627054L;
    private final long seed;
    private final TerrainGenerator terrain;
    private final boolean colossal;
    private final boolean linked;
    private final boolean vast;
    private final boolean varied;
    private final boolean formations;
    private final int cell;
    private final int searchRadius;
    private final RegionCache<System> cache;
    private final RegionCache<HallSite> hallCache;

    public KarstCaves(long seed, TerrainGenerator terrain, int cacheRegions) {
        this(seed, terrain, cacheRegions, false);
    }

    public KarstCaves(long seed, TerrainGenerator terrain, int cacheRegions, boolean colossal) {
        this(seed, terrain, cacheRegions, colossal, false);
    }

    public KarstCaves(long seed, TerrainGenerator terrain, int cacheRegions, boolean colossal, boolean linked) {
        this(seed, terrain, cacheRegions, colossal, linked, false);
    }

    public KarstCaves(long seed, TerrainGenerator terrain, int cacheRegions, boolean colossal, boolean linked, boolean vast) {
        this(seed, terrain, cacheRegions, colossal, linked, vast, false);
    }

    public KarstCaves(long seed, TerrainGenerator terrain, int cacheRegions, boolean colossal, boolean linked, boolean vast,
            boolean varied) {
        this(seed, terrain, cacheRegions, colossal, linked, vast, varied, false);
    }

    public KarstCaves(long seed, TerrainGenerator terrain, int cacheRegions, boolean colossal, boolean linked, boolean vast,
            boolean varied, boolean formations) {
        this.seed = seed;
        this.terrain = terrain;
        this.colossal = colossal;
        this.linked = linked;
        this.vast = vast;
        this.varied = varied;
        this.formations = formations;
        this.cell = linked ? LINKED_CELL : colossal ? COLOSSAL_CELL : LEGACY_CELL;
        this.searchRadius = (linked ? cell + COLOSSAL_JITTER + HALL_SURVEY_RADIUS + (varied ? 214 : 142)
                : colossal ? 550 + COLOSSAL_JITTER + HALL_SURVEY_RADIUS : 205 + LEGACY_JITTER) + (formations ? 64 : 0);
        this.hallCache = linked ? new RegionCache<>(cacheRegions, this::buildHallSite) : null;
        this.cache = new RegionCache<>(cacheRegions, colossal ? this::buildColossalSystem : this::buildSystem);
    }

    public boolean allowsSmallCarvers(int sourceX, int sourceZ) {
        return !linked || (TerrainNoise.hash(seed ^ 0x71cedcb31fb6f137L, sourceX, sourceZ) & 7) < 2;
    }

    public void edgeColumn(Plan plan, int x, int z, int bottom, int top, byte[] output) {
        var region = terrain.regionAt(x, z);
        int surface = (int) Math.floor(region.heightAt(x, z));
        int water = region.waterAt(x, z);
        int ceiling = surface - (water > 0 && water >= surface - 3 ? 28 : 15);
        plan.column(x, z, ceiling, ceiling, bottom, top, output);
    }

    public Plan plan(int x, int z) {
        int maxX = x + 15;
        int maxZ = z + 15;
        var shapes = new ArrayList<Shape>();
        var pillars = new ArrayList<Pillar>();
        var pools = new ArrayList<Pool>();
        for (int rz = Math.floorDiv(z - cell / 2 - searchRadius, cell); rz <= Math.floorDiv(maxZ - cell / 2 + searchRadius, cell); rz++) {
            for (int rx = Math.floorDiv(x - cell / 2 - searchRadius, cell); rx <= Math.floorDiv(maxX - cell / 2 + searchRadius, cell); rx++) {
                System system = cache.get(rx, rz);
                for (Shape shape : system.candidates(x, z)) {
                    if (shape.intersects(x, z, maxX, maxZ)) {
                        shapes.add(shape);
                    }
                }
                system.pillars.stream().filter(pillar -> nearby(pillar.x, pillar.z, pillar.core + pillar.flare + 4.0, x, z))
                        .forEach(pillars::add);
                for (Pool pool : system.pools) {
                    if (nearby(pool.x, pool.z, pool.reach(), x, z)) {
                        pools.add(pool);
                    }
                }
            }
        }
        shapes.sort((left, right) -> Boolean.compare(left.chamber, right.chamber));
        return new Plan(seed, shapes, pillars, pools, colossal, vast, varied, formations);
    }

    private static boolean nearby(double centerX, double centerZ, double radius, int x, int z) {
        return centerX + radius >= x && centerX - radius <= x + 15
                && centerZ + radius >= z && centerZ - radius <= z + 15;
    }

    private System buildSystem(int rx, int rz) {
        var random = new SplittableRandom(TerrainNoise.hash(seed ^ SALT, rx, rz));
        int x = rx * cell + cell / 2 + random.nextInt(-LEGACY_JITTER, LEGACY_JITTER + 1);
        int z = rz * cell + cell / 2 + random.nextInt(-LEGACY_JITTER, LEGACY_JITTER + 1);
        double angle = random.nextDouble(2 * Math.PI);
        double y = MathCompat.clamp(ground(x, z) - random.nextInt(98, 131), -8, 214);
        y = Math.min(y, localRoof(x, z, 31) - 35);
        y = Math.max(y, -12);
        byte style = (byte) random.nextInt(LIMESTONE, CRYSTAL + 1);
        Shape hall = new Shape(x, y, z, random.nextDouble(66, 83), random.nextDouble(31, 43),
                random.nextDouble(44, 60), angle, style, true, false);

        var rooms = new ArrayList<Shape>();
        var shapes = new ArrayList<Shape>();
        var pillars = new ArrayList<Pillar>();
        rooms.add(hall);
        for (int i = 0; i < 3; i++) {
            double branchAngle = angle + i * (2 * Math.PI / 3) + random.nextDouble(-0.25, 0.25);
            double distance = random.nextDouble(99, 131);
            int bx = x + (int) Math.round(distance * Math.cos(branchAngle));
            int bz = z + (int) Math.round(distance * Math.sin(branchAngle));
            double by = Math.max(-25, Math.min(y + random.nextDouble(-38, 44), localRoof(bx, bz, 16) - 24));
            byte branchStyle = (byte) (1 + (style + i) % 3);
            Shape branch = new Shape(bx, by, bz, random.nextDouble(26, 43), random.nextDouble(15, 25),
                    random.nextDouble(17, 27), branchAngle + random.nextDouble(-0.7, 0.7), branchStyle, true, false);
            rooms.add(branch);
            connect(shapes, hall.walkway(), branch.walkway(), branchStyle, false, random);
        }

        Shape first = rooms.get(1);
        Shape second = rooms.get(2);
        connect(shapes, first.walkway().lower(4), second.walkway(), second.style, false, random);
        addEntrance(shapes, rooms, x, z, angle, random);
        shapes.addAll(rooms);

        // The narrow waists leave sightlines through the room and the flared ends join the rock.
        for (int i = 0; i < 5; i++) {
            double pillarAngle = angle + (i + 0.5) * (2 * Math.PI / 5) + random.nextDouble(-0.2, 0.2);
            double distance = random.nextDouble(23, 36);
            pillars.add(new Pillar(x + Math.cos(pillarAngle) * distance, y, z + Math.sin(pillarAngle) * distance,
                    hall.ry * 1.45, random.nextDouble(2.0, 4.3), random.nextDouble(3.2, 5.5)));
        }

        Shape basin = rooms.stream().filter(room -> room.style == LUSH).findFirst().orElseThrow();
        int px = (int) Math.round(basin.x + Math.cos(basin.angle + Math.PI / 2) * basin.rz * 0.25);
        int pz = (int) Math.round(basin.z + Math.sin(basin.angle + Math.PI / 2) * basin.rz * 0.25);
        int waterY = Math.max(LOWEST + 12, (int) (basin.y - basin.ry * 0.69));
        double poolWidth = basin == hall ? random.nextDouble(21, 28) : random.nextDouble(14, 18);
        Pool pool = localRoof(px, pz, (int) poolWidth + 6) >= waterY + 43
                ? new Pool(px, pz, waterY, poolWidth, poolWidth * 0.66, basin.angle, 9)
                : null;
        return new System(List.copyOf(shapes), List.copyOf(pillars), pool == null ? List.of() : List.of(pool), Map.of());
    }

    private HallSite createHall(int rx, int rz, SplittableRandom random) {
        int targetX = rx * cell + cell / 2 + random.nextInt(-COLOSSAL_JITTER, COLOSSAL_JITTER + 1);
        int targetZ = rz * cell + cell / 2 + random.nextInt(-COLOSSAL_JITTER, COLOSSAL_JITTER + 1);
        Point site = surveyHall(targetX, targetZ);
        double angle = random.nextDouble(2 * Math.PI);
        byte style = (byte) random.nextInt(LIMESTONE, CRYSTAL + 1);
        double hallHeight = vast ? random.nextDouble(126, 153) : random.nextDouble(80, 101);
        double y = MathCompat.clamp(site.y - hallHeight - 59, 10, vast ? 295 : 256);
        double length = vast ? random.nextDouble(332, 394) : random.nextDouble(220, 260);
        double width = vast ? random.nextDouble(222, 281) : random.nextDouble(152, 190);
        byte theme = formations ? CaveEnvironment.macroTheme(seed, (int) Math.round(site.x), (int) Math.round(site.z)) : style;
        Shape hall = new Shape(site.x, y, site.z, length, hallHeight, width, angle, theme, true, false);
        return new HallSite(site, hall);
    }

    private HallSite buildHallSite(int rx, int rz) {
        return createHall(rx, rz, new SplittableRandom(TerrainNoise.hash(seed ^ SALT, rx, rz)));
    }

    private System buildColossalSystem(int rx, int rz) {
        var random = new SplittableRandom(TerrainNoise.hash(seed ^ SALT, rx, rz));
        HallSite layout = linked ? hallCache.get(rx, rz) : createHall(rx, rz, random);
        Point site = layout.site;
        Shape hall = layout.hall;
        double angle = hall.angle;
        byte style = hall.theme;
        double y = hall.y;
        var rooms = new ArrayList<Shape>();
        var shapes = new ArrayList<Shape>();
        var pillars = new ArrayList<Pillar>();
        rooms.add(hall);
        for (int i = 0; i < 4; i++) {
            double bearing = angle + i * Math.PI / 2 + random.nextDouble(-0.19, 0.19);
            double distance = vast ? random.nextDouble(342, 420) : random.nextDouble(292, 373);
            int bx = (int) Math.round(site.x + distance * Math.cos(bearing));
            int bz = (int) Math.round(site.z + distance * Math.sin(bearing));
            double height = vast ? random.nextDouble(57, 86) : random.nextDouble(39, 63);
            double roof = localRoof(bx, bz, 31);
            double by = MathCompat.clamp(Math.min(y + random.nextDouble(-62, 81), roof - height - 19), -14, 265);
            byte branchStyle = formations ? CaveEnvironment.macroTheme(seed, bx, bz) : (byte) (1 + (style + i) % 3);
            double length = vast ? random.nextDouble(111, 153) : random.nextDouble(75, 119);
            double width = vast ? random.nextDouble(77, 108) : random.nextDouble(50, 82);
            var room = new Shape(bx, by, bz, length, height,
                    width, bearing + random.nextDouble(-0.6, 0.6), branchStyle, true, false);
            rooms.add(room);
            connectColossal(shapes, hall.walkway(), room.walkway(), branchStyle, false, random);
        }
        connectColossal(shapes, rooms.get(1).walkway(), rooms.get(2).walkway(), rooms.get(2).theme, false, random);
        connectColossal(shapes, rooms.get(3).walkway(), rooms.get(4).walkway(), rooms.get(4).theme, false, random);
        addColossalEntrances(shapes, rooms, site, angle, random);
        if (linked) {
            // Each edge has one owner. Both endpoints use the same cached chamber geometry.
            connectColossal(shapes, hall.walkway(), hallCache.get(rx + 1, rz).hall.walkway(), style, false, random, true);
            connectColossal(shapes, hall.walkway(), hallCache.get(rx, rz + 1).hall.walkway(), style, false, random, true);
        }
        shapes.addAll(rooms);
        if (vast) {
            addAlcoves(shapes, hall, random);
        } else {
            for (int i = 0; i < 10; i++) {
                double bearing = (i + 0.5) * Math.PI / 5 + random.nextDouble(-0.14, 0.14);
                double distance = random.nextDouble(65, 138);
                double along = Math.cos(bearing) * distance;
                double across = Math.sin(bearing) * distance;
                across = Math.copySign(Math.max(39, Math.abs(across)), across);
                pillars.add(new Pillar(site.x + along * hall.cos - across * hall.sin, y,
                        site.z + along * hall.sin + across * hall.cos,
                        hall.ry * 1.44, random.nextDouble(5.0, 11.5), random.nextDouble(5.5, 12.0)));
            }
        }
        if (formations) {
            List<Pool> pools = surveyLakes(rooms, rx, rz);
            if (vast) {
                addHallPillars(pillars, hall, pools, random.split());
            }
            return new System(List.copyOf(shapes), List.copyOf(pillars), pools, index(shapes));
        }
        Pool pool = null;
        for (Shape room : rooms) {
            if (linked ? room != hall : room.style != LUSH) {
                continue;
            }
            int px = (int) Math.round(room.x + Math.cos(room.angle + Math.PI / 2) * room.rz * 0.26);
            int pz = (int) Math.round(room.z + Math.sin(room.angle + Math.PI / 2) * room.rz * 0.26);
            int waterY = Math.max(LOWEST + (linked ? 18 : 17), (int) (room.y - room.ry * (linked ? 0.83 : 0.63)));
            double width = room == hall ? random.nextDouble(52, 67) : random.nextDouble(36, 48);
            if (localRoof(px, pz, (int) (width * (linked ? 1.55 : 1.3))) >= waterY + 48) {
                pool = new Pool(px, pz, waterY, width, width * 0.66, room.angle, 14, linked, false);
                break;
            }
        }
        return new System(List.copyOf(shapes), List.copyOf(pillars), pool == null ? List.of() : List.of(pool),
                linked ? index(shapes) : Map.of());
    }

    private List<Pool> surveyLakes(List<Shape> rooms, int rx, int rz) {
        Pool primary = surveyLake(rooms, rx, rz);
        var lakes = new ArrayList<Pool>(2);
        if (primary != null) {
            lakes.add(primary);
        }
        var random = new SplittableRandom(TerrainNoise.hash(seed ^ 0x31819b26a1e362ddL, rx, rz));
        if (primary == null || random.nextDouble() < 0.65) {
            int side = random.nextInt(rooms.size() - 1);
            for (int attempt = 0; attempt < rooms.size() - 1; attempt++) {
                Shape room = rooms.get(1 + (side + attempt) % (rooms.size() - 1));
                double radius = Math.min(room.rz * 0.68, random.nextDouble(46, 76));
                int y = Math.max(LOWEST + 19, (int) (room.y - room.ry * random.nextDouble(0.70, 0.82)));
                double shift = room.rz * random.nextDouble(-0.10, 0.10);
                int x = (int) Math.round(room.x - room.sin * shift);
                int z = (int) Math.round(room.z + room.cos * shift);
                if (radius < 42.0 || localRoof(x, z, (int) (radius * 1.24)) < y + 47) {
                    continue;
                }
                int depth = Math.min(random.nextInt(8, 20), y - LOWEST - 3);
                boolean lava = room.theme == CaveEnvironment.MAGMA;
                var basin = new Pool(x, z, y, radius, radius * random.nextDouble(0.62, 0.82),
                        room.angle, depth, true, lava);
                double clearance = primary == null ? 0 : (primary.lava != lava
                        ? primary.rx * 1.35 + radius * 1.35 + 28
                        : primary.rx + radius + 37);
                if (primary == null || Math.hypot(primary.x - x, primary.z - z) > clearance) {
                    lakes.add(basin);
                    break;
                }
            }
        }
        for (Shape room : rooms) {
            if (lakes.size() >= 4) {
                break;
            }
            if (room.theme != CaveEnvironment.MAGMA) {
                continue;
            }
            double baseRadius = Math.min(room.rz * 0.72, random.nextDouble(34, 82));
            int y = Math.max(LOWEST + 18, (int) (room.y - room.ry * random.nextDouble(0.70, 0.80)));
            int x = (int) Math.round(room.x);
            int z = (int) Math.round(room.z);
            int depth = Math.min(random.nextInt(8, 18), y - LOWEST - 4);
            if (depth < 4) {
                continue;
            }
            for (double scale : new double[]{1.0, 0.72}) {
                double radius = baseRadius * scale;
                if (radius < 18.0 || localRoof(x, z, (int) (radius * 1.15)) < y + 36) {
                    continue;
                }
                boolean overlaps = false;
                for (Pool existing : lakes) {
                    double minDist = existing.lava ? existing.rx + radius + 32 : existing.rx * 1.25 + radius * 1.25 + 24;
                    if (Math.hypot(existing.x - x, existing.z - z) <= minDist) {
                        overlaps = true;
                        break;
                    }
                }
                if (!overlaps) {
                    lakes.add(new Pool(x, z, y, radius, radius * random.nextDouble(0.62, 0.82),
                            room.angle, depth, true, true));
                    break;
                }
            }
        }
        return List.copyOf(lakes);
    }

    private Pool surveyLake(List<Shape> rooms, int rx, int rz) {
        var random = new SplittableRandom(TerrainNoise.hash(seed ^ 0xc6e981df099ef03dL, rx, rz));
        double choice = random.nextDouble();
        if (choice < 0.23) {
            return null;
        }
        int size = choice < 0.51 ? 0 : choice < 0.73 ? 1 : choice < 0.91 ? 2 : 3;
        Shape room = rooms.get(size == 0 ? random.nextInt(1, rooms.size()) : 0);
        double width = switch (size) {
            case 0 -> random.nextDouble(52, 74);
            case 1 -> random.nextDouble(72, 114);
            case 2 -> random.nextDouble(118, 168);
            default -> random.nextDouble(174, 235);
        };
        int depth = switch (size) {
            case 0 -> random.nextInt(10, 16);
            case 1 -> random.nextInt(14, 24);
            case 2 -> random.nextInt(24, 41);
            default -> random.nextInt(42, 59);
        };
        boolean lava = room.theme == CaveEnvironment.MAGMA;
        double across = size < 2 ? room.rz * random.nextDouble(-0.18, 0.18) : 0;
        int x = (int) Math.round(room.x - room.sin * across);
        int z = (int) Math.round(room.z + room.cos * across);
        double waterline = size >= 2 ? 0.64 : size == 1 ? 0.74 : 0.83;
        int y = Math.max(LOWEST + 23, (int) (room.y - room.ry * waterline));
        int maxDepth = Math.min(depth, y - LOWEST - 4);
        double aspect = random.nextDouble(0.57, 0.78);
        for (double scale : new double[]{1.0, 0.82}) {
            double radius = width * scale;
            if (localRoof(x, z, (int) (radius * 1.25)) >= y + 49
                    && localRoof(x, z, (int) (radius * 0.66)) >= y + 50) {
                return new Pool(x, z, y, radius, radius * aspect, room.angle, maxDepth, true, lava);
            }
        }
        return null;
    }

    private static void addHallPillars(List<Pillar> pillars, Shape hall, List<Pool> pools, SplittableRandom random) {
        int count = random.nextInt(2, 4);
        double phase = random.nextDouble(MathCompat.TAU);
        for (int i = 0; i < count; i++) {
            double bearing = phase + i * (MathCompat.TAU / count) + random.nextDouble(-0.22, 0.22);
            double radial = random.nextDouble(0.32, 0.58);
            double along = Math.cos(bearing) * hall.rx * radial;
            double across = Math.sin(bearing) * hall.rz * radial;
            if (Math.abs(across) < 28.0) {
                across = Math.copySign(28.0, across == 0 ? (i % 2 == 0 ? 1 : -1) : across);
            }
            double px = hall.x + along * hall.cos - across * hall.sin;
            double pz = hall.z + along * hall.sin + across * hall.cos;
            double core = random.nextDouble(6.5, 11.5);
            double flare = random.nextDouble(8.0, 14.0);
            int ix = (int) Math.round(px);
            int iz = (int) Math.round(pz);
            boolean clearsPools = true;
            for (Pool pool : pools) {
                double margin = 1.0 + (core + flare + 6.0) / Math.max(12.0, Math.min(pool.rx, pool.rz));
                if (Math.hypot(pool.along(ix, iz), pool.across(ix, iz)) < margin) {
                    clearsPools = false;
                    break;
                }
            }
            if (clearsPools) {
                pillars.add(new Pillar(px, hall.y, pz, hall.ry * 1.48, core, flare));
            }
        }
    }

    private void addAlcoves(List<Shape> shapes, Shape hall, SplittableRandom random) {
        int count = formations ? 4 : 7;
        for (int i = 0; i < count; i++) {
            double bearing = (i + 0.5) * MathCompat.TAU / count + random.nextDouble(-0.16, 0.16);
            double along = Math.cos(bearing) * hall.rx * random.nextDouble(0.78, 0.91);
            double across = Math.sin(bearing) * hall.rz * random.nextDouble(0.78, 0.91);
            int x = (int) Math.round(hall.x + along * hall.cos - across * hall.sin);
            int z = (int) Math.round(hall.z + along * hall.sin + across * hall.cos);
            double height = random.nextDouble(39, 66);
            double y = Math.max(LOWEST + 22, Math.min(hall.y + random.nextDouble(-35, 26), localRoof(x, z, 25) - height - 17));
            byte alcoveTheme = formations ? CaveEnvironment.macroTheme(seed, x, z) : hall.theme;
            shapes.add(new Shape(x, y, z, random.nextDouble(50, 75), height, random.nextDouble(32, 55),
                    hall.angle + bearing + random.nextDouble(-0.56, 0.56), alcoveTheme, true, false));
        }
    }

    private static Map<Long, List<Shape>> index(List<Shape> shapes) {
        Map<Long, List<Shape>> tiles = new HashMap<>();
        for (Shape shape : shapes) {
            int fromX = (int) Math.floor((shape.x - shape.spanX) / 64);
            int fromZ = (int) Math.floor((shape.z - shape.spanZ) / 64);
            int toX = (int) Math.floor((shape.x + shape.spanX) / 64);
            int toZ = (int) Math.floor((shape.z + shape.spanZ) / 64);
            for (int z = fromZ; z <= toZ; z++) {
                for (int x = fromX; x <= toX; x++) {
                    tiles.computeIfAbsent(tileKey(x, z), ignored -> new ArrayList<>()).add(shape);
                }
            }
        }
        return tiles;
    }

    private static long tileKey(int x, int z) {
        return ((long) x << 32) | (z & 0xffffffffL);
    }

    private Point surveyHall(int targetX, int targetZ) {
        Point site = null;
        double best = Double.NEGATIVE_INFINITY;
        for (int dz = -HALL_SURVEY_RADIUS; dz <= HALL_SURVEY_RADIUS; dz += 64) {
            for (int dx = -HALL_SURVEY_RADIUS; dx <= HALL_SURVEY_RADIUS; dx += 64) {
                int x = targetX + dx;
                int z = targetZ + dz;
                double center = ground(x, z);
                double skirt = (ground(x - 72, z) + ground(x + 72, z) + ground(x, z - 72) + ground(x, z + 72)) * 0.25;
                double roof = center * 0.40 + skirt * 0.60;
                double score = roof - 0.17 * Math.hypot(dx, dz);
                if (score > best) {
                    site = new Point(x, roof, z);
                    best = score;
                }
            }
        }
        return site;
    }

    private void addColossalEntrances(List<Shape> shapes, List<Shape> rooms, Point site, double angle, SplittableRandom random) {
        for (int side = 0; side < 2; side++) {
            Point mouth = null;
            Shape entranceRoom = null;
            double best = Double.NEGATIVE_INFINITY;
            for (int i = 0; i < 16; i++) {
                double heading = angle + (side * 16 + i) * Math.PI / 16;
                double dx = Math.cos(heading);
                double dz = Math.sin(heading);
                for (int radius = 330; radius <= 474; radius += 48) {
                    int ex = (int) Math.round(site.x + radius * dx);
                    int ez = (int) Math.round(site.z + radius * dz);
                    if ((long) ex * ex + (long) ez * ez < 150L * 150L || !dryMouth(ex, ez)) {
                        continue;
                    }
                    double elevation = ground(ex, ez);
                    double inside = ground(ex - (int) Math.round(18 * dx), ez - (int) Math.round(18 * dz));
                    double outside = ground(ex + (int) Math.round(14 * dx), ez + (int) Math.round(14 * dz));
                    for (Shape room : rooms.subList(1, rooms.size())) {
                        Point start = room.walkway();
                        double run = Math.hypot(ex - start.x, ez - start.z);
                        double rise = elevation - start.y;
                        if (run < 63 || run > 266 || rise > run * 0.72 || rise < -25) {
                            continue;
                        }
                        double score = MathCompat.clamp(inside - outside, -17, 28) - 0.09 * run - 0.22 * Math.abs(rise);
                        if (score > best) {
                            best = score;
                            entranceRoom = room;
                            mouth = new Point(ex, elevation + 1, ez);
                        }
                    }
                }
            }
            if (mouth != null) {
                connectColossal(shapes, entranceRoom.walkway(), mouth, entranceRoom.theme, true, random);
            }
        }
    }

    private void connectColossal(List<Shape> shapes, Point from, Point to, byte style, boolean entrance, SplittableRandom random) {
        connectColossal(shapes, from, to, style, entrance, random, false);
    }

    private void connectColossal(List<Shape> shapes, Point from, Point to, byte style, boolean entrance,
            SplittableRandom random, boolean link) {
        double dx = to.x - from.x;
        double dz = to.z - from.z;
        double heading = Math.atan2(dz, dx);
        double distance = Math.hypot(dx, dz);
        int steps = (int) Math.ceil(distance / (varied && !entrance ? 6.0 : 8.0));
        double bend = random.nextDouble(21, 37) * (random.nextBoolean() ? 1 : -1);
        if (varied && !entrance) {
            bend = Math.copySign(Math.min(distance * 0.29, random.nextDouble(66, 119)), bend);
        }
        double width = entrance ? random.nextDouble(9, 14)
                : link ? random.nextDouble(vast ? 29 : 23, vast ? 39 : 32)
                : random.nextDouble(vast ? 21 : 16, vast ? 31 : 25);
        double phase = random.nextDouble(2 * Math.PI);
        double secondary = varied && !entrance ? random.nextDouble(-0.65, 0.65) : 0.38;
        double winding = varied && !entrance ? random.nextDouble(-0.25, 0.25) : 0;
        double rise = varied && !entrance ? random.nextDouble(-23, 27) : 0;
        double[] xs = new double[steps + 1];
        double[] ys = new double[steps + 1];
        double[] zs = new double[steps + 1];
        for (int i = 0; i <= steps; i++) {
            double t = (double) i / steps;
            double curve = varied && !entrance
                    ? bend * (Math.sin(t * Math.PI) + secondary * Math.sin(t * 2 * Math.PI) + winding * Math.sin(t * 3 * Math.PI))
                    : bend * Math.sin(t * Math.PI) + 0.38 * bend * Math.sin(t * 2 * Math.PI);
            if (entrance) {
                curve *= 1 - t;
            }
            xs[i] = TerrainNoise.lerp(from.x, to.x, t) - Math.sin(heading) * curve;
            zs[i] = TerrainNoise.lerp(from.z, to.z, t) + Math.cos(heading) * curve;
            int x = (int) Math.round(xs[i]);
            int z = (int) Math.round(zs[i]);
            RegionMap region = terrain.regionAt(x, z);
            int roof = region.waterAt(x, z) > region.heightAt(x, z) - 3 ? 41 : 25;
            double cover = entrance ? roof * (1 - TerrainNoise.smooth(0.62, 1, t)) - 1 : roof;
            double grade = TerrainNoise.lerp(from.y, to.y, t) + rise * Math.sin(2 * Math.PI * t);
            ys[i] = Math.max(LOWEST + 13, Math.min(grade,
                    region.heightAt(x, z) - cover));
        }
        for (int i = 1; i <= steps; i++) {
            ys[i] = Math.min(ys[i], ys[i - 1] + 6.5);
        }
        for (int i = steps - 1; i >= 0; i--) {
            ys[i] = Math.min(ys[i], ys[i + 1] + 6.5);
        }
        for (int i = 0; i <= steps; i++) {
            double t = (double) i / steps;
            double swell = 1 + 0.24 * Math.sin(13 * t + phase);
            double direction = heading;
            double passageHeight = width * 0.77 + 3;
            if (varied && !entrance) {
                int prev = Math.max(0, i - 1);
                int next = Math.min(steps, i + 1);
                direction = Math.atan2(zs[next] - zs[prev], xs[next] - xs[prev]);
                swell += 0.12 * Math.sin(27 * t - phase);
                passageHeight *= 0.98 + 0.17 * Math.cos(12 * t + 2 * phase);
            }
            byte stepTheme = formations ? CaveEnvironment.macroTheme(seed, (int) Math.round(xs[i]), (int) Math.round(zs[i])) : style;
            shapes.add(new Shape(xs[i], ys[i], zs[i], width * (swell + 0.40),
                    passageHeight * swell, width * swell, direction, stepTheme, false, entrance && t > 0.68));
            if (link && (i == steps / 3 || i == 2 * steps / 3)) {
                byte transitStyle = formations ? stepTheme : (byte) (1 + (style + i) % 3);
                shapes.add(new Shape(xs[i], ys[i] + 16, zs[i], vast ? 98 : 67, vast ? 62 : 42, vast ? 67 : 48,
                        direction, transitStyle, true, false));
            }
        }
        if (link) {
            joinLink(shapes, from, ys[0], heading, style);
            joinLink(shapes, to, ys[steps], heading, style);
            if (varied && distance > 620) {
                int start = steps / 4;
                int end = 3 * steps / 4;
                byte linkTheme = formations
                        ? CaveEnvironment.macroTheme(seed, (int) Math.round(xs[steps / 2]), (int) Math.round(zs[steps / 2]))
                        : (byte) (1 + style % 3);
                connectColossal(shapes, new Point(xs[start], ys[start], zs[start]), new Point(xs[end], ys[end], zs[end]),
                        linkTheme, false, random.split());
            }
        }
    }

    private static void joinLink(List<Shape> shapes, Point endpoint, double y, double heading, byte style) {
        double rise = Math.abs(endpoint.y - y);
        if (rise > 12) {
            shapes.add(new Shape(endpoint.x, (y + endpoint.y) * 0.5, endpoint.z,
                    25, rise * 0.5 + 12, 22, heading, style, false, false));
        }
    }

    private void addEntrance(List<Shape> shapes, List<Shape> rooms, int x, int z, double angle, SplittableRandom random) {
        Point mouth = null;
        Shape entranceRoom = null;
        double best = Double.NEGATIVE_INFINITY;
        for (int i = 0; i < 16; i++) {
            double heading = angle + i * Math.PI / 8;
            double dx = Math.cos(heading);
            double dz = Math.sin(heading);
            int ex = x + (int) Math.round(153 * dx);
            int ez = z + (int) Math.round(153 * dz);
            if ((long) ex * ex + (long) ez * ez < 108L * 108L || !dryMouth(ex, ez)) {
                continue;
            }
            double elevation = ground(ex, ez);
            double inside = ground(ex - (int) Math.round(14 * dx), ez - (int) Math.round(14 * dz));
            double outside = ground(ex + (int) Math.round(9 * dx), ez + (int) Math.round(9 * dz));
            for (Shape room : rooms.subList(1, rooms.size())) {
                Point start = room.walkway();
                double run = Math.hypot(ex - start.x, ez - start.z);
                double rise = elevation - start.y;
                if (run > 133 || rise > run * 1.05 || rise < -18) {
                    continue;
                }
                double score = MathCompat.clamp(inside - outside, -15, 25) - 0.21 * run - 0.35 * Math.abs(rise);
                if (score > best) {
                    best = score;
                    entranceRoom = room;
                    mouth = new Point(ex, elevation + 1, ez);
                }
            }
        }
        if (mouth != null) {
            connect(shapes, entranceRoom.walkway(), mouth, entranceRoom.style, true, random);
        }
    }

    private boolean dryMouth(int x, int z) {
        for (int dz = -10; dz <= 10; dz += 5) {
            for (int dx = -10; dx <= 10; dx += 5) {
                if (terrain.regionAt(x + dx, z + dz).waterAt(x + dx, z + dz) > 0) {
                    return false;
                }
            }
        }
        return true;
    }

    private double ground(int x, int z) {
        return terrain.regionAt(x, z).heightAt(x, z);
    }

    private double localRoof(int x, int z, int radius) {
        double lowest = Double.POSITIVE_INFINITY;
        for (int dz = -1; dz <= 1; dz++) {
            for (int dx = -1; dx <= 1; dx++) {
                lowest = Math.min(lowest, ground(x + dx * radius, z + dz * radius));
            }
        }
        return lowest;
    }

    private static void connect(List<Shape> shapes, Point from, Point to, byte style, boolean entrance, SplittableRandom random) {
        double dx = to.x - from.x;
        double dz = to.z - from.z;
        double distance = Math.hypot(dx, dz);
        double heading = Math.atan2(dz, dx);
        int steps = Math.max(1, (int) Math.ceil(distance / 5.0));
        double bend = random.nextDouble(9, 19) * (random.nextBoolean() ? 1 : -1);
        double rise = entrance ? 0 : random.nextDouble(3, 9);
        double width = entrance ? random.nextDouble(5.5, 7.8) : random.nextDouble(6.0, 10.5);
        double phase = random.nextDouble(2 * Math.PI);
        for (int i = 0; i <= steps; i++) {
            double t = (double) i / steps;
            double curve = bend * Math.sin(t * Math.PI) + 0.45 * bend * Math.sin(t * 2 * Math.PI);
            if (entrance) {
                curve *= 1 - t;
            }
            double px = TerrainNoise.lerp(from.x, to.x, t) - Math.sin(heading) * curve;
            double pz = TerrainNoise.lerp(from.z, to.z, t) + Math.cos(heading) * curve;
            double py = TerrainNoise.lerp(from.y, to.y, t) + rise * Math.sin(t * 2 * Math.PI);
            double swell = 1 + 0.20 * Math.sin(9 * t + phase);
            shapes.add(new Shape(px, py, pz, width * (swell + 0.35),
                    (width * 0.74 + 1.5) * swell, width * swell, heading, style, false, entrance && t > 0.30));
        }
    }

    private record HallSite(Point site, Shape hall) { }
    public static long hexAxial(int x, int z, double size) {
        double qf = (Math.sqrt(3.0) / 3.0 * x - z / 3.0) / size;
        double rf = (2.0 / 3.0 * z) / size;
        double sf = -qf - rf;
        int q = (int) Math.round(qf);
        int r = (int) Math.round(rf);
        int s = (int) Math.round(sf);
        double dq = Math.abs(q - qf);
        double dr = Math.abs(r - rf);
        double ds = Math.abs(s - sf);
        if (dq > dr && dq > ds) {
            q = -r - s;
        } else if (dr > ds) {
            r = -q - s;
        }
        return ((long) q << 32) | (r & 0xffffffffL);
    }

    public static long hexCenter(int x, int z, double size) {
        long axial = hexAxial(x, z, size);
        int q = (int) (axial >> 32);
        int r = (int) axial;
        int hx = (int) Math.round(size * Math.sqrt(3.0) * (q + r * 0.5));
        int hz = (int) Math.round(size * 1.5 * r);
        return ((long) hx << 32) | (hz & 0xffffffffL);
    }

    private record System(List<Shape> shapes, List<Pillar> pillars, List<Pool> pools, Map<Long, List<Shape>> tiles) {
        List<Shape> candidates(int x, int z) {
            int tx = Math.floorDiv(x, 64);
            int tz = Math.floorDiv(z, 64);
            if (tiles.isEmpty() || tx != Math.floorDiv(x + 15, 64) || tz != Math.floorDiv(z + 15, 64)) {
                return shapes;
            }
            return tiles.getOrDefault(tileKey(tx, tz), List.of());
        }
    }
    private record Point(double x, double y, double z) {
        Point lower(int blocks) {
            return new Point(x, y - blocks, z);
        }
    }

    private static final class Shape {
        private final double x, y, z, rx, ry, rz, angle, cos, sin, spanX, spanZ;
        private final byte style, theme;
        private final boolean chamber, entrance;

        Shape(double x, double y, double z, double rx, double ry, double rz, double angle,
                byte theme, boolean chamber, boolean entrance) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.rx = rx;
            this.ry = ry;
            this.rz = rz;
            this.angle = angle;
            this.cos = Math.cos(angle);
            this.sin = Math.sin(angle);
            this.spanX = Math.hypot(rx * cos, rz * sin) * 1.18;
            this.spanZ = Math.hypot(rx * sin, rz * cos) * 1.18;
            this.theme = theme;
            this.style = CaveEnvironment.baseMaterial(theme);
            this.chamber = chamber;
            this.entrance = entrance;
        }

        Point walkway() {
            return new Point(x, Math.max(LOWEST + 8, y - ry * 0.64), z);
        }

        boolean intersects(int x0, int z0, int x1, int z1) {
            return x + spanX >= x0 && x - spanX <= x1 && z + spanZ >= z0 && z - spanZ <= z1;
        }

        double themeDistance(int x, int y, int z) {
            double dx = x - this.x;
            double dz = z - this.z;
            double along = (dx * cos + dz * sin) / rx;
            double across = (dz * cos - dx * sin) / rz;
            double height = Math.abs(y - this.y) / ry;
            if (chamber && height > 1.28) {
                return Double.POSITIVE_INFINITY;
            }
            double vertical = chamber ? Math.max(0, height - 0.80) : height;
            return along * along + across * across + vertical * vertical;
        }

        void carve(long seed, int x, int z, double rough, double detail, int normalCeiling, int entranceCeiling, int bottom,
                int rockFloor, boolean vast, boolean scenic, byte[] voxels) {
            double dx = x - this.x;
            double dz = z - this.z;
            if (Math.abs(dx) > spanX || Math.abs(dz) > spanZ) {
                return;
            }
            CaveEnvironment.MacroBiome mb = vast && chamber && scenic ? CaveEnvironment.macroBiome(seed, x, z) : null;
            double biomeWeight = mb == null ? 0.0 : TerrainNoise.smooth(0.0, 56.0, mb.margin());
            byte activeTheme = mb != null ? mb.primary() : theme;
            int ceilLimit = entrance ? entranceCeiling : normalCeiling;

            if (mb != null && activeTheme == CaveEnvironment.BASALT && biomeWeight >= 0.999) {
                long hex = hexCenter(x, z, 2.85);
                int hx = (int) (hex >> 32);
                int hz = (int) hex;
                double hdx = hx - this.x;
                double hdz = hz - this.z;
                double hAlong = (hdx * cos + hdz * sin) / rx;
                double hAcross = (hdz * cos - hdx * sin) / rz;
                double hRadial = hAlong * hAlong + hAcross * hAcross;
                double hRough = TerrainNoise.sample(Double.doubleToLongBits(this.x) ^ 0x1a2b3c4d5e6fL, hx, hz, 32);
                double hInterior = (1.0 + hRough * 0.20) - hRadial;
                if (hInterior <= 0) {
                    return;
                }
                double hVertical = Math.sqrt(hInterior) * ry;
                double hShelf = Math.max(0, 0.72 * Math.abs(hAcross) + hRough * 0.16 - 0.34) * ry * 0.38;
                long colHash = TerrainNoise.hash(Double.doubleToLongBits(this.x) ^ 0x4b7d2e91a3c5L, hx, hz);
                double wallBias = 0.55 + 0.65 * TerrainNoise.smooth(0.15, 0.90, hRadial);
                int floorStep = (int) Math.round((TerrainNoise.unit(colHash) - 0.45) * 9.0 * wallBias);
                int ceilStep = (int) Math.round((TerrainNoise.unit(colHash ^ 0x9e3779b97f4a7c15L) - 0.50) * 11.0 * wallBias);
                int low = Math.max(rockFloor, (int) Math.ceil(y - hVertical + hShelf + floorStep));
                int high = Math.min(ceilLimit, (int) Math.floor(y + hVertical + ceilStep));
                if (low <= high - 3) {
                    Arrays.fill(voxels, low - bottom, high - bottom + 1, style);
                }
                return;
            }
            double along = (dx * cos + dz * sin) / rx;
            double across = (dz * cos - dx * sin) / rz;
            double boundary = 1.0 + rough * (chamber ? 0.24 : 0.09) + detail * 0.06;
            double radial = along * along + across * across;
            if (vast && chamber) {
                double ridges = 0.08 + 0.05 * Math.sin(12 * along + 5 * across)
                        + 0.04 * Math.cos(8 * across - 6 * along) - 0.04 * rough;
                boundary -= TerrainNoise.smooth(0.45, 1.06, radial) * Math.max(0, ridges);
            }
            double interior = boundary - along * along - across * across;
            if (interior <= 0) {
                return;
            }
            double vertical = Math.sqrt(interior) * ry;
            double shelf = chamber ? Math.max(0, 0.75 * Math.abs(across) + rough * 0.18 - 0.34) * ry * 0.42 : 0;
            double rockRibs = 0;
            double vaultRelief = 0;
            if (vast && chamber) {
                double edge = TerrainNoise.smooth(0.16, 1.0, radial);
                double ledge = Math.max(0, rough + 0.31 * Math.sin(dz * 0.106 - dx * 0.09) - 0.18);
                rockRibs = edge * Math.min(13.0, ry * 0.14) * ledge;
                if (scenic && activeTheme == LIMESTONE && biomeWeight > 0) {
                    double steppedRibs = Math.floor(rockRibs / 5.0) * 5.0 + 0.35 * (rockRibs % 5.0);
                    rockRibs = TerrainNoise.lerp(rockRibs, steppedRibs, biomeWeight);
                }
                vaultRelief = Math.min(12.0, ry * 0.12) * (0.65 * rough + 0.35 * detail)
                        * TerrainNoise.smooth(0.02, 0.36, interior);
                if (scenic && activeTheme == CaveEnvironment.MAGMA && biomeWeight > 0) {
                    shelf *= TerrainNoise.lerp(1.0, 0.72, biomeWeight);
                    vaultRelief *= TerrainNoise.lerp(1.0, 1.25, biomeWeight);
                }
                shelf += rockRibs;
                if (scenic) {
                    double genericDune = Math.sin(dx * 0.036 + dz * 0.024 + rough * 2.4);
                    double genericShelf = (2.0 + 2.0 * genericDune) * TerrainNoise.smooth(-0.28, 0.42, rough);
                    if (activeTheme == LIMESTONE && biomeWeight > 0) {
                        double desertDune = (4.2 * (0.5 + 0.5 * Math.sin(dx * 0.052 + dz * 0.034 + 1.9 * rough))
                                + 1.6 * Math.sin(dx * 0.13 - dz * 0.085)) * TerrainNoise.smooth(-0.35, 0.55, 1.0 - radial);
                        shelf += TerrainNoise.lerp(genericShelf, desertDune, biomeWeight);
                    } else if (activeTheme == CaveEnvironment.MAGMA && biomeWeight > 0) {
                        double ridge = 2.4 * Math.abs(Math.sin(dx * 0.07 - dz * 0.06 + rough * 2.0))
                                * TerrainNoise.smooth(-0.20, 0.60, radial);
                        shelf += TerrainNoise.lerp(genericShelf, ridge, biomeWeight);
                    } else {
                        shelf += genericShelf;
                    }
                }
            }
            double lowD = y - vertical + shelf + 2 * detail;
            double highD = y + vertical + (chamber ? 4 : 1) * rough + 2 * detail + vaultRelief - rockRibs;
            if (mb != null && activeTheme == CaveEnvironment.BASALT && biomeWeight > 0) {
                long hex = hexCenter(x, z, 2.85);
                int hx = (int) (hex >> 32);
                int hz = (int) hex;
                double hdx = hx - this.x;
                double hdz = hz - this.z;
                double hAlong = (hdx * cos + hdz * sin) / rx;
                double hAcross = (hdz * cos - hdx * sin) / rz;
                double hRadial = hAlong * hAlong + hAcross * hAcross;
                double hRough = TerrainNoise.sample(Double.doubleToLongBits(this.x) ^ 0x1a2b3c4d5e6fL, hx, hz, 32);
                double hInterior = (1.0 + hRough * 0.20) - hRadial;
                if (hInterior > 0) {
                    double hVertical = Math.sqrt(hInterior) * ry;
                    double hShelf = Math.max(0, 0.72 * Math.abs(hAcross) + hRough * 0.16 - 0.34) * ry * 0.38;
                    long colHash = TerrainNoise.hash(Double.doubleToLongBits(this.x) ^ 0x4b7d2e91a3c5L, hx, hz);
                    double wallBias = 0.55 + 0.65 * TerrainNoise.smooth(0.15, 0.90, hRadial);
                    int floorStep = (int) Math.round((TerrainNoise.unit(colHash) - 0.45) * 9.0 * wallBias);
                    int ceilStep = (int) Math.round((TerrainNoise.unit(colHash ^ 0x9e3779b97f4a7c15L) - 0.50) * 11.0 * wallBias);
                    lowD = TerrainNoise.lerp(lowD, y - hVertical + hShelf + floorStep, biomeWeight);
                    highD = TerrainNoise.lerp(highD, y + hVertical + ceilStep, biomeWeight);
                }
            }
            int low = Math.max(rockFloor, (int) Math.ceil(lowD));
            int high = Math.min(ceilLimit, (int) Math.floor(highD));
            if (low <= high) {
                Arrays.fill(voxels, low - bottom, high - bottom + 1, style);
            }
        }
    }

    private record Pillar(double x, double y, double z, double height, double core, double flare) {
        void apply(int x, int z, double roughness, int bottom, int top, byte[] voxels, boolean tapered) {
            double theta = Math.atan2(z - this.z, x - this.x);
            double flute = 1.15 * Math.cos(6.0 * theta + 0.04 * (x + z));
            double distance = Math.hypot(x - this.x, z - this.z) + roughness + flute;
            if (distance >= core + flare) {
                return;
            }
            double waist = height * Math.sqrt(Math.max(0, (distance - core) / flare)) * 0.5;
            double reach = reach(distance, tapered);
            int low = Math.max(bottom, (int) Math.floor(y - reach));
            int high = Math.min(top, (int) Math.ceil(y + reach));
            fill(voxels, bottom, low, Math.min(high, (int) Math.floor(y - waist)), (byte) 0);
            fill(voxels, bottom, Math.max(low, (int) Math.ceil(y + waist)), high, (byte) 0);
        }

        private double reach(double radius, boolean tapered) {
            if (!tapered) return height * 0.68;
            double t = MathCompat.clamp(radius / (core + flare), 0, 1);
            return height * (0.50 + 0.47 * (1 - t));
        }

        boolean solidAt(int x, int y, int z, boolean tapered) {
            double r = Math.hypot(x - this.x, z - this.z);
            if (r >= core + flare + 2.0) {
                return false;
            }
            double waist = height * Math.sqrt(Math.max(0, (r - core) / flare)) * 0.5;
            return Math.abs(y - this.y) >= waist && Math.abs(y - this.y) <= reach(r, tapered);
        }
    }

    private record Pool(double x, double z, int y, double rx, double rz, double angle, int maxDepth, boolean natural, boolean lava) {
        Pool(double x, double z, int y, double rx, double rz, double angle, int maxDepth) {
            this(x, z, y, rx, rz, angle, maxDepth, false, false);
        }

        double reach() {
            return rx * (natural ? 2.05 : 1.30);
        }

        double along(int x, int z) {
            return ((x - this.x) * Math.cos(angle) + (z - this.z) * Math.sin(angle)) / rx;
        }

        double across(int x, int z) {
            return ((z - this.z) * Math.cos(angle) - (x - this.x) * Math.sin(angle)) / rz;
        }

        private static double edge(double along, double across, double rough, double detail) {
            double inlet = 0.27 * Math.sin(5 * along + 2 * across) * across
                    - 0.17 * Math.cos(5 * across - along) * along;
            return along * along + across * across + inlet + rough * 0.30 + detail * 0.075;
        }

        double bankDistance(int x, int y, int z) {
            int height = y - this.y;
            double shoreHeight = MathCompat.clamp(0.20 * rz, 11.0, 24.0);
            if (height < -1 || height > shoreHeight) {
                return Double.POSITIVE_INFINITY;
            }
            double along = along(x, z);
            double across = across(x, z);
            double rise = height / shoreHeight;
            return along * along + across * across + 0.45 * rise * rise;
        }

        void apply(int x, int z, double rough, double detail, double rockRelief, boolean varied, int bottom, int top, byte[] voxels) {
            if (y + 6 > top || y - maxDepth - 1 < bottom) {
                return;
            }
            double along = along(x, z);
            double across = across(x, z);
            if (natural) {
                double edge = edge(along, across, rough, detail);
                shore(x, z, edge, along, across, rough, detail, rockRelief, bottom, top, voxels);
                return;
            }
            double edge = along * along + across * across + rough * 0.16;
            if (edge > 1.51) {
                return;
            }
            int depth = MathCompat.clamp((int) (maxDepth * (1 - edge)), 1, maxDepth);
            // A solid collar also seals connections to smaller vanilla caves.
            fill(voxels, bottom, y - maxDepth - 1, y, BASIN);
            if (edge <= 1) {
                fill(voxels, bottom, y - depth + 1, y, WATER);
            }
            fill(voxels, bottom, y + 1, y + 6, LUSH);
        }

        private void shore(int wx, int wz, double edge, double along, double across, double rough, double detail,
                double rockRelief, int bottom, int top, byte[] voxels) {
            if (edge > 3.75) {
                return;
            }
            boolean wet = edge < 1.0;
            double unitRadius = Math.hypot(along, across);
            double localRadius = unitRadius > 0.001 ? Math.hypot(rx * along, rz * across) / unitRadius : rz;
            double dryDistance = wet ? 0 : (Math.sqrt(edge) - 1) * localRadius;
            double baseBank = MathCompat.clamp(rz * 0.24, 14.0, 28.0);

            int upper = Math.min(top, y + 23);
            int firstAir = Math.max(bottom, y);
            while (firstAir <= upper && !airy(voxels[firstAir - bottom])) {
                firstAir++;
            }
            boolean hasAir = firstAir <= upper;
            int naturalFloor = hasAir ? firstAir - 1 : upper;
            while (naturalFloor > bottom && airy(voxels[naturalFloor - bottom])) {
                naturalFloor--;
            }
            int cavernCeiling = top;
            if (hasAir) {
                int probe = firstAir;
                while (probe <= top && airy(voxels[probe - bottom])) {
                    probe++;
                }
                cavernCeiling = probe <= top ? probe - 1 : top;
            }

            int floorCheckStart = Math.min(y - 1, naturalFloor);
            int lowestAir = Integer.MAX_VALUE;
            int highestAirBelow = Integer.MIN_VALUE;
            int solidRun = 0;
            for (int h = floorCheckStart; h >= bottom; h--) {
                if (airy(voxels[h - bottom])) {
                    lowestAir = h;
                    if (highestAirBelow == Integer.MIN_VALUE) {
                        highestAirBelow = h;
                    }
                    solidRun = 0;
                } else {
                    solidRun++;
                    if (h < y - maxDepth - 6 && solidRun >= 12) {
                        break;
                    }
                }
            }
            boolean airBelow = lowestAir != Integer.MAX_VALUE;
            if (!wet && !hasAir && !airBelow) {
                return;
            }

            int targetFloor = airBelow ? Math.max(bottom, lowestAir - 3) : Math.max(bottom, naturalFloor);
            int drop = Math.max(0, y - targetFloor);
            double effectiveBankWidth = Math.min(localRadius * 0.86, Math.max(baseBank, 14.0 + drop * 0.78));
            boolean retainingBank = !wet && (edge < 1.18 || dryDistance < Math.min(9.0, effectiveBankWidth * 0.52));
            if (!wet && !retainingBank && dryDistance >= effectiveBankWidth) {
                return;
            }

            if (wet) {
                double shelf = TerrainNoise.smooth(0.02, 0.94, 1.0 - edge);
                int bed = y - MathCompat.clamp((int) (1 + (maxDepth - 1) * shelf * (0.84 + 0.16 * rough)), 1, maxDepth);
                bed = MathCompat.clamp(bed, bottom + 1, top - 2);
                int solidBase = airBelow ? Math.max(bottom, Math.min(bed - 4, targetFloor))
                        : Math.max(bottom, Math.min(bed - 4, Math.min(targetFloor, y - maxDepth - 4)));
                int rockLining = Math.max(solidBase, bed - 6);
                fill(voxels, bottom, solidBase, rockLining - 1, (byte) 0);
                if (lava) {
                    fill(voxels, bottom, rockLining, bed, MAGMA_CRUST);
                    fill(voxels, bottom, bed + 1, y, LAVA);
                    int above = hasAir ? Math.max(y, naturalFloor) : Math.min(top, y + 6);
                    int from = y + 1;
                    fill(voxels, bottom, from, Math.min(top, Math.max(from + 3, above + 2)), LIMESTONE);
                } else {
                    byte sediment = rough < -0.16 ? LAKE_SILT : detail > 0.10 ? LAKE_GRAVEL : LAKE_ROCK;
                    fill(voxels, bottom, rockLining, bed - 1, LAKE_ROCK);
                    voxels[bed - bottom] = sediment;
                    fill(voxels, bottom, bed + 1, y, WATER);
                    int above = hasAir ? Math.max(y, naturalFloor) : Math.min(top, y + 6);
                    int from = y + 1;
                    fill(voxels, bottom, from, Math.min(top, Math.max(from + 3, above + 2)), LUSH);
                }
                return;
            }

            boolean basaltStyle = !lava
                    && (TerrainNoise.hash(Double.doubleToLongBits(x) ^ Double.doubleToLongBits(z), y, maxDepth) & 1L) == 0;
            if (basaltStyle) {
                long hex = hexCenter(wx, wz, 2.6);
                int hx = (int) (hex >> 32);
                int hz = (int) hex;
                double hAlong = along(hx, hz);
                double hAcross = across(hx, hz);
                double hUnit = Math.hypot(hAlong, hAcross);
                double hLocalR = hUnit > 0.001 ? Math.hypot(rx * hAlong, rz * hAcross) / hUnit : rz;
                double hEdge = hAlong * hAlong + hAcross * hAcross
                        + 0.27 * Math.sin(5 * hAlong + 2 * hAcross) * hAcross
                        - 0.17 * Math.cos(5 * hAcross - hAlong) * hAlong;
                double colDryDist = hEdge <= 1.0 ? 0.5 : (Math.sqrt(hEdge) - 1.0) * hLocalR;
                double colJoin = TerrainNoise.smooth(effectiveBankWidth * 0.14, effectiveBankWidth, colDryDist);
                double tierRoll = TerrainNoise.unit(TerrainNoise.hash(Double.doubleToLongBits(this.x) ^ 0x5f356495a1c3L, hx, hz));
                double shoreCrown = y + 1.0 + tierRoll * 7.0;
                double tierOffset = Math.round((tierRoll - 0.5) * 4.0);
                int bed = (int) Math.round(TerrainNoise.lerp(shoreCrown, targetFloor, colJoin) + tierOffset * (1.0 - colJoin * 0.5));
                if (retainingBank) {
                    bed = Math.max(y, bed);
                }
                if (hasAir) {
                    int maxAllowed = Math.max(retainingBank ? y : bottom + 1, cavernCeiling - 5);
                    bed = Math.min(bed, maxAllowed);
                }
                bed = MathCompat.clamp(bed, bottom + 1, top - 2);
                int sealFloor = retainingBank ? Math.min(targetFloor, y - maxDepth - 4) : targetFloor;
                int solidBase = Math.max(bottom, Math.min(bed - 4, sealFloor));
                if (naturalFloor >= bed) {
                    if (!airBelow && !retainingBank && dryDistance >= 14.0) {
                        return;
                    }
                    int fillTop = retainingBank || dryDistance < 14.0
                            ? MathCompat.clamp(Math.max(bed, Math.min(naturalFloor, y + 12)), bottom + 1, top - 2)
                            : MathCompat.clamp(Math.min(bed, highestAirBelow + 3), bottom + 1, top - 2);
                    int columnStart = !airBelow && naturalFloor > y ? Math.max(bottom, y - maxDepth - 4) : solidBase;
                    int basaltStart = Math.max(Math.min(columnStart, fillTop), fillTop - 6);
                    fill(voxels, bottom, Math.min(columnStart, basaltStart), basaltStart - 1, (byte) 0);
                    fill(voxels, bottom, basaltStart, fillTop, BASALT_SHORE);
                    return;
                }
                int basaltStart = Math.max(solidBase, bed - 6);
                fill(voxels, bottom, solidBase, basaltStart - 1, (byte) 0);
                fill(voxels, bottom, basaltStart, bed, BASALT_SHORE);
            } else {
                double smoothJoin = TerrainNoise.smooth(effectiveBankWidth * 0.16, effectiveBankWidth, dryDistance);
                double bank = y + 2.0 + 1.8 * rough + 1.4 * detail + 2.2 * rockRelief;
                double rawBed = TerrainNoise.lerp(bank, targetFloor, smoothJoin);
                double step = lava ? 3.2 : 4.5;
                double wave = 1.3 * rough + 0.8 * rockRelief;
                double phase = (rawBed + wave) / step;
                double frac = phase - Math.floor(phase);
                double stepped = (Math.floor(phase) + TerrainNoise.smooth(0.18, 0.82, frac)) * step - wave * 0.35;
                int bed = (int) Math.round(stepped);
                if (retainingBank) {
                    bed = Math.max(y, bed);
                }
                if (hasAir) {
                    int maxAllowed = Math.max(retainingBank ? y : bottom + 1, cavernCeiling - 5);
                    bed = Math.min(bed, maxAllowed);
                }
                bed = MathCompat.clamp(bed, bottom + 1, top - 2);
                int sealFloor = retainingBank ? Math.min(targetFloor, y - maxDepth - 4) : targetFloor;
                int solidBase = Math.max(bottom, Math.min(bed - 4, sealFloor));
                byte capBlock = lava ? MAGMA_CRUST : TRAVERTINE;
                int skinDepth = lava ? 4 : 3;
                if (naturalFloor >= bed) {
                    if (!airBelow && !retainingBank) {
                        return;
                    }
                    int fillTop = MathCompat.clamp(retainingBank ? Math.max(bed, y) : Math.min(bed, highestAirBelow + 3),
                            bottom + 1, top - 2);
                    int travBase = Math.max(solidBase, fillTop - skinDepth);
                    fill(voxels, bottom, solidBase, travBase - 1, (byte) 0);
                    fill(voxels, bottom, travBase, fillTop, capBlock);
                    return;
                }
                int travBase = Math.max(solidBase, bed - skinDepth);
                fill(voxels, bottom, solidBase, travBase - 1, (byte) 0);
                fill(voxels, bottom, travBase, bed, capBlock);
            }
        }

        private static boolean airy(byte type) {
            return type >= LIMESTONE && type <= CRYSTAL;
        }
    }

    private static void fill(byte[] voxels, int bottom, int from, int to, byte value) {
        if (to >= from) {
            Arrays.fill(voxels, from - bottom, to - bottom + 1, value);
        }
    }

    public static final class Plan {
        private final long seed;
        private final List<Shape> shapes;
        private final List<Shape> rooms;
        private final List<Pillar> pillars;
        private final List<Pool> pools;
        private final boolean colossal;
        private final boolean vast;
        private final boolean varied;
        private final boolean scenic;
        private final int bottom, top;

        private Plan(long seed, List<Shape> shapes, List<Pillar> pillars, List<Pool> pools, boolean colossal, boolean vast,
                boolean varied, boolean scenic) {
            this.seed = seed;
            this.shapes = shapes;
            this.rooms = scenic ? shapes.stream().filter(shape -> shape.chamber).toList() : List.of();
            this.pillars = pillars;
            this.pools = pools;
            this.colossal = colossal;
            this.vast = vast;
            this.varied = varied;
            this.scenic = scenic;
            int low = Integer.MAX_VALUE;
            int high = LOWEST;
            for (Shape shape : shapes) {
                low = Math.min(low, (int) Math.floor(shape.y - 1.16 * shape.ry - 6));
                high = Math.max(high, (int) Math.ceil(shape.y + 1.16 * shape.ry + (vast && shape.chamber ? 18 : 6)));
            }
            for (Pool pool : pools) {
                low = Math.min(low, scenic ? LOWEST : pool.y - pool.maxDepth - (varied ? 18 : pool.natural ? 2 : 1));
                high = Math.max(high, pool.y + (pool.natural ? 26 : 6));
            }
            bottom = Math.max(LOWEST, low);
            top = high;
        }

        public int bottom() {
            return bottom;
        }

        public int top() {
            return top;
        }

        public boolean isEmpty() {
            return shapes.isEmpty() && pools.isEmpty();
        }

        public boolean scenic() { return scenic; }

        public byte theme(int x, int y, int z, byte fallback) {
            if (fallback == WATER) {
                return WATER;
            }
            if (fallback == LAVA || fallback == MAGMA_CRUST) {
                return CaveEnvironment.MAGMA;
            }
            byte bank = bankTheme(x, y, z);
            if (bank != 0) {
                return bank;
            }
            return scenic ? CaveEnvironment.macroTheme(seed, x, z) : roomTheme(x, y, z, fallback);
        }

        private byte bankTheme(int x, int y, int z) {
            byte theme = 0;
            double nearestPool = 1.38;
            for (Pool pool : pools) {
                double distance = pool.bankDistance(x, y, z);
                if (distance < nearestPool) {
                    nearestPool = distance;
                    theme = pool.lava ? CaveEnvironment.MAGMA : WATER;
                }
            }
            return theme;
        }

        private byte roomTheme(int x, int y, int z, byte fallback) {
            byte theme = fallback;
            double nearestRoom = 1.16;
            for (Shape room : rooms) {
                double distance = room.themeDistance(x, y, z);
                if (distance < nearestRoom) {
                    nearestRoom = distance;
                    theme = room.theme;
                }
            }
            if (theme == fallback && nearestRoom == 1.16 && fallback != 0) {
                double nearestPassage = 1.18;
                for (Shape path : shapes) {
                    double distance = path.themeDistance(x, y, z);
                    if (distance < nearestPassage) {
                        nearestPassage = distance;
                        theme = path.theme;
                    }
                }
            }
            return theme;
        }

        byte themeForSpan(int x, int z, int low, int high, byte fallback, byte floor) {
            if (floor == WATER) {
                return WATER;
            }
            if (floor == LAVA || floor == MAGMA_CRUST) {
                return CaveEnvironment.MAGMA;
            }
            byte bank = bankTheme(x, low, z);
            if (bank != 0) {
                return bank;
            }
            return scenic ? CaveEnvironment.macroTheme(seed, x, z) : roomTheme(x, (low + high) / 2, z, fallback);
        }

        public byte[] thematicColumn(int x, int z, int bottom, byte[] raw) {
            byte[] themes = new byte[raw.length];
            int i = 0;
            while (i < raw.length) {
                byte material = raw[i];
                if (material >= LIMESTONE && material <= CRYSTAL) {
                    int start = i;
                    while (i + 1 < raw.length && raw[i + 1] >= LIMESTONE && raw[i + 1] <= CRYSTAL) {
                        i++;
                    }
                    byte floor = start > 0 ? raw[start - 1] : 0;
                    byte theme = themeForSpan(x, z, start + bottom, i + bottom, material, floor);
                    Arrays.fill(themes, start, i + 1, theme);
                } else if (material == WATER) {
                    themes[i] = WATER;
                } else if (material == LAVA || material == MAGMA_CRUST) {
                    themes[i] = CaveEnvironment.MAGMA;
                }
                i++;
            }
            return themes;
        }

        public boolean inRoom(int x, int y, int z) {
            for (Shape shape : shapes) {
                if (!shape.chamber || !shape.intersects(x, z, x, z)) {
                    continue;
                }
                double dx = x - shape.x;
                double dz = z - shape.z;
                double u = (dx * shape.cos + dz * shape.sin) / shape.rx;
                double v = (dz * shape.cos - dx * shape.sin) / shape.rz;
                double h = (y - shape.y) / shape.ry;
                if (u * u + v * v + h * h < 0.92) {
                    return true;
                }
            }
            return false;
        }

        public boolean isCarvedAirAt(int x, int y, int z) {
            for (Pillar pillar : pillars) {
                if (pillar.solidAt(x, y, z, scenic)) {
                    return false;
                }
            }
            for (Pool pool : pools) {
                if (y <= pool.y + 4 && Math.hypot(pool.along(x, z), pool.across(x, z)) < 1.5) {
                    return false;
                }
            }
            for (Shape shape : shapes) {
                if (!shape.intersects(x, z, x, z)) {
                    continue;
                }
                double dx = x - shape.x;
                double dz = z - shape.z;
                double along = (dx * shape.cos + dz * shape.sin) / shape.rx;
                double across = (dz * shape.cos - dx * shape.sin) / shape.rz;
                double dy = (y - shape.y) / shape.ry;
                if (along * along + across * across + dy * dy <= 1.06) {
                    return true;
                }
            }
            return false;
        }

        public int columnProminence(int x, int y, int z, int inwardX, int inwardZ) {
            for (int distance : new int[]{10, 18, 28, 40}) {
                if (isCarvedAirAt(x + inwardX * distance, y, z + inwardZ * distance)) {
                    return 2;
                }
            }
            int perpX = -inwardZ;
            int perpZ = inwardX;
            for (int distance : new int[]{12, 22}) {
                if (isCarvedAirAt(x + perpX * distance, y, z + perpZ * distance)
                        && isCarvedAirAt(x - perpX * distance, y, z - perpZ * distance)) {
                    return 1;
                }
            }
            return 0;
        }

        public int nearestWaterLevel(int x, int z) {
            int best = Integer.MIN_VALUE;
            double bestDist = Double.POSITIVE_INFINITY;
            for (Pool pool : pools) {
                if (pool.lava) {
                    continue;
                }
                double norm = Math.hypot(pool.along(x, z), pool.across(x, z));
                if (norm <= 1.95 && norm < bestDist) {
                    bestDist = norm;
                    best = pool.y;
                }
            }
            return best;
        }

        public void column(int x, int z, int normalCeiling, int entranceCeiling, int minY, int maxY, byte[] voxels) {
            Arrays.fill(voxels, (byte) 0);
            double rough = TerrainNoise.sample(seed ^ SALT, x, z, 16);
            double detail = TerrainNoise.sample(~seed ^ SALT, x, z, 5);
            int rockFloor = minY;
            if (colossal) {
                double relief = TerrainNoise.sample(seed ^ SALT, x, z, 43);
                rough = 0.62 * relief + 0.38 * rough;
                rockFloor = Math.max(minY, LOWEST + (int) (5 + 5 * relief + 2 * detail));
            }
            normalCeiling = Math.min(normalCeiling, maxY);
            entranceCeiling = Math.min(entranceCeiling, maxY);
            for (Shape shape : shapes) {
                shape.carve(seed, x, z, rough, detail, normalCeiling, entranceCeiling, minY, rockFloor, vast, scenic, voxels);
            }
            for (Pillar pillar : pillars) {
                pillar.apply(x, z, rough * 1.6 + detail * 0.5, minY, normalCeiling, voxels, scenic);
            }
            for (Pool pool : pools) {
                double relief = varied ? TerrainNoise.sample(seed ^ 0x874be287f70efbb3L, x, z, 14) : 0;
                pool.apply(x, z, rough, detail, relief, varied, minY, normalCeiling, voxels);
            }
        }
    }
}
