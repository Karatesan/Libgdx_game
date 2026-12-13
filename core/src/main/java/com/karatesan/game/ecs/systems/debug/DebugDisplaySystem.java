package com.karatesan.game.ecs.systems.debug;

import com.badlogic.ashley.core.Engine;
import com.badlogic.ashley.core.Entity;
import com.badlogic.ashley.core.EntitySystem;
import com.badlogic.ashley.core.Family;
import com.badlogic.ashley.utils.ImmutableArray;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.utils.ObjectMap;
import com.badlogic.gdx.utils.viewport.Viewport;
import com.karatesan.game.config.GameContext;
import com.karatesan.game.debug.DebugDisplay;
import com.karatesan.game.debug.FrameProfiler;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.combat.projectile.BulletComponent;
import com.karatesan.game.ecs.components.core.SessionComponent;
import com.karatesan.game.ecs.components.stats.HealthComponent;
import com.karatesan.game.ecs.components.tag.EnemyComponent;

import java.util.Arrays;

public class DebugDisplaySystem extends EntitySystem {

    private final SpriteBatch batch;
    private final Viewport uiViewport;
    private final GameContext context;
    private final BitmapFont font;

    private ImmutableArray<Entity> enemies;
    private ImmutableArray<Entity> bullets;
    private final StringBuilder lineBuffer = new StringBuilder(64);

    private static final int FRAME_SAMPLE_COUNT = 300;
    private static final float RECALC_INTERVAL = 1.0f;
    private static final int MIN_ONE_PERCENT_SAMPLES = 3;

    private final float[] frameSamples = new float[FRAME_SAMPLE_COUNT];
    private final float[] sortBuffer = new float[FRAME_SAMPLE_COUNT];
    private int sampleIndex = 0;
    private int sampleCount = 0;
    private float recalcTimer = 0f;
    private float cachedOnePercentLowMs = 0f;
    private float cachedOnePercentLowFps = 0f;

    public DebugDisplaySystem(SpriteBatch batch, GameContext context, Viewport uiViewport) {
        super(Integer.MAX_VALUE);

        this.batch = batch;
        this.context = context;
        this.uiViewport = uiViewport;

        this.font = new BitmapFont();
        this.font.getData().markupEnabled = false;
    }

    @Override
    public void addedToEngine(Engine engine) {
        enemies = engine.getEntitiesFor(Family.all(EnemyComponent.class).get());
        bullets = engine.getEntitiesFor(Family.all(BulletComponent.class).get());
    }

    @Override
    public void update(float deltaTime) {
        if (Gdx.input.isKeyJustPressed(Input.Keys.L)) {
            DebugDisplay.toggle();
        }

        if (!DebugDisplay.isEnabled()) {
            DebugDisplay.clear();
            return;
        }

        DebugDisplay.tick(deltaTime);
        trackFrameTime(deltaTime);
        logBuiltInEntries(deltaTime);
        render();
    }

    // ── Built-in Entries ────────────────────────────────

