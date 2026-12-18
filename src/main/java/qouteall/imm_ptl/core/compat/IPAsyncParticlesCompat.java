// Added by Travelboy22 for TFC Immersive Portals (2026).
package qouteall.imm_ptl.core.compat;

import com.mojang.logging.LogUtils;
import net.neoforged.fml.loading.LoadingModList;
import org.slf4j.Logger;

import java.lang.reflect.Method;

/**
 * AsyncParticles has its own Immersive Portals support, but it looks for the mod ids
 * "immersive_portals" and "immersive_portals_core". This fork has other ids, so that support
 * stays off. This fork does the same three things itself:
 * <ul>
 * <li>no particles are drawn inside portal views
 * ({@link qouteall.imm_ptl.core.mixin.client.particle.MixinParticleEngine}),</li>
 * <li>GPU particles of other worlds are not drawn in the player's world
 * ({@link qouteall.imm_ptl.core.compat.mixin.asyncparticles.MixinAsyncParticlesParticleRenderer}),</li>
 * <li>block animation ticks stay on the main thread
 * ({@link qouteall.imm_ptl.core.compat.mixin.asyncparticles.MixinAsyncParticlesConfigHelper}).</li>
 * </ul>
 */
public final class IPAsyncParticlesCompat {
    private static final Logger LOGGER = LogUtils.getLogger();
    
    public static final String MOD_ID = "asyncparticles";
    
    public static final String CONFIG_HELPER_CLASS =
        "neoforge.fun.qu_an.minecraft.asyncparticles.client.config.ConfigHelper";
    public static final String PARTICLE_RENDERER_CLASS =
        "neoforge.fun.qu_an.minecraft.asyncparticles.client.core.particle.gpu_acceleration.IParticleRenderer";
    
    public static final boolean LOADED = isLoaded();
    
    private static boolean loggedParticleFilter = false;
    private static boolean loggedAnimateTick = false;
    
    private IPAsyncParticlesCompat() {}
    
    private static boolean isLoaded() {
        LoadingModList modList = LoadingModList.get();
        return modList != null && modList.getModFileById(MOD_ID) != null;
    }
    
    /**
     * Warns in the log when a later AsyncParticles no longer has the two methods that this
     * fork hooks. The hooks are optional, so the game still starts without them.
     */
    public static void initClient() {
        if (!LOADED) {
            return;
        }
        
        boolean animateTick = hasMethod(CONFIG_HELPER_CLASS, "isAsyncAnimateTick");
        boolean particleFilter = hasMethod(PARTICLE_RENDERER_CLASS, "shouldRenderParticle");
        
        if (animateTick && particleFilter) {
            LOGGER.info("AsyncParticles is present. Using this mod's own portal support for it.");
        }
        else {
            LOGGER.warn(
                "AsyncParticles is present but changed inside (animation tick hook: {}, GPU particle hook: {}). "
                    + "Particles near portals may misbehave.",
                animateTick ? "found" : "missing", particleFilter ? "found" : "missing"
            );
        }
    }
    
    private static boolean hasMethod(String className, String methodName) {
        try {
            Class<?> clazz = Class.forName(className, false, IPAsyncParticlesCompat.class.getClassLoader());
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
    
    public static void onParticleFilterUsed() {
        if (!loggedParticleFilter) {
            loggedParticleFilter = true;
            LOGGER.info("AsyncParticles GPU particles are limited to the player's world.");
        }
    }
    
    public static void onAnimateTickHookUsed() {
        if (!loggedAnimateTick) {
            loggedAnimateTick = true;
            LOGGER.info("AsyncParticles animation ticks stay on the main thread.");
        }
    }
}
