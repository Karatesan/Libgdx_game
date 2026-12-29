package com.karatesan.game.audio;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.audio.Music;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.Array;

/**
 * LibGDX streaming {@link Music} controller with smooth volume fades, ducking, and playlists.
 */
public class LibGdxMusicController implements MusicController {

    private final AudioSettings settings;
    private Array<String> playlist;
    private volatile Music currentMusic;
    private String currentPath;
    private String lastTrackPath;
    private boolean playlistActive = false;
    private volatile boolean trackCompleted = false;
    private float fadeLevel = 0f;
    private float fadeTarget = 0f;
    private float fadeSpeed = 0f;
    private float trackVolume = 1f;
    private float duckFactor = 1f;
    private boolean stopOnFadeOut = false;
    private boolean pausedByApp = false;

    public LibGdxMusicController(AudioSettings settings) {
        this.settings = settings;
    }

    @Override
    public void playTrack(String internalPath, boolean loop, float fadeSeconds) {
        playlistActive = false;
        playlist = null;
        startTrack(internalPath, loop, fadeSeconds);
    }

    @Override
    public void playPlaylist(Array<String> internalPaths, float fadeSeconds) {
        if (internalPaths == null || internalPaths.size == 0 || Gdx.files == null || Gdx.audio == null) return;
        if (playlistActive && playlist != null && playlist.equals(internalPaths) && currentMusic != null) {
            resumeCurrent(fadeSeconds);
            return;
        }

        playlist = internalPaths;
        playlistActive = true;
        startTrack(pickRandomTrack(), playlist.size == 1, fadeSeconds);
    }

    private void startTrack(String internalPath, boolean loop, float fadeSeconds) {
        if (internalPath == null || Gdx.files == null || Gdx.audio == null) return;
        if (internalPath.equals(currentPath) && currentMusic != null) {
            currentMusic.setLooping(loop);
            resumeCurrent(fadeSeconds);
            return;
        }
        FileHandle handle = Gdx.files.internal(internalPath);
        if (!handle.exists()) {
            if (Gdx.app != null) {
                Gdx.app.error("Audio", "Missing music file: " + internalPath);
            }
            return;
        }

        disposeCurrent();
        try {
            currentMusic = Gdx.audio.newMusic(handle);
            currentPath = internalPath;
            lastTrackPath = internalPath;
            trackCompleted = false;
            currentMusic.setLooping(loop);
            if (!loop) {
                currentMusic.setOnCompletionListener(music -> {
                    if (music == currentMusic) {
                        trackCompleted = true;
                    }
                });
            }
            fadeLevel = fadeSeconds > 0f ? 0f : 1f;
            applyVolume();
            if (!pausedByApp) {
                currentMusic.play();
            }
            if (fadeSeconds > 0f) {
                startFade(1f, fadeSeconds, false);
            } else {
                fadeTarget = 1f;
                fadeSpeed = 0f;
                stopOnFadeOut = false;
            }
        } catch (Exception e) {
            if (Gdx.app != null) {
                Gdx.app.error("Audio", "Failed to load music: " + internalPath, e);
            }
            disposeCurrent();
        }
    }

    @Override
    public void stop(float fadeSeconds) {
        playlistActive = false;
        if (currentMusic == null) return;
        if (fadeSeconds <= 0f) {
            disposeCurrent();
        } else {
            startFade(0f, fadeSeconds, true);
        }
    }

    @Override
    public void setTrackVolume(float volume) {
        this.trackVolume = MathUtils.clamp(volume, 0f, 1f);
        applyVolume();
    }

    @Override
    public void setDucking(float duckFactor) {
        this.duckFactor = MathUtils.clamp(duckFactor, 0f, 1f);
        applyVolume();
    }

    @Override
    public void update(float delta) {
        if (currentMusic == null) return;

        if (trackCompleted) {
            trackCompleted = false;
            if (playlistActive && !stopOnFadeOut && !pausedByApp && playlist != null && playlist.size > 0) {
                startTrack(pickRandomTrack(), playlist.size == 1, 0f);
                return;
            }
        }

        if (fadeSpeed <= 0f) return;
        if (fadeLevel < fadeTarget) {
            fadeLevel = Math.min(fadeTarget, fadeLevel + fadeSpeed * delta);
        } else if (fadeLevel > fadeTarget) {
            fadeLevel = Math.max(fadeTarget, fadeLevel - fadeSpeed * delta);
        }
        applyVolume();
        if (Math.abs(fadeLevel - fadeTarget) < 1e-4f) {
            fadeLevel = fadeTarget;
            fadeSpeed = 0f;
            if (stopOnFadeOut && fadeTarget <= 0f) {
                disposeCurrent();
            }
        }
    }

    @Override
    public void syncVolume() {
        applyVolume();
        if (currentMusic != null && !pausedByApp && !currentMusic.isPlaying()) {
            currentMusic.play();
        }
    }

    @Override
    public void pause() {
        pausedByApp = true;
        if (currentMusic != null && currentMusic.isPlaying()) {
            currentMusic.pause();
        }
    }

    @Override
    public void resume() {
        pausedByApp = false;
        if (currentMusic != null && !currentMusic.isPlaying()) {
            applyVolume();
            currentMusic.play();
        }
    }

    @Override
    public void dispose() {
        playlistActive = false;
        disposeCurrent();
    }

    private String pickRandomTrack() {
        int count = playlist.size;
        if (count == 1) return playlist.get(0);
        int avoidIdx = lastTrackPath != null ? playlist.indexOf(lastTrackPath, false) : -1;
        if (avoidIdx < 0) {
            return playlist.get(MathUtils.random(count - 1));
        }
        int idx = MathUtils.random(count - 2);
        if (idx >= avoidIdx) idx++;
        return playlist.get(idx);
    }

    private void resumeCurrent(float fadeSeconds) {
        if (stopOnFadeOut || Math.abs(fadeTarget - 1f) > 1e-4f) {
            startFade(1f, fadeSeconds, false);
        }
        if (!pausedByApp && !currentMusic.isPlaying()) {
            applyVolume();
            currentMusic.play();
        }
    }

    private void startFade(float target, float duration, boolean stopWhenDone) {
        fadeTarget = MathUtils.clamp(target, 0f, 1f);
        stopOnFadeOut = stopWhenDone;
        if (duration <= 0f) {
            fadeLevel = fadeTarget;
            fadeSpeed = 0f;
            applyVolume();
            if (stopOnFadeOut && fadeTarget <= 0f) {
                disposeCurrent();
            }
        } else {
            fadeSpeed = Math.abs(fadeTarget - fadeLevel) / duration;
            if (fadeSpeed <= 0f && stopOnFadeOut && fadeTarget <= 0f) {
                disposeCurrent();
            }
        }
    }

    private void applyVolume() {
        if (currentMusic == null) return;
        float vol = MathUtils.clamp(
            settings.effectiveVolume(AudioChannel.MUSIC) * trackVolume * duckFactor * fadeLevel,
            0f, 1f);
        currentMusic.setVolume(vol);
    }

    private void disposeCurrent() {
        trackCompleted = false;
        if (currentMusic != null) {
            try {
                currentMusic.setOnCompletionListener(null);
                currentMusic.stop();
                currentMusic.dispose();
            } catch (Exception ignored) {
            }
            currentMusic = null;
            currentPath = null;
        }
        fadeLevel = 0f;
        fadeTarget = 0f;
        fadeSpeed = 0f;
        stopOnFadeOut = false;
    }
}
