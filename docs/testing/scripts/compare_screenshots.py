#!/usr/bin/env python3
"""
HisWord Screenshot Validation & Pixel-Diff Regression Tool.

Works with Pillow (PIL) when available AND falls back to a built-in pure-Python
PNG IHDR/IDAT zlib parser so real dimension, non-blank entropy, and pixel-delta
validation work out-of-the-box with zero external dependencies.
"""

import argparse
import shutil
import struct
import sys
import zlib
from pathlib import Path

try:
    from PIL import Image, ImageChops
except ImportError:
    Image = None
    ImageChops = None


def _parse_png_pure(img_path: Path) -> tuple[int, int, bytes]:
    """Pure-Python PNG reader returning (width, height, raw_decompressed_scanlines)."""
    data = img_path.read_bytes()
    if len(data) < 33 or data[:8] != b"\x89PNG\r\n\x1a\n":
        raise ValueError("Invalid PNG signature")
    pos = 8
    width = height = 0
    idat_parts: list[bytes] = []
    while pos + 8 <= len(data):
        length, chunk_type = struct.unpack(">I4s", data[pos : pos + 8])
        pos += 8
        chunk_data = data[pos : pos + length]
        pos += length + 4  # skip CRC
        if chunk_type == b"IHDR":
            width, height = struct.unpack(">II", chunk_data[:8])
        elif chunk_type == b"IDAT":
            idat_parts.append(chunk_data)
        elif chunk_type == b"IEND":
            break
    if width <= 0 or height <= 0 or not idat_parts:
        raise ValueError("Malformed PNG chunks")
    raw = zlib.decompress(b"".join(idat_parts))
    return width, height, raw


