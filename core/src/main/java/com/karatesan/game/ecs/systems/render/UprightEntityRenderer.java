package com.karatesan.game.ecs.systems.render;

import com.badlogic.ashley.core.Entity;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureAtlas;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.Array;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.combat.projectile.ProjectileTemplateComponent;
import com.karatesan.game.ecs.components.perks.SiegeProtocolComponent;
import com.karatesan.game.ecs.components.physics.TransformComponent;
import com.karatesan.game.ecs.components.render.VisualComponent;
import com.karatesan.game.ecs.components.render.VisualId;
import com.karatesan.game.ecs.components.render.WeaponVisualType;
import com.karatesan.game.ecs.components.tag.EnemyComponent;
import com.karatesan.game.ecs.components.weapon.WeaponStateComponent;
import com.karatesan.game.ecs.factory.EnemyType;
import space.earlygrey.shapedrawer.ShapeDrawer;

/**
 * Renders Pass 2 (upright 2.5D) entities: XP crystals, enemies, player, held archetype weapons,
 * and procedural pastel fallback characters when sprite atlases are absent.
 */
final class UprightEntityRenderer {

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
    private static final Color XP_FALLBACK_COLOR = new Color(0.56f, 0.88f, 0.82f, 1f);

    private final SpriteBatch batch;
    private final ShapeDrawer shapeDrawer;
    private final SpriteBank spriteBank;

    private final Color statusTint = new Color();
    private final Color workColor = new Color();

    UprightEntityRenderer(SpriteBatch batch, ShapeDrawer shapeDrawer, SpriteBank spriteBank) {
        this.batch = batch;
        this.shapeDrawer = shapeDrawer;
        this.spriteBank = spriteBank;
    }

    void renderUprightEntity(Entity entity, PlayerPoseResolver.SpritePose pose) {
        VisualComponent visual = Mappers.visual.get(entity);
        TransformComponent transform = Mappers.transform.get(entity);

        if (visual.id == VisualId.XP_CRYSTAL) {
            renderXpCrystal(transform, visual, IsoProjection.worldToDisplayY(transform.y));
            return;
        }

        if (visual.id == VisualId.ENEMY) {
            renderEnemy(entity, transform, visual, pose);
            return;
        }

        if (visual.id == VisualId.PLAYER) {
            renderPlayerAndWeapon(entity, transform, visual, pose);
        }
    }

    static float computeXpBob(TransformComponent transform, VisualComponent visual) {
        return MathUtils.sin(visual.stateTime * 4.2f + transform.x * 0.05f) * 2.5f;
    }

    private static float computeXpRadius(TransformComponent transform) {
        return Math.max(4.5f, transform.size * 0.62f);
    }

    void renderXpCrystalEmissives(Array<Entity> uprightEntities) {
        Texture soft = spriteBank.softCircle;
        for (int i = 0, n = uprightEntities.size; i < n; i++) {
            Entity entity = uprightEntities.get(i);
            VisualComponent visual = Mappers.visual.get(entity);
            if (visual.id != VisualId.XP_CRYSTAL) continue;
            TransformComponent transform = Mappers.transform.get(entity);
            float dispY = IsoProjection.worldToDisplayY(transform.y);
            float bob = computeXpBob(transform, visual);
            float r = computeXpRadius(transform);
            float glowSize = r * 3.6f;
            workColor.set(visual.tint != null ? visual.tint : XP_FALLBACK_COLOR);
            batch.setColor(workColor.r, workColor.g, workColor.b, 0.42f);
            batch.draw(soft, transform.x - glowSize * 0.5f, dispY + 6f + bob - glowSize * 0.5f, glowSize, glowSize);
        }
        batch.setColor(Color.WHITE);
    }

