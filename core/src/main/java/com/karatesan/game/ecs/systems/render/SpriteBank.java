package com.karatesan.game.ecs.systems.render;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.TextureAtlas;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.Disposable;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import com.badlogic.gdx.utils.ObjectMap;
import com.karatesan.game.ecs.components.render.WeaponVisualType;
import com.karatesan.game.ecs.factory.EnemyType;

import java.util.Random;

/**
 * Loads optional 360-degree baked entity/weapon sprites from {@code sprites/entities.atlas}
 * and generates procedural Death's Door-style pastel floor, soft shadows, organic blood
 * splatters, and vignette textures at startup.
 */
public class SpriteBank implements Disposable {

    public static final String[] RUN_OCTANT_KEYS = {
        "player_run_f", "player_run_fr", "player_run_r", "player_run_br",
        "player_run_b", "player_run_bl", "player_run_l", "player_run_fl"
    };

    private static final String ATLAS_PATH = "sprites/entities.atlas";
    private static final String MUZZLES_PATH = "sprites/muzzles.json";
    private static final String FLOOR_OVERRIDE_PATH = "sprites/floor_pastel.png";

    private record MuzzleMeta(float pxPerMeter, int origW, int origH, float anchorY, float[][] dirs) {}

    private TextureAtlas atlas;
    private Array<TextureAtlas.AtlasRegion> playerFrames;
    private final Array<Array<TextureAtlas.AtlasRegion>> playerRunFrames = new Array<>();
    private final Array<Array<TextureAtlas.AtlasRegion>> playerRunShootFrames = new Array<>();
    @SuppressWarnings("unchecked")
    private final Array<Array<TextureAtlas.AtlasRegion>>[] playerRunOctants = new Array[RUN_OCTANT_KEYS.length];
    private boolean playerBakedWithWeapon;
    private Array<TextureAtlas.AtlasRegion> enemyStandardFrames;
    private Array<TextureAtlas.AtlasRegion> enemySwarmerFrames;
    private Array<TextureAtlas.AtlasRegion> enemyTankFrames;
    private Array<TextureAtlas.AtlasRegion> enemyBoilerFrames;
    private Array<TextureAtlas.AtlasRegion> enemyGunnerFrames;
    private Array<TextureAtlas.AtlasRegion> enemyChargerFrames;
    private final Array<Array<TextureAtlas.AtlasRegion>> enemyStandardMoveFrames = new Array<>();
    private final Array<Array<TextureAtlas.AtlasRegion>> enemySwarmerMoveFrames = new Array<>();
    private final Array<Array<TextureAtlas.AtlasRegion>> enemyTankMoveFrames = new Array<>();
    private final Array<Array<TextureAtlas.AtlasRegion>> enemyBoilerMoveFrames = new Array<>();
    private final Array<Array<TextureAtlas.AtlasRegion>> enemyGunnerMoveFrames = new Array<>();
    private final Array<Array<TextureAtlas.AtlasRegion>> enemyChargerMoveFrames = new Array<>();

    private Array<TextureAtlas.AtlasRegion> weaponBasicFrames;
    private Array<TextureAtlas.AtlasRegion> weaponShotgunFrames;
    private Array<TextureAtlas.AtlasRegion> weaponMinigunFrames;
    private Array<TextureAtlas.AtlasRegion> weaponRailgunFrames;
    private Array<TextureAtlas.AtlasRegion> playerSiegeFrames;
    private final Array<Array<TextureAtlas.AtlasRegion>> playerSiegeShootFrames = new Array<>();
    private boolean playerSiegeCharMode;
    private float defaultPxPerMeter = 100f;
    private final ObjectMap<String, MuzzleMeta> muzzleMap = new ObjectMap<>();

    public final Texture softCircle;
    public final Texture wispyCloud;
    public final Texture contactShadow;
    public final Texture softContactShadow;
    public final Texture shadowCapsule;
    public final ShaderProgram silhouetteShadowShader;
    public final ShaderProgram hitFlashShader;
    public final Texture[] splatterTextures;
    public final Texture scorchTexture;
    public final Texture floorTexture;
    public final Texture floorMacroWashTexture;
    public final Texture groundAccentAtlas;
    public final TextureRegion[] groundAccents;
    public final Texture vignetteTexture;

    public SpriteBank() {
        for (int i = 0; i < playerRunOctants.length; i++) {
            playerRunOctants[i] = new Array<>();
        }
        loadAtlasIfPresent();
        this.softCircle = buildSoftCircleTexture(64);
        this.wispyCloud = buildWispyCloudTexture(128);
        this.contactShadow = buildContactShadowTexture(64);
        this.softContactShadow = buildSoftContactShadowTexture(64);
        this.shadowCapsule = buildShadowCapsuleTexture(64, 32);
        this.silhouetteShadowShader = buildSilhouetteShadowShader();
        this.hitFlashShader = buildHitFlashShader();
        this.splatterTextures = new Texture[4];
        for (int i = 0; i < splatterTextures.length; i++) {
            splatterTextures[i] = buildSplatterTexture(64, 1337L + i * 7919L);
        }
        this.scorchTexture = buildScorchTexture(64, 9011L);
        this.floorTexture = loadOrBuildFloorTexture();
        this.floorMacroWashTexture = buildMacroWashTexture(256);
        this.groundAccentAtlas = buildGroundAccentAtlas(512);
        int cellW = 170;
        int cellH = 256;
        this.groundAccents = new TextureRegion[] {
            new TextureRegion(groundAccentAtlas, 0, 0, cellW, cellH),
            new TextureRegion(groundAccentAtlas, cellW, 0, cellW, cellH),
            new TextureRegion(groundAccentAtlas, cellW * 2, 0, 512 - cellW * 2, cellH),
            new TextureRegion(groundAccentAtlas, 0, cellH, cellW, cellH),
            new TextureRegion(groundAccentAtlas, cellW, cellH, cellW, cellH),
            new TextureRegion(groundAccentAtlas, cellW * 2, cellH, 512 - cellW * 2, cellH)
        };
        this.vignetteTexture = buildVignetteTexture(128);
    }

