// Added by Travelboy22 for TFC Immersive Portals (2026).
package qouteall.imm_ptl.core.compat;

import com.mojang.logging.LogUtils;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.neoforged.fml.loading.LoadingModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.slf4j.Logger;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * TerraFirmaCraft colours leaves, grass and water from the climate where they stand, and it
 * keeps that climate per world on the client: a climate model for the world and a small data
 * record for every chunk. It was written for a client that holds one world. With see-through
 * portals the client holds two or more, and three things went wrong for the world behind a
 * portal. Its plants took the default climate's colours (olive where they should be dark
 * green, for example) and kept them after the player walked through.
 * <ol>
 * <li>The server only sent a world's climate model to players standing in that world.
 * {@link #beforeChunkSent} now sends it, addressed to that world, before the first chunk of
 * any world a player gets to see.</li>
 * <li>The chunk climate data was sent without saying which world it was for, so the client
 * dropped it. That is fixed in {@code PlayerChunkLoading.sendChunkPacket} for every mod.</li>
 * <li>While a chunk is built, the colour code asked for "the client's world" and got the
 * world the player stands in.
 * {@link qouteall.imm_ptl.core.compat.mixin.tfc.MixinTfcClientHelpers} and
 * {@link qouteall.imm_ptl.core.compat.mixin.tfc.MixinTfcClimateRenderCache} answer with the
 * world the chunk is in.</li>
 * </ol>
 * The time of day and the rain of a world seen through a portal are in
 * {@link IPTfcClientCompat}.
 * <p>
 * TerraFirmaCraft is reached by name only, so this mod still starts without it.
 */
public final class IPTfcCompat {
    private static final Logger LOGGER = LogUtils.getLogger();

    public static final String MOD_ID = "tfc";

    public static final String CLIENT_HELPERS_CLASS = "net.dries007.tfc.client.ClientHelpers";
    public static final String CLIMATE_RENDER_CACHE_CLASS = "net.dries007.tfc.client.ClimateRenderCache";
    public static final String SOLAR_BRIDGE_CLASS = "net.dries007.tfc.client.overworld.ClientSolarCalculatorBridge";
    private static final String CLIMATE_CLASS = "net.dries007.tfc.util.climate.Climate";
    private static final String CLIMATE_MODEL_CLASS = "net.dries007.tfc.util.climate.ClimateModel";
    private static final String UPDATE_CLIMATE_MODEL_PACKET_CLASS = "net.dries007.tfc.network.UpdateClimateModelPacket";

    public static final boolean LOADED = isLoaded();

    /** (Level) to the world's climate model */
    private static MethodHandle climateOfLevel;
    /** (climate model) to float */
    private static MethodHandle hemisphereScaleOfModel;
    /** (climate model) to the packet that carries it */
    private static MethodHandle newClimatePacket;

    private static boolean ready = false;

    /** Server side: the worlds whose climate each player's client has been sent. */
    private static final Map<ServerPlayer, Set<ResourceKey<Level>>> TOLD = new WeakHashMap<>();

    private static boolean loggedFirstSend = false;

    private IPTfcCompat() {}

    private static boolean isLoaded() {
        LoadingModList modList = LoadingModList.get();
        return modList != null && modList.getModFileById(MOD_ID) != null;
    }

    public static void init() {
        if (!LOADED) {
            return;
        }

        try {
            ClassLoader loader = IPTfcCompat.class.getClassLoader();
            Class<?> climate = Class.forName(CLIMATE_CLASS, false, loader);
            Class<?> climateModel = Class.forName(CLIMATE_MODEL_CLASS, false, loader);
            Class<?> packet = Class.forName(UPDATE_CLIMATE_MODEL_PACKET_CLASS, false, loader);

            MethodHandles.Lookup lookup = MethodHandles.publicLookup();
            climateOfLevel = lookup
                .findStatic(climate, "get", MethodType.methodType(climateModel, Level.class))
                .asType(MethodType.methodType(Object.class, Level.class));
            hemisphereScaleOfModel = lookup
                .findVirtual(climateModel, "hemisphereScale", MethodType.methodType(float.class))
                .asType(MethodType.methodType(float.class, Object.class));
            newClimatePacket = lookup
                .findConstructor(packet, MethodType.methodType(void.class, climateModel))
                .asType(MethodType.methodType(Object.class, Object.class));

            ready = true;
        }
        catch (Throwable e) {
            LOGGER.warn(
                "TerraFirmaCraft is present but changed inside. "
                    + "Plants seen through portals may have the wrong colours.", e
            );
            return;
        }

        NeoForge.EVENT_BUS.addListener(
            PlayerEvent.PlayerChangedDimensionEvent.class, event -> forget(event.getEntity())
        );
        NeoForge.EVENT_BUS.addListener(
            PlayerEvent.PlayerLoggedOutEvent.class, event -> forget(event.getEntity())
        );

        LOGGER.info("TerraFirmaCraft is present. Its climate is kept per world for portal views.");
    }

    /**
     * The client makes its worlds anew after a change of dimension that it did not do through
     * a portal, so everything has to be sent again.
     */
    private static void forget(Player player) {
        synchronized (TOLD) {
            TOLD.remove(player);
        }
    }

    /**
     * Called on the server right before a chunk of {@code level} is sent to {@code player},
     * while packets are being addressed to that world. Sends the world's climate model once.
     */
    public static void beforeChunkSent(ServerPlayer player, ServerLevel level) {
        if (!ready) {
            return;
        }

        synchronized (TOLD) {
            if (!TOLD.computeIfAbsent(player, p -> new HashSet<>()).add(level.dimension())) {
                return;
            }
        }

        try {
            Object model = (Object) climateOfLevel.invokeExact((Level) level);
            Object packet = (Object) newClimatePacket.invokeExact(model);
            PacketDistributor.sendToPlayer(player, (CustomPacketPayload) packet);

            if (!loggedFirstSend) {
                loggedFirstSend = true;
                LOGGER.info(
                    "Sent the TerraFirmaCraft climate of {} to {}. Each world a player can see gets one.",
                    level.dimension().location(), player.getGameProfile().getName()
                );
            }
        }
        catch (Throwable e) {
            ready = false;
            LOGGER.warn("Could not send the TerraFirmaCraft climate of a world. Giving up on it.", e);
        }
    }

    /**
     * @return the hemisphere size of the world's climate, or NaN when it cannot be told
     */
    public static float hemisphereScale(Level level) {
        if (!ready) {
            return Float.NaN;
        }

        try {
            Object model = (Object) climateOfLevel.invokeExact(level);
            return (float) hemisphereScaleOfModel.invokeExact(model);
        }
        catch (Throwable e) {
            return Float.NaN;
        }
    }
}
