package com.karatesan.game.audio;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.audio.Sound;
import com.badlogic.gdx.math.MathUtils;

import java.util.Arrays;

/**
 * Zero-GC runtime audio engine backed by {@link SoundConfig}, {@link SoundCatalog}, and {@link AudioSettings}.
 */
public class LibGdxAudioService implements AudioService {

    private static final int SCHEDULED_POOL_SIZE = 48;
    private static final int MIN_GLOBAL_WINDOW_SIZE = 32;
    private static final double UNSET_TIME_MS = -100_000.0;

    private static final class ScheduledLayer {
        boolean active;
        float remainingDelay;
        int cueOrdinal;
        int layerIndex;
        String clipId;
        AudioChannel channel;
        SoundPriority priority;
        boolean spatial;
        float worldX;
        float worldY;
        float volume;
        float pitch;
    }

    private static final class VoiceRing {
        final Sound[] sounds;
        final long[] streamIds;
        int nextIndex = 0;

        VoiceRing(int maxVoices) {
            this.sounds = new Sound[maxVoices];
            this.streamIds = new long[maxVoices];
            Arrays.fill(this.streamIds, -1L);
        }

        int acquireSlot() {
            int idx = nextIndex;
            nextIndex = (nextIndex + 1) % sounds.length;
            if (sounds[idx] != null && streamIds[idx] >= 0L) {
                sounds[idx].stop(streamIds[idx]);
            }
            sounds[idx] = null;
            streamIds[idx] = -1L;
            return idx;
        }

        void store(int idx, Sound sound, long streamId) {
            sounds[idx] = sound;
            streamIds[idx] = streamId;
        }

        void clear(boolean stopAudio) {
            for (int i = 0; i < sounds.length; i++) {
                if (stopAudio && sounds[i] != null && streamIds[i] >= 0L) {
                    sounds[i].stop(streamIds[i]);
                }
                sounds[i] = null;
                streamIds[i] = -1L;
            }
            nextIndex = 0;
        }
    }

    private static final class ActiveStream {
        Sound sound;
        long streamId = -1L;
        float baseVolume;
        float appliedVolume = -1f;
        float appliedPitch = -1f;
        AudioChannel channel;

        boolean isRunning() {
            return sound != null && streamId >= 0L;
        }

        void clear(boolean stopAudio) {
            if (stopAudio && isRunning()) {
                sound.stop(streamId);
            }
            sound = null;
            streamId = -1L;
            baseVolume = 0f;
            appliedVolume = -1f;
            appliedPitch = -1f;
            channel = null;
        }
    }

    private final SoundConfig config;
    private final SoundConfig.MixSettings mix;
    private final SoundConfig.MusicSettings musicSettings;
    private final AudioSettings settings;
    private final SoundCatalog catalog;
    private final LibGdxMusicController musicController;

    private final SoundConfig.CueDef[] cueDefs;
    private final double[] cueLastPlayMs;
    private final float[] cueLastPitch;
    private final VoiceRing[][] cueVoices;
    private final ActiveStream[] activeLoops;
    private final ScheduledLayer[] scheduled;
    private final double[] globalPlayTimes;
    private int globalPlayPtr = 0;

    private double elapsedMs = 0.0;
    private float listenerX = 0f;
    private float listenerY = 0f;
    private float listenerHalfViewWidth = 640f;

    private int xpStreakCount = 0;
    private float xpStreakTimer = 0f;

    private float outPan = 0f;
    private float outAtten = 1f;

    public LibGdxAudioService() {
        this("data/sounds.json");
    }

