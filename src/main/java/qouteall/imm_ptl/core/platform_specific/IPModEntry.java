// Modified by Travelboy22 for TFC Immersive Portals (2026): own mod id, TerraFirmaCraft climate support,
// mod info check started after the config is read.
package qouteall.imm_ptl.core.platform_specific;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLDedicatedServerSetupEvent;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.registries.RegisterEvent;
import qouteall.imm_ptl.core.IPModMain;
import qouteall.imm_ptl.core.commands.AxisArgumentType;
import qouteall.imm_ptl.core.commands.SubCommandArgumentType;
import qouteall.imm_ptl.core.commands.TimingFunctionArgumentType;
import qouteall.imm_ptl.core.compat.GravityChangerInterface;
import qouteall.q_misc_util.Helper;

@Mod(IPModEntry.MODID)
public class IPModEntry {

    public static final String MODID = "tfcimmersiveportals";

    public IPModEntry(IEventBus modEventBus) {
        modEventBus.addListener(RegisterEvent.class, registerEvent ->
                registerEvent.register(BuiltInRegistries.ENTITY_TYPE.key(), IPModMain::registerEntityTypesForge));
        modEventBus.addListener(RegisterEvent.class, registerEvent ->
                registerEvent.register(BuiltInRegistries.BLOCK. key(), IPModMain::registerBlocksForge));
        modEventBus.addListener(EntityRenderersEvent.RegisterRenderers.class, IPModEntryClient::initPortalRenderers);
        modEventBus.addListener(FMLDedicatedServerSetupEvent.class, event -> new IPModEntryDedicatedServer().onInitializeServer());

        if (FMLEnvironment.dist.isClient()) {
            new IPModEntryClient().onInitializeClient(modEventBus);
        }

        onInitialize(modEventBus);

        // TFC Immersive Portals: the mod info check asks the config whether it may use the
        // internet, and onInitialize has only now read the config. Upstream started the check
        // from the client entry point above, where every setting still had its default.
        if (FMLEnvironment.dist.isClient()) {
            qouteall.imm_ptl.core.compat.IPModInfoChecking.initClient();
        }

        SubCommandArgumentType.init(modEventBus);
        TimingFunctionArgumentType.init(modEventBus);
        AxisArgumentType.init(modEventBus);
    }

    public void onInitialize(IEventBus eventBus) {
        IPModMain.init(eventBus);
        RequiemCompat.init();
        
        // TFC Immersive Portals: TerraFirmaCraft keeps its climate per world
        qouteall.imm_ptl.core.compat.IPTfcCompat.init();
        
        // TFC Immersive Portals: Immersive Optimization slows everything behind a portal
        qouteall.imm_ptl.core.compat.IPImmersiveOptimizationCompat.init();
        
        // TFC Immersive Portals: test aid, off unless asked for on the command line
        qouteall.imm_ptl.core.miscellaneous.SlowTickRecorder.init();

// @Nick1st Neo moved
//        IPModMain.registerEntityTypes(
//            (id, entityType) -> Registry.register(BuiltInRegistries.ENTITY_TYPE, id, entityType)
//        );
//
//        IPModMain.registerBlocks((id, obj) -> Registry.register(BuiltInRegistries.BLOCK, id, obj));
        
        if (ModList.get().isLoaded("dimthread")) {
            O_O.isDimensionalThreadingPresent = true;
            Helper.log("Dimensional Threading is present");
        }
        else {
            Helper.log("Dimensional Threading is not present");
        }
        
        if (ModList.get().isLoaded("gravity_changer_q")) {
            GravityChangerInterface.invoker = new GravityChangerInterface.OnGravityChangerPresent();
            Helper.log("Gravity API is present");
        }
        else {
            Helper.log("Gravity API is not present");
        }
        
    }
    
}
