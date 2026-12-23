package dev.terraalpina.minecraft;

import dev.terraalpina.terrain.CaveEnvironment;
import dev.terraalpina.terrain.KarstCaves;
import dev.terraalpina.terrain.KarstFormations;
import dev.terraalpina.terrain.TerrainNoise;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CaveVines;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.world.level.block.PointedDripstoneBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DripstoneThickness;
import net.minecraft.world.level.chunk.CarvingMask;
import net.minecraft.world.level.chunk.ChunkAccess;

final class CaveCarver {
    private static final int SURFACE_SKIN = 3;
    private static final int DEEP_ENTRANCE_DROP = 4;
    private static final BlockState AIR = Blocks.CAVE_AIR.defaultBlockState();
    private static final BlockState WATER = Blocks.WATER.defaultBlockState();
    private static final BlockState LAVA = Blocks.LAVA.defaultBlockState();
    private static final BlockState MAGMA_BLOCK = Blocks.MAGMA_BLOCK.defaultBlockState();
    private static final BlockState OBSIDIAN = Blocks.OBSIDIAN.defaultBlockState();
    private static final BlockState BLACKSTONE = Blocks.BLACKSTONE.defaultBlockState();
    private static final BlockState CALCITE = Blocks.CALCITE.defaultBlockState();
    private static final BlockState DRIPSTONE = Blocks.DRIPSTONE_BLOCK.defaultBlockState();
    private static final BlockState MOSS = Blocks.MOSS_BLOCK.defaultBlockState();
    private static final BlockState CLAY = Blocks.CLAY.defaultBlockState();
    private static final BlockState ROOTS = Blocks.ROOTED_DIRT.defaultBlockState();
    private static final BlockState HANGING_ROOTS = Blocks.HANGING_ROOTS.defaultBlockState();
    private static final BlockState GRAVEL = Blocks.GRAVEL.defaultBlockState();
    private static final BlockState ANDESITE = Blocks.ANDESITE.defaultBlockState();
    private static final BlockState TUFF = Blocks.TUFF.defaultBlockState();
    private static final BlockState BASALT = Blocks.SMOOTH_BASALT.defaultBlockState();
    private static final BlockState AMETHYST = Blocks.AMETHYST_BLOCK.defaultBlockState();
    private static final BlockState BUDDING_AMETHYST = Blocks.BUDDING_AMETHYST.defaultBlockState();
    private static final BlockState TIP = Blocks.POINTED_DRIPSTONE.defaultBlockState();
    private static final BlockState GLOW = Blocks.GLOW_LICHEN.defaultBlockState()
            .setValue(MultifaceBlock.getFaceProperty(Direction.UP), true);

    private CaveCarver() { }

    static void carve(ChunkAccess chunk, KarstCaves caves, long seed, int[] top, int[] water, CarvingMask.Mask filter,
            StructureManager structures, boolean regionalBiomes, boolean varied, TrialCover cover, KarstFormations formations,
            int[] bankCeilings, boolean protectSurfaceEntrances) {
        var pos = chunk.getPos();
        var plan = caves.plan(pos.getMinBlockX(), pos.getMinBlockZ());
        if (plan.isEmpty()) {
            return;
        }
        int bottom = Math.max(chunk.getMinBuildHeight() + 9, plan.bottom());
        int limit = Math.min(chunk.getMaxBuildHeight() - 1, plan.top());
        if (bottom > limit) {
            return;
        }
        var cursor = new BlockPos.MutableBlockPos();
        byte[] column = new byte[limit - bottom + 1];
        byte[][] planned = plan.scenic() ? new byte[18 * 18][] : null;
        boolean[] protectedColumns = chunk.getAllReferences().isEmpty() ? null : StructureSites.surfaceFootprints(pos, structures);
        for (int localZ = 0; localZ < 16; localZ++) {
            for (int localX = 0; localX < 16; localX++) {
                int i = localZ * 16 + localX;
                int x = pos.getBlockX(localX);
                int z = pos.getBlockZ(localZ);
                boolean wet = water[i] > 0 && water[i] >= top[i] - 3;
                int ceiling = top[i] - (wet ? 28 : 15);
                boolean spawn = (long) x * x + (long) z * z < 94L * 94L;
                boolean foundation = protectedColumns != null && protectedColumns[i];
                int entrance = wet || spawn || foundation ? ceiling : top[i];
                if (bankCeilings != null) {
                    entrance = Math.min(entrance, bankCeilings[i]);
                    ceiling = Math.min(ceiling, entrance);
                }
                if (bottom > entrance) {
                    continue;
                }
                plan.column(x, z, ceiling, entrance, bottom, limit, column);
                if (protectSurfaceEntrances && entrance > ceiling && opensDeepShaft(column, bottom, top[i])) {
                    // A partial structure mask can otherwise cut a straight wall through an open cavern.
                    entrance = ceiling;
                    plan.column(x, z, ceiling, entrance, bottom, limit, column);
                }
                for (int dy = 0; dy < column.length; dy++) {
                    byte type = column[dy];
                    int y = dy + bottom;
                    if (type == 0 || bankCeilings != null && y > entrance || !allowed(filter, x, y, z)) {
                        column[dy] = 0;
                        continue;
                    }
                    if (cover.covers(x, y, z)) {
                        if (cover.exposedRim(x, y, z)) {
                            weatherRock(chunk, cursor.set(x, y, z), seed, formations != null && !plan.scenic());
                        }
                        column[dy] = 0;
                        continue;
                    }
                    BlockState state = switch (type) {
                        case KarstCaves.WATER -> WATER;
                        case KarstCaves.LAVA -> LAVA;
                        case KarstCaves.MAGMA_CRUST -> magmaCrustRock(seed, x, y, z);
                        case KarstCaves.BASIN -> y < 0 ? TUFF : CLAY;
                        case KarstCaves.LAKE_ROCK -> plan.scenic() ? lakeRock(seed, x, y, z) : y < 0 ? TUFF : ANDESITE;
                        case KarstCaves.LAKE_SILT -> CLAY;
                        case KarstCaves.LAKE_GRAVEL -> GRAVEL;
                        case KarstCaves.BASALT_SHORE -> basaltColumnRock(seed, x, y, z);
                        case KarstCaves.TRAVERTINE -> travertineRock(seed, x, y, z);
                        default -> AIR;
                    };
                    chunk.setBlockState(cursor.set(x, y, z), state, false);
                }
                if (planned != null) {
                    planned[CaveDressing.index(localX, localZ)] = column.clone();
                } else {
                    dressColumn(chunk, cursor, filter, column, bottom, x, z, top[i], seed, regionalBiomes, varied, formations != null);
                }
            }
        }
        List<KarstFormations.Formation> landmarks = formations == null ? List.of()
                : formations.forChunk(pos.getMinBlockX(), pos.getMinBlockZ());
        byte[][] themes = planned == null ? null
                : CaveDressing.decorate(chunk, caves, plan, cover, filter, seed, bottom, limit, top, planned, landmarks);
        if (!landmarks.isEmpty()) {
            placeFormations(chunk, landmarks, cover, filter, top, water, themes, bottom);
        }
    }

