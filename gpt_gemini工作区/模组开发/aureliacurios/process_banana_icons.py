import os
from collections import deque
from PIL import Image, ImageDraw, ImageFilter

ARTIFACT_DIR = r"C:\Users\hongjiuge061229\.gemini\antigravity\brain\5e8aa280-0e51-4948-8c08-ea273158568c"
OUT_DIR = os.path.join(
    os.path.dirname(os.path.abspath(__file__)),
    "src", "main", "resources", "assets", "aureliacurios", "textures", "item"
)
os.makedirs(OUT_DIR, exist_ok=True)


def is_bg_pixel(r, g, b, mode="green"):
    if mode == "green":
        # Strong green screen detector: green dominates both red and blue significantly
        return (g > 140 and g - max(r, b) > 55) or (g > 95 and g > r * 1.45 and g > b * 1.45)
    else:
        # Magenta screen detector (#FF00FF): red and blue dominate green
        return (r > 135 and b > 135 and min(r, b) - g > 55) or (min(r, b) > 95 and g < min(r, b) * 0.68)


def chroma_key_floodfill(img, mode="green", target_size=64, fill_ratio=0.88, clear_interior_holes=True):
    rgba = img.convert("RGBA")
    w, h = rgba.size
    pix = rgba.load()

    visited = [[False] * w for _ in range(h)]
    q = deque()

    # Seed from all four borders
    for x in range(w):
        for y in (0, h - 1):
            r, g, b, a = pix[x, y]
            if is_bg_pixel(r, g, b, mode):
                visited[y][x] = True
                q.append((x, y))
    for y in range(h):
        for x in (0, w - 1):
            if not visited[y][x]:
                r, g, b, a = pix[x, y]
                if is_bg_pixel(r, g, b, mode):
                    visited[y][x] = True
                    q.append((x, y))

    # Flood fill background
    while q:
        cx, cy = q.popleft()
        pix[cx, cy] = (0, 0, 0, 0)
        for dx, dy in ((-1, 0), (1, 0), (0, -1), (0, 1)):
            nx, ny = cx + dx, cy + dy
            if 0 <= nx < w and 0 <= ny < h and not visited[ny][nx]:
                r, g, b, a = pix[nx, ny]
                if is_bg_pixel(r, g, b, mode):
                    visited[ny][nx] = True
                    q.append((nx, ny))

    # Also remove isolated interior chromakey holes (e.g. inside ring/chain/belt loops)
    if clear_interior_holes:
        for y in range(1, h - 1):
            for x in range(1, w - 1):
                r, g, b, a = pix[x, y]
                if a == 0:
                    continue
                if mode == "green" and g > 175 and r < 95 and b < 95:
                    pix[x, y] = (0, 0, 0, 0)
                elif mode == "magenta" and r > 190 and b > 190 and g < 80:
                    pix[x, y] = (0, 0, 0, 0)

    # 2-pass edge despill & anti-fringe cleanup
    for _ in range(2):
        to_clean = []
        for y in range(h):
            for x in range(w):
                r, g, b, a = pix[x, y]
                if a == 0:
                    continue
                # Check if adjacent to transparent
                adj_trans = False
                for dx, dy in ((-1, 0), (1, 0), (0, -1), (0, 1)):
                    nx, ny = x + dx, y + dy
                    if 0 <= nx < w and 0 <= ny < h and pix[nx, ny][3] == 0:
                        adj_trans = True
                        break
                if adj_trans:
                    if mode == "green" and g > max(r, b) + 18:
                        # If mostly green fringe, drop alpha; otherwise despill green channel
                        if g - max(r, b) > 42:
                            to_clean.append((x, y, (0, 0, 0, 0)))
                        else:
                            new_g = min(g, int((r + b) * 0.5))
                            to_clean.append((x, y, (r, new_g, b, int(a * 0.85))))
                    elif mode == "magenta" and min(r, b) > g + 18:
                        if min(r, b) - g > 42:
                            to_clean.append((x, y, (0, 0, 0, 0)))
                        else:
                            cap = max(g + 12, int((r + b) * 0.4))
                            to_clean.append((x, y, (min(r, cap), g, min(b, cap), int(a * 0.85))))
        for x, y, col in to_clean:
            pix[x, y] = col

    # Crop to non-transparent bounding box
    bbox = rgba.getbbox()
    if not bbox:
        raise RuntimeError("Empty image after chroma keying!")
    cropped = rgba.crop(bbox)
    cw, ch = cropped.size

    # Scale cleanly into target_size x target_size centered with padding
    max_dim = int(round(target_size * fill_ratio))
    scale = min(max_dim / cw, max_dim / ch)
    nw = max(1, int(round(cw * scale)))
    nh = max(1, int(round(ch * scale)))
    resized = cropped.resize((nw, nh), Image.Resampling.LANCZOS)

    # Light alpha threshold cleanup to prevent dirty 1-2% alpha halo in Minecraft item/generated
    rpix = resized.load()
    for y in range(nh):
        for x in range(nw):
            r, g, b, a = rpix[x, y]
            if a < 48:
                rpix[x, y] = (0, 0, 0, 0)
            elif a > 220:
                rpix[x, y] = (r, g, b, 255)

    canvas = Image.new("RGBA", (target_size, target_size), (0, 0, 0, 0))
    ox = (target_size - nw) // 2
    oy = (target_size - nh) // 2
    canvas.alpha_composite(resized, (ox, oy))
    return canvas


