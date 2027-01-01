package dev.terraalpina.minecraft;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import java.util.Locale;

/** Serialized in the Overworld's chunk generator, never a global setting. */
enum CaveMode {
    ALPINA, OFF, VANILLA, REDUCED;
    static final Codec<CaveMode> CODEC = Codec.STRING.comapFlatMap(id -> {
        for (CaveMode mode : values()) if (mode.name().toLowerCase(Locale.ROOT).equals(id)) return DataResult.success(mode);
        return DataResult.error(() -> "Unknown cave_mode: " + id + " (expected alpina, off, vanilla, reduced)");
    }, m -> m.name().toLowerCase(Locale.ROOT));

    /** Keep about one in four source families, identically in every destination chunk.
     * The original per-carver seed is untouched; accepted starts retain their full galleries. */
    boolean keepOrigin(long seed, int x, int z, int carverId) {
        if (this != REDUCED) return this != OFF;
        long h = seed ^ (0x632BE59BD9B4E019L * x) ^ (0x9E3779B97F4A7C15L * z) ^ (0xD6E8FEB86659FD93L * (carverId + 1L));
        h = (h ^ (h >>> 30)) * 0xBF58476D1CE4E5B9L;
        h = (h ^ (h >>> 27)) * 0x94D049BB133111EBL;
        return ((h ^ (h >>> 31)) & 3L) == 0L;
    }
}
