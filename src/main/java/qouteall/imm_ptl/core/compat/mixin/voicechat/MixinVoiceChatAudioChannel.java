// Added by Travelboy22 for TFC Immersive Portals (2026).
package qouteall.imm_ptl.core.compat.mixin.voicechat;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import qouteall.imm_ptl.core.compat.IPVoiceChatCompat;
import qouteall.imm_ptl.core.render.context_management.RealViewForOtherThreads;

/**
 * A speaker's sound thread asks the world the player is in, not whatever world is in
 * {@code Minecraft.level} at that moment. See {@link IPVoiceChatCompat}.
 */
@Pseudo
@Mixin(targets = IPVoiceChatCompat.AUDIO_CHANNEL_CLASS, remap = false)
public class MixinVoiceChatAudioChannel {
    @Redirect(
        method = {IPVoiceChatCompat.RUN_METHOD, IPVoiceChatCompat.WRITE_TO_SPEAKER_METHOD},
        at = @At(
            value = "FIELD",
            target = "Lnet/minecraft/client/Minecraft;level:Lnet/minecraft/client/multiplayer/ClientLevel;",
            opcode = Opcodes.GETFIELD,
            remap = false
        ),
        require = 0, remap = false
    )
    private ClientLevel ip_worldOfThePlayer(Minecraft minecraft) {
        return RealViewForOtherThreads.worldOfThePlayer(minecraft);
    }
}
