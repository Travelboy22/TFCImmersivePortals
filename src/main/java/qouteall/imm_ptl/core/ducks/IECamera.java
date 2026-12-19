// Modified by Travelboy22 for TFC Immersive Portals (2026): a camera can take over another camera's state.
package qouteall.imm_ptl.core.ducks;

import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;

public interface IECamera {
    void ip_resetState(Vec3 pos, ClientLevel currWorld);
    
    void portal_setPos(Vec3 pos);
    
    float ip_getCameraY();
    
    float ip_getLastCameraY();
    
    void ip_setCameraY(float cameraY, float lastCameraY);
    
    void portal_setFocusedEntity(Entity arg);
    
    // TFC Immersive Portals: for a second camera that stands in for this one for a moment
    BlockGetter ip_getLevel();
    
    /** The field itself; {@code isDetached()} can answer differently while a portal view is drawn. */
    boolean ip_isDetachedField();
    
    /** Takes over everything a reader can ask a camera from the other one. */
    void ip_copyStateFrom(Camera other);
}
