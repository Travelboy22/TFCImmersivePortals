// Added by Travelboy22 for TFC Immersive Portals (2026).
package qouteall.imm_ptl.core.render;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlConst;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;
import qouteall.imm_ptl.core.miscellaneous.StackSummary;
import qouteall.imm_ptl.core.miscellaneous.TestAids;
import qouteall.imm_ptl.core.render.context_management.RenderStates;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * A test aid. It does nothing unless the game is started with
 * {@code -Dtfcip.crossingRecorder=<folder>}.
 * <p>
 * When on, it keeps small copies of the last few frames. Each time the player walks through a
 * portal it saves those frames and the frames that follow as PNG files, with a frames.csv
 * (frame time, dimension, camera position, drawn chunk sections, portals drawn) into a new
 * sub folder. A blank or wrongly lit frame right after a crossing lasts one frame, so a normal
 * screenshot cannot catch it.
 * <p>
 * A second thread notes what the render thread is doing every few milliseconds. For every slow
 * frame of a recording, slow-frames.txt lists where that time went.
 */
public final class CrossingRecorder {
    private static final Logger LOGGER = LogUtils.getLogger();
    
    private static final String OUTPUT_FOLDER = TestAids.OUTPUT_FOLDER;
    
    public static final boolean ENABLED = TestAids.ENABLED;
    
    private static final int FRAMES_BEFORE = 12;
    private static final int FRAMES_AFTER = 60;
    private static final int PICTURE_WIDTH = 480;
    
    private static final long SAMPLE_INTERVAL_MS = 8;
    private static final double SLOW_FRAME_MS = 40;
    private static final int SAMPLES_KEPT_WHILE_IDLE = 400;
    private static final int SAMPLES_KEPT_AT_MOST = 20000;
    private static final int SLOWEST_FRAMES_WITH_FULL_STACKS = 3;
    
    private record Frame(
        NativeImage picture, long nanoTime, String dimension, Vec3 cameraPos,
        int drawnSections, boolean allSectionsBuilt, int portalsDrawn, boolean crossing
    ) {}
    
    private record Sample(long nanoTime, StackTraceElement[] stack) {}
    
    private static final ArrayDeque<Frame> frames = new ArrayDeque<>();
    
    // guarded by itself
    private static final ArrayDeque<Sample> samples = new ArrayDeque<>();
    private static volatile Thread renderThread = null;
    private static volatile boolean keepAllSamples = false;
    
    // -1: only keeping the last frames. Otherwise: frames still to record after a crossing.
    private static int framesLeft = -1;
    private static boolean crossedSinceLastFrame = false;
    private static int sequence = 0;
    private static TextureTarget smallTarget = null;
    private static ExecutorService writer = null;
    
    private CrossingRecorder() {}
    
    public static void init() {
        if (!ENABLED) {
            return;
        }
        
        writer = Executors.newSingleThreadExecutor(runnable -> {
            Thread thread = new Thread(runnable, "tfcip-crossing-recorder");
            thread.setDaemon(true);
            return thread;
        });
        NeoForge.EVENT_BUS.addListener(RenderFrameEvent.Post.class, event -> onFrameEnd());
        
        Thread sampler = new Thread(CrossingRecorder::sampleLoop, "tfcip-crossing-sampler");
        sampler.setDaemon(true);
        sampler.start();
        
        LOGGER.info("Crossing recorder is on. Output folder: {}", OUTPUT_FOLDER);
    }
    
    /**
     * Called when the player has just been moved through a portal. That happens at the start of
     * a frame, before the world is drawn, so the frame that ends next is the first one after it.
     */
    public static void onPlayerTeleported() {
        if (!ENABLED) {
            return;
        }
        
        crossedSinceLastFrame = true;
        if (framesLeft < 0) {
            framesLeft = FRAMES_AFTER;
            keepAllSamples = true;
        }
    }
    
    private static void sampleLoop() {
        while (true) {
            try {
                Thread.sleep(SAMPLE_INTERVAL_MS);
            }
            catch (InterruptedException e) {
                return;
            }
            
            Thread target = renderThread;
            if (target == null) {
                continue;
            }
            
            StackTraceElement[] stack = target.getStackTrace();
            long now = System.nanoTime();
            
            synchronized (samples) {
                samples.addLast(new Sample(now, stack));
                int limit = keepAllSamples ? SAMPLES_KEPT_AT_MOST : SAMPLES_KEPT_WHILE_IDLE;
                while (samples.size() > limit) {
                    samples.removeFirst();
                }
            }
        }
    }
    
