// Modified by Travelboy22 for TFC Immersive Portals (2026): ported to Sodium 0.8.13 (testAab became testSection).
package qouteall.imm_ptl.core.compat.mixin.sodium;

import net.caffeinemc.mods.sodium.client.render.viewport.Viewport;
import net.caffeinemc.mods.sodium.client.render.viewport.frustum.Frustum;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import qouteall.imm_ptl.core.compat.sodium_compatibility.SodiumInterface;

@Mixin(value = Viewport.class, remap = false)
public class MixinSodiumViewport {
    // Sodium 0.8.13: isBoxVisible(int, int, int) tests a section through Frustum.testSection(x, y, z),
    // where (x, y, z) is the section center relative to the camera and the half size (8 blocks) is
    // folded into the frustum planes. Older Sodium called testAab with the box corners.
    @Redirect(
        method = "isBoxVisible",
        at = @At(
            value = "INVOKE",
            target = "Lnet/caffeinemc/mods/sodium/client/render/viewport/frustum/Frustum;testSection(FFF)Z"
        )
    )
    private boolean redirectTestSection(
        Frustum instance,
        float centerX, float centerY, float centerZ
    ) {
        boolean inFrustum = instance.testSection(centerX, centerY, centerZ);
        
        if (inFrustum) {
            if (SodiumInterface.frustumCuller != null) {
                boolean canDetermineInvisible =
                    SodiumInterface.frustumCuller.canDetermineInvisibleWithCameraCoord(
                        centerX - 8, centerY - 8, centerZ - 8,
                        centerX + 8, centerY + 8, centerZ + 8
                    );
                return !canDetermineInvisible;
            }
        }
        
        return inFrustum;
    }
}
