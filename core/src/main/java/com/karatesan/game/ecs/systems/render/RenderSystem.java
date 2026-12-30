package com.karatesan.game.ecs.systems.render;

import com.badlogic.ashley.core.Engine;
import com.badlogic.ashley.core.Entity;
import com.badlogic.ashley.core.EntitySystem;
import com.badlogic.ashley.core.Family;
import com.badlogic.ashley.utils.ImmutableArray;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.HdpiUtils;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.CharArray;
import com.badlogic.gdx.utils.Sort;
import com.badlogic.gdx.utils.viewport.Viewport;
import com.karatesan.game.config.GameContext;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.core.SessionComponent;
import com.karatesan.game.ecs.utility.State;
import com.karatesan.game.ecs.components.combat.DelayedBoilerBlastComponent;
import com.karatesan.game.ecs.components.combat.projectile.AnomalyZoneComponent;
import com.karatesan.game.ecs.components.combat.projectile.BulletComponent;
import com.karatesan.game.ecs.components.combat.projectile.ExplosionComponent;
import com.karatesan.game.ecs.components.combat.projectile.ProjectileTemplateComponent;
import com.karatesan.game.ecs.components.tag.PendingRemovalComponent;
import com.karatesan.game.ecs.components.core.LifeTimeComponent;
import com.karatesan.game.ecs.components.perks.OmegaProtocolComponent;
import com.karatesan.game.ecs.components.perks.SiegeProtocolComponent;
import com.karatesan.game.ecs.components.physics.TransformComponent;
import com.karatesan.game.ecs.components.render.FloatingTextComponent;
import com.karatesan.game.ecs.components.render.VfxComponent;
import com.karatesan.game.ecs.components.render.VfxType;
import com.karatesan.game.ecs.components.render.VisualComponent;
import com.karatesan.game.ecs.components.render.VisualId;
import com.karatesan.game.ecs.components.stats.HealthComponent;
import com.karatesan.game.ecs.components.tag.EnemyComponent;
import com.karatesan.game.ecs.components.weapon.WeaponComponent;
import com.karatesan.game.ecs.components.weapon.WeaponStateComponent;
import com.karatesan.game.ecs.factory.EnemyType;
import com.karatesan.game.ecs.systems.core.CameraSystem;
import space.earlygrey.shapedrawer.ShapeDrawer;

import java.util.Comparator;

/**
 * 4-pass batched 2.5D isometric renderer:
 * <ol>
 *   <li>Ground plane (Y-scaled): infinite pastel floor, blood decals, ground AoEs, perk rings, marks, shadows.</li>
 *   <li>Upright 2.5D (1:1 aspect): Y-sorted XP crystals, enemies, player, and 360° hovering archetype weapon.</li>
 *   <li>Elevated combat plane (Y-scaled, shifted +WEAPON_HOVER_Z): projectiles, muzzle flashes, beams, death bursts.</li>
 *   <li>Airborne/HUD plane (1:1 aspect): ballistic blood droplets, smoke puffs, floating damage text, corner vignette.</li>
 * </ol>
 */
public class RenderSystem extends EntitySystem {

    private static final Family RENDERABLE_FAMILY = Family.all(TransformComponent.class)
        .one(VisualComponent.class, VfxComponent.class, FloatingTextComponent.class)
        .get();

    private final SpriteBatch batch;
    private final ShapeDrawer shapeDrawer;
    private final ProceduralVfxRenderer vfxRenderer;
    private final ProjectileRenderer projectileRenderer;
    private final WeaponOverlayRenderer weaponOverlayRenderer;
    private final PerkVfxRenderer perkVfxRenderer;
    private final ArenaGroundRenderer arenaGroundRenderer;
    private final ShadowRenderer shadowRenderer;
    private final UprightEntityRenderer uprightRenderer;
    private final BitmapFont bitmapFont;
    private final OrthographicCamera camera;
    private final SpriteBank spriteBank;
    private final WorldEffectsLayer effectsLayer;
    private final PostProcessPipeline postProcess = new PostProcessPipeline();
    private CameraSystem cameraSystem;
    private Viewport viewport;
    private GameContext context;

    private ImmutableArray<Entity> renderables;
    private ImmutableArray<Entity> delayedBoilerBlasts;

    // Reusable zero-GC render buckets
    private final Array<Entity> groundEntities = new Array<>(false, 64);
    private final Array<Entity> activeExplosions = new Array<>(false, 32);
    private final Array<Entity> groundVfx = new Array<>(false, 64);
    private final Array<Entity> uprightEntities = new Array<>(false, 512);
    private final Array<PlayerPoseResolver.SpritePose> uprightPoses = new Array<>(false, 512);
    private final Array<Entity> elevatedEntities = new Array<>(false, 256);
    private final Array<Entity> floatingTexts = new Array<>(false, 128);

