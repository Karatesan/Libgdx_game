#!/usr/bin/env python3
"""Trim leading and trailing silence from generated WAV files in assets/sounds/*/.

Only processes .wav files inside subdirectories of --root (never touches
top-level stock downloads directly under assets/sounds/). Uses Python standard
library only.
"""

from __future__ import annotations

import argparse
import array
import os
import shutil
import sys
import wave
from pathlib import Path

WINDOW_MS = 5
FADE_IN_MS = 3
FADE_OUT_MS = 20
MIN_TRIMMED_MS = 50


def parse_args() -> argparse.Namespace:
    parser = argparse.ArgumentParser(
        description="Trim leading and trailing silence from generated WAV sound effects."
    )
    parser.add_argument(
        "--root",
        type=Path,
        default=Path("assets/sounds"),
        help="Root sounds directory (default: assets/sounds). Only subdirectories are scanned.",
    )
    parser.add_argument(
        "--dry-run",
        action="store_true",
        help="Preview trimming actions without modifying any files.",
    )
    parser.add_argument(
        "--backup-dir",
        type=Path,
        default=None,
        help="Optional directory to copy original files into before overwriting.",
    )
    parser.add_argument(
        "--include-loops",
        action="store_true",
        help="Also process files whose stem contains '_loop'.",
    )
    parser.add_argument(
        "--pre-ms",
        type=float,
        default=5.0,
        help="Padding kept before the first sound onset in ms (default: 5).",
    )
    parser.add_argument(
        "--post-ms",
        type=float,
        default=35.0,
        help="Padding kept after the last sound decay in ms (default: 35).",
    )
    parser.add_argument(
        "--min-trim-ms",
        type=float,
        default=15.0,
        help="Minimum total ms removed (lead + tail) before modifying a file (default: 15).",
    )
    return parser.parse_args()


def read_pcm16_wav(path: Path) -> tuple[wave._wave_params, array.array]:
    with wave.open(str(path), "rb") as w:
        params = w.getparams()
        if params.comptype != "NONE" or params.sampwidth != 2:
            raise ValueError(
                f"unsupported format (comptype={params.comptype}, sampwidth={params.sampwidth})"
            )
        raw = w.readframes(params.nframes)

    samples = array.array("h")
    samples.frombytes(raw)
    if sys.byteorder == "big":
        samples.byteswap()
    return params, samples


def write_pcm16_wav_atomic(path: Path, params: wave._wave_params, samples: array.array) -> None:
    out_samples = array.array("h", samples)
    if sys.byteorder == "big":
        out_samples.byteswap()

    tmp_path = path.parent / f".{path.name}.tmp.wav"
    try:
        with wave.open(str(tmp_path), "wb") as w:
            w.setnchannels(params.nchannels)
            w.setsampwidth(params.sampwidth)
            w.setframerate(params.framerate)
            w.setcomptype(params.comptype, params.compname)
            w.writeframes(out_samples.tobytes())
        os.replace(tmp_path, path)
    except Exception:
        if tmp_path.exists():
            tmp_path.unlink(missing_ok=True)
        raise


def compute_trim_bounds(
    samples: array.array,
    channels: int,
    sample_rate: int,
    pre_ms: float,
    post_ms: float,
) -> tuple[int, int, float] | None:
    total_frames = len(samples) // channels
    if total_frames == 0:
        return None

    win_frames = max(1, int(round(sample_rate * WINDOW_MS / 1000.0)))
    win_peaks: list[float] = []
    max_peak = 0.0

    for frame_start in range(0, total_frames, win_frames):
        s_start = frame_start * channels
        s_end = min(total_frames, frame_start + win_frames) * channels
        chunk_max = 0
        for val in samples[s_start:s_end]:
            aval = -val if val < 0 else val
            if aval > chunk_max:
                chunk_max = aval
        norm = chunk_max / 32768.0
        win_peaks.append(norm)
        if norm > max_peak:
            max_peak = norm

    if max_peak == 0.0:
        return None

    lead_thr = max(0.008, max_peak * 0.025)
    trail_thr = max(0.004, max_peak * 0.012)

    first_win = next((i for i, p in enumerate(win_peaks) if p >= lead_thr), None)
    if first_win is None:
        return None
    last_win = next(
        (i for i in range(len(win_peaks) - 1, -1, -1) if win_peaks[i] >= trail_thr),
        first_win,
    )

    pre_frames = int(round(sample_rate * max(0.0, pre_ms) / 1000.0))
    post_frames = int(round(sample_rate * max(0.0, post_ms) / 1000.0))

    start_frame = max(0, first_win * win_frames - pre_frames)
    end_frame = min(total_frames, (last_win + 1) * win_frames + post_frames)
    if end_frame <= start_frame:
        return None
    return start_frame, end_frame, max_peak


