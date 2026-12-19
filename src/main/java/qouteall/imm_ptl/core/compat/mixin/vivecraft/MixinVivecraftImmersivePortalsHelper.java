// Added by Travelboy22 for TFC Immersive Portals (2026).
package qouteall.imm_ptl.core.compat.mixin.vivecraft;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import qouteall.imm_ptl.core.compat.IPVivecraftCompat;

/**
 * Vivecraft asks whether a mod with the id {@code immersive_portals} is loaded before it uses
 * its own Immersive Portals support. This fork has another id, so the answer is given here.
 * See {@link IPVivecraftCompat}.
 */
@Pseudo
@Mixin(targets = IPVivecraftCompat.HELPER_CLASS, remap = false)
public class MixinVivecraftImmersivePortalsHelper {
    @Inject(
        method = IPVivecraftCompat.IS_LOADED_METHOD,
        at = @At("HEAD"), cancellable = true, require = 0, remap = false
    )
    private static void ip_vivecraftFindsThisFork(CallbackInfoReturnable<Boolean> cir) {
        cir.setReturnValue(true);
    }
}
