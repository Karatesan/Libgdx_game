package com.karatesan.game.ecs.systems.feedback;

import com.badlogic.ashley.core.Entity;
import com.badlogic.ashley.core.Family;
import com.badlogic.ashley.systems.IteratingSystem;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.MathUtils;
import com.karatesan.game.audio.AudioService;
import com.karatesan.game.audio.NoOpAudioService;
import com.karatesan.game.audio.SoundCue;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.combat.hit.HitEventComponent;
import com.karatesan.game.ecs.components.combat.hit.HitSourceType;
import com.karatesan.game.ecs.components.combat.hit.ResolvedHitComponent;
import com.karatesan.game.ecs.components.physics.TransformComponent;
import com.karatesan.game.ecs.components.physics.VelocityComponent;
import com.karatesan.game.ecs.components.render.VfxType;
import com.karatesan.game.ecs.components.render.VisualComponent;
import com.karatesan.game.ecs.components.render.VisualId;
import com.karatesan.game.ecs.components.tag.EnemyComponent;
import com.karatesan.game.ecs.factory.EnemyType;
import com.karatesan.game.ecs.factory.EntityFactory;
import com.karatesan.game.ecs.factory.FloatingTextStyle;
import com.karatesan.game.ecs.systems.core.CameraSystem;
import com.karatesan.game.ecs.systems.render.WorldEffectsLayer;

/**
 * Client-only post-resolution combat feedback: floating combat text, hit flash/squeeze,
 * player-hit camera micro-shake, and pooled enemy death burst VFX.
 */
public class CombatFeedbackSystem extends IteratingSystem {

    private static final float ENEMY_HIT_FLASH_DURATION = 0.10f;
    private static final float PLAYER_HIT_FLASH_DURATION = 0.14f;
    private static final float HIT_SQUEEZE_DURATION = 0.11f;
    private static final float PLAYER_SHAKE_DURATION = 0.12f;
    private static final float PLAYER_SHAKE_INTENSITY = 4.5f;
    private static final float DEATH_VFX_DURATION = 0.18f;
    private static final int MAX_DEATH_VFX_PER_FRAME = 24;

    private final EntityFactory factory;
    private final CameraSystem cameraSystem;
    private final WorldEffectsLayer effectsLayer;
    private final AudioService audio;
    private int deathVfxSpawnedThisFrame = 0;

    public CombatFeedbackSystem(EntityFactory factory, CameraSystem cameraSystem, WorldEffectsLayer effectsLayer,
                                AudioService audio) {
        super(Family.all(HitEventComponent.class, ResolvedHitComponent.class).get());
        this.factory = factory;
        this.cameraSystem = cameraSystem;
        this.effectsLayer = effectsLayer;
        this.audio = audio != null ? audio : NoOpAudioService.INSTANCE;
    }

    @Override
    public void update(float deltaTime) {
        deathVfxSpawnedThisFrame = 0;
        super.update(deltaTime);
    }

    @Override
    protected void processEntity(Entity entity, float deltaTime) {
        HitEventComponent hit = Mappers.hitEvent.get(entity);

        boolean isPlayer = hit.target != null && Mappers.player.has(hit.target);
        EnemyComponent enemy = (!isPlayer && hit.target != null) ? Mappers.enemy.get(hit.target) : null;
        float zOffset = isPlayer ? 54f : 26f;
        switch (hit.outcome) {
            case DODGED:
                factory.createFloatingText(hit.x, hit.y, "DODGE", FloatingTextStyle.DODGE, zOffset);
                if (isPlayer) {
                    audio.play(SoundCue.PLAYER_DODGE);
                }
                break;
            case BLOCKED:
                factory.createFloatingText(hit.x, hit.y, "BLOCKED", FloatingTextStyle.ARMORED, zOffset);
                break;
            case IMMUNE:
                factory.createFloatingText(hit.x, hit.y, "IMMUNE", FloatingTextStyle.ARMORED, zOffset);
                break;
            case KILLED:
                spawnDamageText(hit);
                if (enemy != null) {
                    if (hit.crit) {
                        audio.playAt(SoundCue.COMBAT_CRIT, hit.x, hit.y);
                    }
                    spawnEnemyDeathVfx(hit.target);
                } else {
                    triggerHitVisuals(hit);
                }
                break;
            case DAMAGED:
                spawnDamageText(hit);
                if (isPlayer && hit.finalDamage > 0f) {
                    audio.play(SoundCue.PLAYER_HURT);
                } else if (enemy != null) {
                    SoundCue hitCue = (enemy.type == EnemyType.TANK || enemy.type == EnemyType.CHARGER)
                        ? SoundCue.ENEMY_HIT_HEAVY
                        : SoundCue.ENEMY_HIT_LIGHT;
                    audio.playAt(hitCue, hit.x, hit.y);
                    if (hit.crit) {
                        audio.playAt(SoundCue.COMBAT_CRIT, hit.x, hit.y);
                    }
                }
                triggerHitVisuals(hit);
                break;
            default:
                break;
        }
    }

