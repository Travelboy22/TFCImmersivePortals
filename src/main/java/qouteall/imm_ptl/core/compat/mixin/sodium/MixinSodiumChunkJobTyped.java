// Added by Travelboy22 for TFC Immersive Portals (2026).
package qouteall.imm_ptl.core.compat.mixin.sodium;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.caffeinemc.mods.sodium.client.render.chunk.compile.BuilderTaskOutput;
import net.caffeinemc.mods.sodium.client.render.chunk.compile.ChunkBuildContext;
import net.caffeinemc.mods.sodium.client.render.chunk.compile.executor.ChunkJobTyped;
import net.caffeinemc.mods.sodium.client.render.chunk.compile.tasks.ChunkBuilderTask;
import net.caffeinemc.mods.sodium.client.util.task.CancellationToken;
import net.minecraft.client.multiplayer.ClientLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import qouteall.imm_ptl.core.compat.sodium_compatibility.ChunkBuildLevel;

/**
 * Tells the rest of the game which world a chunk build belongs to while it runs.
 * See {@link ChunkBuildLevel}. A build runs on a worker thread of that world's chunk builder,
 * or on the render thread when the renderer takes an urgent build over.
 */
@Mixin(value = ChunkJobTyped.class, remap = false)
public class MixinSodiumChunkJobTyped {
    @WrapOperation(
        method = "execute",
        at = @At(
            value = "INVOKE",
            target = "Lnet/caffeinemc/mods/sodium/client/render/chunk/compile/tasks/ChunkBuilderTask;execute(Lnet/caffeinemc/mods/sodium/client/render/chunk/compile/ChunkBuildContext;Lnet/caffeinemc/mods/sodium/client/util/task/CancellationToken;)Lnet/caffeinemc/mods/sodium/client/render/chunk/compile/BuilderTaskOutput;"
        ),
        require = 0
    )
    private BuilderTaskOutput ip_rememberLevelOfBuild(
        ChunkBuilderTask<?> task, ChunkBuildContext context, CancellationToken token,
        Operation<BuilderTaskOutput> original
    ) {
        ClientLevel level = ((IESodiumLevelSlice) (Object) context.cache.getWorldSlice()).ip_getLevel();
        ClientLevel previous = ChunkBuildLevel.enter(level);
        try {
            return original.call(task, context, token);
        }
        finally {
            ChunkBuildLevel.exit(previous);
        }
    }
}
