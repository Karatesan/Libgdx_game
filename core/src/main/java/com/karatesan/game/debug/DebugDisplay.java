package com.karatesan.game.debug;

import com.badlogic.gdx.utils.ObjectMap;
import com.badlogic.gdx.utils.OrderedMap;

import java.util.Iterator;

public final class DebugDisplay {

    private static final OrderedMap<String, StringBuilder> entries = new OrderedMap<>();
    private static final OrderedMap<String, TimedEntry> timedEntries = new OrderedMap<>();
    private static boolean enabled = true;

    private DebugDisplay() {}

    // ── Timed entry holder ──────────────────────────────

    public static class TimedEntry {
        public String value;
        float remaining;
        TimedEntry(String value, float remaining) {
            this.value = value;
            this.remaining = remaining;
        }
    }

    // ── Buffer lookup (zero-GC) ─────────────────────────

    public static StringBuilder acquire(String key) {
        if (!enabled) return null;
        StringBuilder buf = entries.get(key);
        if (buf == null) {
            buf = new StringBuilder(32);
            entries.put(key, buf);
        } else {
            buf.setLength(0);
        }
        return buf;
    }

    // ── Simple types ────────────────────────────────────

    public static void log(String key, String value) {
        StringBuilder buf = acquire(key);
        if (buf != null) buf.append(value);
    }

    public static void log(String key, int value) {
        StringBuilder buf = acquire(key);
        if (buf != null) buf.append(value);
    }

    public static void log(String key, boolean value) {
        StringBuilder buf = acquire(key);
        if (buf != null) buf.append(value);
    }

    // ── Float with decimals ─────────────────────────────

    public static void log(String key, float value) {
        StringBuilder buf = acquire(key);
        if (buf != null) appendFloat(buf, value, 2);
    }

    public static void log(String key, float value, String suffix) {
        StringBuilder buf = acquire(key);
        if (buf == null) return;
        appendFloat(buf, value, 1);
        buf.append(suffix);
    }

    // ── Timed entries ───────────────────────────────────

    public static void logTimed(String key, String value, float seconds) {
        if (enabled) timedEntries.put(key, new TimedEntry(value, seconds));
    }

    public static void tick(float deltaTime) {
        Iterator<ObjectMap.Entry<String, TimedEntry>> it = timedEntries.iterator();
        while (it.hasNext()) {
            ObjectMap.Entry<String, TimedEntry> entry = it.next();
            entry.value.remaining -= deltaTime;
            if (entry.value.remaining <= 0f) it.remove();
        }
    }

    public static OrderedMap<String, TimedEntry> timedEntries() { return timedEntries; }

    // ── Float formatting without String.format ──────────

    public static void appendFloat(StringBuilder sb, float value, int decimals) {
        if (value < 0) {
            sb.append('-');
            value = -value;
        }
        int whole = (int) value;
        sb.append(whole).append('.');
        float frac = value - whole;
        for (int i = 0; i < decimals; i++) {
            frac *= 10;
            sb.append((int) frac % 10);
        }
    }

    // ── Control ─────────────────────────────────────────

    public static void toggle() { enabled = !enabled; }

    public static boolean isEnabled() { return enabled; }

    public static OrderedMap<String, StringBuilder> entries() { return entries; }

    public static void clear() {
        entries.clear();
        timedEntries.clear();
    }
}
