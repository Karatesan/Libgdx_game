package com.karatesan.game.ui;

import com.badlogic.gdx.scenes.scene2d.Stage;
import com.karatesan.game.ecs.components.perks.PerkInventoryComponent;
import com.karatesan.game.ecs.utility.State;

public class LevelUpController {

    private boolean perkUIBuilt = false;
    private final LevelUpUIBuilder uiBuilder;
    private final Stage stage;

    public LevelUpController(LevelUpUIBuilder uiBuilder, Stage stage) {
        this.uiBuilder = uiBuilder;
        this.stage = stage;
    }

    public boolean update(State currentState, PerkInventoryComponent inventory, float playerLuckStat,
                          int offerCount, int currentWave, float deltaTime) {
        if (currentState == State.LEVEL_UP) {
            if (!perkUIBuilt) {
                perkUIBuilt = uiBuilder.buildPerkUI(playerLuckStat, offerCount, currentWave, inventory);
                if (!perkUIBuilt) return false;
            }
            stage.act(deltaTime);
            stage.draw();
        } else if (perkUIBuilt) {
            uiBuilder.clearState();
            perkUIBuilt = false;
        }
        return true;
    }

    public void dispose() {
        uiBuilder.dispose();
    }
}