    private final Matrix4 groundMatrix = new Matrix4();
    private final Matrix4 elevatedMatrix = new Matrix4();

    private final CharArray sharedText = new CharArray();
    private final TransformComponent tmpProjectileTransform = new TransformComponent();
    private final Vector2 tmpRecoil = new Vector2();
    private final Vector3 tmpMuzzle = new Vector3();
    private Entity cachedPlayerEntity = null;
    private int activeChronoRifts = 0;

    private final PlayerPoseResolver.ElevatedMuzzleState elevatedMuzzle =
        new PlayerPoseResolver.ElevatedMuzzleState();
    private boolean debugHitboxes = false;

    private final Comparator<Entity> yDescComparator = (e1, e2) -> {
        float y1 = Mappers.transform.get(e1).y;
        float y2 = Mappers.transform.get(e2).y;
        return Float.compare(y2, y1);
    };

    public RenderSystem(SpriteBatch batch, ShapeDrawer shapeDrawer, BitmapFont font, OrthographicCamera camera,
                        SpriteBank spriteBank, WorldEffectsLayer effectsLayer) {
        this.batch = batch;
        this.shapeDrawer = shapeDrawer;
        this.vfxRenderer = new ProceduralVfxRenderer(batch, shapeDrawer, spriteBank);
        this.projectileRenderer = new ProjectileRenderer(shapeDrawer);
        this.weaponOverlayRenderer = new WeaponOverlayRenderer(shapeDrawer);
        this.perkVfxRenderer = new PerkVfxRenderer(batch, shapeDrawer, spriteBank);
        this.arenaGroundRenderer = new ArenaGroundRenderer(batch, shapeDrawer, spriteBank);
        this.shadowRenderer = new ShadowRenderer(batch, spriteBank);
        this.uprightRenderer = new UprightEntityRenderer(batch, shapeDrawer, spriteBank);
        this.bitmapFont = font;
        this.camera = camera;
        this.spriteBank = spriteBank;
        this.effectsLayer = effectsLayer;
    }

    public void setViewport(Viewport viewport) {
        this.viewport = viewport;
    }

    public void setContext(GameContext context) {
        this.context = context;
    }

    public void resize(int screenW, int screenH) {
        postProcess.resize(screenW, screenH);
    }

    public void dispose() {
        postProcess.dispose();
    }

    @Override
    public void addedToEngine(Engine engine) {
        super.addedToEngine(engine);
        cameraSystem = engine.getSystem(CameraSystem.class);
        renderables = engine.getEntitiesFor(RENDERABLE_FAMILY);
        delayedBoilerBlasts = engine.getEntitiesFor(
            Family.all(DelayedBoilerBlastComponent.class, TransformComponent.class)
                .exclude(PendingRemovalComponent.class).get());
    }

