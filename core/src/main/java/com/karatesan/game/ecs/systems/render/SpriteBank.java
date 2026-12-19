package com.karatesan.game.ecs.systems.render;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.TextureAtlas;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.Disposable;
import com.karatesan.game.ecs.components.render.WeaponVisualType;
import com.karatesan.game.ecs.factory.EnemyType;

import java.util.Random;

/**
 * Loads optional 360-degree baked entity/weapon sprites from {@code sprites/entities.atlas}
 * and generates procedural Death's Door-style pastel floor, soft shadows, organic blood
 * splatters, and vignette textures at startup.
 */
public class SpriteBank implements Disposable {

    private static final String ATLAS_PATH = "sprites/entities.atlas";
    private static final String FLOOR_OVERRIDE_PATH = "sprites/floor_pastel.png";

    private TextureAtlas atlas;
    private Array<TextureAtlas.AtlasRegion> playerFrames;
    private Array<TextureAtlas.AtlasRegion> enemyStandardFrames;
    private Array<TextureAtlas.AtlasRegion> enemySwarmerFrames;
    private Array<TextureAtlas.AtlasRegion> enemyTankFrames;

    private Array<TextureAtlas.AtlasRegion> weaponBasicFrames;
    private Array<TextureAtlas.AtlasRegion> weaponShotgunFrames;
    private Array<TextureAtlas.AtlasRegion> weaponMinigunFrames;
    private Array<TextureAtlas.AtlasRegion> weaponRailgunFrames;
    private Array<TextureAtlas.AtlasRegion> weaponSiegeFrames;

    public final Texture softCircle;
    public final Texture[] splatterTextures;
    public final Texture floorTexture;
    public final Texture vignetteTexture;

    public SpriteBank() {
        loadAtlasIfPresent();
        this.softCircle = buildSoftCircleTexture(64);
        this.splatterTextures = new Texture[4];
        for (int i = 0; i < splatterTextures.length; i++) {
            splatterTextures[i] = buildSplatterTexture(64, 1337L + i * 7919L);
        }
        this.floorTexture = loadOrBuildFloorTexture();
        this.vignetteTexture = buildVignetteTexture(128);
    }

    private void loadAtlasIfPresent() {
        FileHandle handle = Gdx.files.internal(ATLAS_PATH);
        if (!handle.exists()) {
            return;
        }
        atlas = new TextureAtlas(handle);
        playerFrames = atlas.findRegions("player");
        enemyStandardFrames = atlas.findRegions("enemy_standard");
        enemySwarmerFrames = atlas.findRegions("enemy_swarmer");
        enemyTankFrames = atlas.findRegions("enemy_tank");

        weaponBasicFrames = atlas.findRegions("weapon_basic");
        weaponShotgunFrames = atlas.findRegions("weapon_shotgun");
        weaponMinigunFrames = atlas.findRegions("weapon_minigun");
        weaponRailgunFrames = atlas.findRegions("weapon_railgun");
        weaponSiegeFrames = atlas.findRegions("weapon_siege");
    }

    public boolean hasAtlas() {
        return atlas != null;
    }

    public Array<TextureAtlas.AtlasRegion> getPlayerFrames() {
        return playerFrames;
    }

    public Array<TextureAtlas.AtlasRegion> getEnemyFrames(EnemyType type) {
        if (type == null) return enemyStandardFrames;
        return switch (type) {
            case SWARMER -> enemySwarmerFrames;
            case TANK -> enemyTankFrames;
            default -> enemyStandardFrames;
        };
    }

    public Array<TextureAtlas.AtlasRegion> getWeaponFrames(WeaponVisualType type) {
        if (type == null) return weaponBasicFrames;
        return switch (type) {
            case SHOTGUN -> weaponShotgunFrames;
            case MINIGUN -> weaponMinigunFrames;
            case RAILGUN -> weaponRailgunFrames;
            case SIEGE -> weaponSiegeFrames;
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
            Texture custom = new Texture(override);
            custom.setWrap(Texture.TextureWrap.Repeat, Texture.TextureWrap.Repeat);
            custom.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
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

    @Override
    public void dispose() {
        if (atlas != null) {
            atlas.dispose();
            atlas = null;
        }
        softCircle.dispose();
        for (Texture t : splatterTextures) {
            if (t != null) t.dispose();
        }
        floorTexture.dispose();
        vignetteTexture.dispose();
    }
}
