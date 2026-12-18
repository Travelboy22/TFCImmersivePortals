// Added by Travelboy22 for TFC Immersive Portals (2026).
package qouteall.imm_ptl.core.compat;

import com.mojang.logging.LogUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.LoadingModList;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import org.slf4j.Logger;

import java.lang.reflect.Method;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;

/**
 * TFC Volcanoes picks the texture of every mineral sheet face the first time that face is
 * drawn, and to do so it searches the ore texture folder of every resource pack and every
 * mod. One search takes several milliseconds on the render thread. A see-through portal shows
 * a lot of new terrain at once (walking up to it, and right after walking through), so dozens
 * of these searches land in a few frames. The crossing recorder measured frames of 150 to
 * 370 ms at a Nether portal with nearly all of that time inside this search.
 * <p>
 * {@link qouteall.imm_ptl.core.compat.mixin.tfcvolcanoes.MixinTfcVolcanoesClientHelpers} makes
 * that search read the folder once and answer later searches from memory. The answer is the
 * same as before, so every mineral sheet keeps the texture it had. The memory is emptied when
 * resources are reloaded.
 */
public final class IPTfcVolcanoesCompat {
    private static final Logger LOGGER = LogUtils.getLogger();

    public static final String MOD_ID = "tfcvolcanoes";

    public static final String CLIENT_HELPERS_CLASS = "tfcvolcanoes.client.ClientHelpers";
    public static final String MINERAL_TEXTURE_METHOD = "getMineralTexture";

    public static final boolean LOADED = isLoaded();

    /** Folder path to everything in that folder, as the resource manager listed it. */
    private static final Map<String, Map<ResourceLocation, Resource>> LISTINGS = new ConcurrentHashMap<>();

    /** The resource manager the listings came from. */
    private static volatile ResourceManager listedWith = null;

    private IPTfcVolcanoesCompat() {}

    private static boolean isLoaded() {
        LoadingModList modList = LoadingModList.get();
        return modList != null && modList.getModFileById(MOD_ID) != null;
    }

    public static void initClient(IEventBus modEventBus) {
        if (!LOADED) {
            return;
        }

        modEventBus.addListener(
            RegisterClientReloadListenersEvent.class,
            event -> event.registerReloadListener(
                (ResourceManagerReloadListener) resourceManager -> clear()
            )
        );

        if (hasMethod(CLIENT_HELPERS_CLASS, MINERAL_TEXTURE_METHOD)) {
            LOGGER.info("TFC Volcanoes is present. Its mineral texture search is remembered.");
        }
        else {
            LOGGER.warn(
                "TFC Volcanoes is present but changed inside (mineral texture search missing). "
                    + "Its mineral sheets may cause stutter near portals."
            );
        }
    }

    private static boolean hasMethod(String className, String methodName) {
        try {
            Class<?> clazz = Class.forName(className, false, IPTfcVolcanoesCompat.class.getClassLoader());
            for (Method method : clazz.getDeclaredMethods()) {
                if (method.getName().equals(methodName)) {
                    return true;
                }
            }
            return false;
        }
        catch (Throwable e) {
            return false;
        }
    }

    public static void clear() {
        LISTINGS.clear();
        listedWith = null;
    }

    /**
     * Same result as {@code manager.listResources(path, filter)}, with the folder read only
     * once. Whether a file is listed depends only on that file, so listing everything and
     * filtering afterwards gives the same entries, and the sorted map keeps their order.
     */
    public static Map<ResourceLocation, Resource> listResources(
        ResourceManager manager, String path, Predicate<ResourceLocation> filter
    ) {
        if (listedWith != manager) {
            LISTINGS.clear();
            listedWith = manager;
        }

        Map<ResourceLocation, Resource> everything = LISTINGS.get(path);
        if (everything == null) {
            everything = manager.listResources(path, location -> true);
            LISTINGS.put(path, everything);
            LOGGER.info(
                "Read {} once for TFC Volcanoes mineral sheets ({} files).", path, everything.size()
            );
        }

        Map<ResourceLocation, Resource> result = new TreeMap<>();
        for (Map.Entry<ResourceLocation, Resource> entry : everything.entrySet()) {
            if (filter.test(entry.getKey())) {
                result.put(entry.getKey(), entry.getValue());
            }
        }
        return result;
    }
}
