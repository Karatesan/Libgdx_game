package com.karatesan.game.ecs.systems.combat;

import com.badlogic.ashley.core.*;
import com.badlogic.ashley.utils.ImmutableArray;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.FloatArray;
import com.karatesan.game.config.GameContext;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.combat.*;
import com.karatesan.game.ecs.components.combat.hit.HitEventComponent;
import com.karatesan.game.ecs.components.combat.hit.HitSourceType;
import com.karatesan.game.ecs.components.combat.projectile.BulletComponent;
import com.karatesan.game.ecs.components.combat.projectile.ExplosionComponent;
import com.karatesan.game.ecs.components.combat.projectile.PierceStampComponent;
import com.karatesan.game.ecs.components.combat.projectile.ProjectileHitHistoryComponent;
import com.karatesan.game.ecs.components.combat.projectile.RicochetStampComponent;
import com.karatesan.game.ecs.components.physics.HitboxComponent;
import com.karatesan.game.ecs.components.physics.TransformComponent;
import com.karatesan.game.ecs.components.stats.HealthComponent;
import com.karatesan.game.ecs.components.tag.EnemyComponent;
import com.karatesan.game.ecs.components.tag.PendingRemovalComponent;
import com.karatesan.game.ecs.utility.PausableSystem;

public class CollisionSystem extends EntitySystem implements PausableSystem {

    // We define the two groups we want to compare
    private final Family bulletFamily = Family.all(BulletComponent.class, TransformComponent.class,
        HitboxComponent.class, DamagePayloadComponent.class, ProjectileHitHistoryComponent.class)
        .exclude(PendingRemovalComponent.class).get();
    private final Family enemyFamily = Family.all(EnemyComponent.class, TransformComponent.class, HitboxComponent.class,
        HealthComponent.class).exclude(PendingRemovalComponent.class).get();
    private final Family explosionFamily = Family.all(ExplosionComponent.class, TransformComponent.class,
        HitboxComponent.class, DamagePayloadComponent.class).exclude(PendingRemovalComponent.class).get();

    private final GameContext context;
    private final Array<Entity> sweptHitEnemies = new Array<>(16);
    private final FloatArray sweptHitTs = new FloatArray(16);

    private ImmutableArray<Entity> bullets;
    private ImmutableArray<Entity> enemies;
    private ImmutableArray<Entity> explosions;


    public CollisionSystem(GameContext context) {
        this.context = context;
    }

    @Override
    public void addedToEngine(Engine engine) {
        super.addedToEngine(engine);
        bullets = engine.getEntitiesFor(bulletFamily);
        enemies = engine.getEntitiesFor(enemyFamily);
        explosions = engine.getEntitiesFor(explosionFamily);
    }

    @Override
    public void update(float deltaTime) {
        checkPlayerEnemyCollisions();
        checkBulletEnemyCollisions();
        checkExplosionEnemyCollisions();
    }

    private void checkBulletEnemyCollisions() {
        for (int i = 0; i < bullets.size(); ++i) {
            Entity bullet = bullets.get(i);

            TransformComponent bPos = Mappers.transform.get(bullet);
            HitboxComponent bBox = Mappers.hitbox.get(bullet);
            ProjectileHitHistoryComponent history = Mappers.hitHistory.get(bullet);

            sweptHitEnemies.clear();
            sweptHitTs.clear();

            for (int j = 0; j < enemies.size(); ++j) {
                Entity enemy = enemies.get(j);
                int enemyId = Mappers.enemy.get(enemy).entityId;
                if (history.hitTargetIds.contains(enemyId)) {
                    continue;
                }

                TransformComponent ePos = Mappers.transform.get(enemy);
                HitboxComponent eBox = Mappers.hitbox.get(enemy);

                float t = sweptCircleIntersectT(
                    bPos.prevX, bPos.prevY, bPos.x, bPos.y,
                    ePos.x, ePos.y, bBox.radius + eBox.radius);
                if (t >= 0f) {
                    sweptHitEnemies.add(enemy);
                    sweptHitTs.add(t);
                }
            }

            if (sweptHitEnemies.size == 0) {
                continue;
            }

            if (sweptHitEnemies.size > 1) {
                sortSweptHitsByT();
            }

            RicochetStampComponent rico = Mappers.ricochet.get(bullet);
            PierceStampComponent pierce = Mappers.pierce.get(bullet);

            int maxHits;
            if (rico != null && rico.remaining > 0 && rico.chance > 0f) {
                maxHits = 1;
            } else if (pierce != null && pierce.remaining > 0) {
                maxHits = pierce.remaining >= PierceStampComponent.INFINITE_PIERCE
                    ? sweptHitEnemies.size
                    : Math.min(sweptHitEnemies.size, pierce.remaining + 1);
            } else {
                maxHits = 1;
            }

            DamagePayloadComponent payload = Mappers.damage.get(bullet);
            float dmg = payload.currentDamage;

            for (int k = 0; k < maxHits; k++) {
                Entity enemy = sweptHitEnemies.get(k);
                TransformComponent ePos = Mappers.transform.get(enemy);
                history.hitTargetIds.add(Mappers.enemy.get(enemy).entityId);
                emitHitEvent(enemy, bullet, payload.owner, HitSourceType.PROJECTILE, dmg, ePos.x, ePos.y,
                    payload.procDepth);
                if (pierce != null) {
                    dmg *= pierce.damageRetention;
                }
            }
        }
    }

