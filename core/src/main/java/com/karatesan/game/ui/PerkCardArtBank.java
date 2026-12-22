package com.karatesan.game.ui;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.utils.Disposable;
import com.badlogic.gdx.utils.ObjectMap;
import com.badlogic.gdx.utils.ObjectSet;

/**
 * Lazy cache for optional perk card artwork placed at {@code assets/sprites/perks/<perk_id>.png}.
 * Missing textures are memoized so disk lookups run at most once per perk ID.
 */
public class PerkCardArtBank implements Disposable {

    private static final String ART_DIR = "sprites/perks/";

    private final ObjectMap<String, Texture> textures = new ObjectMap<>();
    private final ObjectMap<String, TextureRegion> regions = new ObjectMap<>();
    private final ObjectSet<String> missingIds = new ObjectSet<>();

    public TextureRegion getArt(String perkId) {
        if (perkId == null || perkId.isEmpty() || missingIds.contains(perkId)) {
            return null;
        }
        TextureRegion cached = regions.get(perkId);
        if (cached != null) {
            return cached;
        }
        FileHandle file = Gdx.files.internal(ART_DIR + perkId + ".png");
        if (!file.exists()) {
            missingIds.add(perkId);
            return null;
        }
        try {
            Texture texture = new Texture(file);
            texture.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
            TextureRegion region = new TextureRegion(texture);
            textures.put(perkId, texture);
            regions.put(perkId, region);
            return region;
        } catch (RuntimeException ex) {
            missingIds.add(perkId);
            return null;
        }
    }

    @Override
    public void dispose() {
        for (Texture texture : textures.values()) {
            if (texture != null) {
                texture.dispose();
            }
        }
        textures.clear();
        regions.clear();
        missingIds.clear();
    }
}
