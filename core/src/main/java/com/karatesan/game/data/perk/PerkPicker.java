package com.karatesan.game.data.perk;

import com.badlogic.ashley.core.Entity;
import com.badlogic.gdx.utils.Array;

@FunctionalInterface
public interface PerkPicker {
    /**
     * Picks one offer from the generated level-up offers, or returns {@code null} to skip.
     */
    PerkOffer pick(Array<PerkOffer> offers, Entity player);
}
