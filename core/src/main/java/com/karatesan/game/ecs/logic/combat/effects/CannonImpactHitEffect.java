package com.karatesan.game.ecs.logic.combat.effects;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.utils.IntArray;
import com.karatesan.game.audio.AudioService;
import com.karatesan.game.audio.NoOpAudioService;
import com.karatesan.game.audio.SoundCue;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.combat.hit.HitOutcome;
import com.karatesan.game.ecs.components.combat.hit.HitSourceType;
import com.karatesan.game.ecs.components.perks.SiegeProtocolComponent;
import com.karatesan.game.ecs.components.render.VisualComponent;
import com.karatesan.game.ecs.components.render.VisualId;
import com.karatesan.game.ecs.components.tag.EnemyComponent;
import com.karatesan.game.ecs.factory.EntityFactory;
import com.karatesan.game.ecs.logic.combat.RadialPulseHelper;
import com.karatesan.game.ecs.logic.combat.projectile.ProjectileImpactContext;
import com.karatesan.game.ecs.spatial.EnemySpatialGrid;

/**
 * Emits a radial kinetic shockwave when a Siege Protocol Lv 3 heavy cannon shell hits an enemy.
 */
public class CannonImpactHitEffect implements ProjectileHitEffect {

    private static final Color SHOCKWAVE_COLOR = new Color(1f, 0.58f, 0.16f, 0.85f);

    private final EntityFactory factory;
    private final EnemySpatialGrid enemyGrid;
    private final AudioService audio;
    private final IntArray candidates = new IntArray(64);

    public CannonImpactHitEffect(EntityFactory factory, EnemySpatialGrid enemyGrid, AudioService audio) {
        this.factory = factory;
        this.enemyGrid = enemyGrid;
        this.audio = audio != null ? audio : NoOpAudioService.INSTANCE;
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
        if (enemyGrid == null || enemyGrid.size == 0) {
            return;
        }

        VisualComponent vis = Mappers.visual.get(context.bullet);
        if (vis == null || vis.id != VisualId.BULLET_CANNON) {
            return;
        }

        SiegeProtocolComponent siege = Mappers.siegeProtocol.get(context.hit.attacker);
        if (siege == null || siege.cannonShockwaveRadius <= 0f || siege.cannonShockwaveDamagePercent <= 0f) {
            return;
        }

        float dmg = context.hit.finalDamage * siege.cannonShockwaveDamagePercent;
        if (dmg <= 0f) {
            return;
        }
        EnemyComponent hitEnemy = context.target != null ? Mappers.enemy.get(context.target) : null;
        int excludedId = hitEnemy != null ? hitEnemy.entityId : 0;

        audio.playAt(audio.hasCue(SoundCue.SIEGE_CANNON_SHOCKWAVE)
            ? SoundCue.SIEGE_CANNON_SHOCKWAVE : SoundCue.PERK_EXPLOSION, context.hit.x, context.hit.y);
        RadialPulseHelper.emitShockwave(factory, enemyGrid, candidates, context.hit.attacker,
            context.hit.x, context.hit.y, siege.cannonShockwaveRadius, dmg, 140f,
            HitSourceType.SIEGE, 1, excludedId, SHOCKWAVE_COLOR, 0.20f);
    }
}
