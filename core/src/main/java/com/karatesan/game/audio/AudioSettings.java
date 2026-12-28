package com.karatesan.game.audio;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Preferences;
import com.badlogic.gdx.math.MathUtils;

/**
 * Persistent channel volume and mute settings backed by LibGDX Preferences.
 */
public class AudioSettings {

    private static final String PREFS_NAME = "entropy_architect_audio";
    private static final String KEY_MASTER = "masterVolume";
    private static final String KEY_SFX = "sfxVolume";
    private static final String KEY_UI = "uiVolume";
    private static final String KEY_MUSIC = "musicVolume";
    private static final String KEY_MUTED = "muted";

    private float masterVolume = 1.0f;
    private float sfxVolume = 1.0f;
    private float uiVolume = 1.0f;
    private float musicVolume = 0.8f;
    private boolean muted = false;
    private Runnable onChangeListener;

    public AudioSettings() {
        load();
    }

    void setOnChangeListener(Runnable listener) {
        this.onChangeListener = listener;
    }

    public void load() {
        if (Gdx.app == null) return;
        Preferences prefs = Gdx.app.getPreferences(PREFS_NAME);
        masterVolume = MathUtils.clamp(prefs.getFloat(KEY_MASTER, 1.0f), 0f, 1f);
        sfxVolume = MathUtils.clamp(prefs.getFloat(KEY_SFX, 1.0f), 0f, 1f);
        uiVolume = MathUtils.clamp(prefs.getFloat(KEY_UI, 1.0f), 0f, 1f);
        musicVolume = MathUtils.clamp(prefs.getFloat(KEY_MUSIC, 0.8f), 0f, 1f);
        muted = prefs.getBoolean(KEY_MUTED, false);
    }

    public void save() {
        if (Gdx.app == null) return;
        Preferences prefs = Gdx.app.getPreferences(PREFS_NAME);
        prefs.putFloat(KEY_MASTER, masterVolume);
        prefs.putFloat(KEY_SFX, sfxVolume);
        prefs.putFloat(KEY_UI, uiVolume);
        prefs.putFloat(KEY_MUSIC, musicVolume);
        prefs.putBoolean(KEY_MUTED, muted);
        prefs.flush();
    }

    public float effectiveVolume(AudioChannel channel) {
        if (muted || channel == null) return 0f;
        return switch (channel) {
            case MASTER -> masterVolume;
            case SFX -> masterVolume * sfxVolume;
            case UI -> masterVolume * uiVolume;
            case MUSIC -> masterVolume * musicVolume;
        };
    }

    public float getVolume(AudioChannel channel) {
        if (channel == null) return 0f;
        return switch (channel) {
            case MASTER -> masterVolume;
            case SFX -> sfxVolume;
            case UI -> uiVolume;
            case MUSIC -> musicVolume;
        };
    }

    public void setVolume(AudioChannel channel, float volume) {
        if (channel == null) return;
        float clamped = MathUtils.clamp(volume, 0f, 1f);
        switch (channel) {
            case MASTER -> masterVolume = clamped;
            case SFX -> sfxVolume = clamped;
            case UI -> uiVolume = clamped;
            case MUSIC -> musicVolume = clamped;
        }
        save();
        notifyChanged();
    }

    public boolean isMuted() {
        return muted;
    }

    public void setMuted(boolean muted) {
        if (this.muted == muted) return;
        this.muted = muted;
        save();
        notifyChanged();
    }

    public boolean toggleMute() {
        muted = !muted;
        save();
        notifyChanged();
        return muted;
    }

    private void notifyChanged() {
        if (onChangeListener != null) {
            onChangeListener.run();
        }
    }
}
