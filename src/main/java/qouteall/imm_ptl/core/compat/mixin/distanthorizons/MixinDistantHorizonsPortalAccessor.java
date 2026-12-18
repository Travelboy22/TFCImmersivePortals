// Added by Travelboy22 for TFC Immersive Portals (2026).
package qouteall.imm_ptl.core.compat.mixin.distanthorizons;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import qouteall.imm_ptl.core.compat.IPDistantHorizonsCompat;

/**
 * Distant Horizons warns in chat ("Immersive Portals Mixin Fail") when its hook into
 * RenderStates.updatePreRenderInfo has not run for 5 seconds. That hook runs at the start of
 * every frame and the check runs later in the same frame, so one frame that takes longer than
 * 5 seconds (a shader pack being compiled) raises the warning although nothing is wrong.
 * <p>
 * The warning is kept for what it is meant for: the hook never having run at all.
 */
@Pseudo
@Mixin(targets = IPDistantHorizonsCompat.PORTAL_ACCESSOR_CLASS, remap = false)
public class MixinDistantHorizonsPortalAccessor {
    @Inject(method = "logWarningIfMixinNotRunRecently", at = @At("HEAD"), require = 0, remap = false)
    private void ip_noWarningAfterOneLongFrame(CallbackInfo ci) {
        IPDistantHorizonsCompat.beforeHookCheck();
    }
}
