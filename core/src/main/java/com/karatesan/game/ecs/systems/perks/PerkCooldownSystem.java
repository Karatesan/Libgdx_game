package com.karatesan.game.ecs.systems.perks;

import com.badlogic.ashley.core.Component;
import com.badlogic.ashley.core.Entity;
import com.badlogic.ashley.core.EntitySystem;
import com.badlogic.ashley.utils.ImmutableArray;
import com.karatesan.game.audio.SoundCue;
import com.karatesan.game.config.GameContext;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.perks.CheatDeathComponent;
import com.karatesan.game.ecs.components.perks.CooldownTickable;
import com.karatesan.game.ecs.components.perks.ReactiveArmorComponent;
import com.karatesan.game.ecs.components.perks.ShrapnelCarapaceComponent;
import com.karatesan.game.ecs.utility.PausableSystem;

/**
 * Advances all player perk cooldowns implementing {@link CooldownTickable} in a single unified pass.
 */
public final class PerkCooldownSystem extends EntitySystem implements PausableSystem {

    private final GameContext context;

    public PerkCooldownSystem(GameContext context) {
        this.context = context;
    }

    @Override
    public void update(float deltaTime) {
        if (deltaTime <= 0f) return;
        Entity player = context != null ? context.getPlayer() : null;
        if (player == null) return;

        ImmutableArray<Component> components = player.getComponents();
        for (int i = 0, n = components.size(); i < n; i++) {
            Component c = components.get(i);
            if (c instanceof ReactiveArmorComponent ra) {
                int prevPlates = ra.currentPlates;
                ra.tickCooldowns(deltaTime);
                if (ra.currentPlates > prevPlates) {
                    context.getAudio().play(SoundCue.PERK_IRON_PLATES_RECHARGE, 1f,
                        ra.currentPlates >= ra.maxPlates ? 0.06f : 0f);
                }
            } else if (c instanceof CheatDeathComponent cd) {
                float prevCd = cd.remainingCooldown;
                cd.tickCooldowns(deltaTime);
                if (prevCd > 0f && cd.remainingCooldown <= 0f) {
                    context.getAudio().play(SoundCue.PERK_CHEAT_DEATH_READY);
                }
                if (cd.invincibilityActive && !Mappers.invincibility.has(player)) {
                    cd.invincibilityActive = false;
                    context.getAudio().play(SoundCue.PERK_CHEAT_DEATH_EXPIRE);
                }
            } else if (c instanceof ShrapnelCarapaceComponent sc) {
                float prevCd = sc.cooldownTimer;
                sc.tickCooldowns(deltaTime);
                if (prevCd > 0f && sc.cooldownTimer <= 0f) {
                    context.getAudio().play(SoundCue.PERK_SHRAPNEL_CARAPACE_READY);
                }
            } else if (c instanceof CooldownTickable tickable) {
                tickable.tickCooldowns(deltaTime);
            }
        }
    }
}
