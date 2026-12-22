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
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureAtlas;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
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
import com.karatesan.game.ecs.components.combat.projectile.BulletComponent;
import com.karatesan.game.ecs.components.combat.projectile.ProjectileTemplateComponent;
import com.karatesan.game.ecs.components.tag.PendingRemovalComponent;
import com.karatesan.game.ecs.components.core.LifeTimeComponent;
import com.karatesan.game.ecs.components.perks.OmegaProtocolComponent;
import com.karatesan.game.ecs.components.perks.SiegeProtocolComponent;
import com.karatesan.game.ecs.components.physics.HitboxComponent;
import com.karatesan.game.ecs.components.physics.InputComponent;
import com.karatesan.game.ecs.components.physics.MovementComponent;
import com.karatesan.game.ecs.components.physics.TransformComponent;
import com.karatesan.game.ecs.components.physics.VelocityComponent;
import com.karatesan.game.ecs.components.render.FloatingTextComponent;
import com.karatesan.game.ecs.components.render.VfxComponent;
import com.karatesan.game.ecs.components.render.VfxType;
import com.karatesan.game.ecs.components.render.VisualComponent;
import com.karatesan.game.ecs.components.render.VisualId;
import com.karatesan.game.ecs.components.render.WeaponVisualType;
import com.karatesan.game.ecs.components.stats.HealthComponent;
import com.karatesan.game.ecs.components.tag.EnemyComponent;
import com.karatesan.game.ecs.components.weapon.WeaponComponent;
import com.karatesan.game.ecs.components.weapon.WeaponStateComponent;
import com.karatesan.game.ecs.factory.EnemyType;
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

    private static final float FLOOR_TILE_SCALE = 0.36f;
    private static final float FLOOR_ALT_LAYER_RATIO = 1.67f;
    private static final float FLOOR_ALT_COLOR = Color.toFloatBits(1f, 1f, 1f, 0.42f);
    private static final float MACRO_WASH_RATIO = 3.73f;
    private static final float SCATTER_CELL_SIZE = 180f;
    static final float CHAR_SPRITE_SCALE = 1.65f;
    private static final float WEAPON_SPRITE_SCALE = 1.0f;

    // Death's Door faded-pastel fallback palette
    private static final Color PLAYER_FALLBACK_BODY = new Color(0.86f, 0.89f, 0.92f, 1f);
    private static final Color PLAYER_FALLBACK_CLOAK = new Color(0.32f, 0.37f, 0.48f, 1f);
    private static final Color PLAYER_VISOR_COLOR = new Color(0.45f, 0.86f, 0.92f, 1f);

    private static final Color STD_FALLBACK = new Color(0.82f, 0.67f, 0.63f, 1f);
    private static final Color SWARM_FALLBACK = new Color(0.88f, 0.47f, 0.48f, 1f);
    private static final Color TANK_FALLBACK = new Color(0.46f, 0.54f, 0.72f, 1f);
    private static final Color BOILER_FALLBACK = new Color(0.65f, 0.39f, 0.24f, 1f);   // tarnished copper #A6633C
    private static final Color GUNNER_FALLBACK = new Color(0.32f, 0.15f, 0.17f, 1f);   // muted burgundy #4A2328
    private static final Color CHARGER_FALLBACK = new Color(0.18f, 0.20f, 0.24f, 1f);  // dark cast iron #282C33

    private static final Color BULLET_BASIC_HALO = new Color(1.0f, 0.86f, 0.55f, 0.38f);
    private static final Color BULLET_BASIC_CORE = new Color(1.0f, 0.96f, 0.84f, 1f);
    private static final Color XP_FALLBACK_COLOR = new Color(0.56f, 0.88f, 0.82f, 1f);

    private static final Family RENDERABLE_FAMILY = Family.all(TransformComponent.class)
        .one(VisualComponent.class, VfxComponent.class, FloatingTextComponent.class)
        .get();

    private final SpriteBatch batch;
    private final ShapeDrawer shapeDrawer;
    private final ProceduralVfxRenderer vfxRenderer;
    private final ShadowRenderer shadowRenderer;
    private final ShadowRenderer.SpritePose renderPose = new ShadowRenderer.SpritePose();
    private final BitmapFont bitmapFont;
    private final OrthographicCamera camera;
    private final SpriteBank spriteBank;
    private final WorldEffectsLayer effectsLayer;
    private final PostProcessPipeline postProcess = new PostProcessPipeline();
    private Viewport viewport;
    private GameContext context;

    private ImmutableArray<Entity> renderables;
    private ImmutableArray<Entity> delayedBoilerBlasts;

    // Reusable zero-GC render buckets
    private final Array<Entity> groundEntities = new Array<>(false, 64);
    private final Array<Entity> groundVfx = new Array<>(false, 64);
    private final Array<Entity> uprightEntities = new Array<>(false, 512);
    private final Array<Entity> elevatedEntities = new Array<>(false, 256);
    private final Array<Entity> floatingTexts = new Array<>(false, 128);

    private final Matrix4 groundMatrix = new Matrix4();
    private final Matrix4 elevatedMatrix = new Matrix4();

    private final CharArray sharedText = new CharArray();
    private final Color statusTint = new Color();
    private final Color workColor = new Color();
    private final TransformComponent renderScratchTransform = new TransformComponent();
    private final Vector2 tmpRecoil = new Vector2();
    private final Vector3 tmpMuzzle = new Vector3();
    private final float[] floorAltVertices = new float[20];
    private final float[] chargerLaneVerts = new float[8];
    private Entity cachedPlayerEntity = null;
    private float lastDeltaTime = 0f;

    // Cached per-frame elevated player muzzle coordinates for barrel archetype overlays
    private boolean hasElevatedMuzzle = false;
    private float elevMuzzleX = 0f;
    private float elevMuzzleY = 0f;
    private float elevMuzzleAimDeg = 0f;
    private WeaponVisualType elevMuzzleType = WeaponVisualType.BASIC;
    private float elevMuzzleHeat = 0f;
    private float elevMuzzleStateTime = 0f;
    private boolean elevMuzzleSiegeDeployed = false;
    private float elevLaserCursorDist = 220f;
    private boolean elevMuzzleIsCharging = false;
    private float elevMuzzleChargeProgress = 0f;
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
        this.vfxRenderer = new ProceduralVfxRenderer(shapeDrawer);
        this.shadowRenderer = new ShadowRenderer(batch, spriteBank);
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

        this.lastDeltaTime = simDelta;
        if (Gdx.input != null && Gdx.input.isKeyJustPressed(Input.Keys.F3)) {
            debugHitboxes = !debugHitboxes;
        }
        if (effectsLayer != null && simDelta > 0f) {
            effectsLayer.update(simDelta);
        }

        bucketEntities(simDelta);
        resolvePlayerMuzzleForElevatedPlane();

        float viewWidth = camera.viewportWidth * camera.zoom;
        float viewHeight = camera.viewportHeight * camera.zoom;

        IsoProjection.computeGroundMatrix(camera.combined, groundMatrix);
        IsoProjection.computeElevatedGroundMatrix(camera.combined, IsoProjection.WEAPON_HOVER_Z, elevatedMatrix);

        int fbW = viewport != null ? viewport.getScreenWidth() : Gdx.graphics.getBackBufferWidth();
        int fbH = viewport != null ? viewport.getScreenHeight() : Gdx.graphics.getBackBufferHeight();
        postProcess.ensureSize(fbW, fbH);
        boolean usePostProcess = postProcess.isReady();

        if (usePostProcess) {
            postProcess.beginScene();
        }

        // ── PASS 1a: GROUND PLANE (Y-foreshortened) + DECALS, CASINGS & SHADOWS ─
        batch.setProjectionMatrix(groundMatrix);
        batch.begin();
        drawInfiniteFloor(viewWidth, viewHeight);
        drawGroundScatter(viewWidth, viewHeight);
        if (effectsLayer != null) {
            effectsLayer.renderFloorDecals(batch, spriteBank);
            effectsLayer.renderSettledCasings(shapeDrawer);
        }
        renderGroundEntitiesBase();
        shadowRenderer.renderGroundContactAndCustomShadows(uprightEntities);
        batch.setColor(Color.WHITE);
        batch.end();

        // ── PASS 1b: PROJECTED SPRITE SILHOUETTE CAST SHADOWS ─────────────────
        batch.setProjectionMatrix(camera.combined);
        batch.begin();
        shadowRenderer.renderProjectedSilhouetteShadows(uprightEntities);
        batch.setColor(Color.WHITE);
        batch.end();

        // ── PASS 1c: GROUND STATUS OVERLAYS + ADDITIVE LIGHTS & GROUND VFX ────
        batch.setProjectionMatrix(groundMatrix);
        batch.begin();
        renderGroundStatusOverlays();
        if (cachedPlayerEntity != null) {
            ProjectileTemplateComponent pTmpl = Mappers.template.get(cachedPlayerEntity);
            TransformComponent pTrans = Mappers.transform.get(cachedPlayerEntity);
            VisualComponent pVis = Mappers.visual.get(cachedPlayerEntity);
            if (pTmpl != null && pTmpl.armingDistance > 0f && pTrans != null) {
                vfxRenderer.renderSeekerArmingRing(pTrans.x, pTrans.y, pTmpl.armingDistance,
                    pVis != null ? pVis.stateTime : 0f);
            }
        }
        renderEnemyTelegraphs(false);
        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE);
        if (effectsLayer != null) {
            effectsLayer.renderGroundLights(batch, spriteBank, false);
        }
        renderGroundExplosions();
        renderGroundVfx();
        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        batch.setColor(Color.WHITE);
        batch.end();

        // ── PASS 2: UPRIGHT 2.5D SPRITES (1:1 aspect, Y-sorted) ──────────────
        Sort.instance().sort(uprightEntities, yDescComparator);
        batch.setProjectionMatrix(camera.combined);
        batch.begin();
        for (int i = 0, n = uprightEntities.size; i < n; i++) {
            renderUprightEntity(uprightEntities.get(i));
        }
        if (cachedPlayerEntity != null) {
            TransformComponent pTrans = Mappers.transform.get(cachedPlayerEntity);
            WeaponComponent pWpn = Mappers.weapon.get(cachedPlayerEntity);
            WeaponStateComponent pWs = Mappers.weaponState.get(cachedPlayerEntity);
            VisualComponent pVis = Mappers.visual.get(cachedPlayerEntity);
            if (pTrans != null && pWpn != null && pWs != null) {
                vfxRenderer.renderArchetypeDiegeticHud(pTrans.x, IsoProjection.worldToDisplayY(pTrans.y),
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
        if (hasElevatedMuzzle) {
            vfxRenderer.renderWeaponArchetypeOverlay(elevMuzzleX, elevMuzzleY, elevMuzzleAimDeg,
                elevMuzzleType, elevMuzzleHeat, elevMuzzleStateTime, elevMuzzleSiegeDeployed,
                elevLaserCursorDist, elevMuzzleIsCharging, elevMuzzleChargeProgress, false);
        }
        for (int i = 0, n = elevatedEntities.size; i < n; i++) {
            Entity e = elevatedEntities.get(i);
            if (Mappers.vfx.has(e)) {
                renderElevatedVfx(e);
            }
        }
        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        batch.setColor(Color.WHITE);
        batch.end();

        // ── PASS 4: AIRBORNE BLOOD, CASINGS, SMOKE & ADDITIVE SPARKS ─────────
        batch.setProjectionMatrix(camera.combined);
        batch.begin();
        if (effectsLayer != null) {
            effectsLayer.renderAirborneParticles(batch, shapeDrawer, spriteBank);
            effectsLayer.renderAirborneCasings(shapeDrawer);
            batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE);
            effectsLayer.renderSparks(shapeDrawer, false);
            batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        }
        if (!usePostProcess) {
            if (debugHitboxes) {
                renderDebugHitboxes();
            }
            renderAllFloatingTexts();
            drawVignette(viewWidth, viewHeight);
            batch.setColor(Color.WHITE);
            batch.end();
            return;
        }
        batch.setColor(Color.WHITE);
        batch.end();

        postProcess.endScene();

        // ── EMISSIVE PASS (half-res selective bloom buffer, additive only) ───
        postProcess.beginEmissive();
        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE);

        batch.setProjectionMatrix(groundMatrix);
        batch.begin();
        if (effectsLayer != null) {
            effectsLayer.renderGroundLights(batch, spriteBank, true);
        }
        renderGroundEmissives();
        renderEnemyTelegraphs(true);
        renderGroundVfx();
        batch.setColor(Color.WHITE);
        batch.end();

        batch.setProjectionMatrix(camera.combined);
        batch.begin();
        renderXpCrystalEmissives();
        if (effectsLayer != null) {
            effectsLayer.renderSparks(shapeDrawer, true);
        }
        batch.setColor(Color.WHITE);
        batch.end();

        batch.setProjectionMatrix(elevatedMatrix);
        batch.begin();
        renderPlayerOmegaElevated(true);
        if (hasElevatedMuzzle) {
            vfxRenderer.renderWeaponArchetypeOverlay(elevMuzzleX, elevMuzzleY, elevMuzzleAimDeg,
                elevMuzzleType, elevMuzzleHeat, elevMuzzleStateTime, elevMuzzleSiegeDeployed,
                elevLaserCursorDist, elevMuzzleIsCharging, elevMuzzleChargeProgress, true);
        }
        for (int i = 0, n = elevatedEntities.size; i < n; i++) {
            Entity e = elevatedEntities.get(i);
            if (Mappers.vfx.has(e)) {
                renderElevatedVfx(e);
            } else {
                renderElevatedProjectile(e, true);
            }
        }
        batch.setColor(Color.WHITE);
        batch.end();

        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        postProcess.endEmissive();

        // ── BLUR & COMPOSITE TO BACKBUFFER ───────────────────────────────────
        float chroma = effectsLayer != null ? effectsLayer.getChromaStrength() : 0f;
        float damageFlash = effectsLayer != null ? effectsLayer.getDamageFlash() : 0f;
        float lowHpPulse = computeLowHpPulse();
        postProcess.renderBlurAndComposite(batch, viewport, 0.95f, chroma, damageFlash, lowHpPulse);

        // ── SHARP WORLD FLOATING TEXT (post-composite, unbloomed) ────────────
        batch.setProjectionMatrix(camera.combined);
        batch.begin();
        if (debugHitboxes) {
            renderDebugHitboxes();
        }
        renderAllFloatingTexts();
        batch.setColor(Color.WHITE);
        batch.end();
    }

    private void renderDebugHitboxes() {
        final float lineW = 1.25f;
        // Enemies: amber ground circle + green display-space vertical capsule
        for (int i = 0, n = uprightEntities.size; i < n; i++) {
            Entity e = uprightEntities.get(i);
            if (!Mappers.enemy.has(e)) continue;
            TransformComponent t = Mappers.transform.get(e);
            HitboxComponent hb = Mappers.hitbox.get(e);
            if (t == null || hb == null) continue;

            float eyDisp = IsoProjection.worldToDisplayY(t.y);
            shapeDrawer.setColor(1f, 0.72f, 0.16f, 0.70f);
            shapeDrawer.ellipse(t.x, eyDisp, hb.radius, hb.radius * IsoProjection.Y_SCALE, 0f, lineW);

            float bR = hb.bodyRadius > 0f ? hb.bodyRadius : hb.radius;
            float bMinZ = hb.bodyMinZ;
            float bMaxZ = hb.bodyMaxZ > hb.bodyMinZ ? hb.bodyMaxZ : hb.radius * 2f;
            float halfSpan = (bMaxZ - bMinZ) * 0.5f;
            float capInset = Math.min(bR, halfSpan);
            float capBotY = eyDisp + bMinZ + capInset;
            float capTopY = eyDisp + bMaxZ - capInset;

            shapeDrawer.setColor(0.22f, 1f, 0.42f, 0.85f);
            shapeDrawer.circle(t.x, capBotY, bR, lineW);
            if (capTopY > capBotY + 0.5f) {
                shapeDrawer.circle(t.x, capTopY, bR, lineW);
                shapeDrawer.line(t.x - bR, capBotY, t.x - bR, capTopY, lineW);
                shapeDrawer.line(t.x + bR, capBotY, t.x + bR, capTopY, lineW);
            }
        }

        // Player: cyan ground circle + compact torso hurtbox + white aim reference line
        if (cachedPlayerEntity != null) {
            TransformComponent pt = Mappers.transform.get(cachedPlayerEntity);
            HitboxComponent phb = Mappers.hitbox.get(cachedPlayerEntity);
            if (pt != null && phb != null) {
                SiegeProtocolComponent siege = Mappers.siegeProtocol.get(cachedPlayerEntity);
                boolean siegeDeployed = siege != null && siege.deployed;
                float pyDisp = IsoProjection.worldToDisplayY(pt.y);
                float hoverZ = IsoProjection.activeHoverZ(siegeDeployed);

                shapeDrawer.setColor(0.22f, 0.92f, 1f, 0.85f);
                shapeDrawer.ellipse(pt.x, pyDisp, phb.radius, phb.radius * IsoProjection.Y_SCALE, 0f, lineW);
                shapeDrawer.ellipse(pt.x, pyDisp + hoverZ, phb.radius, phb.radius * IsoProjection.Y_SCALE, 0f, lineW);
            }

            InputComponent input = Mappers.input.get(cachedPlayerEntity);
            if (hasElevatedMuzzle && input != null && input.hasMouseDisp) {
                float mxDisp = elevMuzzleX;
                float myDisp = IsoProjection.worldToDisplayY(elevMuzzleY) + IsoProjection.WEAPON_HOVER_Z;
                shapeDrawer.setColor(1f, 1f, 1f, 0.45f);
                shapeDrawer.line(mxDisp, myDisp, input.mouseDispX, input.mouseDispY, 1.0f);
                shapeDrawer.setColor(1f, 1f, 1f, 0.90f);
                shapeDrawer.line(mxDisp - 4f, myDisp, mxDisp + 4f, myDisp, 1.2f);
                shapeDrawer.line(mxDisp, myDisp - 4f, mxDisp, myDisp + 4f, 1.2f);
                shapeDrawer.line(input.mouseDispX - 5f, input.mouseDispY, input.mouseDispX + 5f, input.mouseDispY, 1.2f);
                shapeDrawer.line(input.mouseDispX, input.mouseDispY - 5f, input.mouseDispX, input.mouseDispY + 5f, 1.2f);
            }
        }

        // Active player projectiles: magenta exact display collision circles
        shapeDrawer.setColor(1f, 0.22f, 0.88f, 0.90f);
        for (int i = 0, n = elevatedEntities.size; i < n; i++) {
            Entity e = elevatedEntities.get(i);
            BulletComponent bComp = Mappers.bullet.get(e);
            if (bComp == null) continue;
            TransformComponent bt = Mappers.transform.get(e);
            HitboxComponent bhb = Mappers.hitbox.get(e);
            if (bt == null || bhb == null) continue;
            float byDisp = IsoProjection.worldToDisplayY(bt.y) + bComp.spawnVisualZ;
            shapeDrawer.circle(bt.x, byDisp, Math.max(2f, bhb.radius), lineW);
        }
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

    private void resolvePlayerMuzzleForElevatedPlane() {
        hasElevatedMuzzle = false;
        if (cachedPlayerEntity == null) return;
        TransformComponent pt = Mappers.transform.get(cachedPlayerEntity);
        VisualComponent pv = Mappers.visual.get(cachedPlayerEntity);
        ProjectileTemplateComponent template = Mappers.template.get(cachedPlayerEntity);
        if (pt == null || pv == null) return;

        SiegeProtocolComponent siege = Mappers.siegeProtocol.get(cachedPlayerEntity);
        boolean siegeDeployed = (siege != null && siege.deployed);
        WeaponVisualType baseType = (template != null && template.weaponVisual != null)
            ? template.weaponVisual : WeaponVisualType.BASIC;
        WeaponVisualType effectiveType = siegeDeployed ? WeaponVisualType.SIEGE : baseType;
        WeaponStateComponent ws = Mappers.weaponState.get(cachedPlayerEntity);

        elevMuzzleAimDeg = pt.rotation;
        elevMuzzleType = effectiveType;
        elevMuzzleHeat = ws != null ? ws.barrelHeat : 0f;
        elevMuzzleIsCharging = ws != null && ws.isCharging;
        elevMuzzleChargeProgress = ws != null ? ws.chargeProgress : 0f;
        elevMuzzleStateTime = pv.stateTime;
        elevMuzzleSiegeDeployed = siegeDeployed;
        elevLaserCursorDist = 220f;

        float muzzleX;
        float muzzleY;
        float muzzleZ;
        String regionKey = spriteBank != null
            ? PlayerPoseResolver.resolveActiveRegionKey(cachedPlayerEntity, pv, spriteBank)
            : null;
        boolean resolvedFromSprite = false;
        if (regionKey != null) {
            PlayerPoseResolver.resolveDrawOffset(cachedPlayerEntity, pt, tmpRecoil);
            if (spriteBank.computeMuzzlePos3D(regionKey, pt.rotation, pt.x, pt.y,
                    tmpRecoil.x, tmpRecoil.y, tmpMuzzle)) {
                muzzleX = tmpMuzzle.x;
                muzzleY = tmpMuzzle.y;
                muzzleZ = tmpMuzzle.z;
                resolvedFromSprite = true;
            } else {
                muzzleX = 0f;
                muzzleY = 0f;
                muzzleZ = 0f;
            }
        } else {
            muzzleX = 0f;
            muzzleY = 0f;
            muzzleZ = 0f;
        }
        if (!resolvedFromSprite) {
            float muzzleDist = IsoProjection.weaponMuzzleDistance(effectiveType, siegeDeployed);
            float aimRad = pt.rotation * MathUtils.degreesToRadians;
            muzzleX = pt.x + MathUtils.cos(aimRad) * muzzleDist;
            muzzleY = pt.y + MathUtils.sin(aimRad) * muzzleDist;
            muzzleZ = IsoProjection.activeHoverZ(siegeDeployed);
        }

        InputComponent input = Mappers.input.get(cachedPlayerEntity);
        if (input != null) {
            float targetDispX = input.hasMouseDisp ? input.mouseDispX : input.aimX;
            float targetDispY = input.hasMouseDisp
                ? input.mouseDispY
                : IsoProjection.worldToDisplayY(input.aimY) + IsoProjection.activeHoverZ(siegeDeployed);
            elevMuzzleAimDeg = IsoProjection.resolveConvergedAimDeg(
                pt.rotation, muzzleX, muzzleY, muzzleZ, targetDispX, targetDispY);
            float rayX = targetDispX - muzzleX;
            float rayY = IsoProjection.displayToWorldY(targetDispY - (IsoProjection.worldToDisplayY(muzzleY) + muzzleZ));
            float forwardDist = rayX * MathUtils.cosDeg(elevMuzzleAimDeg) + rayY * MathUtils.sinDeg(elevMuzzleAimDeg);
            elevLaserCursorDist = forwardDist > 20f ? Math.min(forwardDist, 900f) : 220f;
        }

        elevMuzzleX = muzzleX;
        elevMuzzleY = muzzleY + (muzzleZ - IsoProjection.WEAPON_HOVER_Z) / IsoProjection.Y_SCALE;
        hasElevatedMuzzle = true;
    }

    private void bucketEntities(float deltaTime) {
        groundEntities.clear();
        groundVfx.clear();
        uprightEntities.clear();
        elevatedEntities.clear();
        floatingTexts.clear();
        cachedPlayerEntity = null;

        if (renderables == null) return;

        for (int i = 0, n = renderables.size(); i < n; i++) {
            Entity entity = renderables.get(i);
            VfxComponent vfx = Mappers.vfx.get(entity);
            if (vfx != null) {
                if (vfx.type == VfxType.SHOCKWAVE_RING || vfx.type == VfxType.CRYO_SHATTER) {
                    groundVfx.add(entity);
                } else {
                    elevatedEntities.add(entity);
                }
                continue;
            }

            VisualComponent visual = Mappers.visual.get(entity);
            if (visual != null) {
                visual.stateTime += deltaTime;
                if (visual.hitFlashTimer > 0f) {
                    visual.hitFlashTimer = Math.max(0f, visual.hitFlashTimer - deltaTime);
                }
                if (visual.hitSqueezeTimer > 0f) {
                    visual.hitSqueezeTimer = Math.max(0f, visual.hitSqueezeTimer - deltaTime);
                }
                switch (visual.id) {
                    case ANOMALY_ZONE, BULLET_TRAIL, PROXIMITY_MINE, EXPLOSION -> groundEntities.add(entity);
                    case XP_CRYSTAL -> uprightEntities.add(entity);
                    case ENEMY -> {
                        EnemyComponent enemy = Mappers.enemy.get(entity);
                        EnemyType type = enemy != null ? enemy.type : EnemyType.STANDARD;
                        Array<Array<TextureAtlas.AtlasRegion>> moveFrames = spriteBank.getEnemyMoveFrames(type);
                        if (moveFrames != null && moveFrames.size > 0) {
                            float moveFactor = computeMoveFactor(entity);
                            float cyclesPerSec = switch (type) {
                                case SWARMER -> 2.15f;
                                case TANK -> 0.95f;
                                case BOILER -> 1.65f;
                                case GUNNER -> 1.15f;
                                case CHARGER -> (enemy != null && enemy.isChargerDashing()) ? 2.6f : 1.05f;
                                default -> 1.35f;
                            };
                            visual.runCyclePhase = (visual.runCyclePhase
                                + deltaTime * cyclesPerSec * MathUtils.lerp(0.35f, 1.05f, moveFactor)) % 1f;
                        }
                        uprightEntities.add(entity);
                    }
                    case PLAYER -> {
                        cachedPlayerEntity = entity;
                        SiegeProtocolComponent siege = Mappers.siegeProtocol.get(entity);
                        boolean isSiege = (siege != null && siege.deployed);
                        if (isSiege) {
                            visual.runCyclePhase = 0f;
                        } else {
                            float moveFactor = PlayerPoseResolver.computeMoveFactor(entity);
                            if (moveFactor > PlayerPoseResolver.RUN_MOVE_THRESHOLD) {
                                VelocityComponent vel = Mappers.velocity.get(entity);
                                TransformComponent transform = Mappers.transform.get(entity);
                                if (vel != null && transform != null) {
                                    PlayerPoseResolver.updateRunOctant(visual, vel.x, vel.y, transform.rotation);
                                }
                                float cyclesPerSec = 1.45f * MathUtils.lerp(0.65f, 1.05f, moveFactor);
                                visual.runCyclePhase = (visual.runCyclePhase + deltaTime * cyclesPerSec) % 1f;
                            } else {
                                visual.runCyclePhase = 0f;
                            }
                        }
                        uprightEntities.add(entity);
                    }
                    default -> {
                        elevatedEntities.add(entity);
                    }
                }
                continue;
            }

            if (Mappers.floatingText.has(entity)) {
                floatingTexts.add(entity);
            }
        }
    }

    private void drawInfiniteFloor(float viewWidth, float viewHeight) {
        Texture floor = spriteBank.floorTexture;
        if (floor == null) return;

        float worldViewH = viewHeight / IsoProjection.Y_SCALE;
        float pad = 32f;
        float startX = camera.position.x - (viewWidth * 0.5f) - pad;
        float startY = (camera.position.y / IsoProjection.Y_SCALE) - (worldViewH * 0.5f) - pad;
        float drawW = viewWidth + pad * 2f;
        float drawH = worldViewH + pad * 2f;

        float scaledW = floor.getWidth() * FLOOR_TILE_SCALE;
        float scaledH = floor.getHeight() * FLOOR_TILE_SCALE;
        float u = startX / scaledW;
        float v = startY / scaledH;
        float u2 = (startX + drawW) / scaledW;
        float v2 = (startY + drawH) / scaledH;

        // Layer 1: Borderless muted watercolor ground base
        batch.setColor(Color.WHITE);
        batch.draw(floor, startX, startY, drawW, drawH, u, v, u2, v2);

        // Layer 2: Pattern-breaking true 90°-transposed world-locked UV overlay at irrational 1.67x scale
        float altW = scaledW * FLOOR_ALT_LAYER_RATIO;
        float altH = scaledH * FLOOR_ALT_LAYER_RATIO;
        float endX = startX + drawW;
        float endY = startY + drawH;
        float au = startY / altW;
        float au2 = endY / altW;
        float av = startX / altH;
        float av2 = endX / altH;
        float[] verts = floorAltVertices;
        verts[Batch.X1] = startX; verts[Batch.Y1] = startY; verts[Batch.C1] = FLOOR_ALT_COLOR; verts[Batch.U1] = au;  verts[Batch.V1] = av;
        verts[Batch.X2] = startX; verts[Batch.Y2] = endY;   verts[Batch.C2] = FLOOR_ALT_COLOR; verts[Batch.U2] = au2; verts[Batch.V2] = av;
        verts[Batch.X3] = endX;   verts[Batch.Y3] = endY;   verts[Batch.C3] = FLOOR_ALT_COLOR; verts[Batch.U3] = au2; verts[Batch.V3] = av2;
        verts[Batch.X4] = endX;   verts[Batch.Y4] = startY; verts[Batch.C4] = FLOOR_ALT_COLOR; verts[Batch.U4] = au;  verts[Batch.V4] = av2;
        batch.draw(floor, verts, 0, verts.length);

        // Layer 3: Sunlit/cool 2x-multiply macro wash at irrational 3.73x scale
        Texture wash = spriteBank.floorMacroWashTexture;
        if (wash != null) {
            float washW = scaledW * MACRO_WASH_RATIO;
            float washH = scaledH * MACRO_WASH_RATIO;
            float wu = startX / washW;
            float wv = startY / washH;
            float wu2 = (startX + drawW) / washW;
            float wv2 = (startY + drawH) / washH;
            batch.setBlendFunction(GL20.GL_DST_COLOR, GL20.GL_SRC_COLOR);
            batch.setColor(Color.WHITE);
            batch.draw(wash, startX, startY, drawW, drawH, wu, wv, wu2, wv2);
            batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        }
    }

    private void drawGroundScatter(float viewWidth, float viewHeight) {
        TextureRegion[] accents = spriteBank.groundAccents;
        if (accents == null || accents.length == 0) return;

        float worldViewH = viewHeight / IsoProjection.Y_SCALE;
        float pad = 110f;
        float minX = camera.position.x - (viewWidth * 0.5f) - pad;
        float maxX = camera.position.x + (viewWidth * 0.5f) + pad;
        float minY = (camera.position.y / IsoProjection.Y_SCALE) - (worldViewH * 0.5f) - pad;
        float maxY = (camera.position.y / IsoProjection.Y_SCALE) + (worldViewH * 0.5f) + pad;

        int cx0 = MathUtils.floor(minX / SCATTER_CELL_SIZE);
        int cx1 = MathUtils.floor(maxX / SCATTER_CELL_SIZE);
        int cy0 = MathUtils.floor(minY / SCATTER_CELL_SIZE);
        int cy1 = MathUtils.floor(maxY / SCATTER_CELL_SIZE);

        for (int cy = cy0; cy <= cy1; cy++) {
            for (int cx = cx0; cx <= cx1; cx++) {
                int h0 = hashCell(cx, cy, 17);
                int count = (h0 & 3) == 0 ? 2 : 1;
                for (int k = 0; k < count; k++) {
                    int h = hashCell(cx, cy, 31 + k * 97);
                    int variant = Math.floorMod(h >>> 2, accents.length);
                    TextureRegion reg = accents[variant];
                    float jx = ((h >>> 5) & 0xFF) / 255f;
                    float jy = ((h >>> 13) & 0xFF) / 255f;
                    float rot = (((h >>> 21) & 0xFF) / 255f) * 360f;
                    int h2 = hashCell(cx, cy, 193 + k * 53);
                    float f01 = (h2 & 0xFF) / 255f;
                    float a01 = ((h2 >>> 8) & 0xFF) / 255f;

                    float size;
                    float alpha;
                    switch (variant) {
                        case 0 -> { // Single small weathered flagstone (< hero width!)
                            size = 22f + f01 * 12f;
                            alpha = 0.45f + a01 * 0.20f;
                        }
                        case 1 -> { // Broken 2-3 tiny stepping stones
                            size = 34f + f01 * 16f;
                            alpha = 0.42f + a01 * 0.18f;
                        }
                        case 2 -> { // Soft broad moss bed
                            size = 55f + f01 * 40f;
                            alpha = 0.30f + a01 * 0.18f;
                        }
                        default -> { // Crack, pebbles, weathered petals
                            size = 24f + f01 * 18f;
                            alpha = 0.28f + a01 * 0.17f;
                        }
                    }

                    float wx = (cx + jx) * SCATTER_CELL_SIZE;
                    float wy = (cy + jy) * SCATTER_CELL_SIZE;
                    float half = size * 0.5f;
                    batch.setColor(1f, 1f, 1f, alpha);
                    batch.draw(reg, wx - half, wy - half, half, half, size, size, 1f, 1f, rot);
                }
            }
        }
        batch.setColor(Color.WHITE);
    }

    private static int hashCell(int cx, int cy, int salt) {
        int h = cx * 374761393 + cy * 668265263 + salt * 1442695041;
        h = (h ^ (h >>> 13)) * 1274126177;
        return h ^ (h >>> 16);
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
                    case BULLET_TRAIL -> vfxRenderer.renderBulletTrail(
                        Mappers.trailSegment.get(entity), Mappers.lifeTime.get(entity), false);
                    case ANOMALY_ZONE -> vfxRenderer.renderAnomalyZone(
                        transform, Mappers.anomalyZone.get(entity), Mappers.lifeTime.get(entity), visual.stateTime);
                    case PROXIMITY_MINE -> {
                        shadowRenderer.drawMineShadow(transform.x, transform.y);
                        vfxRenderer.renderProximityMine(
                            transform, Mappers.proximityMine.get(entity), visual.stateTime);
                    }
                    default -> {}
                }
            }
        }
    }

    private void renderGroundExplosions() {
        for (int i = 0, n = groundEntities.size; i < n; i++) {
            Entity entity = groundEntities.get(i);
            VisualComponent visual = Mappers.visual.get(entity);
            if (visual.id == VisualId.EXPLOSION) {
                renderExplosion(entity, Mappers.transform.get(entity), visual);
            }
        }
    }

    private void renderGroundEmissives() {
        for (int i = 0, n = groundEntities.size; i < n; i++) {
            Entity entity = groundEntities.get(i);
            VisualComponent visual = Mappers.visual.get(entity);
            TransformComponent transform = Mappers.transform.get(entity);
            switch (visual.id) {
                case BULLET_TRAIL -> vfxRenderer.renderBulletTrail(
                    Mappers.trailSegment.get(entity), Mappers.lifeTime.get(entity), true);
                case EXPLOSION -> renderExplosion(entity, transform, visual);
                case PROXIMITY_MINE -> {
                    float pulse = 0.5f + 0.5f * MathUtils.sin(visual.stateTime * 10f);
                    workColor.set(1f, 0.35f, 0.18f, 0.35f + 0.35f * pulse);
                    shapeDrawer.setColor(workColor);
                    shapeDrawer.filledCircle(transform.x, transform.y, Math.max(4f, transform.size * 0.28f));
                }
                default -> {}
            }
        }
        if (cachedPlayerEntity != null) {
            OmegaProtocolComponent omega = Mappers.omegaProtocol.get(cachedPlayerEntity);
            if (omega != null) {
                TransformComponent pt = Mappers.transform.get(cachedPlayerEntity);
                VisualComponent pv = Mappers.visual.get(cachedPlayerEntity);
                if (pt != null && pv != null) {
                    vfxRenderer.renderOmegaGroundEffect(pt, omega, pv.stateTime,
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
            vfxRenderer.renderOmegaElevatedEffect(pt, omega, pv.stateTime, emissivePass);
        }
    }

    private void renderXpCrystalEmissives() {
        Texture soft = spriteBank.softCircle;
        for (int i = 0, n = uprightEntities.size; i < n; i++) {
            Entity entity = uprightEntities.get(i);
            VisualComponent visual = Mappers.visual.get(entity);
            if (visual.id != VisualId.XP_CRYSTAL) continue;
            TransformComponent transform = Mappers.transform.get(entity);
            float dispY = IsoProjection.worldToDisplayY(transform.y);
            float bob = MathUtils.sin(visual.stateTime * 4.2f + transform.x * 0.05f) * 2.5f;
            float r = Math.max(4.5f, transform.size * 0.62f);
            float glowSize = r * 3.6f;
            workColor.set(visual.tint != null ? visual.tint : XP_FALLBACK_COLOR);
            batch.setColor(workColor.r, workColor.g, workColor.b, 0.42f);
            batch.draw(soft, transform.x - glowSize * 0.5f, dispY + 6f + bob - glowSize * 0.5f, glowSize, glowSize);
        }
        batch.setColor(Color.WHITE);
    }

    private void renderExplosion(Entity entity, TransformComponent transform, VisualComponent visual) {
        LifeTimeComponent life = Mappers.lifeTime.get(entity);
        float progress = (life != null && life.maxTime > 0f)
            ? MathUtils.clamp(1f - life.timer / life.maxTime, 0f, 1f)
            : 0.5f;
        float inv = 1f - progress;
        float radius = transform.size * 0.5f * (0.55f + 0.45f * progress);
        workColor.set(visual.tint);
        workColor.a *= inv * 0.65f;
        shapeDrawer.setColor(workColor);
        shapeDrawer.filledCircle(transform.x, transform.y, radius);
        workColor.set(1f, 0.92f, 0.72f, inv * 0.85f);
        shapeDrawer.setColor(workColor);
        shapeDrawer.circle(transform.x, transform.y, radius, Math.max(1.5f, 4f * inv));
    }

    private void renderGroundVfx() {
        for (int i = 0, n = groundVfx.size; i < n; i++) {
            Entity entity = groundVfx.get(i);
            TransformComponent transform = Mappers.transform.get(entity);
            VfxComponent vfx = Mappers.vfx.get(entity);
            LifeTimeComponent life = Mappers.lifeTime.get(entity);
            float progress = (life != null && life.maxTime > 0f)
                ? MathUtils.clamp(1f - life.timer / life.maxTime, 0f, 1f)
                : 0f;
            vfxRenderer.renderVfx(transform, vfx, progress);
        }
    }

    private void renderGroundStatusOverlays() {
        for (int i = 0, n = uprightEntities.size; i < n; i++) {
            Entity entity = uprightEntities.get(i);
            VisualComponent visual = Mappers.visual.get(entity);
            TransformComponent transform = Mappers.transform.get(entity);

            if (visual.id == VisualId.ENEMY) {
                EnemyComponent enemy = Mappers.enemy.get(entity);
                if (enemy != null) {
                    if (enemy.isFrozen()) {
                        shapeDrawer.setColor(0.70f, 0.96f, 1.0f, 0.88f);
                        shapeDrawer.circle(transform.x, transform.y, transform.size * 0.5f + 2f, 2f);
                    }
                    if (enemy.isAssassinsMarked) {
                        vfxRenderer.renderAssassinsMark(transform, visual.stateTime);
                    }
                    if (enemy.isQuantumMarked()) {
                        vfxRenderer.renderQuantumMark(transform, visual.stateTime);
                    }
                }
                continue;
            }

            if (visual.id == VisualId.PLAYER) {
                SiegeProtocolComponent siege = Mappers.siegeProtocol.get(entity);
                boolean isSiegeDeployed = (siege != null && siege.deployed);
                float ringSize = transform.size * IsoProjection.PLAYER_VISUAL_RING_SCALE;

                if (Mappers.invincibility.has(entity)) {
                    float pulse = 0.5f + 0.5f * MathUtils.sin(visual.stateTime * 36f);
                    statusTint.set(1f, 0.25f + 0.75f * pulse, 0.25f + 0.75f * pulse, 0.85f);
                    shapeDrawer.setColor(statusTint);
                    shapeDrawer.circle(transform.x, transform.y, ringSize * 0.5f + 4f, 2.2f);
                }
                if (isSiegeDeployed) {
                    vfxRenderer.renderSiegeAnchor(transform, visual.stateTime, ringSize);
                }
                var reactive = Mappers.reactiveArmor.get(entity);
                if (reactive != null && reactive.maxPlates > 0) {
                    vfxRenderer.renderAblativePlates(transform, reactive, ringSize);
                }
                var pain = Mappers.painEngine.get(entity);
                if (pain != null) {
                    vfxRenderer.renderPainEngineCharge(transform, pain, visual.stateTime, ringSize);
                }
                OmegaProtocolComponent omega = Mappers.omegaProtocol.get(entity);
                if (omega != null) {
                    vfxRenderer.renderOmegaGroundEffect(transform, omega, visual.stateTime, ringSize, false);
                }
            }
        }
        batch.setColor(Color.WHITE);
    }

    private void renderEnemyTelegraphs(boolean emissive) {
        // 1. Queued domino-chain Boiler blast rings
        if (delayedBoilerBlasts != null) {
            for (int i = 0, n = delayedBoilerBlasts.size(); i < n; i++) {
                Entity blastEnt = delayedBoilerBlasts.get(i);
                DelayedBoilerBlastComponent db = Mappers.delayedBoilerBlast.get(blastEnt);
                TransformComponent bt = Mappers.transform.get(blastEnt);
                if (db == null || bt == null) continue;
                float p = db.maxDelay > 0f ? MathUtils.clamp(1f - db.delayTimer / db.maxDelay, 0f, 1f) : 1f;
                float r = db.blastRadius;
                shapeDrawer.setColor(1f, 0.36f, 0.12f, emissive ? 0.45f : 0.22f + 0.25f * p);
                shapeDrawer.filledCircle(bt.x, bt.y, r * (0.4f + 0.6f * p));
                shapeDrawer.setColor(1f, 0.62f, 0.22f, emissive ? 0.85f : 0.95f);
                shapeDrawer.circle(bt.x, bt.y, r, 3.0f);
            }
        }

        // 2. Active enemy windup / dash / recovery ground telegraphs
        for (int i = 0, n = uprightEntities.size; i < n; i++) {
            Entity entity = uprightEntities.get(i);
            VisualComponent visual = Mappers.visual.get(entity);
            if (visual == null || visual.id != VisualId.ENEMY) continue;
            EnemyComponent enemy = Mappers.enemy.get(entity);
            if (enemy == null) continue;
            TransformComponent t = Mappers.transform.get(entity);
            if (t == null) continue;

            if (enemy.type == EnemyType.BOILER && enemy.isTelegraphing()) {
                float p = enemy.getTelegraphProgress();
                float r = 95f;
                if (!emissive) {
                    shapeDrawer.setColor(1f, 0.35f, 0.10f, 0.12f + 0.22f * p);
                    shapeDrawer.filledCircle(t.x, t.y, r);
                }
                shapeDrawer.setColor(1f, 0.67f, 0.16f, emissive ? 0.28f + 0.35f * p : 0.28f);
                shapeDrawer.filledCircle(t.x, t.y, r * Math.max(0.08f, p));
                shapeDrawer.setColor(1f, 0.35f, 0.12f, emissive ? 0.75f : 0.92f);
                shapeDrawer.circle(t.x, t.y, r, 2.6f);
            } else if (enemy.type == EnemyType.CHARGER
                && (enemy.isTelegraphing() || enemy.isChargerDashing())) {
                float p = enemy.isTelegraphing() ? enemy.getTelegraphProgress() : 1f;
                float fade = enemy.isChargerDashing() ? (1f - enemy.getTelegraphProgress() * 0.7f) : 1f;
                float len = 253f;
                float halfW = 22f;
                float dx = enemy.aimDirX;
                float dy = enemy.aimDirY;
                float px = -dy;
                float py = dx;
                float ex = t.x + dx * len;
                float ey = t.y + dy * len;
                if (!emissive) {
                    chargerLaneVerts[0] = t.x + px * halfW;
                    chargerLaneVerts[1] = t.y + py * halfW;
                    chargerLaneVerts[2] = ex + px * halfW;
                    chargerLaneVerts[3] = ey + py * halfW;
                    chargerLaneVerts[4] = ex - px * halfW;
                    chargerLaneVerts[5] = ey - py * halfW;
                    chargerLaneVerts[6] = t.x - px * halfW;
                    chargerLaneVerts[7] = t.y - py * halfW;
                    shapeDrawer.setColor(1f, 0.26f, 0.10f, (0.14f + 0.20f * p) * fade);
                    shapeDrawer.filledPolygon(chargerLaneVerts);
                }
                shapeDrawer.setColor(1f, 0.44f, 0.14f, (emissive ? 0.65f : 0.90f) * fade);
                shapeDrawer.line(t.x + px * halfW, t.y + py * halfW, ex + px * halfW, ey + py * halfW, 2.2f);
                shapeDrawer.line(t.x - px * halfW, t.y - py * halfW, ex - px * halfW, ey - py * halfW, 2.2f);
                shapeDrawer.line(ex + px * halfW, ey + py * halfW, ex - px * halfW, ey - py * halfW, 2.2f);
                // 3 forward chevron ticks animated along the lane
                float animShift = (visual.stateTime * 2.2f) % 1f;
                shapeDrawer.setColor(1f, 0.78f, 0.34f, (emissive ? 0.7f : 0.85f) * fade);
                for (int c = 0; c < 3; c++) {
                    float along = ((c + animShift) / 3f) * len;
                    float cx = t.x + dx * along;
                    float cy = t.y + dy * along;
                    float bx = cx - dx * 12f;
                    float by = cy - dy * 12f;
                    shapeDrawer.line(bx + px * 13f, by + py * 13f, cx, cy, 2.2f);
                    shapeDrawer.line(bx - px * 13f, by - py * 13f, cx, cy, 2.2f);
                }
            } else if (enemy.type == EnemyType.GUNNER && enemy.isTelegraphing()) {
                float p = enemy.getTelegraphProgress();
                shapeDrawer.setColor(1f, 0.40f, 0.12f, emissive ? 0.45f + 0.35f * p : 0.65f);
                shapeDrawer.circle(t.x, t.y, 16f + 6f * p, 2.0f);
                float stub = 55f * (0.4f + 0.6f * p);
                shapeDrawer.setColor(1f, 0.62f, 0.22f, emissive ? 0.55f : 0.48f + 0.3f * p);
                shapeDrawer.line(t.x, t.y, t.x + enemy.aimDirX * stub, t.y + enemy.aimDirY * stub, 2.0f);
            } else if (enemy.type == EnemyType.CHARGER && enemy.isRecovering() && !emissive) {
                float pulse = 0.5f + 0.5f * MathUtils.sin(visual.stateTime * 14f);
                shapeDrawer.setColor(0.84f, 0.86f, 0.88f, 0.25f + 0.28f * pulse);
                shapeDrawer.circle(t.x, t.y, 24f + 6f * pulse, 2.4f);
            }
        }
        batch.setColor(Color.WHITE);
    }

    private void renderUprightEntity(Entity entity) {
        VisualComponent visual = Mappers.visual.get(entity);
        TransformComponent transform = Mappers.transform.get(entity);
        float dispY = IsoProjection.worldToDisplayY(transform.y);

        if (visual.id == VisualId.XP_CRYSTAL) {
            renderXpCrystal(transform, visual, dispY);
            return;
        }

        if (visual.id == VisualId.ENEMY) {
            renderEnemy(entity, transform, visual, dispY);
            return;
        }

        if (visual.id == VisualId.PLAYER) {
            renderPlayerAndWeapon(entity, transform, visual, dispY);
        }
    }

    private void renderXpCrystal(TransformComponent transform, VisualComponent visual, float dispY) {
        float bob = MathUtils.sin(visual.stateTime * 4.2f + transform.x * 0.05f) * 2.5f;
        float r = Math.max(4.5f, transform.size * 0.62f);
        float cx = transform.x;
        float cy = dispY + 6f + bob;

        workColor.set(visual.tint != null ? visual.tint : XP_FALLBACK_COLOR);
        // Soft outer glow
        Texture soft = spriteBank.softCircle;
        float glowSize = r * 3.2f;
        batch.setColor(workColor.r, workColor.g, workColor.b, 0.34f);
        batch.draw(soft, cx - glowSize * 0.5f, cy - glowSize * 0.5f, glowSize, glowSize);
        batch.setColor(Color.WHITE);

        // Faceted diamond crystal
        shapeDrawer.setColor(workColor.r * 0.72f, workColor.g * 0.78f, workColor.b * 0.85f, 1f);
        shapeDrawer.filledPolygon(cx, cy, 4, r * 1.15f, MathUtils.PI * 0.25f);
        shapeDrawer.setColor(workColor);
        shapeDrawer.filledPolygon(cx, cy + r * 0.12f, 4, r * 0.82f, MathUtils.PI * 0.25f);
        shapeDrawer.setColor(1f, 1f, 1f, 0.75f);
        shapeDrawer.filledCircle(cx - r * 0.16f, cy + r * 0.28f, r * 0.20f);
    }

    private void renderEnemy(Entity entity, TransformComponent transform, VisualComponent visual, float dispY) {
        EnemyComponent enemy = Mappers.enemy.get(entity);
        EnemyType type = enemy != null ? enemy.type : EnemyType.STANDARD;
        boolean hasSprite = shadowRenderer.resolveEnemyPose(entity, transform, visual, enemy, type, dispY, renderPose);

        // Compose status tint + crisp hit flash
        if (hasSprite) {
            statusTint.set(Color.WHITE);
        } else {
            statusTint.set(switch (type) {
                case SWARMER -> SWARM_FALLBACK;
                case TANK -> TANK_FALLBACK;
                case BOILER -> BOILER_FALLBACK;
                case GUNNER -> GUNNER_FALLBACK;
                case CHARGER -> CHARGER_FALLBACK;
                default -> STD_FALLBACK;
            });
        }

        if (enemy != null) {
            if (enemy.isFrozen()) {
                statusTint.lerp(0.55f, 0.90f, 1.0f, 1f, 0.65f);
            } else if (enemy.isStunned()) {
                statusTint.lerp(1.0f, 0.92f, 0.45f, 1f, 0.55f);
            } else if (enemy.isChilled()) {
                statusTint.lerp(0.60f, 0.86f, 1.0f, 1f, 0.42f);
            } else if (enemy.isVulnerable()) {
                statusTint.lerp(0.88f, 0.48f, 0.98f, 1f, 0.38f);
            }
        }

        boolean useHitFlashShader = hasSprite && visual.hitFlashTimer > 0f && visual.hitFlashDuration > 0f
            && spriteBank.hitFlashShader != null;
        float flashAlpha = 0f;
        if (visual.hitFlashTimer > 0f && visual.hitFlashDuration > 0f) {
            flashAlpha = MathUtils.clamp(visual.hitFlashTimer / visual.hitFlashDuration, 0f, 1f);
            if (!useHitFlashShader) {
                statusTint.lerp(1f, 1f, 1f, 1f, flashAlpha * 0.90f);
            }
        }

        if (hasSprite) {
            if (useHitFlashShader) {
                batch.setShader(spriteBank.hitFlashShader);
                spriteBank.hitFlashShader.setUniformf("u_flash", flashAlpha * 0.90f);
            }
            drawAnchoredSprite(renderPose.region, renderPose.drawX, renderPose.drawY + renderPose.hopY,
                renderPose.targetSize, 0.5f, renderPose.anchorNormY,
                renderPose.scaleX, renderPose.scaleY, 0f, statusTint);
            if (useHitFlashShader) {
                batch.setShader(null);
            }
        } else {
            drawFallbackCharacter(renderPose.drawX, renderPose.drawY + renderPose.hopY,
                transform.size, transform.rotation, renderPose.scaleX, renderPose.scaleY, 0f, statusTint, false, type,
                enemy, visual.stateTime);
        }
    }

    private void renderPlayerAndWeapon(Entity entity, TransformComponent transform, VisualComponent visual, float dispY) {
        SiegeProtocolComponent siege = Mappers.siegeProtocol.get(entity);
        boolean isSiegeDeployed = (siege != null && siege.deployed);

        if (isSiegeDeployed) {
            visual.runCyclePhase = 0f;
            float breath = 1f + MathUtils.sin(visual.stateTime * 2.4f) * 0.015f;
            float scaleX = breath;
            float scaleY = 2f - breath;
            if (visual.hitSqueezeTimer > 0f && visual.hitSqueezeDuration > 0f) {
                float s = MathUtils.clamp(visual.hitSqueezeTimer / visual.hitSqueezeDuration, 0f, 1f);
                float sq = s * s;
                scaleX *= 1f + 0.22f * sq;
                scaleY *= 1f - 0.20f * sq;
            }
            WeaponStateComponent ws = Mappers.weaponState.get(entity);
            if (ws != null && ws.recoilTimer > 0f && ws.recoilDuration > 0f) {
                float rt = MathUtils.clamp(ws.recoilTimer / ws.recoilDuration, 0f, 1f);
                scaleX *= 1f + 0.05f * rt;
                scaleY *= 1f - 0.05f * rt;
            }

            if (siege.deploySmokePending) {
                siege.deploySmokePending = false;
                if (effectsLayer != null) {
                    effectsLayer.spawnSiegeTransitionSmoke(transform.x, transform.y, true);
                }
            }

            float comp = ShadowRenderer.computeSiegeDeployCompression(siege);
            if (comp != 0f) {
                scaleY *= 1f - 0.34f * comp;
                scaleX *= 1f + 0.26f * comp;
            }

            float aimDeg = transform.rotation;
            float aimRad = aimDeg * MathUtils.degreesToRadians;
            PlayerPoseResolver.resolveDrawOffset(entity, transform, tmpRecoil);
            float drawX = transform.x + tmpRecoil.x;
            float drawY = dispY + tmpRecoil.y;

            Array<TextureAtlas.AtlasRegion> siegeFrames = spriteBank.getPlayerSiegeFrames();
            Array<Array<TextureAtlas.AtlasRegion>> siegeShootFrames = spriteBank.getPlayerSiegeShootFrames();
            int shootIdx = ShadowRenderer.resolveSiegeShootFrameIndex(ws, siegeShootFrames.size);
            String siegeRegionKey = "player_siege_idle";
            if (shootIdx >= 0) {
                siegeFrames = siegeShootFrames.get(shootIdx);
                siegeRegionKey = PlayerPoseResolver.getSiegeShootKey(shootIdx);
            }
            boolean hasSiegeSprite = (siegeFrames != null && siegeFrames.size > 0);
            statusTint.set(hasSiegeSprite ? Color.WHITE : PLAYER_FALLBACK_BODY);
            if (visual.hitFlashTimer > 0f && visual.hitFlashDuration > 0f) {
                float flashAlpha = MathUtils.clamp(visual.hitFlashTimer / visual.hitFlashDuration, 0f, 1f);
                statusTint.lerp(1f, 0.35f, 0.32f, 1f, flashAlpha * 0.85f);
            }

            if (hasSiegeSprite) {
                TextureAtlas.AtlasRegion region = SpriteBank.selectRegion(
                    siegeFrames, transform.rotation + IsoProjection.SIEGE_YAW_OFFSET_DEG);
                float anchorY = spriteBank.isPlayerSiegeCharMode() ? 0.20f : 0.28f;
                float targetSize;
                if (spriteBank.isPlayerSiegeCharMode()) {
                    float origMax = Math.max(
                        region.originalWidth > 0 ? region.originalWidth : region.getRegionWidth(),
                        region.originalHeight > 0 ? region.originalHeight : region.getRegionHeight());
                    float pxPerM = spriteBank.getRegionPxPerMeter(siegeRegionKey);
                    targetSize = origMax * (IsoProjection.WORLD_UNITS_PER_METER / pxPerM);
                } else {
                    targetSize = transform.size * CHAR_SPRITE_SCALE * 1.10f;
                }
                drawAnchoredSprite(region, drawX, drawY, targetSize,
                    0.5f, anchorY, scaleX, scaleY, 0f, statusTint);
                return;
            }

            boolean weaponBehind = MathUtils.sinDeg(transform.rotation) > 0.35f;
            float siegeKick = PlayerPoseResolver.computeBodyRecoilDist(entity, Mappers.template.get(entity));
            float orbit = IsoProjection.weaponHandOrbit(WeaponVisualType.SIEGE) - siegeKick;
            float wx = transform.x + MathUtils.cos(aimRad) * orbit;
            float wy = transform.y + MathUtils.sin(aimRad) * orbit;
            float wDispY = IsoProjection.worldToDisplayY(wy) + IsoProjection.WEAPON_HOVER_Z;
            if (weaponBehind) {
                drawFallbackWeapon(wx, wDispY, aimDeg, WeaponVisualType.SIEGE);
            }
            drawFallbackCharacter(drawX, drawY, transform.size, transform.rotation,
                scaleX, scaleY, 0f, statusTint, true, null, null, visual.stateTime);
            if (!weaponBehind) {
                drawFallbackWeapon(wx, wDispY, aimDeg, WeaponVisualType.SIEGE);
            }
            return;
        }

        if (siege != null && siege.undeploySmokePending) {
            siege.undeploySmokePending = false;
            if (effectsLayer != null) {
                effectsLayer.spawnSiegeTransitionSmoke(transform.x, transform.y, false);
            }
        }

        boolean hasSprite = shadowRenderer.resolvePlayerNormalPose(entity, transform, visual, dispY, renderPose);
        boolean bakedWithWeapon = spriteBank.isPlayerBakedWithWeapon();

        statusTint.set(hasSprite ? Color.WHITE : PLAYER_FALLBACK_BODY);
        if (visual.hitFlashTimer > 0f && visual.hitFlashDuration > 0f) {
            float flashAlpha = MathUtils.clamp(visual.hitFlashTimer / visual.hitFlashDuration, 0f, 1f);
            statusTint.lerp(1f, 0.35f, 0.32f, 1f, flashAlpha * 0.85f);
        }

        // Duck weapon cleanly behind the player when aiming North (skip if weapon is baked in)
        boolean drawSeparateWeapon = !(hasSprite && bakedWithWeapon);
        boolean weaponBehind = drawSeparateWeapon && MathUtils.sinDeg(transform.rotation) > 0.35f;
        if (weaponBehind) {
            renderHeldWeapon(entity, transform, visual, renderPose.hopY);
        }

        if (hasSprite) {
            drawAnchoredSprite(renderPose.region, renderPose.drawX, renderPose.drawY + renderPose.hopY,
                renderPose.targetSize, 0.5f, renderPose.anchorNormY,
                renderPose.scaleX, renderPose.scaleY, 0f, statusTint);
        } else {
            drawFallbackCharacter(renderPose.drawX, renderPose.drawY + renderPose.hopY,
                transform.size, transform.rotation, renderPose.scaleX, renderPose.scaleY, 0f, statusTint, true, null,
                null, visual.stateTime);
        }

        if (drawSeparateWeapon && !weaponBehind) {
            renderHeldWeapon(entity, transform, visual, renderPose.hopY);
        }
    }

    private void renderHeldWeapon(Entity player, TransformComponent playerTransform, VisualComponent playerVisual,
                                  float hopY) {
        ProjectileTemplateComponent template = Mappers.template.get(player);
        WeaponVisualType type = (template != null && template.weaponVisual != null)
            ? template.weaponVisual
            : WeaponVisualType.BASIC;

        float aimDeg = playerTransform.rotation;
        float aimRad = aimDeg * MathUtils.degreesToRadians;
        float recoilOffset = computeRecoilOffset(player, template);
        float orbit = IsoProjection.weaponHandOrbit(type) - recoilOffset;

        float wx = playerTransform.x + MathUtils.cos(aimRad) * orbit;
        float wy = playerTransform.y + MathUtils.sin(aimRad) * orbit;
        float dispY = IsoProjection.worldToDisplayY(wy) + IsoProjection.WEAPON_HOVER_Z + hopY;

        Array<TextureAtlas.AtlasRegion> frames = spriteBank.getWeaponFrames(type);
        if (frames != null && frames.size > 0) {
            TextureAtlas.AtlasRegion region = SpriteBank.selectRegion(frames, aimDeg);
            float targetSize = switch (type) {
                case RAILGUN -> 29f;
                case MINIGUN -> 26f;
                case SHOTGUN -> 25f;
                default -> 19f;
            };
            drawAnchoredSprite(region, wx, dispY, targetSize * WEAPON_SPRITE_SCALE,
                0.5f, 0.5f, 1f, 1f, 0f, Color.WHITE);
            return;
        }

        drawFallbackWeapon(wx, dispY, aimDeg, type);
    }

    private float computeRecoilOffset(Entity player, ProjectileTemplateComponent template) {
        WeaponStateComponent ws = Mappers.weaponState.get(player);
        if (ws == null || ws.recoilTimer <= 0f || ws.recoilDuration <= 0f) return 0f;
        float t = MathUtils.clamp(ws.recoilTimer / ws.recoilDuration, 0f, 1f);
        WeaponVisualType type = (template != null && template.weaponVisual != null)
            ? template.weaponVisual
            : WeaponVisualType.BASIC;
        float maxDist = switch (type) {
            case SIEGE -> 4.5f;
            case RAILGUN, SHOTGUN -> 5.0f;
            case MINIGUN -> 2.5f;
            default -> 3.5f;
        };
        return maxDist * t * t;
    }

    private void drawAnchoredSprite(TextureAtlas.AtlasRegion region, float worldX, float anchorY,
                                    float targetSize, float anchorNormX, float anchorNormY,
                                    float scaleX, float scaleY, float rotDeg, Color tint) {
        if (region == null) return;
        float origW = region.originalWidth > 0 ? region.originalWidth : region.getRegionWidth();
        float origH = region.originalHeight > 0 ? region.originalHeight : region.getRegionHeight();
        float unitScale = targetSize / Math.max(origW, origH);

        float drawW = region.getRegionWidth() * unitScale;
        float drawH = region.getRegionHeight() * unitScale;

        // Compute anchor offset relative to the trimmed sub-region (LibGDX offsets are bottom-left)
        float originX = (origW * anchorNormX - region.offsetX) * unitScale;
        float originY = (origH * anchorNormY - region.offsetY) * unitScale;

        batch.setColor(tint);
        batch.draw(region, worldX - originX, anchorY - originY, originX, originY,
            drawW, drawH, scaleX, scaleY, rotDeg);
        batch.setColor(Color.WHITE);
    }

    private void drawFallbackCharacter(float x, float feetY, float size, float facingDeg,
                                       float scaleX, float scaleY, float waddleDeg,
                                       Color bodyColor, boolean isPlayer, EnemyType enemyType,
                                       EnemyComponent enemy, float stateTime) {
        if (!isPlayer && enemyType == EnemyType.BOILER) {
            drawFallbackBoiler(x, feetY, size, scaleX, scaleY, bodyColor, enemy, stateTime);
            return;
        }
        if (!isPlayer && enemyType == EnemyType.GUNNER) {
            drawFallbackGunner(x, feetY, size, facingDeg, scaleX, scaleY, bodyColor, enemy);
            return;
        }
        if (!isPlayer && enemyType == EnemyType.CHARGER) {
            drawFallbackCharger(x, feetY, size, facingDeg, scaleX, scaleY, bodyColor, enemy, stateTime);
            return;
        }

        float radius = size * 0.46f * scaleX;
        float bodyHeight = (isPlayer ? size * 1.18f
            : (enemyType == EnemyType.TANK ? size * 1.05f : size * 0.98f)) * scaleY;
        float leanX = MathUtils.sinDeg(waddleDeg) * size * 0.14f;
        float bodyCenterY = feetY + bodyHeight * 0.52f;

        // Subtle rim outline for diorama readability
        shapeDrawer.setColor(0.14f, 0.16f, 0.22f, 0.85f);
        shapeDrawer.filledEllipse(x + leanX * 0.5f, bodyCenterY, radius + 1.8f, bodyHeight * 0.52f + 1.8f, 0f);

        // Main pastel body capsule
        shapeDrawer.setColor(bodyColor);
        shapeDrawer.filledEllipse(x + leanX * 0.5f, bodyCenterY, radius, bodyHeight * 0.52f, 0f);

        // Soft shaded lower belly
        shapeDrawer.setColor(bodyColor.r * 0.78f, bodyColor.g * 0.78f, bodyColor.b * 0.84f, 0.9f);
        shapeDrawer.filledEllipse(x + leanX * 0.4f, feetY + bodyHeight * 0.28f,
            radius * 0.86f, bodyHeight * 0.24f, 0f);

        if (isPlayer) {
            // Cloak hood accent
            shapeDrawer.setColor(PLAYER_FALLBACK_CLOAK);
            shapeDrawer.filledEllipse(x + leanX * 0.7f, feetY + bodyHeight * 0.74f,
                radius * 0.95f, bodyHeight * 0.30f, 0f);
        } else if (enemyType == EnemyType.TANK) {
            // Heavy shoulder dome
            shapeDrawer.setColor(bodyColor.r * 0.74f, bodyColor.g * 0.76f, bodyColor.b * 0.84f, 1f);
            shapeDrawer.filledEllipse(x + leanX * 0.7f, feetY + bodyHeight * 0.72f,
                radius * 0.92f, bodyHeight * 0.26f, 0f);
        } else if (enemyType == EnemyType.SWARMER) {
            // Little dorsal fin / horn
            shapeDrawer.setColor(0.95f, 0.70f, 0.64f, 1f);
            shapeDrawer.filledCircle(x + leanX * 0.9f, feetY + bodyHeight * 0.96f, radius * 0.36f);
        }

        // Soft top highlight (matches key sun)
        shapeDrawer.setColor(1f, 0.98f, 0.94f, 0.35f);
        shapeDrawer.filledEllipse(x + leanX * 0.8f - radius * 0.22f, feetY + bodyHeight * 0.80f,
            radius * 0.42f, bodyHeight * 0.16f, 0f);

        // Directional visor / eye dot so facing is immediately legible
        float cos = MathUtils.cosDeg(facingDeg);
        float sin = MathUtils.sinDeg(facingDeg);
        if (sin < 0.78f) {
            float eyeX = x + leanX * 0.75f + cos * radius * 0.52f;
            float eyeY = feetY + bodyHeight * 0.68f + sin * bodyHeight * 0.10f;
            if (isPlayer) {
                shapeDrawer.setColor(PLAYER_VISOR_COLOR);
                shapeDrawer.filledEllipse(eyeX, eyeY, Math.max(2.5f, radius * 0.30f),
                    Math.max(1.8f, radius * 0.18f), 0f);
            } else {
                shapeDrawer.setColor(0.18f, 0.14f, 0.18f, 0.95f);
                shapeDrawer.filledCircle(eyeX, eyeY, Math.max(2f, radius * 0.18f));
                shapeDrawer.setColor(1f, 0.92f, 0.78f, 0.85f);
                shapeDrawer.filledCircle(eyeX + cos * 0.6f, eyeY + 0.5f, Math.max(1f, radius * 0.08f));
            }
        }
    }

    private void drawFallbackBoiler(float x, float feetY, float size, float scaleX, float scaleY,
                                    Color bodyColor, EnemyComponent enemy, float stateTime) {
        boolean fusing = enemy != null && enemy.isTelegraphing();
        float p = fusing ? enemy.getTelegraphProgress() : 0f;
        float swell = fusing ? 1f + 0.16f * p * (0.65f + 0.35f * MathUtils.sin(stateTime * 28f)) : 1f;
        float rx = size * 0.52f * scaleX * swell;
        float h = size * 0.90f * scaleY * swell;
        float cy = feetY + h * 0.48f;

        // Outline
        shapeDrawer.setColor(0.10f, 0.11f, 0.14f, 0.90f);
        shapeDrawer.filledEllipse(x, cy, rx + 2f, h * 0.52f + 2f, 0f);
        // Tarnished copper barrel body
        shapeDrawer.setColor(bodyColor);
        shapeDrawer.filledEllipse(x, cy, rx, h * 0.50f, 0f);
        // Cast-iron rivet bands
        shapeDrawer.setColor(0.16f, 0.18f, 0.21f, 1f);
        shapeDrawer.filledRectangle(x - rx * 0.92f, feetY + h * 0.24f, rx * 1.84f, 3.6f);
        shapeDrawer.filledRectangle(x - rx * 0.92f, feetY + h * 0.68f, rx * 1.84f, 3.6f);
        // Glowing molten-amber belly furnace grate
        float glow = fusing ? (0.8f + 0.2f * MathUtils.sin(stateTime * 34f)) : (0.55f + 0.15f * MathUtils.sin(stateTime * 6f));
        shapeDrawer.setColor(1f, 0.32f + 0.42f * glow, 0.08f, 1f);
        shapeDrawer.filledEllipse(x, feetY + h * 0.46f, rx * 0.56f, h * 0.20f, 0f);
        shapeDrawer.setColor(1f, 0.90f, 0.42f, 0.65f + 0.35f * p);
        shapeDrawer.filledEllipse(x, feetY + h * 0.46f, rx * 0.32f, h * 0.11f, 0f);
        // Brass top pressure dome & valve cap
        shapeDrawer.setColor(0.83f, 0.63f, 0.26f, 1f);
        shapeDrawer.filledEllipse(x, feetY + h * 0.94f, rx * 0.44f, h * 0.16f, 0f);
        shapeDrawer.setColor(0.16f, 0.18f, 0.21f, 1f);
        shapeDrawer.filledRectangle(x - rx * 0.32f, feetY + h * 1.04f, rx * 0.64f, 3f);
    }

    private void drawFallbackGunner(float x, float feetY, float size, float facingDeg,
                                    float scaleX, float scaleY, Color bodyColor, EnemyComponent enemy) {
        float cos = MathUtils.cosDeg(facingDeg);
        float sin = MathUtils.sinDeg(facingDeg);
        float rx = size * 0.36f * scaleX;
        float h = size * 1.24f * scaleY;
        float cy = feetY + h * 0.46f;
        boolean charging = enemy != null && enemy.isTelegraphing();
        float p = charging ? enemy.getTelegraphProgress() : 0f;

        // Outline
        shapeDrawer.setColor(0.10f, 0.11f, 0.14f, 0.90f);
        shapeDrawer.filledEllipse(x, cy, rx + 2f, h * 0.46f + 2f, 0f);
        // Tall burgundy duster coat
        shapeDrawer.setColor(bodyColor);
        shapeDrawer.filledEllipse(x, cy, rx, h * 0.44f, 0f);
        // Dark cast-iron stovepipe helmet
        float headY = feetY + h * 0.86f;
        shapeDrawer.setColor(0.16f, 0.18f, 0.21f, 1f);
        shapeDrawer.filledRectangle(x - rx * 0.72f, headY - 4f, rx * 1.44f, h * 0.26f);
        shapeDrawer.filledEllipse(x, headY - 4f, rx * 0.95f, 3.8f, 0f);
        // Copper trim band
        shapeDrawer.setColor(0.65f, 0.39f, 0.24f, 1f);
        shapeDrawer.filledRectangle(x - rx * 0.72f, headY + 1f, rx * 1.44f, 2.8f);
        // Glowing molten-orange cyclops visor
        float eyeX = x + cos * rx * 0.46f;
        float eyeY = headY + 2f + sin * 2f;
        shapeDrawer.setColor(1f, 0.38f, 0.12f, 1f);
        shapeDrawer.filledCircle(eyeX, eyeY, Math.max(2.6f, rx * 0.26f));
        // Extended iron/copper Cinder-Carbine barrel
        float gunStartX = x + cos * rx * 0.35f;
        float gunStartY = feetY + h * 0.56f + sin * 3f;
        float gunEndX = x + cos * (size * 0.78f);
        float gunEndY = feetY + h * 0.56f + sin * (size * 0.52f);
        shapeDrawer.setColor(0.17f, 0.19f, 0.23f, 1f);
        shapeDrawer.line(gunStartX, gunStartY, gunEndX, gunEndY, 5.0f);
        shapeDrawer.setColor(0.65f, 0.39f, 0.24f, 1f);
        shapeDrawer.line(gunStartX + cos * 6f, gunStartY + sin * 4f, gunEndX - cos * 4f, gunEndY - sin * 3f, 2.6f);
        if (charging) {
            shapeDrawer.setColor(1f, 0.48f, 0.12f, 0.6f + 0.4f * p);
            shapeDrawer.filledCircle(gunEndX, gunEndY, 3.5f + 5.5f * p);
            shapeDrawer.setColor(1f, 0.92f, 0.55f, 0.95f);
            shapeDrawer.filledCircle(gunEndX, gunEndY, 1.8f + 2.8f * p);
        }
    }

    private void drawFallbackCharger(float x, float feetY, float size, float facingDeg,
                                     float scaleX, float scaleY, Color bodyColor,
                                     EnemyComponent enemy, float stateTime) {
        float cos = MathUtils.cosDeg(facingDeg);
        float sin = MathUtils.sinDeg(facingDeg);
        float perpX = -sin;
        float perpY = cos;
        float rx = size * 0.54f * scaleX;
        float h = size * 0.92f * scaleY;
        float cy = feetY + h * 0.46f;
        boolean dashing = enemy != null && enemy.isChargerDashing();
        boolean venting = enemy != null && enemy.isRecovering();

        // Twin back smokestacks
        float stackBaseX = x - cos * rx * 0.42f;
        float stackBaseY = feetY + h * 0.72f;
        shapeDrawer.setColor(0.14f, 0.16f, 0.19f, 1f);
        shapeDrawer.filledCircle(stackBaseX + perpX * 8f, stackBaseY + 6f, 4.5f);
        shapeDrawer.filledCircle(stackBaseX - perpX * 8f, stackBaseY + 6f, 4.5f);
        if (venting) {
            float puff = (stateTime * 2.5f) % 1f;
            shapeDrawer.setColor(0.86f, 0.88f, 0.90f, 0.65f * (1f - puff));
            shapeDrawer.filledCircle(stackBaseX + perpX * 8f, stackBaseY + 12f + puff * 18f, 5f + puff * 6f);
            shapeDrawer.filledCircle(stackBaseX - perpX * 8f, stackBaseY + 12f + puff * 18f, 5f + puff * 6f);
        }

        // Outline
        shapeDrawer.setColor(0.08f, 0.09f, 0.12f, 0.92f);
        shapeDrawer.filledEllipse(x, cy, rx + 2.2f, h * 0.48f + 2.2f, 0f);
        // Broad hunched cast-iron hull
        shapeDrawer.setColor(bodyColor);
        shapeDrawer.filledEllipse(x, cy, rx, h * 0.46f, 0f);
        // Sloped tarnished-copper plow chest plate
        shapeDrawer.setColor(0.65f, 0.39f, 0.24f, 1f);
        shapeDrawer.filledEllipse(x + cos * rx * 0.24f, feetY + h * 0.50f, rx * 0.72f, h * 0.28f, 0f);
        // Twin forward curved copper ram horns
        float hornBaseX = x + cos * rx * 0.36f;
        float hornBaseY = feetY + h * 0.56f;
        float tipOffset = dashing ? 18f : 13f;
        shapeDrawer.setColor(0.76f, 0.46f, 0.26f, 1f);
        shapeDrawer.line(hornBaseX + perpX * 11f, hornBaseY + perpY * 6f,
            hornBaseX + cos * tipOffset + perpX * 7f, hornBaseY + sin * tipOffset * 0.6f + perpY * 4f, 4.6f);
        shapeDrawer.line(hornBaseX - perpX * 11f, hornBaseY - perpY * 6f,
            hornBaseX + cos * tipOffset - perpX * 7f, hornBaseY + sin * tipOffset * 0.6f - perpY * 4f, 4.6f);
        // Molten visor slit
        float visorX = x + cos * rx * 0.54f;
        float visorY = feetY + h * 0.64f + sin * 3f;
        shapeDrawer.setColor(dashing ? 1f : 1f, dashing ? 0.65f : 0.30f, dashing ? 0.16f : 0.08f, 1f);
        shapeDrawer.line(visorX + perpX * 6f, visorY + perpY * 2f,
            visorX - perpX * 6f, visorY - perpY * 2f, 3.0f);
    }

    private void drawFallbackWeapon(float x, float y, float aimDeg, WeaponVisualType type) {
        float cos = MathUtils.cosDeg(aimDeg);
        float sin = MathUtils.sinDeg(aimDeg);
        float perpX = -sin;
        float perpY = cos;

        switch (type) {
            case SHOTGUN -> {
                // Wide twin-barrel slate/amber shotgun
                shapeDrawer.setColor(0.24f, 0.24f, 0.30f, 1f);
                shapeDrawer.line(x - cos * 9f, y - sin * 9f, x + cos * 11f, y + sin * 11f, 9f);
                shapeDrawer.setColor(0.68f, 0.55f, 0.44f, 1f);
                shapeDrawer.line(x - cos * 10f, y - sin * 10f, x - cos * 1f, y - sin * 1f, 7f);
                shapeDrawer.setColor(0.76f, 0.80f, 0.84f, 1f);
                shapeDrawer.line(x + perpX * 2.2f, y + perpY * 2.2f,
                    x + cos * 12f + perpX * 2.2f, y + sin * 12f + perpY * 2.2f, 2.5f);
                shapeDrawer.line(x - perpX * 2.2f, y - perpY * 2.2f,
                    x + cos * 12f - perpX * 2.2f, y + sin * 12f - perpY * 2.2f, 2.5f);
            }
            case MINIGUN -> {
                // Rotary tri-barrel gatling core
                shapeDrawer.setColor(0.28f, 0.31f, 0.36f, 1f);
                shapeDrawer.filledCircle(x - cos * 4f, y - sin * 4f, 7f);
                shapeDrawer.setColor(0.84f, 0.72f, 0.48f, 1f);
                shapeDrawer.filledCircle(x - cos * 4f, y - sin * 4f, 3.8f);
                shapeDrawer.setColor(0.70f, 0.75f, 0.80f, 1f);
                for (int b = -1; b <= 1; b++) {
                    float ox = perpX * (b * 2.6f);
                    float oy = perpY * (b * 2.6f);
                    shapeDrawer.line(x + ox, y + oy, x + cos * 14f + ox, y + sin * 14f + oy, 2.2f);
                }
            }
            case RAILGUN -> {
                // Long twin cyan-coil railgun
                shapeDrawer.setColor(0.24f, 0.28f, 0.36f, 1f);
                shapeDrawer.line(x - cos * 10f, y - sin * 10f, x + cos * 18f, y + sin * 18f, 7.5f);
                shapeDrawer.setColor(0.45f, 0.92f, 0.98f, 0.95f);
                shapeDrawer.line(x - cos * 3f + perpX * 2.4f, y - sin * 3f + perpY * 2.4f,
                    x + cos * 17f + perpX * 2.4f, y + sin * 17f + perpY * 2.4f, 2f);
                shapeDrawer.line(x - cos * 3f - perpX * 2.4f, y - sin * 3f - perpY * 2.4f,
                    x + cos * 17f - perpX * 2.4f, y + sin * 17f - perpY * 2.4f, 2f);
                shapeDrawer.filledCircle(x + cos * 18f, y + sin * 18f, 2.8f);
            }
            case SIEGE -> {
                // Heavy armored mortar/siege cannon
                shapeDrawer.setColor(0.26f, 0.24f, 0.28f, 1f);
                shapeDrawer.line(x - cos * 11f, y - sin * 11f, x + cos * 14f, y + sin * 14f, 11.5f);
                shapeDrawer.setColor(0.86f, 0.58f, 0.36f, 1f);
                shapeDrawer.line(x - cos * 4f, y - sin * 4f, x + cos * 6f, y + sin * 6f, 8.5f);
                shapeDrawer.setColor(0.55f, 0.52f, 0.56f, 1f);
                shapeDrawer.filledCircle(x + cos * 14f, y + sin * 14f, 5.2f);
            }
            default -> {
                // Clean Death's Door pastel carbine
                shapeDrawer.setColor(0.22f, 0.24f, 0.30f, 1f);
                shapeDrawer.line(x - cos * 8f, y - sin * 8f, x + cos * 12f, y + sin * 12f, 6.2f);
                shapeDrawer.setColor(0.86f, 0.88f, 0.90f, 1f);
                shapeDrawer.line(x - cos * 4f, y - sin * 4f, x + cos * 11f, y + sin * 11f, 3.6f);
                shapeDrawer.setColor(0.45f, 0.84f, 0.88f, 0.95f);
                shapeDrawer.filledCircle(x + cos * 1f, y + sin * 1f, 2.0f);
            }
        }
    }

    private void renderElevatedVfx(Entity entity) {
        TransformComponent transform = Mappers.transform.get(entity);
        VfxComponent vfx = Mappers.vfx.get(entity);
        if (vfx == null) return;
        LifeTimeComponent life = Mappers.lifeTime.get(entity);
        float progress = (life != null && life.maxTime > 0f)
            ? MathUtils.clamp(1f - life.timer / life.maxTime, 0f, 1f)
            : 0f;
        TransformComponent drawTransform = transform;
        if (vfx.type == VfxType.MUZZLE_FLASH && vfx.followPlayerMuzzle
                && cachedPlayerEntity != null && spriteBank != null) {
            TransformComponent pt = Mappers.transform.get(cachedPlayerEntity);
            VisualComponent pv = Mappers.visual.get(cachedPlayerEntity);
            String regionKey = (pt != null && pv != null)
                ? PlayerPoseResolver.resolveActiveRegionKey(cachedPlayerEntity, pv, spriteBank)
                : null;
            if (regionKey != null) {
                PlayerPoseResolver.resolveDrawOffset(cachedPlayerEntity, pt, tmpRecoil);
                if (spriteBank.computeMuzzlePos3D(regionKey, pt.rotation, pt.x, pt.y,
                        tmpRecoil.x, tmpRecoil.y, tmpMuzzle)) {
                    renderScratchTransform.x = tmpMuzzle.x;
                    renderScratchTransform.y = tmpMuzzle.y
                        + (tmpMuzzle.z - IsoProjection.WEAPON_HOVER_Z) / IsoProjection.Y_SCALE;
                    renderScratchTransform.z = transform.z;
                    renderScratchTransform.size = transform.size;
                    renderScratchTransform.rotation = hasElevatedMuzzle ? elevMuzzleAimDeg : pt.rotation;
                    drawTransform = renderScratchTransform;
                }
            }
        } else if (Math.abs(vfx.visualZ - IsoProjection.WEAPON_HOVER_Z) > 0.01f) {
            renderScratchTransform.x = transform.x;
            renderScratchTransform.y = transform.y
                + (vfx.visualZ - IsoProjection.WEAPON_HOVER_Z) / IsoProjection.Y_SCALE;
            renderScratchTransform.z = transform.z;
            renderScratchTransform.size = transform.size;
            renderScratchTransform.rotation = transform.rotation;
            drawTransform = renderScratchTransform;
        }
        vfxRenderer.renderVfx(drawTransform, vfx, progress);
    }

    private void renderElevatedProjectile(Entity entity, boolean emissivePass) {
        TransformComponent transform = Mappers.transform.get(entity);
        VisualComponent visual = Mappers.visual.get(entity);
        if (visual == null) return;

        BulletComponent bullet = Mappers.bullet.get(entity);
        TransformComponent drawTransform = transform;
        if (bullet != null && Math.abs(bullet.spawnVisualZ - IsoProjection.WEAPON_HOVER_Z) > 0.01f) {
            float zShiftWorldY = (bullet.spawnVisualZ - IsoProjection.WEAPON_HOVER_Z) / IsoProjection.Y_SCALE;
            renderScratchTransform.x = transform.x;
            renderScratchTransform.y = transform.y + zShiftWorldY;
            renderScratchTransform.prevX = transform.prevX;
            renderScratchTransform.prevY = transform.prevY + zShiftWorldY;
            renderScratchTransform.z = transform.z;
            renderScratchTransform.size = transform.size;
            renderScratchTransform.rotation = transform.rotation;
            drawTransform = renderScratchTransform;
        }

        switch (visual.id) {
            case BULLET_SOUL_DART -> vfxRenderer.renderSoulDart(drawTransform, emissivePass);
            case BULLET_RAILGUN -> vfxRenderer.renderRailgunSlug(drawTransform, bullet, visual.variant, emissivePass);
            case BULLET_CANNON -> vfxRenderer.renderCannonShell(drawTransform, bullet, visual.variant, emissivePass);
            case BULLET_SHOTGUN -> vfxRenderer.renderShotgunPellet(drawTransform, bullet, visual.tint, emissivePass);
            case BULLET_MINIGUN -> vfxRenderer.renderMinigunTracer(drawTransform, bullet, visual.tint, emissivePass);
            case BULLET_BASIC -> vfxRenderer.renderBasicBullet(drawTransform, bullet, visual.tint, emissivePass);
            case ENEMY_BULLET_SLAG -> {
                float r = Math.max(4f, drawTransform.size * 0.5f);
                VelocityComponent vel = Mappers.velocity.get(entity);
                float dx = vel != null ? vel.x : 1f;
                float dy = vel != null ? vel.y : 0f;
                float lenSq = dx * dx + dy * dy;
                if (lenSq > 1f) {
                    float inv = 1f / (float) Math.sqrt(lenSq);
                    dx *= inv;
                    dy *= inv;
                    shapeDrawer.setColor(1f, 0.25f, 0.08f, emissivePass ? 0.45f : 0.42f);
                    shapeDrawer.line(drawTransform.x, drawTransform.y,
                        drawTransform.x - dx * r * 2.6f, drawTransform.y - dy * r * 2.6f, r * 1.1f);
                }
                shapeDrawer.setColor(1f, 0.23f, 0.12f, emissivePass ? 0.60f : 0.38f);
                shapeDrawer.filledCircle(drawTransform.x, drawTransform.y, r * 1.75f);
                shapeDrawer.setColor(1f, 0.35f, 0.12f, 1f);
                shapeDrawer.filledCircle(drawTransform.x, drawTransform.y, r);
                if (!emissivePass) {
                    shapeDrawer.setColor(1f, 0.88f, 0.54f, 0.95f);
                    shapeDrawer.filledCircle(drawTransform.x, drawTransform.y, r * 0.48f);
                }
            }
            default -> {
                shapeDrawer.setColor(visual.tint != null ? visual.tint : Color.WHITE);
                shapeDrawer.filledCircle(drawTransform.x, drawTransform.y, drawTransform.size * 0.5f);
            }
        }
        vfxRenderer.renderMissileArmingIndicator(drawTransform, bullet, emissivePass);
    }

    private float computeMoveFactor(Entity entity) {
        VelocityComponent vel = Mappers.velocity.get(entity);
        MovementComponent mov = Mappers.movement.get(entity);
        if (vel == null || mov == null || mov.maxSpeed <= 1f) return 0f;
        float speedSq = vel.x * vel.x + vel.y * vel.y;
        if (speedSq < 9f) return 0f;
        return MathUtils.clamp((float) Math.sqrt(speedSq) / mov.maxSpeed, 0f, 1f);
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
