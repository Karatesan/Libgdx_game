package com.karatesan.game.ecs.systems.render;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.FrameBuffer;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.utils.Disposable;
import com.badlogic.gdx.utils.viewport.Viewport;

/**
 * Selective emissive bloom + reactive screen-edge post-processing pipeline.
 * Desktop (LWJGL3) and Android (GLES 2.0/3.0) safe, zero per-frame allocations,
 * and gracefully degrades to direct backbuffer rendering if FBO/shader init fails.
 */
public class PostProcessPipeline implements Disposable {

    private static final String QUAD_VERT =
        "attribute vec4 " + ShaderProgram.POSITION_ATTRIBUTE + ";\n"
        + "attribute vec4 " + ShaderProgram.COLOR_ATTRIBUTE + ";\n"
        + "attribute vec2 " + ShaderProgram.TEXCOORD_ATTRIBUTE + "0;\n"
        + "uniform mat4 u_projTrans;\n"
        + "varying vec4 v_color;\n"
        + "varying vec2 v_texCoords;\n"
        + "void main() {\n"
        + "    v_color = " + ShaderProgram.COLOR_ATTRIBUTE + ";\n"
        + "    v_texCoords = " + ShaderProgram.TEXCOORD_ATTRIBUTE + "0;\n"
        + "    gl_Position = u_projTrans * " + ShaderProgram.POSITION_ATTRIBUTE + ";\n"
        + "}\n";

    private static final String BLUR_FRAG =
        "#ifdef GL_ES\n"
        + "precision mediump float;\n"
        + "#endif\n"
        + "varying vec4 v_color;\n"
        + "varying vec2 v_texCoords;\n"
        + "uniform sampler2D u_texture;\n"
        + "uniform vec2 u_texelStep;\n"
        + "void main() {\n"
        + "    vec3 sum = texture2D(u_texture, v_texCoords).rgb * 0.227027;\n"
        + "    sum += texture2D(u_texture, v_texCoords + u_texelStep * 1.0).rgb * 0.1945946;\n"
        + "    sum += texture2D(u_texture, v_texCoords - u_texelStep * 1.0).rgb * 0.1945946;\n"
        + "    sum += texture2D(u_texture, v_texCoords + u_texelStep * 2.0).rgb * 0.1216216;\n"
        + "    sum += texture2D(u_texture, v_texCoords - u_texelStep * 2.0).rgb * 0.1216216;\n"
        + "    sum += texture2D(u_texture, v_texCoords + u_texelStep * 3.0).rgb * 0.054054;\n"
        + "    sum += texture2D(u_texture, v_texCoords - u_texelStep * 3.0).rgb * 0.054054;\n"
        + "    sum += texture2D(u_texture, v_texCoords + u_texelStep * 4.0).rgb * 0.016216;\n"
        + "    sum += texture2D(u_texture, v_texCoords - u_texelStep * 4.0).rgb * 0.016216;\n"
        + "    gl_FragColor = vec4(sum, 1.0);\n"
        + "}\n";

