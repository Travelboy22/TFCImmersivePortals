// Added by Travelboy22 for TFC Immersive Portals (2026).
package qouteall.imm_ptl.core.miscellaneous;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Turns thread stack samples into short text for the test aids' reports.
 */
public final class StackSummary {
    // frames of these are skipped when naming where a sample was
    private static final String[] LIBRARY_PREFIXES = {
        "java.", "jdk.", "sun.", "org.lwjgl.", "com.mojang.blaze3d.", "it.unimi.", "com.google.",
        "org.joml.", "org.spongepowered.", "com.llamalad7."
    };
    
    private StackSummary() {}
    
    public static boolean isLibraryFrame(String className) {
        for (String prefix : LIBRARY_PREFIXES) {
            if (className.startsWith(prefix)) {
                return true;
            }
        }
        return false;
    }
    
    /**
     * The innermost frames that are not library code, innermost first, for example
     * "ChunkMap.save <- ChunkMap.processUnloads".
     */
    public static String innermostFrames(StackTraceElement[] stack, int count) {
        StringBuilder text = new StringBuilder();
        int taken = 0;
        for (StackTraceElement element : stack) {
            String className = element.getClassName();
            if (isLibraryFrame(className)) {
                continue;
            }
            if (taken > 0) {
                text.append(" <- ");
            }
            text.append(className.substring(className.lastIndexOf('.') + 1))
                .append('.').append(element.getMethodName());
            if (++taken == count) {
                break;
            }
        }
        if (taken == 0 && stack.length > 0) {
            text.append(stack[0].getClassName()).append('.').append(stack[0].getMethodName());
        }
        return text.toString();
    }
    
    /**
     * The first three parts of the package of every frame, for example
     * "com.seibel.distanthorizons".
     */
    public static Set<String> ownersOnStack(StackTraceElement[] stack) {
        Set<String> owners = new LinkedHashSet<>();
        for (StackTraceElement element : stack) {
            String className = element.getClassName();
            if (isLibraryFrame(className)) {
                continue;
            }
            String[] parts = className.split("\\.");
            int packageParts = Math.min(3, parts.length - 1);
            if (packageParts <= 0) {
                continue;
            }
            owners.add(String.join(".", Arrays.copyOf(parts, packageParts)));
        }
        return owners;
    }
    
    public static String fullStack(StackTraceElement[] stack, int deepestFrames) {
        StringBuilder text = new StringBuilder();
        for (int i = 0; i < Math.min(deepestFrames, stack.length); i++) {
            StackTraceElement element = stack[i];
            text.append("    at ").append(element.getClassName()).append('.')
                .append(element.getMethodName()).append(':').append(element.getLineNumber())
                .append('\n');
        }
        if (stack.length > deepestFrames) {
            text.append("    ... ").append(stack.length - deepestFrames).append(" more\n");
        }
        return text.toString();
    }
    
    /**
     * True when the thread was only waiting: parked, asleep or in Object.wait.
     */
    public static boolean isWaiting(StackTraceElement[] stack) {
        if (stack.length == 0) {
            return true;
        }
        String className = stack[0].getClassName();
        String methodName = stack[0].getMethodName();
        return (className.equals("jdk.internal.misc.Unsafe") && methodName.equals("park"))
            || (className.equals("java.lang.Thread") && (methodName.startsWith("sleep") || methodName.startsWith("yield")))
            || (className.equals("java.lang.Object") && methodName.startsWith("wait"));
    }
    
    public static void appendCounts(StringBuilder out, Map<String, Integer> counts, int atMost) {
        List<Map.Entry<String, Integer>> sorted = new ArrayList<>(counts.entrySet());
        sorted.sort(Map.Entry.<String, Integer>comparingByValue().reversed());
        for (int i = 0; i < Math.min(atMost, sorted.size()); i++) {
            out.append(String.format(
                Locale.ROOT, "    %3d  %s\n", sorted.get(i).getValue(), sorted.get(i).getKey()
            ));
        }
    }
    
    /**
     * Appends "where" (innermost frames) and "on the stack" (packages) counts of the samples.
     */
    public static void appendWhereAndOwners(StringBuilder out, List<StackTraceElement[]> stacks, int innermost) {
        Map<String, Integer> where = new LinkedHashMap<>();
        Map<String, Integer> owners = new LinkedHashMap<>();
        for (StackTraceElement[] stack : stacks) {
            where.merge(innermostFrames(stack, innermost), 1, Integer::sum);
            for (String owner : ownersOnStack(stack)) {
                owners.merge(owner, 1, Integer::sum);
            }
        }
        
        out.append("  where (innermost frames outside Java, LWJGL and Blaze3D):\n");
        appendCounts(out, where, 12);
        out.append("  on the stack (samples that have a frame of this package):\n");
        appendCounts(out, owners, 24);
    }
}
