// Added by Travelboy22 for TFC Immersive Portals (2026).
package qouteall.imm_ptl.core.compat;

import com.mojang.logging.LogUtils;
import net.neoforged.fml.loading.LoadingModList;
import org.slf4j.Logger;

import java.lang.reflect.Method;

/**
 * Simple Voice Chat plays each speaker's sound on a thread of its own. For every piece of
 * sound that arrives (one every 20 ms) that thread looks the speaker up in
 * {@code Minecraft.level}, measures the distance from the game's main camera and sets the
 * listener's place for the sound engine from that camera. A piece whose speaker it does not
 * find, or finds too far away, is dropped without a trace.
 * <p>
 * This mod puts the world behind a portal into {@code Minecraft.level} and the view's camera
 * in place of the main camera for as long as it draws a portal's view. A piece of sound that
 * arrived in that time found nobody, so a voice cut out again and again whenever a portal was
 * on screen.
 * <p>
 * {@link qouteall.imm_ptl.core.compat.mixin.voicechat.MixinVoiceChatAudioChannel} makes the
 * speaker thread ask the world the player is in.
 * {@link qouteall.imm_ptl.core.render.context_management.RealViewForOtherThreads} gives every
 * thread but the render thread the player's own camera.
 * <p>
 * Not changed: the voice server sends a spoken sound only to players in the speaker's own
 * dimension. Two players who see each other through a portal between two dimensions do not
 * hear each other; a voice group does that.
 */
public final class IPVoiceChatCompat {
    private static final Logger LOGGER = LogUtils.getLogger();

    public static final String MOD_ID = "voicechat";

    public static final String AUDIO_CHANNEL_CLASS =
        "de.maxhenkel.voicechat.voice.client.AudioChannel";
    public static final String RUN_METHOD = "run";
    public static final String WRITE_TO_SPEAKER_METHOD = "writeToSpeaker";

    /** Name of the hook method in the mixin; the check below looks for it in the patched class. */
    public static final String WORLD_HOOK_NAME = "ip_worldOfThePlayer";

    public static final boolean LOADED = isLoaded();

    private IPVoiceChatCompat() {}

    private static boolean isLoaded() {
        LoadingModList modList = LoadingModList.get();
        return modList != null && modList.getModFileById(MOD_ID) != null;
    }

    /**
     * Says in the log whether the hook is in place. It is optional, so the game still starts
     * with a later Simple Voice Chat that changed inside.
     */
    public static void initClient() {
        if (!LOADED) {
            return;
        }

        if (hasHook()) {
            LOGGER.info(
                "Simple Voice Chat is present. Its sound threads get the player's own world "
                    + "and camera while a portal view is drawn."
            );
        }
        else {
            LOGGER.warn(
                "Simple Voice Chat is present but changed inside (world hook missing). "
                    + "Voices may cut out while a portal is on screen."
            );
        }
    }

    private static boolean hasHook() {
        try {
            Class<?> clazz = Class.forName(
                AUDIO_CHANNEL_CLASS, false, IPVoiceChatCompat.class.getClassLoader()
            );
            for (Method method : clazz.getDeclaredMethods()) {
                if (method.getName().contains(WORLD_HOOK_NAME)) {
                    return true;
                }
            }
            return false;
        }
        catch (Throwable e) {
            return false;
        }
    }
}
