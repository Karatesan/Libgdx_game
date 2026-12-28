package com.karatesan.game.audio;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.audio.Sound;
import com.badlogic.gdx.files.FileHandle;

import java.io.ByteArrayInputStream;
import java.io.InputStream;

/**
 * Desktop-only startup PCM synthesizer that bakes procedural steampunk/sci-fi clips into standard
 * LibGDX {@link Sound} objects via in-memory WAV buffers (zero disk I/O, zero runtime GC).
 */
public final class ProceduralSoundSynth {

    static final int SAMPLE_RATE = 44100;
    static final float TWO_PI = (float) (Math.PI * 2.0);
    static final float INV_SR = 1f / SAMPLE_RATE;
    private static final int END_FADE_SAMPLES = (int) (SAMPLE_RATE * 0.0025f);

    private ProceduralSoundSynth() {}

    public static Sound synthesize(String clipId) {
        Sound[] variants = synthesizeVariants(clipId);
        return (variants != null && variants.length > 0) ? variants[0] : null;
    }

    public static Sound[] synthesizeVariants(String clipId) {
        if (clipId == null || Gdx.audio == null) return null;
        float[][] buffers = switch (clipId) {
            case "proc_chaos_singularity" -> single(synthSingularityOpen());
            case "proc_chaos_collapse" -> single(synthSingularityCollapse());
            case "proc_chaos_rift" -> single(synthChronoRiftOpen());
            case "proc_chaos_warp" -> single(synthWarpChargePing());
            case "proc_chaos_paradox" -> single(synthParadoxDetonation());
            case "proc_seeker_launch" -> variants(4, 0x2468ACE1, 0.85f, ProceduralSoundSynth::synthSeekerLaunch);
            case "proc_seeker_midflight" -> variants(4, 0x3579BDF1, 0.78f, ProceduralSoundSynth::synthSeekerMidflight);
            case "proc_seeker_hit" -> variants(4, 0x71E2D3C4, 0.88f, ProceduralSoundSynth::synthSeekerHit);
            case "proc_seeker_dud" -> variants(3, 0x51A2B3C4, 0.80f, ProceduralSoundSynth::synthSeekerDud);
            case "proc_shotgun_sweetener" -> variants(4, 0x62B3C4D5, 0.88f, ProceduralSoundSynth::synthShotgunSweetener);
            case "proc_minigun_sweetener" -> variants(4, 0x13579BDF, 0.88f, ProceduralSoundSynth::synthMinigunSweetener);
            case "proc_hit_sweetener" -> variants(4, 0x482693A5, 0.86f, ProceduralSoundSynth::synthHitSweetener);
            default -> ProceduralPerkSynths.synthesizeBuffers(clipId);
        };
        if (buffers == null || buffers.length == 0) return null;

        Sound[] sounds = new Sound[buffers.length];
        for (int i = 0; i < buffers.length; i++) {
            byte[] wav = encodeWav16Mono(buffers[i]);
            sounds[i] = Gdx.audio.newSound(new InMemoryWavHandle(clipId + "_" + i + ".wav", wav));
        }
        return sounds;
    }

    /** Deep dark gravity suction sweep (340 ms). */
    private static float[] synthSingularityOpen() {
        int n = samples(0.34f);
        float[] out = new float[n];
        float phase = 0f, modPhase = 0f, lp = 0f;
        Rng rng = new Rng(0x1A2B3C4D);

        for (int i = 0; i < n; i++) {
            float t = (float) i / n;
            float env = smoothAR(t, 0.10f, 0.35f);
            phase += omega(140f * powf(0.32f, t));
            modPhase += omega(52f + 26f * (1f - t));

            float sub = sinf(phase + 0.65f * sinf(modPhase));
            float fifth = 0.25f * sinf(phase * 1.5f);
            lp += (0.03f + 0.10f * (1f - t)) * (rng.nextNoise() - lp);

            out[i] = softClip((sub * 0.72f + fifth + lp * 0.55f) * env * 0.95f);
        }
        return out;
    }

