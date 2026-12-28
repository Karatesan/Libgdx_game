package com.karatesan.game.audio;

import static com.karatesan.game.audio.ProceduralSoundSynth.*;

/**
 * Compact Victorian/steampunk procedural SFX banks for Phase 3 perks, loops, and silent placeholders.
 * Reuses {@link ProceduralSoundSynth}'s SVF, PRNG, normalization, and in-memory WAV pipeline.
 */
final class ProceduralPerkSynths {

    private static final float HALF_PI = (float) (Math.PI * 0.5);

    private ProceduralPerkSynths() {}

    static float[][] synthesizeBuffers(String clipId) {
        return switch (clipId) {
            // Wave 3B — silent placeholders
            case "proc_combat_ricochet" -> variants(4, 0x11A2B3C4, 0.86f,
                rng -> modalBank(rng, rng.range(0.12f, 0.155f),
                    new float[]{1120f, 1860f, 2790f}, new float[]{9.5f, 12.5f, 16f}, new float[]{0.55f, 0.36f, 0.24f},
                    0.004f, 3400f, 0.86f, 0.12f, 2600f));
            case "proc_player_dodge" -> variants(3, 0x22B3C4D5, 0.85f,
                rng -> sweptAir(rng, rng.range(0.14f, 0.16f), 2800f, 1400f, 550f, 0.45f, false,
                    880f, 840f, 0.14f, 1.036f, 0f, false));

            // Wave 3C — modal metal / clockwork / glass / chimes
            case "proc_pinball_bell" -> variants(3, 0x33C4D5E6, 0.82f,
                rng -> modalBank(rng, 0.14f,
                    new float[]{1560f, 3120f, 4680f}, new float[]{7.5f, 11f, 15f}, new float[]{0.55f, 0.28f, 0.14f},
                    0.003f, 3800f));
            case "proc_mark_acquire" -> variants(3, 0x44D5E6F7, 0.85f,
                rng -> modalBank(rng, 0.135f,
                    new float[]{1320f, 1980f, 3100f}, new float[]{8.5f, 11.5f, 16f}, new float[]{0.52f, 0.34f, 0.18f},
                    0.008f, 2900f, 1f, 0.12f, 2200f));
            case "proc_mark_expire" -> variants(2, 0x55E6F708, 0.78f, ProceduralPerkSynths::markExpire);
            case "proc_rampage_stack" -> variants(4, 0x66F70819, 0.84f,
                rng -> modalBank(rng, 0.06f,
                    new float[]{1400f, 2600f, 3900f}, new float[]{18f, 22f, 26f}, new float[]{0.48f, 0.30f, 0.16f},
                    0.005f, 3100f, 1f, 0.22f, 2400f));
            case "proc_iron_plates_recharge" -> variants(3, 0x7708192A, 0.86f, ProceduralPerkSynths::ironPlatesRecharge);
            case "proc_iron_plates_cdr" -> variants(3, 0x88192A3B, 0.78f,
                rng -> modalBank(rng, 0.045f,
                    new float[]{1800f, 3200f}, new float[]{24f, 30f}, new float[]{0.45f, 0.22f},
                    0.006f, 3600f));
            case "proc_cheat_death_ready" -> variants(2, 0x992A3B4C, 0.84f,
                rng -> modalBank(rng, 0.27f,
                    new float[]{1040f, 2080f, 3110f}, new float[]{4.8f, 7.2f, 10.5f}, new float[]{0.58f, 0.28f, 0.14f},
                    0.012f, 3200f));
            case "proc_railgun_lock" -> variants(3, 0xAA3B4C5D, 0.84f,
                rng -> modalBank(rng, 0.15f,
                    new float[]{880f, 1320f, 1760f}, new float[]{7.5f, 9.5f, 13f}, new float[]{0.50f, 0.34f, 0.20f},
                    0.010f, 2600f));
            case "proc_soul_harvest_hit" -> variants(3, 0xBB4C5D6E, 0.80f,
                rng -> modalBank(rng, 0.08f,
                    new float[]{2800f, 4150f, 5400f}, new float[]{15f, 19f, 24f}, new float[]{0.48f, 0.32f, 0.20f},
                    0.004f, 4600f, 0.94f, 0f, 0f));
            case "proc_omega_prism_fire" -> variants(4, 0xCC5D6E7F, 0.82f,
                rng -> modalBank(rng, 0.09f,
                    new float[]{1100f, 2640f}, new float[]{11f, 15f}, new float[]{0.52f, 0.28f},
                    0.010f, 3000f, 0.80f, 0.10f, 2100f));

            // Wave 3C — swept steam / air / frost / fire bursts
            case "proc_bloodthirst_heal" -> variants(3, 0xDD6E7F80, 0.82f,
                rng -> sweptAir(rng, 0.13f, 500f, 1400f, 1800f, 0.50f, false,
                    220f, 330f, 0.24f, 1.5f, 0f, false));
            case "proc_soul_harvest_spawn" -> variants(3, 0xEE7F8091, 0.84f,
                rng -> sweptAir(rng, 0.23f, 400f, 1600f, 900f, 0.42f, false,
                    320f, 780f, 0.28f, 1.5f, 0f, true));
            case "proc_rampage_expire" -> variants(3, 0x12340001, 0.82f,
                rng -> sweptAir(rng, 0.23f, 2400f, 1100f, 480f, 0.48f, false));
            case "proc_last_stand_exit" -> variants(2, 0x12340002, 0.84f, ProceduralPerkSynths::lastStandExit);
            case "proc_siege_undeploy" -> variants(3, 0x12340003, 0.85f, ProceduralPerkSynths::siegeUndeploy);
            case "proc_cryo_chill" -> variants(4, 0x12340004, 0.80f,
                rng -> sweptAir(rng, 0.085f, 3200f, 5800f, 2800f, 0.52f, true, 0.012f));
            case "proc_bullet_trail_ignite" -> variants(3, 0x12340005, 0.84f,
                rng -> sweptAir(rng, 0.165f, 220f, 1400f, 420f, 0.58f, false, 0.008f));
            case "proc_bullet_trail_tick" -> variants(3, 0x12340006, 0.78f,
                rng -> sweptAir(rng, 0.075f, 2600f, 4800f, 2200f, 0.48f, false, 0.005f));

            // Wave 3C — seamless loops (phase-locked tones + equal-power noise crossfade)
            case "proc_railgun_charge_loop" -> railgunChargeLoop();
            case "proc_minigun_overheat_loop" -> minigunOverheatLoop();
            case "proc_last_stand_loop" -> lastStandLoop();
            case "proc_bullet_trail_burn_loop" -> bulletTrailBurnLoop();
            case "proc_omega_reactor_loop" -> omegaReactorLoop();

            // Wave 3C — electrical / FM / sub-bass punches & dramatic cues
            case "proc_overcharge" -> variants(4, 0x12340010, 0.90f, ProceduralPerkSynths::overcharge);
            case "proc_overcharge_ready" -> variants(3, 0x12340011, 0.82f,
                rng -> relayPing(rng, 0.11f, 520f, 780f, 0.012f, 2600f));
            case "proc_pain_engine_charge" -> variants(3, 0x12340012, 0.84f, ProceduralPerkSynths::painEngineCharge);
            case "proc_pain_engine_armed" -> variants(2, 0x12340013, 0.86f,
                rng -> relayPing(rng, 0.15f, 390f, 585f, 0.010f, 1950f));
            case "proc_pain_engine_fire" -> variants(3, 0x12340014, 0.92f, ProceduralPerkSynths::painEngineFire);
            case "proc_last_stand_enter" -> variants(2, 0x12340015, 0.90f, ProceduralPerkSynths::lastStandEnter);
            case "proc_rampage_max" -> variants(2, 0x12340016, 0.88f, ProceduralPerkSynths::rampageMax);
            case "proc_mark_kill_focus" -> variants(2, 0x12340017, 0.86f, ProceduralPerkSynths::markKillFocus);
            case "proc_omega_lance_strike" -> variants(3, 0x12340018, 0.92f, ProceduralPerkSynths::omegaLanceStrike);
            case "proc_cheat_death_expire" -> variants(2, 0x12340019, 0.84f, ProceduralPerkSynths::cheatDeathExpire);

            // Phase 4 — hybrid sub-drop & stun sweeteners
            case "proc_railgun_sub" -> variants(3, 0x12340020, 0.90f,
                rng -> subDropSweetener(rng, 0.21f, 170f, 42f, 260f, 0.22f, false));
            case "proc_iron_plates_sub" -> variants(3, 0x12340021, 0.88f,
                rng -> subDropSweetener(rng, 0.145f, 95f, 42f, 190f, 0.28f, false));
            case "proc_cheat_death_sub" -> variants(2, 0x12340022, 0.92f,
                rng -> subDropSweetener(rng, 0.44f, 110f, 28f, 340f, 0.24f, true));
            case "proc_lightning_stun" -> variants(3, 0x12340023, 0.86f, ProceduralPerkSynths::lightningStun);
            default -> null;
        };
    }

