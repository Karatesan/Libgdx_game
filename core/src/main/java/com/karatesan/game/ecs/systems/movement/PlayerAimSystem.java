package com.karatesan.game.ecs.systems.movement;

import com.badlogic.ashley.core.Entity;
import com.badlogic.ashley.core.EntitySystem;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.viewport.Viewport;
import com.karatesan.game.config.GameContext;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.perks.SiegeProtocolComponent;
import com.karatesan.game.ecs.components.physics.InputComponent;
import com.karatesan.game.ecs.systems.render.IsoProjection;
import com.karatesan.game.ecs.utility.PausableSystem;

/**
 * Unprojects mouse aim AFTER MovementSystem and CameraSystem have updated the player
 * and camera to their current-frame positions, eliminating 1-frame strafe aim lag.
 */
public class PlayerAimSystem extends EntitySystem implements PausableSystem {

    private final Viewport viewport;
    private final GameContext context;
    private final Vector3 mousePos = new Vector3();

    public PlayerAimSystem(Viewport viewport, GameContext context) {
        this.viewport = viewport;
        this.context = context;
    }

    @Override
    public void update(float deltaTime) {
        Entity playerEntity = context.getPlayer();
        if (playerEntity == null) return;

        InputComponent input = Mappers.input.get(playerEntity);
        if (input == null) return;

        mousePos.set(Gdx.input.getX(), Gdx.input.getY(), 0f);
        viewport.unproject(mousePos);
        SiegeProtocolComponent siege = Mappers.siegeProtocol.get(playerEntity);
        boolean siegeDeployed = (siege != null && siege.deployed);
        float hoverZ = IsoProjection.activeHoverZ(siegeDeployed);
        input.mouseDispX = mousePos.x;
        input.mouseDispY = mousePos.y;
        input.hasMouseDisp = true;
        input.aimX = mousePos.x;
        input.aimY = IsoProjection.displayToWorldY(mousePos.y - hoverZ);
    }
}
