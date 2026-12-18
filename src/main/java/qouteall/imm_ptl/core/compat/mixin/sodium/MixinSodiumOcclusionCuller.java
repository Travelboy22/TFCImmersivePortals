// Modified by Travelboy22 for TFC Immersive Portals (2026): ported to Sodium 0.8.13
// (OcclusionCuller.Visitor became RenderSectionVisitor; processQueue now reads the camera section too).
// The normal view (no portal being drawn) keeps Sodium's own cave culling choice.
package qouteall.imm_ptl.core.compat.mixin.sodium;

import net.caffeinemc.mods.sodium.client.render.chunk.RenderSection;
import net.caffeinemc.mods.sodium.client.render.chunk.lists.RenderSectionVisitor;
import net.caffeinemc.mods.sodium.client.render.chunk.occlusion.OcclusionCuller;
import net.caffeinemc.mods.sodium.client.render.viewport.Viewport;
import net.minecraft.core.SectionPos;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import qouteall.imm_ptl.core.CHelper;
import qouteall.imm_ptl.core.portal.Portal;
import qouteall.imm_ptl.core.render.context_management.PortalRendering;

@Mixin(OcclusionCuller.class)
public abstract class MixinSodiumOcclusionCuller {
    @Shadow(remap = false)
    protected abstract RenderSection getRenderSection(int x, int y, int z);
    
    @Shadow(remap = false)
    public static boolean isWithinFrustum(Viewport viewport, RenderSection section) {
        throw new RuntimeException();
    }
    
    @Unique
    private @Nullable SectionPos ip_modifiedStartPoint;
    
    // static copy for the static processQueue method (rendering is single threaded)
    @Unique
    private static @Nullable SectionPos ip_staticModifiedStartPoint;
    
    @Unique
    private static boolean ip_tolerantInitialFrustumTestFail;
    
    // update the iteration start point modification value
    @SuppressWarnings("ConstantValue")
    @ModifyVariable(
        method = "findVisible", at = @At("HEAD"), argsOnly = true, remap = false
    )
    boolean modifyUseOcclusionCulling(
        boolean originalValue,
        RenderSectionVisitor visitor, Viewport viewport, float searchDistance, boolean useOcclusionCulling, int frame
    ) {
        // TFC Immersive Portals: upstream used shouldEnableSodiumCaveCulling() here for every view.
        // It answers false when no portal is being drawn, which turned Sodium's cave culling off
        // for the normal view everywhere. Only portal views get the portal rule now.
        boolean doUseOcclusionCulling = PortalRendering.isRendering()
            ? PortalRendering.shouldEnableSodiumCaveCulling()
            : originalValue;
        
        ip_modifiedStartPoint = null;
        ip_staticModifiedStartPoint = null;
        ip_tolerantInitialFrustumTestFail = false;
        
        if (PortalRendering.isRendering()) {
            Portal portal = PortalRendering.getRenderingPortal();
            
            Vec3 cameraPos = CHelper.getCurrentCameraPos();
            ip_modifiedStartPoint = portal.getPortalShape().getModifiedVisibleSectionIterationOrigin(
                portal, cameraPos
            );
            ip_staticModifiedStartPoint = ip_modifiedStartPoint;
            if (ip_modifiedStartPoint != null) {
                doUseOcclusionCulling = false;
                
                RenderSection renderSection = getRenderSection(
                    ip_modifiedStartPoint.x(), ip_modifiedStartPoint.y(), ip_modifiedStartPoint.z()
                );
                if (renderSection != null && !isWithinFrustum(viewport, renderSection)) {
                    ip_tolerantInitialFrustumTestFail = true;
                }
            }
        }
        
        return doUseOcclusionCulling;
    }
    
    // apply start point modification
    @Redirect(
        method = "init",
        at = @At(
            value = "INVOKE",
            target = "Lnet/caffeinemc/mods/sodium/client/render/viewport/Viewport;getChunkCoord()Lnet/minecraft/core/SectionPos;",
            remap = true
        ),
        remap = false
    )
    private SectionPos redirectGetChunkCoordInInit(Viewport instance) {
        if (ip_modifiedStartPoint != null) {
            return ip_modifiedStartPoint;
        }
        
        return instance.getChunkCoord();
    }
    
    // apply start point modification
    @Redirect(
        method = "initWithinWorld",
        at = @At(
            value = "INVOKE",
            target = "Lnet/caffeinemc/mods/sodium/client/render/viewport/Viewport;getChunkCoord()Lnet/minecraft/core/SectionPos;"
        ),
        remap = false
    )
    private SectionPos redirectGetChunkCoordInInitWithinWorld(Viewport instance) {
        if (ip_modifiedStartPoint != null) {
            return ip_modifiedStartPoint;
        }
        
        return instance.getChunkCoord();
    }
    
    // Sodium 0.8: processQueue picks outward search directions from the camera section,
    // so it has to use the modified start point too when rendering through a portal
    @Redirect(
        method = "processQueue",
        at = @At(
            value = "INVOKE",
            target = "Lnet/caffeinemc/mods/sodium/client/render/viewport/Viewport;getChunkCoord()Lnet/minecraft/core/SectionPos;"
        ),
        remap = false
    )
    private static SectionPos redirectGetChunkCoordInProcessQueue(Viewport instance) {
        if (ip_staticModifiedStartPoint != null) {
            return ip_staticModifiedStartPoint;
        }
        
        return instance.getChunkCoord();
    }
    
    // when iteration start point become a position that's outside of frustum
    // make it tolerant early frustum test failures to avoid wrongly halting iteration
    @Inject(
        method = "isWithinFrustum", at = @At("RETURN"), cancellable = true,
        remap = false
    )
    private static void onIsOutsideFrustum(
        Viewport viewport, RenderSection section,
        CallbackInfoReturnable<Boolean> cir
    ) {
        if (ip_tolerantInitialFrustumTestFail) {
            boolean withinFrustum = cir.getReturnValueZ();
            if (withinFrustum) {
                // when found a section that's in frustum, frustum test become normal
                ip_tolerantInitialFrustumTestFail = false;
            }
            cir.setReturnValue(true);
        }
    }
}
