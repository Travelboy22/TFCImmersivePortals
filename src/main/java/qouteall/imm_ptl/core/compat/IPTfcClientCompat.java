// Added by Travelboy22 for TFC Immersive Portals (2026).
package qouteall.imm_ptl.core.compat;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.logging.LogUtils;
import de.nick1st.imm_ptl.events.ClientCleanupEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import qouteall.imm_ptl.core.IPGlobal;
import qouteall.imm_ptl.core.render.context_management.WorldRenderInfo;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * TerraFirmaCraft works two things out on the client from the place the player stands: the
 * time of day by the sun, because its days are longer or shorter by latitude and latitude is
 * the z coordinate, and whether it rains, because its rain is local to the climate. Both
 * were written for a client that shows one world from one place.
 * <p>
 * A portal shows another world, and there both answers were those of the player's place.
 * Seen from the Nether, the overworld had the sun of the Nether's coordinates, an eighth of
 * the real ones, so the portal could show bright day where it was night, and it showed no
 * rain at all. Seen from a rainy overworld, the Nether was drawn with the overworld's rain.
 * The difference went away the moment the player walked through.
 * <p>
 * While a portal view is drawn, the sun time now comes from the place the view looks from
 * ({@link qouteall.imm_ptl.core.compat.mixin.tfc.MixinTfcClientSolarCalculatorBridge}), and
 * the rain of the viewed world is kept here, one value per world, by TerraFirmaCraft's own
 * rule ({@link qouteall.imm_ptl.core.compat.mixin.tfc.MixinTfcClimateRenderCache}). After the
 * player walks through, the kept rain carries on until TerraFirmaCraft's own value has caught
 * up, so the weather does not blink at the crossing.
 * <p>
 * Whether it rains in a viewed world is asked while its view is drawn, not in the client
 * tick, and the tick only moves the kept value towards the answer. The answer depends on
 * TerraFirmaCraft's calendar, and a mod that shows the world of another server through a
 * portal (Porta Amicorum) puts that world's calendar in place only for as long as the view is
 * drawn. For the same reason the worlds are told apart by the world object and not by its
 * dimension key, which such a mod changes when the player walks through.
 * <p>
 * TerraFirmaCraft is reached by name only. All of this runs on the render thread; a question
 * from another thread gets TerraFirmaCraft's own answer.
 */
public final class IPTfcClientCompat {
    private static final Logger LOGGER = LogUtils.getLogger();

    private static final String CLIMATE_CLASS = "net.dries007.tfc.util.climate.Climate";
    private static final String CLIMATE_MODEL_CLASS = "net.dries007.tfc.util.climate.ClimateModel";
    private static final String CALENDARS_CLASS = "net.dries007.tfc.util.calendar.Calendars";
    private static final String CALENDAR_CLASS = "net.dries007.tfc.util.calendar.ICalendar";
    private static final String WEATHER_HELPERS_CLASS = "net.dries007.tfc.util.tracker.WeatherHelpers";

    /** A viewed world is forgotten this long after its portal view was last drawn. */
    private static final int FORGET_AFTER_TICKS = 100;

    /**
     * TerraFirmaCraft moves its rain value by a hundredth per tick. After a crossing it needs
     * at most 100 ticks to reach the value the viewed world was shown with.
     */
    private static final int CARRY_TICKS = 110;

    /** (Level) to the world's climate model */
    private static MethodHandle climateOfLevel;
    /** (climate model) to boolean */
    private static MethodHandle supportsRain;
    /** (climate model, calendar ticks) to float */
    private static MethodHandle rainOfModel;
    /** (climate model, world, place) to float */
    private static MethodHandle rainfallAt;
    /** (world) to its calendar */
    private static MethodHandle calendarOfLevel;
    /** (calendar) to long */
    private static MethodHandle calendarTicks;
    /** (rain, rainfall) to boolean */
    private static MethodHandle isPrecipitating;

    private static boolean rainReady = false;

