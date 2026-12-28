package com.karatesan.game.ecs.components.perks;

import com.badlogic.gdx.utils.Pool;

public class DeathBlossomComponent implements PerkComponent, Pool.Poolable {
    public float interval;
    public int bulletCount;
    public float damagePercent;
    public boolean inheritCrit;
    public boolean inheritPierce;
    public float timer;
    public float angleOffset;
    public boolean windupPlayed;

    @Override
    public void reset() {
        interval = 0f;
        bulletCount = 0;
        damagePercent = 0f;
        inheritCrit = false;
        inheritPierce = false;
        timer = 0f;
        angleOffset = 0f;
        windupPlayed = false;
    }
}
