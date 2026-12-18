// Added by Travelboy22 for TFC Immersive Portals (2026).
package qouteall.imm_ptl.core.compat.mixin.moredarkness;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import qouteall.imm_ptl.core.compat.IPMoreDarknessCompat;
import qouteall.imm_ptl.core.render.context_management.PortalRendering;

/**
 * Skips More Darkness's dark sight pass while a portal view is being drawn.
 * See {@link IPMoreDarknessCompat}.
 */
@Pseudo
@Mixin(targets = IPMoreDarknessCompat.PERCEPTION_EFFECTS_CLASS, remap = false)
public class MixinMoreDarknessPerceptionEffects {
    @Inject(
        method = IPMoreDarknessCompat.DARK_SIGHT_METHOD,
        at = @At("HEAD"), cancellable = true, require = 0, remap = false
    )
    private static void ip_noDarkSightInsidePortalView(CallbackInfo ci) {
        if (PortalRendering.isRendering()) {
            IPMoreDarknessCompat.onDarkSightSkipped();
            ci.cancel();
        }
    }
}