    static boolean opensDeepShaft(byte[] column, int bottom, int surface) {
        int surfaceIndex = surface - bottom;
        int opening = Math.min(surfaceIndex, column.length - 1);
        while (opening >= 0 && opening >= surfaceIndex - SURFACE_SKIN && !isOpen(column[opening])) {
            opening--;
        }
        int last = opening - DEEP_ENTRANCE_DROP + 1;
        if (opening < surfaceIndex - SURFACE_SKIN || last < 0) {
            return false;
        }
        for (int i = opening; i >= last; i--) {
            if (!isOpen(column[i])) {
                return false;
            }
        }
        return true;
    }

    private static boolean isOpen(byte material) {
        return material >= KarstCaves.LIMESTONE && material <= KarstCaves.WATER || material == KarstCaves.LAVA;
    }

    private static BlockState lakeRock(long seed, int x, int y, int z) {
        double seam = TerrainNoise.sample(seed ^ 0x472cb4ce57db93eeL, x, z, 21);
        double band = Math.sin(y * 0.34 + seam * 2.6);
        if (band > 0.50) {
            return TUFF;
        }
        if (band < -0.59 && seam > 0.06) {
            return y < 0 ? Blocks.DEEPSLATE.defaultBlockState() : ANDESITE;
        }
        return seam > 0.15 ? ANDESITE : Blocks.STONE.defaultBlockState();
    }

    private static BlockState basaltColumnRock(long seed, int x, int y, int z) {
        long axial = KarstCaves.hexAxial(x, z, 2.6);
        int q = (int) (axial >> 32);
        int r = (int) axial;
        long hash = TerrainNoise.hash(seed ^ 0x6c42e81b39d7a051L, q, r);
        if (y < -18 && (hash & 3L) == 0) {
            return BLACKSTONE;
        }
        return switch ((int) Math.floorMod(hash, 3)) {
            case 0 -> Blocks.BASALT.defaultBlockState();
            case 1 -> Blocks.POLISHED_BASALT.defaultBlockState();
            default -> BASALT;
        };
    }

    private static BlockState travertineRock(long seed, int x, int y, int z) {
        double seam = TerrainNoise.sample(seed ^ 0x29a7c4d1f0e83b62L, x, z, 19);
        int band = Math.floorMod(y + (int) Math.round(seam * 3.0), 6);
        if (band <= 1) {
            return CALCITE;
        }
        if (band == 2 || band == 3) {
            return Blocks.SMOOTH_QUARTZ.defaultBlockState();
        }
        return Blocks.SMOOTH_SANDSTONE.defaultBlockState();
    }

    private static BlockState magmaCrustRock(long seed, int x, int y, int z) {
        double seam = TerrainNoise.sample(seed ^ 0x533941f4eab502edL, x, z, 11);
        double wave = Math.sin(y * 0.35 + seam * 2.5);
        if (seam > 0.44 || (wave > 0.72 && TerrainNoise.unit(TerrainNoise.hash(seed ^ y, x, z)) < 0.16)) {
            return MAGMA_BLOCK;
        }
        return seam < -0.18 || wave < -0.25 ? OBSIDIAN : BLACKSTONE;
    }