    private void loadAtlasIfPresent() {
        FileHandle handle = Gdx.files.internal(ATLAS_PATH);
        if (!handle.exists()) {
            return;
        }
        atlas = new TextureAtlas(handle);
        playerFrames = atlas.findRegions("player_idle");
        if (playerFrames != null && playerFrames.size > 0) {
            playerBakedWithWeapon = true;
        } else {
            playerFrames = atlas.findRegions("player");
            playerBakedWithWeapon = false;
        }
        loadAnimFrames(playerRunFrames, "player_run");
        loadAnimFrames(playerRunShootFrames, "player_run_shoot");
        boolean hasAnyOctant = false;
        for (int i = 0; i < RUN_OCTANT_KEYS.length; i++) {
            loadAnimFrames(playerRunOctants[i], RUN_OCTANT_KEYS[i]);
            if (playerRunOctants[i].size > 0) {
                hasAnyOctant = true;
            }
        }
        if (hasAnyOctant || playerRunFrames.size > 0 || playerRunShootFrames.size > 0) {
            playerBakedWithWeapon = true;
        }

        enemyStandardFrames = atlas.findRegions("enemy_standard");
        enemySwarmerFrames = atlas.findRegions("enemy_swarmer");
        enemyTankFrames = atlas.findRegions("enemy_tank");
        enemyBoilerFrames = atlas.findRegions("enemy_boiler");
        enemyGunnerFrames = atlas.findRegions("enemy_gunner");
        enemyChargerFrames = atlas.findRegions("enemy_charger");
        loadAnimFrames(enemyStandardMoveFrames, "enemy_standard");
        loadAnimFrames(enemySwarmerMoveFrames, "enemy_swarmer");
        loadAnimFrames(enemyTankMoveFrames, "enemy_tank");
        loadAnimFrames(enemyBoilerMoveFrames, "enemy_boiler");
        loadAnimFrames(enemyGunnerMoveFrames, "enemy_gunner");
        loadAnimFrames(enemyChargerMoveFrames, "enemy_charger");

        weaponBasicFrames = atlas.findRegions("weapon_basic");
        weaponShotgunFrames = atlas.findRegions("weapon_shotgun");
        weaponMinigunFrames = atlas.findRegions("weapon_minigun");
        weaponRailgunFrames = atlas.findRegions("weapon_railgun");
        playerSiegeFrames = atlas.findRegions("player_siege_idle");
        if (playerSiegeFrames != null && playerSiegeFrames.size > 0) {
            playerSiegeCharMode = true;
        } else {
            playerSiegeFrames = atlas.findRegions("player_siege");
            if (playerSiegeFrames != null && playerSiegeFrames.size > 0) {
                playerSiegeCharMode = true;
            } else {
                playerSiegeFrames = atlas.findRegions("weapon_siege");
                playerSiegeCharMode = false;
            }
        }
        loadAnimFrames(playerSiegeShootFrames, "player_siege_shoot");
        if (playerSiegeShootFrames.size > 0) {
            playerSiegeCharMode = true;
        }

        loadMuzzlesIfPresent();
    }

    private void loadAnimFrames(Array<Array<TextureAtlas.AtlasRegion>> dest, String prefix) {
        dest.clear();
        for (int i = 0; i < 64; i++) {
            String key = String.format(java.util.Locale.ROOT, "%s_f%02d", prefix, i);
            Array<TextureAtlas.AtlasRegion> dirs = atlas.findRegions(key);
            if (dirs == null || dirs.size == 0) {
                break;
            }
            dest.add(dirs);
        }
    }

    private void loadMuzzlesIfPresent() {
        muzzleMap.clear();
        defaultPxPerMeter = 100f;
        FileHandle mh = Gdx.files.internal(MUZZLES_PATH);
        if (!mh.exists()) {
            return;
        }
        JsonValue root = new JsonReader().parse(mh);
        float metaAnchorY = 0.20f;
        JsonValue metaNode = root.get("_meta");
        if (metaNode != null && metaNode.isObject()) {
            defaultPxPerMeter = metaNode.getFloat("px_per_m", 100f);
            metaAnchorY = metaNode.getFloat("anchor_y", 0.20f);
        }
        for (JsonValue entry = root.child; entry != null; entry = entry.next) {
            if ("_meta".equals(entry.name)) {
                continue;
            }
            if (entry.isObject()) {
                float pxPerM = entry.getFloat("px_per_m", defaultPxPerMeter);
                int origW = entry.getInt("orig_w", 320);
                int origH = entry.getInt("orig_h", 320);
                float anchorY = entry.getFloat("anchor_y", metaAnchorY);
                JsonValue dirsNode = entry.get("dirs");
                if (dirsNode == null || !dirsNode.isArray()) {
                    continue;
                }
                int n = dirsNode.size;
                float[][] arr = new float[n][5];
                int i = 0;
                for (JsonValue item = dirsNode.child; item != null && i < n; item = item.next, i++) {
                    arr[i][0] = item.getFloat("u", 0.5f);
                    arr[i][1] = item.getFloat("v", 0.5f);
                    arr[i][2] = item.getFloat("mx", 0f);
                    arr[i][3] = item.getFloat("my", 0f);
                    arr[i][4] = item.getFloat("mz", 0f);
                }
                muzzleMap.put(entry.name, new MuzzleMeta(pxPerM, origW, origH, anchorY, arr));
            } else if (entry.isArray()) {
                // Backward compatibility for legacy array-only muzzles.json
                int n = entry.size;
                float[][] arr = new float[n][5];
                int i = 0;
                for (JsonValue item = entry.child; item != null && i < n; item = item.next, i++) {
                    arr[i][0] = item.getFloat("u", 0.5f);
                    arr[i][1] = item.getFloat("v", 0.5f);
                }
                muzzleMap.put(entry.name, new MuzzleMeta(defaultPxPerMeter, 160, 160, metaAnchorY, arr));
            }
        }
    }

    public boolean hasAtlas() {
        return atlas != null;
    }

    public Array<TextureAtlas.AtlasRegion> getPlayerFrames() {
        return playerFrames;
    }

    public Array<Array<TextureAtlas.AtlasRegion>> getPlayerRunFrames() {
        return playerRunFrames;
    }

    public Array<Array<TextureAtlas.AtlasRegion>> getPlayerRunShootFrames() {
        return playerRunShootFrames;
    }

    public Array<Array<TextureAtlas.AtlasRegion>> getPlayerRunOctantFrames(int octant) {
        if (octant >= 0 && octant < playerRunOctants.length && playerRunOctants[octant].size > 0) {
            return playerRunOctants[octant];
        }
        return playerRunFrames;
    }

