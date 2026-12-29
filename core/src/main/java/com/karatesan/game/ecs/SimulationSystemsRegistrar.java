package com.karatesan.game.ecs;

import com.badlogic.ashley.core.PooledEngine;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.utils.viewport.Viewport;
import com.karatesan.game.config.GameConfig;
import com.karatesan.game.config.GameContext;
import com.karatesan.game.data.perk.PerkDirector;
import com.karatesan.game.data.perk.PerkPicker;
import com.karatesan.game.data.registry.BlueprintRegistry;
import com.karatesan.game.data.registry.PerkRegistry;
import com.karatesan.game.debug.ProfileBoundarySystem;
import com.karatesan.game.ecs.factory.EntityFactory;
import com.karatesan.game.ecs.spatial.EnemySpatialGrid;
import com.karatesan.game.ecs.systems.combat.AnomalyZoneSystem;
import com.karatesan.game.ecs.systems.combat.BoilerDetonationSystem;
import com.karatesan.game.ecs.systems.combat.BulletRangeSystem;
import com.karatesan.game.ecs.systems.combat.CheatDeathSystem;
import com.karatesan.game.ecs.systems.combat.CollisionSystem;
import com.karatesan.game.ecs.systems.combat.CombatEventFinalizationSystem;
import com.karatesan.game.ecs.systems.combat.CombatResolutionSystem;
import com.karatesan.game.ecs.systems.combat.InvincibilitySystem;
import com.karatesan.game.ecs.systems.combat.OnDeathSystem;
import com.karatesan.game.ecs.systems.combat.OnKillSystem;
import com.karatesan.game.ecs.systems.combat.ProjectileAfterHitSystem;
import com.karatesan.game.ecs.systems.combat.ProjectileImpactSystem;
import com.karatesan.game.ecs.systems.combat.TrailZoneSystem;
import com.karatesan.game.ecs.systems.combat.WeaponSystem;
import com.karatesan.game.ecs.systems.core.CameraSystem;
import com.karatesan.game.ecs.systems.core.CleanupSystem;
import com.karatesan.game.ecs.systems.core.GameStateSystem;
import com.karatesan.game.ecs.systems.core.LifeTimeSystem;
import com.karatesan.game.ecs.systems.core.RunStatsSystem;
import com.karatesan.game.ecs.systems.core.SessionTimerSystem;
import com.karatesan.game.ecs.systems.economy.BotPerkSelectionSystem;
import com.karatesan.game.ecs.systems.economy.LevelUpSystem;
import com.karatesan.game.ecs.systems.economy.MagnetSystem;
import com.karatesan.game.ecs.systems.economy.PerkApplicationSystem;
import com.karatesan.game.ecs.systems.economy.PickupSystem;
import com.karatesan.game.ecs.systems.economy.StatRecalculationSystem;
import com.karatesan.game.ecs.systems.economy.XpConsolidationSystem;
import com.karatesan.game.ecs.systems.economy.XpProcessingSystem;
import com.karatesan.game.ecs.systems.feedback.CombatFeedbackSystem;
import com.karatesan.game.ecs.systems.movement.BotInputSystem;
import com.karatesan.game.ecs.systems.movement.EnemySeparationSystem;
import com.karatesan.game.ecs.systems.movement.EnemySystem;
import com.karatesan.game.ecs.systems.movement.HomingSystem;
import com.karatesan.game.ecs.systems.movement.MovementSystem;
import com.karatesan.game.ecs.systems.movement.PlayerAimSystem;
import com.karatesan.game.ecs.systems.movement.PlayerInputSystem;
import com.karatesan.game.ecs.systems.perks.AssassinsMarkSystem;
import com.karatesan.game.ecs.systems.perks.DeathBlossomSystem;
import com.karatesan.game.ecs.systems.perks.HpRegenSystem;
import com.karatesan.game.ecs.systems.perks.LastStandPerkSystem;
import com.karatesan.game.ecs.systems.perks.OmegaProtocolSystem;
import com.karatesan.game.ecs.systems.perks.PerkCooldownSystem;
import com.karatesan.game.ecs.systems.perks.RampageSystem;
import com.karatesan.game.ecs.systems.perks.RetaliationSystem;
import com.karatesan.game.ecs.systems.perks.SiegeProtocolSystem;
import com.karatesan.game.ecs.systems.render.SpriteBank;
import com.karatesan.game.ecs.systems.render.WorldEffectsLayer;
import com.karatesan.game.ecs.systems.spawning.WaveSpawnerSystem;

