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
 * Discovers audio variants from {@code sounds/} with strict {@code sampled/} over {@code ai/} priority.
 * Downloaded/recorded stock SFX under {@code assets/sounds/sampled/} (and any legacy root files)
 * override AI-generated fallback files under {@code assets/sounds/ai/}.
 */
public class SoundCatalog implements Disposable {

    private static final String SOUNDS_PREFIX = "sounds/";
    private static final String SAMPLED_PREFIX = "sounds/sampled/";
    private static final String AI_PREFIX = "sounds/ai/";
    private static final String[] IGNORE_TOKENS = { "DONT USE", "DO NOT USE" };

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

        ObjectSet<String> clipIds = collectClipIds(config);
        if (clipIds.isEmpty()) return;

        ObjectSet<String> discovered = new ObjectSet<>();
        collectFromSoundsDirectory(discovered);
        if (discovered.isEmpty()) {
            // Packaged desktop JAR fallback (FileHandle.list() is empty inside a JAR)
            collectFromAssetsTxt(discovered);
        }

        Array<String> sampledFiles = new Array<>();
        Array<String> aiFiles = new Array<>();
        for (String path : discovered) {
            if (!isUsableAudioFile(path)) continue;
            if (path.startsWith(SAMPLED_PREFIX)) {
                sampledFiles.add(path);
            } else if (path.startsWith(AI_PREFIX)) {
                aiFiles.add(path);
            } else {
                String afterPrefix = path.substring(SOUNDS_PREFIX.length());
                if (afterPrefix.indexOf('/') < 0) {
                    // Safety fallback for accidental flat test clips dropped directly in assets/sounds/
                    sampledFiles.add(path);
                }
            }
        }
        sampledFiles.sort();
        aiFiles.sort();

        int loadedClips = 0;
        int sampledClips = 0;
        int aiFallbacks = 0;
        int proceduralClips = 0;
        Array<String> missing = new Array<>();
        Array<String> matches = new Array<>(8);
        Array<Sound> loadedVariants = new Array<>(8);

        for (String clipId : clipIds) {
            matches.clear();
            loadedVariants.clear();
            boolean fromSampled = false;

            // 1a. sampled/ matching any stock alias
            Array<String> aliases = config.stockAliases != null ? config.stockAliases.get(clipId) : null;
            if (aliases != null) {
                for (int i = 0; i < aliases.size; i++) {
                    String alias = aliases.get(i);
                    if (alias == null || alias.isEmpty()) continue;
                    collectMatches(sampledFiles, alias, matches);
                    if (matches.size > 0) {
                        fromSampled = true;
                        break;
                    }
                }
            }

            // 1b. sampled/ matching canonical clipId
            if (matches.size == 0) {
                collectMatches(sampledFiles, clipId, matches);
                if (matches.size > 0) {
                    fromSampled = true;
                }
            }

            // 2. Only if sampled/ found zero matches: search ai/
            if (matches.size == 0) {
                collectMatches(aiFiles, clipId, matches);
            }

            if (matches.size == 0) {
                // 3. Procedural synth fallback (any disk file overrides automatically)
                try {
                    Sound[] synths = ProceduralSoundSynth.synthesizeVariants(clipId);
                    if (synths != null && synths.length > 0) {
                        for (int i = 0; i < synths.length; i++) {
                            if (synths[i] != null) {
                                allLoaded.add(synths[i]);
                                loadedVariants.add(synths[i]);
                            }
                        }
                        if (loadedVariants.size > 0) {
                            banks.put(clipId, new ClipBank(toSoundArray(loadedVariants)));
                            loadedClips++;
                            proceduralClips++;
                            continue;
                        }
                    }
                } catch (Exception e) {
                    if (Gdx.app != null) {
                        Gdx.app.error("Audio", "Failed to synthesize procedural sound: " + clipId, e);
                    }
                }
                missing.add(clipId);
                continue;
            }

            for (int i = 0; i < matches.size; i++) {
                String relPath = matches.get(i);
                try {
                    FileHandle handle = Gdx.files.internal(relPath);
                    if (handle.exists()) {
                        Sound s = Gdx.audio.newSound(handle);
                        loadedVariants.add(s);
                        allLoaded.add(s);
                    }
                } catch (Exception e) {
                    if (Gdx.app != null) {
                        Gdx.app.error("Audio", "Failed to load sound: " + relPath, e);
                    }
                }
            }

            if (loadedVariants.size == 0) {
                missing.add(clipId);
                continue;
            }

            banks.put(clipId, new ClipBank(toSoundArray(loadedVariants)));
            loadedClips++;
            if (fromSampled) {
                sampledClips++;
            } else {
                aiFallbacks++;
            }
        }