    public boolean hasPlayerRunOctants() {
        for (Array<Array<TextureAtlas.AtlasRegion>> oct : playerRunOctants) {
            if (oct.size > 0) return true;
        }
        return false;
    }

    public float getRegionPxPerMeter(String regionKey) {
        if (regionKey == null) return defaultPxPerMeter;
        MuzzleMeta meta = muzzleMap.get(regionKey);
        return meta != null ? meta.pxPerMeter : defaultPxPerMeter;
    }

    public boolean isPlayerBakedWithWeapon() {
        return playerBakedWithWeapon;
    }

    public Array<TextureAtlas.AtlasRegion> getPlayerSiegeFrames() {
        return playerSiegeFrames;
    }

    public Array<Array<TextureAtlas.AtlasRegion>> getPlayerSiegeShootFrames() {
        return playerSiegeShootFrames;
    }

    public boolean isPlayerSiegeCharMode() {
        return playerSiegeCharMode;
    }

    /** Returns normalized [u, v, mx, my, mz] muzzle entry for a baked region & angle, or null if unavailable. */
    public float[] getMuzzleUV(String regionKey, float angleDeg) {
        MuzzleMeta meta = muzzleMap.get(regionKey);
        if (meta == null || meta.dirs.length == 0) return null;
        float step = 360f / meta.dirs.length;
        int idx = Math.floorMod(Math.round(angleDeg / step), meta.dirs.length);
        return meta.dirs[idx];
    }

    /**
     * Computes pixel-exact 3D-decoupled muzzle position for a baked player/siege region.
     * Writes {@code (muzzleWorldX, muzzleWorldY, muzzleVisualZ)} into {@code out} without allocating.
     * Gameplay (x, y) stays strictly on the true 2D barrel tip; {@code out.z} captures exact screen height.
     */
    public boolean computeMuzzlePos3D(String regionKey, float angleDeg,
                                      float playerX, float playerY,
                                      float drawOffsetX, float drawOffsetY,
                                      Vector3 out) {
        MuzzleMeta meta = muzzleMap.get(regionKey);
        if (meta == null || meta.dirs.length == 0) return false;
        float step = 360f / meta.dirs.length;
        int idx = Math.floorMod(Math.round(angleDeg / step), meta.dirs.length);
        float[] d = meta.dirs[idx];
        float unitScale = IsoProjection.WORLD_UNITS_PER_METER / meta.pxPerMeter;
        float dyScreen = (d[1] - meta.anchorY) * meta.origH * unitScale;
        float worldOffX = d[2] * IsoProjection.WORLD_UNITS_PER_METER + drawOffsetX;
        float worldOffY = d[3] * IsoProjection.WORLD_UNITS_PER_METER + (drawOffsetY / IsoProjection.Y_SCALE);
        float muzzleZ = (dyScreen + drawOffsetY) - worldOffY * IsoProjection.Y_SCALE;
        out.set(playerX + worldOffX, playerY + worldOffY, muzzleZ);
        return true;
    }

    public float getDefaultPxPerMeter() {
        return defaultPxPerMeter;
    }

    public Array<Array<TextureAtlas.AtlasRegion>> getEnemyMoveFrames(EnemyType type) {
        if (type == null) return enemyStandardMoveFrames;
        return switch (type) {
            case SWARMER -> enemySwarmerMoveFrames;
            case TANK -> enemyTankMoveFrames;
            case BOILER -> enemyBoilerMoveFrames;
            case GUNNER -> enemyGunnerMoveFrames;
            case CHARGER -> enemyChargerMoveFrames;
            default -> enemyStandardMoveFrames;
        };
    }

    public Array<TextureAtlas.AtlasRegion> getEnemyFrames(EnemyType type) {
        if (type == null) return enemyStandardFrames;
        return switch (type) {
            case SWARMER -> enemySwarmerFrames;
            case TANK -> enemyTankFrames;
            case BOILER -> enemyBoilerFrames;
            case GUNNER -> enemyGunnerFrames;
            case CHARGER -> enemyChargerFrames;
            default -> enemyStandardFrames;
        };
    }

    public Array<TextureAtlas.AtlasRegion> getWeaponFrames(WeaponVisualType type) {
        if (type == null) return weaponBasicFrames;
        return switch (type) {
            case SHOTGUN -> weaponShotgunFrames;
            case MINIGUN -> weaponMinigunFrames;
            case RAILGUN -> weaponRailgunFrames;
            case SIEGE -> null;
            default -> weaponBasicFrames;
        };
    }

    /**
     * Selects the closest baked frame for any full-360° angle (0° = +X East, 90° = +Y North).
     */
    public static TextureAtlas.AtlasRegion selectRegion(Array<TextureAtlas.AtlasRegion> frames, float angleDeg) {
        if (frames == null || frames.size == 0) return null;
        float step = 360f / frames.size;
        int idx = Math.floorMod(Math.round(angleDeg / step), frames.size);
        return frames.get(idx);
    }

    private Texture buildSoftCircleTexture(int size) {
        Pixmap pm = new Pixmap(size, size, Pixmap.Format.RGBA8888);
        float center = (size - 1) * 0.5f;
        float invRadius = 1f / (size * 0.5f);
        for (int y = 0; y < size; y++) {
            float dy = (y - center) * invRadius;
            for (int x = 0; x < size; x++) {
                float dx = (x - center) * invRadius;
                float d = (float) Math.sqrt(dx * dx + dy * dy);
                float a = MathUtils.clamp(1f - d, 0f, 1f);
                a = a * a;
                pm.drawPixel(x, y, Color.rgba8888(1f, 1f, 1f, a));
            }
        }
        Texture tex = new Texture(pm);
        tex.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        pm.dispose();
        return tex;
    }

