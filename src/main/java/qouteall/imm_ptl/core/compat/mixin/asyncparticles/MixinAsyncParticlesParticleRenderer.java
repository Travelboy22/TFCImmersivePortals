// Added by Travelboy22 for TFC Immersive Portals (2026).
package qouteall.imm_ptl.core.compat.mixin.asyncparticles;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import qouteall.imm_ptl.core.compat.IPAsyncParticlesCompat;
import qouteall.imm_ptl.core.mixin.client.particle.IEParticle;

/**
 * The particle engine holds the particles of every loaded world. AsyncParticles' GPU particle
 * path draws all of them with the player's camera, so a particle of the world behind a portal
 * would show up in the player's world at the same coordinates. AsyncParticles filters them out
 * itself when it finds Immersive Portals (its ImmersivePortalsCompat). It does not know this
 * fork's mod ids, so the same filter is added here.
 */
@Pseudo
@Mixin(targets = IPAsyncParticlesCompat.PARTICLE_RENDERER_CLASS, remap = false)
public interface MixinAsyncParticlesParticleRenderer {
    @Inject(method = "shouldRenderParticle", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private static void ip_onlyParticlesOfPlayerWorld(
        @Coerce Object gpuParticle, Vec3 camPos, CallbackInfoReturnable<Boolean> cir
    ) {
        IPAsyncParticlesCompat.onParticleFilterUsed();
        
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            return;
        }
        
        if (gpuParticle instanceof IEParticle particle && particle.portal_getWorld() != player.level()) {
            cir.setReturnValue(false);
        }
    }
}
