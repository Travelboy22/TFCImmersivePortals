// Added by Travelboy22 for TFC Immersive Portals (2026).
package qouteall.imm_ptl.core.compat.mixin.tfc;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import qouteall.imm_ptl.core.compat.IPTfcCompat;
import qouteall.imm_ptl.core.compat.sodium_compatibility.ChunkBuildLevel;

/**
 * TerraFirmaCraft colours leaves, grass and water from the climate of "the client's world".
 * During a chunk build that must be the world the chunk is in, which is not always the
 * world the player stands in. See {@link IPTfcCompat}.
 */
@Pseudo
@Mixin(targets = IPTfcCompat.CLIENT_HELPERS_CLASS, remap = false)
public class MixinTfcClientHelpers {
    @Inject(
        method = "getLevel",
        at = @At("HEAD"), cancellable = true, require = 0, remap = false
    )
    private static void ip_levelOfChunkBeingBuilt(CallbackInfoReturnable<Level> cir) {
        ClientLevel level = ChunkBuildLevel.get();
        if (level != null) {
            cir.setReturnValue(level);
        }
    }
}
