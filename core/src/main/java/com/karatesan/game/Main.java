package com.karatesan.game;

import com.badlogic.gdx.Game;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.g2d.freetype.FreeTypeFontGenerator;
import space.earlygrey.shapedrawer.ShapeDrawer;

/**
 * Desktop {@link com.badlogic.gdx.ApplicationListener} entry point.
 */
public class Main extends Game {

    SpriteBatch spriteBatch;
    TextureRegion textureRegion;
    ShapeDrawer shapeDrawer;

    public BitmapFont uiFont;
    public BitmapFont cardTitleFont;
    public BitmapFont cardBodyFont;
    public BitmapFont cardSmallFont;

    @Override
    public void create() {
        this.spriteBatch = new SpriteBatch();

        Pixmap pixmap = new Pixmap(1, 1, Pixmap.Format.RGBA8888);
        pixmap.setColor(Color.WHITE);
        pixmap.drawPixel(0, 0);

        Texture texture = new Texture(pixmap);
        this.textureRegion = new TextureRegion(texture);
        pixmap.dispose();
        this.shapeDrawer = new ShapeDrawer(spriteBatch, textureRegion);

        //Font
        FreeTypeFontGenerator generator = new FreeTypeFontGenerator(Gdx.files.internal("ui/Font.ttf"));

        // 2. Set the parameters (Size, Color, etc.)
        FreeTypeFontGenerator.FreeTypeFontParameter parameter = new FreeTypeFontGenerator.FreeTypeFontParameter();
        parameter.size = 48; // 24 pixels tall
        parameter.color = Color.WHITE;
        parameter.borderWidth = 2f; // A nice black outline makes text readable on any background!
        parameter.borderColor = Color.BLACK;

        // 3. Generate the font and dispose of the generator (saves RAM)
        this.uiFont = generator.generateFont(parameter);

        this.uiFont.getRegion().getTexture().setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);

        // Supersample card fonts on HiDPI (e.g. macOS Retina) while preserving logical layout size
        float fontScale = Math.max(1f, Math.min(2f, Gdx.graphics.getBackBufferScale()));

        // Card fonts rendered at 1:1 physical pixel density for crisp legibility
        FreeTypeFontGenerator.FreeTypeFontParameter titleParam = new FreeTypeFontGenerator.FreeTypeFontParameter();
        titleParam.size = Math.round(20 * fontScale);
        titleParam.color = Color.WHITE;
        titleParam.borderWidth = 0f;
        titleParam.shadowOffsetX = Math.round(1 * fontScale);
        titleParam.shadowOffsetY = Math.round(1 * fontScale);
        titleParam.shadowColor = new Color(0f, 0f, 0f, 0.75f);
        this.cardTitleFont = generator.generateFont(titleParam);
        this.cardTitleFont.getRegion().getTexture().setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        this.cardTitleFont.getData().setScale(1f / fontScale);

        FreeTypeFontGenerator.FreeTypeFontParameter bodyParam = new FreeTypeFontGenerator.FreeTypeFontParameter();
        bodyParam.size = Math.round(14 * fontScale);
        bodyParam.color = Color.WHITE;
        bodyParam.borderWidth = 0f;
        bodyParam.shadowOffsetX = Math.round(1 * fontScale);
        bodyParam.shadowOffsetY = Math.round(1 * fontScale);
        bodyParam.shadowColor = new Color(0f, 0f, 0f, 0.55f);
        this.cardBodyFont = generator.generateFont(bodyParam);
        this.cardBodyFont.getRegion().getTexture().setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        this.cardBodyFont.getData().setScale(1f / fontScale);
        this.cardBodyFont.getData().markupEnabled = true;

        FreeTypeFontGenerator.FreeTypeFontParameter smallParam = new FreeTypeFontGenerator.FreeTypeFontParameter();
        smallParam.size = Math.round(12 * fontScale);
        smallParam.color = Color.WHITE;
        smallParam.borderWidth = 0f;
        this.cardSmallFont = generator.generateFont(smallParam);
        this.cardSmallFont.getRegion().getTexture().setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        this.cardSmallFont.getData().setScale(1f / fontScale);
        this.cardSmallFont.getData().markupEnabled = true;

        generator.dispose();

        setScreen(new FirstScreen(this));
    }

    @Override
    public void dispose() {
        super.dispose();
        if (screen != null) screen.dispose();
        spriteBatch.dispose();
        textureRegion.getTexture().dispose();
        uiFont.dispose();
        cardTitleFont.dispose();
        cardBodyFont.dispose();
        cardSmallFont.dispose();
    }
}
