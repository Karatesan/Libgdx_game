package com.karatesan.game.audio;

import com.badlogic.gdx.utils.Array;

/**
 * Singleton no-op {@link AudioService} used by headless {@code BalanceRunner} simulations.
 */
public final class NoOpAudioService implements AudioService {

    public static final NoOpAudioService INSTANCE = new NoOpAudioService();

    private static final MusicController NO_OP_MUSIC = new MusicController() {
        @Override public void playTrack(String internalPath, boolean loop, float fadeSeconds) {}
        @Override public void playPlaylist(Array<String> internalPaths, float fadeSeconds) {}
        @Override public void stop(float fadeSeconds) {}
        @Override public void setTrackVolume(float volume) {}
        @Override public void setDucking(float duckFactor) {}
        @Override public void update(float delta) {}
        @Override public void syncVolume() {}
        @Override public void pause() {}
        @Override public void resume() {}
        @Override public void dispose() {}
    };

    private NoOpAudioService() {}

    @Override public void play(SoundCue cue) {}
    @Override public void play(SoundCue cue, float volumeScale, float pitchOffset) {}
    @Override public void playAt(SoundCue cue, float worldX, float worldY) {}
    @Override public void playAt(SoundCue cue, float worldX, float worldY, float volumeScale, float pitchOffset) {}
    @Override public void playRailgunShot(float chargeProgress, boolean fullCharge) {}
    @Override public void playXpPickup() {}
    @Override public void playRicochet(float worldX, float worldY, int bounceIndex) {}
    @Override public void syncLoop(SoundCue loopCue, boolean active, float pitchProgress, float volumeScale) {}
    @Override public boolean hasCue(SoundCue cue) { return false; }
    @Override public float getFootstepDistance() { return 72f; }
    @Override public void stopCue(SoundCue cue) {}
    @Override public void stopAllLoops() {}
    @Override public void clearScheduled() {}
    @Override public void setListenerPosition(float x, float y, float halfViewWidth) {}
    @Override public void update(float delta) {}
    @Override public boolean toggleMute() { return false; }
    @Override public boolean isMuted() { return false; }
    @Override public AudioSettings getSettings() { return null; }
    @Override public SoundConfig.MusicSettings getMusicSettings() { return null; }
    @Override public MusicController getMusic() { return NO_OP_MUSIC; }
    @Override public void pauseAll() {}
    @Override public void resumeAll() {}
    @Override public void dispose() {}
}
