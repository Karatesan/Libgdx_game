package com.karatesan.game.data.perk.handlers;

import com.badlogic.ashley.core.Engine;
import com.badlogic.ashley.core.Entity;
import com.karatesan.game.data.perk.PerkLevel;

public interface PerkHandler {
    void onAcquire(Entity player, PerkLevel currentLevel, Engine engine);
}