    /** Short reverse-suck (75 ms) into punchy sub-bass implosion drop (340 ms total). */
    private static float[] synthSingularityCollapse() {
        int n = samples(0.34f);
        int suckSamples = samples(0.075f);
        float[] out = new float[n];
        float phase = 0f, shPhase = 0f, lp = 0f;
        Rng rng = new Rng(0x55AA1234);

        for (int i = 0; i < n; i++) {
            float white = rng.nextNoise();
            if (i < suckSamples) {
                float u = (float) i / suckSamples;
                // Taper the final 8% of the suck to avoid a step-discontinuity click into the drop
                float tail = Math.min(1f, (1f - u) / 0.08f);
                float env = u * u * 0.55f * tail;
                phase += omega(65f + 175f * u * u);
                lp += (0.04f + 0.14f * u) * (white - lp);
                out[i] = softClip((sinf(phase) * 0.55f + lp * 0.65f) * env);
            } else {
                float u = (float) (i - suckSamples) / (n - suckSamples);
                float env = smoothAR(u, 0.015f, 0.85f) * expf(-3.4f * u);
                phase += omega(180f * powf(0.20f, Math.min(1f, u * 1.45f)));
                shPhase += omega(420f - 160f * u);

                float body = sinf(phase);
                float crunch = sinf(shPhase) * expf(-9.0f * u) * 0.35f;
                lp += (0.28f * (1f - u) + 0.02f) * (white - lp);
                out[i] = softClip((body * 1.15f + crunch + lp * 0.50f) * env * 1.15f);
            }
        }
        return out;
    }

    /** Crystalline descending harmonic chord for Chrono Rift (360 ms). */
    private static float[] synthChronoRiftOpen() {
        int n = samples(0.36f);
        float[] out = new float[n];
        float p1 = 0f, p2 = 0f, p3 = 0f, mod = 0f;

        for (int i = 0; i < n; i++) {
            float t = (float) i / n;
            float env = smoothAR(t, 0.06f, 0.65f) * expf(-2.1f * t);
            float bend = 1.0f - 0.14f * t;

            p1 += omega(440f * bend);
            p2 += omega(660f * bend);
            p3 += omega(990f * bend);
            mod += omega(880f * bend);

            float fm = 0.45f * (1f - t) * sinf(mod);
            float tone = 0.48f * sinf(p1 + fm) + 0.32f * sinf(p2) + 0.20f * sinf(p3 + fm * 0.5f);
            out[i] = softClip(tone * env * 0.85f);
        }
        return out;
    }

    /** Snappy prism upward chirp when a player bullet gets Warp-Charged (130 ms). */
    private static float[] synthWarpChargePing() {
        int n = samples(0.13f);
        float[] out = new float[n];
        float p1 = 0f, p2 = 0f;

        for (int i = 0; i < n; i++) {
            float t = (float) i / n;
            float env = smoothAR(t, 0.05f, 0.70f) * expf(-5.0f * t);
            float f = 680f * powf(2.05f, t);
            p1 += omega(f);
            p2 += omega(f * 1.5f);
            out[i] = softClip((0.65f * sinf(p1) + 0.30f * sinf(p2)) * env * 0.75f);
        }
        return out;
    }