def check_not_blank(img_path: Path) -> tuple[bool, str]:
    """Verify screenshot is a valid non-blank image (not white-screen / black-screen)."""
    if not img_path.exists() or img_path.stat().st_size < 1024:
        return False, f"File missing or too small ({img_path.stat().st_size if img_path.exists() else 0} bytes)"

    if Image is not None:
        with Image.open(img_path) as img:
            rgb = img.convert("RGB")
            thumb = rgb.resize((160, 160))
            colors = thumb.getcolors(maxcolors=25600)
            distinct = len(colors) if colors is not None else 25600
            if distinct < 8:
                return False, f"Likely blank/solid screen (only {distinct} distinct colors)"
            return True, f"{img.width}x{img.height}, {distinct} colors"

    # Pure-Python PNG validation (no Pillow required)
    try:
        w, h, raw = _parse_png_pure(img_path)
    except Exception as exc:
        return False, f"PNG parse error: {exc}"

    step = max(1, len(raw) // 8192)
    sample = raw[::step]
    distinct_bytes = len(set(sample))
    if distinct_bytes < 8:
        return False, f"Likely blank/solid screen ({w}x{h}, only {distinct_bytes} distinct byte values)"
    return True, f"{w}x{h}, {distinct_bytes} distinct sample levels"


def compare_pair(current_path: Path, baseline_path: Path, threshold: float) -> tuple[int, str]:
    ok, info = check_not_blank(current_path)
    if not ok:
        return 1, f"BLANK/INVALID: {info}"

    if not baseline_path.exists():
        return 2, f"Baseline missing: {baseline_path}"

    if Image is not None:
        with Image.open(current_path) as cur_raw, Image.open(baseline_path) as base_raw:
            cur = cur_raw.convert("RGB")
            base = base_raw.convert("RGB")

            if cur.size != base.size:
                return 1, f"Size mismatch: {cur.size} vs baseline {base.size}"

            diff = ImageChops.difference(cur, base)
            hist = diff.histogram()
            total_delta = 0
            for channel in range(3):
                offset = channel * 256
                for val in range(256):
                    total_delta += val * hist[offset + val]

            max_delta = cur.width * cur.height * 3 * 255
            diff_ratio = total_delta / max_delta if max_delta else 0.0

            if diff_ratio <= threshold:
                return 0, f"diff={diff_ratio * 100:.3f}% <= {threshold * 100:.2f}% ({info})"

            diff_out = current_path.with_name(current_path.stem + "_DIFF.png")
            diff.save(diff_out)
            return 1, f"diff={diff_ratio * 100:.3f}% > {threshold * 100:.2f}% (saved {diff_out.name})"

    # Pure-Python PNG comparison
    cw, ch, craw = _parse_png_pure(current_path)
    bw, bh, braw = _parse_png_pure(baseline_path)
    if (cw, ch) != (bw, bh):
        return 1, f"Size mismatch: {(cw, ch)} vs baseline {(bw, bh)}"
    if craw == braw:
        return 0, f"diff=0.000% <= {threshold * 100:.2f}% ({info})"

    n = min(len(craw), len(braw))
    step = max(1, n // 50000)
    delta = sum(abs(craw[i] - braw[i]) for i in range(0, n, step))
    samples = (n + step - 1) // step
    diff_ratio = delta / (samples * 255) if samples else 0.0
    if diff_ratio <= threshold:
        return 0, f"diff={diff_ratio * 100:.3f}% <= {threshold * 100:.2f}% ({info})"
    return 1, f"diff={diff_ratio * 100:.3f}% > {threshold * 100:.2f}% ({info})"


def init_baselines(target_dir: Path) -> int:
    baseline_dir = target_dir / "baseline"
    baseline_dir.mkdir(parents=True, exist_ok=True)
    pngs = sorted(p for p in target_dir.glob("*.png") if not p.name.endswith("_DIFF.png"))
    if not pngs:
        print(f"No screenshots found in {target_dir}")
        return 1
    copied = 0
    for png in pngs:
        ok, info = check_not_blank(png)
        if not ok:
            print(f"[FAIL] Refusing to baseline blank screenshot {png.name}: {info}")
            return 1
        shutil.copy2(png, baseline_dir / png.name)
        copied += 1
        print(f"[BASELINE] {png.name} ({info})")
    print(f"Initialized {copied} baseline(s) in {baseline_dir}")
    return 0


def verify_dir(target_dir: Path, threshold: float) -> int:
    baseline_dir = target_dir / "baseline"
    pngs = sorted(p for p in target_dir.glob("*.png") if not p.name.endswith("_DIFF.png"))
    if not pngs:
        print(f"No screenshots found in {target_dir}")
        return 1

    passed = 0
    failed = 0
    for png in pngs:
        code, msg = compare_pair(png, baseline_dir / png.name, threshold)
        if code == 0:
            passed += 1
            print(f"[PASS] {png.name}: {msg}")
        else:
            failed += 1
            print(f"[FAIL] {png.name}: {msg}")

    print(f"\nSummary ({target_dir}): Passed={passed} Failed={failed} Total={passed + failed}")
    return 0 if failed == 0 else 1


def main() -> int:
    parser = argparse.ArgumentParser(description="HisWord screenshot regression validator")
    parser.add_argument("--init-baselines", action="store_true", help="Copy valid PNGs to baseline/")
    parser.add_argument("--verify-dir", type=Path, help="Verify all PNGs in directory against baseline/")
    parser.add_argument("--dir", type=Path, help="Directory for --init-baselines")
    parser.add_argument("--threshold", type=float, default=0.015, help="Max allowed mean diff ratio (default 0.015)")
    parser.add_argument("current", nargs="?", type=Path)
    parser.add_argument("baseline", nargs="?", type=Path)
    args = parser.parse_args()

    if args.init_baselines:
        if not args.dir:
            print("--dir is required with --init-baselines")
            return 2
        return init_baselines(args.dir)

    if args.verify_dir:
        return verify_dir(args.verify_dir, args.threshold)

    if args.current and args.baseline:
        code, msg = compare_pair(args.current, args.baseline, args.threshold)
        print(f"[{'PASS' if code == 0 else 'FAIL'}] {args.current.name}: {msg}")
        return code

    parser.print_help()
    return 2


if __name__ == "__main__":
    sys.exit(main())
