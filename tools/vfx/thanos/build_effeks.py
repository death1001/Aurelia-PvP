#!/usr/bin/env python3
"""
Generate and compile all 5 Effekseer 1.70e .efkefc VFX for the Thanos mod
following docs/VFX_WORKFLOW.md:
  1. power_impact  : Power Stone purple shockwave & burst
  2. space_blink   : Space Stone blue-violet rift ring
  3. time_dodge    : Time Stone emerald mandala ring & afterimage flash
  4. reality_clone : Reality Stone crimson distortion wave
  5. snap_burst    : Infinity Snap orange-gold cosmic shockwave & 6-stone sparks

All Effekseer compilation goes through tools/vfx/effekseer_build.py (locked 1.70e).
"""
import math
import subprocess
import sys
from pathlib import Path
from xml.sax.saxutils import escape

from PIL import Image

ROOT = Path(__file__).resolve().parents[3]
EFFEK_DIR = ROOT / "gpt_gemini工作区/模组开发/thanos/src/main/resources/assets/thanos/effeks"
TEX_DIR = EFFEK_DIR / "Texture"
PROJ_DIR = ROOT / "tools/vfx/.work/thanos/projects"
BUILD_TOOL = ROOT / "tools/vfx/effekseer_build.py"


def make_soft_ring(path: Path, size: int = 256):
    img = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    px = img.load()
    c = (size - 1) / 2.0
    for y in range(size):
        for x in range(size):
            r = math.hypot(x - c, y - c) / c
            if r <= 1.0:
                # crisp luminous ring near r=0.72 with soft glow
                ring = math.exp(-((r - 0.72) / 0.11) ** 2)
                inner = 0.25 * math.exp(-((r - 0.45) / 0.16) ** 2)
                a = max(0.0, min(1.0, ring + inner)) * (1.0 - max(0.0, (r - 0.9) / 0.1))
                v = int(min(255, 210 + 45 * ring))
                px[x, y] = (v, v, v, int(a * 255))
    path.parent.mkdir(parents=True, exist_ok=True)
    img.save(path)


def make_radial_glow(path: Path, size: int = 256):
    img = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    px = img.load()
    c = (size - 1) / 2.0
    for y in range(size):
        for x in range(size):
            r = math.hypot(x - c, y - c) / c
            if r <= 1.0:
                a = ((1.0 - r) ** 2.2)
                px[x, y] = (255, 255, 255, int(a * 255))
    path.parent.mkdir(parents=True, exist_ok=True)
    img.save(path)


def make_star_flare(path: Path, size: int = 256):
    img = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    px = img.load()
    c = (size - 1) / 2.0
    for y in range(size):
        for x in range(size):
            dx = (x - c) / c
            dy = (y - c) / c
            r = math.hypot(dx, dy)
            if r <= 1.0:
                core = math.exp(-(r / 0.22) ** 2)
                cross1 = math.exp(-(abs(dy) / 0.06) ** 2) * math.exp(-(abs(dx) / 0.85) ** 2)
                cross2 = math.exp(-(abs(dx) / 0.06) ** 2) * math.exp(-(abs(dy) / 0.85) ** 2)
                a = min(1.0, core + 0.85 * max(cross1, cross2)) * (1.0 - max(0.0, (r - 0.88) / 0.12))
                px[x, y] = (255, 255, 255, int(a * 255))
    path.parent.mkdir(parents=True, exist_ok=True)
    img.save(path)


def pva_vec(x=0.0, y=0.0, z=0.0, dx=0.0, dy=0.0, dz=0.0) -> str:
    def axis(tag, c, d):
        return f"<{tag}><Center>{c:.4f}</Center><Max>{c+d:.4f}</Max><Min>{c-d:.4f}</Min></{tag}>"
    return axis("X", x, dx) + axis("Y", y, dy) + axis("Z", z, dz)


def rgb_block(c, a) -> str:
    r, g, b = c
    def ch(tag, v):
        return f"<{tag}><Center>{v}</Center><Max>{v}</Max><Min>{v}</Min></{tag}>"
    return ch("R", r) + ch("G", g) + ch("B", b) + ch("A", a)