    /** By the world object, not by its dimension key: see the class comment. */
    private static final Map<ClientLevel, ViewedWorld> VIEWED = new IdentityHashMap<>();

    private static long clientTicks = 0;

    /** TerraFirmaCraft's own rain value for the world the player stands in, as last asked for. */
    @Nullable
    private static ClientLevel ownRainLevel;
    private static float ownRain;
    private static long ownRainTick;

    private static boolean loggedSun = false;
    private static boolean loggedRain = false;

    /** A world that is drawn through a portal, and what is known about the place it is seen from. */
    private static final class ViewedWorld {
        final ClientLevel level;
        BlockPos viewPos = BlockPos.ZERO;
        /** the camera position that {@link #viewPos} was made from */
        @Nullable
        Vec3 viewPosSource;
        long lastDrawnTick;

        /** the client tick in which the climate was last asked, see {@link #askClimate} */
        long askedTick = -1;
        /** false for a world without climate rain, like the Nether: its own rain value is shown */
        boolean climateRain;
        /** the climate's answer: it rains at the place this world is seen from */
        boolean raining;

        boolean rainKnown = false;
        float lastRain;
        float currRain;

        /** above zero while the player stands in this world after walking into it */
        int carryTicksLeft = -1;

        ViewedWorld(ClientLevel level) {
            this.level = level;
        }
    }

    private IPTfcClientCompat() {}

    public static void initClient() {
        if (!IPTfcCompat.LOADED) {
            return;
        }

        try {
            ClassLoader loader = IPTfcClientCompat.class.getClassLoader();
            Class<?> climate = Class.forName(CLIMATE_CLASS, false, loader);
            Class<?> climateModel = Class.forName(CLIMATE_MODEL_CLASS, false, loader);
            Class<?> calendars = Class.forName(CALENDARS_CLASS, false, loader);
            Class<?> calendar = Class.forName(CALENDAR_CLASS, false, loader);
            Class<?> weatherHelpers = Class.forName(WEATHER_HELPERS_CLASS, false, loader);

            MethodHandles.Lookup lookup = MethodHandles.publicLookup();
            climateOfLevel = lookup
                .findStatic(climate, "get", MethodType.methodType(climateModel, Level.class))
                .asType(MethodType.methodType(Object.class, Level.class));
            supportsRain = lookup
                .findVirtual(climateModel, "supportsRain", MethodType.methodType(boolean.class))
                .asType(MethodType.methodType(boolean.class, Object.class));
            rainOfModel = lookup
                .findVirtual(climateModel, "getRain", MethodType.methodType(float.class, long.class))
                .asType(MethodType.methodType(float.class, Object.class, long.class));
            rainfallAt = lookup
                .findVirtual(
                    climateModel, "getInstantRainfall",
                    MethodType.methodType(float.class, LevelReader.class, BlockPos.class)
                )
                .asType(MethodType.methodType(float.class, Object.class, LevelReader.class, BlockPos.class));
            calendarOfLevel = lookup
                .findStatic(calendars, "get", MethodType.methodType(calendar, LevelReader.class))
                .asType(MethodType.methodType(Object.class, LevelReader.class));
            calendarTicks = lookup
                .findVirtual(calendar, "getCalendarTicks", MethodType.methodType(long.class))
                .asType(MethodType.methodType(long.class, Object.class));
            isPrecipitating = lookup.findStatic(
                weatherHelpers, "isPrecipitating",
                MethodType.methodType(boolean.class, float.class, float.class)
            );

            rainReady = true;
        }
        catch (Throwable e) {
            LOGGER.warn(
                "TerraFirmaCraft is present but changed inside. "
                    + "Portal views will show the rain of the player's world.", e
            );
        }

        NeoForge.EVENT_BUS.addListener(IPGlobal.PostClientTickEvent.class, event -> tick());
        NeoForge.EVENT_BUS.addListener(ClientCleanupEvent.class, event -> forgetAll());
    }

