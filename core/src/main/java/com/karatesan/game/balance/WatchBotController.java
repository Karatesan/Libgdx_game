package com.karatesan.game.balance;

import com.badlogic.ashley.core.PooledEngine;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.math.MathUtils;
import com.karatesan.game.data.perk.PerkPickers;
import com.karatesan.game.ecs.components.core.SessionComponent;
import com.karatesan.game.ecs.systems.debug.DebugDisplaySystem;
import com.karatesan.game.ecs.systems.render.RenderSystem;
import com.karatesan.game.ecs.systems.render.UISystem;
import com.karatesan.game.ecs.utility.State;

/**
 * Controls live visual bot playback in {@code FirstScreen} via JVM properties:
 * {@code -Dbot.strategy=<NAME> [-Dbot.perks=id1,id2] [-Dbot.seed=<N>] [-Dbot.fixedDt=true|false] [-Dbot.speed=1.0]}.
 */
public final class WatchBotController {

    private static final float FIXED_DT = 1f / 60f;

    private final PerkPickers.StrategyPreset preset;
    private final Long seed;
    private final boolean fixedStep;
    private final float speed;
    private float accumulator;

    private WatchBotController(PerkPickers.StrategyPreset preset, Long seed, boolean fixedStep, float speed) {
        this.preset = preset;
        this.seed = seed;
        this.fixedStep = fixedStep;
        this.speed = speed;
    }

    public static WatchBotController fromSystemProperties() {
        String botStrategyProp = System.getProperty("bot.strategy");
        if (botStrategyProp == null || botStrategyProp.isBlank()) {
            return null;
        }

        String trimmedStrat = botStrategyProp.trim();
        String botPerksProp = System.getProperty("bot.perks");
        PerkPickers.StrategyPreset preset = ("TARGETED".equalsIgnoreCase(trimmedStrat)
            && botPerksProp != null && !botPerksProp.isBlank())
            ? PerkPickers.resolve("TARGETED:" + botPerksProp.trim())
            : PerkPickers.resolve(trimmedStrat);

        String botSeedProp = System.getProperty("bot.seed");
        Long seed = (botSeedProp != null && !botSeedProp.isBlank())
            ? Long.parseLong(botSeedProp.trim())
            : null;

        String botFixedDtProp = System.getProperty("bot.fixedDt");
        boolean fixedStep = (botFixedDtProp != null && !botFixedDtProp.isBlank())
            ? Boolean.parseBoolean(botFixedDtProp.trim())
            : seed != null;

        float speed = 1f;
        String botSpeedProp = System.getProperty("bot.speed");
        if (botSpeedProp != null && !botSpeedProp.isBlank()) {
            speed = Math.max(0.25f, Math.min(8f, Float.parseFloat(botSpeedProp.trim())));
        }

        return new WatchBotController(preset, seed, fixedStep, speed);
    }

    public PerkPickers.StrategyPreset getPreset() {
        return preset;
    }

    public void applySeedIfPresent() {
        if (seed != null) {
            MathUtils.random.setSeed(seed);
        }
        accumulator = 0f;
    }

    public void logEnabled() {
        if (Gdx.app != null) {
            Gdx.app.log("WatchBot", "Enabled strategy=" + preset.name()
                + " seed=" + (seed != null ? seed : "random")
                + " fixedDt=" + fixedStep + " speed=" + speed + "x");
        }
    }

    public void renderFrame(float delta, PooledEngine engine, SessionComponent session,
                            RenderSystem renderSystem, UISystem uiSystem, DebugDisplaySystem debugDisplaySystem) {
        boolean forceStep = false;
        if (session != null && session.currentState == State.GAME_OVER
            && Gdx.input != null && Gdx.input.isKeyJustPressed(Input.Keys.R)) {
            applySeedIfPresent();
            forceStep = true;
        }

        if (!fixedStep) {
            engine.update(delta * speed);
            return;
        }

        accumulator += Math.min(delta, 0.1f) * speed;
        int steps = Math.min(12, (int) (accumulator / FIXED_DT));
        accumulator -= steps * FIXED_DT;
        if (forceStep && steps == 0) {
            steps = 1;
        }

        if (steps == 0) {
            renderSystem.update(0f);
            uiSystem.update(0f);
            debugDisplaySystem.update(0f);
            return;
        }

        setRenderSystemsProcessing(false, renderSystem, uiSystem, debugDisplaySystem);
        for (int i = 0; i < steps - 1; i++) {
            engine.update(FIXED_DT);
        }
        setRenderSystemsProcessing(true, renderSystem, uiSystem, debugDisplaySystem);
        engine.update(FIXED_DT);
    }

    private static void setRenderSystemsProcessing(boolean processing, RenderSystem renderSystem,
                                                   UISystem uiSystem, DebugDisplaySystem debugDisplaySystem) {
        renderSystem.setProcessing(processing);
        uiSystem.setProcessing(processing);
        debugDisplaySystem.setProcessing(processing);
    }
}
