// Modified by Travelboy22 for TFC Immersive Portals (2026): AsyncParticles, More Darkness, TFC Volcanoes, TerraFirmaCraft, Distant Horizons, Immersive Optimization, Vivecraft and Simple Voice Chat mixins.
package qouteall.imm_ptl.core.compat;

import net.neoforged.fml.loading.LoadingModList;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.util.List;
import java.util.Set;

public class IPCompatMixinPlugin implements IMixinConfigPlugin {
    @Override
    public void onLoad(String mixinPackage) {
    
    }
    
    @Override
    public String getRefMapperConfig() {
        return null;
    }
    
    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {


        LoadingModList modList = LoadingModList.get();
        // TFC Immersive Portals: this fork's own AsyncParticles support
        if (mixinClassName.contains("AsyncParticles")) {
            return modList.getModFileById(IPAsyncParticlesCompat.MOD_ID) != null;
        }
        
        // TFC Immersive Portals: More Darkness's dark sight pass must not run in portal views
        if (mixinClassName.contains("MoreDarkness")) {
            return modList.getModFileById(IPMoreDarknessCompat.MOD_ID) != null;
        }
        
        // TFC Immersive Portals: TFC Volcanoes searches all resource packs while drawing
        if (mixinClassName.contains("TfcVolcanoes")) {
            return modList.getModFileById(IPTfcVolcanoesCompat.MOD_ID) != null;
        }
        
        // TFC Immersive Portals: TerraFirmaCraft colours plants from the climate of one world
        if (mixinClassName.contains("MixinTfc")) {
            return modList.getModFileById(IPTfcCompat.MOD_ID) != null;
        }
        
        // TFC Immersive Portals: Immersive Optimization slows everything behind a portal
        if (mixinClassName.contains("ImmersiveOptimization")) {
            return modList.getModFileById(IPImmersiveOptimizationCompat.MOD_ID) != null;
        }
        
        // TFC Immersive Portals: Distant Horizons' hook check trips on one long frame
        if (mixinClassName.contains("DistantHorizons")) {
            return modList.getModFileById(IPDistantHorizonsCompat.DH_MOD_ID) != null;
        }
        
        // TFC Immersive Portals: Vivecraft looks for Immersive Portals by its original mod id
        if (mixinClassName.contains("Vivecraft")) {
            return modList.getModFileById(IPVivecraftCompat.MOD_ID) != null;
        }
        
        // TFC Immersive Portals: Simple Voice Chat looks speakers up in whatever world is current
        if (mixinClassName.contains("VoiceChat")) {
            return modList.getModFileById(IPVoiceChatCompat.MOD_ID) != null;
        }
        
        if (mixinClassName.contains("IrisSodium")) {
            boolean sodiumLoaded = modList.getModFileById("embeddium") != null || modList.getModFileById("sodium") != null;
            boolean irisLoaded = modList.getModFileById("iris") != null;
            return sodiumLoaded && irisLoaded;
        }
        
        if (mixinClassName.contains("Iris")) {
            boolean irisLoaded = modList.getModFileById("iris") != null;
            return irisLoaded;
        }
        
        if (mixinClassName.contains("Sodium")) {
            boolean sodiumLoaded = modList.getModFileById("embeddium") != null || modList.getModFileById("sodium") != null;
            return sodiumLoaded;
        }
        
        if (mixinClassName.contains("Flywheel")) {
            boolean flywheelLoaded =  modList.getModFileById("flywheel") != null;
            return flywheelLoaded;
        }
        
        if (mixinClassName.contains("CardinalComp")) {
            boolean cardinalCompLoaded = modList.getModFileById("cardinal-components-base") != null;
            return cardinalCompLoaded;
        }
        
        return false;
    }
    
    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {
    
    }
    
    @Override
    public List<String> getMixins() {
        return null;
    }
    
    @Override
    public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
    
    }
    
    @Override
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
    
    }
}