    @Override
    public void update(float deltaTime) {
        Entity sessionEntity = context != null ? context.getSession() : null;
        SessionComponent session = sessionEntity != null ? Mappers.session.get(sessionEntity) : null;
        boolean worldActive = (session == null || session.currentState == State.PLAYING);
        float simDelta = worldActive ? deltaTime : 0f;

        if (Gdx.input != null && Gdx.input.isKeyJustPressed(Input.Keys.F3)) {
            debugHitboxes = !debugHitboxes;
        }
        if (effectsLayer != null && simDelta > 0f) {
            effectsLayer.update(simDelta);
        }

        bucketEntities(simDelta);
        Sort.instance().sort(uprightEntities, yDescComparator);
        resolveUprightPoses();
        float explosionCrowdAtten = activeExplosions.size <= 3 ? 1.0f
            : (activeExplosions.size <= 8 ? MathUtils.lerp(1.0f, 0.50f, (activeExplosions.size - 3) / 5f) : 0.42f);
        triggerNewExplosionBursts(explosionCrowdAtten);
        triggerSiegeTransitionSmoke();
        if (effectsLayer != null && simDelta > 0f) {
            updateAnomalyWorldEffects(simDelta);
        }
        PlayerPoseResolver.resolveElevatedMuzzle(
            spriteBank, cachedPlayerEntity, tmpRecoil, tmpMuzzle, elevatedMuzzle);

        float viewWidth = camera.viewportWidth * camera.zoom;
        float viewHeight = camera.viewportHeight * camera.zoom;

        IsoProjection.computeGroundMatrix(camera.combined, groundMatrix);
        IsoProjection.computeElevatedGroundMatrix(camera.combined, IsoProjection.WEAPON_HOVER_Z, elevatedMatrix);

        int fbW = viewport != null
            ? HdpiUtils.toBackBufferX(viewport.getScreenWidth())
            : Gdx.graphics.getBackBufferWidth();
        int fbH = viewport != null
            ? HdpiUtils.toBackBufferY(viewport.getScreenHeight())
            : Gdx.graphics.getBackBufferHeight();
        postProcess.ensureSize(fbW, fbH);
        boolean usePostProcess = postProcess.isReady();

        if (usePostProcess) {
            postProcess.beginScene();
        }

        renderScenePasses(viewWidth, viewHeight, explosionCrowdAtten, usePostProcess);
        if (!usePostProcess) {
            return;
        }
        postProcess.endScene();

        renderEmissivePasses(explosionCrowdAtten);

        // ── BLUR & COMPOSITE TO BACKBUFFER ───────────────────────────────────
        float chroma = effectsLayer != null ? effectsLayer.getChromaStrength() : 0f;
        float damageFlash = effectsLayer != null ? effectsLayer.getDamageFlash() : 0f;
        float lowHpPulse = computeLowHpPulse();
        postProcess.renderBlurAndComposite(batch, viewport, 0.95f, chroma, damageFlash, lowHpPulse);

        // ── SHARP WORLD FLOATING TEXT (post-composite, unbloomed) ────────────
        batch.setProjectionMatrix(camera.combined);
        batch.begin();
        renderPostWorldOverlays();
        batch.setColor(Color.WHITE);
        batch.end();
    }

    private void renderScenePasses(float viewWidth, float viewHeight, float explosionCrowdAtten,
                                   boolean usePostProcess) {
        // ── PASS 1a: GROUND PLANE (Y-foreshortened) + DECALS, CASINGS & SHADOWS ─
        batch.setProjectionMatrix(groundMatrix);
        batch.begin();
        arenaGroundRenderer.drawInfiniteFloor(camera, viewWidth, viewHeight);
        arenaGroundRenderer.drawGroundScatter(camera, viewWidth, viewHeight);
        if (effectsLayer != null) {
            effectsLayer.renderFloorDecals(batch, spriteBank);
            effectsLayer.renderSettledCasings(shapeDrawer);
        }
        renderGroundEntitiesBase();
        shadowRenderer.renderGroundContactAndCustomShadows(uprightEntities, uprightPoses);
        batch.setColor(Color.WHITE);
        batch.end();

        // ── PASS 1b: PROJECTED SPRITE SILHOUETTE CAST SHADOWS ─────────────────
        batch.setProjectionMatrix(camera.combined);
        batch.begin();
        shadowRenderer.renderProjectedSilhouetteShadows(uprightEntities, uprightPoses);
        batch.setColor(Color.WHITE);
        batch.end();

        // ── PASS 1c: GROUND STATUS OVERLAYS + ADDITIVE LIGHTS & GROUND VFX ────
        batch.setProjectionMatrix(groundMatrix);
        batch.begin();
        perkVfxRenderer.renderGroundStatusOverlays(uprightEntities);
        if (cachedPlayerEntity != null) {
            ProjectileTemplateComponent pTmpl = Mappers.template.get(cachedPlayerEntity);
            TransformComponent pTrans = Mappers.transform.get(cachedPlayerEntity);
            VisualComponent pVis = Mappers.visual.get(cachedPlayerEntity);
            if (pTmpl != null && pTmpl.armingDistance > 0f && pTrans != null) {
                weaponOverlayRenderer.renderSeekerArmingRing(pTrans.x, pTrans.y, pTmpl.armingDistance,
                    pVis != null ? pVis.stateTime : 0f);
            }
        }
        arenaGroundRenderer.renderEnemyTelegraphs(delayedBoilerBlasts, uprightEntities, false);
        renderGroundExplosionScorches(explosionCrowdAtten);
        renderGroundVfxNormal();
        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE);
        if (effectsLayer != null) {
            effectsLayer.renderGroundLights(batch, spriteBank, false);
        }
        renderGroundExplosions(false, explosionCrowdAtten);
        renderGroundVfx(false);
        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        batch.setColor(Color.WHITE);
        batch.end();