    private static void placeFormations(ChunkAccess chunk, List<KarstFormations.Formation> landmarks, TrialCover cover,
            CarvingMask.Mask filter, int[] top, int[] water, byte[][] themes, int bottom) {
        var pos = chunk.getPos();
        var cursor = new BlockPos.MutableBlockPos();
        var lights = new ArrayList<FormationLight>();
        for (var formation : landmarks) {
            var palette = CavePalette.forTheme(formation.theme());
            FungusBlocks fungus = formation.kind() == KarstFormations.Kind.FUNGUS
                    ? FungusBlocks.forPalette(formation.fungusPalette()) : null;
            int radius = formation.radius();
            int minX = Math.max(pos.getMinBlockX(), formation.x() - radius);
            int maxX = Math.min(pos.getMaxBlockX(), formation.x() + radius);
            int minZ = Math.max(pos.getMinBlockZ(), formation.z() - radius);
            int maxZ = Math.min(pos.getMaxBlockZ(), formation.z() + radius);
            int minY = Math.max(chunk.getMinBuildHeight() + 8, formation.low());
            for (int z = minZ; z <= maxZ; z++) {
                for (int x = minX; x <= maxX; x++) {
                    int index = (z & 15) * 16 + (x & 15);
                    int ceiling = top[index] - (water[index] > 0 && water[index] >= top[index] - 3 ? 28 : 15);
                    int maxY = Math.min(Math.min(ceiling, chunk.getMaxBuildHeight() - 1), formation.high());
                    byte[] columnThemes = themes == null ? null : themes[CaveDressing.index(x & 15, z & 15)];
                    int lowestAirStem = Integer.MAX_VALUE;
                    boolean cavernDrip = formation.kind() == KarstFormations.Kind.DRIPSTONE && formation.theme() == 1;
                    int lowestPlacedY = Integer.MAX_VALUE;
                    int highestPlacedY = Integer.MIN_VALUE;
                    for (int y = minY; y <= maxY; y++) {
                        var part = formation.partAt(x, y, z);
                        if (part == null || cover.covers(x, y, z) || !allowed(filter, x, y, z)) {
                            continue;
                        }
                        if (isHangingPart(part) && formation.partAt(x, y + 1, z) == null
                                && isReplaceableForFormation(chunk.getBlockState(cursor.set(x, y + 1, z)))) {
                            continue;
                        }
                        var current = chunk.getBlockState(cursor.set(x, y, z));
                        boolean marker = switch (part) {
                            case FUNGUS_LIGHT, GLOW_VINE_TIP, CRYSTAL_LIGHT, ROOT_LIGHT,
                                    DRIPSTONE_LIGHT, DRIPSTONE_SOFT_LIGHT, BASALT_COL_LIGHT, DESERT_LIGHT, VOLCANIC_LIGHT -> true;
                            default -> false;
                        };
                        BlockState material = formationMaterial(part, y, formation, fungus, palette);
                        if (isReplaceableForFormation(current) && current.getFluidState().isEmpty()) {
                            int themedY = y - bottom;
                            if (columnThemes != null && themedY >= 0 && themedY < columnThemes.length
                                    && columnThemes[themedY] == 0 && !canEmbedPart(formation, part, y)) {
                                continue;
                            }
                            chunk.setBlockState(cursor, material, false);
                            if (cavernDrip && part != KarstFormations.Part.DRIPSTONE_SOCKET) {
                                lowestPlacedY = Math.min(lowestPlacedY, y);
                                highestPlacedY = Math.max(highestPlacedY, y);
                            }
                            if (marker) {
                                if (part == KarstFormations.Part.CRYSTAL_LIGHT) {
                                    if ((y & 1) == 0) {
                                        lights.add(new FormationLight(x, y, z, 1, 13, 2, palette));
                                    }
                                } else if (part == KarstFormations.Part.FUNGUS_LIGHT) {
                                    lights.add(new FormationLight(x, y, z, -1, 13, 1, palette));
                                } else if (part == KarstFormations.Part.DRIPSTONE_SOFT_LIGHT) {
                                    lights.add(new FormationLight(x, y, z, 0, 9, 0, palette));
                                } else if (part == KarstFormations.Part.DRIPSTONE_LIGHT && formation.theme() == 1) {
                                    lights.add(new FormationLight(x, y, z, 0, 12, 3, palette));
                                } else {
                                    int dir = part == KarstFormations.Part.GLOW_VINE_TIP
                                            || part == KarstFormations.Part.ROOT_LIGHT ? -1 : 1;
                                    lights.add(new FormationLight(x, y, z, dir, 12, 0, palette));
                                }
                            }
                            if (fungus != null) {
                                if (part == KarstFormations.Part.STEM_BASE) {
                                    lowestAirStem = Math.min(lowestAirStem, y);
                                }
                            }
                        } else if (canEmbedPart(formation, part, y) && isEmbeddableGround(current)) {
                            chunk.setBlockState(cursor, material, false);
                        }
                    }
                    if (cavernDrip && lowestPlacedY != Integer.MAX_VALUE) {
                        // Extend sleek pointed_dripstone needle tips right off the ends of giant stalactites & stalagmites!
                        long tipHash = TerrainNoise.hash(formation.x() * 31L ^ formation.z(), x, z);
                        if (lowestPlacedY > chunk.getMinBuildHeight() + 10
                                && chunk.getBlockState(cursor.set(x, lowestPlacedY - 1, z)).isAir()
                                && (tipHash & 3L) == 0L) {
                            int tipLen = 2 + (int)Long.remainderUnsigned(tipHash >>> 4, 4L);
                            int actualTip = placeSafeDripstone(chunk, cursor, cover, filter, x, lowestPlacedY - 1, z, Direction.DOWN, tipLen);
                            if (actualTip >= 2 && (formation.high() - lowestPlacedY) >= 12 && ((tipHash >>> 2) & 1L) == 0L) {
                                lights.add(new FormationLight(x, lowestPlacedY - actualTip, z, -1, 10, 0, palette));
                            }
                        }
                        if (highestPlacedY < ceiling - 2
                                && chunk.getBlockState(cursor.set(x, highestPlacedY + 1, z)).isAir()
                                && ((tipHash >>> 8) & 3L) == 0L) {
                            int tipLen = 2 + (int)Long.remainderUnsigned(tipHash >>> 12, 3L);
                            int actualTip = placeSafeDripstone(chunk, cursor, cover, filter, x, highestPlacedY + 1, z, Direction.UP, tipLen);
                            if (actualTip >= 2 && (highestPlacedY - formation.low()) >= 12 && ((tipHash >>> 10) & 1L) == 0L) {
                                lights.add(new FormationLight(x, highestPlacedY + actualTip, z, 1, 10, 0, palette));
                            }
                        }
                    }
                    if (fungus != null) {
                        if (lowestAirStem != Integer.MAX_VALUE) {
                            groundStemColumn(chunk, cursor, cover, filter, x, z, lowestAirStem, fungus.stem());
                        }
                    }
                }
            }
        }
        for (var light : lights) {
            if (light.mode == 2) {
                placeLight(chunk, cursor, cover, filter, pos, light.x, light.y + light.direction, light.z,
                        light.palette, light.level);
                placeLight(chunk, cursor, cover, filter, pos, light.x, light.y - 1, light.z,
                        light.palette, light.level);
                int placedSides = 0;
                for (Direction direction : Direction.Plane.HORIZONTAL) {
                    int nx = light.x + direction.getStepX();
                    int nz = light.z + direction.getStepZ();
                    if (placeLight(chunk, cursor, cover, filter, pos, nx, light.y, nz, light.palette, light.level)
                            && ++placedSides >= 2) {
                        break;
                    }
                }
            } else if (light.mode == 1) {
                placeLight(chunk, cursor, cover, filter, pos, light.x, light.y - 1, light.z,
                        light.palette, light.level);
                placeLight(chunk, cursor, cover, filter, pos, light.x, light.y - 2, light.z,
                        light.palette, Math.max(8, light.level - 3));
            } else if (light.mode == 3) {
                for (Direction direction : Direction.Plane.HORIZONTAL) {
                    int nx = light.x + direction.getStepX();
                    int nz = light.z + direction.getStepZ();
                    if (placeLight(chunk, cursor, cover, filter, pos, nx, light.y, nz, light.palette, light.level)) {
                        break;
                    }
                }
            } else {
                if (light.direction != 0) {
                    placeLight(chunk, cursor, cover, filter, pos, light.x, light.y + light.direction, light.z,
                            light.palette, light.level);
                }
                for (Direction direction : Direction.Plane.HORIZONTAL) {
                    int nx = light.x + direction.getStepX();
                    int nz = light.z + direction.getStepZ();
                    if (placeLight(chunk, cursor, cover, filter, pos, nx, light.y, nz, light.palette, light.level)) {
                        break;
                    }
                }
            }
        }
        for (var light : lights) {
            if (light.mode == 3) {
                int softLvl = Math.max(8, light.level - 3);
                for (Direction direction : Direction.Plane.HORIZONTAL) {
                    int nx = light.x + direction.getStepX();
                    int nz = light.z + direction.getStepZ();
                    if (placeLight(chunk, cursor, cover, filter, pos, nx, light.y + 1, nz, light.palette, softLvl)
                            || placeLight(chunk, cursor, cover, filter, pos, nx, light.y - 1, nz, light.palette, softLvl)) {
                        break;
                    }
                }
            }
        }
    }

