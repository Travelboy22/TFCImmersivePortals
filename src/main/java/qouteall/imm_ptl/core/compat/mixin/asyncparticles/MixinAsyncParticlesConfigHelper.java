// Added by Travelboy22 for TFC Immersive Portals (2026).
package qouteall.imm_ptl.core.compat.mixin.asyncparticles;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import qouteall.imm_ptl.core.compat.IPAsyncParticlesCompat;

/**
 * AsyncParticles can run the block animation tick (the random particles and sounds of blocks
 * around the player) on worker threads. This mod swaps the client's current world on the main
 * thread while it draws portals and while it animates the other worlds, so a worker would
 * create particles in the wrong world. AsyncParticles turns that mode off itself when it finds
 * Immersive Portals. It does not know this fork's mod ids, so it is turned off here.
 */
@Pseudo
@Mixin(targets = IPAsyncParticlesCompat.CONFIG_HELPER_CLASS, remap = false)
public class MixinAsyncParticlesConfigHelper {
    @Inject(method = "isAsyncAnimateTick", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private static void ip_keepAnimateTickOnMainThread(CallbackInfoReturnable<Boolean> cir) {
        IPAsyncParticlesCompat.onAnimateTickHookUsed();
        cir.setReturnValue(false);
    }
}