    /**
     * TerraFirmaCraft asks where the player is to work out the sun time of a world.
     *
     * @return the place to take instead, or null for the player's own place
     */
    @Nullable
    public static BlockPos sunTimePosition(LevelAccessor maybeLevel) {
        if (!(maybeLevel instanceof ClientLevel level) || !RenderSystem.isOnRenderThread()) {
            return null;
        }

        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            return null;
        }

        boolean playersWorld = player.level() == level;

        if (WorldRenderInfo.isRendering()) {
            WorldRenderInfo view = WorldRenderInfo.getTopRenderInfo();
            if (view.world == level) {
                if (playersWorld) {
                    // a mirror, or a portal to another place of the same world
                    return BlockPos.containing(view.cameraPos);
                }

                ViewedWorld viewed = viewedNow(level, view.cameraPos);
                if (!loggedSun) {
                    loggedSun = true;
                    LOGGER.info(
                        "The sun time of {} in a portal view comes from the place the view "
                            + "looks from (z {}), not from the player (z {}).",
                        level.dimension().location(), viewed.viewPos.getZ(), player.blockPosition().getZ()
                    );
                }
                return viewed.viewPos;
            }
        }

        if (!playersWorld) {
            // asked outside of its view: the place it was last looked at from
            ViewedWorld viewed = VIEWED.get(level);
            if (viewed != null) {
                return viewed.viewPos;
            }
        }

