package com.karatesan.game.data.blueprints;

import com.badlogic.gdx.graphics.Color;

public class EnemyBlueprint {

    public float maxHp = 25f;
    public float moveSpeed = 90f;
    public float hitboxRadius = 15f;
    public float visualSize = 30f;
    public float contactDamage = 15f;
    public float xpDrop = 5f;
    public String color = "FFFFFFFF";
    public transient Color parsedColor = Color.WHITE;
}
