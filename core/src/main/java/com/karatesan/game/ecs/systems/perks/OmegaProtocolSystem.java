package com.karatesan.game.ecs.systems.perks;

import com.badlogic.ashley.core.Entity;
import com.badlogic.ashley.core.EntitySystem;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.IntArray;
import com.karatesan.game.config.GameContext;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.perks.Buff;
import com.karatesan.game.ecs.components.perks.OmegaProtocolComponent;
import com.karatesan.game.ecs.components.perks.RuntimeStatBuffsComponent;
import com.karatesan.game.ecs.utility.PausableSystem;

public class OmegaProtocolSystem extends EntitySystem implements PausableSystem {

    private static final float TEMP_RICOCHET_CHANCE = 0.50f;

    private final GameContext context;
    private final IntArray indices = new IntArray(8);

    public OmegaProtocolSystem(GameContext context) {
        this.context = context;
    }

    @Override
    public void update(float deltaTime) {
        Entity player = context.getPlayer();
        if (player == null) return;

        OmegaProtocolComponent omega = Mappers.omegaProtocol.get(player);
        if (omega == null) return;

        RuntimeStatBuffsComponent runtimeBuffs = Mappers.runtimeBuffs.get(player);
        if (runtimeBuffs == null) return;

        boolean needsRecalc = false;

        if (omega.buffsActive) {
            omega.activeBuffTimer -= deltaTime;
            if (omega.activeBuffTimer <= 0f) {
                runtimeBuffs.removeBySource(omega.sourceId);
                omega.buffsActive = false;
                needsRecalc = true;
            }
        }

        omega.timer -= deltaTime;
        if (omega.timer <= 0f && omega.buffPool.size > 0) {
            omega.timer = omega.interval;
            runtimeBuffs.removeBySource(omega.sourceId);

            int poolSize = omega.buffPool.size;
            indices.clear();
            for (int i = 0; i < poolSize; i++) {
                indices.add(i);
            }

            int picks = Math.min(omega.buffCount, poolSize);
            for (int i = 0; i < picks; i++) {
                int j = MathUtils.random(i, poolSize - 1);
                int pickedIdx = indices.get(j);
                indices.set(j, indices.get(i));
                indices.set(i, pickedIdx);

                Buff b = omega.buffPool.get(pickedIdx);
                runtimeBuffs.setBuff(omega.sourceId, b.stat, b.value);
                if ("RICOCHET_COUNT".equals(b.stat)) {
                    runtimeBuffs.setBuff(omega.sourceId, "RICOCHET_CHANCE", TEMP_RICOCHET_CHANCE);
                }
            }

            omega.activeBuffTimer = omega.buffDuration;
            omega.buffsActive = true;
            needsRecalc = true;
        }

        if (needsRecalc) {
            RuntimeBuffHelper.flagRecalc(player, getEngine());
        }
    }
}
