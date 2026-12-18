#!/usr/bin/env python3
"""Convert an original wallpaper to the unit test's cropped ARGB fixture (macOS)."""
import argparse
from pathlib import Path
import struct
import subprocess
from tempfile import TemporaryDirectory


def sample_wallpaper(source, output, aspect):
    with TemporaryDirectory() as temp:
        bitmap = Path(temp) / "source.bmp"
        subprocess.run(
            ["sips", "-s", "format", "bmp", str(source), "--out", str(bitmap)],
            check=True, stdout=subprocess.DEVNULL,
        )
        data = bitmap.read_bytes()

    start, = struct.unpack_from("<I", data, 10)
    width, signed_height, _, bits, compression = struct.unpack_from("<iiHHI", data, 18)
    if bits not in (24, 32) or compression:
        raise ValueError("Expected an uncompressed RGB bitmap from sips")
    height = abs(signed_height)
    stride = (width * (bits // 8) + 3) // 4 * 4
    crop_width = min(width, height * aspect)
    crop_height = min(height, width / aspect)
    target_width = max(1, round(192 * crop_width / max(crop_width, crop_height)))
    target_height = max(1, round(192 * crop_height / max(crop_width, crop_height)))
    result = bytearray(struct.pack(">II", target_width, target_height))
    for y in range(target_height):
        row = int((height - crop_height) / 2 + (y + .5) * crop_height / target_height)
        if signed_height > 0:
            row = height - row - 1
        for x in range(target_width):
            column = int((width - crop_width) / 2 + (x + .5) * crop_width / target_width)
            offset = start + row * stride + column * (bits // 8)
            blue, green, red = data[offset:offset + 3]
            result.extend((255, red, green, blue))
    output.write_bytes(result)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("source", type=Path)
    parser.add_argument("output", type=Path)
    parser.add_argument("--aspect", type=float, default=709 / 1536)
    args = parser.parse_args()
    if args.aspect <= 0:
        parser.error("--aspect must be positive")
    sample_wallpaper(args.source, args.output, args.aspect)