def split_2x2(path):
    img = Image.open(path)
    w, h = img.size
    hw, hh = w // 2, h // 2
    return [
        img.crop((0, 0, hw, hh)),       # top-left
        img.crop((hw, 0, w, hh)),       # top-right
        img.crop((0, hh, hw, h)),       # bottom-left
        img.crop((hw, hh, w, h)),       # bottom-right
    ]


def main():
    processed = []

    # 1. Single icons already generated
    singles = [
        ("thunder_verdict_ring", "thunder_verdict_ring_1798123710267.jpg", "green"),
        ("shieldbreaker_knuckles", "shieldbreaker_knuckles_1798123709292.jpg", "green"),
    ]
    for item_id, fname, mode in singles:
        src_path = os.path.join(ARTIFACT_DIR, fname)
        if os.path.exists(src_path):
            icon = chroma_key_floodfill(Image.open(src_path), mode=mode, target_size=64)
            icon.save(os.path.join(OUT_DIR, f"{item_id}.png"))
            processed.append((item_id, icon))

    # 2. 2x2 Sheets (A, B, C, D)
    sheets = [
        ("rpg_items_grid_1798123760794.jpg", "green", [
            ("bloodhunt_ring", True),
            ("timesand_bracelet", True),
            ("astral_echo_bracelet", True),
            ("flamechain_gauntlets", False),
        ]),
        ("rpg_relic_icons_grid_1798156883723.jpg", "green", [
            ("arrowward_brooch", False),
            ("azure_mirror_emblem", False),
            ("desperation_heartlock", True),
            ("shadowseer_circlet", True),
        ]),
        ("rpg_armor_accessories_sheet_1798156914534.jpg", "green", [
            ("starvault_crown", True),
            ("windrider_cape", False),
            ("meteor_warcloak", False),
            ("arcane_engine_belt", True),
        ]),
        ("rpg_items_spritesheet_4x_1798156945746.jpg", "magenta", [
            ("purity_pendant", True),
            ("purifier_belt", True),
            ("hyper_morph_core", False),
            ("concord_sigil", True),
        ]),
    ]
    for fname, mode, specs in sheets:
        sheet_path = os.path.join(ARTIFACT_DIR, fname)
        if os.path.exists(sheet_path):
            quads = split_2x2(sheet_path)
            for (item_id, clear_holes), qimg in zip(specs, quads):
                icon = chroma_key_floodfill(qimg, mode=mode, target_size=64, clear_interior_holes=clear_holes)
                icon.save(os.path.join(OUT_DIR, f"{item_id}.png"))
                processed.append((item_id, icon))

    # 3. Final 1x2 horizontal sheet (charms)
    charms_sheet = os.path.join(ARTIFACT_DIR, "bounty_and_phantom_charms_sheet_1798175259923.jpg")
    if os.path.exists(charms_sheet):
        cimg = Image.open(charms_sheet)
        cw, ch = cimg.size
        halves = [cimg.crop((0, 0, cw // 2, ch)), cimg.crop((cw // 2, 0, cw, ch))]
        for (item_id, clear_holes), himg in zip([("crimson_bounty_charm", True), ("phantom_decoy_charm", False)], halves):
            icon = chroma_key_floodfill(himg, mode="green", target_size=64, clear_interior_holes=clear_holes)
            icon.save(os.path.join(OUT_DIR, f"{item_id}.png"))
            processed.append((item_id, icon))

    # Generate visual verification sheet for all 20 processed Banana icons
    cols = 5
    rows = (len(processed) + cols - 1) // cols
    cell = 152
    sheet = Image.new("RGBA", (cols * cell, rows * cell), (30, 32, 40, 255))
    draw = ImageDraw.Draw(sheet)
    for idx, (item_id, icon) in enumerate(processed):
        r, c = divmod(idx, cols)
        x0, y0 = c * cell, r * cell
        draw.rectangle([x0 + 6, y0 + 6, x0 + cell - 6, y0 + cell - 6], fill=(50, 52, 64, 255), outline=(140, 145, 165, 255), width=2)
        scaled = icon.resize((128, 128), Image.Resampling.NEAREST)
        sheet.alpha_composite(scaled, (x0 + 12, y0 + 6))
        draw.text((x0 + 10, y0 + cell - 18), item_id[:20], fill=(240, 240, 248, 255))

    preview = os.path.join(ARTIFACT_DIR, "scratch", "banana_keyed_preview.png")
    sheet.save(preview)
    print(f"Processed {len(processed)} Nano Banana icons -> {OUT_DIR}")
    print(f"Preview saved -> {preview}")


if __name__ == "__main__":
    main()
