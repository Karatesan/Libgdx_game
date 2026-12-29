package com.karatesan.game.audio;

import com.badlogic.gdx.utils.Disposable;

/**
 * Facade for gameplay and UI systems to trigger audio cues without depending on LibGDX sound internals.
 */
public interface AudioService extends Disposable {
    void play(SoundCue cue);
    void play(SoundCue cue, float volumeScale, float pitchOffset);
    void playAt(SoundCue cue, float worldX, float worldY);
    void playAt(SoundCue cue, float worldX, float worldY, float volumeScale, float pitchOffset);
    void playRailgunShot(float chargeProgress, boolean fullCharge);
    void playXpPickup();
    void playRicochet(float worldX, float worldY, int bounceIndex);
    void syncLoop(SoundCue loopCue, boolean active, float pitchProgress, float volumeScale);
    boolean hasCue(SoundCue cue);
    float getFootstepDistance();
    void stopCue(SoundCue cue);
    void stopAllLoops();
    void clearScheduled();
    void setListenerPosition(float x, float y, float halfViewWidth);
    void update(float delta);
    boolean toggleMute();
    boolean isMuted();
    AudioSettings getSettings();
    SoundConfig.MusicSettings getMusicSettings();
    MusicController getMusic();
    void pauseAll();
    void resumeAll();
    @Override
    void dispose();
}