    public LibGdxAudioService(String configInternalPath) {
        this.config = SoundConfig.load(Gdx.files.internal(configInternalPath));
        this.mix = config.mix != null ? config.mix : new SoundConfig.MixSettings();
        this.musicSettings = config.music != null ? config.music : new SoundConfig.MusicSettings();
        this.settings = new AudioSettings();
        this.catalog = new SoundCatalog(config);
        this.musicController = new LibGdxMusicController(settings);
        this.settings.setOnChangeListener(this::onSettingsChanged);

        SoundCue[] cues = SoundCue.values();
        int count = cues.length;
        this.cueDefs = new SoundConfig.CueDef[count];
        this.cueLastPlayMs = new double[count];
        this.cueLastPitch = new float[count];
        this.cueVoices = new VoiceRing[count][];
        this.activeLoops = new ActiveStream[count];
        Arrays.fill(this.cueLastPlayMs, UNSET_TIME_MS);
        Arrays.fill(this.cueLastPitch, -1f);
        for (int i = 0; i < count; i++) {
            SoundCue cue = cues[i];
            SoundConfig.CueDef def = config.cues.get(cue.jsonKey);
            this.cueDefs[i] = def;
            this.activeLoops[i] = new ActiveStream();
            if (def != null && def.maxVoices > 0 && def.layers != null && def.layers.size > 0) {
                VoiceRing[] rings = new VoiceRing[def.layers.size];
                for (int j = 0; j < def.layers.size; j++) {
                    rings[j] = new VoiceRing(def.maxVoices);
                }
                this.cueVoices[i] = rings;
            }
        }

        int globalWindowSize = Math.max(MIN_GLOBAL_WINDOW_SIZE, mix.globalMaxPlaysPerWindow);
        this.globalPlayTimes = new double[globalWindowSize];
        Arrays.fill(this.globalPlayTimes, UNSET_TIME_MS);

        this.scheduled = new ScheduledLayer[SCHEDULED_POOL_SIZE];
        for (int i = 0; i < SCHEDULED_POOL_SIZE; i++) {
            this.scheduled[i] = new ScheduledLayer();
        }
    }

    @Override
    public float getFootstepDistance() {
        return mix.footstepDistance > 0f ? mix.footstepDistance : 72f;
    }

