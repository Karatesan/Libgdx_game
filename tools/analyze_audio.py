#!/usr/bin/env python3
"""Audio sample loudness analyzer and safe peak-limited WAV variant normalizer.

Usage:
  python3 tools/analyze_audio.py
  python3 tools/analyze_audio.py --normalize-variants
"""
from __future__ import annotations

import argparse
import json
import math
import os
import pathlib
import re
import shutil
import statistics
import struct
import subprocess
import tempfile
import wave
from collections import defaultdict

ROOT = pathlib.Path(__file__).resolve().parent.parent
SOUNDS_DIR = ROOT / "assets" / "sounds"
SOUNDS_JSON = ROOT / "assets" / "data" / "sounds.json"
PEAK_CEILING = 10.0 ** (-0.3 / 20.0)  # -0.3 dBFS headroom ceiling
SPREAD_WARN_DB = 3.0


def db(val: float) -> float:
    return 20.0 * math.log10(max(val, 1e-9))


def read_wav_pcm(path: pathlib.Path):
    with wave.open(str(path), "rb") as w:
        params = w.getparams()
        raw = w.readframes(params.nframes)
    ch, sw, sr, nf = params.nchannels, params.sampwidth, params.framerate, params.nframes
    if sw == 2:
        samples = [s / 32768.0 for s in struct.unpack(f"<{len(raw) // 2}h", raw)]
    elif sw == 3:
        samples = []
        for i in range(0, len(raw), 3):
            v = raw[i] | (raw[i + 1] << 8) | (raw[i + 2] << 16)
            if v >= 0x800000:
                v -= 0x1000000
            samples.append(v / 8388608.0)
    elif sw == 4:
        samples = [s / 2147483648.0 for s in struct.unpack(f"<{len(raw) // 4}i", raw)]
    elif sw == 1:
        samples = [(b - 128) / 128.0 for b in raw]
    else:
        return None, None
    return params, samples


def write_wav_pcm(path: pathlib.Path, params, samples: list[float]) -> None:
    sw = params.sampwidth
    if sw == 2:
        ints = [max(-32768, min(32767, int(round(s * 32767.0)))) for s in samples]
        raw = struct.pack(f"<{len(ints)}h", *ints)
    elif sw == 3:
        buf = bytearray(len(samples) * 3)
        for i, s in enumerate(samples):
            v = max(-8388608, min(8388607, int(round(s * 8388607.0))))
            if v < 0:
                v += 0x1000000
            o = i * 3
            buf[o] = v & 0xFF
            buf[o + 1] = (v >> 8) & 0xFF
            buf[o + 2] = (v >> 16) & 0xFF
        raw = bytes(buf)
    elif sw == 4:
        ints = [max(-2147483648, min(2147483647, int(round(s * 2147483647.0)))) for s in samples]
        raw = struct.pack(f"<{len(ints)}i", *ints)
    elif sw == 1:
        raw = bytes(max(0, min(255, int(round(s * 127.0 + 128.0)))) for s in samples)
    else:
        raise ValueError(f"Unsupported sample width: {sw}")

    with wave.open(str(path), "wb") as w:
        w.setnchannels(params.nchannels)
        w.setsampwidth(sw)
        w.setframerate(params.framerate)
        w.writeframes(raw)


def analyze_samples(ch: int, sr: int, samples: list[float]) -> dict:
    if not samples:
        return {"dur_ms": 0, "act_ms": 0, "peak_db": -180.0, "burst_db": -180.0, "act_db": -180.0, "peak": 0.0}
    mono = (
        [sum(samples[i:i + ch]) / ch for i in range(0, len(samples), ch)]
        if ch > 1
        else samples
    )
    peak_raw = max(abs(x) for x in samples)
    peak_mono = max(abs(x) for x in mono)
    sq = [x * x for x in mono]

    # Sliding 50 ms RMS burst peak (10 ms hop) captures perceived hit loudness independent of silence.
    win = max(1, int(sr * 0.050))
    hop = max(1, int(sr * 0.010))
    ps = [0.0] * (len(sq) + 1)
    for i, v in enumerate(sq):
        ps[i + 1] = ps[i] + v
    if len(sq) <= win:
        burst = math.sqrt(ps[-1] / len(sq))
    else:
        burst = max(math.sqrt((ps[i + win] - ps[i]) / win) for i in range(0, len(sq) - win + 1, hop))

    thresh = max(peak_mono * 0.0316, 1e-4)  # -30 dB relative to peak
    active_sq = [v for x, v in zip(mono, sq) if abs(x) >= thresh]
    rms_act = math.sqrt(sum(active_sq) / max(1, len(active_sq)))
    return {
        "dur_ms": round(len(mono) / sr * 1000),
        "act_ms": round(len(active_sq) / sr * 1000),
        "peak": peak_raw,
        "peak_db": round(db(peak_raw), 1),
        "burst_db": round(db(burst), 1),
        "act_db": round(db(rms_act), 1),
    }


def measure_file(path: pathlib.Path) -> dict | None:
    if path.suffix.lower() == ".wav":
        try:
            params, samples = read_wav_pcm(path)
            if params and samples:
                return analyze_samples(params.nchannels, params.framerate, samples)
        except Exception:
            pass
    if shutil.which("afconvert"):
        with tempfile.NamedTemporaryFile(suffix=".wav", delete=False) as tmp:
            tmp_path = pathlib.Path(tmp.name)
        try:
            r = subprocess.run(
                ["afconvert", "-f", "WAVE", "-d", "LEI16@44100", str(path), str(tmp_path)],
                capture_output=True,
            )
            if r.returncode == 0:
                params, samples = read_wav_pcm(tmp_path)
                if params and samples:
                    return analyze_samples(params.nchannels, params.framerate, samples)
        finally:
            if tmp_path.exists():
                tmp_path.unlink()
    return None


