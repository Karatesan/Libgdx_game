package com.karatesan.game;

import com.badlogic.ashley.core.Entity;
import com.badlogic.ashley.core.PooledEngine;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Screen;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.utils.ScreenUtils;
import com.badlogic.gdx.utils.viewport.ExtendViewport;
import com.badlogic.gdx.utils.viewport.FitViewport;
import com.karatesan.game.balance.WatchBotController;
import com.karatesan.game.data.perk.PerkDirector;
import com.karatesan.game.data.registry.BlueprintRegistry;
import com.karatesan.game.config.GameConfig;
import com.karatesan.game.config.GameContext;
import com.karatesan.game.data.registry.PerkRegistry;
import com.karatesan.game.debug.FrameProfiler;
import com.karatesan.game.debug.ProfileBoundarySystem;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.core.SessionComponent;
import com.karatesan.game.ecs.factory.EntityFactory;
import com.karatesan.game.ecs.spatial.EnemySpatialGrid;
import com.karatesan.game.ecs.systems.combat.*;
import com.karatesan.game.ecs.systems.combat.CombatEventFinalizationSystem;
import com.karatesan.game.ecs.systems.combat.CombatResolutionSystem;
import com.karatesan.game.ecs.systems.feedback.CombatFeedbackSystem;
import com.karatesan.game.ecs.systems.combat.ProjectileAfterHitSystem;
import com.karatesan.game.ecs.systems.perks.AssassinsMarkSystem;
import com.karatesan.game.ecs.systems.perks.DeathBlossomSystem;
import com.karatesan.game.ecs.systems.perks.LastStandPerkSystem;
import com.karatesan.game.ecs.systems.perks.OmegaProtocolSystem;
import com.karatesan.game.ecs.systems.perks.RampageSystem;
import com.karatesan.game.ecs.systems.perks.RetaliationSystem;
import com.karatesan.game.ecs.systems.perks.SiegeProtocolSystem;
import com.karatesan.game.ecs.systems.perks.HpRegenSystem;
import com.karatesan.game.ecs.systems.core.*;
import com.karatesan.game.ecs.systems.debug.DebugDisplaySystem;
import com.karatesan.game.ecs.systems.economy.*;
import com.karatesan.game.ecs.systems.movement.BotInputSystem;
import com.karatesan.game.ecs.systems.movement.EnemySeparationSystem;
import com.karatesan.game.ecs.systems.movement.EnemySystem;
import com.karatesan.game.ecs.systems.movement.HomingSystem;
import com.karatesan.game.ecs.systems.movement.MovementSystem;
import com.karatesan.game.ecs.systems.movement.PlayerAimSystem;
import com.karatesan.game.ecs.systems.movement.PlayerInputSystem;
import com.karatesan.game.ecs.systems.render.IsoProjection;
import com.karatesan.game.ecs.systems.render.RenderSystem;
import com.karatesan.game.ecs.systems.render.SpriteBank;
import com.karatesan.game.ecs.systems.render.UISystem;
import com.karatesan.game.ecs.systems.render.WorldEffectsLayer;
import com.karatesan.game.ecs.systems.spawning.WaveSpawnerSystem;

/**
 * First screen of the application. Displayed after the application is created.
 */
public class FirstScreen implements Screen {

    private final Main game;
    private OrthographicCamera camera;
    private FitViewport viewport;
    private ExtendViewport uiViewport;
    private Stage uiStage;
    GameContext context;
    GameConfig config;
    PerkRegistry perkRegistry;
    PerkDirector perkDirector;

    private WatchBotController watchBot;
    private SpriteBank spriteBank;
    private WorldEffectsLayer worldEffectsLayer;
    private RenderSystem renderSystem;
    private UISystem uiSystem;
    private DebugDisplaySystem debugDisplaySystem;


    // The heart of our new architecture
    private PooledEngine engine;

    public FirstScreen(Main game) {
        this.game = game;
    }