    // ── Reusable Primitives ────────────────────────────────────────────────────────

    private static float[] modalBank(Rng rng, float dur, float[] freqs, float[] decays, float[] amps,
                                     float strikeDur, float strikeHz) {
        return modalBank(rng, dur, freqs, decays, amps, strikeDur, strikeHz, 1f, 0f, 0f);
    }

    /** Damped inharmonic/brass modal resonator bank with optional noise strike and air puff. */
    private static float[] modalBank(Rng rng, float dur, float[] freqs, float[] decays, float[] amps,
                                     float strikeDur, float strikeHz, float topBendEnd,
                                     float puffMix, float puffHz) {
        int n = samples(dur);
        float[] buf = new float[n];
        float[] phases = new float[freqs.length];
        float[] fJit = new float[freqs.length];
        for (int k = 0; k < freqs.length; k++) fJit[k] = freqs[k] * rng.range(0.96f, 1.04f);
        Svf strikeSvf = new Svf(), puffSvf = new Svf();

        for (int i = 0; i < n; i++) {
            float sec = i * INV_SR;
            float t = (float) i / n;
            float white = rng.nextNoise();
            float att = Math.min(1f, sec / 0.0018f);

            float modal = 0f;
            for (int k = 0; k < fJit.length; k++) {
                float bend = (k == fJit.length - 1 && topBendEnd != 1f)
                    ? (1f + (topBendEnd - 1f) * t) : 1f;
                phases[k] += omega(fJit[k] * bend);
                modal += amps[k] * sinf(phases[k]) * expf(-decays[k] * t);
            }

            float strike = 0f;
            if (strikeDur > 0f && sec < strikeDur) {
                float su = sec / strikeDur;
                strike = strikeSvf.high(white, strikeHz, 0.55f) * (1f - su) * (1f - su) * 0.55f;
            }
            float puff = (puffMix > 0f)
                ? puffSvf.band(white, puffHz * (1f - 0.35f * t), 0.55f) * smoothAR(t, 0.08f, 0.72f) * expf(-5.5f * t) * puffMix
                : 0f;
            buf[i] = softClip(modal * att + strike + puff);
        }
        return buf;
    }

