package com.karatesan.game.ecs.logic.combat.continuation;

import com.badlogic.ashley.core.Entity;
import com.badlogic.gdx.math.MathUtils;
import com.karatesan.game.audio.AudioService;
import com.karatesan.game.audio.NoOpAudioService;
import com.karatesan.game.audio.SoundCue;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.combat.projectile.RicochetStampComponent;
import com.karatesan.game.ecs.components.physics.TransformComponent;
import com.karatesan.game.ecs.logic.combat.projectile.ProjectileImpactContext;
import com.karatesan.game.ecs.logic.combat.projectile.ProjectileMotionHelper;
import com.karatesan.game.ecs.logic.combat.projectile.ProjectileTargetingHelper;

public final class RicochetContinuationRule implements ProjectileContinuationRule {

    private final ProjectileTargetingHelper targetingHelper;
    private final float maxBounceRange;
    private final AudioService audio;

    public RicochetContinuationRule(ProjectileTargetingHelper targetingHelper, float maxBounceRange, AudioService audio) {
        this.targetingHelper = targetingHelper;
        this.maxBounceRange = maxBounceRange;
        this.audio = audio != null ? audio : NoOpAudioService.INSTANCE;
    }

    @Override
    public boolean tryContinue(ProjectileImpactContext context) {
        RicochetStampComponent ricochet = Mappers.ricochet.get(context.bullet);

        if (ricochet == null || ricochet.remaining <= 0 || ricochet.chance <= 0f) {
            return false;
        }

        if (ricochet.chance < 1f && MathUtils.random() >= ricochet.chance) {
            return false;
        }

        Entity nextTarget = targetingHelper.findNearestValidTarget(
            context.bullet,
            context.target,
            maxBounceRange);

        if (nextTarget == null) {
            return false;
        }

        if (!ProjectileMotionHelper.redirectToward(context.bullet, nextTarget)) {
            return false;
        }

        ricochet.remaining--;
        audio.playRicochet(context.hit.x, context.hit.y, ricochet.bouncesUsed);
        if (ricochet.damageRetention >= 0.999f || ricochet.bouncesUsed >= 2) {
            audio.playAt(SoundCue.PERK_PINBALL_SUPER_BOUNCE, context.hit.x, context.hit.y);
        }
        ricochet.bouncesUsed++;
        var bulletComp = Mappers.bullet.get(context.bullet);
        if (bulletComp != null) {
            bulletComp.isRicochet = true;
            bulletComp.isPierce = false;
            bulletComp.distanceTravelled = 0f;

            TransformComponent bulletPos = Mappers.transform.get(context.bullet);
            TransformComponent targetPos = Mappers.transform.get(nextTarget);
            if (bulletPos != null && targetPos != null) {
                float dx = targetPos.x - bulletPos.x;
                float dy = targetPos.y - bulletPos.y;
                float distToNext = (float) Math.sqrt(dx * dx + dy * dy);
                float minLegRange = Math.min(maxBounceRange + 60f, distToNext + 60f);
                if (bulletComp.range < minLegRange) {
                    bulletComp.range = minLegRange;
                }
            }
        }

        context.payload.currentDamage *= ricochet.damageRetention;
        context.stopSameFrameHits = true;

        return true;
    }
}
