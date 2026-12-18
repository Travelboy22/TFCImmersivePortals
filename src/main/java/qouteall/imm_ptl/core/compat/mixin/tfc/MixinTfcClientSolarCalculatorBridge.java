// Added by Travelboy22 for TFC Immersive Portals (2026).
package qouteall.imm_ptl.core.compat.mixin.tfc;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.LevelAccessor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import qouteall.imm_ptl.core.compat.IPTfcClientCompat;
import qouteall.imm_ptl.core.compat.IPTfcCompat;

/**
 * TerraFirmaCraft's day time on the client follows the sun, and the sun follows the latitude
 * of the place the player stands. A portal view is drawn from another place, often in another
 * world: from the Nether the overworld got the sun of the Nether's coordinates. The latitude
 * now comes from the place the view looks from. See {@link IPTfcClientCompat}.
 */
@Pseudo
@Mixin(targets = IPTfcCompat.SOLAR_BRIDGE_CLASS, remap = false)
public class MixinTfcClientSolarCalculatorBridge {
    @WrapOperation(
        method = "getDayTime",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/entity/player/Player;blockPosition()Lnet/minecraft/core/BlockPos;",
            remap = false
        ),
        require = 0, remap = false
    )
    private static BlockPos ip_sunTimeOfViewedPlace(
        Player player, Operation<BlockPos> original, LevelAccessor maybeLevel
    ) {
        BlockPos viewed = IPTfcClientCompat.sunTimePosition(maybeLevel);
        return viewed != null ? viewed : original.call(player);
    }
}
