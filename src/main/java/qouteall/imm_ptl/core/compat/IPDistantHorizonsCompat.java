// Added by Travelboy22 for TFC Immersive Portals (2026).
package qouteall.imm_ptl.core.compat;

import com.mojang.logging.LogUtils;
import net.neoforged.fml.ModList;
import org.slf4j.Logger;

import java.lang.reflect.Field;
import java.util.Arrays;

/**
 * Distant Horizons has its own Immersive Portals support: it draws no far terrain inside portal
 * views, keeps the vanilla fog there, and takes the player's position and world from the frame's
 * start instead of from whatever world a portal view has switched in. It turns that support on
 * when one of the mod ids in IImmersivePortalsAccessor.MOD_ID_ARRAY is loaded
 * ("imm_ptl_core", "immersive_portals", "immersive_portals_core"). This fork has other ids, so
 * without help the support stayed off and Distant Horizons drew into portal views.
 * <p>
 * Distant Horizons reads that array once, in its client setup. All mod constructors run before
 * any client setup, so this fork's id is put into the array from the mod constructor.
 * <p>
 * Distant Horizons also checks every frame that its hook into this mod's RenderStates has run in
 * the last 5 seconds and warns in chat when not. One long frame (a shader pack being compiled)
 * trips that check. {@link #beforeHookCheck()} keeps the warning for the case it is meant for.
 * <p>
 * Distant Horizons copies the light texture each time any LightTexture is brought up to date and
 * files the copy under the world it draws far terrain for, which is the player's world. This mod
 * has one light texture per world and brings another world's texture up to date while it draws
 * that world's portal view. The player's world then held the other world's light until the next
 * frame started, and whatever Distant Horizons drew later in the same frame used it.
 * MixinDistantHorizonsRenderWrapper leaves the copy out while a portal view is drawn.
 */
public final class IPDistantHorizonsCompat {
    private static final Logger LOGGER = LogUtils.getLogger();
    
    public static final String DH_MOD_ID = "distanthorizons";
    
    private static final String ACCESSOR_INTERFACE =
        "com.seibel.distanthorizons.core.wrapperInterfaces.modAccessor.IImmersivePortalsAccessor";
    
    public static final String PORTAL_ACCESSOR_CLASS =
        "com.seibel.distanthorizons.common.wrappers.modAccessor.AbstractImmersivePortalsAccessorCommon_neoforge";
    
    public static final String RENDER_WRAPPER_CLASS =
        "com.seibel.distanthorizons.common.wrappers.minecraft.MinecraftRenderWrapper_neoforge";
    
    // System.currentTimeMillis() of the last run of Distant Horizons' hook, -1 before the first
    private static final String HOOK_TIME_FIELD = "lastUpdatedMsTime";
    
    private static final long LONG_FRAME_MS = 1000;
    
    private static Field hookTimeField = null;
    private static boolean hookTimeFieldMissing = false;
    private static boolean longFrameNoted = false;
    private static boolean lightKeptNoted = false;
    
    // The array cannot grow, so one entry is replaced. "imm_ptl_core" is Immersive Portals' id on
    // Fabric; the NeoForge version never had it.
    private static final String UNUSED_OLD_ID = "imm_ptl_core";
    
    private IPDistantHorizonsCompat() {}
    
    public static void init(String ownModId) {
        if (!ModList.get().isLoaded(DH_MOD_ID)) {
            return;
        }
        
        try {
            Class<?> accessorInterface = Class.forName(
                ACCESSOR_INTERFACE, true, IPDistantHorizonsCompat.class.getClassLoader()
            );
            Field field = accessorInterface.getField("MOD_ID_ARRAY");
            String[] modIds = (String[]) field.get(null);
            
            if (Arrays.asList(modIds).contains(ownModId)) {
                return;
            }
            
            int index = Arrays.asList(modIds).indexOf(UNUSED_OLD_ID);
            if (index == -1) {
                index = 0;
            }
            modIds[index] = ownModId;
            
            LOGGER.info("Distant Horizons is present. Told it that {} is Immersive Portals.", ownModId);
        }
        catch (Throwable e) {
            LOGGER.warn(
                "Distant Horizons is present but its Immersive Portals support could not be turned on. "
                    + "It may draw far terrain inside portal views.", e
            );
        }
    }
    
    /**
     * Called on the render thread when a light texture copy for Distant Horizons is left out
     * because it belongs to a portal view. Says so once in the log.
     */
    public static void noteLightKept() {
        if (!lightKeptNoted) {
            lightKeptNoted = true;
            LOGGER.info(
                "Distant Horizons keeps the light of the player's world while a portal view is drawn."
            );
        }
    }
    
    /**
     * Called at the start of Distant Horizons' "has my Immersive Portals hook run lately" check,
     * on the render thread. Once the hook has run at all it is known to be applied, and it runs
     * at the start of every frame. If it then looks stale, the current frame is simply taking
     * long, so its time is brought up to date. A hook that has never run is left alone, and
     * Distant Horizons still warns about it.
     */
    public static void beforeHookCheck() {
        if (hookTimeFieldMissing) {
            return;
        }
        
        try {
            if (hookTimeField == null) {
                hookTimeField = Class.forName(
                    PORTAL_ACCESSOR_CLASS, false, IPDistantHorizonsCompat.class.getClassLoader()
                ).getField(HOOK_TIME_FIELD);
            }
            
            long lastRun = hookTimeField.getLong(null);
            if (lastRun <= 0) {
                return;
            }
            
            long now = System.currentTimeMillis();
            if (now - lastRun >= LONG_FRAME_MS) {
                hookTimeField.setLong(null, now);
                if (!longFrameNoted && now - lastRun >= 4000) {
                    longFrameNoted = true;
                    LOGGER.info(
                        "One frame took {} ms. Distant Horizons' hook into Immersive Portals does run, "
                            + "so its \"Mixin Fail\" warning is held back.",
                        now - lastRun
                    );
                }
            }
        }
        catch (Throwable e) {
            hookTimeFieldMissing = true;
            LOGGER.warn(
                "Could not read Distant Horizons' Immersive Portals hook time. Its \"Mixin Fail\" "
                    + "warning may show after a very long frame; it can be ignored then.", e
            );
        }
    }
}