def wrap_project(nodes_xml: str, end_frame: int = 60) -> str:
    return f"""<?xml version="1.0" encoding="utf-8"?>
<EffekseerProject>
  <Root>
    <Name>Root</Name>
    <Children>
{nodes_xml}
    </Children>
  </Root>
  <ToolVersion>1.70e</ToolVersion>
  <Version>3</Version>
  <StartFrame>0</StartFrame>
  <EndFrame>{end_frame}</EndFrame>
  <IsLoop>False</IsLoop>
</EffekseerProject>
"""


def sprite_node(
    name: str,
    texture: str,
    count: int = 1,
    life: int = 30,
    life_var: int = 4,
    gen_time: float = 0.01,
    pos=(0.0, 0.0, 0.0),
    pos_var=(0.0, 0.0, 0.0),
    vel=(0.0, 0.0, 0.0),
    vel_var=(0.0, 0.0, 0.0),
    acc=(0.0, 0.0, 0.0),
    rot=(0.0, 0.0, 0.0),
    rot_vel=(0.0, 0.0, 0.0),
    rot_vel_var=(0.0, 0.0, 0.0),
    scale_start=(0.8, 0.8, 0.8),
    scale_end=(3.2, 3.2, 3.2),
    color_start=(255, 255, 255),
    alpha_start: int = 245,
    color_end=(255, 200, 120),
    alpha_end: int = 190,
    billboard: int = 0,
    blend: int = 2,
    fade_in: int = 2,
    fade_out: int = 10,
) -> str:
    return f"""      <Node>
        <CommonValues>
          <MaxGeneration><Value>{count}</Value></MaxGeneration>
          <Life><Center>{life}</Center><Max>{life+life_var}</Max><Min>{max(1, life-life_var)}</Min></Life>
          <GenerationTime><Center>{gen_time:.4f}</Center><Max>{gen_time:.4f}</Max><Min>{gen_time:.4f}</Min></GenerationTime>
        </CommonValues>
        <LocationValues>
          <Type>1</Type>
          <PVA>
            <Location>{pva_vec(*pos, *pos_var)}</Location>
            <Velocity>{pva_vec(*vel, *vel_var)}</Velocity>
            <Acceleration>{pva_vec(*acc)}</Acceleration>
          </PVA>
        </LocationValues>
        <RotationValues>
          <Type>1</Type>
          <PVA>
            <Rotation>{pva_vec(*rot)}</Rotation>
            <Velocity>{pva_vec(*rot_vel, *rot_vel_var)}</Velocity>
          </PVA>
        </RotationValues>
        <ScalingValues>
          <Type>2</Type>
          <Easing>
            <Start>{pva_vec(*scale_start)}</Start>
            <End>{pva_vec(*scale_end)}</End>
            <StartSpeed>20</StartSpeed>
            <EndSpeed>-20</EndSpeed>
          </Easing>
        </ScalingValues>
        <RendererCommonValues>
          <ColorTexture>{escape(texture)}</ColorTexture>
          <AlphaBlend>{blend}</AlphaBlend>
          <FadeInType>1</FadeInType>
          <FadeIn><Frame>{fade_in}</Frame></FadeIn>
          <FadeOutType>1</FadeOutType>
          <FadeOut><Frame>{fade_out}</Frame></FadeOut>
          <ZWrite>False</ZWrite>
        </RendererCommonValues>
        <DrawingValues>
          <Sprite>
            <Billboard>{billboard}</Billboard>
            <ColorAll>2</ColorAll>
            <ColorAll_Easing>
              <Start>{rgb_block(color_start, alpha_start)}</Start>
              <End>{rgb_block(color_end, alpha_end)}</End>
            </ColorAll_Easing>
          </Sprite>
        </DrawingValues>
        <Name>{escape(name)}</Name>
        <Children />
      </Node>"""


