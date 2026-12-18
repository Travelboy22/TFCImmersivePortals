// Added by Travelboy22 for TFC Immersive Portals (2026).
package qouteall.imm_ptl.core.mixin.client.sync;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.entity.IEntityWithComplexSpawn;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import qouteall.imm_ptl.core.miscellaneous.TestAids;
import qouteall.imm_ptl.core.network.PacketRedirectionClient;

/**
 * NeoForge looks up the target of two of its own packets in the world the player stands in:
 * the extra spawn data of entities that implement IEntityWithComplexSpawn, and synced data
 * attachments. For an entity, block entity or chunk of another world (one seen through a portal)
 * that lookup finds nothing and the data is dropped without a word. A Create contraption that
 * never gets its spawn data removes itself on the client, so it was missing in the view through
 * a portal and stayed missing after walking through.
 * <p>
 * While a packet of another world is handled, {@code Minecraft.level} is that world. These two
 * handlers now use it then. Outside of that nothing changes.
 * <p>
 * NeoForge disconnects the player when reading spawn data fails. Before this change the data of
 * an entity in another world was never read, so a mod whose reading only works in the player's
 * world could not fail there. To keep it that way, a failure for an entity of another world is
 * logged and the entity is left without its spawn data, as it was before.
 */
@Mixin(targets = "net.neoforged.neoforge.network.handlers.ClientPayloadHandler", remap = false)
public class MixinNeoForgeClientPayloadHandler {
    @Unique
    private static final Logger ip_LOGGER = LoggerFactory.getLogger("TFC Immersive Portals");
    
    @Unique
    private static int ip_notesLeft = 30;
    
    @Redirect(
        method = {
            "handle(Lnet/neoforged/neoforge/network/payload/AdvancedAddEntityPayload;Lnet/neoforged/neoforge/network/handling/IPayloadContext;)V",
            "handle(Lnet/neoforged/neoforge/network/payload/SyncAttachmentsPayload;Lnet/neoforged/neoforge/network/handling/IPayloadContext;)V"
        },
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/entity/player/Player;level()Lnet/minecraft/world/level/Level;"
        ),
        require = 0
    )
    private static Level ip_worldOfThePacket(Player player) {
        if (PacketRedirectionClient.getIsProcessingRedirectedMessage()) {
            ClientLevel level = Minecraft.getInstance().level;
            if (level != null) {
                if (TestAids.ENABLED && level != player.level() && ip_notesLeft > 0) {
                    ip_notesLeft--;
                    ip_LOGGER.info(
                        "A NeoForge packet about {} was handled there, not in the player's {}.",
                        level.dimension().location(), player.level().dimension().location()
                    );
                }
                return level;
            }
        }
        return player.level();
    }
    
    @WrapOperation(
        method = "handle(Lnet/neoforged/neoforge/network/payload/AdvancedAddEntityPayload;Lnet/neoforged/neoforge/network/handling/IPayloadContext;)V",
        at = @At(
            value = "INVOKE",
            target = "Lnet/neoforged/neoforge/entity/IEntityWithComplexSpawn;readSpawnData(Lnet/minecraft/network/RegistryFriendlyByteBuf;)V"
        ),
        require = 0
    )
    private static void ip_readSpawnData(
        IEntityWithComplexSpawn target, RegistryFriendlyByteBuf buf, Operation<Void> original
    ) {
        LocalPlayer player = Minecraft.getInstance().player;
        boolean inAnotherWorld = PacketRedirectionClient.getIsProcessingRedirectedMessage()
            && target instanceof Entity entity
            && player != null
            && entity.level() != player.level();
        
        if (!inAnotherWorld) {
            original.call(target, buf);
            return;
        }
        
        try {
            original.call(target, buf);
        }
        catch (Throwable e) {
            Entity entity = (Entity) target;
            ip_LOGGER.warn(
                "Could not read the spawn data of {} (id {}) in {}, a world seen through a portal. "
                    + "It may look wrong or be missing there.",
                EntityType.getKey(entity.getType()), entity.getId(),
                entity.level().dimension().location(), e
            );
        }
    }
}
