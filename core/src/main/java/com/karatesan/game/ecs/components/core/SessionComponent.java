package com.karatesan.game.ecs.components.core;

import com.badlogic.ashley.core.Component;
import com.badlogic.gdx.utils.Pool;
import com.karatesan.game.ecs.utility.State;

public class SessionComponent implements Component, Pool.Poolable {
    public State currentState = State.PLAYING;
    public int killCount = 0;

    public float timeSurvived = 0f;
    public int currentWave = 1;
    public float waveTextTimer = 3f; // How long to display "WAVE X" on screen

    @Override
    public void reset() {
        currentState = State.PLAYING;
        killCount = 0;
        timeSurvived = 0f;
        currentWave = 1;
        waveTextTimer = 3f;
    }
}