    /** Rising 210 ms spacetime convergence build-up into deep Paradox bass drop + echo (620 ms). */
    private static float[] synthParadoxDetonation() {
        int n = samples(0.62f);
        int dropIdx = samples(0.21f);
        int echoIdx = samples(0.39f);
        float[] out = new float[n];
        float phase = 0f, hiPhase = 0f, modPhase = 0f, echoPhase = 0f, lp = 0f;
        Rng rng = new Rng(0x77119933);

        for (int i = 0; i < n; i++) {
            float white = rng.nextNoise();
            float sample;
            if (i < dropIdx) {
                float u = (float) i / dropIdx;
                float env = smoothAR(u, 0.08f, 0.04f) * (0.25f + 0.75f * u * u);
                float f = 95f * powf(4.2f, u);
                phase += omega(f);
                hiPhase += omega(f * 1.505f);
                lp += (0.04f + 0.22f * u) * (white - lp);
                sample = (sinf(phase) * 0.50f + sinf(hiPhase) * 0.30f + lp * 0.45f) * env * 0.78f;
            } else {
                float u = (float) (i - dropIdx) / (n - dropIdx);
                float env = smoothAR(u, 0.01f, 0.60f) * expf(-3.2f * u);
                phase += omega(195f * powf(0.15f, Math.min(1f, u * 1.3f)));
                hiPhase += omega(540f * (1f - 0.55f * u));
                modPhase += omega(128f * (1f - 0.3f * u));

                float sub = sinf(phase) * 1.25f;
                float ring = sinf(hiPhase) * sinf(modPhase) * 0.48f * expf(-4.5f * u);
                lp += (0.30f * (1f - u) + 0.02f) * (white - lp);
                sample = (sub + ring + lp * 0.55f) * env;

                if (i >= echoIdx) {
                    float eu = (float) (i - echoIdx) / (n - echoIdx);
                    float eEnv = smoothAR(eu, 0.02f, 0.75f) * expf(-4.5f * eu);
                    echoPhase += omega(150f * powf(0.28f, eu));
                    sample += sinf(echoPhase) * eEnv * 0.65f;
                }
            }
            out[i] = softClip(sample);
        }
        return out;
    }

    /** Tight pneumatic brass-tube thoomp + crisp latch pop + short air puff (95–112 ms). */
    /** Crisp pneumatic brass rotary-tube THUK-pfh: breech snap + brief knock + air burst (75–92 ms). */
    private static float[] synthSeekerLaunch(Rng rng) {
        int n = samples(rng.range(0.075f, 0.092f));
        float thumpStart = rng.range(115f, 132f);
        float thumpRatio = rng.range(46f, 54f) / thumpStart;
        float knock1 = rng.range(360f, 410f);
        float knock2 = rng.range(690f, 760f);
        float snapHz = rng.range(2400f, 2900f);
        float puffStart = rng.range(1080f, 1260f);
        float puffEnd = rng.range(390f, 470f);

        float[] buf = new float[n];
        float thumpP = 0f, k1 = 0f, k2 = 0f, pink = 0f;
        Svf hp = new Svf(), bp = new Svf();

        for (int i = 0; i < n; i++) {
            float sec = i * INV_SR;
            float t = (float) i / n;
            float white = rng.nextNoise();
            pink = 0.72f * pink + 0.28f * white;

            float snap = 0f;
            if (sec < 0.006f) {
                float su = 1f - sec / 0.006f;
                snap = hp.high(white, snapHz, 0.55f) * su * su * 0.85f;
            }

            float knock = 0f;
            if (sec < 0.022f) {
                k1 += omega(knock1);
                k2 += omega(knock2);
                knock = (0.55f * sinf(k1) + 0.30f * sinf(k2)) * expf(-28f * t) * Math.min(1f, sec / 0.001f) * 0.60f;
            }

            float thump = 0f;
            if (sec < 0.032f) {
                thumpP += omega(thumpStart * powf(thumpRatio, Math.min(1f, sec / 0.025f)));
                thump = sinf(thumpP) * expf(-14f * t) * Math.min(1f, sec / 0.0015f) * 0.92f;
            }

            float puffHz = puffStart + (puffEnd - puffStart) * t;
            float puff = bp.band(pink * 1.45f, puffHz, 0.52f) * smoothAR(t, 0.05f, 0.62f) * expf(-6.5f * t) * 0.95f;

            buf[i] = softClip(snap + knock + thump + puff);
        }
        return buf;
    }