    private static float[] sweptAir(Rng rng, float dur, float fStart, float fMid, float fEnd, float damp, boolean highPass) {
        return sweptAir(rng, dur, fStart, fMid, fEnd, damp, highPass, 0f, 0f, 0f, 1f, 0f, false);
    }

    private static float[] sweptAir(Rng rng, float dur, float fStart, float fMid, float fEnd, float damp,
                                    boolean highPass, float crackleProb) {
        return sweptAir(rng, dur, fStart, fMid, fEnd, damp, highPass, 0f, 0f, 0f, 1f, crackleProb, false);
    }

    /** 3-point swept SVF noise burst with optional warm harmonic bed, crackles, or reverse inhale. */
    private static float[] sweptAir(Rng rng, float dur, float fStart, float fMid, float fEnd, float damp,
                                    boolean highPass, float toneStart, float toneEnd, float toneMix,
                                    float toneHarm, float crackleProb, boolean reverseEnv) {
        int n = samples(dur);
        float[] buf = new float[n];
        Svf svf = new Svf();
        float p1 = 0f, p2 = 0f;
        float s0 = fStart * rng.range(0.94f, 1.06f);
        float s1 = fMid * rng.range(0.94f, 1.06f);
        float s2 = fEnd * rng.range(0.94f, 1.06f);
        float tp = rng.range(0.97f, 1.03f);

        for (int i = 0; i < n; i++) {
            float t = (float) i / n;
            float white = rng.nextNoise();
            float fc = (t < 0.42f) ? s0 + (s1 - s0) * (t / 0.42f) : s1 + (s2 - s1) * ((t - 0.42f) / 0.58f);
            float env = reverseEnv ? (t * t * smoothAR(t, 0.05f, 0.20f)) : (smoothAR(t, 0.08f, 0.65f) * expf(-2.6f * t));
            float filtered = highPass ? svf.high(white, fc, damp) : svf.band(white, fc, damp);

            float tone = 0f;
            if (toneMix > 0f && toneStart > 0f) {
                float tf = (toneStart + (toneEnd - toneStart) * t) * tp;
                p1 += omega(tf);
                p2 += omega(tf * toneHarm);
                tone = (0.68f * sinf(p1) + 0.32f * sinf(p2)) * toneMix * env;
            }
            float crackle = (crackleProb > 0f && rng.range(0f, 1f) < crackleProb)
                ? white * 0.65f * (1f - 0.5f * t) : 0f;
            buf[i] = softClip(filtered * env * 0.90f + tone + crackle);
        }
        return buf;
    }