    private static boolean placeLight(ChunkAccess chunk, BlockPos.MutableBlockPos cursor, TrialCover cover,
            CarvingMask.Mask filter, ChunkPos chunkPos, int x, int y, int z, CavePalette palette, int level) {
        if ((x & -16) != chunkPos.getMinBlockX() || (z & -16) != chunkPos.getMinBlockZ()
                || y < chunk.getMinBuildHeight() || y > chunk.getMaxBuildHeight() - 1 || !CaveDressing.canWrite(cover, filter, x, y, z)
                || !chunk.getBlockState(cursor.set(x, y, z)).isAir()) {
            return false;
        }
        chunk.setBlockState(cursor, palette.lightAt(false, level), false);
        return true;
    }

    private record FormationLight(int x, int y, int z, int direction, int level, int mode, CavePalette palette) {}

    private static BlockState formationMaterial(KarstFormations.Part part, int y, KarstFormations.Formation formation,
            FungusBlocks fungus, CavePalette palette) {
        if (part == KarstFormations.Part.GLOW_VINE) {
            return Blocks.CAVE_VINES_PLANT.defaultBlockState().setValue(CaveVines.BERRIES, (y & 3) == 0);
        }
        if (part == KarstFormations.Part.GLOW_VINE_TIP) {
            return Blocks.CAVE_VINES.defaultBlockState().setValue(CaveVines.BERRIES, true);
        }
        if (fungus != null) {
            return fungus.state(part);
        }
        return switch (part) {
            case CRYSTAL_LIGHT -> (formation.style() == 1 ? Blocks.SEA_LANTERN
                    : formation.style() == 2 ? Blocks.SHROOMLIGHT : Blocks.PEARLESCENT_FROGLIGHT).defaultBlockState();
            case CRYSTAL_GLASS -> (formation.style() == 1 ? Blocks.LIGHT_BLUE_STAINED_GLASS
                    : formation.style() == 2 ? Blocks.RED_STAINED_GLASS
                    : Blocks.PURPLE_STAINED_GLASS).defaultBlockState();
            case CRYSTAL_BASE -> formation.style() == 2 ? BLACKSTONE : BASALT;
            case BASALT_COL_LIGHT, DRIPSTONE_LIGHT, DRIPSTONE_SOFT_LIGHT, DESERT_LIGHT, VOLCANIC_LIGHT -> palette.glow();
            case ROOT_LIGHT -> (formation.style() == 3 ? Blocks.VERDANT_FROGLIGHT : Blocks.OCHRE_FROGLIGHT).defaultBlockState();
            case DRIPSTONE_ROCK, DRIPSTONE_SOCKET -> formation.theme() == 1 ? DRIPSTONE : palette.shell(0, true);
            case DRIPSTONE_CALCITE -> formation.theme() == 1 ? TUFF : palette.shell(0.46, false);
            default -> formationState(part, y);
        };
    }