    private static final String COMPOSITE_FRAG =
        "#ifdef GL_ES\n"
        + "precision mediump float;\n"
        + "#endif\n"
        + "varying vec4 v_color;\n"
        + "varying vec2 v_texCoords;\n"
        + "uniform sampler2D u_texture;\n"
        + "uniform sampler2D u_bloom;\n"
        + "uniform float u_bloomIntensity;\n"
        + "uniform float u_chroma;\n"
        + "uniform float u_damageFlash;\n"
        + "uniform float u_lowHpPulse;\n"
        + "uniform float u_vignetteStrength;\n"
        + "void main() {\n"
        + "    vec2 uv = v_texCoords;\n"
        + "    vec2 centered = uv - vec2(0.5, 0.5);\n"
        + "    float distSq = dot(centered, centered);\n"
        + "    vec3 sceneRgb;\n"
        + "    if (u_chroma > 0.001) {\n"
        + "        vec2 offset = centered * (0.014 * u_chroma * (0.35 + distSq * 2.2));\n"
        + "        float r = texture2D(u_texture, clamp(uv + offset, vec2(0.0), vec2(1.0))).r;\n"
        + "        float g = texture2D(u_texture, uv).g;\n"
        + "        float b = texture2D(u_texture, clamp(uv - offset, vec2(0.0), vec2(1.0))).b;\n"
        + "        sceneRgb = vec3(r, g, b);\n"
        + "    } else {\n"
        + "        sceneRgb = texture2D(u_texture, uv).rgb;\n"
        + "    }\n"
        + "    vec3 bloomRgb = texture2D(u_bloom, uv).rgb;\n"
        + "    vec3 col = sceneRgb + bloomRgb * u_bloomIntensity;\n"
        + "    col = col / (vec3(1.0) + max(vec3(0.0), col - vec3(0.92)) * 0.45);\n"
        + "    float edge = smoothstep(0.18, 0.72, distSq);\n"
        + "    col *= (1.0 - edge * u_vignetteStrength);\n"
        + "    float redEdge = clamp(u_damageFlash * 0.55 + u_lowHpPulse * 0.35, 0.0, 0.75) * smoothstep(0.08, 0.65, distSq);\n"
        + "    col = mix(col, vec3(0.88, 0.10, 0.14), redEdge);\n"
        + "    gl_FragColor = vec4(clamp(col, 0.0, 1.0), 1.0);\n"
        + "}\n";

    private static final float BASE_VIGNETTE_STRENGTH = 0.24f;

    private final Matrix4 screenOrtho = new Matrix4().setToOrtho2D(0f, 0f, 1f, 1f);
    private ShaderProgram blurShader;
    private ShaderProgram compositeShader;
    private FrameBuffer sceneFbo;
    private FrameBuffer emissiveFbo;
    private FrameBuffer blurPingFbo;
    private FrameBuffer blurPongFbo;

    private int cachedW = 0;
    private int cachedH = 0;
    private int blurW = 1;
    private int blurH = 1;
    private boolean initialized = false;
    private boolean enabled = true;
    private boolean fbosReady = false;

    private void ensureShaders() {
        if (initialized) return;
        initialized = true;
        try {
            blurShader = compileShader("blur", QUAD_VERT, BLUR_FRAG);
            compositeShader = compileShader("composite", QUAD_VERT, COMPOSITE_FRAG);
            if (blurShader == null || compositeShader == null) {
                enabled = false;
            }
        } catch (Exception e) {
            Gdx.app.error("PostProcessPipeline", "Shader initialization failed; disabling post-FX", e);
            enabled = false;
        }
    }

    private ShaderProgram compileShader(String name, String vert, String frag) {
        ShaderProgram shader = new ShaderProgram(vert, frag);
        if (!shader.isCompiled()) {
            Gdx.app.error("PostProcessPipeline", name + " shader failed: " + shader.getLog());
            shader.dispose();
            return null;
        }
        return shader;
    }

    public void resize(int screenW, int screenH) {
        ensureSize(screenW, screenH);
    }

    public void ensureSize(int screenW, int screenH) {
        if (!enabled) return;
        if (screenW <= 0 || screenH <= 0) return;
        ensureShaders();
        if (!enabled) return;
        if (fbosReady && cachedW == screenW && cachedH == screenH) return;

        disposeFbos();
        try {
            int halfW = Math.max(1, screenW / 2);
            int halfH = Math.max(1, screenH / 2);
            blurW = Math.max(1, screenW / 4);
            blurH = Math.max(1, screenH / 4);

            sceneFbo = createFbo(screenW, screenH);
            emissiveFbo = createFbo(halfW, halfH);
            blurPingFbo = createFbo(blurW, blurH);
            blurPongFbo = createFbo(blurW, blurH);

            cachedW = screenW;
            cachedH = screenH;
            fbosReady = true;
        } catch (Exception e) {
            Gdx.app.error("PostProcessPipeline", "FBO allocation failed; disabling post-FX", e);
            disposeFbos();
            enabled = false;
        }
    }

    private FrameBuffer createFbo(int width, int height) {
        FrameBuffer fbo = new FrameBuffer(Pixmap.Format.RGBA8888, width, height, false);
        Texture tex = fbo.getColorBufferTexture();
        tex.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        tex.setWrap(Texture.TextureWrap.ClampToEdge, Texture.TextureWrap.ClampToEdge);
        return fbo;
    }

