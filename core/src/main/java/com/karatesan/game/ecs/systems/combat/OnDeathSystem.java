package com.karatesan.game.ecs.systems.combat;

import com.badlogic.ashley.core.Entity;
import com.badlogic.ashley.core.Family;
import com.badlogic.ashley.systems.IteratingSystem;
import com.karatesan.game.audio.SoundCue;
import com.karatesan.game.config.GameContext;
import com.karatesan.game.data.blueprints.EnemyBlueprint;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.combat.hit.HitSourceType;
import com.karatesan.game.ecs.components.core.RunStatsComponent;
import com.karatesan.game.ecs.components.core.SessionComponent;
import com.karatesan.game.ecs.components.economy.LootDropComponent;
import com.karatesan.game.ecs.components.event.DeathEventComponent;
import com.karatesan.game.ecs.components.physics.TransformComponent;
import com.karatesan.game.ecs.components.stats.HealthComponent;
import com.karatesan.game.ecs.components.tag.EnemyComponent;
import com.karatesan.game.ecs.components.tag.PendingRemovalComponent;
import com.karatesan.game.ecs.factory.EnemyType;
import com.karatesan.game.ecs.factory.EntityFactory;

/**
 * post death system - what happens with corpse
 */
public class OnDeathSystem extends IteratingSystem {

    private static final int MAX_BOILER_CHAIN_DEPTH = 8;
    private static final float BOILER_DOMINO_DELAY = 0.10f;

    private final EntityFactory entityFactory;
    private final GameContext gameContext;
//TODO disjon dropping xp and killing entity - as this prevents player from entering here
    public OnDeathSystem(EntityFactory entityFactory, GameContext context) {
        super(Family.all(DeathEventComponent.class, TransformComponent.class)
            .exclude(PendingRemovalComponent.class).get());
        this.entityFactory = entityFactory;
        this.gameContext = context;
    }

    @Override
    protected void processEntity(Entity entity, float deltaTime) {
        TransformComponent transform = Mappers.transform.get(entity);
        EnemyComponent enemy = Mappers.enemy.get(entity);

        if (enemy != null) {
            Entity sessionEntity = gameContext.getSession();
            if (sessionEntity != null) {
                SessionComponent sessionComponent = Mappers.session.get(sessionEntity);
                sessionComponent.killCount++;
            }

            if (enemy.type == EnemyType.BOILER && !enemy.detonationQueued) {
                enemy.detonationQueued = true;
                DeathEventComponent death = Mappers.deathEvent.get(entity);
                EnemyBlueprint bp = entityFactory.getEnemyBlueprint(EnemyType.BOILER);
                HealthComponent hp = Mappers.health.get(entity);
                boolean isChain = death != null && death.sourceType == HitSourceType.BOILER_BLAST;
                int nextDepth = isChain ? death.procDepth + 1 : 1;
                if (nextDepth <= MAX_BOILER_CHAIN_DEPTH) {
                    float delay = isChain ? BOILER_DOMINO_DELAY : 0f;
                    float maxHp = hp != null ? hp.maxHp : (bp != null ? bp.maxHp : 20f);
                    float blastRadius = bp != null ? bp.blastRadius : 95f;
                    float enemyDmg = maxHp * (bp != null ? bp.blastEnemyHpMult : 1.8f);
                    float playerDmg = (bp != null ? bp.blastPlayerDamage : 26f) * enemy.damageScale;
                    entityFactory.effects().createDelayedBoilerBlast(transform.x, transform.y, delay, blastRadius,
                        playerDmg, enemyDmg, nextDepth, enemy.entityId, gameContext.getPlayer());
                }
            } else if (enemy.type != EnemyType.BOILER) {
                if (enemy.type == EnemyType.TANK || enemy.type == EnemyType.CHARGER) {
                    gameContext.getAudio().playAt(SoundCue.ENEMY_DEATH_HEAVY, transform.x, transform.y);
                } else if (enemy.type == EnemyType.SWARMER) {
                    gameContext.getAudio().playAt(SoundCue.ENEMY_DEATH_LIGHT, transform.x, transform.y, 1f, 0.08f);
                } else {
                    gameContext.getAudio().playAt(SoundCue.ENEMY_DEATH_LIGHT, transform.x, transform.y);
                }
            }

            LootDropComponent lootDrop = Mappers.lootDrop.get(entity);
            if (lootDrop != null) {
                entityFactory.createXpDrop(transform.x, transform.y, lootDrop.xpValue);
                RunStatsComponent stats = gameContext.getRunStats();
                if (stats != null) {
                    stats.rawXpDropped += lootDrop.xpValue;
                }
            }
        }

        entity.add(getEngine().createComponent(PendingRemovalComponent.class));
        entity.remove(DeathEventComponent.class);
    }
}