    private static boolean canEmbedPart(KarstFormations.Formation formation, KarstFormations.Part part, int y) {
        return switch (formation.kind()) {
            case FUNGUS -> part == KarstFormations.Part.STEM_BASE;
            case ROOTS -> y >= formation.high() - 5;
            case CRYSTAL -> part == KarstFormations.Part.CALCITE || part == KarstFormations.Part.CRYSTAL_BASE;
            case DRIPSTONE -> part == KarstFormations.Part.DRIPSTONE_SOCKET;
            case BASALT_COLUMNS -> part == KarstFormations.Part.BASALT_COL_DARK;
            case DESERT_ARCH -> part == KarstFormations.Part.DESERT_SANDSTONE || part == KarstFormations.Part.DESERT_RED_SANDSTONE;
            case VOLCANIC_SPIRE -> part == KarstFormations.Part.VOLCANIC_OBSIDIAN || part == KarstFormations.Part.VOLCANIC_ROCK;
        };
    }

    private static boolean isHangingPart(KarstFormations.Part part) {
        return part == KarstFormations.Part.ROOT_HANG
                || part == KarstFormations.Part.GLOW_VINE
                || part == KarstFormations.Part.GLOW_VINE_TIP;
    }

    private static boolean isReplaceableForFormation(BlockState state) {
        return state.isAir() || state.is(Blocks.WATER) || state.is(Blocks.LIGHT) && !state.getValue(LightBlock.WATERLOGGED)
                || state.is(Blocks.AMETHYST_CLUSTER)
                || state.is(Blocks.LARGE_AMETHYST_BUD) || state.is(Blocks.GLOW_LICHEN)
                || state.is(Blocks.MOSS_CARPET) || state.is(Blocks.RED_MUSHROOM)
                || state.is(Blocks.BROWN_MUSHROOM) || state.is(Blocks.FERN)
                || state.is(Blocks.AZALEA) || state.is(Blocks.HANGING_ROOTS)
                || state.is(Blocks.CAVE_VINES) || state.is(Blocks.CAVE_VINES_PLANT)
                || state.is(Blocks.POINTED_DRIPSTONE) || state.is(Blocks.DEAD_BUSH);
    }

    private static boolean isEmbeddableGround(BlockState current) {
        return current.is(Blocks.STONE) || current.is(Blocks.TUFF) || current.is(Blocks.DEEPSLATE)
                || current.is(Blocks.ANDESITE) || current.is(Blocks.CALCITE) || current.is(Blocks.SMOOTH_BASALT)
                || current.is(Blocks.BASALT) || current.is(Blocks.POLISHED_BASALT) || current.is(Blocks.BLACKSTONE)
                || current.is(Blocks.SMOOTH_QUARTZ) || current.is(Blocks.PRISMARINE)
                || current.is(Blocks.DRIPSTONE_BLOCK) || current.is(Blocks.GRAVEL) || current.is(Blocks.CLAY)
                || current.is(Blocks.MYCELIUM) || current.is(Blocks.MOSS_BLOCK) || current.is(Blocks.DIRT)
                || current.is(Blocks.MUD) || current.is(Blocks.LAPIS_BLOCK) || current.is(Blocks.MUDDY_MANGROVE_ROOTS)
                || current.is(Blocks.BLUE_TERRACOTTA) || current.is(Blocks.CYAN_TERRACOTTA)
                || current.is(Blocks.GREEN_TERRACOTTA) || current.is(Blocks.LIME_TERRACOTTA)
                || current.is(Blocks.BLUE_CONCRETE) || current.is(Blocks.LIGHT_BLUE_CONCRETE)
                || current.is(Blocks.CYAN_CONCRETE) || current.is(Blocks.ROOTED_DIRT)
                || current.is(Blocks.SANDSTONE)
                || current.is(Blocks.SMOOTH_SANDSTONE) || current.is(Blocks.RED_SANDSTONE)
                || current.is(Blocks.SMOOTH_RED_SANDSTONE) || current.is(Blocks.TERRACOTTA)
                || current.is(Blocks.SAND) || current.is(Blocks.RED_SAND)
                || current.is(Blocks.OBSIDIAN) || current.is(Blocks.MAGMA_BLOCK);
    }

    private static void groundStemColumn(ChunkAccess chunk, BlockPos.MutableBlockPos cursor, TrialCover cover,
            CarvingMask.Mask filter, int x, int z, int lowestAirStemY, BlockState stem) {
        int floorLimit = Math.max(chunk.getMinBuildHeight() + 8, lowestAirStemY - 6);
        for (int y = lowestAirStemY - 1; y >= floorLimit && !cover.covers(x, y, z) && allowed(filter, x, y, z); y--) {
            var current = chunk.getBlockState(cursor.set(x, y, z));
            if (!current.getFluidState().isEmpty()) {
                return;
            }
            if (!isReplaceableForFormation(current)) {
                if (isEmbeddableGround(current)) {
                    for (int fillY = y + 1; fillY < lowestAirStemY; fillY++) {
                        chunk.setBlockState(cursor.set(x, fillY, z), stem, false);
                    }
                }
                return;
            }
        }
    }

