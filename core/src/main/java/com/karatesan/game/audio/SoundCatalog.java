package com.karatesan.game.audio;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.audio.Sound;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.Disposable;
import com.badlogic.gdx.utils.ObjectMap;
import com.badlogic.gdx.utils.ObjectSet;

/**
 * Loads explicit audio variant lists defined in {@code data/sounds.json}, falling back to
 * {@link ProceduralSoundSynth} when a layer has no disk files listed.
 */
public class SoundCatalog implements Disposable {

    private static final class ClipBank {
        final Sound[] variants;
        int lastIdx = -1;

        ClipBank(Sound[] variants) {
            this.variants = variants;
        }
    }

    private final ObjectMap<String, ClipBank> banks = new ObjectMap<>();
    private final Array<Sound> allLoaded = new Array<>();

    public SoundCatalog(SoundConfig config) {
        loadAll(config);
    }

    private void loadAll(SoundConfig config) {
        if (Gdx.files == null || Gdx.audio == null || config == null || config.cues == null) {
            return;
        }

        int totalClips = 0;
        int fileClips = 0;
        int proceduralClips = 0;
        Array<String> missing = new Array<>();
        Array<Sound> loadedVariants = new Array<>(8);
        ObjectSet<String> seenClips = new ObjectSet<>();

        for (SoundConfig.CueDef def : config.cues.values()) {
            if (def == null || def.layers == null) continue;
            for (int i = 0; i < def.layers.size; i++) {
                SoundConfig.LayerDef layer = def.layers.get(i);
                if (layer == null || layer.clip == null || layer.clip.isEmpty()) continue;
                if (!seenClips.add(layer.clip)) continue;

                totalClips++;
                loadedVariants.clear();

                if (layer.files != null && layer.files.size > 0) {
                    for (int j = 0; j < layer.files.size; j++) {
                        String path = layer.files.get(j);
                        if (path == null || path.isEmpty()) continue;
                        try {
                            FileHandle handle = Gdx.files.internal(path);
                            if (handle.exists()) {
                                Sound s = Gdx.audio.newSound(handle);
                                loadedVariants.add(s);
                                allLoaded.add(s);
                            } else if (Gdx.app != null) {
                                Gdx.app.error("Audio", "Missing sound file: " + path + " (clip: " + layer.clip + ")");
                            }
                        } catch (Exception e) {
                            if (Gdx.app != null) {
                                Gdx.app.error("Audio", "Failed to load sound: " + path, e);
                            }
                        }
                    }
                    if (loadedVariants.size > 0) {
                        banks.put(layer.clip, new ClipBank(toSoundArray(loadedVariants)));
                        fileClips++;
                        continue;
                    }
                } else {
                    try {
                        Sound[] synths = ProceduralSoundSynth.synthesizeVariants(layer.clip);
                        if (synths != null && synths.length > 0) {
                            for (Sound s : synths) {
                                if (s != null) {
                                    loadedVariants.add(s);
                                    allLoaded.add(s);
                                }
                            }
                            if (loadedVariants.size > 0) {
                                banks.put(layer.clip, new ClipBank(toSoundArray(loadedVariants)));
                                proceduralClips++;
                                continue;
                            }
                        }
                    } catch (Exception e) {
                        if (Gdx.app != null) {
                            Gdx.app.error("Audio", "Failed to synthesize procedural sound: " + layer.clip, e);
                        }
                    }
                }

                missing.add(layer.clip);
            }
        }

        if (Gdx.app != null) {
            missing.sort();
            String missingStr = missing.size == 0 ? "none" : missing.toString(", ");
            Gdx.app.log("Audio",
                "Loaded " + (fileClips + proceduralClips) + "/" + totalClips
                    + " clips (" + fileClips + " from disk, "
                    + proceduralClips + " procedural, "
                    + missing.size + " missing: " + missingStr + ")");
        }
    }

    private static Sound[] toSoundArray(Array<Sound> list) {
        Sound[] arr = new Sound[list.size];
        for (int i = 0; i < list.size; i++) {
            arr[i] = list.get(i);
        }
        return arr;
    }

    public boolean hasClip(String clipId) {
        if (clipId == null) return false;
        ClipBank bank = banks.get(clipId);
        return bank != null && bank.variants.length > 0;
    }

    public Sound pickVariant(String clipId) {
        if (clipId == null) return null;
        ClipBank bank = banks.get(clipId);
        if (bank == null || bank.variants.length == 0) return null;
        int len = bank.variants.length;
        if (len == 1) return bank.variants[0];
        int idx;
        if (bank.lastIdx < 0) {
            idx = MathUtils.random(len - 1);
        } else {
            idx = MathUtils.random(len - 2);
            if (idx >= bank.lastIdx) idx++;
        }
        bank.lastIdx = idx;
        return bank.variants[idx];
    }

    @Override
    public void dispose() {
        for (int i = 0; i < allLoaded.size; i++) {
            try {
                allLoaded.get(i).dispose();
            } catch (Exception ignored) {
            }
        }
        allLoaded.clear();
        banks.clear();
    }
}