        if (Gdx.app != null) {
            missing.sort();
            String missingStr = missing.size == 0 ? "none" : missing.toString(", ");
            Gdx.app.log("Audio",
                "Loaded " + loadedClips + "/" + clipIds.size
                    + " clips (" + sampledClips + " sampled, "
                    + aiFallbacks + " AI fallbacks, "
                    + proceduralClips + " procedural, "
                    + missing.size + " missing: " + missingStr + ")");
        }
    }

    private static ObjectSet<String> collectClipIds(SoundConfig config) {
        ObjectSet<String> clipIds = new ObjectSet<>();
        for (SoundConfig.CueDef def : config.cues.values()) {
            if (def == null || def.layers == null) continue;
            for (int i = 0; i < def.layers.size; i++) {
                SoundConfig.LayerDef layer = def.layers.get(i);
                if (layer != null && layer.clip != null && !layer.clip.isEmpty()) {
                    clipIds.add(layer.clip);
                }
            }
        }
        return clipIds;
    }

    private void collectFromAssetsTxt(ObjectSet<String> out) {
        try {
            FileHandle assetsTxt = Gdx.files.internal("assets.txt");
            if (!assetsTxt.exists()) return;
            String content = assetsTxt.readString("UTF-8");
            int len = content.length();
            int start = 0;
            while (start < len) {
                int end = content.indexOf('\n', start);
                if (end < 0) end = len;
                String line = content.substring(start, end).trim();
                if (line.startsWith(SOUNDS_PREFIX)) {
                    out.add(line.replace('\\', '/'));
                }
                start = end + 1;
            }
        } catch (Exception ignored) {
            // assets.txt may not exist in some dev environments
        }
    }

    private void collectFromSoundsDirectory(ObjectSet<String> out) {
        FileHandle root = Gdx.files.internal("sounds");
        if (!root.exists() || !root.isDirectory()) {
            root = Gdx.files.local("assets/sounds");
        }
        if (root.exists() && root.isDirectory()) {
            walkDirectory(root, "sounds", out);
        }
    }

    private void walkDirectory(FileHandle dir, String relPrefix, ObjectSet<String> out) {
        FileHandle[] children = dir.list();
        if (children == null) return;
        for (FileHandle child : children) {
            String name = child.name();
            if (name.startsWith(".")) continue;
            String childRel = relPrefix + "/" + name;
            if (child.isDirectory()) {
                walkDirectory(child, childRel, out);
            } else {
                out.add(childRel);
            }
        }
    }

    private static boolean isUsableAudioFile(String path) {
        String name = extractFileName(path);
        if (name.startsWith(".") || name.equalsIgnoreCase(".DS_Store")) return false;
        String upper = name.toUpperCase();
        for (int i = 0; i < IGNORE_TOKENS.length; i++) {
            if (upper.contains(IGNORE_TOKENS[i])) return false;
        }
        return upper.endsWith(".WAV") || upper.endsWith(".MP3") || upper.endsWith(".OGG");
    }

    private static void collectMatches(Array<String> pool, String prefix, Array<String> out) {
        for (int i = 0; i < pool.size; i++) {
            String path = pool.get(i);
            if (matchesPrefix(extractFileName(path), prefix)) {
                out.add(path);
            }
        }
    }

    private static String extractFileName(String path) {
        int idx = path.lastIndexOf('/');
        return idx >= 0 ? path.substring(idx + 1) : path;
    }

    /**
     * Matches exact {@code <prefix>} or {@code <prefix>_<digits>} after stripping extension.
     */
    static boolean matchesPrefix(String filename, String prefix) {
        int dot = filename.lastIndexOf('.');
        String stem = dot > 0 ? filename.substring(0, dot) : filename;
        if (stem.equalsIgnoreCase(prefix)) {
            return true;
        }
        int pLen = prefix.length();
        if (stem.length() <= pLen + 1) {
            return false;
        }
        if (!stem.regionMatches(true, 0, prefix, 0, pLen)) {
            return false;
        }
        if (stem.charAt(pLen) != '_') {
            return false;
        }
        for (int i = pLen + 1; i < stem.length(); i++) {
            char c = stem.charAt(i);
            if (c < '0' || c > '9') {
                return false;
            }
        }
        return true;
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