def apply_fades(
    samples: array.array,
    channels: int,
    sample_rate: int,
    fade_in: bool,
    fade_out: bool,
) -> None:
    total_frames = len(samples) // channels
    if total_frames == 0:
        return

    if fade_in:
        in_frames = min(total_frames, max(1, int(round(sample_rate * FADE_IN_MS / 1000.0))))
        for f in range(in_frames):
            gain = f / float(in_frames)
            base = f * channels
            for c in range(channels):
                samples[base + c] = int(round(samples[base + c] * gain))

    if fade_out:
        out_frames = min(total_frames, max(1, int(round(sample_rate * FADE_OUT_MS / 1000.0))))
        start_f = total_frames - out_frames
        for idx in range(out_frames):
            gain = (out_frames - 1 - idx) / float(out_frames)
            base = (start_f + idx) * channels
            for c in range(channels):
                samples[base + c] = int(round(samples[base + c] * gain))


def discover_targets(root: Path) -> list[Path]:
    root_resolved = root.resolve()
    targets: list[Path] = []
    for path in sorted(root.rglob("*")):
        if not path.is_file():
            continue
        if path.parent.resolve() == root_resolved:
            continue
        if path.suffix.lower() != ".wav":
            continue
        if path.name.startswith("."):
            continue
        targets.append(path)
    return targets


def main() -> int:
    args = parse_args()
    root: Path = args.root
    if not root.is_dir():
        print(f"ERROR: sounds directory not found: {root}", file=sys.stderr)
        return 1

    targets = discover_targets(root)
    if not targets:
        print(f"No subdirectory .wav files found under {root}")
        return 0

    mode = "DRY-RUN" if args.dry_run else "TRIM"
    print(f"[{mode}] Scanning {len(targets)} generated WAV file(s) under {root}/")
    print(f"{'File':52s} {'Original':>8s} {'Trimmed':>8s} {'Lead':>7s} {'Tail':>7s}  Status")
    print("-" * 98)

    trimmed_count = 0
    skipped_loops = 0
    unchanged_count = 0
    warn_count = 0
    total_bytes_saved = 0
    total_ms_saved = 0.0

    for path in targets:
        rel = path.relative_to(root)
        rel_str = rel.as_posix()

        if "_loop" in path.stem.lower() and not args.include_loops:
            skipped_loops += 1
            print(f"{rel_str:52s} {'-':>8s} {'-':>8s} {'-':>7s} {'-':>7s}  skip (loop)")
            continue

        try:
            params, samples = read_pcm16_wav(path)
        except (wave.Error, ValueError, OSError) as exc:
            warn_count += 1
            print(f"{rel_str:52s} {'-':>8s} {'-':>8s} {'-':>7s} {'-':>7s}  warn ({exc})")
            continue

        total_frames = params.nframes
        sr = params.framerate
        ch = params.nchannels
        orig_ms = (total_frames / sr) * 1000.0 if sr else 0.0

        bounds = compute_trim_bounds(samples, ch, sr, args.pre_ms, args.post_ms)
        if bounds is None:
            warn_count += 1
            print(
                f"{rel_str:52s} {orig_ms/1000.0:7.2f}s {'-':>8s} {'-':>7s} {'-':>7s}  warn (silent)"
            )
            continue

        start_frame, end_frame, _peak = bounds
        new_frames = end_frame - start_frame
        new_ms = (new_frames / sr) * 1000.0
        lead_ms = (start_frame / sr) * 1000.0
        tail_ms = ((total_frames - end_frame) / sr) * 1000.0
        removed_ms = lead_ms + tail_ms

        if new_ms < MIN_TRIMMED_MS:
            warn_count += 1
            print(
                f"{rel_str:52s} {orig_ms/1000.0:7.2f}s {new_ms/1000.0:7.2f}s "
                f"{lead_ms:5.0f}ms {tail_ms:5.0f}ms  warn (too short < {MIN_TRIMMED_MS}ms)"
            )
            continue

        if removed_ms < args.min_trim_ms:
            unchanged_count += 1
            print(
                f"{rel_str:52s} {orig_ms/1000.0:7.2f}s {orig_ms/1000.0:7.2f}s "
                f"{lead_ms:5.0f}ms {tail_ms:5.0f}ms  unchanged"
            )
            continue

        bytes_saved = (total_frames - new_frames) * ch * params.sampwidth
        total_bytes_saved += bytes_saved
        total_ms_saved += removed_ms
        trimmed_count += 1

        if not args.dry_run:
            if args.backup_dir is not None:
                backup_path = args.backup_dir / rel
                backup_path.parent.mkdir(parents=True, exist_ok=True)
                shutil.copy2(path, backup_path)

            sliced = array.array("h", samples[start_frame * ch : end_frame * ch])
            apply_fades(
                sliced,
                ch,
                sr,
                fade_in=(start_frame > 0),
                fade_out=(end_frame < total_frames),
            )
            write_pcm16_wav_atomic(path, params, sliced)
            status = "trimmed"
        else:
            status = "would trim"

        print(
            f"{rel_str:52s} {orig_ms/1000.0:7.2f}s {new_ms/1000.0:7.2f}s "
            f"{lead_ms:5.0f}ms {tail_ms:5.0f}ms  {status}"
        )

    print("-" * 98)
    verb = "Would trim" if args.dry_run else "Trimmed"
    print(
        f"{verb}: {trimmed_count} | Unchanged: {unchanged_count} | "
        f"Skipped loops: {skipped_loops} | Warnings: {warn_count}"
    )
    print(
        f"Total saved: {total_ms_saved/1000.0:.2f}s ({total_bytes_saved / (1024 * 1024):.2f} MB)"
    )
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
