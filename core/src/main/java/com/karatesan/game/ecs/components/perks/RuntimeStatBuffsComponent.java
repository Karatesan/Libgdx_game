package com.karatesan.game.ecs.components.perks;

import com.badlogic.ashley.core.Component;
import com.badlogic.gdx.utils.Array;

public class RuntimeStatBuffsComponent implements Component {
    public Array<Buff> activeBuffs = new Array<>();
}
