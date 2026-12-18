// Added by Travelboy22 for TFC Immersive Portals (2026).
package qouteall.imm_ptl.core.compat;

import com.mojang.logging.LogUtils;
import net.neoforged.fml.loading.LoadingModList;
import org.slf4j.Logger;

import java.lang.reflect.Method;

/**
 * More Darkness runs a full-screen "dark sight" pass right after the world is drawn, inside
 * {@link net.minecraft.client.renderer.GameRenderer#renderLevel}. This mod calls that method
 * again for every portal view, so the pass also ran in the middle of the frame. It cleared
 * the screen and put the picture back only inside the portal, so in the dark (at night, in
 * caves, in the Nether) the world around a portal turned black.
 * <p>
 * {@link qouteall.imm_ptl.core.compat.mixin.moredarkness.MixinMoreDarknessPerceptionEffects}
 * skips that pass inside portal views. More Darkness still runs it once for the whole frame.
 * {@link qouteall.imm_ptl.core.mixin.client.render.MixinPostChain} is the general guard for
 * the same mistake in any mod.
 */
public final class IPMoreDarknessCompat {
    private static final Logger LOGGER = LogUtils.getLogger();

    public static final String MOD_ID = "more_darkness";

    public static final String PERCEPTION_EFFECTS_CLASS =
        "com.payangar.moredarkness.darkness.PerceptionEffects";
    public static final String DARK_SIGHT_METHOD = "processDarkSight";

    public static final boolean LOADED = isLoaded();

    private static boolean loggedDarkSight = false;

    private IPMoreDarknessCompat() {}

    private static boolean isLoaded() {
        LoadingModList modList = LoadingModList.get();
        return modList != null && modList.getModFileById(MOD_ID) != null;
    }

    /**
     * Warns in the log when a later More Darkness no longer has the method that this fork
     * hooks. The hook is optional, so the game still starts without it.
     */
    public static void initClient() {
        if (!LOADED) {
            return;
        }

        if (hasMethod(PERCEPTION_EFFECTS_CLASS, DARK_SIGHT_METHOD)) {
            LOGGER.info("More Darkness is present. Its dark sight pass is skipped inside portal views.");
        }
        else {
            LOGGER.warn(
                "More Darkness is present but changed inside (dark sight hook missing). "
                    + "Only the general post effect guard protects portal views."
            );
        }
    }

    private static boolean hasMethod(String className, String methodName) {
        try {
            Class<?> clazz = Class.forName(className, false, IPMoreDarknessCompat.class.getClassLoader());
            for (Method method : clazz.getDeclaredMethods()) {
                if (method.getName().equals(methodName)) {
                    return true;
                }
            }
            return false;
        }
        catch (Throwable e) {
            return false;
        }
    }

    public static void onDarkSightSkipped() {
        if (!loggedDarkSight) {
            loggedDarkSight = true;
            LOGGER.info("More Darkness dark sight pass skipped inside a portal view.");
        }
    }
}