    private void renderXpCrystal(TransformComponent transform, VisualComponent visual, float dispY) {
        float bob = computeXpBob(transform, visual);
        float r = computeXpRadius(transform);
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

    private void renderEnemy(Entity entity, TransformComponent transform, VisualComponent visual,
                             PlayerPoseResolver.SpritePose pose) {
        EnemyComponent enemy = Mappers.enemy.get(entity);
        EnemyType type = enemy != null ? enemy.type : EnemyType.STANDARD;
        boolean hasSprite = pose.hasSprite;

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
            drawAnchoredSprite(pose.region, pose.drawX, pose.drawY + pose.hopY,
                pose.targetSize, 0.5f, pose.anchorNormY,
                pose.scaleX, pose.scaleY, 0f, statusTint);
            if (useHitFlashShader) {
                batch.setShader(null);
            }
        } else {
            drawFallbackCharacter(pose.drawX, pose.drawY + pose.hopY,
                transform.size, transform.rotation, pose.scaleX, pose.scaleY, 0f, statusTint, false, type,
                enemy, visual.stateTime);
        }
    }

    private void renderPlayerAndWeapon(Entity entity, TransformComponent transform, VisualComponent visual,
                                       PlayerPoseResolver.SpritePose pose) {
        SiegeProtocolComponent siege = Mappers.siegeProtocol.get(entity);
        boolean isSiegeDeployed = (siege != null && siege.deployed);

        if (isSiegeDeployed) {
            boolean hasSiegeSprite = pose.hasSprite;
            statusTint.set(hasSiegeSprite ? Color.WHITE : PLAYER_FALLBACK_BODY);
            if (visual.hitFlashTimer > 0f && visual.hitFlashDuration > 0f) {
                float flashAlpha = MathUtils.clamp(visual.hitFlashTimer / visual.hitFlashDuration, 0f, 1f);
                statusTint.lerp(1f, 0.35f, 0.32f, 1f, flashAlpha * 0.85f);
            }

            if (hasSiegeSprite) {
                drawAnchoredSprite(pose.region, pose.drawX, pose.drawY, pose.targetSize,
                    0.5f, pose.anchorNormY, pose.scaleX, pose.scaleY, 0f, statusTint);
                return;
            }

            float aimDeg = transform.rotation;
            float aimRad = aimDeg * MathUtils.degreesToRadians;
            boolean weaponBehind = MathUtils.sinDeg(aimDeg) > 0.35f;
            float siegeKick = PlayerPoseResolver.computeBodyRecoilDist(entity, Mappers.template.get(entity));
            float orbit = IsoProjection.weaponHandOrbit(WeaponVisualType.SIEGE) - siegeKick;
            float wx = transform.x + MathUtils.cos(aimRad) * orbit;
            float wy = transform.y + MathUtils.sin(aimRad) * orbit;
            float wDispY = IsoProjection.worldToDisplayY(wy) + IsoProjection.WEAPON_HOVER_Z;
            if (weaponBehind) {
                drawFallbackWeapon(wx, wDispY, aimDeg, WeaponVisualType.SIEGE);
            }
            drawFallbackCharacter(pose.drawX, pose.drawY, transform.size, transform.rotation,
                pose.scaleX, pose.scaleY, 0f, statusTint, true, null, null, visual.stateTime);
            if (!weaponBehind) {
                drawFallbackWeapon(wx, wDispY, aimDeg, WeaponVisualType.SIEGE);
            }
            return;
        }

        boolean hasSprite = pose.hasSprite;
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
            renderHeldWeapon(entity, transform, pose.hopY);
        }

        if (hasSprite) {
            drawAnchoredSprite(pose.region, pose.drawX, pose.drawY + pose.hopY,
                pose.targetSize, 0.5f, pose.anchorNormY,
                pose.scaleX, pose.scaleY, 0f, statusTint);
        } else {
            drawFallbackCharacter(pose.drawX, pose.drawY + pose.hopY,
                transform.size, transform.rotation, pose.scaleX, pose.scaleY, 0f, statusTint, true, null,
                null, visual.stateTime);
        }

        if (drawSeparateWeapon && !weaponBehind) {
            renderHeldWeapon(entity, transform, pose.hopY);
        }
    }

    private void renderHeldWeapon(Entity player, TransformComponent playerTransform, float hopY) {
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
        shapeDrawer.setColor(1f, dashing ? 0.65f : 0.30f, dashing ? 0.16f : 0.08f, 1f);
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

}