def build_projects() -> dict[str, str]:
    RING = "Texture/ring.png"
    GLOW = "Texture/glow.png"
    STAR = "Texture/star.png"

    PURPLE = (196, 86, 255)
    PURPLE_DEEP = (128, 36, 224)
    BLUE = (76, 178, 255)
    BLUE_DEEP = (46, 88, 245)
    GREEN = (84, 248, 138)
    GREEN_DEEP = (36, 186, 98)
    RED = (255, 78, 92)
    RED_DEEP = (186, 24, 52)
    ORANGE = (255, 168, 56)
    GOLD = (255, 232, 132)
    WHITE = (255, 250, 240)

    projects = {}

    # 1. power_impact (V 键强化攻击 / 力量宝石蓄力命中)
    projects["power_impact"] = wrap_project("\n".join([
        sprite_node("CoreFlash", STAR, count=1, life=20, scale_start=(0.8, 0.8, 0.8), scale_end=(4.2, 4.2, 4.2),
                    color_start=WHITE, color_end=PURPLE, fade_in=1, fade_out=8),
        sprite_node("ShockRing", RING, count=1, life=28, rot=(90.0, 0.0, 0.0), rot_vel=(0.0, 0.0, 4.0),
                    scale_start=(0.6, 0.6, 0.6), scale_end=(5.2, 5.2, 5.2),
                    color_start=PURPLE, color_end=PURPLE_DEEP, billboard=3, fade_in=1, fade_out=10),
        sprite_node("Sparks", GLOW, count=18, life=24, life_var=6, pos_var=(0.3, 0.3, 0.3),
                    vel_var=(0.24, 0.20, 0.24), acc=(0.0, -0.008, 0.0),
                    scale_start=(0.45, 0.45, 0.45), scale_end=(0.08, 0.08, 0.08),
                    color_start=WHITE, color_end=PURPLE_DEEP, fade_in=1, fade_out=8),
    ]), end_frame=40)

    # 2. space_blink (B 键 / 生物闪现起落点)
    projects["space_blink"] = wrap_project("\n".join([
        sprite_node("RiftRingGround", RING, count=1, life=30, pos=(0.0, 0.15, 0.0), rot=(90.0, 0.0, 0.0),
                    rot_vel=(0.0, 0.0, 6.0), scale_start=(0.4, 0.4, 0.4), scale_end=(3.8, 3.8, 3.8),
                    color_start=BLUE, color_end=PURPLE, billboard=3, fade_in=2, fade_out=12),
        sprite_node("RiftRingMid", RING, count=1, life=26, pos=(0.0, 1.4, 0.0), rot=(90.0, 0.0, 0.0),
                    rot_vel=(0.0, 0.0, -7.0), scale_start=(2.6, 2.6, 2.6), scale_end=(0.6, 0.6, 0.6),
                    color_start=WHITE, color_end=BLUE_DEEP, billboard=3, fade_in=1, fade_out=10),
        sprite_node("WarpSparks", STAR, count=16, life=22, life_var=5, pos=(0.0, 1.3, 0.0), pos_var=(0.7, 1.0, 0.7),
                    vel=(0.0, 0.05, 0.0), vel_var=(0.14, 0.08, 0.14),
                    scale_start=(0.55, 0.55, 0.55), scale_end=(0.05, 0.05, 0.05),
                    color_start=BLUE, color_end=PURPLE_DEEP, fade_in=1, fade_out=8),
    ]), end_frame=40)

    # 3. time_dodge (R 键时间宝石预知闪避触发)
    projects["time_dodge"] = wrap_project("\n".join([
        sprite_node("TimeMandalaA", RING, count=1, life=34, pos=(0.0, 1.4, 0.0), rot=(90.0, 0.0, 0.0),
                    rot_vel=(0.0, 0.0, 8.0), scale_start=(0.8, 0.8, 0.8), scale_end=(4.0, 4.0, 4.0),
                    color_start=GREEN, color_end=GREEN_DEEP, billboard=3, fade_in=2, fade_out=12),
        sprite_node("TimeMandalaB", RING, count=1, life=34, pos=(0.0, 1.4, 0.0), rot=(0.0, 0.0, 0.0),
                    rot_vel=(0.0, 0.0, -9.0), scale_start=(0.5, 0.5, 0.5), scale_end=(3.2, 3.2, 3.2),
                    color_start=WHITE, color_end=GREEN, billboard=0, fade_in=2, fade_out=12),
        sprite_node("TimeDust", STAR, count=14, life=26, life_var=5, pos=(0.0, 1.5, 0.0), pos_var=(0.9, 1.1, 0.9),
                    vel=(0.0, 0.06, 0.0), vel_var=(0.08, 0.05, 0.08),
                    scale_start=(0.5, 0.5, 0.5), scale_end=(0.05, 0.05, 0.05),
                    color_start=WHITE, color_end=GREEN_DEEP, fade_in=2, fade_out=10),
    ]), end_frame=45)

    # 4. reality_clone (Z 键现实宝石虚影生成/消散)
    projects["reality_clone"] = wrap_project("\n".join([
        sprite_node("RealityWave", RING, count=1, life=28, pos=(0.0, 1.2, 0.0), rot=(90.0, 0.0, 0.0),
                    rot_vel=(0.0, 0.0, 5.0), scale_start=(0.5, 0.5, 0.5), scale_end=(3.6, 3.6, 3.6),
                    color_start=RED, color_end=RED_DEEP, billboard=3, fade_in=2, fade_out=10),
        sprite_node("CrimsonShards", GLOW, count=18, life=26, life_var=6, pos=(0.0, 1.4, 0.0), pos_var=(0.8, 1.1, 0.8),
                    vel_var=(0.15, 0.12, 0.15), scale_start=(0.6, 0.6, 0.6), scale_end=(0.05, 0.05, 0.05),
                    color_start=RED, color_end=RED_DEEP, fade_in=2, fade_out=10),
    ]), end_frame=40)

    # 5. snap_burst (C 键 & 野生死亡亡语打响指 — 半径 10 格橙金大爆发)
    projects["snap_burst"] = wrap_project("\n".join([
        sprite_node("SnapCore", STAR, count=1, life=30, pos=(0.0, 1.8, 0.0),
                    scale_start=(1.0, 1.0, 1.0), scale_end=(9.5, 9.5, 9.5),
                    color_start=WHITE, color_end=ORANGE, fade_in=1, fade_out=12),
        sprite_node("OuterShockwave", RING, count=1, life=42, pos=(0.0, 0.4, 0.0), rot=(90.0, 0.0, 0.0),
                    rot_vel=(0.0, 0.0, 3.0), scale_start=(1.2, 1.2, 1.2), scale_end=(18.5, 18.5, 18.5),
                    color_start=GOLD, color_end=ORANGE, billboard=3, fade_in=1, fade_out=14),
        sprite_node("MidShockwave", RING, count=1, life=36, pos=(0.0, 1.8, 0.0), rot=(90.0, 0.0, 0.0),
                    rot_vel=(0.0, 0.0, -4.0), scale_start=(0.8, 0.8, 0.8), scale_end=(14.0, 14.0, 14.0),
                    color_start=WHITE, color_end=ORANGE, billboard=3, fade_in=1, fade_out=12),
        sprite_node("OrangeBurstSparks", GLOW, count=36, life=36, life_var=8, pos=(0.0, 1.6, 0.0), pos_var=(0.6, 0.8, 0.6),
                    vel_var=(0.45, 0.28, 0.45), acc=(0.0, -0.006, 0.0),
                    scale_start=(0.85, 0.85, 0.85), scale_end=(0.1, 0.1, 0.1),
                    color_start=GOLD, color_end=ORANGE, fade_in=1, fade_out=12),
    ]), end_frame=55)

    return projects


def main():
    TEX_DIR.mkdir(parents=True, exist_ok=True)
    PROJ_DIR.mkdir(parents=True, exist_ok=True)
    make_soft_ring(TEX_DIR / "ring.png")
    make_radial_glow(TEX_DIR / "glow.png")
    make_star_flare(TEX_DIR / "star.png")

    # Copy textures beside projects so Effekseer resolves relative Texture/* paths cleanly
    proj_tex_dir = PROJ_DIR / "Texture"
    proj_tex_dir.mkdir(parents=True, exist_ok=True)
    for png in TEX_DIR.glob("*.png"):
        (proj_tex_dir / png.name).write_bytes(png.read_bytes())

    projects = build_projects()
    for name, xml_text in projects.items():
        efkproj = PROJ_DIR / f"{name}.efkproj"
        efkefc = EFFEK_DIR / f"{name}.efkefc"
        efkproj.write_text(xml_text, encoding="utf-8")
        subprocess.run(
            [sys.executable, str(BUILD_TOOL), "export", str(efkproj), str(efkefc)],
            check=True,
        )
    print(f"Compiled {len(projects)} Thanos Effekseer 1.70e effects into {EFFEK_DIR}")


if __name__ == "__main__":
    main()