    private void logBuiltInEntries(float deltaTime) {
        float frameMs = deltaTime * 1000f;
        float avgMs = averageFrameTime() * 1000f;

        DebugDisplay.log("FPS", Gdx.graphics.getFramesPerSecond());

        StringBuilder frameBuf = DebugDisplay.acquire("Frame");
        if (frameBuf != null) {
            DebugDisplay.appendFloat(frameBuf, frameMs, 1);
            frameBuf.append(" ms (avg ");
            DebugDisplay.appendFloat(frameBuf, avgMs, 1);
            frameBuf.append(" ms)");
        }

        StringBuilder lowBuf = DebugDisplay.acquire("1% Low");
        if (lowBuf != null) {
            DebugDisplay.appendFloat(lowBuf, cachedOnePercentLowFps, 1);
            lowBuf.append(" FPS (");
            DebugDisplay.appendFloat(lowBuf, cachedOnePercentLowMs, 1);
            lowBuf.append(" ms)");
        }

        StringBuilder cpuBuf = DebugDisplay.acquire("CPU");
        if (cpuBuf != null) {
            DebugDisplay.appendFloat(cpuBuf, FrameProfiler.getLastCpuMs(), 1);
            cpuBuf.append(" ms (1s pk ");
            DebugDisplay.appendFloat(cpuBuf, FrameProfiler.getWindowPeakMs(), 1);
            cpuBuf.append(" ms)");
        }

        StringBuilder peakBuf = DebugDisplay.acquire("1s Pk");
        if (peakBuf != null) {
            peakBuf.append(FrameProfiler.getPeakSummary());
        }

        StringBuilder spikeBuf = DebugDisplay.acquire("Spike");
        if (spikeBuf != null) {
            spikeBuf.append(FrameProfiler.getSpikeSummary());
        }

        Engine engine = getEngine();
        if (engine != null) {
            DebugDisplay.log("Entities", engine.getEntities().size());
            DebugDisplay.log("Enemies", enemies.size());
            DebugDisplay.log("Bullets", bullets.size());
        }

        Entity player = context.getPlayer();
        if (player != null) {
            HealthComponent hp = Mappers.health.get(player);
            if (hp != null) {
                StringBuilder hpBuf = DebugDisplay.acquire("HP");
                if (hpBuf != null) {
                    hpBuf.append((int) hp.currentHp).append(" / ").append((int) hp.maxHp);
                }
            }
        }

        Entity sessionEntity = context.getSession();
        if (sessionEntity != null) {
            SessionComponent session = Mappers.session.get(sessionEntity);
            DebugDisplay.log("Wave", session.currentWave);
            DebugDisplay.log("Time", session.timeSurvived, "s");
        }
    }

    // ── Frame Time Tracking ─────────────────────────────

    private void trackFrameTime(float deltaTime) {
        frameSamples[sampleIndex] = deltaTime;
        sampleIndex = (sampleIndex + 1) % FRAME_SAMPLE_COUNT;
        sampleCount = Math.min(sampleCount + 1, FRAME_SAMPLE_COUNT);

        recalcTimer += deltaTime;
        if (recalcTimer >= RECALC_INTERVAL && sampleCount >= 10) {
            recalcTimer = 0f;
            calculateOnePercentLow();
        }
    }

    private void calculateOnePercentLow() {
        System.arraycopy(frameSamples, 0, sortBuffer, 0, sampleCount);
        Arrays.sort(sortBuffer, 0, sampleCount);

        int bucketSize = Math.max(MIN_ONE_PERCENT_SAMPLES, sampleCount / 100);
        float sum = 0f;
        for (int i = sampleCount - bucketSize; i < sampleCount; i++) {
            sum += sortBuffer[i];
        }

        float avgSeconds = sum / bucketSize;
        cachedOnePercentLowMs = avgSeconds * 1000f;
        cachedOnePercentLowFps = avgSeconds > 0 ? 1f / avgSeconds : 0f;
    }

    private float averageFrameTime() {
        if (sampleCount == 0) return 0f;
        float sum = 0f;
        for (int i = 0; i < sampleCount; i++) {
            sum += frameSamples[i];
        }
        return sum / sampleCount;
    }

    // ── Rendering ───────────────────────────────────────

    private void render() {
        uiViewport.apply();
        batch.setProjectionMatrix(uiViewport.getCamera().combined);
        batch.begin();

        float x = 10f;
        float y = uiViewport.getWorldHeight() - 10f;
        float lineHeight = font.getLineHeight() + 2f;

        // Permanent entries (green)
        for (ObjectMap.Entry<String, StringBuilder> entry : DebugDisplay.entries()) {
            lineBuffer.setLength(0);
            lineBuffer.append(entry.key).append(": ").append(entry.value);
            drawLine(lineBuffer, x, y, 0f, 1f, 0f);
            y -= lineHeight;
        }

        // Timed entries (yellow)
        for (ObjectMap.Entry<String, DebugDisplay.TimedEntry> entry : DebugDisplay.timedEntries()) {
            lineBuffer.setLength(0);
            lineBuffer.append(entry.key).append(": ").append(entry.value.value);
            drawLine(lineBuffer, x, y, 1f, 1f, 0f);
            y -= lineHeight;
        }

        batch.end();
    }

    private void drawLine(CharSequence line, float x, float y, float r, float g, float b) {
        font.setColor(0f, 0f, 0f, 0.8f);
        font.draw(batch, line, x + 1f, y - 1f);
        font.setColor(r, g, b, 1f);
        font.draw(batch, line, x, y);
    }

    @Override
    public void removedFromEngine(Engine engine) {
        font.dispose();
    }
}
