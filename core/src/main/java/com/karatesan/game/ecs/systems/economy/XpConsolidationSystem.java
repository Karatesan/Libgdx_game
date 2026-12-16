package com.karatesan.game.ecs.systems.economy;

import com.badlogic.ashley.core.Engine;
import com.badlogic.ashley.core.Entity;
import com.badlogic.ashley.core.EntitySystem;
import com.badlogic.ashley.core.Family;
import com.badlogic.ashley.utils.ImmutableArray;
import com.badlogic.gdx.math.MathUtils;
import com.karatesan.game.config.GameConfig;
import com.karatesan.game.config.GameContext;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.economy.PullableComponent;
import com.karatesan.game.ecs.components.economy.XpComponent;
import com.karatesan.game.ecs.components.physics.HitboxComponent;
import com.karatesan.game.ecs.components.physics.TransformComponent;
import com.karatesan.game.ecs.components.render.VisualComponent;
import com.karatesan.game.ecs.components.tag.PendingRemovalComponent;
import com.karatesan.game.ecs.factory.EntityFactory;
import com.karatesan.game.ecs.utility.PausableSystem;

/**
 * Consolidates off-screen, unattracted XP crystals into 8 directional sector representatives
 * once the active crystal count exceeds {@link GameConfig#maxXpOrbsOnMap}.
 */
public class XpConsolidationSystem extends EntitySystem implements PausableSystem {

    private static final int SECTOR_COUNT = 8;
    private static final float EMPTY_SCAN_COOLDOWN = 0.25f;

    private final GameContext context;
    private final GameConfig config;

    private ImmutableArray<Entity> xpOrbs;
    private final Entity[] sectorReps = new Entity[SECTOR_COUNT];
    private final float[] sectorBestDistSq = new float[SECTOR_COUNT];
    private final boolean[] sectorDirty = new boolean[SECTOR_COUNT];
    private float scanCooldown;

    public XpConsolidationSystem(GameContext context, GameConfig config) {
        this.context = context;
        this.config = config;
    }

    @Override
    public void addedToEngine(Engine engine) {
        xpOrbs = engine.getEntitiesFor(
            Family.all(XpComponent.class, TransformComponent.class, HitboxComponent.class, VisualComponent.class)
                .exclude(PendingRemovalComponent.class)
                .get());
    }

    @Override
    public void update(float deltaTime) {
        if (xpOrbs == null || xpOrbs.size() <= config.maxXpOrbsOnMap) {
            scanCooldown = 0f;
            return;
        }
        if (scanCooldown > 0f) {
            scanCooldown -= deltaTime;
            if (scanCooldown > 0f) return;
        }

        Entity player = context.getPlayer();
        if (player == null) return;

        TransformComponent pPos = Mappers.transform.get(player);
        float halfW = config.viewportWidth * 0.5f + config.xpOffscreenMargin;
        float halfH = config.viewportHeight * 0.5f + config.xpOffscreenMargin;

        for (int s = 0; s < SECTOR_COUNT; s++) {
            sectorReps[s] = null;
            sectorBestDistSq[s] = Float.MAX_VALUE;
            sectorDirty[s] = false;
        }

        boolean mergedAny = false;
        for (int i = 0, n = xpOrbs.size(); i < n; i++) {
            Entity orb = xpOrbs.get(i);
            PullableComponent pull = Mappers.pullable.get(orb);
            if (pull != null && pull.attracted) continue;

            TransformComponent t = Mappers.transform.get(orb);
            float dx = t.x - pPos.x;
            float dy = t.y - pPos.y;
            if (Math.abs(dx) <= halfW && Math.abs(dy) <= halfH) continue;

            int sector = MathUtils.floor((MathUtils.atan2(dy, dx) + MathUtils.PI) * (4f / MathUtils.PI)) & 7;
            float distSq = dx * dx + dy * dy;
            Entity currentRep = sectorReps[sector];

            if (currentRep == null) {
                sectorReps[sector] = orb;
                sectorBestDistSq[sector] = distSq;
            } else if (distSq < sectorBestDistSq[sector]) {
                // Keep the representative closest to the player so loot stays near the viewport edge.
                mergeInto(orb, currentRep);
                sectorReps[sector] = orb;
                sectorBestDistSq[sector] = distSq;
                sectorDirty[sector] = true;
                mergedAny = true;
            } else {
                mergeInto(currentRep, orb);
                sectorDirty[sector] = true;
                mergedAny = true;
            }
        }

        for (int s = 0; s < SECTOR_COUNT; s++) {
            Entity rep = sectorReps[s];
            sectorReps[s] = null;
            if (!sectorDirty[s]) continue;
            EntityFactory.applyXpVisuals(
                Mappers.xp.get(rep).value,
                Mappers.transform.get(rep),
                Mappers.hitbox.get(rep),
                Mappers.visual.get(rep));
        }
        if (!mergedAny) {
            scanCooldown = EMPTY_SCAN_COOLDOWN;
        }
    }

    private void mergeInto(Entity target, Entity donor) {
        Mappers.xp.get(target).value += Mappers.xp.get(donor).value;
        donor.add(getEngine().createComponent(PendingRemovalComponent.class));
    }
}