    /** Adds a click-free decaying metallic blip (with 2nd harmonic warmth and attack/release ramps). */
    private static void addBlip(float[] buf, float startSec, float durSec, float freq, float decay, float amp) {
        int start = samples(startSec);
        int end = Math.min(buf.length, start + samples(durSec));
        float p1 = 0f, p2 = 0f;
        for (int i = start; i < end; i++) {
            float u = (i - start) * INV_SR;
            float env = Math.min(1f, u / 0.0015f) * Math.min(1f, (durSec - u) / 0.0025f) * expf(-u * decay);
            p1 += omega(freq);
            p2 += omega(freq * 2.02f);
            buf[i] = softClip(buf[i] + (0.78f * sinf(p1) + 0.22f * sinf(p2)) * env * amp);
        }
    }

    @FunctionalInterface
    private interface LoopSample {
        float sample(int i, float sec, Rng rng);
    }

    /**
     * Seamless loop builder: stochastic noise uses equal-power sin/cos overlap-add crossfading,
     * while optional periodic {@code tone} runs exact integer cycles over {@code n} samples
     * (zero phase cancellation and zero +3 dB seam bump).
     */
    private static float[][] seamlessLoop(float durSec, float xfadeSec, int seed, float targetPeak,
                                          LoopSample noise, LoopSample tone) {
        int n = samples(durSec);
        int xf = Math.min(samples(xfadeSec), n / 3);
        Rng rng = new Rng(seed);
        float[] rawNoise = new float[n + xf];
        for (int i = 0; i < rawNoise.length; i++) {
            rawNoise[i] = noise.sample(i, i * INV_SR, rng);
        }
        float[] out = new float[n];
        System.arraycopy(rawNoise, 0, out, 0, n);
        for (int i = 0; i < xf; i++) {
            float a = ((float) i / xf) * HALF_PI;
            out[i] = rawNoise[i] * sinf(a) + rawNoise[n + i] * (float) Math.cos(a);
        }
        for (int i = 0; i < n; i++) {
            float t = tone != null ? tone.sample(i, i * INV_SR, rng) : 0f;
            out[i] = softClip(out[i] + t);
        }
        return loopSingle(out, targetPeak);
    }

    private static float cycleSin(int i, int n, int cycles) {
        return sinf(TWO_PI * cycles * i / n);
    }

    // ── Seamless Loops ─────────────────────────────────────────────────────────────

    private static float[][] railgunChargeLoop() {
        // durSec = 2.0s gives exact integer cycles for 110, 111.5, 220, 120, and 1.5 Hz
        final int n = samples(2.0f);
        final Svf svf = new Svf();
        return seamlessLoop(2.0f, 0.16f, 0x3A11C0DE, 0.80f,
            (i, sec, rng) -> {
                float crackle = (rng.range(0f, 1f) < 0.0022f) ? rng.nextNoise() * 0.75f : 0f;
                float buzz = svf.band(rng.nextNoise() * 0.22f, 920f + 160f * cycleSin(i, n, 3), 0.68f);
                return buzz * 0.65f + crackle;
            },
            (i, sec, rng) -> (0.36f * cycleSin(i, n, 220) + 0.34f * cycleSin(i, n, 223)
                + 0.18f * cycleSin(i, n, 440) + 0.22f * cycleSin(i, n, 240)) * 0.72f);
    }