        // ── PASS 2: UPRIGHT 2.5D SPRITES (1:1 aspect, Y-sorted) ──────────────
        batch.setProjectionMatrix(camera.combined);
        batch.begin();
        for (int i = 0, n = uprightEntities.size; i < n; i++) {
            uprightRenderer.renderUprightEntity(uprightEntities.get(i), uprightPoses.get(i));
        }
        if (cachedPlayerEntity != null) {
            TransformComponent pTrans = Mappers.transform.get(cachedPlayerEntity);
            WeaponComponent pWpn = Mappers.weapon.get(cachedPlayerEntity);
            WeaponStateComponent pWs = Mappers.weaponState.get(cachedPlayerEntity);
            VisualComponent pVis = Mappers.visual.get(cachedPlayerEntity);
            if (pTrans != null && pWpn != null && pWs != null) {
                weaponOverlayRenderer.renderArchetypeDiegeticHud(pTrans.x, IsoProjection.worldToDisplayY(pTrans.y),
                    pWpn, pWs, pVis != null ? pVis.stateTime : 0f);
            }
        }
        batch.setColor(Color.WHITE);
        batch.end();

        // ── PASS 3: ELEVATED COMBAT PLANE (projectiles, drones, barrel VFX, flashes) ──
        batch.setProjectionMatrix(elevatedMatrix);
        batch.begin();
        for (int i = 0, n = elevatedEntities.size; i < n; i++) {
            Entity e = elevatedEntities.get(i);
            if (!Mappers.vfx.has(e)) {
                renderElevatedProjectile(e, false);
            }
        }
        renderPlayerOmegaElevated(false);
        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE);
        if (elevatedMuzzle.valid) {
            weaponOverlayRenderer.renderWeaponArchetypeOverlay(elevatedMuzzle, false);
        }
        for (int i = 0, n = elevatedEntities.size; i < n; i++) {
            Entity e = elevatedEntities.get(i);
            if (Mappers.vfx.has(e)) {
                vfxRenderer.renderElevatedVfx(e, elevatedMuzzle);
            }
        }
        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        batch.setColor(Color.WHITE);
        batch.end();

        // ── PASS 4: AIRBORNE BLOOD, CASINGS, SMOKE, 2.5D EXPLOSIONS & SPARKS ─
        batch.setProjectionMatrix(camera.combined);
        batch.begin();
        if (effectsLayer != null) {
            effectsLayer.renderAirborneParticles(batch, shapeDrawer, spriteBank);
            effectsLayer.renderAirborneCasings(shapeDrawer);
        }
        renderAirborneExplosions(false, false, explosionCrowdAtten);
        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE);
        renderAirborneExplosions(true, false, explosionCrowdAtten);
        if (effectsLayer != null) {
            effectsLayer.renderSparks(shapeDrawer, false);
        }
        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        if (!usePostProcess) {
            renderPostWorldOverlays();
            drawVignette(viewWidth, viewHeight);
        }
        batch.setColor(Color.WHITE);
        batch.end();
    }

    private void renderEmissivePasses(float explosionCrowdAtten) {
        // ── EMISSIVE PASS (half-res selective bloom buffer, additive only) ───
        postProcess.beginEmissive();
        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE);

        batch.setProjectionMatrix(groundMatrix);
        batch.begin();
        if (effectsLayer != null) {
            effectsLayer.renderGroundLights(batch, spriteBank, true);
        }
        renderGroundEmissives();
        renderGroundExplosions(true, explosionCrowdAtten);
        arenaGroundRenderer.renderEnemyTelegraphs(delayedBoilerBlasts, uprightEntities, true);
        renderGroundVfx(true);
        batch.setColor(Color.WHITE);
        batch.end();

        batch.setProjectionMatrix(camera.combined);
        batch.begin();
        uprightRenderer.renderXpCrystalEmissives(uprightEntities);
        renderAirborneExplosions(true, true, explosionCrowdAtten);
        if (effectsLayer != null) {
            effectsLayer.renderSparks(shapeDrawer, true);
        }
        batch.setColor(Color.WHITE);
        batch.end();

        batch.setProjectionMatrix(elevatedMatrix);
        batch.begin();
        renderPlayerOmegaElevated(true);
        if (elevatedMuzzle.valid) {
            weaponOverlayRenderer.renderWeaponArchetypeOverlay(elevatedMuzzle, true);
        }
        for (int i = 0, n = elevatedEntities.size; i < n; i++) {
            Entity e = elevatedEntities.get(i);
            if (Mappers.vfx.has(e)) {
                vfxRenderer.renderElevatedVfx(e, elevatedMuzzle);
            } else {
                renderElevatedProjectile(e, true);
            }
        }
        batch.setColor(Color.WHITE);
        batch.end();

        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        postProcess.endEmissive();
    }

    private void renderPostWorldOverlays() {
        if (debugHitboxes) {
            DebugHitboxRenderer.render(shapeDrawer, uprightEntities, elevatedEntities, cachedPlayerEntity,
                elevatedMuzzle);
        }
        renderAllFloatingTexts();
    }

    private void renderAllFloatingTexts() {
        for (int i = 0, n = floatingTexts.size; i < n; i++) {
            Entity entity = floatingTexts.get(i);
            FloatingTextComponent text = Mappers.floatingText.get(entity);
            TransformComponent transform = Mappers.transform.get(entity);
            if (text != null && transform != null) {
                renderFloatingText(text, transform);
            }
        }
    }

    private float computeLowHpPulse() {
        if (cachedPlayerEntity == null) return 0f;
        HealthComponent hp = Mappers.health.get(cachedPlayerEntity);
        if (hp == null || hp.maxHp <= 0f) return 0f;
        float ratio = hp.currentHp / hp.maxHp;
        if (ratio >= 0.30f) return 0f;
        VisualComponent pv = Mappers.visual.get(cachedPlayerEntity);
        float t = pv != null ? pv.stateTime : 0f;
        float severity = 1f - MathUtils.clamp(ratio / 0.30f, 0f, 1f);
        return severity * (0.55f + 0.45f * MathUtils.sin(t * 6.5f));
    }

    /** Resolves each upright entity's sprite pose once per frame for Pass 1a, Pass 1b, and Pass 2. */
    private void resolveUprightPoses() {
        int n = uprightEntities.size;
        while (uprightPoses.size < n) {
            uprightPoses.add(new PlayerPoseResolver.SpritePose());
        }
        for (int i = 0; i < n; i++) {
            Entity entity = uprightEntities.get(i);
            VisualComponent visual = Mappers.visual.get(entity);
            PlayerPoseResolver.SpritePose pose = uprightPoses.get(i);
            if (visual.id == VisualId.ENEMY) {
                TransformComponent transform = Mappers.transform.get(entity);
                EnemyComponent enemy = Mappers.enemy.get(entity);
                EnemyType type = enemy != null ? enemy.type : EnemyType.STANDARD;
                float dispY = IsoProjection.worldToDisplayY(transform.y);
                PlayerPoseResolver.resolveEnemyPose(spriteBank, entity, transform, visual, enemy, type, dispY, pose);
            } else if (visual.id == VisualId.PLAYER) {
                TransformComponent transform = Mappers.transform.get(entity);
                float dispY = IsoProjection.worldToDisplayY(transform.y);
                SiegeProtocolComponent siege = Mappers.siegeProtocol.get(entity);
                if (siege != null && siege.deployed) {
                    PlayerPoseResolver.resolvePlayerSiegePose(
                        spriteBank, entity, transform, visual, siege, dispY, tmpRecoil, pose);
                } else {
                    PlayerPoseResolver.resolvePlayerNormalPose(
                        spriteBank, entity, transform, visual, dispY, tmpRecoil, pose);
                }
            } else {
                pose.hasSprite = false;
                pose.region = null;
            }
        }
    }

    private void bucketEntities(float deltaTime) {
        groundEntities.clear();
        activeExplosions.clear();
        groundVfx.clear();
        uprightEntities.clear();
        elevatedEntities.clear();
        floatingTexts.clear();
        cachedPlayerEntity = null;
        activeChronoRifts = 0;

        if (renderables == null) return;

        for (int i = 0, n = renderables.size(); i < n; i++) {
            Entity entity = renderables.get(i);
            VfxComponent vfx = Mappers.vfx.get(entity);
            if (vfx != null) {
                if (vfx.type == VfxType.SHOCKWAVE_RING || vfx.type == VfxType.CRYO_SHATTER
                    || vfx.type == VfxType.SIEGE_REPULSE || vfx.type == VfxType.CANNON_SHOCKWAVE) {
                    groundVfx.add(entity);
                } else {
                    elevatedEntities.add(entity);
                }
                continue;
            }

            VisualComponent visual = Mappers.visual.get(entity);
            if (visual != null) {
                PlayerPoseResolver.advanceVisualAnimation(spriteBank, entity, visual, deltaTime);
                switch (visual.id) {
                    case ANOMALY_ZONE -> {
                        groundEntities.add(entity);
                        AnomalyZoneComponent z = Mappers.anomalyZone.get(entity);
                        if (z != null && z.type == AnomalyZoneComponent.AnomalyType.FROST_RING) {
                            activeChronoRifts++;
                        }
                    }
                    case BULLET_TRAIL, PROXIMITY_MINE -> groundEntities.add(entity);
                    case EXPLOSION -> activeExplosions.add(entity);
                    case XP_CRYSTAL, ENEMY -> uprightEntities.add(entity);
                    case PLAYER -> {
                        cachedPlayerEntity = entity;
                        uprightEntities.add(entity);
                    }
                    default -> elevatedEntities.add(entity);
                }
                continue;
            }

            if (Mappers.floatingText.has(entity)) {
                floatingTexts.add(entity);
            }
        }
    }

    private void renderGroundEntitiesBase() {
        // Draw trails and anomaly zones before mines (explosions draw additively in Pass 1c)
        for (int pass = 0; pass < 2; pass++) {
            for (int i = 0, n = groundEntities.size; i < n; i++) {
                Entity entity = groundEntities.get(i);
                VisualComponent visual = Mappers.visual.get(entity);
                TransformComponent transform = Mappers.transform.get(entity);
                boolean isBase = (visual.id == VisualId.ANOMALY_ZONE || visual.id == VisualId.BULLET_TRAIL);
                if ((pass == 0 && !isBase) || (pass == 1 && isBase)) continue;

                switch (visual.id) {
                    case BULLET_TRAIL -> perkVfxRenderer.renderBulletTrail(
                        Mappers.trailSegment.get(entity), Mappers.lifeTime.get(entity), false);
                    case ANOMALY_ZONE -> perkVfxRenderer.renderAnomalyZone(
                        transform, Mappers.anomalyZone.get(entity),
                        Mappers.lifeTime.get(entity), visual.stateTime, false);
                    case PROXIMITY_MINE -> {
                        shadowRenderer.drawMineShadow(transform.x, transform.y);
                        perkVfxRenderer.renderProximityMine(
                            transform, Mappers.proximityMine.get(entity), visual.stateTime, false);
                    }
                    default -> {}
                }
            }
        }
    }

    private void updateAnomalyWorldEffects(float dt) {
        float riftRate = 24f / Math.max(1f, 0.55f + 0.45f * activeChronoRifts);

        for (int i = 0, n = groundEntities.size; i < n; i++) {
            Entity entity = groundEntities.get(i);
            VisualComponent visual = Mappers.visual.get(entity);
            if (visual == null || visual.id != VisualId.ANOMALY_ZONE) continue;
            AnomalyZoneComponent zone = Mappers.anomalyZone.get(entity);
            TransformComponent t = Mappers.transform.get(entity);
            if (zone == null || t == null || zone.radius <= 0f) continue;

            switch (zone.type) {
                case FROST_RING -> {
                    zone.mistEmitAccum += dt * riftRate;
                    int emit = (int) zone.mistEmitAccum;
                    if (emit > 0) {
                        if (emit > 4) emit = 4;
                        zone.mistEmitAccum -= emit;
                        effectsLayer.spawnChronoRiftMist(t.x, t.y, zone.radius, emit);
                    }
                }
                case GRAVITY_WELL -> {
                    float charge = zone.getChargeRatio();
                    effectsLayer.applyAnomalySuction(t.x, t.y, zone.radius,
                        210f + 180f * charge, 140f + 110f * charge, charge > 0.45f, dt);
                }
                case PARADOX_COLLAPSE -> effectsLayer.applyAnomalySuction(
                    t.x, t.y, zone.radius * 1.2f, 560f, 340f, true, dt);
            }
        }
    }

    private void triggerSiegeTransitionSmoke() {
        if (cachedPlayerEntity == null || effectsLayer == null) return;
        SiegeProtocolComponent siege = Mappers.siegeProtocol.get(cachedPlayerEntity);
        if (siege == null) return;
        TransformComponent pt = Mappers.transform.get(cachedPlayerEntity);
        if (pt == null) return;
        if (siege.deploySmokePending) {
            siege.deploySmokePending = false;
            effectsLayer.spawnSiegeTransitionSmoke(pt.x, pt.y, true);
        } else if (siege.undeploySmokePending) {
            siege.undeploySmokePending = false;
            effectsLayer.spawnSiegeTransitionSmoke(pt.x, pt.y, false);
        }
    }

    private void triggerNewExplosionBursts(float crowdAtten) {
        int count = activeExplosions.size;
        if (count == 0) return;
        if (count > 1) {
            Sort.instance().sort(activeExplosions, yDescComparator);
        }
        boolean shookThisFrame = false;
        for (int i = 0; i < count; i++) {
            Entity entity = activeExplosions.get(i);
            ExplosionComponent exp = Mappers.explosionTag.get(entity);
            if (exp == null || exp.visualBurstSpawned) continue;
            exp.visualBurstSpawned = true;

            TransformComponent transform = Mappers.transform.get(entity);
            if (transform == null) continue;
            float radius = Math.max(12f, transform.size * 0.5f);

            if (effectsLayer != null) {
                effectsLayer.spawnExplosionBurst(transform.x, transform.y, radius, crowdAtten, count);
            }
            if (!shookThisFrame && cameraSystem != null) {
                shookThisFrame = true;
                float shakeScale = MathUtils.clamp(radius / 80f, 0.75f, 1.35f);
                cameraSystem.triggerShake(0.15f, 4.4f * shakeScale * (count <= 3 ? 1.0f : 0.72f));
            }
        }
    }

    private void renderGroundExplosionScorches(float crowdAtten) {
        for (int i = 0, n = activeExplosions.size; i < n; i++) {
            Entity e = activeExplosions.get(i);
            LifeTimeComponent life = Mappers.lifeTime.get(e);
            float progress = (life != null && life.maxTime > 0f) ? MathUtils.clamp(1f - life.timer / life.maxTime, 0f, 1f) : 0.5f;
            vfxRenderer.renderExplosionScorch(Mappers.transform.get(e), Mappers.explosionTag.get(e), progress, crowdAtten);
        }
    }

    private void renderGroundExplosions(boolean emissivePass, float crowdAtten) {
        for (int i = 0, n = activeExplosions.size; i < n; i++) {
            Entity e = activeExplosions.get(i);
            LifeTimeComponent life = Mappers.lifeTime.get(e);
            float progress = (life != null && life.maxTime > 0f) ? MathUtils.clamp(1f - life.timer / life.maxTime, 0f, 1f) : 0.5f;
            vfxRenderer.renderExplosionGround(Mappers.transform.get(e), progress, emissivePass, crowdAtten);
        }
    }

    private void renderAirborneExplosions(boolean flashPass, boolean emissivePass, float crowdAtten) {
        for (int i = 0, n = activeExplosions.size; i < n; i++) {
            Entity e = activeExplosions.get(i);
            LifeTimeComponent life = Mappers.lifeTime.get(e);
            float progress = (life != null && life.maxTime > 0f) ? MathUtils.clamp(1f - life.timer / life.maxTime, 0f, 1f) : 0.5f;
            TransformComponent t = Mappers.transform.get(e);
            ExplosionComponent exp = Mappers.explosionTag.get(e);
            if (flashPass) {
                vfxRenderer.renderExplosionFlash(t, exp, progress, emissivePass, crowdAtten);
            } else {
                vfxRenderer.renderExplosionFireball(t, exp, progress, crowdAtten);
            }
        }
        for (int i = 0, n = groundVfx.size; i < n; i++) {
            Entity e = groundVfx.get(i);
            VfxComponent vfx = Mappers.vfx.get(e);
            if (vfx == null || vfx.type != VfxType.CANNON_SHOCKWAVE) continue;
            LifeTimeComponent life = Mappers.lifeTime.get(e);
            float progress = (life != null && life.maxTime > 0f) ? MathUtils.clamp(1f - life.timer / life.maxTime, 0f, 1f) : 0f;
            TransformComponent t = Mappers.transform.get(e);
            if (flashPass) {
                vfxRenderer.renderCannonShockwaveFlash(t, vfx, progress, emissivePass, crowdAtten);
            } else {
                vfxRenderer.renderCannonShockwaveFireball(t, vfx, progress, crowdAtten);
            }
        }
    }

    private void renderGroundEmissives() {
        for (int i = 0, n = groundEntities.size; i < n; i++) {
            Entity entity = groundEntities.get(i);
            VisualComponent visual = Mappers.visual.get(entity);
            TransformComponent transform = Mappers.transform.get(entity);
            switch (visual.id) {
                case BULLET_TRAIL -> perkVfxRenderer.renderBulletTrail(
                    Mappers.trailSegment.get(entity), Mappers.lifeTime.get(entity), true);
                case ANOMALY_ZONE -> perkVfxRenderer.renderAnomalyZone(
                    transform, Mappers.anomalyZone.get(entity),
                    Mappers.lifeTime.get(entity), visual.stateTime, true);
                case PROXIMITY_MINE -> perkVfxRenderer.renderProximityMine(
                    transform, Mappers.proximityMine.get(entity), visual.stateTime, true);
                default -> {}
            }
        }
        if (cachedPlayerEntity != null) {
            OmegaProtocolComponent omega = Mappers.omegaProtocol.get(cachedPlayerEntity);
            if (omega != null) {
                TransformComponent pt = Mappers.transform.get(cachedPlayerEntity);
                VisualComponent pv = Mappers.visual.get(cachedPlayerEntity);
                if (pt != null && pv != null) {
                    perkVfxRenderer.renderOmegaGroundEffect(pt, omega, pv.stateTime,
                        pt.size * IsoProjection.PLAYER_VISUAL_RING_SCALE, true);
                }
            }
        }
    }

    private void renderPlayerOmegaElevated(boolean emissivePass) {
        if (cachedPlayerEntity == null) return;
        OmegaProtocolComponent omega = Mappers.omegaProtocol.get(cachedPlayerEntity);
        if (omega == null) return;
        TransformComponent pt = Mappers.transform.get(cachedPlayerEntity);
        VisualComponent pv = Mappers.visual.get(cachedPlayerEntity);
        if (pt != null && pv != null) {
            perkVfxRenderer.renderOmegaElevatedEffect(pt, omega, pv.stateTime, emissivePass);
        }
    }

    private void renderGroundVfxNormal() {
        for (int i = 0, n = groundVfx.size; i < n; i++) {
            Entity entity = groundVfx.get(i);
            VfxComponent vfx = Mappers.vfx.get(entity);
            if (vfx == null) continue;
            if (vfx.type != VfxType.SIEGE_REPULSE && vfx.type != VfxType.CANNON_SHOCKWAVE) continue;
            TransformComponent transform = Mappers.transform.get(entity);
            LifeTimeComponent life = Mappers.lifeTime.get(entity);
            float progress = (life != null && life.maxTime > 0f)
                ? MathUtils.clamp(1f - life.timer / life.maxTime, 0f, 1f)
                : 0f;
            if (vfx.type == VfxType.SIEGE_REPULSE) {
                vfxRenderer.renderSiegeRepulse(transform, vfx, progress, true, false);
            } else {
                vfxRenderer.renderCannonShockwaveScorch(transform, vfx, progress);
            }
        }
    }

    private void renderGroundVfx(boolean emissivePass) {
        for (int i = 0, n = groundVfx.size; i < n; i++) {
            Entity entity = groundVfx.get(i);
            TransformComponent transform = Mappers.transform.get(entity);
            VfxComponent vfx = Mappers.vfx.get(entity);
            LifeTimeComponent life = Mappers.lifeTime.get(entity);
            float progress = (life != null && life.maxTime > 0f)
                ? MathUtils.clamp(1f - life.timer / life.maxTime, 0f, 1f)
                : 0f;
            if (vfx.type == VfxType.SIEGE_REPULSE) {
                vfxRenderer.renderSiegeRepulse(transform, vfx, progress, false, emissivePass);
            } else if (vfx.type == VfxType.CANNON_SHOCKWAVE) {
                vfxRenderer.renderCannonShockwaveGround(transform, vfx, progress, emissivePass);
            } else {
                vfxRenderer.renderVfx(transform, vfx, progress);
            }
        }
    }

    private void renderElevatedProjectile(Entity entity, boolean emissivePass) {
        VisualComponent visual = Mappers.visual.get(entity);
        if (visual == null) return;
        TransformComponent transform = Mappers.transform.get(entity);
        BulletComponent bullet = Mappers.bullet.get(entity);
        TransformComponent drawTransform = ProjectileRenderer.resolveElevatedTransform(
            transform, bullet, tmpProjectileTransform);
        projectileRenderer.renderElevatedProjectile(entity, visual, bullet, drawTransform, emissivePass);
        weaponOverlayRenderer.renderMissileArmingIndicator(drawTransform, bullet, emissivePass);
    }

    private void renderFloatingText(FloatingTextComponent text, TransformComponent transform) {
        sharedText.clear();
        if (text.text != null) {
            sharedText.append(text.text);
        } else {
            sharedText.append(text.damageValue);
        }

        bitmapFont.setColor(text.color);
        bitmapFont.getData().setScale(text.scale * 0.5f);
        bitmapFont.draw(batch, sharedText, transform.x, IsoProjection.worldToDisplayY(transform.y) + text.zOffset);

        bitmapFont.setColor(Color.WHITE);
        bitmapFont.getData().setScale(1f);
    }


    private void drawVignette(float viewWidth, float viewHeight) {
        Texture vig = spriteBank.vignetteTexture;
        if (vig == null) return;
        float x = camera.position.x - viewWidth * 0.5f;
        float y = camera.position.y - viewHeight * 0.5f;
        batch.setColor(Color.WHITE);
        batch.draw(vig, x, y, viewWidth, viewHeight);
    }
}
