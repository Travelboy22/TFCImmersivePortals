// Modified by Travelboy22 for TFC Immersive Portals (2026): a new world's light texture is filled in before its first frame.
package qouteall.imm_ptl.core.render.context_management;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.world.level.Level;
import qouteall.imm_ptl.core.ducks.IEGameRenderer;
import qouteall.q_misc_util.Helper;

public class DimensionRenderHelper {
    private static final Minecraft client = Minecraft.getInstance();
    public final Level world;
    
    public final LightTexture lightmapTexture;
    
    public DimensionRenderHelper(Level world) {
        this.world = world;
        
        if (client.level == world) {
            IEGameRenderer gameRenderer = (IEGameRenderer) client.gameRenderer;
            
            lightmapTexture = client.gameRenderer.lightTexture();
        }
        else {
            lightmapTexture = new LightTexture(client.gameRenderer, client);
            // TFC Immersive Portals: a new light texture is all white, and the game only fills
            // it in after its first tick. Without this the first portal view of a world was
            // drawn at full brightness until the next client tick, a bright flash at night.
            lightmapTexture.tick();
            Helper.log("Created lightmap texture for " + world.dimension().location());
        }
    }
    
    public void tick() {
        if (lightmapTexture != client.gameRenderer.lightTexture()) {
            lightmapTexture.tick();
        }
    }
    
    public void cleanUp() {
        if (lightmapTexture != client.gameRenderer.lightTexture()) {
            lightmapTexture.close();
        }
    }
    
}