    private static float[][] minigunOverheatLoop() {
        final int n = samples(1.5f);
        final Svf steam = new Svf();
        final float[] ping = {0f, 0f, 3800f}; // phase, env, hz
        return seamlessLoop(1.5f, 0.15f, 0x4B2200FF, 0.78f,
            (i, sec, rng) -> {
                float cut = 1450f + 420f * cycleSin(i, n, 2) + 180f * cycleSin(i, n, 4);
                float hiss = steam.band(rng.nextNoise(), cut, 0.46f) * 0.88f;
                if (ping[1] <= 0.001f && rng.range(0f, 1f) < 0.00018f) {
                    ping[1] = 0.35f;
                    ping[2] = rng.range(3400f, 4600f);
                }
                ping[0] += omega(ping[2]);
                ping[1] *= 0.9992f;
                return hiss + sinf(ping[0]) * ping[1];
            }, null);
    }

    private static float[][] lastStandLoop() {
        // Heartbeat tone runs exact 62 cycles (~51.67 Hz) with no crossfade; only the rumble bed fades.
        final int n = samples(1.2f);
        final float[] lp = {0f};
        return seamlessLoop(1.2f, 0.10f, 0x5C3311AA, 0.82f,
            (i, sec, rng) -> {
                lp[0] += 0.03f * (rng.nextNoise() - lp[0]);
                return lp[0] * 0.28f;
            },
            (i, sec, rng) -> {
                float beat1 = sec >= 0.04f ? expf(-(sec - 0.04f) * 18f) * Math.min(1f, (sec - 0.04f) / 0.003f) : 0f;
                float beat2 = sec >= 0.28f ? expf(-(sec - 0.28f) * 20f) * Math.min(1f, (sec - 0.28f) / 0.003f) * 0.75f : 0f;
                return cycleSin(i, n, 62) * (beat1 + beat2) * 0.95f;
            });
    }

    private static float[][] bulletTrailBurnLoop() {
        final float[] lp = {0f};
        final Svf crack = new Svf();
        return seamlessLoop(1.6f, 0.16f, 0x6D4422BB, 0.76f,
            (i, sec, rng) -> {
                float w = rng.nextNoise();
                lp[0] += 0.035f * (w - lp[0]);
                float pop = (rng.range(0f, 1f) < 0.0018f) ? crack.high(w, 2600f, 0.55f) * 0.85f : 0f;
                return lp[0] * 1.15f + pop;
            }, null);
    }

    private static float[][] omegaReactorLoop() {
        // durSec = 1.6s gives exact 104 / 208 / 6.4->6 integer cycles (previously 65*1.5=97.5 cancelled 180 deg!)
        final int n = samples(1.6f);
        final float[] lp = {0f};
        return seamlessLoop(1.6f, 0.16f, 0x7E5533CC, 0.80f,
            (i, sec, rng) -> {
                lp[0] += 0.045f * (rng.nextNoise() - lp[0]);
                float spark = (rng.range(0f, 1f) < 0.0014f) ? rng.nextNoise() * 0.55f : 0f;
                return lp[0] * 0.45f + spark;
            },
            (i, sec, rng) -> {
                float am = 0.65f + 0.35f * cycleSin(i, n, 6);
                return (0.72f * cycleSin(i, n, 104) + 0.28f * cycleSin(i, n, 208)) * am * 0.82f;
            });
    }

    // ── Bespoke Multi-Stage / Punchy Cues ──────────────────────────────────────────

    private static float[] markExpire(Rng rng) {
        float[] buf = new float[samples(0.080f)];
        float pj = rng.range(0.95f, 1.05f);
        addBlip(buf, 0.000f, 0.028f, 1380f * pj, 135f, 0.60f);
        addBlip(buf, rng.range(0.032f, 0.040f), 0.034f, 890f * pj, 125f, 0.45f);
        return buf;
    }

    private static float[] ironPlatesRecharge(Rng rng) {
        int n = samples(0.115f);
        float[] buf = new float[n];
        Svf scrape = new Svf(), sealSvf = new Svf();
        float pj = rng.range(0.96f, 1.04f);
        float p1 = 0f, p2 = 0f, p3 = 0f;
        for (int i = 0; i < n; i++) {
            float sec = i * INV_SR;
            float t = (float) i / n;
            float w = rng.nextNoise();
            float slide = 0f;
            if (sec < 0.050f) {
                float su = sec / 0.050f;
                float taper = Math.min(1f, (0.050f - sec) / 0.010f);
                slide = scrape.band(w, (650f + 950f * su) * pj, 0.50f) * 0.48f * taper;
            }
            float latch = 0f;
            if (sec >= 0.042f) {
                float u = (sec - 0.042f) / 0.073f;
                p1 += omega(480f * pj);
                p2 += omega(960f * pj);
                p3 += omega(1820f * pj);
                latch = (0.50f * sinf(p1) * expf(-9f * u) + 0.30f * sinf(p2) * expf(-13f * u)
                    + 0.20f * sinf(p3) * expf(-18f * u)) * Math.min(1f, (sec - 0.042f) / 0.002f);
            }
            float seal = sealSvf.band(w, 2000f * pj * (1f - 0.4f * t), 0.65f) * expf(-8f * t) * 0.14f;
            buf[i] = softClip(slide + latch * 0.90f + seal);
        }
        return buf;
    }

