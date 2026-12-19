// Added by Travelboy22 for TFC Immersive Portals (2026).
package qouteall.imm_ptl.core.compat;

import com.mojang.logging.LogUtils;
import net.neoforged.fml.loading.LoadingModList;
import org.slf4j.Logger;

/**
 * Vivecraft (VR) has its own support for Immersive Portals. While a portal view is drawn it
 * leaves out its eye stencil, its first-person body handling and its extra pick of the block
 * the player looks at. It switches that support on only when a mod with the id
 * {@code immersive_portals} is loaded. This fork has its own mod id, so the support stayed off.
 * <p>
 * {@link qouteall.imm_ptl.core.compat.mixin.vivecraft.MixinVivecraftImmersivePortalsHelper}
 * makes Vivecraft's check answer yes. What Vivecraft then calls
 * ({@code PortalRendering.isRendering()} and {@code IPGlobal.renderYourselfInPortal}) has the
 * same names in this fork as in Immersive Portals.
 * <p>
 * Not tested in VR. With VR off nothing changes: every place in Vivecraft 1.3.19 that asks
 * the check also needs a VR render pass before the answer counts.
 */
public final class IPVivecraftCompat {
    private static final Logger LOGGER = LogUtils.getLogger();

    public static final String MOD_ID = "vivecraft";

    public static final String HELPER_CLASS =
        "org.vivecraft.mod_compat_vr.immersiveportals.ImmersivePortalsHelper";
    public static final String IS_LOADED_METHOD = "isLoaded";

    public static final boolean LOADED = isLoaded();

    private IPVivecraftCompat() {}

    private static boolean isLoaded() {
        LoadingModList modList = LoadingModList.get();
        return modList != null && modList.getModFileById(MOD_ID) != null;
    }

    /**
     * Says in the log whether Vivecraft now finds this mod. The hook is optional, so the game
     * still starts when a later Vivecraft no longer has the check.
     */
    public static void initClient() {
        if (!LOADED) {
            return;
        }

        if (vivecraftFindsThisMod()) {
            LOGGER.info(
                "Vivecraft is present. Its own Immersive Portals support is switched on (not tested in VR)."
            );
        }
        else {
            LOGGER.warn(
                "Vivecraft is present but changed inside (Immersive Portals check not found). "
                    + "Its own portal support stays off. This only matters in VR."
            );
        }
    }

    /** Asks Vivecraft's own check, the one that its renderer asks. */
    private static boolean vivecraftFindsThisMod() {
        try {
            Class<?> helper = Class.forName(HELPER_CLASS, true, IPVivecraftCompat.class.getClassLoader());
            Object answer = helper.getMethod(IS_LOADED_METHOD).invoke(null);
            return Boolean.TRUE.equals(answer);
        }
        catch (Throwable e) {
            return false;
        }
    }
}