    private Texture buildWispyCloudTexture(int size) {
        final float[] lx = {0.50f, 0.33f, 0.67f, 0.44f, 0.61f, 0.42f, 0.66f, 0.25f, 0.75f};
        final float[] ly = {0.50f, 0.42f, 0.44f, 0.66f, 0.64f, 0.31f, 0.30f, 0.58f, 0.58f};
        final float[] lr = {0.38f, 0.27f, 0.28f, 0.27f, 0.24f, 0.22f, 0.19f, 0.19f, 0.17f};
        final float[] lw = {0.42f, 0.30f, 0.28f, 0.26f, 0.24f, 0.24f, 0.18f, 0.20f, 0.18f};

        Pixmap pm = new Pixmap(size, size, Pixmap.Format.RGBA8888);
        float invSize = 1f / Math.max(1f, size - 1f);
        for (int y = 0; y < size; y++) {
            float ny = y * invSize;
            float cy = ny - 0.5f;
            for (int x = 0; x < size; x++) {
                float nx = x * invSize;
                float cx = nx - 0.5f;
                float distC = (float) Math.sqrt(cx * cx + cy * cy);
                if (distC >= 0.50f) continue;

                float a = 0f;
                for (int i = 0; i < lx.length; i++) {
                    float dx = nx - lx[i];
                    float dy = ny - ly[i];
                    float d = (float) Math.sqrt(dx * dx + dy * dy);
                    if (d < lr[i]) {
                        float inv = 1f - d / lr[i];
                        a += lw[i] * inv * inv * (3f - 2f * inv);
                    }
                }
                if (distC > 0.48f) {
                    float edge = MathUtils.clamp((0.50f - distC) / 0.02f, 0f, 1f);
                    a *= edge * edge * (3f - 2f * edge);
                }
                a = MathUtils.clamp(a, 0f, 1f);
                if (a > 0f) {
                    pm.drawPixel(x, y, Color.rgba8888(1f, 1f, 1f, a));
                }
            }
        }
        Texture tex = new Texture(pm);
        tex.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        pm.dispose();
        return tex;
    }

    private Texture buildContactShadowTexture(int size) {
        Pixmap pm = new Pixmap(size, size, Pixmap.Format.RGBA8888);
        float center = (size - 1) * 0.5f;
        float invRadius = 1f / (size * 0.5f);
        for (int y = 0; y < size; y++) {
            float dy = (y - center) * invRadius;
            for (int x = 0; x < size; x++) {
                float dx = (x - center) * invRadius;
                float d = (float) Math.sqrt(dx * dx + dy * dy);
                float a;
                if (d >= 1f) {
                    a = 0f;
                } else if (d <= 0.52f) {
                    a = 1f;
                } else {
                    float t = (d - 0.52f) / 0.48f;
                    float inv = 1f - t;
                    a = inv * inv * (3f - 2f * inv);
                }
                pm.drawPixel(x, y, Color.rgba8888(1f, 1f, 1f, a));
            }
        }
        Texture tex = new Texture(pm);
        tex.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        pm.dispose();
        return tex;
    }

    private Texture buildScorchTexture(int size, long seed) {
        Random rng = new Random(seed);
        Pixmap pm = new Pixmap(size, size, Pixmap.Format.RGBA8888);
        float half = (size - 1) * 0.5f;
        float invR = 1f / (size * 0.48f);
        float p1 = rng.nextFloat() * MathUtils.PI2;
        float p2 = rng.nextFloat() * MathUtils.PI2;
        float rayPhase = rng.nextFloat() * MathUtils.PI2;

        for (int y = 0; y < size; y++) {
            float ny = (y - half) * invR;
            for (int x = 0; x < size; x++) {
                float nx = (x - half) * invR;
                float r = (float) Math.sqrt(nx * nx + ny * ny);
                if (r >= 1.05f) continue;
                float ang = MathUtils.atan2(ny, nx);
                float ray = 0.5f + 0.5f * MathUtils.sin(ang * 9f + rayPhase);
                float edge = 0.78f + 0.14f * MathUtils.sin(ang * 3f + p1) + 0.08f * MathUtils.sin(ang * 5f + p2) + ray * ray * 0.22f;
                float norm = r / Math.max(0.35f, edge);
                if (norm >= 1f) continue;
                float inv = 1f - norm;
                float alpha = MathUtils.clamp((float) Math.exp(-norm * norm * 2.6f) * 0.85f + inv * inv * 0.35f, 0f, 1f);
                float shade = MathUtils.lerp(0.68f, 1.0f, norm);
                pm.drawPixel(x, y, Color.rgba8888(shade, shade, shade, alpha));
            }
        }
        Texture tex = new Texture(pm);
        tex.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        pm.dispose();
        return tex;
    }

    private Texture buildSoftContactShadowTexture(int size) {
        Pixmap pm = new Pixmap(size, size, Pixmap.Format.RGBA8888);
        float center = (size - 1) * 0.5f;
        float invRadius = 1f / (size * 0.5f);
        for (int y = 0; y < size; y++) {
            float dy = (y - center) * invRadius;
            for (int x = 0; x < size; x++) {
                float dx = (x - center) * invRadius;
                float dSq = dx * dx + dy * dy;
                float a;
                if (dSq >= 1f) {
                    a = 0f;
                } else {
                    float inv = 1f - dSq;
                    a = inv * inv * (float) Math.exp(-1.5f * dSq);
                }
                pm.drawPixel(x, y, Color.rgba8888(1f, 1f, 1f, a));
            }
        }
        Texture tex = new Texture(pm);
        tex.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        pm.dispose();
        return tex;
    }

    private Texture buildShadowCapsuleTexture(int width, int height) {
        Pixmap pm = new Pixmap(width, height, Pixmap.Format.RGBA8888);
        float halfH = (height - 1) * 0.5f;
        float maxX = (width - 1) - halfH;
        for (int y = 0; y < height; y++) {
            float dy = (y - halfH) / halfH;
            for (int x = 0; x < width; x++) {
                float cx = MathUtils.clamp(x, halfH, maxX);
                float dx = (x - cx) / halfH;
                float d = (float) Math.sqrt(dx * dx + dy * dy);
                float a;
                if (d >= 1f) {
                    a = 0f;
                } else if (d <= 0.35f) {
                    a = 1f;
                } else {
                    float t = (d - 0.35f) / 0.65f;
                    float inv = 1f - t;
                    a = inv * inv * (3f - 2f * inv);
                }
                pm.drawPixel(x, y, Color.rgba8888(1f, 1f, 1f, a));
            }
        }
        Texture tex = new Texture(pm);
        tex.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        pm.dispose();
        return tex;
    }