    private static float[] lastStandExit(Rng rng) {
        float[] buf = sweptAir(rng, 0.32f, 2000f, 950f, 400f, 0.48f, false);
        float pj = rng.range(0.96f, 1.04f);
        addBlip(buf, 0.14f, 0.026f, 1350f * pj, 165f, 0.34f);
        addBlip(buf, 0.22f, 0.026f, 980f * pj, 165f, 0.30f);
        return buf;
    }

    private static float[] siegeUndeploy(Rng rng) {
        float[] buf = sweptAir(rng, 0.17f, 2200f, 1100f, 500f, 0.48f, false);
        float pj = rng.range(0.95f, 1.05f);
        float p1 = 0f, p2 = 0f;
        int thumpEnd = Math.min(buf.length, samples(0.065f));
        for (int i = 0; i < thumpEnd; i++) {
            float u = i * INV_SR;
            float taper = Math.min(1f, (0.065f - u) / 0.008f);
            p1 += omega(140f * pj);
            p2 += omega(285f * pj);
            buf[i] = softClip(buf[i] + (0.6f * sinf(p1) + 0.35f * sinf(p2)) * expf(-u * 55f) * 0.65f * taper);
        }
        return buf;
    }

    private static float[] relayPing(Rng rng, float dur, float f0, float f1, float clickDur, float clickHz) {
        int n = samples(dur);
        float[] buf = new float[n];
        Svf hp = new Svf();
        float p = 0f;
        float pj = rng.range(0.96f, 1.04f);
        float ratio = f1 / f0;
        for (int i = 0; i < n; i++) {
            float sec = i * INV_SR;
            float t = (float) i / n;
            float click = (sec < clickDur)
                ? hp.high(rng.nextNoise(), clickHz * pj, 0.50f) * (1f - sec / clickDur) * 0.65f : 0f;
            p += omega(f0 * pj * powf(ratio, t));
            float ping = sinf(p) * smoothAR(t, 0.04f, 0.65f) * expf(-5.5f * t) * 0.68f;
            buf[i] = softClip(click + ping);
        }
        return buf;
    }

    private static float[] overcharge(Rng rng) {
        int n = samples(0.19f);
        float[] buf = new float[n];
        Svf hp = new Svf();
        float pj = rng.range(0.95f, 1.05f);
        float subP = 0f, m1 = 0f, m2 = 0f;
        for (int i = 0; i < n; i++) {
            float t = (float) i / n;
            float w = rng.nextNoise();
            float spark = (rng.range(0f, 1f) < 0.08f * (1f - t)) ? hp.high(w, 2800f * pj, 0.45f) * 0.90f : 0f;
            subP += omega(180f * pj * powf(48f / 180f, Math.min(1f, t * 1.4f)));
            float sub = sinf(subP) * expf(-4.8f * t) * 0.95f;
            m1 += omega(840f * pj);
            m2 += omega(1290f * pj);
            float bell = (0.45f * sinf(m1) + 0.25f * sinf(m2)) * expf(-9.5f * t);
            buf[i] = softClip(sub + spark + bell);
        }
        return buf;
    }

    private static float[] painEngineCharge(Rng rng) {
        int n = samples(0.115f);
        float[] buf = new float[n];
        float pj = rng.range(0.95f, 1.05f);
        float p = 0f;
        for (int i = 0; i < n; i++) {
            float t = (float) i / n;
            p += omega((90f + 70f * t) * pj);
            buf[i] = softClip(sinf(p) * smoothAR(t, 0.08f, 0.55f) * 0.65f);
        }
        addBlip(buf, 0.030f, 0.024f, 1100f * pj, 160f, 0.46f);
        addBlip(buf, rng.range(0.062f, 0.070f), 0.028f, 1900f * pj, 160f, 0.44f);
        return buf;
    }