    private static BlockState formationState(KarstFormations.Part part, int y) {
        return switch (part) {
            case STEM, STEM_BASE -> Blocks.MUSHROOM_STEM.defaultBlockState();
            case STEM_RIDGE, RED_GILL -> Blocks.STRIPPED_BIRCH_WOOD.defaultBlockState();
            case BROWN_STEM_RIDGE, BROWN_GILL -> Blocks.STRIPPED_OAK_WOOD.defaultBlockState();
            case RED_CAP -> Blocks.RED_MUSHROOM_BLOCK.defaultBlockState();
            case DARK_CAP -> Blocks.RED_TERRACOTTA.defaultBlockState();
            case CAP_SPOT -> CALCITE;
            case BROWN_CAP -> Blocks.BROWN_MUSHROOM_BLOCK.defaultBlockState();
            case BROWN_CAP_DARK -> Blocks.BROWN_TERRACOTTA.defaultBlockState();
            case BROWN_CAP_MOSS, ROOT_MOSS -> MOSS;
            case GLOW_VINE -> Blocks.CAVE_VINES_PLANT.defaultBlockState().setValue(CaveVines.BERRIES, true);
            case GLOW_VINE_TIP -> Blocks.CAVE_VINES.defaultBlockState().setValue(CaveVines.BERRIES, true);
            case FUNGUS_LIGHT -> Blocks.OCHRE_FROGLIGHT.defaultBlockState();
            case MOSS_LIGHT -> Blocks.VERDANT_FROGLIGHT.defaultBlockState();
            case BARK -> Blocks.MANGROVE_WOOD.defaultBlockState();
            case DARK_BARK -> Blocks.DARK_OAK_WOOD.defaultBlockState();
            case ROOTS -> Blocks.MANGROVE_ROOTS.defaultBlockState();
            case MUDDY_ROOTS -> Blocks.MUDDY_MANGROVE_ROOTS.defaultBlockState();
            case ROOT_HANG -> HANGING_ROOTS;
            case CRYSTAL -> AMETHYST;
            case BUDDING_CRYSTAL -> BUDDING_AMETHYST;
            case CALCITE -> CALCITE;
            case CRYSTAL_BASE -> BASALT;
            case CRYSTAL_LIGHT -> Blocks.PEARLESCENT_FROGLIGHT.defaultBlockState();
            case CRYSTAL_GLASS -> Blocks.PURPLE_STAINED_GLASS.defaultBlockState();
            case CRYSTAL_RED -> (Math.floorMod(y, 5) == 0
                    ? Blocks.NETHER_WART_BLOCK : Blocks.RED_NETHER_BRICKS).defaultBlockState();
            case CRYSTAL_RED_DARK -> OBSIDIAN;
            case CRYSTAL_SHADE -> Blocks.PURPLE_CONCRETE.defaultBlockState();
            case CRYSTAL_BLUE -> Blocks.BLUE_ICE.defaultBlockState();
            case CRYSTAL_FROST -> Blocks.PACKED_ICE.defaultBlockState();
            case DRIPSTONE_ROCK, DRIPSTONE_SOCKET -> DRIPSTONE;
            case DRIPSTONE_CALCITE -> CALCITE;
            case BASALT_COL -> Blocks.BASALT.defaultBlockState();
            case BASALT_COL_POLISHED -> Blocks.POLISHED_BASALT.defaultBlockState();
            case BASALT_COL_DARK -> BLACKSTONE;
            case BASALT_COL_LIGHT -> Blocks.SHROOMLIGHT.defaultBlockState();
            case DESERT_SANDSTONE -> (y % 3 == 0 ? Blocks.SMOOTH_SANDSTONE : Blocks.SANDSTONE).defaultBlockState();
            case DESERT_RED_SANDSTONE -> Blocks.SMOOTH_RED_SANDSTONE.defaultBlockState();
            case DESERT_TERRACOTTA -> ((y & 1) == 0 ? Blocks.ORANGE_TERRACOTTA : Blocks.TERRACOTTA).defaultBlockState();
            case DESERT_TRIM -> Blocks.CHISELED_SANDSTONE.defaultBlockState();
            case DESERT_LIGHT -> Blocks.OCHRE_FROGLIGHT.defaultBlockState();
            case VOLCANIC_ROCK -> BLACKSTONE;
            case VOLCANIC_OBSIDIAN -> OBSIDIAN;
            case VOLCANIC_MAGMA -> MAGMA_BLOCK;
            case VOLCANIC_LIGHT -> Blocks.SHROOMLIGHT.defaultBlockState();
            case PURPLE_CAP -> Blocks.PURPLE_TERRACOTTA.defaultBlockState();
            case PURPLE_CAP_DARK -> Blocks.PURPLE_CONCRETE.defaultBlockState();
            case PURPLE_CAP_LIGHT -> Blocks.CRYING_OBSIDIAN.defaultBlockState();
            case STEM_COLLAR, FUNGUS_CAP, FUNGUS_RIM, FUNGUS_GILL, FUNGUS_GILL_RIB, ROOT_LIGHT, DRIPSTONE_LIGHT, DRIPSTONE_SOFT_LIGHT ->
                    throw new IllegalArgumentException("Mushroom part requires a palette: " + part);
        };
    }

    private static void weatherRock(ChunkAccess chunk, BlockPos pos, long seed, boolean enhanced) {
        var original = chunk.getBlockState(pos);
        if (!original.is(Blocks.STONE) && !original.is(Blocks.DEEPSLATE) && !original.is(Blocks.ANDESITE)
                && !original.is(Blocks.TUFF)) {
            return;
        }
        double veining = TerrainNoise.sample(seed ^ 0x41b2028c23486354L, pos.getX() + 0.4 * pos.getY(), pos.getZ(), 13);
        if (enhanced && dev.terraalpina.terrain.CaveEnvironment.macroTheme(seed, pos.getX(), pos.getZ()) != 1
                && veining > 0.29 && TerrainNoise.unit(TerrainNoise.hash(seed ^ pos.getY(), pos.getX(), pos.getZ())) < 0.055) {
            chunk.setBlockState(pos, (veining > 0.57 ? Blocks.GLOWSTONE : Blocks.OCHRE_FROGLIGHT).defaultBlockState(), false);
        } else if (veining > 0.15) {
            chunk.setBlockState(pos, veining > 0.44 ? Blocks.COBBLED_DEEPSLATE.defaultBlockState() : TUFF, false);
        } else if (veining < -0.35) {
            chunk.setBlockState(pos, ANDESITE, false);
        }
    }