    private void spawnDamageText(HitEventComponent hit) {
        float zOffset = (hit.target != null && Mappers.player.has(hit.target)) ? 54f : 26f;
        if (hit.crit) {
            factory.createDamageText(hit.x, hit.y, hit.finalDamage, FloatingTextStyle.CRIT, zOffset);
        } else if (hit.finalDamage < hit.rawDamage) {
            factory.createDamageText(hit.x, hit.y, hit.finalDamage, FloatingTextStyle.ARMORED, zOffset);
        } else {
            FloatingTextStyle style = switch (hit.sourceType) {
                case EXPLOSION -> FloatingTextStyle.EXPLOSION;
                case TRAIL, OMEGA_REACTOR -> FloatingTextStyle.TRAIL;
                default -> FloatingTextStyle.DAMAGE;
            };
            factory.createDamageText(hit.x, hit.y, hit.finalDamage, style, zOffset);
        }
    }

    private void triggerHitVisuals(HitEventComponent hit) {
        if (hit.target == null || hit.finalDamage <= 0f) return;

        boolean isPlayer = Mappers.player.has(hit.target);
        VisualComponent visual = Mappers.visual.get(hit.target);
        if (visual != null) {
            float flashDuration = isPlayer ? PLAYER_HIT_FLASH_DURATION : ENEMY_HIT_FLASH_DURATION;
            visual.hitFlashTimer = flashDuration;
            visual.hitFlashDuration = flashDuration;
            visual.hitSqueezeTimer = HIT_SQUEEZE_DURATION;
            visual.hitSqueezeDuration = HIT_SQUEEZE_DURATION;
            visual.hitSqueezeAngleRad = computeImpactAngleRad(hit);
        }

        if (effectsLayer != null && !isPlayer) {
            TransformComponent t = Mappers.transform.get(hit.target);
            if (t != null) {
                float impactRad = visual != null ? visual.hitSqueezeAngleRad : computeImpactAngleRad(hit);
                effectsLayer.spawnHitBloodSpray(t.x, t.y, t.size * 0.45f, impactRad,
                    hit.crit ? 7 : 4, hit.crit);

                // Source-colored impact spark burst + central flash star
                float sr = 1.0f, sg = 0.88f, sb = 0.52f;
                if (hit.sourceType == HitSourceType.LIGHTNING) {
                    sr = 0.35f; sg = 0.94f; sb = 1.0f;
                } else if (hit.sourceType == HitSourceType.EXPLOSION || hit.sourceType == HitSourceType.TRAIL) {
                    sr = 1.0f; sg = 0.54f; sb = 0.16f;
                } else if (hit.source != null) {
                    VisualComponent sv = Mappers.visual.get(hit.source);
                    if (sv != null && sv.id == VisualId.BULLET_RAILGUN) {
                        sr = 0.35f; sg = 0.95f; sb = 1.0f;
                    } else if (sv != null && sv.id == VisualId.BULLET_SOUL_DART) {
                        sr = 0.92f; sg = 0.42f; sb = 1.0f;
                    } else if (sv != null && sv.id == VisualId.BULLET_CANNON) {
                        sr = 1.0f; sg = 0.56f; sb = 0.16f;
                    } else if (hit.crit) {
                        sr = 1.0f; sg = 0.96f; sb = 0.72f;
                    }
                }
                effectsLayer.spawnImpactBurst(t.x, t.y, t.size * 0.45f, impactRad, sr, sg, sb, hit.crit);
            }
        }

        if (isPlayer) {
            if (effectsLayer != null) {
                effectsLayer.triggerDamageScreenPulse(0.85f);
            }
            if (cameraSystem != null) {
                cameraSystem.triggerShake(PLAYER_SHAKE_DURATION, PLAYER_SHAKE_INTENSITY);
            }
        }
    }

    private float computeImpactAngleRad(HitEventComponent hit) {
        if (hit.source != null) {
            VelocityComponent vel = Mappers.velocity.get(hit.source);
            if (vel != null && (vel.x * vel.x + vel.y * vel.y) > 1f) {
                return MathUtils.atan2(vel.y, vel.x);
            }
        }

        TransformComponent targetTransform = Mappers.transform.get(hit.target);
        if (targetTransform == null) return 0f;

        TransformComponent sourceTransform = hit.source != null ? Mappers.transform.get(hit.source) : null;
        if (sourceTransform == null && hit.attacker != null) {
            sourceTransform = Mappers.transform.get(hit.attacker);
        }
        if (sourceTransform == null) return 0f;

        float dx = targetTransform.x - sourceTransform.x;
        float dy = targetTransform.y - sourceTransform.y;
        if (dx * dx + dy * dy < 1e-4f) return 0f;
        return MathUtils.atan2(dy, dx);
    }

    private void spawnEnemyDeathVfx(Entity enemy) {
        if (deathVfxSpawnedThisFrame >= MAX_DEATH_VFX_PER_FRAME) return;

        TransformComponent t = Mappers.transform.get(enemy);
        if (t == null) return;

        VisualComponent visual = Mappers.visual.get(enemy);
        Color tint = visual != null ? visual.tint : Color.RED;
        factory.effects().createVfx(VfxType.ENEMY_DEATH, t.x, t.y, 0f, t.size, DEATH_VFX_DURATION, tint, 1);
        if (effectsLayer != null) {
            effectsLayer.spawnDeathGoreBurst(t.x, t.y, t.size);
        }
        deathVfxSpawnedThisFrame++;
    }
}