    private static float[] painEngineFire(Rng rng) {
        int n = samples(0.19f);
        float[] buf = new float[n];
        Svf hp = new Svf();
        float pj = rng.range(0.95f, 1.05f);
        float sub = 0f, ring = 0f;
        for (int i = 0; i < n; i++) {
            float sec = i * INV_SR;
            float t = (float) i / n;
            float crack = (sec < 0.025f) ? hp.high(rng.nextNoise(), 1900f * pj, 0.48f) * (1f - sec / 0.025f) * 0.85f : 0f;
            sub += omega(150f * pj * powf(36f / 150f, Math.min(1f, t * 1.55f)));
            float body = sinf(sub) * expf(-4.5f * t) * 1.15f;
            ring += omega(620f * pj);
            float breech = sinf(ring) * expf(-12f * t) * 0.25f;
            buf[i] = softClip(body + crack + breech);
        }
        return buf;
    }

    private static float[] lastStandEnter(Rng rng) {
        int n = samples(0.36f);
        float[] buf = new float[n];
        Svf steam = new Svf();
        float pj = rng.range(0.97f, 1.03f);
        float h1 = 0f, h2 = 0f, sub = 0f;
        for (int i = 0; i < n; i++) {
            float t = (float) i / n;
            h1 += omega(110f * pj);
            h2 += omega(165f * pj);
            sub += omega(70f * pj * powf(38f / 70f, t));
            float horn = (0.55f * sinf(h1) + 0.40f * sinf(h2)) * smoothAR(t, 0.08f, 0.50f) * 0.65f;
            float roar = steam.band(rng.nextNoise(), (2200f - 1200f * t) * pj, 0.45f) * smoothAR(t, 0.05f, 0.62f) * 0.62f;
            float drop = sinf(sub) * expf(-3.4f * t) * 0.85f;
            buf[i] = softClip(horn + roar + drop);
        }
        return buf;
    }

    private static float[] rampageMax(Rng rng) {
        int n = samples(0.27f);
        float[] buf = new float[n];
        Svf breath = new Svf();
        float pj = rng.range(0.97f, 1.03f);
        float w1 = 0f, w2 = 0f, sub = 0f;
        for (int i = 0; i < n; i++) {
            float t = (float) i / n;
            w1 += omega(620f * pj);
            w2 += omega(930f * pj);
            sub += omega(110f * pj * powf(0.5f, t));
            float env = smoothAR(t, 0.06f, 0.55f);
            float whistle = (0.45f * sinf(w1) + 0.35f * sinf(w2)) * env * 0.58f;
            float air = breath.band(rng.nextNoise(), 1500f * pj, 0.42f) * env * 0.32f;
            float lock = sinf(sub) * expf(-5.5f * t) * 0.72f;
            buf[i] = softClip(whistle + air + lock);
        }
        return buf;
    }

    private static float[] markKillFocus(Rng rng) {
        int n = samples(0.25f);
        float[] buf = new float[n];
        Svf cockSvf = new Svf(), bowSvf = new Svf();
        float pj = rng.range(0.96f, 1.04f);
        float p1 = 0f, p2 = 0f;
        for (int i = 0; i < n; i++) {
            float sec = i * INV_SR;
            float t = (float) i / n;
            float w = rng.nextNoise();
            float cock = (sec < 0.012f) ? cockSvf.high(w, 2800f * pj, 0.50f) * (1f - sec / 0.012f) * 0.75f : 0f;
            float bow = bowSvf.band(w, (400f + 1000f * t) * pj, 0.32f) * smoothAR(t, 0.14f, 0.48f) * 0.65f;
            float f = (440f + 220f * t) * pj;
            p1 += omega(f);
            p2 += omega(f * 1.5f);
            float fifth = (0.35f * sinf(p1) + 0.22f * sinf(p2)) * smoothAR(t, 0.18f, 0.55f);
            buf[i] = softClip(cock + bow + fifth);
        }
        return buf;
    }

