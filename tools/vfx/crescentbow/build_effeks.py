#!/usr/bin/env python3
"""Generate and compile all 7 Effekseer 1.70e .efkefc VFX for crescentbow.

Note: Effekseer runs at 60 FPS (not MC 20 TPS), so 30 frames = 0.5s, 60 frames = 1.0s.
To keep effects vivid during expansion without double-fading, Color_Easing keeps alpha
high (210-255) and FadeOut handles the clean tail fade-out.
"""

import re
import subprocess
import sys
from pathlib import Path
from xml.sax.saxutils import escape

ROOT = Path(__file__).resolve().parents[3]
EFFEK_DIR = ROOT / "gpt_gemini工作区/模组开发/crescentbow/src/main/resources/assets/crescentbow/effeks"
PROJ_DIR = Path("D:/MC_VFX_Tools/downloads/crescentbow_efkproj")
BUILD_TOOL = ROOT / "tools/vfx/effekseer_build.py"

# Palette tuned for vivid readability in daylight + Oculus shaders
GOLD = (255, 206, 86)
GOLD_DEEP = (245, 162, 42)
ICE = (92, 226, 255)
ICE_DEEP = (46, 152, 255)
MINT = (102, 255, 218)
VIOLET = (182, 118, 255)
VIOLET_DEEP = (128, 68, 240)
WHITE_WARM = (255, 248, 228)


def pva_vec(x=0.0, y=0.0, z=0.0, dx=0.0, dy=0.0, dz=0.0) -> str:
    def axis(tag, c, d):
        return f"<{tag}><Center>{c:.4f}</Center><Max>{c+d:.4f}</Max><Min>{c-d:.4f}</Min></{tag}>"
    return axis("X", x, dx) + axis("Y", y, dy) + axis("Z", z, dz)


def rgb_block(c, a) -> str:
    r, g, b = c
    def ch(tag, v):
        return f"<{tag}><Center>{v}</Center><Max>{v}</Max><Min>{v}</Min></{tag}>"
    return ch("R", r) + ch("G", g) + ch("B", b) + ch("A", a)


def wrap_project(nodes_xml: str, end_frame: int = 80) -> str:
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
    life: int = 36,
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
    scale_end=(3.0, 3.0, 3.0),
    color_start=GOLD,
    alpha_start: int = 245,
    color_end=GOLD_DEEP,
    alpha_end: int = 210,
    billboard: int = 0,  # 0=Billboard, 1=RotatedBillboard, 2=YAxisFixed, 3=Fixed
    blend: int = 2,      # 1=Alpha, 2=Additive
    fade_in: int = 2,
    fade_out: int = 12,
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


def model_node(
    name: str,
    model_path: str,
    texture: str,
    life: int = 34,
    pos=(0.0, 0.0, 0.0),
    vel=(0.0, 0.0, 0.0),
    rot=(0.0, 0.0, 0.0),
    rot_vel=(0.0, 0.0, 0.0),
    scale_start=(0.8, 0.8, 0.8),
    scale_end=(2.8, 2.8, 2.8),
    color_start=GOLD,
    alpha_start: int = 235,
    color_end=GOLD_DEEP,
    alpha_end: int = 195,
    blend: int = 2,
    culling: int = 2,  # 2=Double-sided
    fade_in: int = 2,
    fade_out: int = 12,
) -> str:
    return f"""      <Node>
        <CommonValues>
          <MaxGeneration><Value>1</Value></MaxGeneration>
          <Life><Center>{life}</Center><Max>{life}</Max><Min>{life}</Min></Life>
        </CommonValues>
        <LocationValues>
          <Type>1</Type>
          <PVA>
            <Location>{pva_vec(*pos)}</Location>
            <Velocity>{pva_vec(*vel)}</Velocity>
          </PVA>
        </LocationValues>
        <RotationValues>
          <Type>1</Type>
          <PVA>
            <Rotation>{pva_vec(*rot)}</Rotation>
            <Velocity>{pva_vec(*rot_vel)}</Velocity>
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
          <Type>5</Type>
          <Model>
            <Model>{escape(model_path)}</Model>
            <Culling>{culling}</Culling>
            <Color>2</Color>
            <Color_Easing>
              <Start>{rgb_block(color_start, alpha_start)}</Start>
              <End>{rgb_block(color_end, alpha_end)}</End>
            </Color_Easing>
          </Model>
        </DrawingValues>
        <Name>{escape(name)}</Name>
        <Children />
      </Node>"""


