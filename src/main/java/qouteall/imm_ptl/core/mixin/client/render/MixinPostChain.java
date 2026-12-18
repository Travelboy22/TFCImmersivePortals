// Added by Travelboy22 for TFC Immersive Portals (2026).
package qouteall.imm_ptl.core.mixin.client.render;

import com.mojang.blaze3d.pipeline.RenderTarget;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.client.renderer.PostPass;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import qouteall.imm_ptl.core.render.context_management.PortalRendering;

import java.util.List;

/**
 * A post effect that writes to the screen must not run while a portal view is being drawn.
 * <p>
 * A portal view is drawn in the middle of the frame, by a nested call of
 * {@link net.minecraft.client.renderer.GameRenderer#renderLevel}. A mod that runs a
 * full-screen post effect at the end of that method runs it for every portal view too.
 * {@link PostPass#process} first clears its output target. For the screen target that clear
 * ignores the stencil test, so it erases the color and the depth of everything outside the
 * portal that the frame has drawn so far. The pass then draws its result back with the
 * portal's stencil test still on, so only the portal area gets its picture back. The world
 * around the portal turns black.
 * <p>
 * The same effect still runs once for the whole frame, after the outer world is drawn.
 * Effects that only write to their own targets (the entity outline for example) are not
 * touched.
 */
@Mixin(PostChain.class)
public abstract class MixinPostChain {
    @Shadow
    @Final
    private RenderTarget screenTarget;

    @Shadow
    @Final
    private List<PostPass> passes;

    @Inject(method = "process", at = @At("HEAD"), cancellable = true)
    private void ip_noScreenEffectInsidePortalView(float partialTicks, CallbackInfo ci) {
        if (!PortalRendering.isRendering()) {
            return;
        }

        for (PostPass pass : passes) {
            if (pass.outTarget == screenTarget) {
                ci.cancel();
                return;
            }
        }
    }
}