    /** Subtle dry cordite booster kshh-fwoosh (dual-band noise, zero whistle, 110–130 ms). */
    private static float[] synthSeekerMidflight(Rng rng) {
        int n = samples(rng.range(0.110f, 0.130f));
        float snapHz = rng.range(2600f, 3100f);
        float lowStart = rng.range(350f, 415f);
        float lowPeak = rng.range(640f, 730f);
        float lowEnd = rng.range(410f, 480f);
        float hiStart = rng.range(1600f, 1850f);
        float hiPeak = rng.range(2700f, 3100f);
        float hiEnd = rng.range(1480f, 1740f);

        float[] buf = new float[n];
        float pink = 0f;
        Svf hp = new Svf(), lowBp = new Svf(), hiBp = new Svf();

        for (int i = 0; i < n; i++) {
            float sec = i * INV_SR;
            float t = (float) i / n;
            float white = rng.nextNoise();
            pink = 0.70f * pink + 0.30f * white;

            float snap = 0f;
            if (sec < 0.008f) {
                float su = 1f - sec / 0.008f;
                snap = hp.high(white, snapHz, 0.55f) * su * su * 0.36f;
            }

            float u = (t < 0.34f) ? (t / 0.34f) : ((t - 0.34f) / 0.66f);
            float lowFc = (t < 0.34f) ? (lowStart + (lowPeak - lowStart) * u) : (lowPeak + (lowEnd - lowPeak) * u);
            float hiFc = (t < 0.34f) ? (hiStart + (hiPeak - hiStart) * u) : (hiPeak + (hiEnd - hiPeak) * u);

            float env = smoothAR(t, 0.16f, 0.58f) * expf(-2.1f * t);
            float thrust = lowBp.band(pink * 1.4f, lowFc, 0.55f) * env * 0.85f;
            float fizz = hiBp.band(white, hiFc, 0.50f) * env * 0.48f;
            float grit = (rng.range(0f, 1f) < 0.022f * env) ? white * 0.42f : 0f;

            buf[i] = softClip(snap + thrust + fizz + grit);
        }
        return buf;
    }

    /** Snappy gritty miniature black-powder KRAK-thump (noise crack + fast punch + debris, 135–165 ms). */
    private static float[] synthSeekerHit(Rng rng) {
        int n = samples(rng.range(0.135f, 0.165f));
        float crackHz = rng.range(1500f, 1900f);
        float punchStart = rng.range(108f, 126f);
        float punchRatio = rng.range(36f, 44f) / punchStart;
        float tailStart = rng.range(640f, 740f);
        float tailRatio = rng.range(185f, 235f) / tailStart;

        float[] buf = new float[n];
        float punchP = 0f, pink = 0f;
        Svf hp = new Svf(), midBp = new Svf(), tailBp = new Svf();

        for (int i = 0; i < n; i++) {
            float sec = i * INV_SR;
            float t = (float) i / n;
            float white = rng.nextNoise();
            pink = 0.74f * pink + 0.26f * white;

            float crack = 0f;
            if (sec < 0.014f) {
                float cu = 1f - sec / 0.014f;
                crack = (hp.high(white, crackHz, 0.50f) * 0.90f
                    + midBp.band(white, 850f, 0.52f) * 0.65f) * cu * cu;
            }

            punchP += omega(punchStart * powf(punchRatio, Math.min(1f, t * 1.8f)));
            float punch = sinf(punchP) * Math.min(1f, sec / 0.0015f) * expf(-9.5f * t) * 1.15f;

            float tail = tailBp.band(pink * 1.55f, tailStart * powf(tailRatio, t), 0.52f) * expf(-5.8f * t) * 1.05f;
            float grit = (rng.range(0f, 1f) < 0.028f * expf(-4.5f * t)) ? white * 0.45f : 0f;

            buf[i] = softClip(crack + punch + tail + grit);
        }
        return buf;
    }

