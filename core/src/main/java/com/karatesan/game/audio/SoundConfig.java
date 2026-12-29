package com.karatesan.game.audio;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.Json;
import com.badlogic.gdx.utils.ObjectMap;

/**
 * LibGDX JSON-deserializable audio mix, stock alias, and cue definition model.
 */
public class SoundConfig {

    public MixSettings mix = new MixSettings();
    public MusicSettings music = new MusicSettings();
    public ObjectMap<String, Array<String>> stockAliases = new ObjectMap<>();
    public ObjectMap<String, CueDef> cues = new ObjectMap<>();

    public SoundConfig() {}

    public static SoundConfig load(FileHandle file) {
        Json json = new Json();
        json.setIgnoreUnknownFields(true);
        SoundConfig cfg = json.fromJson(SoundConfig.class, file);
        if (cfg == null) {
            cfg = new SoundConfig();
        }
        if (cfg.mix == null) cfg.mix = new MixSettings();
        if (cfg.music == null) cfg.music = new MusicSettings();
        if (cfg.stockAliases == null) cfg.stockAliases = new ObjectMap<>();
        if (cfg.cues == null) cfg.cues = new ObjectMap<>();
        return cfg;
    }

    public static class MixSettings {
        public boolean spatialEnabled = true;
        public float maxPan = 0.65f;
        public float minAttenuation = 0.25f;
        public float falloffRadiusMultiplier = 1.55f;
        public int globalMaxPlaysPerWindow = 12;
        public long globalWindowMs = 100L;
        public float footstepDistance = 72.0f;
        public float xpStreakResetSeconds = 0.5f;
        public float xpStreakPitchBase = 0.95f;
        public float xpStreakPitchStep = 0.04f;
        public float xpStreakMaxPitch = 1.35f;
        public float ricochetPitchBase = 0.98f;
        public float ricochetPitchStep = 0.06f;
        public float ricochetPitchMax = 1.35f;
        public float minPitchJitter = 0.04f;
        public float defaultVolumeJitter = 0.06f;
        public float minPitchDelta = 0.03f;

        public MixSettings() {}
    }

    public static class MusicSettings {
        public String gameplayTrack = "";
        public Array<String> gameplayTracks = new Array<>();
        public float gameplayVolume = 0.25f;
        public float fadeInSeconds = 1.2f;
        public float levelUpDuck = 0.35f;
        public float gameOverFadeSeconds = 1.5f;

        public MusicSettings() {}
    }

    public static class CueDef {
        public AudioChannel channel = AudioChannel.SFX;
        public SoundPriority priority = SoundPriority.NORMAL;
        public boolean spatial = false;
        public long minIntervalMs = 0L;
        public int maxVoices = 0;
        public Array<LayerDef> layers = new Array<>();

        public CueDef() {}
    }

    public static class LayerDef {
        public String clip;
        public boolean enabled = true;
        public int delayMs = 0;
        public int delayJitterMs = 0;
        public float volume = 1.0f;
        public float volumeJitter = -1f;
        public float pitchMin = 1.0f;
        public float pitchMax = 1.0f;

        public LayerDef() {}
    }
}