    public boolean isReady() {
        return enabled && fbosReady && blurShader != null && compositeShader != null;
    }

    public void beginScene() {
        sceneFbo.begin();
        Gdx.gl.glClearColor(0.1f, 0.1f, 0.1f, 1f);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);
    }

    public void endScene() {
        sceneFbo.end();
    }

    public void beginEmissive() {
        emissiveFbo.begin();
        Gdx.gl.glClearColor(0f, 0f, 0f, 0f);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);
    }

    public void endEmissive() {
        emissiveFbo.end();
    }

    public void renderBlurAndComposite(SpriteBatch batch, Viewport viewport,
                                       float bloomIntensity, float chroma,
                                       float damageFlash, float lowHpPulse) {
        if (!isReady()) return;

        float invBlurW = 1f / blurW;
        float invBlurH = 1f / blurH;

        // Blur passes (quarter-res separable 9-tap Gaussian, ping-pong x2)
        batch.disableBlending();
        batch.setProjectionMatrix(screenOrtho);
        batch.setShader(blurShader);
        batch.setColor(1f, 1f, 1f, 1f);

        runBlurPass(batch, emissiveFbo.getColorBufferTexture(), blurPingFbo, 1.15f * invBlurW, 0f);
        runBlurPass(batch, blurPingFbo.getColorBufferTexture(), blurPongFbo, 0f, 1.15f * invBlurH);
        runBlurPass(batch, blurPongFbo.getColorBufferTexture(), blurPingFbo, 2.2f * invBlurW, 0f);
        runBlurPass(batch, blurPingFbo.getColorBufferTexture(), blurPongFbo, 0f, 2.2f * invBlurH);

        // Composite to default backbuffer with exact FitViewport alignment
        if (viewport != null) {
            viewport.apply();
        }
        batch.setProjectionMatrix(screenOrtho);
        batch.setShader(compositeShader);
        batch.begin();
        compositeShader.setUniformi("u_bloom", 1);
        compositeShader.setUniformf("u_bloomIntensity", bloomIntensity);
        compositeShader.setUniformf("u_chroma", chroma);
        compositeShader.setUniformf("u_damageFlash", damageFlash);
        compositeShader.setUniformf("u_lowHpPulse", lowHpPulse);
        compositeShader.setUniformf("u_vignetteStrength", BASE_VIGNETTE_STRENGTH);

        blurPongFbo.getColorBufferTexture().bind(1);
        Gdx.gl.glActiveTexture(GL20.GL_TEXTURE0);
        // 9-arg draw preserves FBO bottom-up UV orientation (5-arg flips vertically)
        batch.draw(sceneFbo.getColorBufferTexture(), 0f, 0f, 1f, 1f, 0f, 0f, 1f, 1f);
        batch.end();

        batch.setShader(null);
        batch.enableBlending();
        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        Gdx.gl.glActiveTexture(GL20.GL_TEXTURE0);
    }

    private void runBlurPass(SpriteBatch batch, Texture source, FrameBuffer target, float stepX, float stepY) {
        target.begin();
        Gdx.gl.glClearColor(0f, 0f, 0f, 0f);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);
        batch.begin();
        blurShader.setUniformf("u_texelStep", stepX, stepY);
        batch.draw(source, 0f, 0f, 1f, 1f, 0f, 0f, 1f, 1f);
        batch.end();
        target.end();
    }

    private void disposeFbos() {
        fbosReady = false;
        cachedW = 0;
        cachedH = 0;
        if (sceneFbo != null) {
            sceneFbo.dispose();
            sceneFbo = null;
        }
        if (emissiveFbo != null) {
            emissiveFbo.dispose();
            emissiveFbo = null;
        }
        if (blurPingFbo != null) {
            blurPingFbo.dispose();
            blurPingFbo = null;
        }
        if (blurPongFbo != null) {
            blurPongFbo.dispose();
            blurPongFbo = null;
        }
    }

    @Override
    public void dispose() {
        disposeFbos();
        if (blurShader != null) {
            blurShader.dispose();
            blurShader = null;
        }
        if (compositeShader != null) {
            compositeShader.dispose();
            compositeShader = null;
        }
    }
}
