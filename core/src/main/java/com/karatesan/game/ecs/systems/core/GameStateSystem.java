package com.karatesan.game.ecs.systems.core;

import com.badlogic.ashley.core.*;
import com.badlogic.ashley.utils.ImmutableArray;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.karatesan.game.audio.SoundCue;
import com.karatesan.game.config.GameConfig;
import com.karatesan.game.config.GameContext;
import com.karatesan.game.data.perk.PerkDirector;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.combat.InvincibilityComponent;
import com.karatesan.game.ecs.components.core.RunStatsComponent;
import com.karatesan.game.ecs.components.core.SessionComponent;
import com.karatesan.game.ecs.components.economy.LevelDataComponent;
import com.karatesan.game.ecs.components.event.FatalDamageComponent;
import com.karatesan.game.ecs.components.event.LevelUpComponent;
import com.karatesan.game.ecs.components.event.StatsRecalculationFlag;
import com.karatesan.game.ecs.components.perks.PerkComponent;
import com.karatesan.game.ecs.components.perks.PerkInventoryComponent;
import com.karatesan.game.ecs.components.physics.TransformComponent;
import com.karatesan.game.ecs.components.physics.VelocityComponent;
import com.karatesan.game.ecs.components.stats.HealthComponent;
import com.karatesan.game.ecs.components.tag.PendingRemovalComponent;
import com.karatesan.game.ecs.components.tag.PlayerComponent;
import com.karatesan.game.ecs.systems.economy.StatRecalculationSystem;
import com.karatesan.game.ecs.utility.PausableSystem;
import com.karatesan.game.ecs.utility.State;

public class GameStateSystem extends EntitySystem {

    private static final Family NON_PERSISTENT = Family.exclude(PlayerComponent.class, SessionComponent.class).get();

    private final GameContext context;
    private final GameConfig config;
    private final PerkDirector perkDirector;

    public GameStateSystem(GameContext context, GameConfig config, PerkDirector perkDirector) {
        this.context = context;
        this.config = config;
        this.perkDirector = perkDirector;
    }

    @Override
    public void update(float deltaTime) {
        Entity sessionEntity = context.getSession();
        Entity player = context.getPlayer();
        if (sessionEntity == null || player == null) return;

        SessionComponent session = Mappers.session.get(sessionEntity);

        switch (session.currentState) {
            case PLAYING -> handlePlaying(session, player);
            case GAME_OVER -> handleGameOver(session);
            case LEVEL_UP -> handleLevelUp(session, player);
        }
    }

    // ── State Handlers ──────────────────────────────────────────────

    private void handlePlaying(SessionComponent session, Entity player) {
        // State exit checks — priority ordered
        if (Mappers.fatalDamage.has(player)) {
            RunStatsComponent stats = context.getRunStats();
            if (stats != null) {
                stats.killerType = stats.lastFatalSource;
            }
            transitionTo(State.GAME_OVER, session);
            return;
        }

        if (Mappers.levelUp.has(player)) {
            transitionTo(State.LEVEL_UP, session);
            return;
        }
    }

    private void handleGameOver(SessionComponent session) {
        if (Gdx.input != null && Gdx.input.isKeyJustPressed(Input.Keys.R)) {
            resetRun(session);
            transitionTo(State.PLAYING, session);
        }
    }

    private void handleLevelUp(SessionComponent session, Entity player) {
        // LevelUpComponent is removed by the perk selection UI/system
        // once the player has made their choice
        if (!Mappers.levelUp.has(player)) {
            transitionTo(State.PLAYING, session);
        }
    }

    // ── State Transition ────────────────────────────────────────────

    private void transitionTo(State newState, SessionComponent session) {
        State previousState = session.currentState;
        session.currentState = newState;

        if (newState != previousState) {
            if (newState == State.LEVEL_UP) {
                context.getAudio().stopAllLoops();
                context.getAudio().clearScheduled();
                context.getAudio().play(SoundCue.LEVEL_UP);
            } else if (newState == State.GAME_OVER) {
                context.getAudio().stopAllLoops();
                context.getAudio().clearScheduled();
                context.getAudio().play(SoundCue.PLAYER_GAMEOVER);
            }
        }

        boolean shouldProcess = (newState == State.PLAYING);
        for (EntitySystem system : getEngine().getSystems()) {
            if (system instanceof PausableSystem) {
                system.setProcessing(shouldProcess);
            }
        }
    }

    // ── Run Reset ───────────────────────────────────────────────────

    private void resetRun(SessionComponent session) {
        context.getAudio().stopAllLoops();
        context.getAudio().clearScheduled();
        PooledEngine engine = (PooledEngine) getEngine();
        resetPlayer(context.getPlayer(), engine);
        resetSession(session);
        clearEntities(engine);
    }

    private void resetPlayer(Entity player, PooledEngine engine) {
        player.remove(FatalDamageComponent.class);
        player.remove(InvincibilityComponent.class);
        player.remove(LevelUpComponent.class);

        ImmutableArray<Component> playerComponents = player.getComponents();
        for (int i = playerComponents.size() - 1; i >= 0; i--) {
            Component c = playerComponents.get(i);
            if (c instanceof PerkComponent) {
                player.remove(c.getClass());
            }
        }

        PerkInventoryComponent inventory = Mappers.perks.get(player);
        inventory.reset();
        inventory.rerolls = config.startingRerolls;
        inventory.banishes = config.startingBanishes;
        Mappers.runtimeBuffs.get(player).reset();
        LevelDataComponent level = Mappers.level.get(player);
        level.reset();
        level.xpToNextLevel = config.xpThreshold(level.currentLevel);
        Mappers.weaponState.get(player).reset();
        if (Mappers.input.has(player)) {
            Mappers.input.get(player).reset();
        }

        VelocityComponent vel = Mappers.velocity.get(player);
        vel.x = 0f;
        vel.y = 0f;

        if (!Mappers.recalcFlag.has(player)) {
            player.add(engine.createComponent(StatsRecalculationFlag.class));
        }
        StatRecalculationSystem recalc = engine.getSystem(StatRecalculationSystem.class);
        if (recalc != null) {
            recalc.recalculateIfFlagged(player);
        }

        HealthComponent health = Mappers.health.get(player);
        health.currentHp = health.maxHp;

        TransformComponent transform = Mappers.transform.get(player);
        transform.x = config.viewportWidth / 2f;
        transform.y = config.viewportHeight / 2f;

        perkDirector.applyDebugStartingPerks(player, engine);
    }

    private void resetSession(SessionComponent session) {
        session.timeSurvived = 0f;
        session.currentWave = 1;
        session.killCount = 0;
        session.waveTextTimer = config.waveTextDuration;
        RunStatsComponent stats = context.getRunStats();
        if (stats != null) {
            stats.reset();
        }
    }

    private void clearEntities(PooledEngine engine) {
        ImmutableArray<Entity> entities = engine.getEntitiesFor(NON_PERSISTENT);
        for (int i = 0; i < entities.size(); i++) {
            entities.get(i).add(engine.createComponent(PendingRemovalComponent.class));
        }
    }
}
