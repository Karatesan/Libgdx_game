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
 * {@link com.badlogic.gdx.ApplicationListener} implementation shared by all platforms.
 */
public class Main extends Game {

    SpriteBatch spriteBatch;
    TextureRegion textureRegion;
    ShapeDrawer shapeDrawer;

    public BitmapFont uiFont;
    public BitmapFont cardTitleFont;
    public BitmapFont cardBodyFont;
    public BitmapFont cardSmallFont;
    public Texture floorTexture;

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

        //Ground
        floorTexture = new Texture(Gdx.files.internal("ui/Floor.jpg"));
        floorTexture.setWrap(Texture.TextureWrap.Repeat, Texture.TextureWrap.Repeat);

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

        // Card fonts rendered at 1:1 native scale for crisp legibility
        FreeTypeFontGenerator.FreeTypeFontParameter titleParam = new FreeTypeFontGenerator.FreeTypeFontParameter();
        titleParam.size = 20;
        titleParam.color = Color.WHITE;
        titleParam.borderWidth = 0f;
        titleParam.shadowOffsetX = 1;
        titleParam.shadowOffsetY = 1;
        titleParam.shadowColor = new Color(0f, 0f, 0f, 0.75f);
        this.cardTitleFont = generator.generateFont(titleParam);
        this.cardTitleFont.getRegion().getTexture().setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);

        FreeTypeFontGenerator.FreeTypeFontParameter bodyParam = new FreeTypeFontGenerator.FreeTypeFontParameter();
        bodyParam.size = 14;
        bodyParam.color = Color.WHITE;
        bodyParam.borderWidth = 0f;
        bodyParam.shadowOffsetX = 1;
        bodyParam.shadowOffsetY = 1;
        bodyParam.shadowColor = new Color(0f, 0f, 0f, 0.55f);
        this.cardBodyFont = generator.generateFont(bodyParam);
        this.cardBodyFont.getRegion().getTexture().setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        this.cardBodyFont.getData().markupEnabled = true;

        FreeTypeFontGenerator.FreeTypeFontParameter smallParam = new FreeTypeFontGenerator.FreeTypeFontParameter();
        smallParam.size = 12;
        smallParam.color = Color.WHITE;
        smallParam.borderWidth = 0f;
        this.cardSmallFont = generator.generateFont(smallParam);
        this.cardSmallFont.getRegion().getTexture().setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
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
        floorTexture.dispose();
    }
}
