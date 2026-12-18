// Added by Travelboy22 for TFC Immersive Portals (2026).
package qouteall.imm_ptl.core.compat.mixin.immersiveoptimization;

import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import qouteall.imm_ptl.core.compat.IPImmersiveOptimizationCompat;

/**
 * Immersive Optimization rates every entity by its distance to the nearest player of the same
 * world. A player looking in through a portal counts too now, at the place their position maps
 * to on the other side. See {@link IPImmersiveOptimizationCompat}.
 */
@Pseudo
@Mixin(targets = IPImmersiveOptimizationCompat.TICK_SCHEDULER_CLASS, remap = false)
public class MixinImmersiveOptimizationTickScheduler {
    // the squared distance to the nearest player, right after it has been worked out
    @ModifyVariable(
        method = "getPriority",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/entity/Entity;getBoundingBox()Lnet/minecraft/world/phys/AABB;",
            remap = false
        ),
        ordinal = 0,
        require = 0,
        remap = false
    )
    private double ip_countPlayersLookingThroughPortals(
        double squaredDistance,
        @Local(argsOnly = true) ServerLevel level,
        @Local(argsOnly = true) Entity entity
    ) {
        return IPImmersiveOptimizationCompat.nearestViewerSquared(squaredDistance, level, entity);
    }
}