        return null;
    }

    /**
     * TerraFirmaCraft keeps one rain value, for the place the player stands.
     *
     * @param tfcValue TerraFirmaCraft's own answer
     * @return the rain to show in the world that is being drawn or ticked right now
     */
    public static float rainLevel(float partialTick, float tfcValue) {
        if (!rainReady || !RenderSystem.isOnRenderThread()) {
            return tfcValue;
        }

        Minecraft client = Minecraft.getInstance();
        ClientLevel level = client.level;
        LocalPlayer player = client.player;
        if (level == null || player == null) {
            return tfcValue;
        }

        if (player.level() == level) {
            ViewedWorld viewed = VIEWED.get(level);
            if (viewed != null && viewed.rainKnown) {
                // the player just walked in: the rain this world was shown with carries on
                return Mth.lerp(partialTick, viewed.lastRain, viewed.currRain);
            }

            ownRainLevel = level;
            ownRain = tfcValue;
            ownRainTick = clientTicks;
            return tfcValue;
        }

        ViewedWorld viewed = null;
        boolean drawnNow = false;
        if (WorldRenderInfo.isRendering()) {
            WorldRenderInfo view = WorldRenderInfo.getTopRenderInfo();
            if (view.world == level) {
                viewed = viewedNow(level, view.cameraPos);
                drawnNow = true;
            }
        }
        if (viewed == null) {
            // outside of its view, for example while that world ticks
            viewed = VIEWED.get(level);
            if (viewed == null || !viewed.rainKnown) {
                return tfcValue;
            }
        }

        if (drawnNow && viewed.askedTick != clientTicks) {
            // once per client tick, and in here: see the class comment
            if (!askClimate(viewed)) {
                return tfcValue;
            }
        }

        if (!viewed.rainKnown) {
            if (!drawnNow) {
                return tfcValue;
            }

            if (level == ownRainLevel && clientTicks - ownRainTick <= 2) {
                // the player stood in this world a moment ago
                viewed.lastRain = ownRain;
                viewed.currRain = ownRain;
            }
            else if (viewed.climateRain) {
                // the state as it is
                viewed.lastRain = viewed.raining ? 1.0F : 0.0F;
                viewed.currRain = viewed.lastRain;
            }
            else {
                viewed.lastRain = level.oRainLevel;
                viewed.currRain = level.rainLevel;
            }
            viewed.rainKnown = true;

            if (!loggedRain) {
                loggedRain = true;
                LOGGER.info(
                    "The rain of {} is kept for its portal view. Each world seen through a portal gets its own.",
                    level.dimension().location()
                );
            }
        }

        return Mth.lerp(partialTick, viewed.lastRain, viewed.currRain);
    }

    private static ViewedWorld viewedNow(ClientLevel level, Vec3 cameraPos) {
        ViewedWorld viewed = VIEWED.get(level);
        if (viewed == null) {
            viewed = new ViewedWorld(level);
            VIEWED.put(level, viewed);
        }

        // one view draws with one camera position object, so this is once per view
        if (viewed.viewPosSource != cameraPos) {
            viewed.viewPosSource = cameraPos;
            viewed.viewPos = BlockPos.containing(cameraPos);
        }
        viewed.lastDrawnTick = clientTicks;
        return viewed;
    }

    /**
     * Asks the world's climate whether it rains at the place the world is seen from, the way
     * TerraFirmaCraft's own {@code ClimateRenderCache.onClientTick} asks for the player's
     * place. The calendar that is in place at this moment decides the answer.
     *
     * @return false if TerraFirmaCraft could not be asked; the rain of portal views is off then
     */
    private static boolean askClimate(ViewedWorld viewed) {
        ClientLevel level = viewed.level;
        try {
            Object model = (Object) climateOfLevel.invokeExact((Level) level);
            if ((boolean) supportsRain.invokeExact(model)) {
                Object calendar = (Object) calendarOfLevel.invokeExact((LevelReader) level);
                long ticks = (long) calendarTicks.invokeExact(calendar);
                float rain = (float) rainOfModel.invokeExact(model, ticks);
                float rainfall = (float) rainfallAt.invokeExact(model, (LevelReader) level, viewed.viewPos);
                viewed.raining = (boolean) isPrecipitating.invokeExact(rain, rainfall);
                viewed.climateRain = true;
            }
            else {
                viewed.climateRain = false;
            }
            viewed.askedTick = clientTicks;
            return true;
        }
        catch (Throwable e) {
            rainReady = false;
            for (ViewedWorld other : VIEWED.values()) {
                other.rainKnown = false;
            }
            LOGGER.warn(
                "Could not work out the rain of a world behind a portal. "
                    + "Portal views go back to the rain of the player's world.", e
            );
            return false;
        }
    }

    /** One client tick of a kept rain value: a hundredth towards the climate's last answer. */
    private static void advance(ViewedWorld viewed) {
        if (viewed.climateRain) {
            viewed.lastRain = viewed.currRain;
            viewed.currRain = Mth.clamp(viewed.currRain + (viewed.raining ? 0.01F : -0.01F), 0.0F, 1.0F);
        }
        else {
            // a world without climate rain, like the Nether: its own rain value as it is
            viewed.lastRain = viewed.level.oRainLevel;
            viewed.currRain = viewed.level.rainLevel;
        }
    }

    private static void tick() {
        clientTicks++;

        if (VIEWED.isEmpty()) {
            return;
        }

        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            forgetAll();
            return;
        }

        Level playerLevel = player.level();

        Iterator<ViewedWorld> iterator = VIEWED.values().iterator();
        while (iterator.hasNext()) {
            ViewedWorld viewed = iterator.next();

            if (viewed.level == playerLevel) {
                // the player walked into the world that was behind the portal
                if (viewed.carryTicksLeft < 0) {
                    viewed.carryTicksLeft = CARRY_TICKS;
                }
                viewed.carryTicksLeft--;
                if (!rainReady || !viewed.rainKnown || viewed.carryTicksLeft <= 0) {
                    iterator.remove();
                    continue;
                }
                viewed.viewPos = player.blockPosition();
                viewed.viewPosSource = null;

                // No view of this world is drawn any more. Asked here, for the player's place,
                // at the moment TerraFirmaCraft asks for its own value.
                if (!askClimate(viewed)) {
                    iterator.remove();
                    continue;
                }
            }
            else {
                viewed.carryTicksLeft = -1;
                if (clientTicks - viewed.lastDrawnTick > FORGET_AFTER_TICKS) {
                    iterator.remove();
                    continue;
                }
            }

            if (rainReady && viewed.rainKnown) {
                advance(viewed);
            }
        }
    }

    private static void forgetAll() {
        VIEWED.clear();
        ownRainLevel = null;
    }
}
