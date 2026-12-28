package com.karatesan.game.config;

import com.badlogic.ashley.core.Engine;
import com.badlogic.ashley.core.Entity;
import com.badlogic.ashley.core.EntityListener;
import com.badlogic.ashley.core.Family;
import com.karatesan.game.audio.AudioService;
import com.karatesan.game.audio.NoOpAudioService;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.core.RunStatsComponent;
import com.karatesan.game.ecs.components.core.SessionComponent;
import com.karatesan.game.ecs.components.tag.PlayerComponent;

public class GameContext {

    private Entity playerEntity;
    private Entity sessionEntity;
    private AudioService audio = NoOpAudioService.INSTANCE;

    public AudioService getAudio() {
        return audio;
    }

    public void setAudio(AudioService audio) {
        this.audio = audio != null ? audio : NoOpAudioService.INSTANCE;
    }

    public Entity getPlayer() {
        return playerEntity;
    }

    public Entity getSession() {
        return sessionEntity;
    }

    public RunStatsComponent getRunStats() {
        return sessionEntity != null ? Mappers.runStats.get(sessionEntity) : null;
    }

    /**
     * Call once after creating the engine. Registers EntityListeners
     * that automatically track singleton entities.
     */
    public void registerListeners(Engine engine) {
        engine.addEntityListener(Family.all(PlayerComponent.class).get(), new EntityListener() {
            @Override
            public void entityAdded(Entity entity) {
                playerEntity = entity;
            }

            @Override
            public void entityRemoved(Entity entity) {
                playerEntity = null;
            }
        });

        engine.addEntityListener(Family.all(SessionComponent.class).get(), new EntityListener() {
            @Override
            public void entityAdded(Entity entity) {
                sessionEntity = entity;
            }

            @Override
            public void entityRemoved(Entity entity) {
                sessionEntity = null;
            }
        });
    }
}
