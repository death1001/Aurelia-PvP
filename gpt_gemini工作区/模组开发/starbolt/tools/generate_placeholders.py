"""Zero-dependency placeholder PNG generator for Starbolt Repeater."""
import math
import os
import struct
import zlib

ROOT = os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))),
                    "src", "main", "resources", "assets", "starbolt", "textures")


def write_png(path, w, h, pixels):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    raw = bytearray()
    for y in range(h):
        raw.append(0)
        for x in range(w):
            r, g, b, a = pixels[y * w + x]
            raw.extend((r, g, b, a))

    def chunk(tag, data):
        return struct.pack(">I", len(data)) + tag + data + struct.pack(">I", zlib.crc32(tag + data) & 0xFFFFFFFF)

    ihdr = struct.pack(">IIBBBBB", w, h, 8, 6, 0, 0, 0)
    png = b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", ihdr) + chunk(b"IDAT", zlib.compress(bytes(raw), 9)) + chunk(b"IEND", b"")
    with open(path, "wb") as f:
        f.write(png)


def make_crossbow_atlas():
    w, h = 32, 32
    px = [(29, 41, 61, 255)] * (w * h)
    for y in range(h):
        for x in range(w):
            if y < 8 and x < 24:
                # Deep mithril stock
                c = (34, 49, 74, 255) if (x + y) % 4 else (46, 66, 98, 255)
            elif 8 <= y < 16 and x < 24:
                # Cyan-edged rail
                c = (52, 74, 108, 255) if y not in (8, 15) else (77, 247, 212, 255)
            elif 16 <= y < 24 and 16 <= x < 24:
                # Glowing energy core
                d = math.hypot(x - 19.5, y - 19.5)
                c = (210, 255, 248, 255) if d < 2.2 else (77, 247, 212, 255)
            elif x >= 24 and y < 8:
                # Energy string
                c = (150, 255, 240, 255)
            elif x >= 24 and 16 <= y < 24:
                # Gold trim
                c = (255, 224, 102, 255) if (x + y) % 2 == 0 else (218, 172, 58, 255)
            elif y >= 24:
                # Dark grip
                c = (22, 28, 42, 255) if y % 2 == 0 else (34, 42, 60, 255)
            else:
                # Bow limbs
                c = (40, 62, 92, 255) if (x % 3) else (77, 247, 212, 255)
            px[y * w + x] = c
    write_png(os.path.join(ROOT, "item", "starbolt_crossbow.png"), w, h, px)


def make_arrow_tex():
    w, h = 32, 16
    px = [(0, 0, 0, 0)] * (w * h)
    for y in range(h):
        for x in range(w):
            cy = abs(y - 3.5)
            if y < 8:
                if x >= 24:
                    # Arrow head
                    half = max(0.0, (31 - x) * 0.45)
                    if cy <= half:
                        px[y * w + x] = (255, 255, 255, 255) if cy < 0.8 else (77, 247, 212, 235)
                elif x >= 4:
                    # Glowing shaft
                    if cy <= 0.9:
                        px[y * w + x] = (255, 255, 255, 255)
                    elif cy <= 1.8:
                        px[y * w + x] = (77, 247, 212, 180)
                else:
                    # Fletching / wake
                    if cy <= 2.5:
                        px[y * w + x] = (255, 224, 102, int(200 * (x + 1) / 4))
    write_png(os.path.join(ROOT, "entity", "starbolt_arrow.png"), w, h, px)


def make_radial_fx(name, fn):
    w, h = 64, 64
    px = [(0, 0, 0, 0)] * (w * h)
    for y in range(h):
        for x in range(w):
            nx = (x + 0.5) / w * 2.0 - 1.0
            ny = (y + 0.5) / h * 2.0 - 1.0
            r = math.hypot(nx, ny)
            ang = math.atan2(ny, nx)
            px[y * w + x] = fn(r, ang)
    write_png(os.path.join(ROOT, "effect", name), w, h, px)


def make_icon(name, color_main, shape):
    w, h = 48, 48
    px = [(0, 0, 0, 0)] * (w * h)
    for y in range(h):
        for x in range(w):
            nx = (x + 0.5) / w * 2.0 - 1.0
            ny = (y + 0.5) / h * 2.0 - 1.0
            r = math.hypot(nx, ny)
            hit = False
            if shape == "slide":
                # Double chevron arrows pointing right
                d1 = abs(abs(ny) - (0.55 - nx * 0.7))
                d2 = abs(abs(ny) - (0.10 - nx * 0.7))
                hit = (abs(ny) < 0.55 and (d1 < 0.14 or d2 < 0.14))
            elif shape == "tether":
                # Concentric ring + crosshairs
                hit = (0.52 <= r <= 0.72) or (r <= 0.22) or (r <= 0.75 and (abs(nx) < 0.08 or abs(ny) < 0.08))
            elif shape == "overdrive":
                # 4-point star + outer halo
                star = abs(nx) * 0.35 + abs(ny) < 0.72 or abs(ny) * 0.35 + abs(nx) < 0.72
                hit = (star and r < 0.78) or (0.76 <= r <= 0.86)
            if hit:
                px[y * w + x] = color_main
            elif r < 0.88:
                px[y * w + x] = (color_main[0], color_main[1], color_main[2], 32)
    write_png(os.path.join(ROOT, "gui", name), w, h, px)


def main():
    make_crossbow_atlas()
    make_arrow_tex()

    make_radial_fx("ring.png", lambda r, a: (255, 255, 255, int(235 * max(0.0, 1.0 - abs(r - 0.82) / 0.14)))
                   if 0.68 <= r <= 0.96 else ((255, 255, 255, 90) if 0.45 <= r <= 0.52 else (0, 0, 0, 0)))

    make_radial_fx("tether.png", lambda r, a: (255, 255, 255, 230)
                   if (0.84 <= r <= 0.94 or 0.40 <= r <= 0.48 or (r < 0.9 and abs(math.sin(a * 4)) < 0.09))
                   else ((255, 255, 255, 36) if r < 0.84 else (0, 0, 0, 0)))

    make_radial_fx("burst.png", lambda r, a: (255, 255, 255, int(255 * max(0.0, 1.0 - r)))
                   if r < 0.95 and (r < 0.35 or abs(math.cos(a * 4)) > 0.72) else (0, 0, 0, 0))

    make_radial_fx("trail.png", lambda r, a: (255, 255, 255, int(190 * max(0.0, 1.0 - r)))
                   if r < 0.92 else (0, 0, 0, 0))

    make_icon("slide.png", (77, 247, 212, 255), "slide")
    make_icon("tether.png", (175, 130, 255, 255), "tether")
    make_icon("overdrive.png", (255, 224, 102, 255), "overdrive")
    print("Generated Starbolt placeholder textures in", ROOT)


if __name__ == "__main__":
    main()
