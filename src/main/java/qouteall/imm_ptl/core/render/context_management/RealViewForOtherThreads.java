// Added by Travelboy22 for TFC Immersive Portals (2026).
package qouteall.imm_ptl.core.render.context_management;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import org.jetbrains.annotations.Nullable;
import qouteall.imm_ptl.core.miscellaneous.TestAids;

import java.util.concurrent.atomic.LongAdder;

/**
 * What code on other threads gets while the render thread draws a portal's view.
 * <p>
 * For as long as a portal's view is drawn, {@link qouteall.imm_ptl.core.render.MyGameRenderer}
 * puts the view's camera in place of the game's main camera and the world behind the portal
 * into {@code Minecraft.level}. Packets for another world are also handled with that world in
 * {@code Minecraft.level}. Code on the render thread needs exactly that. Code on another thread
 * asks at an arbitrary moment and means the player: with the view's camera it measures
 * distances from a place the player is not at, and in the view's world it does not find who
 * stands next to the player.
 * <p>
 * The camera part is general: {@code GameRenderer.getMainCamera()} hands the player's camera to
 * every thread but the render thread
 * ({@link qouteall.imm_ptl.core.mixin.client.render.MixinGameRenderer}). {@code Minecraft.level}
 * is a field, so the world part has to be put into each reader; see
 * {@link qouteall.imm_ptl.core.compat.IPVoiceChatCompat}.
 * <p>
 * The same holds for the short step on every tick in which particles are made at the far side
 * of a nearby portal: a camera of its own is the main camera for that step
 * ({@code ClientWorldLoader.tickRemoteWorldRandomTicksClient}), and the player's own camera
 * is never moved away from the player.
 */
public final class RealViewForOtherThreads {
    /**
     * The game's own main camera, noted at the start of every frame, when no view is being
     * drawn. It is one object for the whole run of the game.
     */
    @Nullable
    private static volatile Camera playerCamera;

    private static final LongAdder cameraCorrections = new LongAdder();
    private static final LongAdder worldCorrections = new LongAdder();
    private static volatile long lastReportNanos;

    private RealViewForOtherThreads() {}

    /** Render thread, start of a frame. */
    public static void setPlayerCamera(Camera camera) {
        if (playerCamera != camera) {
            playerCamera = camera;
        }
    }

    /**
     * For {@code GameRenderer.getMainCamera()}.
     *
     * @param current the camera in the field right now, a portal view's while one is drawn
     */
    public static Camera mainCameraFor(Camera current) {
        Camera real = playerCamera;
        if (real != null && real != current && !RenderSystem.isOnRenderThread()) {
            cameraCorrections.increment();
            report();
            return real;
        }
        return current;
    }

    /**
     * The world the player is in, whatever {@code Minecraft.level} holds at this moment.
     * Null exactly when {@code Minecraft.level} is null, so a reader's own "not in a world"
     * check keeps its meaning.
     */
    @Nullable
    public static ClientLevel worldOfThePlayer(Minecraft minecraft) {
        ClientLevel current = minecraft.level;
        LocalPlayer player = minecraft.player;
        if (current == null || player == null) {
            return current;
        }
        if (player.level() instanceof ClientLevel own && own != current) {
            worldCorrections.increment();
            report();
            return own;
        }
        return current;
    }

    public static long cameraCorrections() {
        return cameraCorrections.sum();
    }

    public static long worldCorrections() {
        return worldCorrections.sum();
    }

    /** Test aid: at most one line every five seconds, and only while something happens. */
    private static void report() {
        if (!TestAids.ENABLED) {
            return;
        }
        long now = System.nanoTime();
        if (now - lastReportNanos < 5_000_000_000L) {
            return;
        }
        lastReportNanos = now;
        TestAids.LOGGER.info(
            "Other threads met a portal view: world asked {} times, camera asked {} times so far",
            worldCorrections.sum(), cameraCorrections.sum()
        );
    }
}