    private static boolean allowed(CarvingMask.Mask filter, int x, int y, int z) {
        return filter == null || filter.test(x & 15, y, z & 15);
    }

    private static boolean hollow(byte voxel) {
        return voxel >= KarstCaves.LIMESTONE && voxel <= KarstCaves.CRYSTAL;
    }

    private static void dressColumn(ChunkAccess chunk, BlockPos.MutableBlockPos cursor, CarvingMask.Mask filter,
            byte[] column, int bottom, int x, int z, int terrainTop, long seed, boolean regionalBiomes, boolean varied,
            boolean enhanced) {
        double patch = TerrainNoise.sample(seed ^ 0xa3bc1a0dd1378e2bL, x, z, 11);
        double moisture = regionalBiomes ? AlpinaRegions.caveMoisture(seed, x, z) : 0;
        int start = 0;
        while (start < column.length) {
            if (!hollow(column[start])) {
                start++;
                continue;
            }
            int end = start + 1;
            while (end < column.length && hollow(column[end])) {
                end++;
            }
            int low = bottom + start;
            int high = bottom + end - 1;
            if (high <= terrainTop - 9 && end - start >= 4) {
                byte ground = column[start];
                byte ceiling = column[end - 1];
                boolean cavernMacro = dev.terraalpina.terrain.CaveEnvironment.macroTheme(seed, x, z) == 1;
                if (regionalBiomes && !cavernMacro) {
                    ground = AlpinaRegions.caveMaterial(ground, low, terrainTop - low, moisture, varied, enhanced);
                    ceiling = AlpinaRegions.caveMaterial(ceiling, high, terrainTop - high, moisture, varied, enhanced);
                }
                if (start == 0 || column[start - 1] < KarstCaves.BASIN) {
                    dressBoundary(chunk, cursor, filter, x, z, low, high, Direction.UP, ground, patch, seed, varied);
                }
                dressBoundary(chunk, cursor, filter, x, z, high, low, Direction.DOWN, ceiling, patch, seed, varied);
            }
            start = end;
        }
    }

