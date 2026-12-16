package com.karatesan.game.ecs.systems.perks;

import com.badlogic.ashley.core.Engine;
import com.badlogic.ashley.core.Entity;
import com.badlogic.ashley.core.EntitySystem;
import com.karatesan.game.config.GameContext;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.perks.FocusFireComponent;
import com.karatesan.game.ecs.components.physics.InputComponent;
import com.karatesan.game.ecs.components.physics.VelocityComponent;
import com.karatesan.game.ecs.utility.PausableSystem;

public class FocusFireSystem extends EntitySystem implements PausableSystem {

    private final GameContext context;

    public FocusFireSystem(GameContext context) {
        this.context = context;
    }

    @Override
    public void update(float deltaTime) {
        Entity player = context.getPlayer();
        if (player == null) return;

        FocusFireComponent focus = Mappers.focusFire.get(player);
        if (focus == null) return;

        InputComponent input = Mappers.input.get(player);
        VelocityComponent vel = Mappers.velocity.get(player);
        boolean isMoving = input != null
            ? (input.moveX * input.moveX + input.moveY * input.moveY) > 1e-4f
            : (vel != null && (vel.x * vel.x + vel.y * vel.y) > 1f);

        if (!isMoving) {
            focus.movingWithRetainedStacks = false;
            focus.retainedShotsRemaining = 0;

            if (focus.currentStacks < focus.maxStacks && focus.tickInterval > 0f) {
                focus.stillTimer += deltaTime;
                boolean changed = false;
                while (focus.stillTimer >= focus.tickInterval && focus.currentStacks < focus.maxStacks) {
                    focus.stillTimer -= focus.tickInterval;
                    focus.currentStacks++;
                    changed = true;
                }
                if (changed) {
                    syncBuffs(player, focus, getEngine());
                    RuntimeBuffHelper.flushRecalc(player, getEngine());
                }
            }
        } else {
            focus.stillTimer = 0f;
            if (focus.resetOnMove && focus.currentStacks > 0) {
                if (focus.retainStacksForShots > 0) {
                    if (!focus.movingWithRetainedStacks) {
                        focus.movingWithRetainedStacks = true;
                        focus.retainedShotsRemaining = focus.retainStacksForShots;
                    }
                } else {
                    focus.currentStacks = 0;
                    syncBuffs(player, focus, getEngine());
                    RuntimeBuffHelper.flushRecalc(player, getEngine());
                }
            }
        }
    }

    public static void syncBuffs(Entity player, FocusFireComponent focus, Engine engine) {
        RuntimeBuffHelper.replaceSource(player, focus.sourceId, focus.stackBuffs, focus.currentStacks, engine);
    }
}
