package com.karatesan.game.ui;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.MathUtils;
import space.earlygrey.shapedrawer.ShapeDrawer;

/** Shared Art Deco shape primitives. */
final class DecoPainter {

    private static final int GRADIENT_SLICES = 28;

    final ShapeDrawer sd;
    private final Color work = new Color();

    DecoPainter(ShapeDrawer sd) {
        this.sd = sd;
    }

    void color(Color c, float alpha) {
        work.set(c.r, c.g, c.b, c.a * alpha);
        sd.setColor(work);
    }

    void diamond(float cx, float cy, float r) {
        sd.filledTriangle(cx - r, cy, cx, cy + r, cx + r, cy);
        sd.filledTriangle(cx - r, cy, cx + r, cy, cx, cy - r);
    }

    /** Horizontal plaque with pointed ends. */
    void plaque(float x, float y, float w, float h) {
        float p = h * 0.5f;
        sd.filledRectangle(x + p, y, w - h, h);
        sd.filledTriangle(x, y + p, x + p, y + h, x + p, y);
        sd.filledTriangle(x + w, y + p, x + w - p, y, x + w - p, y + h);
    }

    /** Vertical gradient panel with two-step ziggurat corners. */
    void stepped(float x, float y, float w, float h, float s,
                 Color bottom, Color top, float alpha) {
        band(x + 2 * s, y, w - 4 * s, s, 0f, bottom, top, alpha);
        band(x + s, y + s, w - 2 * s, s, 1.5f * s / h, bottom, top, alpha);

        float midH = (h - 4 * s) / GRADIENT_SLICES;
        for (int i = 0; i < GRADIENT_SLICES; i++) {
            float by = y + 2 * s + i * midH;
            float sliceH = i < GRADIENT_SLICES - 1 ? midH + 0.5f : midH;
            band(x, by, w, sliceH, (by + midH * 0.5f - y) / h, bottom, top, alpha);
        }

        band(x + s, y + h - 2 * s, w - 2 * s, s, 1f - 1.5f * s / h, bottom, top, alpha);
        band(x + 2 * s, y + h - s, w - 4 * s, s, 1f, bottom, top, alpha);
    }

    private void band(float x, float y, float w, float h, float t,
                      Color bottom, Color top, float alpha) {
        work.set(bottom).lerp(top, t);
        work.a *= alpha;
        sd.setColor(work);
        sd.filledRectangle(x, y, w, h);
    }

    void steppedOutline(float x, float y, float w, float h, float s, float line) {
        sd.line(x + 2 * s, y, x + w - 2 * s, y, line);
        sd.line(x + 2 * s, y + h, x + w - 2 * s, y + h, line);
        sd.line(x, y + 2 * s, x, y + h - 2 * s, line);
        sd.line(x + w, y + 2 * s, x + w, y + h - 2 * s, line);
        corner(x, y, s, s, line);
        corner(x + w, y, -s, s, line);
        corner(x, y + h, s, -s, line);
        corner(x + w, y + h, -s, -s, line);
    }

    private void corner(float x, float y, float dx, float dy, float line) {
        sd.line(x, y + 2 * dy, x + dx, y + 2 * dy, line);
        sd.line(x + dx, y + 2 * dy, x + dx, y + dy, line);
        sd.line(x + dx, y + dy, x + 2 * dx, y + dy, line);
        sd.line(x + 2 * dx, y + dy, x + 2 * dx, y, line);
    }

    /** Sunburst from the bottom center, clipped to the rectangle. Use an odd wedge count. */
    void sunburst(float x, float y, float w, float h, int wedges) {
        float cx = x + w * 0.5f;
        float half = w * 0.5f;
        float cornerAngle = MathUtils.atan2(h, half) * MathUtils.radiansToDegrees;
        float step = 180f / wedges;
        for (int i = 0; i < wedges; i += 2) {
            float a0 = i * step;
            float a1 = a0 + step;
            if (a0 < cornerAngle && a1 > cornerAngle) {
                wedge(cx, y, half, h, a0, cornerAngle);
                wedge(cx, y, half, h, cornerAngle, a1);
            } else if (a0 < 180f - cornerAngle && a1 > 180f - cornerAngle) {
                wedge(cx, y, half, h, a0, 180f - cornerAngle);
                wedge(cx, y, half, h, 180f - cornerAngle, a1);
            } else {
                wedge(cx, y, half, h, a0, a1);
            }
        }
    }

    private void wedge(float cx, float y, float half, float h, float a0, float a1) {
        float r0 = reach(half, h, a0);
        float r1 = reach(half, h, a1);
        sd.filledTriangle(cx, y,
            cx + MathUtils.cosDeg(a0) * r0, y + MathUtils.sinDeg(a0) * r0,
            cx + MathUtils.cosDeg(a1) * r1, y + MathUtils.sinDeg(a1) * r1);
    }

    private static float reach(float half, float h, float angle) {
        float c = Math.max(0.0001f, Math.abs(MathUtils.cosDeg(angle)));
        float s = Math.max(0.0001f, Math.abs(MathUtils.sinDeg(angle)));
        return Math.min(half / c, h / s);
    }
}
