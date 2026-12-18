// Added by Travelboy22 for TFC Immersive Portals (2026).
package qouteall.imm_ptl.core.compat;

import com.mojang.logging.LogUtils;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.loading.LoadingModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Immersive Optimization ticks an entity less often the farther it is from the nearest player
 * of its own world. A world without players gets the slowest rate for everything: one tick in
 * twenty. With see-through portals that is the world behind the portal, so everything seen
 * through a portal moved at a twentieth of its speed. Falling blocks hung in the air for
 * 20 seconds and animals crawled.
 * <p>
 * A player who looks through a portal is, in effect, also standing on the other side: at the
 * place their own position maps to through the portal. This class keeps those places, and
 * {@link qouteall.imm_ptl.core.compat.mixin.immersiveoptimization.MixinImmersiveOptimizationTickScheduler}
 * lets Immersive Optimization count them as players when it measures the distance. Its own
 * rules then apply unchanged: full speed nearby, slower farther away.
 * <p>
 * The places are written on the server thread, when the chunks a player can see are worked
 * out, and read on Immersive Optimization's worker thread.
 */
public final class IPImmersiveOptimizationCompat {
    private static final Logger LOGGER = LogUtils.getLogger();
    
    public static final String MOD_ID = "immersive_optimization";
    
    public static final String TICK_SCHEDULER_CLASS = "net.conczin.immersive_optimization.TickScheduler";
    
    public static final boolean LOADED = isLoaded();
    
    /** Where a player stands when their position is carried through a portal. */
    public record Viewpoint(ResourceKey<Level> dimension, double x, double y, double z) {}
    
    private static final Map<UUID, List<Viewpoint>> VIEWPOINTS = new ConcurrentHashMap<>();
    
    /** The world whose entities Immersive Optimization's worker is looking at right now. */
    private static volatile @Nullable ResourceKey<Level> evaluatedDimension = null;
    
    private static boolean loggedFirstUse = false;
    
    private IPImmersiveOptimizationCompat() {}
    
    private static boolean isLoaded() {
        LoadingModList modList = LoadingModList.get();
        return modList != null && modList.getModFileById(MOD_ID) != null;
    }
    
    public static void init() {
        if (!LOADED) {
            return;
        }
        
        NeoForge.EVENT_BUS.addListener(
            PlayerEvent.PlayerLoggedOutEvent.class,
            event -> VIEWPOINTS.remove(event.getEntity().getUUID())
        );
        NeoForge.EVENT_BUS.addListener(ServerStoppedEvent.class, event -> VIEWPOINTS.clear());
        
        LOGGER.info(
            "Immersive Optimization is present. Entities seen through a portal keep their normal tick rate."
        );
    }
    
    /**
     * A list to collect one player's viewpoints into, or null when nobody needs them.
     */
    public static @Nullable List<Viewpoint> newViewpointList() {
        return LOADED ? new ArrayList<>(4) : null;
    }
    
    public static void addViewpoint(@Nullable List<Viewpoint> list, ResourceKey<Level> dimension, Vec3 pos) {
        if (list != null) {
            list.add(new Viewpoint(dimension, pos.x, pos.y, pos.z));
        }
    }
    
    /** Called on the server thread. */
    public static void setViewpoints(ServerPlayer player, @Nullable List<Viewpoint> list) {
        if (list == null) {
            return;
        }
        if (list.isEmpty()) {
            VIEWPOINTS.remove(player.getUUID());
        }
        else {
            VIEWPOINTS.put(player.getUUID(), List.copyOf(list));
        }
    }
    
    /**
     * Called on Immersive Optimization's worker thread, for every entity it rates.
     *
     * @param squaredDistance the squared distance to the nearest player of the entity's world
     * @return that, or the squared distance to the nearest player looking in through a portal
     * when that is less
     */
    public static double nearestViewerSquared(double squaredDistance, Level level, Entity entity) {
        ResourceKey<Level> dimension = level.dimension();
        evaluatedDimension = dimension;
        
        if (VIEWPOINTS.isEmpty()) {
            return squaredDistance;
        }
        
        double result = squaredDistance;
        for (List<Viewpoint> viewpoints : VIEWPOINTS.values()) {
            for (Viewpoint viewpoint : viewpoints) {
                if (viewpoint.dimension() == dimension) {
                    double d = entity.distanceToSqr(viewpoint.x(), viewpoint.y(), viewpoint.z());
                    if (d < result) {
                        result = d;
                    }
                }
            }
        }
        
        if (result < squaredDistance && !loggedFirstUse) {
            loggedFirstUse = true;
            LOGGER.info(
                "Immersive Optimization now counts a player looking into {} through a portal.",
                dimension.location()
            );
        }
        
        return result;
    }
    
    /** The world Immersive Optimization's worker last rated an entity of, or null. */
    public static @Nullable ResourceKey<Level> getEvaluatedDimension() {
        return evaluatedDimension;
    }
}
