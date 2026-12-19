package com.karatesan.game.ecs.logic.combat.effects;

import com.badlogic.ashley.core.Entity;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.MathUtils;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.combat.hit.HitOutcome;
import com.karatesan.game.ecs.components.combat.projectile.AnomalyZoneComponent;
import com.karatesan.game.ecs.components.combat.projectile.ProjectileHitHistoryComponent;
import com.karatesan.game.ecs.components.combat.projectile.ProjectileOrigin;
import com.karatesan.game.ecs.components.core.RunStatsComponent;
import com.karatesan.game.ecs.components.perks.ChaosTheoryComponent;
import com.karatesan.game.ecs.components.physics.TransformComponent;
import com.karatesan.game.ecs.components.tag.EnemyComponent;
import com.karatesan.game.ecs.factory.EntityFactory;
import com.karatesan.game.ecs.logic.combat.projectile.ProjectileImpactContext;

/**
 * Triggers one of four Chaos Theory battlefield anomalies on primary projectile hits.
 */
public class ChaosAnomalyHitEffect implements ProjectileHitEffect {

    private static final Color CLONE_COLOR = new Color(0.95f, 0.35f, 1f, 1f);
    private static final float CLONE_FAN_OFFSET_DEG = 65f;

    private final EntityFactory factory;

    public ChaosAnomalyHitEffect(EntityFactory factory) {
        this.factory = factory;
    }

    @Override
    public void apply(ProjectileImpactContext context) {
        if (!context.hit.canTriggerProcs()) {
            return;
        }
        if (context.hit.outcome != HitOutcome.DAMAGED && context.hit.outcome != HitOutcome.KILLED) {
            return;
        }
        if (context.hit.attacker == null || !Mappers.player.has(context.hit.attacker)) {
            return;
        }

        ChaosTheoryComponent chaos = Mappers.chaosTheory.get(context.hit.attacker);
        if (chaos == null || chaos.triggerChance <= 0f || chaos.cooldownTimer > 0f) {
            return;
        }
        if (MathUtils.random() >= chaos.triggerChance) {
            return;
        }

        EnemyComponent targetEnemy = context.target != null ? Mappers.enemy.get(context.target) : null;
        boolean canQuantumMark = targetEnemy != null && chaos.quantumMarkDuration > 0f
            && !targetEnemy.isQuantumMarked();
        int roll = MathUtils.random(canQuantumMark ? 3 : 2);
        switch (roll) {
            case 0 -> factory.createAnomalyZone(
                AnomalyZoneComponent.AnomalyType.GRAVITY_WELL,
                context.hit.x, context.hit.y,
                chaos.singularityRadius, chaos.singularityDuration,
                chaos.singularityPullSpeed, 0f, 0f, chaos.maxZonesPerType);
            case 1 -> factory.createAnomalyZone(
                AnomalyZoneComponent.AnomalyType.TIME_BUBBLE,
                context.hit.x, context.hit.y,
                chaos.timeBubbleRadius, chaos.timeBubbleDuration,
                0f, chaos.timeBubbleSlowPercent, chaos.timeBubbleVulnerability, chaos.maxZonesPerType);
            case 2 -> spawnPhaseClones(context, chaos);
            case 3 -> targetEnemy.quantumMarkTimer = chaos.quantumMarkDuration;
        }

        chaos.cooldownTimer = chaos.internalCooldown;
        RunStatsComponent stats = factory.getRunStats();
        if (stats != null) {
            stats.chaosAnomalyProcs++;
        }
    }

    private void spawnPhaseClones(ProjectileImpactContext context, ChaosTheoryComponent chaos) {
        if (chaos.cloneCount <= 0 || chaos.cloneDamagePercent <= 0f) {
            return;
        }

        TransformComponent bulletTransform = context.bullet != null ? Mappers.transform.get(context.bullet) : null;
        float baseAngle = bulletTransform != null ? bulletTransform.rotation : MathUtils.random(360f);
        EnemyComponent hitEnemy = context.target != null ? Mappers.enemy.get(context.target) : null;
        int hitEnemyId = hitEnemy != null ? hitEnemy.entityId : 0;

        int count = chaos.cloneCount;
        for (int i = 0; i < count; i++) {
            float angle;
            if (count == 2) {
                angle = baseAngle + (i == 0 ? -CLONE_FAN_OFFSET_DEG : CLONE_FAN_OFFSET_DEG);
            } else if (count == 1) {
                angle = baseAngle;
            } else {
                float t = (float) i / (count - 1);
                angle = baseAngle + (t - 0.5f) * (CLONE_FAN_OFFSET_DEG * 2f);
            }

            Entity clone = factory.createSecondaryBullet(
                context.hit.attacker, context.hit.x, context.hit.y, angle,
                chaos.cloneDamagePercent, 1, chaos.cloneInheritCrit, chaos.cloneInheritPierce,
                0.85f, CLONE_COLOR, ProjectileOrigin.CHAOS_CLONE);
            if (clone != null && hitEnemyId != 0) {
                ProjectileHitHistoryComponent history = Mappers.hitHistory.get(clone);
                if (history != null) {
                    history.hitTargetIds.add(hitEnemyId);
                }
            }
        }
    }
}