    /** Dry metallic canister tink-thud for unarmed dud hits (65–82 ms). */
    private static float[] synthSeekerDud(Rng rng) {
        int n = samples(rng.range(0.065f, 0.082f));
        float f1 = rng.range(620f, 680f);
        float f2 = rng.range(1180f, 1280f);
        float f3 = rng.range(1950f, 2150f);
        float puffHz = rng.range(1480f, 1740f);

        float[] buf = new float[n];
        float p1 = 0f, p2 = 0f, p3 = 0f, thudP = 0f, lp = 0f;
        Svf bp = new Svf();

        for (int i = 0; i < n; i++) {
            float sec = i * INV_SR;
            float t = (float) i / n;
            float white = rng.nextNoise();
            lp += 0.14f * (white - lp);

            float thud = 0f;
            if (sec < 0.015f) {
                float tu = sec / 0.015f;
                thudP += omega(145f - 50f * tu);
                thud = (sinf(thudP) * 0.65f + lp * 0.60f) * (1f - tu) * 0.72f;
            }

            p1 += omega(f1);
            p2 += omega(f2);
            p3 += omega(f3);
            float att = Math.min(1f, sec / 0.0012f);
            float clack = (0.48f * sinf(p1) * expf(-24f * t)
                + 0.34f * sinf(p2) * expf(-28f * t)
                + 0.22f * sinf(p3) * expf(-30f * t)) * att * 0.85f;

            float puff = bp.band(white, puffHz, 0.55f) * smoothAR(t, 0.08f, 0.65f) * expf(-7.5f * t) * 0.15f;
            buf[i] = softClip(thud + clack + puff);
        }
        return buf;
    }

    /** Varied black-powder air-crack + tight chest-thump punch sweetener (105–125 ms). */
    private static float[] synthShotgunSweetener(Rng rng) {
        int n = samples(rng.range(0.105f, 0.125f));
        float fStart = rng.range(145f, 178f);
        float fRatio = rng.range(48f, 58f) / fStart;
        float crackF = rng.range(1750f, 2550f);
        float tailF = rng.range(620f, 940f);

        float[] buf = new float[n];
        float phase = 0f;
        Svf hp = new Svf(), bp = new Svf();

        for (int i = 0; i < n; i++) {
            float sec = i * INV_SR;
            float t = (float) i / n;
            float white = rng.nextNoise();

            float crack = 0f;
            if (sec < 0.026f) {
                float cu = 1f - sec / 0.026f;
                crack = hp.high(white, crackF, 0.50f) * cu * cu * 0.85f;
            }

            phase += omega(fStart * powf(fRatio, Math.min(1f, t * 1.6f)));
            float punch = sinf(phase) * smoothAR(t, 0.02f, 0.55f) * expf(-5.0f * t) * 0.90f;
            float tail = bp.band(white, tailF * (1f - 0.45f * t), 0.60f) * expf(-6.2f * t) * 0.52f;

            buf[i] = softClip(crack + punch + tail);
        }
        return buf;
    }

    /** Brass rotary ratchet click + crisp mechanical chamber pop (55–68 ms). */
    private static float[] synthMinigunSweetener(Rng rng) {
        int n = samples(rng.range(0.055f, 0.068f));
        float m1 = rng.range(1480f, 1740f);
        float m2 = rng.range(2720f, 3120f);
        float m3 = rng.range(4150f, 4680f);
        float popStart = rng.range(205f, 245f);
        float popRatio = 95f / popStart;

        float[] buf = new float[n];
        float p1 = 0f, p2 = 0f, p3 = 0f, popPhase = 0f;
        Svf bp = new Svf();

        for (int i = 0; i < n; i++) {
            float sec = i * INV_SR;
            float t = (float) i / n;
            float white = rng.nextNoise();

            float click = 0f;
            if (sec < 0.016f) {
                p1 += omega(m1);
                p2 += omega(m2);
                p3 += omega(m3);
                float env = Math.min(1f, sec / 0.001f) * expf(-9.0f * (sec / 0.016f));
                click = (0.48f * sinf(p1) + 0.32f * sinf(p2) + 0.22f * sinf(p3)) * env * 0.85f;
            }

            popPhase += omega(popStart * powf(popRatio, Math.min(1f, t * 1.4f)));
            float pop = sinf(popPhase) * expf(-7.5f * t) * 0.72f;
            float mechNoise = bp.band(white, 1800f - 850f * t, 0.55f) * expf(-10.0f * t) * 0.36f;

            buf[i] = softClip(click + pop + mechNoise);
        }
        return buf;
    }