def build_all() -> dict[str, str]:
    effects: dict[str, str] = {}

    # 1. perfect_release: Bold golden shockwave cone + dual muzzle rune rings + forward starlight sparks
    effects["perfect_release"] = wrap_project("\n".join([
        model_node(
            "ShockConeBase", "models/shock_cone.efkmodel", "textures/slash.png",
            life=34, pos=(0, 0, 0.2), vel=(0, 0, 0.08), rot_vel=(0, 0, 10),
            scale_start=(0.75, 0.75, 0.55), scale_end=(2.4, 2.4, 2.6),
            color_start=GOLD_DEEP, alpha_start=190, color_end=GOLD, alpha_end=150,
            blend=1, fade_in=2, fade_out=12,
        ),
        model_node(
            "ShockConeGlow", "models/shock_cone.efkmodel", "textures/slash.png",
            life=30, pos=(0, 0, 0.25), vel=(0, 0, 0.10), rot_vel=(0, 0, -14),
            scale_start=(0.55, 0.55, 0.45), scale_end=(2.1, 2.1, 2.4),
            color_start=WHITE_WARM, alpha_start=230, color_end=GOLD, alpha_end=190,
            blend=2, fade_in=1, fade_out=11,
        ),
        sprite_node(
            "MuzzleRune", "textures/rune_circle.png", count=1, life=36, life_var=0,
            pos=(0, 0, 0.35), vel=(0, 0, 0.04), rot_vel=(0, 0, 7),
            scale_start=(0.6, 0.6, 0.6), scale_end=(3.4, 3.4, 3.4),
            color_start=GOLD, alpha_start=235, color_end=ICE, alpha_end=190,
            billboard=3, blend=2, fade_in=2, fade_out=14,
        ),
        sprite_node(
            "StarFlash", "textures/star4.png", count=1, life=28, life_var=0,
            pos=(0, 0, 0.3), rot_vel=(0, 0, 12),
            scale_start=(0.9, 0.9, 0.9), scale_end=(3.2, 3.2, 3.2),
            color_start=WHITE_WARM, alpha_start=245, color_end=GOLD, alpha_end=190,
            billboard=0, blend=2, fade_in=1, fade_out=12,
        ),
        sprite_node(
            "ForwardSparks", "textures/star4.png", count=18, life=38, life_var=8,
            pos=(0, 0, 0.25), pos_var=(0.35, 0.35, 0.15),
            vel=(0, 0, 0.16), vel_var=(0.08, 0.08, 0.07),
            scale_start=(0.45, 0.45, 0.45), scale_end=(0.04, 0.04, 0.04),
            color_start=WHITE_WARM, alpha_start=245, color_end=GOLD, alpha_end=200,
            billboard=0, blend=2, fade_in=2, fade_out=12,
        ),
    ]), end_frame=50)

    # 2. perfect_impact: Golden star hemisphere burst + rune ring + huge counter-rotating cross flares + sparks
    effects["perfect_impact"] = wrap_project("\n".join([
        model_node(
            "ImpactDomeBase", "models/star_dome.efkmodel", "textures/noise.png",
            life=38, rot=(90, 0, 0), rot_vel=(0, 5, 0),
            scale_start=(0.6, 0.6, 0.6), scale_end=(3.5, 3.5, 3.5),
            color_start=GOLD_DEEP, alpha_start=175, color_end=VIOLET_DEEP, alpha_end=135,
            blend=1, fade_in=2, fade_out=14,
        ),
        model_node(
            "ImpactDomeGlow", "models/star_dome.efkmodel", "textures/noise.png",
            life=34, rot=(90, 0, 0), rot_vel=(0, -7, 0),
            scale_start=(0.5, 0.5, 0.5), scale_end=(3.2, 3.2, 3.2),
            color_start=GOLD, alpha_start=215, color_end=ICE, alpha_end=170,
            blend=2, fade_in=1, fade_out=12,
        ),
        sprite_node(
            "RuneBurst", "textures/rune_circle.png", count=1, life=44, life_var=0,
            rot_vel=(0, 0, 6), scale_start=(0.8, 0.8, 0.8), scale_end=(4.8, 4.8, 4.8),
            color_start=GOLD, alpha_start=235, color_end=ICE, alpha_end=185,
            billboard=3, blend=2, fade_in=2, fade_out=16,
        ),
        sprite_node(
            "CrossFlareMain", "textures/star4.png", count=1, life=36, life_var=0,
            rot_vel=(0, 0, 8), scale_start=(1.2, 1.2, 1.2), scale_end=(5.2, 5.2, 5.2),
            color_start=WHITE_WARM, alpha_start=245, color_end=GOLD, alpha_end=195,
            billboard=0, blend=2, fade_in=1, fade_out=14,
        ),
        sprite_node(
            "CrossFlareSub", "textures/star4.png", count=1, life=36, life_var=0,
            rot=(0, 0, 45), rot_vel=(0, 0, -7),
            scale_start=(0.9, 0.9, 0.9), scale_end=(3.8, 3.8, 3.8),
            color_start=ICE, alpha_start=225, color_end=GOLD, alpha_end=180,
            billboard=0, blend=2, fade_in=1, fade_out=14,
        ),
        sprite_node(
            "ImpactSparks", "textures/star4.png", count=26, life=42, life_var=8,
            pos_var=(0.2, 0.2, 0.2), vel=(0, 0, 0), vel_var=(0.16, 0.16, 0.16),
            acc=(0, -0.004, 0),
            scale_start=(0.48, 0.48, 0.48), scale_end=(0.04, 0.04, 0.04),
            color_start=WHITE_WARM, alpha_start=245, color_end=GOLD, alpha_end=200,
            billboard=0, blend=2, fade_in=2, fade_out=14,
        ),
    ]), end_frame=56)

    # 3. fan_slash: Unmistakable wide curved crescent wind blades (Alpha + Additive) + mint stardust
    effects["fan_slash"] = wrap_project("\n".join([
        model_node(
            "WindBladeBase", "models/slash_arc.efkmodel", "textures/slash.png",
            life=30, pos=(0, 0, 0.25), vel=(0, 0, 0.12), rot=(0, 0, -7),
            scale_start=(1.0, 1.0, 1.0), scale_end=(3.1, 2.2, 3.1),
            color_start=ICE_DEEP, alpha_start=200, color_end=MINT, alpha_end=160,
            blend=1, fade_in=2, fade_out=11,
        ),
        model_node(
            "WindBladeOuter", "models/slash_arc.efkmodel", "textures/slash.png",
            life=28, pos=(0, 0.04, 0.30), vel=(0, 0, 0.14), rot=(0, 0, 6),
            scale_start=(0.95, 0.95, 0.95), scale_end=(3.0, 2.0, 3.0),
            color_start=MINT, alpha_start=240, color_end=ICE, alpha_end=200,
            blend=2, fade_in=1, fade_out=10,
        ),
        model_node(
            "WindBladeCore", "models/slash_arc.efkmodel", "textures/slash.png",
            life=24, pos=(0, 0.06, 0.40), vel=(0, 0, 0.16), rot=(0, 0, 0),
            scale_start=(0.75, 0.75, 0.75), scale_end=(2.4, 1.6, 2.4),
            color_start=WHITE_WARM, alpha_start=235, color_end=MINT, alpha_end=185,
            blend=2, fade_in=1, fade_out=9,
        ),
        sprite_node(
            "WindSparks", "textures/star4.png", count=16, life=30, life_var=6,
            pos=(0, 0, 0.6), pos_var=(1.1, 0.32, 0.25),
            vel=(0, 0.02, 0.12), vel_var=(0.08, 0.04, 0.06),
            scale_start=(0.42, 0.42, 0.42), scale_end=(0.04, 0.04, 0.04),
            color_start=MINT, alpha_start=240, color_end=WHITE_WARM, alpha_end=195,
            billboard=0, blend=2, fade_in=2, fade_out=10,
        ),
    ]), end_frame=40)

    # 4. leap_burst: Large ground moon-phase rune circle + dual shock ring + rising ice/gold stardust
    effects["leap_burst"] = wrap_project("\n".join([
        sprite_node(
            "GroundRuneBase", "textures/rune_circle.png", count=1, life=48, life_var=0,
            pos=(0, 0.09, 0), rot=(90, 0, 0), rot_vel=(0, 0, 4.5),
            scale_start=(1.2, 1.2, 1.2), scale_end=(4.8, 4.8, 4.8),
            color_start=ICE_DEEP, alpha_start=190, color_end=GOLD_DEEP, alpha_end=145,
            billboard=3, blend=1, fade_in=2, fade_out=16,
        ),
        sprite_node(
            "GroundRuneGlow", "textures/rune_circle.png", count=1, life=46, life_var=0,
            pos=(0, 0.12, 0), rot=(90, 0, 0), rot_vel=(0, 0, -5.5),
            scale_start=(1.1, 1.1, 1.1), scale_end=(4.6, 4.6, 4.6),
            color_start=ICE, alpha_start=235, color_end=GOLD, alpha_end=195,
            billboard=3, blend=2, fade_in=2, fade_out=16,
        ),
        sprite_node(
            "ShockRing", "textures/ring.png", count=1, life=36, life_var=0,
            pos=(0, 0.15, 0), vel=(0, 0.04, 0), rot=(90, 0, 0),
            scale_start=(0.8, 0.8, 0.8), scale_end=(5.2, 5.2, 5.2),
            color_start=WHITE_WARM, alpha_start=230, color_end=ICE, alpha_end=180,
            billboard=3, blend=2, fade_in=1, fade_out=14,
        ),
        sprite_node(
            "RisingDust", "textures/star4.png", count=24, life=48, life_var=10,
            pos=(0, 0.2, 0), pos_var=(1.2, 0.18, 1.2),
            vel=(0, 0.10, 0), vel_var=(0.05, 0.04, 0.05),
            scale_start=(0.48, 0.48, 0.48), scale_end=(0.05, 0.05, 0.05),
            color_start=ICE, alpha_start=245, color_end=GOLD, alpha_end=200,
            billboard=0, blend=2, fade_in=2, fade_out=14,
        ),
    ]), end_frame=62)

    # 5. ricochet_mirror: Crisp violet/gold hexagonal crystal prism shield + shatter shards along normal (+Z)
    effects["ricochet_mirror"] = wrap_project("\n".join([
        model_node(
            "HexCrystalBase", "models/hex_shield.efkmodel", "textures/hex_mirror.png",
            life=38, pos=(0, 0, 0.06), rot_vel=(0, 0, 5),
            scale_start=(0.65, 0.65, 0.65), scale_end=(2.7, 2.7, 2.7),
            color_start=VIOLET_DEEP, alpha_start=205, color_end=GOLD_DEEP, alpha_end=165,
            blend=1, fade_in=2, fade_out=14,
        ),
        model_node(
            "HexCrystalGlow", "models/hex_shield.efkmodel", "textures/hex_mirror.png",
            life=36, pos=(0, 0, 0.09), rot_vel=(0, 0, -6),
            scale_start=(0.6, 0.6, 0.6), scale_end=(2.6, 2.6, 2.6),
            color_start=VIOLET, alpha_start=240, color_end=GOLD, alpha_end=195,
            blend=2, fade_in=1, fade_out=13,
        ),
        sprite_node(
            "MirrorRing", "textures/ring.png", count=1, life=34, life_var=0,
            pos=(0, 0, 0.10), scale_start=(0.7, 0.7, 0.7), scale_end=(3.6, 3.6, 3.6),
            color_start=GOLD, alpha_start=235, color_end=VIOLET, alpha_end=185,
            billboard=3, blend=2, fade_in=1, fade_out=12,
        ),
        sprite_node(
            "PrismShards", "textures/star4.png", count=18, life=36, life_var=8,
            pos=(0, 0, 0.12), pos_var=(0.45, 0.45, 0.08),
            vel=(0, 0, 0.12), vel_var=(0.12, 0.12, 0.06),
            scale_start=(0.45, 0.45, 0.45), scale_end=(0.04, 0.04, 0.04),
            color_start=VIOLET, alpha_start=245, color_end=GOLD, alpha_end=200,
            billboard=0, blend=2, fade_in=2, fade_out=12,
        ),
    ]), end_frame=48)

    # 6. starfall_impact: Crisp, clearly readable ice/gold star burst on every Starfall arrow landing
    effects["starfall_impact"] = wrap_project("\n".join([
        sprite_node(
            "GroundRippleBase", "textures/ring.png", count=1, life=28, life_var=0,
            pos=(0, 0.09, 0), rot=(90, 0, 0),
            scale_start=(0.45, 0.45, 0.45), scale_end=(2.6, 2.6, 2.6),
            color_start=ICE_DEEP, alpha_start=185, color_end=GOLD_DEEP, alpha_end=145,
            billboard=3, blend=1, fade_in=1, fade_out=10,
        ),
        sprite_node(
            "GroundRippleGlow", "textures/ring.png", count=1, life=26, life_var=0,
            pos=(0, 0.11, 0), rot=(90, 0, 0),
            scale_start=(0.4, 0.4, 0.4), scale_end=(2.5, 2.5, 2.5),
            color_start=ICE, alpha_start=230, color_end=GOLD, alpha_end=185,
            billboard=3, blend=2, fade_in=1, fade_out=10,
        ),
        sprite_node(
            "StarBloom", "textures/star4.png", count=1, life=24, life_var=0,
            pos=(0, 0.35, 0), rot_vel=(0, 0, 10),
            scale_start=(0.75, 0.75, 0.75), scale_end=(2.4, 2.4, 2.4),
            color_start=WHITE_WARM, alpha_start=245, color_end=GOLD, alpha_end=195,
            billboard=0, blend=2, fade_in=1, fade_out=10,
        ),
        sprite_node(
            "MiniSparks", "textures/star4.png", count=8, life=28, life_var=6,
            pos=(0, 0.15, 0), vel=(0, 0.11, 0), vel_var=(0.09, 0.06, 0.09),
            acc=(0, -0.006, 0),
            scale_start=(0.36, 0.36, 0.36), scale_end=(0.03, 0.03, 0.03),
            color_start=GOLD, alpha_start=240, color_end=ICE, alpha_end=190,
            billboard=0, blend=2, fade_in=1, fade_out=10,
        ),
    ]), end_frame=36)

    # 7. starfall_eclipse: Final wave (stage 5) grand celestial eclipse climax
    effects["starfall_eclipse"] = wrap_project("\n".join([
        model_node(
            "EclipseDomeBase", "models/star_dome.efkmodel", "textures/noise.png",
            life=58, rot_vel=(0, 3.5, 0),
            scale_start=(1.2, 0.7, 1.2), scale_end=(6.8, 4.4, 6.8),
            color_start=VIOLET_DEEP, alpha_start=170, color_end=GOLD_DEEP, alpha_end=130,
            blend=1, fade_in=3, fade_out=20,
        ),
        model_node(
            "EclipseDomeGlow", "models/star_dome.efkmodel", "textures/noise.png",
            life=54, rot_vel=(0, -4.5, 0),
            scale_start=(1.0, 0.6, 1.0), scale_end=(6.4, 4.2, 6.4),
            color_start=GOLD, alpha_start=215, color_end=VIOLET, alpha_end=175,
            blend=2, fade_in=2, fade_out=18,
        ),
        sprite_node(
            "GroundEclipseRune", "textures/rune_circle.png", count=1, life=64, life_var=0,
            pos=(0, 0.12, 0), rot=(90, 0, 0), rot_vel=(0, 0, 4),
            scale_start=(1.8, 1.8, 1.8), scale_end=(8.6, 8.6, 8.6),
            color_start=GOLD, alpha_start=240, color_end=VIOLET, alpha_end=190,
            billboard=3, blend=2, fade_in=2, fade_out=22,
        ),
        sprite_node(
            "ZenithFlare", "textures/star4.png", count=1, life=50, life_var=0,
            pos=(0, 1.6, 0), rot_vel=(0, 0, 6),
            scale_start=(1.8, 1.8, 1.8), scale_end=(7.5, 7.5, 7.5),
            color_start=WHITE_WARM, alpha_start=245, color_end=GOLD, alpha_end=195,
            billboard=0, blend=2, fade_in=2, fade_out=18,
        ),
        sprite_node(
            "EclipseStardust", "textures/star4.png", count=36, life=62, life_var=12,
            pos=(0, 0.5, 0), pos_var=(2.0, 0.4, 2.0),
            vel=(0, 0.16, 0), vel_var=(0.18, 0.10, 0.18),
            acc=(0, -0.004, 0),
            scale_start=(0.55, 0.55, 0.55), scale_end=(0.05, 0.05, 0.05),
            color_start=GOLD, alpha_start=245, color_end=ICE, alpha_end=200,
            billboard=0, blend=2, fade_in=2, fade_out=18,
        ),
    ]), end_frame=78)

    return effects