    private static float[] omegaLanceStrike(Rng rng) {
        int n = samples(0.31f);
        float[] buf = new float[n];
        Svf hp = new Svf();
        float pj = rng.range(0.95f, 1.05f);
        float sub = 0f, car = 0f, mod = 0f;
        for (int i = 0; i < n; i++) {
            float sec = i * INV_SR;
            float t = (float) i / n;
            float w = rng.nextNoise();
            float crack = (sec < 0.028f) ? hp.high(w, 2200f * pj, 0.45f) * (1f - sec / 0.028f) * 0.92f : 0f;
            car += omega(280f * pj * (1f - 0.55f * t));
            mod += omega(120f * pj);
            float arc = sinf(car + 1.4f * sinf(mod)) * expf(-5.5f * t) * 0.48f;
            sub += omega(160f * pj * powf(38f / 160f, Math.min(1f, t * 1.35f)));
            float drop = sinf(sub) * expf(-3.8f * t) * 1.15f;
            float sputter = (rng.range(0f, 1f) < 0.05f * (1f - t)) ? w * 0.42f : 0f;
            buf[i] = softClip(crack + arc + drop + sputter);
        }
        return buf;
    }

    private static float[] cheatDeathExpire(Rng rng) {
        int n = samples(0.26f);
        float[] buf = new float[n];
        float pj = rng.range(0.96f, 1.04f);
        float p1 = 0f, p2 = 0f, rm = 0f;
        for (int i = 0; i < n; i++) {
            float t = (float) i / n;
            float f = 660f * pj * powf(180f / 660f, t);
            p1 += omega(f);
            p2 += omega(f * 1.498f);
            rm += omega(58f * pj);
            float ring = 0.68f + 0.32f * sinf(rm);
            float env = smoothAR(t, 0.04f, 0.62f) * expf(-2.6f * t);
            buf[i] = softClip((0.55f * sinf(p1) + 0.30f * sinf(p2)) * ring * env * 0.85f);
        }
        return buf;
    }

    /** Pitch-enveloped sub-bass sweetener with optional coil resonance or defibrillator arc crack. */
    private static float[] subDropSweetener(Rng rng, float dur, float fStart, float fEnd,
                                            float resHz, float resMix, boolean arcCrack) {
        int n = samples(dur);
        float[] buf = new float[n];
        Svf hp = new Svf();
        float pj = rng.range(0.95f, 1.05f);
        float sub = 0f, res = 0f, arc = 0f;
        float ratio = fEnd / fStart;
        for (int i = 0; i < n; i++) {
            float sec = i * INV_SR;
            float t = (float) i / n;
            float w = rng.nextNoise();
            sub += omega(fStart * pj * powf(ratio, Math.min(1f, t * 1.45f)));
            res += omega(resHz * pj * (1f - 0.35f * t));
            float body = sinf(sub) * smoothAR(t, 0.02f, 0.55f) * expf(-3.6f * t) * 1.15f;
            float ring = sinf(res) * expf(-8.5f * t) * resMix;
            float crack = 0f;
            if (arcCrack) {
                float snap = (sec < 0.030f) ? hp.high(w, 2400f * pj, 0.45f) * (1f - sec / 0.030f) * 0.85f : 0f;
                arc += omega(120f * pj);
                float buzz = (rng.range(0f, 1f) < 0.06f * (1f - t)) ? w * 0.38f * sinf(arc) : 0f;
                crack = snap + buzz;
            }
            buf[i] = softClip(body + ring + crack);
        }
        return buf;
    }

    /** Sharp breaker-pop HP click + crackling 120 Hz FM arc buzz for Static Overload Lv3 stun. */
    private static float[] lightningStun(Rng rng) {
        int n = samples(0.13f);
        float[] buf = new float[n];
        Svf hp = new Svf();
        float pj = rng.range(0.94f, 1.06f);
        float car = 0f, mod = 0f;
        for (int i = 0; i < n; i++) {
            float sec = i * INV_SR;
            float t = (float) i / n;
            float w = rng.nextNoise();
            float pop = (sec < 0.016f) ? hp.high(w, 2800f * pj, 0.48f) * (1f - sec / 0.016f) * 0.90f : 0f;
            car += omega(340f * pj * (1f - 0.45f * t));
            mod += omega(120f * pj);
            float buzz = sinf(car + 1.6f * sinf(mod)) * expf(-7.5f * t) * 0.52f;
            float spark = (rng.range(0f, 1f) < 0.07f * (1f - t)) ? w * 0.40f : 0f;
            buf[i] = softClip(pop + buzz + spark);
        }
        return buf;
    }
}
