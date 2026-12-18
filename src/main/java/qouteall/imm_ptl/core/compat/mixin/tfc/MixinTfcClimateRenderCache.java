// Added by Travelboy22 for TFC Immersive Portals (2026).
package qouteall.imm_ptl.core.compat.mixin.tfc;

import net.minecraft.client.multiplayer.ClientLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import qouteall.imm_ptl.core.compat.IPTfcCompat;
import qouteall.imm_ptl.core.compat.sodium_compatibility.ChunkBuildLevel;

/**
 * This cache holds the climate at the player's position. The seasonal leaf colour reads the
 * hemisphere size from it, which belongs to the player's world. During a chunk build the
 * answer has to come from the world the chunk is in. See {@link IPTfcCompat}.
 */
@Pseudo
@Mixin(targets = IPTfcCompat.CLIMATE_RENDER_CACHE_CLASS, remap = false)
public class MixinTfcClimateRenderCache {
    @Inject(
        method = "getHemisphereScale",
        at = @At("HEAD"), cancellable = true, require = 0, remap = false
    )
    private void ip_hemisphereOfChunkBeingBuilt(CallbackInfoReturnable<Float> cir) {
        ClientLevel level = ChunkBuildLevel.get();
        if (level != null) {
            float scale = IPTfcCompat.hemisphereScale(level);
            if (!Float.isNaN(scale)) {
                cir.setReturnValue(scale);
            }
        }
    }
}