def main() -> int:
    PROJ_DIR.mkdir(parents=True, exist_ok=True)
    EFFEK_DIR.mkdir(parents=True, exist_ok=True)

    effects = build_all()
    for name, xml_text in effects.items():
        temp_proj = EFFEK_DIR / f"{name}.efkproj"
        out_efk = EFFEK_DIR / f"{name}.efkefc"
        temp_proj.write_text(xml_text, encoding="utf-8")
        try:
            proc = subprocess.run([sys.executable, str(BUILD_TOOL), "export", str(temp_proj), str(out_efk)])
            if proc.returncode != 0:
                print(f"[ERROR] Failed to build {name}", file=sys.stderr)
                return proc.returncode
        finally:
            (PROJ_DIR / f"{name}.efkproj").write_text(xml_text, encoding="utf-8")
            temp_proj.unlink(missing_ok=True)

        raw = out_efk.read_bytes()
        refs_set: set[str] = set()
        for off in (0, 1):
            u16 = raw[off:].decode("utf-16-le", errors="ignore")
            refs_set.update(re.findall(r"(?:textures|models)/[A-Za-z0-9_.-]+\.(?:png|efkmodel)", u16))
        refs = sorted(refs_set)
        missing = [r for r in refs if not (EFFEK_DIR / r).is_file()]
        if not refs:
            print(f"[ERROR] {name}.efkefc has NO embedded texture/model refs!", file=sys.stderr)
            return 5
        if missing:
            print(f"[ERROR] {name}.efkefc has missing refs: {missing}", file=sys.stderr)
            return 5
        print(f"  -> verified refs for {name}.efkefc: {refs}")

    print(f"[OK] All {len(effects)} crescentbow .efkefc assets built and verified.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
