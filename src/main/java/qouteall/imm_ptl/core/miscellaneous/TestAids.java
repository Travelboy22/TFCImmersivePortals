// Added by Travelboy22 for TFC Immersive Portals (2026).
package qouteall.imm_ptl.core.miscellaneous;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Switch for this fork's test aids. They do nothing unless the game is started with
 * {@code -Dtfcip.crossingRecorder=<folder>}. Reports are written into that folder.
 * <p>
 * This class is safe to load on a dedicated server.
 */
public final class TestAids {
    public static final String PROPERTY = "tfcip.crossingRecorder";
    
    public static final String OUTPUT_FOLDER = System.getProperty(PROPERTY);
    
    public static final boolean ENABLED = OUTPUT_FOLDER != null && !OUTPUT_FOLDER.isBlank();
    
    public static final Logger LOGGER = LoggerFactory.getLogger("TFC Immersive Portals test aid");
    
    private TestAids() {}
}