    private static void onFrameEnd() {
        Minecraft client = Minecraft.getInstance();
        
        if (renderThread == null) {
            renderThread = Thread.currentThread();
        }
        
        if (client.level == null || client.player == null) {
            discardAll();
            return;
        }
        
        try {
            frames.addLast(grab(client));
        }
        catch (Throwable e) {
            LOGGER.warn("Crossing recorder could not copy a frame", e);
            discardAll();
            return;
        }
        crossedSinceLastFrame = false;
        
        if (framesLeft < 0) {
            while (frames.size() > FRAMES_BEFORE) {
                frames.removeFirst().picture().close();
            }
        }
        else if (framesLeft == 0) {
            save();
        }
        else {
            framesLeft--;
        }
    }
    
    private static Frame grab(Minecraft client) {
        RenderTarget main = client.getMainRenderTarget();
        
        int width = Math.min(PICTURE_WIDTH, main.width);
        int height = Math.max(1, main.height * width / main.width);
        
        if (smallTarget == null || smallTarget.width != width || smallTarget.height != height) {
            if (smallTarget != null) {
                smallTarget.destroyBuffers();
            }
            smallTarget = new TextureTarget(width, height, false, Minecraft.ON_OSX);
        }
        
        GlStateManager._glBindFramebuffer(GlConst.GL_READ_FRAMEBUFFER, main.frameBufferId);
        GlStateManager._glBindFramebuffer(GlConst.GL_DRAW_FRAMEBUFFER, smallTarget.frameBufferId);
        GlStateManager._glBlitFrameBuffer(
            0, 0, main.width, main.height,
            0, 0, width, height,
            GlConst.GL_COLOR_BUFFER_BIT, GlConst.GL_LINEAR
        );
        
        NativeImage picture = Screenshot.takeScreenshot(smallTarget);
        
        main.bindWrite(true);
        
        return new Frame(
            picture,
            System.nanoTime(),
            client.level.dimension().location().toString(),
            client.gameRenderer.getMainCamera().getPosition(),
            client.levelRenderer.countRenderedSections(),
            client.levelRenderer.hasRenderedAllSections(),
            RenderStates.portalsRenderedThisFrame,
            crossedSinceLastFrame
        );
    }
    
    private static void save() {
        List<Frame> toSave = new ArrayList<>(frames);
        frames.clear();
        framesLeft = -1;
        
        List<Sample> takenSamples;
        synchronized (samples) {
            takenSamples = new ArrayList<>(samples);
            samples.clear();
        }
        keepAllSamples = false;
        
        int number = ++sequence;
        
        writer.execute(() -> {
            try {
                Path folder = Path.of(OUTPUT_FOLDER, String.format(Locale.ROOT, "crossing-%03d", number));
                Files.createDirectories(folder);
                
                int crossingIndex = 0;
                for (int i = 0; i < toSave.size(); i++) {
                    if (toSave.get(i).crossing()) {
                        crossingIndex = i;
                        break;
                    }
                }
                long crossingTime = toSave.get(crossingIndex).nanoTime();
                
                StringBuilder csv = new StringBuilder(
                    "frame,ms_from_crossing,frame_ms,crossing,dimension,x,y,z,"
                        + "drawn_sections,all_sections_built,portals_drawn,file\n"
                );
                
                for (int i = 0; i < toSave.size(); i++) {
                    Frame frame = toSave.get(i);
                    int relative = i - crossingIndex;
                    String fileName = String.format(Locale.ROOT, "f%03d_%+03d.png", i, relative);
                    
                    frame.picture().writeToFile(folder.resolve(fileName));
                    
                    double frameMs = i == 0 ? 0 : (frame.nanoTime() - toSave.get(i - 1).nanoTime()) / 1.0e6;
                    csv.append(String.format(
                        Locale.ROOT, "%d,%.2f,%.2f,%s,%s,%.3f,%.3f,%.3f,%d,%s,%d,%s\n",
                        relative,
                        (frame.nanoTime() - crossingTime) / 1.0e6,
                        frameMs,
                        frame.crossing() ? "yes" : "",
                        frame.dimension(),
                        frame.cameraPos().x, frame.cameraPos().y, frame.cameraPos().z,
                        frame.drawnSections(),
                        frame.allSectionsBuilt() ? "yes" : "no",
                        frame.portalsDrawn(),
                        fileName
                    ));
                }
                
                Files.writeString(folder.resolve("frames.csv"), csv.toString(), StandardCharsets.UTF_8);
                Files.writeString(
                    folder.resolve("slow-frames.txt"),
                    describeSlowFrames(toSave, crossingIndex, takenSamples), StandardCharsets.UTF_8
                );
                LOGGER.info("Crossing recorder saved {} frames to {}", toSave.size(), folder);
            }
            catch (Throwable e) {
                LOGGER.warn("Crossing recorder could not save its frames", e);
            }
            finally {
                for (Frame frame : toSave) {
                    frame.picture().close();
                }
            }
        });
    }
    
