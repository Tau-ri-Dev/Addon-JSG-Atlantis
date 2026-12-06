package dev.tauri.jsgatlantis.bigstructure.job;

import net.minecraft.server.MinecraftServer;
import net.minecraftforge.event.TickEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;

/**
 * Runs long operations (placing / saving whole big structures) a bit every server tick, so the server never freezes.
 * Jobs run one after another; a job that waits for something (e.g. chunks loading in the background) lets the next
 * job work in the meantime.
 */
public final class BigStructureJobs {
    private static final Logger LOGGER = LoggerFactory.getLogger("BigStructures");
    /**
     * Time budget per tick in nanoseconds.
     */
    private static final long BUDGET_NANOS = 15_000_000L;
    private static final long SLOW_STEP_NANOS = 10_000_000L;
    private static final List<Job> JOBS = new ArrayList<>();

    private BigStructureJobs() {
    }

    public enum Result {
        /**
         * Did some work, call again if there is time left in this tick.
         */
        CONTINUE,
        /**
         * Waiting for something, don't call again in this tick.
         */
        WAIT,
        /**
         * Finished.
         */
        DONE
    }

    public interface Job {
        /**
         * Does one small step of work. Must not block (e.g. no synchronous chunk generation).
         */
        Result step(MinecraftServer server) throws Exception;

        default void onError(Exception e) {
        }

        /**
         * Called when the job ends for any reason (done, failed, server stopped). Release tickets etc. here.
         */
        default void cleanup() {
        }
    }

    public static synchronized void submit(Job job) {
        JOBS.add(job);
    }

    public static synchronized int pending() {
        return JOBS.size();
    }

    public static synchronized void clear() {
        JOBS.forEach(Job::cleanup);
        JOBS.clear();
    }

    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        List<Job> jobs;
        synchronized (BigStructureJobs.class) {
            if (JOBS.isEmpty()) return;
            jobs = new ArrayList<>(JOBS);
        }
        long start = System.nanoTime();
        for (var job : jobs) {
            while (System.nanoTime() - start < BUDGET_NANOS) {
                Result result;
                long stepStart = System.nanoTime();
                try {
                    result = job.step(event.getServer());
                    long stepNanos = System.nanoTime() - stepStart;
                    if (stepNanos > SLOW_STEP_NANOS)
                        LOGGER.debug("Slow big structure job step: {} took {} ms", job.getClass().getSimpleName(), String.format("%.1f", stepNanos / 1e6));
                } catch (Exception e) {
                    LOGGER.error("Big structure job failed", e);
                    job.onError(e);
                    result = Result.DONE;
                }
                if (result == Result.DONE) {
                    job.cleanup();
                    synchronized (BigStructureJobs.class) {
                        JOBS.remove(job);
                    }
                    break;
                }
                if (result == Result.WAIT) break;
            }
        }
    }
}