    @Override
    public boolean hasCue(SoundCue cue) {
        if (cue == null) return false;
        SoundConfig.CueDef def = cueDefs[cue.ordinal()];
        if (def == null || def.layers == null) return false;
        for (int i = 0; i < def.layers.size; i++) {
            SoundConfig.LayerDef layer = def.layers.get(i);
            if (layer != null && layer.enabled && catalog.hasClip(layer.clip)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public void play(SoundCue cue) {
        playCue(cue, false, 0f, 0f, 1f, 0f, false, 0f);
    }

    @Override
    public void play(SoundCue cue, float volumeScale, float pitchOffset) {
        playCue(cue, false, 0f, 0f, volumeScale, pitchOffset, false, 0f);
    }

    @Override
    public void playAt(SoundCue cue, float worldX, float worldY) {
        playCue(cue, true, worldX, worldY, 1f, 0f, false, 0f);
    }

    @Override
    public void playAt(SoundCue cue, float worldX, float worldY, float volumeScale, float pitchOffset) {
        playCue(cue, true, worldX, worldY, volumeScale, pitchOffset, false, 0f);
    }

    @Override
    public void playRailgunShot(float chargeProgress, boolean fullCharge) {
        SoundConfig.CueDef def = prepareCue(SoundCue.RAILGUN_SHOT);
        if (def == null) return;

        float c = MathUtils.clamp(chargeProgress, 0f, 1f);
        float crackScale = fullCharge ? 1.0f : MathUtils.lerp(0.65f, 1.0f, c);
        float ringScale = fullCharge ? 1.0f : MathUtils.lerp(0.50f, 1.0f, c);

        boolean playedAny = false;
        for (int i = 0; i < def.layers.size; i++) {
            SoundConfig.LayerDef layer = def.layers.get(i);
            if (layer == null || !layer.enabled || layer.clip == null) continue;
            if (!fullCharge && "proc_railgun_sub".equals(layer.clip)) continue;
            float scale = (i == 0) ? crackScale : ringScale;
            float pitch = randomPitch(SoundCue.RAILGUN_SHOT.ordinal(), i, def.channel, layer.pitchMin, layer.pitchMax, 0f);
            float vol = applyVolumeJitter(layer.volume * scale, layer, def.channel);
            int delayMs = resolveDelayMs(layer);
            if (triggerLayer(SoundCue.RAILGUN_SHOT.ordinal(), i, def, layer.clip, delayMs, false, 0f, 0f, 0f, 1f, vol, pitch)) {
                playedAny = true;
            }
        }
        if (playedAny) {
            cueLastPlayMs[SoundCue.RAILGUN_SHOT.ordinal()] = elapsedMs;
        }
    }

    @Override
    public void playXpPickup() {
        float pitch = Math.min(mix.xpStreakMaxPitch, mix.xpStreakPitchBase + xpStreakCount * mix.xpStreakPitchStep);
        if (playCue(SoundCue.XP_PICKUP, false, 0f, 0f, 1f, 0f, true, pitch)) {
            xpStreakCount++;
            xpStreakTimer = mix.xpStreakResetSeconds;
        }
    }

    @Override
    public void playRicochet(float worldX, float worldY, int bounceIndex) {
        int clampedIndex = Math.max(0, bounceIndex);
        float pitch = Math.min(mix.ricochetPitchMax, mix.ricochetPitchBase + clampedIndex * mix.ricochetPitchStep);
        playCue(SoundCue.COMBAT_RICOCHET, true, worldX, worldY, 1f, 0f, true, pitch);
    }

    @Override
    public void syncLoop(SoundCue loopCue, boolean active, float pitchProgress, float volumeScale) {
        if (loopCue == null) return;
        ActiveStream slot = activeLoops[loopCue.ordinal()];

        if (!active || settings.isMuted()) {
            if (slot.isRunning()) slot.clear(true);
            return;
        }

        SoundConfig.CueDef def = cueDefs[loopCue.ordinal()];
        if (def == null || def.layers == null || def.layers.size == 0) return;
        SoundConfig.LayerDef layer = def.layers.get(0);
        if (layer == null || !layer.enabled || layer.clip == null) return;

        AudioChannel channel = def.channel != null ? def.channel : AudioChannel.SFX;
        float baseVol = layer.volume * volumeScale;
        float finalVol = MathUtils.clamp(baseVol * settings.effectiveVolume(channel), 0f, 1f);
        if (finalVol <= 0.001f) {
            if (slot.isRunning()) slot.clear(true);
            return;
        }

        float t = MathUtils.clamp(pitchProgress, 0f, 1f);
        float finalPitch = MathUtils.clamp(MathUtils.lerp(layer.pitchMin, layer.pitchMax, t), 0.5f, 2.0f);

        if (!slot.isRunning()) {
            Sound s = catalog.pickVariant(layer.clip);
            if (s == null) return;
            long id = s.loop(finalVol, finalPitch, 0f);
            if (id >= 0L) {
                slot.sound = s;
                slot.streamId = id;
                slot.baseVolume = baseVol;
                slot.appliedVolume = finalVol;
                slot.appliedPitch = finalPitch;
                slot.channel = channel;
            }
        } else {
            slot.baseVolume = baseVol;
            if (Math.abs(finalVol - slot.appliedVolume) > 1e-4f) {
                slot.sound.setVolume(slot.streamId, finalVol);
                slot.appliedVolume = finalVol;
            }
            if (Math.abs(finalPitch - slot.appliedPitch) > 1e-4f) {
                slot.sound.setPitch(slot.streamId, finalPitch);
                slot.appliedPitch = finalPitch;
            }
        }
    }

    @Override
    public void stopCue(SoundCue cue) {
        if (cue == null) return;
        int ord = cue.ordinal();
        if (activeLoops[ord].isRunning()) {
            activeLoops[ord].clear(true);
        }
        VoiceRing[] rings = cueVoices[ord];
        if (rings != null) {
            for (int i = 0; i < rings.length; i++) {
                if (rings[i] != null) rings[i].clear(true);
            }
        }
        for (int i = 0; i < scheduled.length; i++) {
            if (scheduled[i].active && scheduled[i].cueOrdinal == ord) {
                scheduled[i].active = false;
            }
        }
    }

    @Override
    public void stopAllLoops() {
        stopStreams(activeLoops);
    }

    @Override
    public void clearScheduled() {
        for (int i = 0; i < scheduled.length; i++) {
            scheduled[i].active = false;
        }
    }

    @Override
    public void setListenerPosition(float x, float y, float halfViewWidth) {
        this.listenerX = x;
        this.listenerY = y;
        this.listenerHalfViewWidth = Math.max(1f, halfViewWidth);
    }

    @Override
    public void update(float delta) {
        float clampedDelta = delta > 0f ? Math.min(delta, 0.25f) : 0f;
        elapsedMs += clampedDelta * 1000.0;

        if (xpStreakTimer > 0f) {
            xpStreakTimer -= clampedDelta;
            if (xpStreakTimer <= 0f) {
                xpStreakTimer = 0f;
                xpStreakCount = 0;
            }
        }

        musicController.update(clampedDelta);

        for (int i = 0; i < scheduled.length; i++) {
            ScheduledLayer item = scheduled[i];
            if (!item.active) continue;
            item.remainingDelay -= clampedDelta;
            if (item.remainingDelay <= 0f) {
                item.active = false;
                if (!settings.isMuted()) {
                    float pan = 0f;
                    float atten = 1f;
                    if (item.spatial && mix.spatialEnabled) {
                        computePanAndAttenuation(item.worldX, item.worldY);
                        pan = outPan;
                        atten = outAtten;
                        if (atten <= 0.001f) continue;
                    }
                    playClipNow(item.cueOrdinal, item.layerIndex, item.clipId, item.channel, item.priority, pan, atten, item.volume, item.pitch);
                }
            }
        }
    }

    @Override
    public boolean toggleMute() {
        return settings.toggleMute();
    }

    @Override
    public boolean isMuted() {
        return settings.isMuted();
    }

    @Override
    public AudioSettings getSettings() {
        return settings;
    }

    @Override
    public SoundConfig.MusicSettings getMusicSettings() {
        return musicSettings;
    }

    @Override
    public MusicController getMusic() {
        return musicController;
    }

    @Override
    public void pauseAll() {
        pauseStreams(activeLoops);
        musicController.pause();
    }

    @Override
    public void resumeAll() {
        musicController.resume();
        if (settings.isMuted()) return;
        resumeStreams(activeLoops);
    }

    @Override
    public void dispose() {
        settings.setOnChangeListener(null);
        stopAllLoops();
        stopAllCueVoices();
        clearScheduled();
        musicController.dispose();
        catalog.dispose();
    }

    private void onSettingsChanged() {
        if (settings.isMuted()) {
            stopAllLoops();
            stopAllCueVoices();
            clearScheduled();
        } else {
            syncStreamVolumes(activeLoops);
        }
        musicController.syncVolume();
    }

    private VoiceRing getVoiceRing(int cueOrdinal, int layerIndex) {
        if (cueOrdinal < 0 || cueOrdinal >= cueVoices.length) return null;
        VoiceRing[] rings = cueVoices[cueOrdinal];
        if (rings == null || layerIndex < 0 || layerIndex >= rings.length) return null;
        return rings[layerIndex];
    }

    private void stopAllCueVoices() {
        for (int i = 0; i < cueVoices.length; i++) {
            VoiceRing[] rings = cueVoices[i];
            if (rings == null) continue;
            for (int j = 0; j < rings.length; j++) {
                if (rings[j] != null) rings[j].clear(true);
            }
        }
    }

    private static void stopStreams(ActiveStream[] streams) {
        for (int i = 0; i < streams.length; i++) {
            if (streams[i].isRunning()) streams[i].clear(true);
        }
    }

    private static void pauseStreams(ActiveStream[] streams) {
        for (int i = 0; i < streams.length; i++) {
            ActiveStream s = streams[i];
            if (s.isRunning()) s.sound.pause(s.streamId);
        }
    }

    private void resumeStreams(ActiveStream[] streams) {
        for (int i = 0; i < streams.length; i++) {
            ActiveStream s = streams[i];
            if (!s.isRunning()) continue;
            float vol = MathUtils.clamp(s.baseVolume * settings.effectiveVolume(s.channel), 0f, 1f);
            s.sound.setVolume(s.streamId, vol);
            s.appliedVolume = vol;
            s.sound.resume(s.streamId);
        }
    }

    private void syncStreamVolumes(ActiveStream[] streams) {
        for (int i = 0; i < streams.length; i++) {
            ActiveStream s = streams[i];
            if (!s.isRunning()) continue;
            float vol = MathUtils.clamp(s.baseVolume * settings.effectiveVolume(s.channel), 0f, 1f);
            if (vol <= 0.001f) {
                s.clear(true);
            } else if (Math.abs(vol - s.appliedVolume) > 1e-4f) {
                s.sound.setVolume(s.streamId, vol);
                s.appliedVolume = vol;
            }
        }
    }

    private SoundConfig.CueDef prepareCue(SoundCue cue) {
        if (cue == null || settings.isMuted()) return null;
        SoundConfig.CueDef def = cueDefs[cue.ordinal()];
        if (def == null || def.layers == null || def.layers.size == 0) return null;
        if (def.minIntervalMs > 0L && (elapsedMs - cueLastPlayMs[cue.ordinal()]) < def.minIntervalMs) {
            return null;
        }
        return def;
    }

    private boolean playCue(SoundCue cue, boolean hasPos, float worldX, float worldY,
                            float volumeScale, float pitchOffset, boolean exactPitch, float forcedPitch) {
        SoundConfig.CueDef def = prepareCue(cue);
        if (def == null) return false;

        boolean useSpatial = hasPos && def.spatial;
        float pan = 0f;
        float atten = 1f;
        if (useSpatial && mix.spatialEnabled) {
            computePanAndAttenuation(worldX, worldY);
            pan = outPan;
            atten = outAtten;
            if (atten <= 0.001f) return false;
        }
        if (!hasGlobalBudget(def.priority)) return false;

        boolean triggeredAny = false;
        for (int i = 0; i < def.layers.size; i++) {
            SoundConfig.LayerDef layer = def.layers.get(i);
            if (layer == null || !layer.enabled || layer.clip == null) continue;
            float pitch;
            if (exactPitch) {
                float jitter = Math.min(0.015f, Math.max(0f, mix.minPitchJitter));
                float delta = jitter > 0f ? MathUtils.random(-jitter, jitter) : 0f;
                pitch = MathUtils.clamp(forcedPitch + delta, 0.5f, 2.0f);
            } else {
                pitch = randomPitch(cue.ordinal(), i, def.channel, layer.pitchMin, layer.pitchMax, pitchOffset);
            }
            float vol = applyVolumeJitter(layer.volume * volumeScale, layer, def.channel);
            int delayMs = resolveDelayMs(layer);
            if (triggerLayer(cue.ordinal(), i, def, layer.clip, delayMs, useSpatial, worldX, worldY, pan, atten, vol, pitch)) {
                triggeredAny = true;
            }
        }

        if (triggeredAny) {
            cueLastPlayMs[cue.ordinal()] = elapsedMs;
            if (!bypassesGlobalBudget(def.priority)) {
                recordGlobalPlay();
            }
        }
        return triggeredAny;
    }

    private boolean triggerLayer(int cueOrdinal, int layerIndex, SoundConfig.CueDef def, String clipId, int delayMs,
                                 boolean spatial, float worldX, float worldY,
                                 float pan, float atten, float volume, float pitch) {
        if (delayMs > 0) {
            if (!catalog.hasClip(clipId)) return false;
            return scheduleLayer(delayMs / 1000f, cueOrdinal, layerIndex, clipId, def.channel, def.priority,
                spatial, worldX, worldY, volume, pitch);
        }
        return playClipNow(cueOrdinal, layerIndex, clipId, def.channel, def.priority, pan, atten, volume, pitch);
    }

    private boolean playClipNow(int cueOrdinal, int layerIndex, String clipId, AudioChannel channel, SoundPriority priority,
                                float pan, float atten, float baseVolume, float pitch) {
        AudioChannel ch = channel != null ? channel : AudioChannel.SFX;
        float channelVol = settings.effectiveVolume(ch);
        if (channelVol <= 0.001f) return false;

        float finalVol = MathUtils.clamp(baseVolume * atten * channelVol, 0f, 1f);
        if (finalVol <= 0.001f) return false;

        Sound sound = catalog.pickVariant(clipId);
        if (sound == null) return false;

        VoiceRing ring = getVoiceRing(cueOrdinal, layerIndex);
        int slotIdx = -1;
        if (ring != null) {
            slotIdx = ring.acquireSlot();
        }

        long streamId = sound.play(finalVol, MathUtils.clamp(pitch, 0.5f, 2.0f), pan);
        if (streamId < 0L) return false;

        if (ring != null) {
            ring.store(slotIdx, sound, streamId);
        }
        return true;
    }

    private static boolean bypassesGlobalBudget(SoundPriority priority) {
        return priority == SoundPriority.HIGH || priority == SoundPriority.CRITICAL;
    }

    private boolean hasGlobalBudget(SoundPriority priority) {
        if (bypassesGlobalBudget(priority)) {
            return true;
        }
        int limit = mix.globalMaxPlaysPerWindow;
        long window = mix.globalWindowMs;
        if (limit <= 0 || window <= 0L) return true;

        int recentCount = 0;
        for (int i = 0; i < globalPlayTimes.length; i++) {
            if ((elapsedMs - globalPlayTimes[i]) < window) {
                recentCount++;
                if (recentCount >= limit) return false;
            }
        }
        return true;
    }

    private void recordGlobalPlay() {
        globalPlayTimes[globalPlayPtr] = elapsedMs;
        globalPlayPtr = (globalPlayPtr + 1) % globalPlayTimes.length;
    }

    private void computePanAndAttenuation(float worldX, float worldY) {
        float dx = worldX - listenerX;
        float dy = worldY - listenerY;
        outPan = MathUtils.clamp(dx / (listenerHalfViewWidth * 1.15f), -mix.maxPan, mix.maxPan);

        float dist = (float) Math.sqrt(dx * dx + dy * dy);
        float maxDist = listenerHalfViewWidth * mix.falloffRadiusMultiplier;
        if (dist >= maxDist) {
            outAtten = 0f;
            return;
        }
        float innerDist = listenerHalfViewWidth * 0.75f;
        if (dist <= innerDist) {
            outAtten = 1f;
            return;
        }
        float t = (dist - innerDist) / Math.max(1f, maxDist - innerDist);
        outAtten = MathUtils.lerp(1f, mix.minAttenuation, t);
    }

    private boolean scheduleLayer(float delaySeconds, int cueOrdinal, int layerIndex, String clipId,
                                  AudioChannel channel, SoundPriority priority,
                                  boolean spatial, float worldX, float worldY, float volume, float pitch) {
        for (int i = 0; i < scheduled.length; i++) {
            ScheduledLayer slot = scheduled[i];
            if (!slot.active) {
                slot.active = true;
                slot.remainingDelay = delaySeconds;
                slot.cueOrdinal = cueOrdinal;
                slot.layerIndex = layerIndex;
                slot.clipId = clipId;
                slot.channel = channel;
                slot.priority = priority;
                slot.spatial = spatial;
                slot.worldX = worldX;
                slot.worldY = worldY;
                slot.volume = volume;
                slot.pitch = pitch;
                return true;
            }
        }
        return false;
    }

    private float applyVolumeJitter(float baseVol, SoundConfig.LayerDef layer, AudioChannel channel) {
        float jitter = layer.volumeJitter >= 0f
            ? Math.min(1f, layer.volumeJitter)
            : (channel == AudioChannel.UI ? 0f : Math.min(1f, mix.defaultVolumeJitter));
        float vol = baseVol;
        if (jitter > 0f) {
            vol *= MathUtils.random(1f - jitter, 1f + jitter);
        }
        return MathUtils.clamp(vol, 0f, 1f);
    }

    private int resolveDelayMs(SoundConfig.LayerDef layer) {
        if (layer.delayMs <= 0) return 0;
        if (layer.delayJitterMs <= 0) return layer.delayMs;
        return Math.max(0, layer.delayMs + MathUtils.random(-layer.delayJitterMs, layer.delayJitterMs));
    }

    private float randomPitch(int cueOrdinal, int layerIndex, AudioChannel channel, float min, float max, float offset) {
        float jitter = (channel == AudioChannel.UI) ? 0f : Math.max(0f, mix.minPitchJitter);
        float lo = Math.min(min, max);
        float hi = Math.max(min, max);
        if (jitter > 0f && (hi - lo) * 0.5f < jitter) {
            float mid = (lo + hi) * 0.5f;
            lo = mid - jitter;
            hi = mid + jitter;
        }
        float loClamped = MathUtils.clamp(lo + offset, 0.5f, 2.0f);
        float hiClamped = MathUtils.clamp(hi + offset, 0.5f, 2.0f);
        float p = (hiClamped > loClamped) ? MathUtils.random(loClamped, hiClamped) : loClamped;

        if (layerIndex == 0 && cueOrdinal >= 0 && cueOrdinal < cueLastPitch.length) {
            float last = cueLastPitch[cueOrdinal];
            float minDelta = mix.minPitchDelta;
            if (minDelta > 0f && last > 0f && (hiClamped - loClamped) >= minDelta * 2.1f) {
                for (int attempt = 0; attempt < 4 && Math.abs(p - last) < minDelta; attempt++) {
                    p = MathUtils.random(loClamped, hiClamped);
                }
                if (Math.abs(p - last) < minDelta) {
                    float up = last + minDelta;
                    float down = last - minDelta;
                    p = ((hiClamped - up) >= (down - loClamped) && up <= hiClamped) ? up : down;
                }
            }
            cueLastPitch[cueOrdinal] = p;
        }
        return p;
    }
}