    @Override
    public void show() {
        watchBot = WatchBotController.fromSystemProperties();
        if (watchBot != null) {
            watchBot.applySeedIfPresent();
            watchBot.logEnabled();
        }

        engine = new PooledEngine(128, 2048, 128, 2048);

        config = GameConfig.load();

        context = new GameContext();
        context.registerListeners(engine);

        BlueprintRegistry blueprintRegistry = new BlueprintRegistry();
        blueprintRegistry.load();

        perkRegistry = new PerkRegistry(Gdx.files.internal("data/perks2.json"));
        perkDirector = new PerkDirector(perkRegistry, blueprintRegistry, config);

        camera = new OrthographicCamera();
        // Our game world is 800x600 units
        viewport = new FitViewport(config.viewportWidth, config.viewportHeight, camera);
        camera.zoom = IsoProjection.CAMERA_ZOOM;

        spriteBank = new SpriteBank();
        worldEffectsLayer = new WorldEffectsLayer();

        //UI -------------------------------------------------------
        OrthographicCamera uiCamera = new OrthographicCamera();
        uiViewport = new ExtendViewport(config.viewportWidth, config.viewportHeight, uiCamera);
        // ... your existing camera/viewport setup ...
        uiStage = new Stage(uiViewport, game.spriteBatch);
        // CRITICAL: Route input to the UI Stage
        Gdx.input.setInputProcessor(uiStage);

        //ECS -----------------------------------------------------

        EntityFactory entityFactory = new EntityFactory(engine, config, blueprintRegistry, context);
        entityFactory.setSpriteBank(spriteBank);

        entityFactory.createPlayer(config.viewportWidth / 2f, config.viewportHeight / 2f);
        entityFactory.createSession();

        EnemySpatialGrid enemyGrid = new EnemySpatialGrid();

        FrameProfiler.reset();

        if (watchBot != null) {
            engine.addSystem(new BotInputSystem(context));
        } else {
            engine.addSystem(new PlayerInputSystem(viewport, context));
        }
        engine.addSystem(new HpRegenSystem(context));
        engine.addSystem(new InvincibilitySystem());
        engine.addSystem(new ProfileBoundarySystem("Input"));

        engine.addSystem(new EnemySystem(context, entityFactory));
        engine.addSystem(new ProfileBoundarySystem("EnemyAI"));

        engine.addSystem(new EnemySeparationSystem(config, enemyGrid));
        engine.addSystem(new ProfileBoundarySystem("Sep"));

        engine.addSystem(new HomingSystem(enemyGrid));
        engine.addSystem(new MovementSystem());
        engine.addSystem(new CameraSystem(camera, context));
        if (watchBot == null) {
            engine.addSystem(new PlayerAimSystem(viewport, context));
        }
        WeaponSystem weaponSystem = new WeaponSystem(entityFactory, context, worldEffectsLayer);
        weaponSystem.setSpriteBank(spriteBank);
        weaponSystem.setCameraSystem(engine.getSystem(CameraSystem.class));
        engine.addSystem(weaponSystem);
        engine.addSystem(new DeathBlossomSystem(entityFactory, context));
        engine.addSystem(new ProfileBoundarySystem("Move+Cam+Wpn"));

        engine.addSystem(new WaveSpawnerSystem(entityFactory, context, config));
        engine.addSystem(new ProfileBoundarySystem("Spawner"));

        engine.addSystem(new BoilerDetonationSystem(context, entityFactory, enemyGrid,
            engine.getSystem(CameraSystem.class), worldEffectsLayer));
        engine.addSystem(new CollisionSystem(context, entityFactory, enemyGrid));
        engine.addSystem(new TrailZoneSystem(entityFactory, enemyGrid, context));
        engine.addSystem(new SiegeProtocolSystem(entityFactory, context, enemyGrid));
        engine.addSystem(new AnomalyZoneSystem(enemyGrid));
        engine.addSystem(new OmegaProtocolSystem(entityFactory, context, enemyGrid));
        engine.addSystem(new ProfileBoundarySystem("Collision"));

        engine.addSystem(new ProjectileImpactSystem(config, enemyGrid));
        engine.addSystem(new CombatResolutionSystem(config));
        engine.addSystem(new RunStatsSystem(context));
        engine.addSystem(new CheatDeathSystem(context));
        engine.addSystem(new RetaliationSystem(entityFactory, context, enemyGrid));
        engine.addSystem(new ProjectileAfterHitSystem(entityFactory, context, enemyGrid));
        engine.addSystem(new BulletRangeSystem());
        engine.addSystem(new CombatFeedbackSystem(entityFactory, engine.getSystem(CameraSystem.class),
            worldEffectsLayer));
        engine.addSystem(new OnKillSystem(entityFactory, context, enemyGrid));
        engine.addSystem(new OnDeathSystem(entityFactory, context));
        engine.addSystem(new CombatEventFinalizationSystem());
        engine.addSystem(new ProfileBoundarySystem("Combat"));

        engine.addSystem(new LastStandPerkSystem(context));
        engine.addSystem(new RampageSystem(context));
        engine.addSystem(new AssassinsMarkSystem(context, enemyGrid));
        engine.addSystem(new MagnetSystem(context, config));
        engine.addSystem(new PickupSystem(context));
        engine.addSystem(new XpProcessingSystem(context));
        engine.addSystem(new XpConsolidationSystem(context, config));
        engine.addSystem(new LevelUpSystem(context, config, perkDirector));
        if (watchBot != null) {
            engine.addSystem(new BotPerkSelectionSystem(
                context, config, perkDirector, watchBot.getPreset().picker(), watchBot.getPreset().suppressSkipHeal()));
        }
        engine.addSystem(new PerkApplicationSystem(perkDirector, context, config));
        engine.addSystem(new GameStateSystem(context, config));
        engine.addSystem(new StatRecalculationSystem(context, config, blueprintRegistry, perkRegistry));
        engine.addSystem(new SessionTimerSystem(config, context));
        engine.addSystem(new LifeTimeSystem());
        engine.addSystem(new ProfileBoundarySystem("Econ+Sys"));

        engine.addSystem(new CleanupSystem());
        engine.addSystem(new ProfileBoundarySystem("Cleanup"));

        renderSystem = new RenderSystem(game.spriteBatch, game.shapeDrawer, game.uiFont, camera,
            spriteBank, worldEffectsLayer);
        renderSystem.setViewport(viewport);
        renderSystem.setContext(context);
        engine.addSystem(renderSystem);
        engine.addSystem(new ProfileBoundarySystem("Render"));

        uiSystem = new UISystem(game.spriteBatch, game.uiFont, game.cardTitleFont, game.cardBodyFont,
            game.cardSmallFont, game.shapeDrawer, uiViewport, uiStage, perkDirector, context, config);
        engine.addSystem(uiSystem);
        engine.addSystem(new ProfileBoundarySystem("UI"));

        debugDisplaySystem = new DebugDisplaySystem(game.spriteBatch, context, uiViewport);
        engine.addSystem(debugDisplaySystem);
    }