    /** Dull iron/flesh impact micro-transient sweetener (48–60 ms). */
    private static float[] synthHitSweetener(Rng rng) {
        int n = samples(rng.range(0.048f, 0.060f));
        float bpFreq = rng.range(320f, 880f);
        float thudF = rng.range(125f, 185f);
        float clickF = rng.range(1250f, 2100f);

        float[] buf = new float[n];
        float thudPhase = 0f, clickPhase = 0f;
        Svf bp = new Svf();

        for (int i = 0; i < n; i++) {
            float sec = i * INV_SR;
            float t = (float) i / n;
            float white = rng.nextNoise();

            float body = bp.band(white, bpFreq * (1f - 0.35f * t), 0.45f) * smoothAR(t, 0.04f, 0.65f) * expf(-6.5f * t) * 0.85f;
            thudPhase += omega(thudF * (1f - 0.45f * t));
            float thud = sinf(thudPhase) * expf(-8.0f * t) * 0.55f;

            float click = 0f;
            if (sec < 0.008f) {
                clickPhase += omega(clickF);
                click = sinf(clickPhase) * (1f - sec / 0.008f) * 0.35f;
            }

            buf[i] = softClip(body + thud + click);
        }
        return buf;
    }

    @FunctionalInterface
    interface VariantGenerator {
        float[] generate(Rng rng);
    }

    static float[][] single(float[] buf) {
        applyEndFade(buf);
        return new float[][]{buf};
    }

    /** Returns a DC-free, normalized single loop buffer without end-fade (caller crossfades the seam). */
    static float[][] loopSingle(float[] buf, float targetPeak) {
        removeDcOffset(buf);
        normalizePeak(buf, targetPeak);
        return new float[][]{buf};
    }

    static void removeDcOffset(float[] buf) {
        if (buf.length == 0) return;
        double sum = 0.0;
        for (float s : buf) sum += s;
        float mean = (float) (sum / buf.length);
        if (Math.abs(mean) > 1e-5f) {
            for (int i = 0; i < buf.length; i++) buf[i] -= mean;
        }
    }

    static float[][] variants(int count, int seedBase, float targetPeak, VariantGenerator gen) {
        float[][] out = new float[count][];
        for (int v = 0; v < count; v++) {
            float[] buf = gen.generate(new Rng(mixSeed(seedBase + v * 0x9E3779B9)));
            removeDcOffset(buf);
            applyEndFade(buf);
            normalizePeak(buf, targetPeak);
            out[v] = buf;
        }
        return out;
    }

    /** Chamberlin state-variable filter with safe Nyquist/damping clamping at 44.1 kHz. */
    static final class Svf {
        private float low;
        private float band;

        float high(float in, float cutoffHz, float damp) {
            float f = svfCoeff(cutoffHz);
            low += f * band;
            float hi = in - low - damp * band;
            band += f * hi;
            return hi;
        }

        float band(float in, float cutoffHz, float damp) {
            high(in, cutoffHz, damp);
            return band;
        }
    }

    /** Deterministic xorshift32 PRNG using upper bits and a zero-state guard. */
    static final class Rng {
        private int state;

        Rng(int seed) {
            this.state = (seed == 0) ? 0x6D2B79F5 : seed;
        }

        private int nextInt() {
            int x = state;
            x ^= (x << 13);
            x ^= (x >>> 17);
            x ^= (x << 5);
            state = (x == 0) ? 0x6D2B79F5 : x;
            return state;
        }

        float nextNoise() {
            return (nextInt() >>> 16) / 32767.5f - 1f;
        }

        float range(float min, float max) {
            return min + (max - min) * ((nextInt() >>> 16) / 65535f);
        }
    }

    /** Murmur3-style 32-bit avalanche so sequential variant seeds are well decorrelated. */
    private static int mixSeed(int z) {
        z ^= (z >>> 16);
        z *= 0x85EBCA6B;
        z ^= (z >>> 13);
        z *= 0xC2B2AE35;
        z ^= (z >>> 16);
        return z;
    }