    private ShaderProgram buildSilhouetteShadowShader() {
        String vert =
            "attribute vec4 " + ShaderProgram.POSITION_ATTRIBUTE + ";\n"
            + "attribute vec4 " + ShaderProgram.COLOR_ATTRIBUTE + ";\n"
            + "attribute vec2 " + ShaderProgram.TEXCOORD_ATTRIBUTE + "0;\n"
            + "uniform mat4 u_projTrans;\n"
            + "varying vec4 v_color;\n"
            + "varying vec2 v_texCoords;\n"
            + "void main() {\n"
            + "    v_color = " + ShaderProgram.COLOR_ATTRIBUTE + ";\n"
            + "    v_color.a = v_color.a * (255.0 / 254.0);\n"
            + "    v_texCoords = " + ShaderProgram.TEXCOORD_ATTRIBUTE + "0;\n"
            + "    gl_Position = u_projTrans * " + ShaderProgram.POSITION_ATTRIBUTE + ";\n"
            + "}\n";
        String frag =
            "#ifdef GL_ES\n"
            + "#define LOWP lowp\n"
            + "precision mediump float;\n"
            + "#else\n"
            + "#define LOWP\n"
            + "#endif\n"
            + "varying LOWP vec4 v_color;\n"
            + "varying vec2 v_texCoords;\n"
            + "uniform sampler2D u_texture;\n"
            + "void main() {\n"
            + "    float a = texture2D(u_texture, v_texCoords).a;\n"
            + "    gl_FragColor = vec4(v_color.rgb, v_color.a * a);\n"
            + "}\n";
        ShaderProgram shader = new ShaderProgram(vert, frag);
        if (!shader.isCompiled()) {
            Gdx.app.error("SpriteBank", "Silhouette shadow shader failed: " + shader.getLog());
            shader.dispose();
            return null;
        }
        return shader;
    }

    private ShaderProgram buildHitFlashShader() {
        String vert =
            "attribute vec4 " + ShaderProgram.POSITION_ATTRIBUTE + ";\n"
            + "attribute vec4 " + ShaderProgram.COLOR_ATTRIBUTE + ";\n"
            + "attribute vec2 " + ShaderProgram.TEXCOORD_ATTRIBUTE + "0;\n"
            + "uniform mat4 u_projTrans;\n"
            + "varying vec4 v_color;\n"
            + "varying vec2 v_texCoords;\n"
            + "void main() {\n"
            + "    v_color = " + ShaderProgram.COLOR_ATTRIBUTE + ";\n"
            + "    v_color.a = v_color.a * (255.0 / 254.0);\n"
            + "    v_texCoords = " + ShaderProgram.TEXCOORD_ATTRIBUTE + "0;\n"
            + "    gl_Position = u_projTrans * " + ShaderProgram.POSITION_ATTRIBUTE + ";\n"
            + "}\n";
        String frag =
            "#ifdef GL_ES\n"
            + "#define LOWP lowp\n"
            + "precision mediump float;\n"
            + "#else\n"
            + "#define LOWP\n"
            + "#endif\n"
            + "varying LOWP vec4 v_color;\n"
            + "varying vec2 v_texCoords;\n"
            + "uniform sampler2D u_texture;\n"
            + "uniform float u_flash;\n"
            + "void main() {\n"
            + "    vec4 tex = texture2D(u_texture, v_texCoords);\n"
            + "    vec3 rgb = mix(tex.rgb * v_color.rgb, vec3(1.0, 0.98, 0.95), clamp(u_flash, 0.0, 1.0));\n"
            + "    gl_FragColor = vec4(rgb, tex.a * v_color.a);\n"
            + "}\n";
        ShaderProgram shader = new ShaderProgram(vert, frag);
        if (!shader.isCompiled()) {
            Gdx.app.error("SpriteBank", "Hit flash shader failed: " + shader.getLog());
            shader.dispose();
            return null;
        }
        return shader;
    }