import java.util.Objects;

/**
 * Single source of truth for core simulation ECS system ordering shared by both
 * {@link com.karatesan.game.FirstScreen} (desktop client) and
 * {@link com.karatesan.game.balance.BalanceRunner} (headless simulations).
 */
public final class SimulationSystemsRegistrar {

    public record SimulationDeps(
        PooledEngine engine,
        GameContext context,
        GameConfig config,
        BlueprintRegistry blueprintRegistry,
        PerkRegistry perkRegistry,
        PerkDirector perkDirector,
        EntityFactory entityFactory,
        EnemySpatialGrid enemyGrid
    ) {
        public SimulationDeps {
            Objects.requireNonNull(engine, "engine must not be null");
            Objects.requireNonNull(context, "context must not be null");
            Objects.requireNonNull(config, "config must not be null");
            Objects.requireNonNull(blueprintRegistry, "blueprintRegistry must not be null");
            Objects.requireNonNull(perkRegistry, "perkRegistry must not be null");
            Objects.requireNonNull(perkDirector, "perkDirector must not be null");
            Objects.requireNonNull(entityFactory, "entityFactory must not be null");
            Objects.requireNonNull(enemyGrid, "enemyGrid must not be null");
        }
    }

    public record ClientHooks(
        Viewport viewport,
        OrthographicCamera camera,
        SpriteBank spriteBank,
        WorldEffectsLayer worldEffectsLayer
    ) {
        public ClientHooks {
            Objects.requireNonNull(viewport, "viewport must not be null");
            Objects.requireNonNull(camera, "camera must not be null");
            Objects.requireNonNull(spriteBank, "spriteBank must not be null");
            Objects.requireNonNull(worldEffectsLayer, "worldEffectsLayer must not be null");
        }
    }

    public record BotOptions(PerkPicker picker, boolean suppressSkipHeal) {
        public BotOptions {
            Objects.requireNonNull(picker, "Bot picker must not be null");
        }
    }

    private SimulationSystemsRegistrar() {}

    public static StatRecalculationSystem registerHeadless(SimulationDeps deps, BotOptions bot) {
        Objects.requireNonNull(deps, "SimulationDeps must not be null");
        Objects.requireNonNull(bot, "Headless registration requires non-null BotOptions");
        return registerCore(deps, null, bot);
    }

    public static StatRecalculationSystem registerClient(SimulationDeps deps, ClientHooks client) {
        return registerClient(deps, client, null);
    }

    public static StatRecalculationSystem registerClient(SimulationDeps deps, ClientHooks client, BotOptions watchBot) {
        Objects.requireNonNull(deps, "SimulationDeps must not be null");
        Objects.requireNonNull(client, "Client registration requires non-null ClientHooks");
        return registerCore(deps, client, watchBot);
    }

