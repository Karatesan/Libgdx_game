package com.karatesan.game;

import com.badlogic.ashley.core.PooledEngine;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Screen;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.utils.ScreenUtils;
import com.badlogic.gdx.utils.viewport.ExtendViewport;
import com.badlogic.gdx.utils.viewport.FitViewport;
import com.karatesan.game.data.perk.PerkDirector;
import com.karatesan.game.data.registry.BlueprintRegistry;
import com.karatesan.game.config.GameConfig;
import com.karatesan.game.config.GameContext;
import com.karatesan.game.data.registry.PerkRegistry;
import com.karatesan.game.debug.FrameProfiler;
import com.karatesan.game.debug.ProfileBoundarySystem;
import com.karatesan.game.ecs.factory.EntityFactory;
import com.karatesan.game.ecs.systems.combat.*;
import com.karatesan.game.ecs.systems.combat.CombatEventFinalizationSystem;
import com.karatesan.game.ecs.systems.combat.CombatResolutionSystem;
import com.karatesan.game.ecs.systems.feedback.FloatingCombatTextSystem;
import com.karatesan.game.ecs.systems.combat.ProjectileAfterHitSystem;
import com.karatesan.game.ecs.systems.perks.LastStandPerkSystem;
import com.karatesan.game.ecs.systems.perks.HpRegenSystem;
import com.karatesan.game.ecs.systems.core.*;
import com.karatesan.game.ecs.systems.debug.DebugDisplaySystem;
import com.karatesan.game.ecs.systems.economy.*;
import com.karatesan.game.ecs.systems.movement.EnemySeparationSystem;
import com.karatesan.game.ecs.systems.movement.EnemySystem;
import com.karatesan.game.ecs.systems.movement.MovementSystem;
import com.karatesan.game.ecs.systems.movement.PlayerInputSystem;
import com.karatesan.game.ecs.systems.render.RenderSystem;
import com.karatesan.game.ecs.systems.render.UISystem;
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


    // The heart of our new architecture
    private PooledEngine engine;

    public FirstScreen(Main game) {
        this.game = game;
    }

    @Override
    public void show() {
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

        //UI -------------------------------------------------------
        OrthographicCamera uiCamera = new OrthographicCamera();
        uiViewport = new ExtendViewport(config.viewportWidth, config.viewportHeight, uiCamera);
        // ... your existing camera/viewport setup ...
        uiStage = new Stage(uiViewport, game.spriteBatch);
        // CRITICAL: Route input to the UI Stage
        Gdx.input.setInputProcessor(uiStage);

        //ECS -----------------------------------------------------

        EntityFactory entityFactory = new EntityFactory(engine, config, blueprintRegistry);

        entityFactory.createPlayer(config.viewportWidth / 2, config.viewportHeight / 2);
        entityFactory.createSession();

        FrameProfiler.reset();

        engine.addSystem(new PlayerInputSystem(viewport, context));
        engine.addSystem(new HpRegenSystem());
        engine.addSystem(new WeaponSystem(entityFactory, context));
        engine.addSystem(new InvincibilitySystem());
        engine.addSystem(new ProfileBoundarySystem("In+Wpn"));

        engine.addSystem(new EnemySystem(context));
        engine.addSystem(new ProfileBoundarySystem("EnemyAI"));

        engine.addSystem(new EnemySeparationSystem(config));
        engine.addSystem(new ProfileBoundarySystem("Sep"));

        engine.addSystem(new MovementSystem());
        engine.addSystem(new CameraSystem(camera, context));
        engine.addSystem(new ProfileBoundarySystem("Move+Cam"));

        engine.addSystem(new WaveSpawnerSystem(entityFactory, context, config, camera));
        engine.addSystem(new ProfileBoundarySystem("Spawner"));

        engine.addSystem(new CollisionSystem(context));
        engine.addSystem(new ProfileBoundarySystem("Collision"));

        engine.addSystem(new ProjectileImpactSystem());
        engine.addSystem(new CombatResolutionSystem(config));
        engine.addSystem(new ProjectileAfterHitSystem(entityFactory));
        engine.addSystem(new BulletRangeSystem());
        engine.addSystem(new FloatingCombatTextSystem(entityFactory));
        engine.addSystem(new OnKillSystem());
        engine.addSystem(new OnDeathSystem(entityFactory, context));
        engine.addSystem(new CombatEventFinalizationSystem());
        engine.addSystem(new ProfileBoundarySystem("Combat"));

        engine.addSystem(new LastStandPerkSystem(context));
        engine.addSystem(new MagnetSystem(context, config));
        engine.addSystem(new PickupSystem(context));
        engine.addSystem(new XpProcessingSystem(context));
        engine.addSystem(new LevelUpSystem(context, config, perkDirector));
        engine.addSystem(new PerkApplicationSystem(perkDirector, context, config));
        engine.addSystem(new CheatDeathSystem(context));
        engine.addSystem(new GameStateSystem(context, config));
        engine.addSystem(new StatRecalculationSystem(context, config, blueprintRegistry, perkRegistry));
        engine.addSystem(new SessionTimerSystem(config, context));
        engine.addSystem(new LifeTimeSystem());
        engine.addSystem(new ProfileBoundarySystem("Econ+Sys"));

        engine.addSystem(new CleanupSystem());
        engine.addSystem(new ProfileBoundarySystem("Cleanup"));

        engine.addSystem(new RenderSystem(game.spriteBatch, game.shapeDrawer, game.uiFont, camera, game.floorTexture));
        engine.addSystem(new ProfileBoundarySystem("Render"));

        engine.addSystem(
            new UISystem(game.spriteBatch, game.uiFont, game.shapeDrawer, uiViewport, uiStage, perkDirector, context,
                config));
        engine.addSystem(new ProfileBoundarySystem("UI"));

        engine.addSystem(new DebugDisplaySystem(game.spriteBatch, context, uiViewport));
    }

    @Override
    public void render(float delta) {
        FrameProfiler.beginFrame();
        ScreenUtils.clear(0.1f, 0.1f, 0.1f, 1f);

        viewport.apply();
        // 3. Tell the batch to use the Camera's coordinates
        game.spriteBatch.setProjectionMatrix(camera.combined);
        engine.update(delta);
        FrameProfiler.endFrame();
    }

    @Override
    public void resize(int width, int height) {
        if (width <= 0 || height <= 0) return;
        viewport.update(width, height, true);
        uiViewport.update(width, height, true);
    }

    @Override
    public void pause() {}

    @Override
    public void resume() {}

    @Override
    public void hide() {}

    @Override
    public void dispose() {
        engine.removeAllSystems();
        engine.removeAllEntities();
        uiStage.dispose();
    }
}
