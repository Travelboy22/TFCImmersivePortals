// Added by Travelboy22 for TFC Immersive Portals (2026).
package qouteall.imm_ptl.core.compat.mixin.distanthorizons;

import com.mojang.blaze3d.platform.NativeImage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import qouteall.imm_ptl.core.compat.IPDistantHorizonsCompat;
import qouteall.imm_ptl.core.render.context_management.WorldRenderInfo;

/**
 * Distant Horizons hooks the end of LightTexture.updateLightTexture and copies the light texture
 * for its far terrain, filed under the world it draws far terrain for: the player's world. The
 * hook runs for every LightTexture. This mod has one per world, and the texture of another world
 * is brought up to date while that world's portal view is drawn. Its copy then replaced the
 * light of the player's world until the next frame started.
 * <p>
 * Distant Horizons draws no far terrain inside a portal view, so it has no use for that copy.
 * It is left out. Found by the Porta Amicorum session.
 */
@Pseudo
@Mixin(targets = IPDistantHorizonsCompat.RENDER_WRAPPER_CLASS, remap = false)
public class MixinDistantHorizonsRenderWrapper {
    @Inject(
        method = "updateLightmap(Lcom/mojang/blaze3d/platform/NativeImage;)V",
        at = @At("HEAD"), cancellable = true, require = 0, remap = false
    )
    private void ip_keepPlayerWorldLight(NativeImage lightPixels, CallbackInfo ci) {
        if (WorldRenderInfo.isRendering()) {
            IPDistantHorizonsCompat.noteLightKept();
            ci.cancel();
        }
    }
}
