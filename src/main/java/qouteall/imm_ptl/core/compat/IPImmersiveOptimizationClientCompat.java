// Added by Travelboy22 for TFC Immersive Portals (2026).
package qouteall.imm_ptl.core.compat;

import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;

/**
 * In a singleplayer world Immersive Optimization also ticks an entity less often when it is
 * not on screen. For "on screen" it keeps hold of the first world renderer it sees and asks
 * that one's view from then on. This mod has one world renderer per world and swaps them when
 * the player walks through a portal, so after the first crossing Immersive Optimization asked
 * the renderer of the world the player had left. Everything in the new world counted as off
 * screen and creatures in plain view more than 26 blocks away moved at half speed or less.
 * Its question also ran on its own thread while the render thread was halfway through setting
 * a view up, which threw an error now and then.
 * <p>
 * This class gives Immersive Optimization an "on screen" answer that follows the player: the
 * view of the world the player is in, as it was at the start of the current frame. For an
 * entity of any other world the answer is "on screen", which changes nothing for it.
 * <p>
 * Client only.
 */
public final class IPImmersiveOptimizationClientCompat {
    private static final Logger LOGGER = LogUtils.getLogger();
    
    private static final String FRUSTUM_PROXY_CLASS =
        IPImmersiveOptimizationCompat.TICK_SCHEDULER_CLASS + "$FrustumProxy";
    
    private record MainView(Frustum frustum, ResourceKey<Level> dimension) {}
    
    // written on the render thread, read on Immersive Optimization's worker thread
    private static volatile @Nullable MainView mainView = null;
    
    private static boolean failed = false;
    private static Field instanceField = null;
    private static Field frustumField = null;
    private static Object proxy = null;
    
    private IPImmersiveOptimizationClientCompat() {}
    
    /**
     * Called on the render thread when the view of the player's own world has been set up for
     * this frame. The frustum object is not changed afterwards: the game makes a new one for
     * every view.
     */
    public static void onMainViewFrustum(Frustum frustum) {
        if (failed) {
            return;
        }
        
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        
        MainView old = mainView;
        if (old == null || old.frustum() != frustum) {
            mainView = new MainView(frustum, level.dimension());
        }
        
        try {
            if (proxy == null) {
                ClassLoader loader = IPImmersiveOptimizationClientCompat.class.getClassLoader();
                Class<?> scheduler = Class.forName(
                    IPImmersiveOptimizationCompat.TICK_SCHEDULER_CLASS, false, loader
                );
                Class<?> proxyInterface = Class.forName(FRUSTUM_PROXY_CLASS, false, loader);
                instanceField = scheduler.getField("INSTANCE");
                frustumField = scheduler.getField("frustum");
                
                InvocationHandler handler = (self, method, args) -> switch (method.getName()) {
                    case "isVisible" -> isOnScreen((AABB) args[0]);
                    case "equals" -> self == args[0];
                    case "hashCode" -> System.identityHashCode(self);
                    default -> "TFC Immersive Portals view for Immersive Optimization";
                };
                proxy = Proxy.newProxyInstance(
                    proxyInterface.getClassLoader(), new Class<?>[]{proxyInterface}, handler
                );
                
                LOGGER.info("Immersive Optimization's on-screen test now follows the player through portals.");
            }
            
            // Immersive Optimization puts its own answer back when a world starts.
            Object scheduler = instanceField.get(null);
            if (scheduler != null && frustumField.get(scheduler) != proxy) {
                frustumField.set(scheduler, proxy);
            }
        }
        catch (Throwable e) {
            failed = true;
            LOGGER.warn(
                "Immersive Optimization changed inside. After walking through a portal, "
                    + "creatures at a distance may move slowly.", e
            );
        }
    }
    
    private static boolean isOnScreen(AABB box) {
        MainView view = mainView;
        if (view == null) {
            return true;
        }
        
        ResourceKey<Level> evaluated = IPImmersiveOptimizationCompat.getEvaluatedDimension();
        if (evaluated != null && evaluated != view.dimension()) {
            return true;
        }
        
        // the same margin Immersive Optimization uses
        return view.frustum().isVisible(box.inflate(1.0));
    }
}
