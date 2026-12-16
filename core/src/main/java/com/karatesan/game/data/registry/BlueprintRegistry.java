package com.karatesan.game.data.registry;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.utils.Json;
import com.badlogic.gdx.utils.ObjectMap;
import com.karatesan.game.data.blueprints.EnemyBlueprint;
import com.karatesan.game.data.blueprints.PlayerBlueprint;
import com.karatesan.game.data.blueprints.WeaponBlueprint;
import com.karatesan.game.ecs.factory.EnemyType;

public class BlueprintRegistry {

    private PlayerBlueprint playerBlueprint;
    private WeaponBlueprint weaponBlueprint;
    private final ObjectMap<EnemyType, EnemyBlueprint> enemies = new ObjectMap<>();

    public void load() {
        load(Gdx.files.internal("data/blueprints"));
    }

    public void load(FileHandle blueprintsDir) {
        Json json = new Json();
        json.setIgnoreUnknownFields(true);

        // Player
        playerBlueprint = json.fromJson(PlayerBlueprint.class, blueprintsDir.child("player.json"));
        // Weapon
        weaponBlueprint = json.fromJson(WeaponBlueprint.class,
            blueprintsDir.child("weapons/basicWeapon.json"));

        // Enemies — filename must match EnemyType name (lowercase)
        for (EnemyType type : EnemyType.values()) {
            FileHandle file = blueprintsDir.child("enemies/" + type.name().toLowerCase() + ".json");
            EnemyBlueprint enemy = json.fromJson(EnemyBlueprint.class, file);
            enemy.parsedColor = Color.valueOf(enemy.color);
            enemies.put(type, enemy);
        }
    }

    public PlayerBlueprint getPlayer() {
        return playerBlueprint;
    }

    public WeaponBlueprint getWeapon() {
        return weaponBlueprint;
    }

    public EnemyBlueprint getEnemy(EnemyType type) {
        return enemies.get(type);
    }
}
