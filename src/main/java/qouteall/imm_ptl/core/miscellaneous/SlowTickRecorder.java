// Added by Travelboy22 for TFC Immersive Portals (2026).
package qouteall.imm_ptl.core.miscellaneous;

import com.mojang.logging.LogUtils;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * A test aid, see {@link TestAids}. It does nothing unless the game is started with
 * {@code -Dtfcip.crossingRecorder=<folder>}.
 * <p>
 * When on, a second thread notes what the server thread is doing every few milliseconds. Each
 * time a server tick, together with the work that follows it until the next tick starts, keeps
 * the server thread busy for a quarter of a second or longer, a server-tick-NNN.txt in that folder
 * lists where the time went. It answers whether a stall around a portal crossing comes from this
 * mod or from something else.
 */
public final class SlowTickRecorder {
    private static final Logger LOGGER = LogUtils.getLogger();
    
    private static final long SAMPLE_INTERVAL_MS = 10;
    private static final double SLOW_MS = 250;
    private static final int SAMPLES_KEPT = 6000;
    private static final int REPORTS_AT_MOST = 80;
    private static final int STACKS_LISTED = 8;
    
    private record Sample(long nanoTime, StackTraceElement[] stack) {}
    
    // guarded by itself
    private static final ArrayDeque<Sample> samples = new ArrayDeque<>();
    private static volatile Thread serverThread = null;
    
    // used on the server thread only
    private static long lastTickStart = 0;
    private static long lastTickEnd = 0;
    private static int reports = 0;
    
    private static ExecutorService writer = null;
    
    private SlowTickRecorder() {}
    
    public static void init() {
        if (!TestAids.ENABLED) {
            return;
        }
        
        writer = Executors.newSingleThreadExecutor(runnable -> {
            Thread thread = new Thread(runnable, "tfcip-slow-tick-writer");
            thread.setDaemon(true);
            return thread;
        });
        
        NeoForge.EVENT_BUS.addListener(ServerTickEvent.Pre.class, event -> onTickStart(event.getServer()));
        NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post.class, event -> lastTickEnd = System.nanoTime());
        NeoForge.EVENT_BUS.addListener(ServerStoppedEvent.class, event -> {
            serverThread = null;
            lastTickStart = 0;
            lastTickEnd = 0;
        });
        
        Thread sampler = new Thread(SlowTickRecorder::sampleLoop, "tfcip-server-sampler");
        sampler.setDaemon(true);
        sampler.start();
        
