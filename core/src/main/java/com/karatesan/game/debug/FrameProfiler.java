package com.karatesan.game.debug;

/**
 * Lightweight zero-GC per-system CPU and spike profiler.
 * Call {@link #reset()} on screen init, {@link #registerBucket(String)} while adding systems,
 * and {@link #beginFrame()} / {@link #endFrame()} around the main frame update.
 */
public final class FrameProfiler {

    private static final int MAX_BUCKETS = 16;
    private static final long SPIKE_THRESHOLD_NS = 6_500_000L; // 6.5 ms (approaching 8.33 ms @ 120 Hz)
    private static final long PEAK_WINDOW_NS = 1_000_000_000L; // 1.0 s
    private static final long SPIKE_HOLD_NS = 3_000_000_000L;  // 3.0 s
    private static final long GC_DROP_THRESHOLD_BYTES = 512L * 1024L;

    private static final String[] bucketNames = new String[MAX_BUCKETS];
    private static final long[] bucketNs = new long[MAX_BUCKETS];
    private static final long[] bucketPeakNs = new long[MAX_BUCKETS];
    private static final long[] spikeBucketNs = new long[MAX_BUCKETS];
    private static final int[] sortIndices = new int[MAX_BUCKETS];

    private static int bucketCount = 0;

    private static boolean activeThisFrame = false;
    private static long frameStartNs = 0L;
    private static long lastMarkNs = 0L;

    private static long lastCpuNs = 0L;
    private static long windowPeakCpuNs = 0L;
    private static long windowStartNs = 0L;

    private static long worstSpikeNs = 0L;
    private static long worstSpikeTimestampNs = 0L;
    private static boolean worstSpikeGc = false;

    private static long prevUsedMemory = -1L;

    private static float cachedLastCpuMs = 0f;
    private static float cachedWindowPeakMs = 0f;
    private static final StringBuilder peakSummary = new StringBuilder(96);
    private static final StringBuilder spikeSummary = new StringBuilder(96);

    static {
        peakSummary.append("warming up...");
        spikeSummary.append("none (>6.5ms)");
    }

    private FrameProfiler() {}

    public static void reset() {
        bucketCount = 0;
        activeThisFrame = false;
        lastCpuNs = 0L;
        windowPeakCpuNs = 0L;
        windowStartNs = System.nanoTime();
        worstSpikeNs = 0L;
        worstSpikeTimestampNs = 0L;
        worstSpikeGc = false;
        prevUsedMemory = -1L;
        cachedLastCpuMs = 0f;
        cachedWindowPeakMs = 0f;
        peakSummary.setLength(0);
        peakSummary.append("warming up...");
        spikeSummary.setLength(0);
        spikeSummary.append("none (>6.5ms)");
        for (int i = 0; i < MAX_BUCKETS; i++) {
            bucketNames[i] = null;
            bucketNs[i] = 0L;
            bucketPeakNs[i] = 0L;
            spikeBucketNs[i] = 0L;
        }
    }

    public static int registerBucket(String name) {
        if (bucketCount >= MAX_BUCKETS) {
            throw new IllegalStateException("Exceeded MAX_BUCKETS (" + MAX_BUCKETS + ")");
        }
        int idx = bucketCount++;
        bucketNames[idx] = name;
        return idx;
    }

    public static void beginFrame() {
        if (!DebugDisplay.isEnabled()) {
            activeThisFrame = false;
            return;
        }
        activeThisFrame = true;
        long now = System.nanoTime();
        frameStartNs = now;
        lastMarkNs = now;
        for (int i = 0; i < bucketCount; i++) {
            bucketNs[i] = 0L;
        }
    }

    public static void mark(int bucketIndex) {
        if (!activeThisFrame) return;
        long now = System.nanoTime();
        bucketNs[bucketIndex] = now - lastMarkNs;
        lastMarkNs = now;
    }

    public static void endFrame() {
        if (!activeThisFrame) return;
        activeThisFrame = false;

        long now = System.nanoTime();
        long cpuNs = now - frameStartNs;
        lastCpuNs = cpuNs;
        cachedLastCpuMs = cpuNs / 1_000_000f;

        if (cpuNs > windowPeakCpuNs) {
            windowPeakCpuNs = cpuNs;
        }

        for (int i = 0; i < bucketCount; i++) {
            if (bucketNs[i] > bucketPeakNs[i]) {
                bucketPeakNs[i] = bucketNs[i];
            }
        }

        Runtime rt = Runtime.getRuntime();
        long usedMem = rt.totalMemory() - rt.freeMemory();
        boolean gcLikely = prevUsedMemory > 0L && (prevUsedMemory - usedMem) >= GC_DROP_THRESHOLD_BYTES;
        prevUsedMemory = usedMem;

        boolean spikeExpired = worstSpikeNs > 0L && (now - worstSpikeTimestampNs) >= SPIKE_HOLD_NS;
        if (cpuNs >= SPIKE_THRESHOLD_NS && (spikeExpired || cpuNs > worstSpikeNs)) {
            worstSpikeNs = cpuNs;
            worstSpikeTimestampNs = now;
            worstSpikeGc = gcLikely;
            System.arraycopy(bucketNs, 0, spikeBucketNs, 0, bucketCount);
            formatSummary(spikeSummary, spikeBucketNs, 4, worstSpikeNs, worstSpikeGc);
        } else if (spikeExpired) {
            worstSpikeNs = 0L;
            spikeSummary.setLength(0);
            spikeSummary.append("none (>6.5ms)");
        }

        if (windowStartNs == 0L) {
            windowStartNs = now;
        } else if (now - windowStartNs >= PEAK_WINDOW_NS) {
            cachedWindowPeakMs = windowPeakCpuNs / 1_000_000f;
            formatSummary(peakSummary, bucketPeakNs, 4, 0L, false);
            windowStartNs = now;
            windowPeakCpuNs = 0L;
            for (int i = 0; i < bucketCount; i++) {
                bucketPeakNs[i] = 0L;
            }
        }
    }

    public static float getLastCpuMs() {
        return cachedLastCpuMs;
    }

    public static float getWindowPeakMs() {
        return cachedWindowPeakMs;
    }

    public static CharSequence getPeakSummary() {
        return peakSummary;
    }

    public static CharSequence getSpikeSummary() {
        return spikeSummary;
    }

    private static void formatSummary(StringBuilder sb, long[] valuesNs, int maxItems, long totalNs, boolean gcFlag) {
        sb.setLength(0);
        if (totalNs > 0L) {
            DebugDisplay.appendFloat(sb, totalNs / 1_000_000f, 1);
            sb.append("ms: ");
        }

        for (int i = 0; i < bucketCount; i++) {
            sortIndices[i] = i;
        }
        // Small insertion sort (<= 16 buckets) descending by value
        for (int i = 1; i < bucketCount; i++) {
            int key = sortIndices[i];
            long keyVal = valuesNs[key];
            int j = i - 1;
            while (j >= 0 && valuesNs[sortIndices[j]] < keyVal) {
                sortIndices[j + 1] = sortIndices[j];
                j--;
            }
            sortIndices[j + 1] = key;
        }

        int shown = Math.min(maxItems, bucketCount);
        for (int i = 0; i < shown; i++) {
            int idx = sortIndices[i];
            if (i > 0) sb.append(" | ");
            sb.append(bucketNames[idx]).append(' ');
            DebugDisplay.appendFloat(sb, valuesNs[idx] / 1_000_000f, 1);
        }

        if (gcFlag) {
            sb.append(" [GC]");
        }
    }
}
