#!/usr/bin/env python3
"""Build the jpackage icons for Windows (.ico) and macOS (.icns) from the rendered app PNGs.

Usage: python3 tools/make_icons.py [icons_dir] [packaging_dir]
  icons_dir      default src/main/resources/com/chrono/task/icons (app-icon-<size>.png, 16 to 1024 px,
                 see CLAUDE.md to re-render)
  packaging_dir  default src/packaging

Writes <packaging_dir>/windows/chrono-task-ai.ico and <packaging_dir>/macos/chrono-task-ai.icns.
Both formats embed the PNG files as-is (ICO with PNG entries: Windows Vista+; ICNS PNG types: macOS 10.7+),
so only the Python standard library is needed.
"""
import struct
import sys
from pathlib import Path

ICO_SIZES = [16, 24, 32, 48, 64, 128, 256]

# ICNS element type -> source PNG size (the @2x types reuse the double-size PNG)
ICNS_TYPES = [
    (b"icp4", 16), (b"icp5", 32), (b"icp6", 64),
    (b"ic07", 128), (b"ic08", 256), (b"ic09", 512),
    (b"ic11", 32), (b"ic12", 64), (b"ic13", 256), (b"ic14", 512), (b"ic10", 1024),
]

PNG_SIGNATURE = b"\x89PNG\r\n\x1a\n"


def read_png(icons_dir: Path, size: int) -> bytes:
    data = (icons_dir / f"app-icon-{size}.png").read_bytes()
    if not data.startswith(PNG_SIGNATURE):
        raise ValueError(f"app-icon-{size}.png is not a PNG file")
    width, height = struct.unpack(">II", data[16:24])
    if (width, height) != (size, size):
        raise ValueError(f"app-icon-{size}.png is {width}x{height}, expected {size}x{size}")
    return data


def build_ico(icons_dir: Path) -> bytes:
    images = [(size, read_png(icons_dir, size)) for size in ICO_SIZES]
    header = struct.pack("<HHH", 0, 1, len(images))
    offset = len(header) + 16 * len(images)
    entries, payload = b"", b""
    for size, png in images:
        dim = 0 if size >= 256 else size  # 0 means 256
        entries += struct.pack("<BBBBHHII", dim, dim, 0, 0, 1, 32, len(png), offset + len(payload))
        payload += png
    return header + entries + payload


def build_icns(icons_dir: Path) -> bytes:
    body = b""
    for icon_type, size in ICNS_TYPES:
        png = read_png(icons_dir, size)
        body += icon_type + struct.pack(">I", 8 + len(png)) + png
    return b"icns" + struct.pack(">I", 8 + len(body)) + body


def main() -> None:
    root = Path(__file__).resolve().parent.parent
    icons_dir = Path(sys.argv[1]) if len(sys.argv) > 1 else root / "src/main/resources/com/chrono/task/icons"
    packaging_dir = Path(sys.argv[2]) if len(sys.argv) > 2 else root / "src/packaging"

    ico = packaging_dir / "windows" / "chrono-task-ai.ico"
    icns = packaging_dir / "macos" / "chrono-task-ai.icns"
    ico.parent.mkdir(parents=True, exist_ok=True)
    icns.parent.mkdir(parents=True, exist_ok=True)
    ico.write_bytes(build_ico(icons_dir))
    icns.write_bytes(build_icns(icons_dir))
    print(f"Wrote {ico} and {icns}")


if __name__ == "__main__":
    main()