    private static void discardAll() {
        for (Frame frame : frames) {
            frame.picture().close();
        }
        frames.clear();
        framesLeft = -1;
        crossedSinceLastFrame = false;
        keepAllSamples = false;
    }
    
    private record SlowFrame(int relative, double frameMs, List<Sample> samples) {}
    
    private static String describeSlowFrames(List<Frame> saved, int crossingIndex, List<Sample> allSamples) {
        StringBuilder out = new StringBuilder();
        out.append(String.format(
            Locale.ROOT,
            "Frames slower than %.0f ms and what the render thread was doing in them "
                + "(one sample every %d ms).\n",
            SLOW_FRAME_MS, SAMPLE_INTERVAL_MS
        ));
        
        List<SlowFrame> slowFrames = new ArrayList<>();
        for (int i = 1; i < saved.size(); i++) {
            long start = saved.get(i - 1).nanoTime();
            long end = saved.get(i).nanoTime();
            double frameMs = (end - start) / 1.0e6;
            if (frameMs < SLOW_FRAME_MS) {
                continue;
            }
            
            List<Sample> inFrame = new ArrayList<>();
            for (Sample sample : allSamples) {
                if (sample.nanoTime() > start && sample.nanoTime() <= end) {
                    inFrame.add(sample);
                }
            }
            slowFrames.add(new SlowFrame(i - crossingIndex, frameMs, inFrame));
        }
        
        if (slowFrames.isEmpty()) {
            out.append("\nNone.\n");
            return out.toString();
        }
        
        for (SlowFrame slowFrame : slowFrames) {
            out.append(String.format(
                Locale.ROOT, "\nframe %+d: %.1f ms, %d samples\n",
                slowFrame.relative(), slowFrame.frameMs(), slowFrame.samples().size()
            ));
            
            List<StackTraceElement[]> stacksOfFrame = new ArrayList<>();
            for (Sample sample : slowFrame.samples()) {
                stacksOfFrame.add(sample.stack());
            }
            StackSummary.appendWhereAndOwners(out, stacksOfFrame, 4);
        }
        
        List<SlowFrame> slowest = new ArrayList<>(slowFrames);
        slowest.sort(Comparator.comparingDouble(SlowFrame::frameMs).reversed());
        for (int i = 0; i < Math.min(SLOWEST_FRAMES_WITH_FULL_STACKS, slowest.size()); i++) {
            SlowFrame slowFrame = slowest.get(i);
            out.append(String.format(
                Locale.ROOT, "\n\nall stacks of frame %+d (%.1f ms)\n",
                slowFrame.relative(), slowFrame.frameMs()
            ));
            
            Map<String, Integer> stacks = new LinkedHashMap<>();
            for (Sample sample : slowFrame.samples()) {
                stacks.merge(StackSummary.fullStack(sample.stack(), Integer.MAX_VALUE), 1, Integer::sum);
            }
            for (Map.Entry<String, Integer> entry : stacks.entrySet()) {
                out.append("  ").append(entry.getValue()).append(" x\n").append(entry.getKey());
            }
        }
        
        return out.toString();
    }
}