    private Texture buildSplatterTexture(int size, long seed) {
        Random rng = new Random(seed);
        Pixmap pm = new Pixmap(size, size, Pixmap.Format.RGBA8888);
        pm.setColor(0f, 0f, 0f, 0f);
        pm.fill();

        int lobeCount = 4 + rng.nextInt(3);
        float[] lx = new float[lobeCount + 1];
        float[] ly = new float[lobeCount + 1];
        float[] lr = new float[lobeCount + 1];

        // Central irregular body
        lx[0] = size * 0.5f + (rng.nextFloat() - 0.5f) * 3f;
        ly[0] = size * 0.5f + (rng.nextFloat() - 0.5f) * 3f;
        lr[0] = size * (0.19f + rng.nextFloat() * 0.05f);

        // Radiating lobes
        for (int i = 1; i <= lobeCount; i++) {
            float angle = (i - 1) * (MathUtils.PI2 / lobeCount) + (rng.nextFloat() - 0.5f) * 0.7f;
            float dist = size * (0.11f + rng.nextFloat() * 0.14f);
            lx[i] = size * 0.5f + MathUtils.cos(angle) * dist;
            ly[i] = size * 0.5f + MathUtils.sin(angle) * dist;
            lr[i] = size * (0.07f + rng.nextFloat() * 0.08f);
        }

        // Tiny satellite droplets
        int dotCount = 4 + rng.nextInt(4);
        float[] dx = new float[dotCount];
        float[] dy = new float[dotCount];
        float[] dr = new float[dotCount];
        for (int i = 0; i < dotCount; i++) {
            float angle = rng.nextFloat() * MathUtils.PI2;
            float dist = size * (0.28f + rng.nextFloat() * 0.16f);
            dx[i] = size * 0.5f + MathUtils.cos(angle) * dist;
            dy[i] = size * 0.5f + MathUtils.sin(angle) * dist;
            dr[i] = size * (0.028f + rng.nextFloat() * 0.03f);
        }

        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                float minNorm = 99f;
                for (int i = 0; i < lx.length; i++) {
                    float px = x - lx[i];
                    float py = y - ly[i];
                    float n = (float) Math.sqrt(px * px + py * py) / lr[i];
                    if (n < minNorm) minNorm = n;
                }
                for (int i = 0; i < dotCount; i++) {
                    float px = x - dx[i];
                    float py = y - dy[i];
                    float n = (float) Math.sqrt(px * px + py * py) / dr[i];
                    if (n < minNorm) minNorm = n;
                }
                if (minNorm < 1.05f) {
                    float alpha = MathUtils.clamp((1.05f - minNorm) / 0.18f, 0f, 1f);
                    // Subtle darker outer rim for stylized pooled liquid look
                    float shade = minNorm > 0.72f ? 0.78f : 1.0f;
                    pm.drawPixel(x, y, Color.rgba8888(shade, shade, shade, alpha));
                }
            }
        }

        Texture tex = new Texture(pm);
        tex.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        pm.dispose();
        return tex;
    }

    private Texture loadOrBuildFloorTexture() {
        FileHandle override = Gdx.files.internal(FLOOR_OVERRIDE_PATH);
        if (override.exists()) {
            Texture custom = new Texture(override, true);
            custom.setWrap(Texture.TextureWrap.Repeat, Texture.TextureWrap.Repeat);
            custom.setFilter(Texture.TextureFilter.MipMapLinearLinear, Texture.TextureFilter.Linear);
            return custom;
        }

        int size = 256;
        int tilesPerAxis = 4;
        int tileSize = size / tilesPerAxis;
        Pixmap pm = new Pixmap(size, size, Pixmap.Format.RGBA8888);
        Random rng = new Random(4049L);

        // Precompute subtle per-tile tint variation so the 4x4 grid feels organic & seamless
        float[][] tileLift = new float[tilesPerAxis][tilesPerAxis];
        for (int ty = 0; ty < tilesPerAxis; ty++) {
            for (int tx = 0; tx < tilesPerAxis; tx++) {
                tileLift[ty][tx] = (rng.nextFloat() - 0.5f) * 0.055f;
            }
        }

        // Death's Door faded sage-slate stone base (#535D63) with muted grout (#3F484E)
        float baseR = 0.325f;
        float baseG = 0.365f;
        float baseB = 0.388f;

        for (int y = 0; y < size; y++) {
            int row = y / tileSize;
            int localY = y % tileSize;
            // Subtle running-bond offset on alternate rows
            int shiftedX = (xShift(row, tileSize));
            for (int x = 0; x < size; x++) {
                int sx = (x + shiftedX) % size;
                int col = sx / tileSize;
                int localX = sx % tileSize;

                float lift = tileLift[row][col];
                float r = baseR + lift;
                float g = baseG + lift * 1.05f;
                float b = baseB + lift * 0.95f;

                // Soft organic stone grain
                int h = (x * 374761393 + y * 668265263) ^ (x * y);
                h = (h ^ (h >>> 13)) * 1274126177;
                float grain = (((h ^ (h >>> 16)) & 0xFF) / 255f - 0.5f) * 0.032f;
                r += grain;
                g += grain;
                b += grain;

                int edgeDist = Math.min(Math.min(localX, tileSize - 1 - localX),
                    Math.min(localY, tileSize - 1 - localY));
                if (edgeDist <= 1) {
                    // Muted slate grout seam
                    r = 0.245f + grain * 0.5f;
                    g = 0.280f + grain * 0.5f;
                    b = 0.305f + grain * 0.5f;
                } else if (edgeDist == 2) {
                    // Top-left warm bevel highlight, bottom-right soft shadow
                    if (localX == 2 || localY == 2) {
                        r += 0.032f;
                        g += 0.034f;
                        b += 0.030f;
                    } else {
                        r -= 0.025f;
                        g -= 0.025f;
                        b -= 0.020f;
                    }
                } else if (edgeDist == 3 && ((x + y) & 15) < 2) {
                    // Occasional weathered moss speck near grout
                    r -= 0.015f;
                    g += 0.018f;
                    b -= 0.015f;
                }

                pm.drawPixel(x, y, Color.rgba8888(
                    MathUtils.clamp(r, 0f, 1f),
                    MathUtils.clamp(g, 0f, 1f),
                    MathUtils.clamp(b, 0f, 1f),
                    1f));
            }
        }

        Texture tex = new Texture(pm);
        tex.setWrap(Texture.TextureWrap.Repeat, Texture.TextureWrap.Repeat);
        tex.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        pm.dispose();
        return tex;
    }

    private static int xShift(int row, int tileSize) {
        return (row % 2 == 1) ? tileSize / 2 : 0;
    }

    private Texture buildVignetteTexture(int size) {
        Pixmap pm = new Pixmap(size, size, Pixmap.Format.RGBA8888);
        float center = (size - 1) * 0.5f;
        float invHalf = 1f / (size * 0.5f);
        for (int y = 0; y < size; y++) {
            float dy = (y - center) * invHalf;
            for (int x = 0; x < size; x++) {
                float dx = (x - center) * invHalf;
                float d = (float) Math.sqrt(dx * dx + dy * dy);
                float t = MathUtils.clamp((d - 0.58f) / 0.85f, 0f, 1f);
                float alpha = t * t * 0.42f;
                pm.drawPixel(x, y, Color.rgba8888(0.09f, 0.08f, 0.14f, alpha));
            }
        }
        Texture tex = new Texture(pm);
        tex.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        pm.dispose();
        return tex;
    }

    /**
     * Seamless 256x256 periodic FBM macro wash centered at 0.5 gray for 2x-multiply blending
     * (GL_DST_COLOR, GL_SRC_COLOR): subtle ±8–10% warm sunlit ochre vs cool lavender-slate variation.
     */
    private Texture buildMacroWashTexture(int size) {
        Pixmap pm = new Pixmap(size, size, Pixmap.Format.RGBA8888);
        float tau = MathUtils.PI2;
        for (int y = 0; y < size; y++) {
            float v = y / (float) size;
            for (int x = 0; x < size; x++) {
                float u = x / (float) size;
                // Periodic multi-frequency waves (exact seamless wrap across [0, 1])
                float n1 = MathUtils.sin(tau * (u * 1f + 0.13f)) * MathUtils.cos(tau * (v * 1f + 0.37f));
                float n2 = MathUtils.sin(tau * (u * 2f - v * 1f + 0.61f)) * 0.55f;
                float n3 = MathUtils.cos(tau * (u * 1f + v * 2f + 0.19f)) * 0.45f;
                float n4 = MathUtils.sin(tau * (u * 3f + v * 2f + 0.83f)) * 0.25f;
                float warm = (n1 + n2 + n3 + n4) * 0.036f; // ~±14–16% sunlit/cool variation at 2x mul
                float shade = (n1 * 0.7f - n3 * 0.6f + n4 * 0.5f) * 0.034f;
                float r = MathUtils.clamp(0.50f + shade + warm * 0.90f, 0.41f, 0.59f);
                float g = MathUtils.clamp(0.50f + shade + warm * 0.40f, 0.41f, 0.59f);
                float b = MathUtils.clamp(0.50f + shade - warm * 0.58f, 0.41f, 0.59f);
                pm.drawPixel(x, y, Color.rgba8888(r, g, b, 1f));
            }
        }
        Texture tex = new Texture(pm, true);
        tex.setWrap(Texture.TextureWrap.Repeat, Texture.TextureWrap.Repeat);
        tex.setFilter(Texture.TextureFilter.MipMapLinearLinear, Texture.TextureFilter.Linear);
        pm.dispose();
        return tex;
    }

    /**
     * Single 512x512 packed 3x2 atlas of muted Death's Door watercolor ground accents:
     * [0] single small weathered flagstone, [1] broken 2–3 stone cluster, [2] soft moss bed,
     * [3] subtle hairline stone crack, [4] pale pebble cluster, [5] faint weathered petals.
     */
    private Texture buildGroundAccentAtlas(int size) {
        Pixmap pm = new Pixmap(size, size, Pixmap.Format.RGBA8888);
        pm.setColor(0f, 0f, 0f, 0f);
        pm.fill();
        int cellW = 170;
        int cellH = size / 2;
        Random rng = new Random(9187L);

        drawSingleFlagstone(pm, 0, 0, cellW, cellH, rng);
        drawBrokenStoneCluster(pm, cellW, 0, cellW, cellH, rng);
        drawMossTuft(pm, cellW * 2, 0, size - cellW * 2, cellH, rng);
        drawHairlineCrack(pm, 0, cellH, cellW, cellH, rng);
        drawPebbleCluster(pm, cellW, cellH, cellW, cellH, rng);
        drawWeatheredPetals(pm, cellW * 2, cellH, size - cellW * 2, cellH, rng);

        Texture tex = new Texture(pm, true);
        tex.setFilter(Texture.TextureFilter.MipMapLinearLinear, Texture.TextureFilter.Linear);
        pm.dispose();
        return tex;
    }

    private void drawSingleFlagstone(Pixmap pm, int ox, int oy, int cw, int ch, Random rng) {
        float cx = ox + cw * 0.5f;
        float cy = oy + ch * 0.5f;
        float rx = cw * 0.28f;
        float ry = ch * 0.22f;
        // Soft diffused edge shadow (no harsh outline)
        drawSoftBlob(pm, cx + 2f, cy + 3f, rx * 1.12f, ry * 1.12f, 0.19f, 0.21f, 0.25f, 0.42f, 0.55f);
        // Main weathered rounded slab
        drawSoftBlob(pm, cx, cy, rx, ry, 0.47f, 0.49f, 0.48f, 0.84f, 0.36f);
        // Watercolor mottling blotches
        for (int i = 0; i < 6; i++) {
            float bx = cx + (rng.nextFloat() - 0.5f) * rx * 1.1f;
            float by = cy + (rng.nextFloat() - 0.5f) * ry * 1.1f;
            float lift = (rng.nextFloat() - 0.5f) * 0.08f;
            drawSoftBlob(pm, bx, by, rx * 0.48f, ry * 0.44f,
                0.47f + lift, 0.49f + lift * 1.05f, 0.48f + lift * 0.85f, 0.36f, 0.78f);
        }
        // Subtle sunlit warm edge
        drawSoftBlob(pm, cx - rx * 0.22f, cy - ry * 0.22f, rx * 0.52f, ry * 0.46f,
            0.56f, 0.57f, 0.54f, 0.28f, 0.75f);
    }

    private void drawBrokenStoneCluster(Pixmap pm, int ox, int oy, int cw, int ch, Random rng) {
        float cx = ox + cw * 0.5f;
        float cy = oy + ch * 0.5f;
        float[][] stones = {
            {-0.18f, -0.09f, 0.18f, 0.13f},
            { 0.16f, -0.06f, 0.14f, 0.11f},
            { 0.01f,  0.14f, 0.16f, 0.10f}
        };
        for (float[] s : stones) {
            float sx = cx + s[0] * cw;
            float sy = cy + s[1] * ch;
            float rx = s[2] * cw;
            float ry = s[3] * ch;
            float tone = 0.44f + rng.nextFloat() * 0.08f;
            drawSoftBlob(pm, sx + 1.8f, sy + 2.5f, rx * 1.10f, ry * 1.10f, 0.19f, 0.21f, 0.25f, 0.38f, 0.58f);
            drawSoftBlob(pm, sx, sy, rx, ry, tone, tone + 0.02f, tone + 0.01f, 0.82f, 0.38f);
            drawSoftBlob(pm, sx - rx * 0.18f, sy - ry * 0.18f, rx * 0.5f, ry * 0.45f,
                tone + 0.08f, tone + 0.09f, tone + 0.07f, 0.26f, 0.72f);
        }
    }

    private void drawSoftBlob(Pixmap pm, float cx, float cy, float rx, float ry,
                              float r, float g, float b, float maxAlpha, float softness) {
        int x0 = Math.max(0, (int) Math.floor(cx - rx - 1));
        int x1 = Math.min(pm.getWidth() - 1, (int) Math.ceil(cx + rx + 1));
        int y0 = Math.max(0, (int) Math.floor(cy - ry - 1));
        int y1 = Math.min(pm.getHeight() - 1, (int) Math.ceil(cy + ry + 1));
        for (int y = y0; y <= y1; y++) {
            float dy = (y - cy) / Math.max(ry, 1f);
            for (int x = x0; x <= x1; x++) {
                float dx = (x - cx) / Math.max(rx, 1f);
                float d = (float) Math.sqrt(dx * dx + dy * dy);
                if (d >= 1f) continue;
                float a = MathUtils.clamp((1f - d) / Math.max(softness, 0.05f), 0f, 1f);
                a = a * a * (3f - 2f * a) * maxAlpha;
                blendPixel(pm, x, y, r, g, b, a);
            }
        }
    }

    private void blendPixel(Pixmap pm, int x, int y, float sr, float sg, float sb, float sa) {
        if (sa <= 0.002f) return;
        int dst = pm.getPixel(x, y);
        float dr = ((dst >>> 24) & 0xFF) / 255f;
        float dg = ((dst >>> 16) & 0xFF) / 255f;
        float db = ((dst >>> 8) & 0xFF) / 255f;
        float da = (dst & 0xFF) / 255f;
        float outA = sa + da * (1f - sa);
        if (outA <= 0.001f) return;
        float outR = (sr * sa + dr * da * (1f - sa)) / outA;
        float outG = (sg * sa + dg * da * (1f - sa)) / outA;
        float outB = (sb * sa + db * da * (1f - sa)) / outA;
        pm.drawPixel(x, y, Color.rgba8888(outR, outG, outB, outA));
    }

    private void drawMossTuft(Pixmap pm, int ox, int oy, int cw, int ch, Random rng) {
        float cx = ox + cw * 0.5f;
        float cy = oy + ch * 0.5f;
        int cell = Math.min(cw, ch);
        for (int i = 0; i < 16; i++) {
            float ang = rng.nextFloat() * MathUtils.PI2;
            float dist = rng.nextFloat() * cell * 0.25f;
            float rad = cell * (0.10f + rng.nextFloat() * 0.12f);
            float tint = (rng.nextFloat() - 0.5f) * 0.06f;
            drawSoftBlob(pm, cx + MathUtils.cos(ang) * dist, cy + MathUtils.sin(ang) * dist,
                rad, rad * (0.72f + rng.nextFloat() * 0.35f),
                0.31f + tint, 0.39f + tint, 0.29f + tint * 0.6f, 0.45f + rng.nextFloat() * 0.22f, 0.88f);
        }
    }

    private void drawHairlineCrack(Pixmap pm, int ox, int oy, int cw, int ch, Random rng) {
        int cell = Math.min(cw, ch);
        float x = ox + cw * 0.20f;
        float y = oy + ch * 0.54f;
        float angle = -0.18f + (rng.nextFloat() - 0.5f) * 0.25f;
        for (int seg = 0; seg < 28; seg++) {
            float step = cell * 0.022f;
            angle += (rng.nextFloat() - 0.5f) * 0.42f;
            float nx = x + MathUtils.cos(angle) * step;
            float ny = y + MathUtils.sin(angle) * step;
            float taper = 1f - Math.abs(seg - 14f) / 16f;
            float w = 1.4f + taper * 1.2f;
            for (int k = 0; k < 4; k++) {
                float t = k / 3f;
                drawSoftBlob(pm, MathUtils.lerp(x, nx, t), MathUtils.lerp(y, ny, t),
                    w, w, 0.20f, 0.22f, 0.26f, 0.62f * MathUtils.clamp(taper + 0.3f, 0f, 1f), 0.72f);
            }
            if (seg == 11 || seg == 18) {
                float ba = angle + (seg == 11 ? 0.85f : -0.78f);
                float bx = nx;
                float by = ny;
                for (int b = 0; b < 8; b++) {
                    bx += MathUtils.cos(ba) * step * 0.9f;
                    by += MathUtils.sin(ba) * step * 0.9f;
                    ba += (rng.nextFloat() - 0.5f) * 0.3f;
                    drawSoftBlob(pm, bx, by, 1.3f, 1.3f, 0.22f, 0.24f, 0.28f, 0.44f * (1f - b / 8f), 0.82f);
                }
            }
            x = nx;
            y = ny;
        }
    }

    private void drawPebbleCluster(Pixmap pm, int ox, int oy, int cw, int ch, Random rng) {
        float cx = ox + cw * 0.5f;
        float cy = oy + ch * 0.5f;
        int cell = Math.min(cw, ch);
        for (int i = 0; i < 6; i++) {
            float ang = rng.nextFloat() * MathUtils.PI2;
            float dist = (i == 0 ? 0f : cell * (0.09f + rng.nextFloat() * 0.16f));
            float px = cx + MathUtils.cos(ang) * dist;
            float py = cy + MathUtils.sin(ang) * dist;
            float rx = cell * (0.042f + rng.nextFloat() * 0.036f);
            float ry = rx * (0.68f + rng.nextFloat() * 0.28f);
            float l = 0.50f + rng.nextFloat() * 0.12f;
            drawSoftBlob(pm, px + 1.5f, py + 1.5f, rx * 1.05f, ry * 1.05f, 0.22f, 0.23f, 0.28f, 0.32f, 0.68f);
            drawSoftBlob(pm, px, py, rx, ry, l, l + 0.01f, l - 0.01f, 0.84f, 0.40f);
            drawSoftBlob(pm, px - rx * 0.2f, py - ry * 0.2f, rx * 0.5f, ry * 0.45f, l + 0.10f, l + 0.10f, l + 0.08f, 0.38f, 0.72f);
        }
    }

    private void drawWeatheredPetals(Pixmap pm, int ox, int oy, int cw, int ch, Random rng) {
        float cx = ox + cw * 0.5f;
        float cy = oy + ch * 0.5f;
        int cell = Math.min(cw, ch);
        for (int i = 0; i < 5; i++) {
            float ang = rng.nextFloat() * MathUtils.PI2;
            float dist = cell * (0.06f + rng.nextFloat() * 0.20f);
            float px = cx + MathUtils.cos(ang) * dist;
            float py = cy + MathUtils.sin(ang) * dist;
            float rx = cell * (0.038f + rng.nextFloat() * 0.022f);
            float ry = rx * 0.62f;
            boolean pale = rng.nextBoolean();
            float r = pale ? 0.74f : 0.68f;
            float g = pale ? 0.70f : 0.56f;
            float b = pale ? 0.64f : 0.58f;
            drawSoftBlob(pm, px, py, rx, ry, r, g, b, 0.68f, 0.54f);
        }
    }

    @Override
    public void dispose() {
        if (atlas != null) {
            atlas.dispose();
            atlas = null;
        }
        softCircle.dispose();
        wispyCloud.dispose();
        contactShadow.dispose();
        softContactShadow.dispose();
        shadowCapsule.dispose();
        if (silhouetteShadowShader != null) {
            silhouetteShadowShader.dispose();
        }
        if (hitFlashShader != null) {
            hitFlashShader.dispose();
        }
        for (Texture t : splatterTextures) {
            if (t != null) t.dispose();
        }
        scorchTexture.dispose();
        floorTexture.dispose();
        floorMacroWashTexture.dispose();
        groundAccentAtlas.dispose();
        vignetteTexture.dispose();
    }
}