    @Override
    public void render(float delta) {
        FrameProfiler.beginFrame();
        ScreenUtils.clear(0.1f, 0.1f, 0.1f, 1f);

        viewport.apply();
        // 3. Tell the batch to use the Camera's coordinates
        game.spriteBatch.setProjectionMatrix(camera.combined);

        if (watchBot != null) {
            Entity sessionEntity = context.getSession();
            SessionComponent session = sessionEntity != null ? Mappers.session.get(sessionEntity) : null;
            watchBot.renderFrame(delta, engine, session, renderSystem, uiSystem, debugDisplaySystem);
        } else {
            engine.update(delta);
        }

        FrameProfiler.endFrame();
    }

    @Override
    public void resize(int width, int height) {
        if (width <= 0 || height <= 0) return;
        viewport.update(width, height, true);
        uiViewport.update(width, height, true);
        if (renderSystem != null) {
            renderSystem.resize(viewport.getScreenWidth(), viewport.getScreenHeight());
        }
    }

    @Override
    public void pause() {}

    @Override
    public void resume() {}

    @Override
    public void hide() {}

    @Override
    public void dispose() {
        if (renderSystem != null) {
            renderSystem.dispose();
            renderSystem = null;
        }
        if (uiSystem != null) {
            uiSystem.dispose();
            uiSystem = null;
        }
        engine.removeAllSystems();
        engine.removeAllEntities();
        if (spriteBank != null) {
            spriteBank.dispose();
            spriteBank = null;
        }
        uiStage.dispose();
    }
}
