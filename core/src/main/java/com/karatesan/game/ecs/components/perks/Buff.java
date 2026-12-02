package com.karatesan.game.ecs.components.perks;

public class Buff {
    public String sourceId;
    public String stat;
    public float value;

    public Buff(String sourceId, float value, String stat) {
        this.sourceId = sourceId;
        this.value = value;
        this.stat = stat;
    }

    public Buff(Buff buff) {
        this.sourceId = buff.sourceId;
        this.value = buff.value;
        this.stat = buff.stat;
    }
}