    static float svfCoeff(float cutoffHz) {
        float safeHz = Math.max(20f, Math.min(cutoffHz, SAMPLE_RATE * 0.20f));
        float c = (float) (2.0 * Math.sin(Math.PI * safeHz * INV_SR));
        return Math.max(0.002f, Math.min(0.85f, c));
    }

    static void applyEndFade(float[] buf) {
        int fade = Math.min(END_FADE_SAMPLES, buf.length / 4);
        if (fade <= 0) return;
        int start = buf.length - fade;
        for (int i = 0; i < fade; i++) {
            buf[start + i] *= (float) (fade - 1 - i) / fade;
        }
    }

    static void normalizePeak(float[] buf, float targetPeak) {
        float peak = 0f;
        for (float s : buf) {
            float a = Math.abs(s);
            if (a > peak) peak = a;
        }
        if (peak <= 1e-4f) return;
        float gain = targetPeak / peak;
        for (int i = 0; i < buf.length; i++) {
            buf[i] *= gain;
        }
    }

    static float smoothAR(float t, float attack, float release) {
        float a = (attack > 0f && t < attack) ? (t / attack) : 1f;
        float r = (release > 0f && t > 1f - release) ? ((1f - t) / release) : 1f;
        return Math.max(0f, Math.min(a, r));
    }

    static int samples(float sec) { return (int) (SAMPLE_RATE * sec); }
    static float omega(float hz) { return TWO_PI * hz * INV_SR; }
    static float sinf(float x) { return (float) Math.sin(x); }
    static float expf(float x) { return (float) Math.exp(x); }
    static float powf(float b, float e) { return (float) Math.pow(b, e); }
    static float softClip(float x) { return (float) Math.tanh(x * 1.25); }

    private static byte[] encodeWav16Mono(float[] samples) {
        int dataSize = samples.length * 2;
        byte[] wav = new byte[44 + dataSize];

        wav[0] = 'R'; wav[1] = 'I'; wav[2] = 'F'; wav[3] = 'F';
        writeIntLE(wav, 4, 36 + dataSize);
        wav[8] = 'W'; wav[9] = 'A'; wav[10] = 'V'; wav[11] = 'E';

        wav[12] = 'f'; wav[13] = 'm'; wav[14] = 't'; wav[15] = ' ';
        writeIntLE(wav, 16, 16);
        writeShortLE(wav, 20, 1);
        writeShortLE(wav, 22, 1);
        writeIntLE(wav, 24, SAMPLE_RATE);
        writeIntLE(wav, 28, SAMPLE_RATE * 2);
        writeShortLE(wav, 32, 2);
        writeShortLE(wav, 34, 16);

        wav[36] = 'd'; wav[37] = 'a'; wav[38] = 't'; wav[39] = 'a';
        writeIntLE(wav, 40, dataSize);

        int offset = 44;
        for (float s : samples) {
            float clamped = Math.max(-1f, Math.min(1f, s));
            short pcm = (short) (clamped * 32767f);
            wav[offset++] = (byte) (pcm & 0xFF);
            wav[offset++] = (byte) ((pcm >>> 8) & 0xFF);
        }
        return wav;
    }

    private static void writeIntLE(byte[] buf, int offset, int v) {
        buf[offset] = (byte) (v & 0xFF);
        buf[offset + 1] = (byte) ((v >>> 8) & 0xFF);
        buf[offset + 2] = (byte) ((v >>> 16) & 0xFF);
        buf[offset + 3] = (byte) ((v >>> 24) & 0xFF);
    }

    private static void writeShortLE(byte[] buf, int offset, int v) {
        buf[offset] = (byte) (v & 0xFF);
        buf[offset + 1] = (byte) ((v >>> 8) & 0xFF);
    }

    private static final class InMemoryWavHandle extends FileHandle {
        private final byte[] bytes;

        InMemoryWavHandle(String virtualName, byte[] bytes) {
            super(virtualName);
            this.bytes = bytes;
        }

        @Override
        public boolean exists() {
            return true;
        }

        @Override
        public long length() {
            return bytes.length;
        }

        @Override
        public InputStream read() {
            return new ByteArrayInputStream(bytes);
        }
    }
}