def clip_id_of(path: pathlib.Path) -> str:
    return re.sub(r"_\d+$", "", path.stem)


def scan_tiers() -> dict[str, dict[str, list[tuple[pathlib.Path, dict]]]]:
    by_tier: dict[str, dict[str, list[tuple[pathlib.Path, dict]]]] = {
        "sampled": defaultdict(list),
        "ai": defaultdict(list),
    }
    for p in sorted(SOUNDS_DIR.rglob("*")):
        if p.suffix.lower() not in (".wav", ".mp3", ".ogg"):
            continue
        tier = p.relative_to(SOUNDS_DIR).parts[0]
        if tier in by_tier:
            m = measure_file(p)
            if m:
                by_tier[tier][clip_id_of(p)].append((p, m))
    return by_tier


def normalize_active_wav_variants(active_banks: dict[str, list[tuple[pathlib.Path, dict]]]) -> int:
    changed = 0
    for cid, items in sorted(active_banks.items()):
        if len(items) < 2:
            continue
        bursts = [m["burst_db"] for _, m in items]
        spread = max(bursts) - min(bursts)
        if spread < SPREAD_WARN_DB:
            continue
        wav_items = [(p, m) for p, m in items if p.suffix.lower() == ".wav"]
        if not wav_items:
            continue

        # Target the bank median, capped by the quietest max achievable burst without clipping any WAV.
        mp3_bursts = [m["burst_db"] for p, m in items if p.suffix.lower() != ".wav"]
        target_db = statistics.median(mp3_bursts) if mp3_bursts else statistics.median(bursts)
        max_achievable = []
        for _, m in items:
            if m["peak"] > 0:
                headroom_db = db(PEAK_CEILING / m["peak"])
                max_achievable.append(m["burst_db"] + headroom_db)
        if max_achievable:
            target_db = min(target_db, min(max_achievable))

        print(f"Normalizing bank '{cid}' (spread {spread:.1f} dB -> target burst {target_db:.1f} dB):")
        for p, m in wav_items:
            gain_db = target_db - m["burst_db"]
            if m["peak"] > 0:
                gain_db = min(gain_db, db(PEAK_CEILING / m["peak"]))
            if abs(gain_db) < 0.4:
                continue
            params, samples = read_wav_pcm(p)
            if params is None or samples is None:
                print(f"  SKIP unsupported WAV: {p.relative_to(ROOT)}")
                continue
            gain = 10.0 ** (gain_db / 20.0)
            scaled = [max(-1.0, min(1.0, s * gain)) for s in samples]
            write_wav_pcm(p, params, scaled)
            new_m = analyze_samples(params.nchannels, params.framerate, scaled)
            print(
                f"  {p.relative_to(SOUNDS_DIR)}: {gain_db:+.1f} dB "
                f"(burst {m['burst_db']:.1f} -> {new_m['burst_db']:.1f} dB, peak {new_m['peak_db']:.1f} dB)"
            )
            changed += 1
    return changed


def print_audit(sounds: dict, by_tier: dict) -> dict[str, list[tuple[pathlib.Path, dict]]]:
    active_banks: dict[str, list[tuple[pathlib.Path, dict]]] = {}
    print(f"{'CUE':28s} {'CLIP':26s} {'TIER':4s} {'VOL':5s} {'BURST':6s} {'EFF_B':6s} {'SPREAD':6s} {'N':2s} {'FLAG'}")
    print("-" * 102)
    for cue_id, cue in sounds["cues"].items():
        for layer in cue.get("layers", []):
            cid = layer["clip"]
            vol = layer.get("volume", 1.0)
            if cid in by_tier["sampled"]:
                tier, items = "samp", by_tier["sampled"][cid]
            elif cid in by_tier["ai"]:
                tier, items = "ai", by_tier["ai"][cid]
            else:
                continue
            active_banks[cid] = items
            bursts = [m["burst_db"] for _, m in items]
            avg_b = sum(bursts) / len(bursts)
            spread = max(bursts) - min(bursts)
            eff = avg_b + 20.0 * math.log10(max(vol, 1e-4))
            flag = "SPREAD!" if spread >= SPREAD_WARN_DB else ""
            print(f"{cue_id:28s} {cid:26s} {tier:4s} {vol:5.2f} {avg_b:6.1f} {eff:6.1f} {spread:6.1f} {len(items):2d} {flag}")
            if spread >= SPREAD_WARN_DB:
                for p, m in items:
                    print(f"    -> {p.name:40s} peak={m['peak_db']:5.1f} burst={m['burst_db']:5.1f} act_ms={m['act_ms']}")
    return active_banks


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("--normalize-variants", action="store_true")
    args = parser.parse_args()

    sounds = json.loads(SOUNDS_JSON.read_text())
    by_tier = scan_tiers()
    active_banks = print_audit(sounds, by_tier)

    if args.normalize_variants:
        print()
        n = normalize_active_wav_variants(active_banks)
        print(f"\nNormalized {n} WAV file(s).")
        if n:
            print("\n=== POST-NORMALIZATION AUDIT ===")
            print_audit(sounds, scan_tiers())


if __name__ == "__main__":
    main()
