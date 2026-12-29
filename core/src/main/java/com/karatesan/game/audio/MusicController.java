package com.karatesan.game.audio;

import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.Disposable;

/**
 * Streaming music controller hook for soundtrack playback, fades, and ducking.
 */
public interface MusicController extends Disposable {
    void playTrack(String internalPath, boolean loop, float fadeSeconds);
    void playPlaylist(Array<String> internalPaths, float fadeSeconds);
    void stop(float fadeSeconds);
    void setTrackVolume(float volume);
    void setDucking(float duckFactor);
    void update(float delta);
    void syncVolume();
    void pause();
    void resume();
    @Override
    void dispose();
}