    private static void dressBoundary(ChunkAccess chunk, BlockPos.MutableBlockPos cursor, CarvingMask.Mask filter,
            int x, int z, int edge, int otherEdge, Direction facing, byte style, double patch, long seed, boolean varied) {
        int step = facing.getStepY();
        int support = edge - step;
        if (support <= chunk.getMinBuildHeight() + 7 || support > chunk.getMaxBuildHeight() - 1 || !allowed(filter, x, support, z)
                || !chunk.getBlockState(cursor.set(x, support, z)).isFaceSturdy(chunk, cursor, facing)) {
            return;
        }
        long bits = TerrainNoise.hash(seed ^ (0x9e3779b97f4a7c15L * support), x, z);
        double chance = TerrainNoise.unit(bits);
        int clearance = Math.max(1, (Math.abs(otherEdge - edge) - 2) / 2);
        if (varied && style != KarstCaves.LIMESTONE && (patch > 0.32 && chance < 0.19 || patch > -0.1 && chance < 0.012)) {
            BlockState luminescence = switch (style) {
                case AlpinaRegions.FUNGAL_CAVE -> Blocks.SEA_LANTERN.defaultBlockState();
                case KarstCaves.LUSH -> Blocks.VERDANT_FROGLIGHT.defaultBlockState();
                case AlpinaRegions.ICE_CAVE, KarstCaves.CRYSTAL -> Blocks.PEARLESCENT_FROGLIGHT.defaultBlockState();
                case AlpinaRegions.MAGMA_CAVE -> Blocks.SHROOMLIGHT.defaultBlockState();
                case AlpinaRegions.BASALT_CAVE -> Blocks.SHROOMLIGHT.defaultBlockState();
                default -> Blocks.OCHRE_FROGLIGHT.defaultBlockState();
            };
            chunk.setBlockState(cursor, luminescence, false);
            return;
        }
        switch (style) {
            case KarstCaves.LIMESTONE -> {
                if (patch > 0.18) {
                    chunk.setBlockState(cursor, DRIPSTONE, false);
                    if (clearance >= 3 && chance < 0.24) {
                        int length = Math.min(Math.min(12, clearance), 2 + (int) ((bits >>> 20) & 7));
                        dripstone(chunk, cursor, x, edge, z, facing, length);
                        if (length >= 5) {
                            int tipY = edge + step * (length - 1);
                            for (Direction dir : Direction.Plane.HORIZONTAL) {
                                int nx = x + dir.getStepX();
                                int nz = z + dir.getStepZ();
                                if ((nx & -16) == (x & -16) && (nz & -16) == (z & -16)
                                        && allowed(filter, nx, tipY, nz)
                                        && chunk.getBlockState(cursor.set(nx, tipY, nz)).isAir()) {
                                    chunk.setBlockState(cursor, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 10), false);
                                    break;
                                }
                            }
                        }
                    }
                } else if (patch < -0.22) {
                    chunk.setBlockState(cursor, TUFF, false);
                }
            }
            case KarstCaves.LUSH -> {
                if (patch > -0.24 || chance < 0.12) {
                    chunk.setBlockState(cursor, step > 0 ? MOSS : (patch < 0.08 ? MOSS : ROOTS), false);
                    if (step < 0 && chance < 0.11) {
                        int length = Math.min(clearance, 2 + (int) ((bits >>> 24) & 7));
                        vines(chunk, cursor, x, edge, z, length, bits);
                    } else if (step < 0 && chance < 0.18) {
                        putIfAir(chunk, cursor.set(x, edge, z), HANGING_ROOTS);
                    } else if (step > 0 && chance < 0.26) {
                        BlockState foliage = chance < 0.045
                                ? (chance < 0.015 ? Blocks.FLOWERING_AZALEA : Blocks.AZALEA).defaultBlockState()
                                : chance < 0.11 ? Blocks.SHORT_GRASS.defaultBlockState()
                                : Blocks.MOSS_CARPET.defaultBlockState();
                        putIfAir(chunk, cursor.set(x, edge, z), foliage);
                    }
                }
            }
            case KarstCaves.CRYSTAL -> {
                if (patch > 0.26) {
                    boolean shelf = step > 0 && isReplaceableForFormation(chunk.getBlockState(cursor.set(x, support - 1, z)));
                    chunk.setBlockState(cursor.set(x, support, z), !shelf && chance < 0.78 ? AMETHYST : CALCITE, false);
                    if (chance > 0.79) {
                        var crystal = chance > 0.94 ? Blocks.AMETHYST_CLUSTER : Blocks.LARGE_AMETHYST_BUD;
                        putIfAir(chunk, cursor.set(x, edge, z), crystal.defaultBlockState()
                                .setValue(AmethystClusterBlock.FACING, facing));
                    }
                } else if (patch > 0.03) {
                    chunk.setBlockState(cursor, CALCITE, false);
                } else if (patch < -0.2) {
                    chunk.setBlockState(cursor, edge < 3 ? BASALT : TUFF, false);
                }
                if (step < 0 && chance < 0.011) {
                    putIfAir(chunk, cursor.set(x, edge, z), GLOW);
                }
            }
            case AlpinaRegions.MAGMA_CAVE -> {
                if (step > 0 && patch > 0.38 && chance < 0.35) {
                    chunk.setBlockState(cursor, MAGMA_BLOCK, false);
                } else if (patch > -0.24) {
                    chunk.setBlockState(cursor, patch > 0.18 ? OBSIDIAN : BLACKSTONE, false);
                }
            }
            case AlpinaRegions.FUNGAL_CAVE -> {
                if (patch > -0.24) {
                    chunk.setBlockState(cursor, (step > 0 ? Blocks.MYCELIUM
                            : (patch > 0.26 ? Blocks.BLUE_TERRACOTTA : Blocks.MUD)).defaultBlockState(), false);
                    if (step > 0 && chance < 0.14) {
                        var cap = chance < 0.05 ? Blocks.WARPED_FUNGUS : Blocks.BROWN_MUSHROOM;
                        putIfAir(chunk, cursor.set(x, edge, z), cap.defaultBlockState());
                    }
                }
            }
            case AlpinaRegions.ICE_CAVE -> {
                if (patch > -0.18) {
                    chunk.setBlockState(cursor, (patch > 0.35 ? Blocks.BLUE_ICE : Blocks.PACKED_ICE).defaultBlockState(), false);
                } else if (step > 0 && chance < 0.31) {
                    chunk.setBlockState(cursor, Blocks.SNOW_BLOCK.defaultBlockState(), false);
                }
            }
            case AlpinaRegions.BASALT_CAVE -> {
                if (patch > -0.29) {
                    chunk.setBlockState(cursor, patch > 0.08 ? Blocks.POLISHED_BASALT.defaultBlockState() : Blocks.BASALT.defaultBlockState(), false);
                }
            }
            default -> throw new IllegalArgumentException("Unexpected cave material " + style);
        }
    }

    private static int placeSafeDripstone(ChunkAccess chunk, BlockPos.MutableBlockPos cursor, TrialCover cover,
            CarvingMask.Mask filter, int x, int startY, int z, Direction facing, int maxLen) {
        int step = facing.getStepY();
        int actual = 0;
        for (int i = 0; i < maxLen; i++) {
            int y = startY + step * i;
            if (y <= chunk.getMinBuildHeight() + 8 || y >= chunk.getMaxBuildHeight() - 1 - 2 || !CaveDressing.canWrite(cover, filter, x, y, z)
                    || !chunk.getBlockState(cursor.set(x, y, z)).isAir()) {
                break;
            }
            actual = i + 1;
        }
        if (actual >= 1) {
            dripstone(chunk, cursor, x, startY, z, facing, actual);
        }
        return actual;
    }

    private static void dripstone(ChunkAccess chunk, BlockPos.MutableBlockPos cursor, int x, int y, int z,
            Direction facing, int length) {
        for (int i = 0; i < length; i++) {
            DripstoneThickness thickness;
            if (i == length - 1) {
                thickness = DripstoneThickness.TIP;
            } else if (i == length - 2) {
                thickness = DripstoneThickness.FRUSTUM;
            } else {
                thickness = i == 0 ? DripstoneThickness.BASE : DripstoneThickness.MIDDLE;
            }
            putIfAir(chunk, cursor.set(x, y + facing.getStepY() * i, z),
                    TIP.setValue(PointedDripstoneBlock.TIP_DIRECTION, facing).setValue(PointedDripstoneBlock.THICKNESS, thickness));
        }
    }

    private static void vines(ChunkAccess chunk, BlockPos.MutableBlockPos cursor, int x, int y, int z, int length, long bits) {
        for (int i = 0; i < length; i++) {
            boolean tip = i == length - 1;
            BlockState state = (tip ? Blocks.CAVE_VINES : Blocks.CAVE_VINES_PLANT).defaultBlockState();
            putIfAir(chunk, cursor.set(x, y - i, z), state.setValue(CaveVines.BERRIES, tip || ((bits >>> i) & 7) == 0));
        }
    }

    private static void putIfAir(ChunkAccess chunk, BlockPos pos, BlockState state) {
        if (chunk.getBlockState(pos).isAir()) {
            chunk.setBlockState(pos, state, false);
        }
    }
}