        LOGGER.info("Slow server tick recorder is on. Output folder: {}", TestAids.OUTPUT_FOLDER);
    }
    
    private static void sampleLoop() {
        while (true) {
            try {
                Thread.sleep(SAMPLE_INTERVAL_MS);
            }
            catch (InterruptedException e) {
                return;
            }
            
            Thread target = serverThread;
            if (target == null || !target.isAlive()) {
                continue;
            }
            
            StackTraceElement[] stack = target.getStackTrace();
            long now = System.nanoTime();
            
            synchronized (samples) {
                samples.addLast(new Sample(now, stack));
                while (samples.size() > SAMPLES_KEPT) {
                    samples.removeFirst();
                }
            }
        }
    }
    
    private static void onTickStart(MinecraftServer server) {
        long now = System.nanoTime();
        serverThread = Thread.currentThread();
        
        long previousStart = lastTickStart;
        long previousEnd = lastTickEnd;
        lastTickStart = now;
        
        if (previousStart == 0 || reports >= REPORTS_AT_MOST) {
            return;
        }
        
        double wholeMs = (now - previousStart) / 1.0e6;
        if (wholeMs < SLOW_MS) {
            return;
        }
        if (previousEnd < previousStart) {
            previousEnd = now;
        }
        
        List<Sample> taken = new ArrayList<>();
        synchronized (samples) {
            for (Sample sample : samples) {
                if (sample.nanoTime() > previousStart && sample.nanoTime() <= now) {
                    taken.add(sample);
                }
            }
        }
        
        // Between two ticks the server thread sleeps, and a paused game does not tick at all.
        // Only time inside the tick, and time after it that was not spent waiting, counts.
        List<StackTraceElement[]> inTick = new ArrayList<>();
        List<StackTraceElement[]> afterTick = new ArrayList<>();
        for (Sample sample : taken) {
            if (sample.nanoTime() <= previousEnd) {
                inTick.add(sample.stack());
            }
            else if (!StackSummary.isWaiting(sample.stack())) {
                afterTick.add(sample.stack());
            }
        }
        
        double tickMs = (previousEnd - previousStart) / 1.0e6;
        // The sampler asks for one sample every SAMPLE_INTERVAL_MS, but taking one costs time
        // too, so the real spacing is measured.
        double msPerSample = wholeMs / Math.max(1, taken.size());
        double busyAfterMs = afterTick.size() * msPerSample;
        if (tickMs + busyAfterMs < SLOW_MS) {
            return;
        }
        
        int number = ++reports;
        int tickCount = server.getTickCount();
        String time = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss.SSS"));
        
        StringBuilder players = new StringBuilder();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (!players.isEmpty()) {
                players.append(", ");
            }
            players.append(player.getGameProfile().getName()).append(" in ")
                .append(player.level().dimension().location())
                .append(String.format(Locale.ROOT, " at %.0f %.0f %.0f", player.getX(), player.getY(), player.getZ()));
        }
        
        writer.execute(() -> write(
            number, tickCount, time, tickMs, wholeMs, msPerSample, players.toString(), inTick, afterTick
        ));
    }
    
    private static void write(
        int number, int tickCount, String time, double tickMs, double wholeMs, double msPerSample,
        String players,
        List<StackTraceElement[]> inTick, List<StackTraceElement[]> afterTick
    ) {
        try {
            StringBuilder out = new StringBuilder();
            out.append(String.format(
                Locale.ROOT,
                "Server tick before tick %d, seen at %s.\n"
                    + "The tick itself took %.0f ms. %.0f ms passed until the next tick started.\n"
                    + "Players: %s\n"
                    + "One sample of the server thread about every %.0f ms: %d inside the tick, "
                    + "%d after it while it was not waiting.\n",
                tickCount, time, tickMs, wholeMs, players.isEmpty() ? "none" : players,
                msPerSample, inTick.size(), afterTick.size()
            ));
            
            if (!inTick.isEmpty()) {
                out.append("\ninside the tick\n");
                StackSummary.appendWhereAndOwners(out, inTick, 5);
            }
            if (!afterTick.isEmpty()) {
                out.append("\nafter the tick, before the next one\n");
                StackSummary.appendWhereAndOwners(out, afterTick, 5);
            }
            
            List<StackTraceElement[]> all = new ArrayList<>(inTick);
            all.addAll(afterTick);
            Map<String, Integer> stacks = new LinkedHashMap<>();
            for (StackTraceElement[] stack : all) {
                stacks.merge(StackSummary.fullStack(stack, 70), 1, Integer::sum);
            }
            List<Map.Entry<String, Integer>> sorted = new ArrayList<>(stacks.entrySet());
            sorted.sort(Map.Entry.<String, Integer>comparingByValue().reversed());
            out.append("\n\nthe most frequent whole stacks\n");
            for (int i = 0; i < Math.min(STACKS_LISTED, sorted.size()); i++) {
                out.append("  ").append(sorted.get(i).getValue()).append(" x\n").append(sorted.get(i).getKey());
            }
            
            Path folder = Path.of(TestAids.OUTPUT_FOLDER);
            Files.createDirectories(folder);
            Path file = folder.resolve(String.format(Locale.ROOT, "server-tick-%03d.txt", number));
            Files.writeString(file, out.toString(), StandardCharsets.UTF_8);
            
            LOGGER.info(
                "Server tick took {} ms, {} ms until the next one started. Details in {}",
                Math.round(tickMs), Math.round(wholeMs), file
            );
        }
        catch (Throwable e) {
            LOGGER.warn("Slow server tick recorder could not write its report", e);
        }
    }
}
