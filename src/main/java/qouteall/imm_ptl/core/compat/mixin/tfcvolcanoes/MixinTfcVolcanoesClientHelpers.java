// Added by Travelboy22 for TFC Immersive Portals (2026).
package qouteall.imm_ptl.core.compat.mixin.tfcvolcanoes;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import qouteall.imm_ptl.core.compat.IPTfcVolcanoesCompat;

import java.util.Map;
import java.util.function.Predicate;

/**
 * TFC Volcanoes searches every resource pack for ore textures each time a mineral sheet face
 * is drawn for the first time. See {@link IPTfcVolcanoesCompat}.
 */
@Pseudo
@Mixin(targets = IPTfcVolcanoesCompat.CLIENT_HELPERS_CLASS, remap = false)
public class MixinTfcVolcanoesClientHelpers {
    @Redirect(
        method = IPTfcVolcanoesCompat.MINERAL_TEXTURE_METHOD,
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/server/packs/resources/ResourceManager;listResources(Ljava/lang/String;Ljava/util/function/Predicate;)Ljava/util/Map;"
        ),
        require = 0,
        remap = false
    )
    private static Map<ResourceLocation, Resource> ip_searchOreTexturesOnce(
        ResourceManager manager, String path, Predicate<ResourceLocation> filter
    ) {
        return IPTfcVolcanoesCompat.listResources(manager, path, filter);
    }
}
