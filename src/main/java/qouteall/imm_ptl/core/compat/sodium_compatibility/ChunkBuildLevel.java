// Added by Travelboy22 for TFC Immersive Portals (2026).
package qouteall.imm_ptl.core.compat.sodium_compatibility;

import net.minecraft.client.multiplayer.ClientLevel;
import org.jetbrains.annotations.Nullable;

/**
 * The world whose chunk section is being built on the current thread, or null when the
 * thread is not building one.
 * <p>
 * With portals the client holds several worlds at once and each has its own chunk builder,
 * while {@code Minecraft.level} is one field that this mod swaps on the render thread for
 * every portal view. Code that runs inside a chunk build and reads {@code Minecraft.level}
 * to learn "which world is this block in" therefore gets the wrong world for chunks behind a
 * portal, and at random moments for the player's own chunks too. This gives such code the
 * right answer.
 * <p>
 * {@link qouteall.imm_ptl.core.compat.mixin.sodium.MixinSodiumChunkJobTyped} sets it.
 */
public final class ChunkBuildLevel {
    private static final ThreadLocal<ClientLevel> CURRENT = new ThreadLocal<>();

    private ChunkBuildLevel() {}

    @Nullable
    public static ClientLevel get() {
        return CURRENT.get();
    }

    /** @return what was set before, to hand to {@link #exit} */
    @Nullable
    public static ClientLevel enter(@Nullable ClientLevel level) {
        ClientLevel previous = CURRENT.get();
        set(level);
        return previous;
    }

    public static void exit(@Nullable ClientLevel previous) {
        set(previous);
    }

    private static void set(@Nullable ClientLevel level) {
        if (level == null) {
            CURRENT.remove();
        }
        else {
            CURRENT.set(level);
        }
    }
}