    private void sortSweptHitsByT() {
        for (int i = 1; i < sweptHitEnemies.size; i++) {
            float keyT = sweptHitTs.get(i);
            Entity keyEnemy = sweptHitEnemies.get(i);
            int j = i - 1;
            while (j >= 0 && sweptHitTs.get(j) > keyT) {
                sweptHitTs.set(j + 1, sweptHitTs.get(j));
                sweptHitEnemies.set(j + 1, sweptHitEnemies.get(j));
                j--;
            }
            sweptHitTs.set(j + 1, keyT);
            sweptHitEnemies.set(j + 1, keyEnemy);
        }
    }

    private float sweptCircleIntersectT(float x0, float y0, float x1, float y1, float cx, float cy, float r) {
        float fx = x0 - cx;
        float fy = y0 - cy;
        float rSq = r * r;
        float c = fx * fx + fy * fy - rSq;
        if (c <= 0f) {
            return 0f;
        }

        float dx = x1 - x0;
        float dy = y1 - y0;
        float a = dx * dx + dy * dy;
        if (a < 1e-6f) {
            return -1f;
        }

        float b = 2f * (fx * dx + fy * dy);
        float disc = b * b - 4f * a * c;
        if (disc < 0f) {
            return -1f;
        }

        float t = (-b - (float) Math.sqrt(disc)) / (2f * a);
        return (t >= 0f && t <= 1f) ? t : -1f;
    }

    private void checkExplosionEnemyCollisions() {
        for (int i = 0; i < explosions.size(); ++i) {
            Entity explosion = explosions.get(i);

            ExplosionComponent explosionComponent = Mappers.explosionTag.get(explosion);
            if (explosionComponent.damageApplied) {
                continue;
            }

            TransformComponent exPos = Mappers.transform.get(explosion);
            HitboxComponent exBox = Mappers.hitbox.get(explosion);
            DamagePayloadComponent payload = Mappers.damage.get(explosion);

            for (int j = 0; j < enemies.size(); ++j) {
                Entity enemy = enemies.get(j);

                TransformComponent ePos = Mappers.transform.get(enemy);
                HitboxComponent eBox = Mappers.hitbox.get(enemy);

                if (checkCollision(exPos, ePos, exBox.radius, eBox.radius)) {
                    emitHitEvent(enemy, explosion, payload.owner, HitSourceType.EXPLOSION, payload.currentDamage,
                        ePos.x, ePos.y, payload.procDepth);
                }
            }

            explosionComponent.damageApplied = true;
        }
    }

    //TODO change it to pure hitbox vs hitbox checks so it does not know about player?
    private void checkPlayerEnemyCollisions() {
        Entity player = context.getPlayer();

        if (player == null) return;
        if (Mappers.invincibility.has(player)) return; // exit entirely, no loop needed

        TransformComponent pPos = Mappers.transform.get(player);
        HitboxComponent pBox = Mappers.hitbox.get(player);

        for (int i = 0; i < enemies.size(); i++) {
            Entity enemy = enemies.get(i);
            ContactDamageComponent contact = Mappers.contactDamage.get(enemy);
            if (contact == null || contact.damage <= 0f) continue;

            TransformComponent ePos = Mappers.transform.get(enemy);
            HitboxComponent eBox = Mappers.hitbox.get(enemy);
            if (checkCollision(pPos, ePos, pBox.radius, eBox.radius)) {
                emitHitEvent(player, enemy, enemy, HitSourceType.ENEMY_CONTACT, contact.damage, ePos.x, ePos.y, 0);
                break;
            }
        }
    }

    private boolean checkCollision(TransformComponent bPos, TransformComponent ePos, float bRadius, float eRadius) {
        float dx = bPos.x - ePos.x;
        float dy = bPos.y - ePos.y;
        float distanceSquared = (dx * dx) + (dy * dy);

        float combinedRadii = bRadius + eRadius;
        float radiiSquared = combinedRadii * combinedRadii;
        return distanceSquared <= radiiSquared;
    }

    private void emitHitEvent(Entity target, Entity source, Entity attacker, HitSourceType sourceType, float damage,
                              float x, float y, int procDepth) {
        Entity eventEntity = getEngine().createEntity();

        HitEventComponent hit = getEngine().createComponent(HitEventComponent.class);
        hit.target = target;
        hit.source = source;
        hit.attacker = attacker;
        hit.sourceType = sourceType;

        hit.rawDamage = damage;
        hit.finalDamage = damage;

        hit.x = x;
        hit.y = y;
        hit.procDepth = procDepth;

        eventEntity.add(hit);
        getEngine().addEntity(eventEntity);
    }
}