    private static StatRecalculationSystem registerCore(
        SimulationDeps deps,
        ClientHooks client,
        BotOptions bot
    ) {
        PooledEngine engine = deps.engine();
        GameContext context = deps.context();
        GameConfig config = deps.config();
        EntityFactory entityFactory = deps.entityFactory();
        EnemySpatialGrid enemyGrid = deps.enemyGrid();
        PerkDirector perkDirector = deps.perkDirector();

        boolean clientMode = client != null;
        boolean botControlled = bot != null;

        if (botControlled) {
            engine.addSystem(new BotInputSystem(context));
        } else {
            engine.addSystem(new PlayerInputSystem(client.viewport(), context));
        }
        engine.addSystem(new HpRegenSystem(context));
        engine.addSystem(new InvincibilitySystem());
        engine.addSystem(new PerkCooldownSystem(context));
        if (clientMode) engine.addSystem(new ProfileBoundarySystem("Input"));

        engine.addSystem(new EnemySystem(context, entityFactory));
        if (clientMode) engine.addSystem(new ProfileBoundarySystem("EnemyAI"));

        engine.addSystem(new EnemySeparationSystem(config, enemyGrid));
        if (clientMode) engine.addSystem(new ProfileBoundarySystem("Sep"));

        engine.addSystem(new HomingSystem(enemyGrid));
        engine.addSystem(new MovementSystem());

        CameraSystem cameraSystem = null;
        if (clientMode) {
            cameraSystem = new CameraSystem(client.camera(), context);
            engine.addSystem(cameraSystem);
            if (!botControlled) {
                engine.addSystem(new PlayerAimSystem(client.viewport(), context));
            }
        }

        WeaponSystem weaponSystem = clientMode
            ? new WeaponSystem(entityFactory, context, config, client.worldEffectsLayer())
            : new WeaponSystem(entityFactory, context, config);
        if (clientMode) {
            weaponSystem.setSpriteBank(client.spriteBank());
            weaponSystem.setCameraSystem(cameraSystem);
        }
        engine.addSystem(weaponSystem);
        engine.addSystem(new DeathBlossomSystem(entityFactory, context));
        if (clientMode) engine.addSystem(new ProfileBoundarySystem("Move+Cam+Wpn"));

        engine.addSystem(new WaveSpawnerSystem(entityFactory, context, config));
        if (clientMode) engine.addSystem(new ProfileBoundarySystem("Spawner"));

        engine.addSystem(new BoilerDetonationSystem(context, entityFactory, enemyGrid,
            cameraSystem, clientMode ? client.worldEffectsLayer() : null));
        engine.addSystem(new AnomalyZoneSystem(entityFactory, context, enemyGrid, cameraSystem,
            clientMode ? client.worldEffectsLayer() : null));
        engine.addSystem(new CollisionSystem(context, entityFactory, enemyGrid));
        engine.addSystem(new TrailZoneSystem(entityFactory, enemyGrid, context));
        engine.addSystem(new SiegeProtocolSystem(entityFactory, context, enemyGrid));
        engine.addSystem(new OmegaProtocolSystem(entityFactory, context, enemyGrid));
        if (clientMode) engine.addSystem(new ProfileBoundarySystem("Collision"));

        engine.addSystem(new ProjectileImpactSystem(config, enemyGrid, context.getAudio()));
        engine.addSystem(new CombatResolutionSystem(config));
        engine.addSystem(new RunStatsSystem(context));
        engine.addSystem(new CheatDeathSystem(context));
        engine.addSystem(new RetaliationSystem(entityFactory, context, enemyGrid));
        engine.addSystem(new ProjectileAfterHitSystem(entityFactory, context, enemyGrid));
        engine.addSystem(new BulletRangeSystem(context.getAudio()));
        if (clientMode) {
            engine.addSystem(new CombatFeedbackSystem(entityFactory, cameraSystem,
                client.worldEffectsLayer(), context.getAudio()));
        }
        engine.addSystem(new OnKillSystem(entityFactory, context, enemyGrid));
        engine.addSystem(new OnDeathSystem(entityFactory, context));
        engine.addSystem(new CombatEventFinalizationSystem());
        if (clientMode) engine.addSystem(new ProfileBoundarySystem("Combat"));

        engine.addSystem(new LastStandPerkSystem(context));
        engine.addSystem(new RampageSystem(context));
        engine.addSystem(new AssassinsMarkSystem(context, enemyGrid));
        engine.addSystem(new MagnetSystem(context, config));
        engine.addSystem(new PickupSystem(context));
        engine.addSystem(new XpProcessingSystem(context));
        engine.addSystem(new XpConsolidationSystem(context, config));
        engine.addSystem(new LevelUpSystem(context, config, perkDirector));
        if (botControlled) {
            engine.addSystem(new BotPerkSelectionSystem(
                context, config, perkDirector, bot.picker(), bot.suppressSkipHeal()));
        }
        engine.addSystem(new PerkApplicationSystem(perkDirector, context, config));
        engine.addSystem(new GameStateSystem(context, config, perkDirector));
        StatRecalculationSystem statRecalc = new StatRecalculationSystem(
            context, config, deps.blueprintRegistry(), deps.perkRegistry());
        engine.addSystem(statRecalc);
        engine.addSystem(new SessionTimerSystem(config, context));
        engine.addSystem(new LifeTimeSystem());
        if (clientMode) engine.addSystem(new ProfileBoundarySystem("Econ+Sys"));

        engine.addSystem(new CleanupSystem());
        if (clientMode) engine.addSystem(new ProfileBoundarySystem("Cleanup"));

        return statRecalc;
    }
}
