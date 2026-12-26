#!/usr/bin/env python3
"""Generate and compile all 11 Effekseer 1.70e .efkefc VFX for Taotie (runtime format 1710).

Critical Effekseer 1.70e compilation rules verified against live MC 1.20.1 + AAA Particles 2.2.3:
1. Project XML uses <ToolVersion>1.60</ToolVersion> so Effekseer 1.70e migrates and preserves ALL
   Sprite <ColorAll_Easing> and Model <Color_Easing> RGB+Alpha values into the 1710 binary!
   (Declaring <ToolVersion>1.70e</ToolVersion> with 1.6x tags silently drops colors to pure white.)
2. Sprite <Billboard>2</Billboard> is Fixed (NOT 3, which is RotatedBillboard!).
   Even better: all ground seals/craters use sculpted 3D XZ-plane models/ground_disc.efkmodel so
   they ALWAYS lie 100% flat on the ground from every angle.
3. No-shader anti-whiteout discipline: rich multi-color RGBA textures + Alpha-blended (blend=1)
   primary silhouettes + controlled low-alpha Additive (blend=2, alpha 95..165) highlights only.
"""

import argparse
import shutil
import subprocess
import sys
from pathlib import Path
from xml.sax.saxutils import escape

ROOT = Path(__file__).resolve().parents[3]
DEFAULT_EFFEK_DIR = ROOT / "gpt_gemini工作区/模组开发/taotie/src/main/resources/assets/taotie/effeks"
DEFAULT_WORK = ROOT / "tools/vfx/.work/taotie"
DEFAULT_BUILD_TOOL = ROOT / "tools/vfx/effekseer_build.py"

# Saturated no-shader palette (textures carry dark->bright ramp; vertex colors tint cleanly!)
PURE_TINT = (255, 255, 255)
WARM_TINT = (255, 232, 200)

CRIMSON = (232, 34, 42)
CRIMSON_DEEP = (138, 14, 24)
MOLTEN_GOLD = (255, 178, 48)
BRONZE = (218, 152, 62)

ABYSS_PURPLE = (128, 32, 212)
ABYSS_DARK = (54, 12, 108)
VIOLET_NEON = (206, 86, 255)
SOUL_TEAL = (48, 238, 212)
COLD_CYAN = (64, 216, 255)
BLOOD_ROSE = (236, 42, 92)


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
    # ToolVersion=1.60 triggers Effekseer 1.70e's exact color migration into SKFE format 1710!
    return f"""<?xml version="1.0" encoding="utf-8"?>
<EffekseerProject>
  <Root>
    <Name>Root</Name>
    <Children>
{nodes_xml}
    </Children>
  </Root>
  <ToolVersion>1.60</ToolVersion>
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
    life: int = 24,
    life_var: int = 3,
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
    scale_end=(2.4, 2.4, 2.4),
    color_start=CRIMSON,
    alpha_start: int = 220,
    color_end=MOLTEN_GOLD,
    alpha_end: int = 170,
    billboard: int = 0,  # 0=Billboard, 1=YAxisFixed, 2=Fixed, 3=RotatedBillboard
    blend: int = 2,      # 1=Alpha, 2=Additive
    fade_in: int = 1,
    fade_out: int = 8,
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
    life: int = 24,
    pos=(0.0, 0.0, 0.0),
    vel=(0.0, 0.0, 0.0),
    rot=(0.0, 0.0, 0.0),
    rot_vel=(0.0, 0.0, 0.0),
    scale_start=(0.8, 0.8, 0.8),
    scale_end=(1.2, 1.2, 1.2),
    color_start=PURE_TINT,
    alpha_start: int = 235,
    color_end=WARM_TINT,
    alpha_end: int = 190,
    blend: int = 1,
    culling: int = 2,
    fade_in: int = 1,
    fade_out: int = 8,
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
    fx: dict[str, str] = {}

    # 1. claw_z_dash (Z): Bold 3D crimson-gold X-rend + rushing shock-ring along 6m dash, hollow near face for 1P!
    fx["claw_z_dash"] = wrap_project("\n".join([
        model_node(
            "CrossBase", "models/claw_cross_x.efkmodel", "textures/claw_4stripe.png",
            life=28, pos=(0, -0.05, 0), vel=(0, 0, 0.055),
            scale_start=(0.82, 0.82, 0.72), scale_end=(1.25, 1.18, 1.22),
            color_start=PURE_TINT, alpha_start=248, color_end=CRIMSON, alpha_end=195,
            blend=1, fade_in=1, fade_out=10,
        ),
        model_node(
            "CrossHotEdge", "models/claw_cross_x.efkmodel", "textures/claw_4stripe.png",
            life=22, pos=(0, -0.03, 0.08), vel=(0, 0, 0.075),
            scale_start=(0.76, 0.76, 0.66), scale_end=(1.16, 1.10, 1.16),
            color_start=MOLTEN_GOLD, alpha_start=135, color_end=CRIMSON, alpha_end=85,
            blend=2, fade_in=1, fade_out=9,
        ),
        model_node(
            "DashSonicRing", "models/shock_dome.efkmodel", "textures/claw_4stripe.png",
            life=22, pos=(0, 0.0, 2.2), vel=(0, 0, 0.14), rot=(90, 0, 0), rot_vel=(0, 0, 10),
            scale_start=(1.05, 0.9, 1.05), scale_end=(2.15, 1.35, 2.15),
            color_start=CRIMSON, alpha_start=215, color_end=MOLTEN_GOLD, alpha_end=95,
            blend=1, fade_in=1, fade_out=8,
        ),
        sprite_node(
            "DashEmbers", "textures/spark_shard.png", count=20, life=26, life_var=6,
            pos=(0, -0.05, 3.2), pos_var=(1.55, 0.55, 2.2),
            vel=(0, 0.03, 0.15), vel_var=(0.08, 0.04, 0.06),
            scale_start=(0.44, 0.44, 0.44), scale_end=(0.05, 0.05, 0.05),
            color_start=MOLTEN_GOLD, alpha_start=225, color_end=CRIMSON, alpha_end=145,
            billboard=0, blend=2, fade_in=1, fade_out=8,
        ),
    ]), end_frame=34)

    # 2. claw_x_cast (X cast): Sharp violet-abyssal crescent launch flare
    fx["claw_x_cast"] = wrap_project("\n".join([
        model_node(
            "VioletFanBase", "models/claw_arc_fan.efkmodel", "textures/claw_4stripe_violet.png",
            life=22, pos=(0, -0.15, -0.35), vel=(0, 0, 0.08),
            scale_start=(0.45, 0.45, 0.45), scale_end=(0.82, 0.72, 0.82),
            color_start=PURE_TINT, alpha_start=235, color_end=ABYSS_PURPLE, alpha_end=175,
            blend=1, fade_in=1, fade_out=8,
        ),
        model_node(
            "VioletFanGlow", "models/claw_arc_fan.efkmodel", "textures/claw_4stripe_violet.png",
            life=18, pos=(0, -0.14, -0.28), vel=(0, 0, 0.10),
            scale_start=(0.42, 0.42, 0.42), scale_end=(0.76, 0.65, 0.76),
            color_start=VIOLET_NEON, alpha_start=125, color_end=ABYSS_PURPLE, alpha_end=75,
            blend=2, fade_in=1, fade_out=7,
        ),
        sprite_node(
            "VioletShards", "textures/spark_shard.png", count=12, life=20, life_var=4,
            pos=(0, -0.05, 1.2), pos_var=(0.75, 0.25, 0.35),
            vel=(0, 0.01, 0.18), vel_var=(0.07, 0.04, 0.06),
            scale_start=(0.36, 0.36, 0.36), scale_end=(0.04, 0.04, 0.04),
            color_start=VIOLET_NEON, alpha_start=215, color_end=ABYSS_PURPLE, alpha_end=130,
            billboard=0, blend=2, fade_in=1, fade_out=7,
        ),
    ]), end_frame=28)

    # 3. claw_x_hit (X wave hit): Crisp violet-rose cross impact slash
    fx["claw_x_hit"] = wrap_project("\n".join([
        sprite_node(
            "HitFlashA", "textures/spark_shard.png", count=1, life=16, life_var=0,
            rot=(0, 0, 38), rot_vel=(0, 0, 4),
            scale_start=(0.42, 1.0, 0.42), scale_end=(1.35, 2.25, 1.35),
            color_start=VIOLET_NEON, alpha_start=210, color_end=ABYSS_PURPLE, alpha_end=120,
            billboard=0, blend=2, fade_in=1, fade_out=7,
        ),
        sprite_node(
            "HitFlashB", "textures/spark_shard.png", count=1, life=16, life_var=0,
            rot=(0, 0, -52), rot_vel=(0, 0, -4),
            scale_start=(0.38, 0.9, 0.38), scale_end=(1.20, 1.95, 1.20),
            color_start=BLOOD_ROSE, alpha_start=190, color_end=ABYSS_DARK, alpha_end=110,
            billboard=0, blend=2, fade_in=1, fade_out=7,
        ),
        sprite_node(
            "HitShards", "textures/spark_shard.png", count=10, life=20, life_var=4,
            vel=(0, 0.02, 0), vel_var=(0.14, 0.14, 0.14),
            scale_start=(0.34, 0.34, 0.34), scale_end=(0.04, 0.04, 0.04),
            color_start=VIOLET_NEON, alpha_start=220, color_end=BLOOD_ROSE, alpha_end=140,
            billboard=0, blend=2, fade_in=1, fade_out=7,
        ),
    ]), end_frame=24)

    # 4. claw_c_start (C roar start): Flat 3D ground volcanic warning seal (interrupt-safe short life!)
    fx["claw_c_start"] = wrap_project("\n".join([
        model_node(
            "RoarDiscBase", "models/ground_disc.efkmodel", "textures/taotie_rune_ring.png",
            life=18, pos=(0, -0.92, 0), rot_vel=(0, 7.0, 0),
            scale_start=(0.85, 1.0, 0.85), scale_end=(2.4, 1.0, 2.4),
            color_start=PURE_TINT, alpha_start=235, color_end=CRIMSON, alpha_end=170,
            blend=1, fade_in=1, fade_out=6,
        ),
        model_node(
            "RoarShock", "models/shock_dome.efkmodel", "textures/claw_4stripe.png",
            life=16, pos=(0, -0.95, 0), rot_vel=(0, -10.0, 0),
            scale_start=(0.75, 0.45, 0.75), scale_end=(2.2, 0.95, 2.2),
            color_start=MOLTEN_GOLD, alpha_start=125, color_end=CRIMSON, alpha_end=70,
            blend=2, fade_in=1, fade_out=6,
        ),
    ]), end_frame=22)

    # 5. claw_c_slash (C 4-hit flurry): Huge volumetric 3D crimson-gold beast-claw crescent (never edge-on!)
    fx["claw_c_slash"] = wrap_project("\n".join([
        model_node(
            "FlurryArcBase", "models/claw_arc_fan.efkmodel", "textures/claw_4stripe.png",
            life=20, pos=(0, -0.10, 0), vel=(0, 0, 0.06), rot=(12, 0, 0), rot_vel=(0, -3.5, 0),
            scale_start=(0.86, 0.92, 0.86), scale_end=(1.18, 1.16, 1.18),
            color_start=PURE_TINT, alpha_start=250, color_end=CRIMSON, alpha_end=205,
            blend=1, fade_in=1, fade_out=7,
        ),
        model_node(
            "FlurryArcHot", "models/claw_arc_fan.efkmodel", "textures/claw_4stripe.png",
            life=16, pos=(0, -0.06, 0.08), vel=(0, 0, 0.08), rot=(12, 0, 0), rot_vel=(0, -4.5, 0),
            scale_start=(0.82, 0.88, 0.82), scale_end=(1.12, 1.10, 1.12),
            color_start=MOLTEN_GOLD, alpha_start=140, color_end=CRIMSON, alpha_end=85,
            blend=2, fade_in=1, fade_out=6,
        ),
        sprite_node(
            "FlurrySparks", "textures/spark_shard.png", count=16, life=18, life_var=4,
            pos=(0, 0.15, 2.7), pos_var=(2.1, 0.70, 0.8),
            vel=(0, 0.04, 0.12), vel_var=(0.09, 0.05, 0.06),
            scale_start=(0.40, 0.40, 0.40), scale_end=(0.04, 0.04, 0.04),
            color_start=MOLTEN_GOLD, alpha_start=230, color_end=CRIMSON, alpha_end=150,
            billboard=0, blend=2, fade_in=1, fade_out=6,
        ),
    ]), end_frame=24)

    # 6. claw_c_slam (C 5th-hit execute finisher): True FLAT 4.8m volcanic crater + 5 obsidian magma claws + shockwave!
    fx["claw_c_slam"] = wrap_project("\n".join([
        model_node(
            "SlamCraterDisc", "models/ground_disc.efkmodel", "textures/taotie_rune_ring.png",
            life=48, pos=(0, 0.06, 0), rot_vel=(0, 1.8, 0),
            scale_start=(1.6, 1.0, 1.6), scale_end=(4.85, 1.0, 4.85),
            color_start=PURE_TINT, alpha_start=248, color_end=WARM_TINT, alpha_end=200,
            blend=1, fade_in=1, fade_out=16,
        ),
        model_node(
            "SlamCraterGlow", "models/ground_disc.efkmodel", "textures/taotie_rune_ring.png",
            life=36, pos=(0, 0.09, 0), rot_vel=(0, -2.5, 0),
            scale_start=(1.5, 1.0, 1.5), scale_end=(4.75, 1.0, 4.75),
            color_start=MOLTEN_GOLD, alpha_start=115, color_end=CRIMSON, alpha_end=60,
            blend=2, fade_in=1, fade_out=12,
        ),
        model_node(
            "SlamShockDome", "models/shock_dome.efkmodel", "textures/claw_4stripe.png",
            life=28, pos=(0, 0.04, 0), rot_vel=(0, 5.0, 0),
            scale_start=(1.1, 0.65, 1.1), scale_end=(4.65, 1.95, 4.65),
            color_start=CRIMSON, alpha_start=215, color_end=CRIMSON_DEEP, alpha_end=110,
            blend=1, fade_in=1, fade_out=10,
        ),
        model_node(
            "SlamClawPillars", "models/slam_claw_pillars.efkmodel", "textures/claw_pillar_magma.png",
            life=40, pos=(0, 0.02, 0), rot_vel=(0, 2.2, 0),
            scale_start=(0.95, 0.25, 0.95), scale_end=(1.85, 1.28, 1.85),
            color_start=PURE_TINT, alpha_start=250, color_end=WARM_TINT, alpha_end=195,
            blend=1, fade_in=1, fade_out=14,
        ),
        model_node(
            "SlamClawEdge", "models/slam_claw_pillars.efkmodel", "textures/claw_pillar_magma.png",
            life=32, pos=(0, 0.04, 0), rot_vel=(0, 2.2, 0),
            scale_start=(0.98, 0.26, 0.98), scale_end=(1.88, 1.30, 1.88),
            color_start=MOLTEN_GOLD, alpha_start=105, color_end=CRIMSON, alpha_end=55,
            blend=2, fade_in=1, fade_out=12,
        ),
        sprite_node(
            "SlamDebris", "textures/spark_shard.png", count=26, life=42, life_var=8,
            pos=(0, 0.30, 0), pos_var=(2.1, 0.25, 2.1),
            vel=(0, 0.21, 0), vel_var=(0.18, 0.10, 0.18),
            acc=(0, -0.009, 0),
            scale_start=(0.45, 0.45, 0.45), scale_end=(0.05, 0.05, 0.05),
            color_start=MOLTEN_GOLD, alpha_start=230, color_end=CRIMSON, alpha_end=150,
            billboard=0, blend=2, fade_in=1, fade_out=12,
        ),
    ]), end_frame=54)

    # 7. skill_v_devour (V): Vast 3D 130-deg x 8.5m abyssal-purple & soul-teal suction funnel + swirling maw!
    fx["skill_v_devour"] = wrap_project("\n".join([
        model_node(
            "DevourFunnelBase", "models/devour_fan_vortex.efkmodel", "textures/vortex_streaks.png",
            life=44, pos=(0, -0.82, 0), vel=(0, 0, -0.035),
            scale_start=(1.04, 1.05, 1.04), scale_end=(0.78, 0.88, 0.72),
            color_start=PURE_TINT, alpha_start=238, color_end=ABYSS_PURPLE, alpha_end=175,
            blend=1, fade_in=2, fade_out=14,
        ),
        model_node(
            "DevourFunnelTeal", "models/devour_fan_vortex.efkmodel", "textures/vortex_streaks.png",
            life=38, pos=(0, -0.74, 0.08), vel=(0, 0, -0.055),
            scale_start=(1.00, 1.02, 1.00), scale_end=(0.62, 0.82, 0.56),
            color_start=SOUL_TEAL, alpha_start=118, color_end=VIOLET_NEON, alpha_end=68,
            blend=2, fade_in=1, fade_out=12,
        ),
        # Swirling Taotie Maw ring at pull destination (z=2.0m), Fixed vertical facing forward!
        sprite_node(
            "DevourMawBase", "textures/abyss_rune_ring.png", count=1, life=38, life_var=0,
            pos=(0, 0.05, 2.05), rot=(0, 0, 0), rot_vel=(0, 0, -11),
            scale_start=(2.6, 2.6, 2.6), scale_end=(0.75, 0.75, 0.75),
            color_start=PURE_TINT, alpha_start=230, color_end=ABYSS_PURPLE, alpha_end=165,
            billboard=2, blend=1, fade_in=2, fade_out=10,
        ),
        sprite_node(
            "DevourMawTeal", "textures/abyss_rune_ring.png", count=1, life=34, life_var=0,
            pos=(0, 0.05, 2.08), rot=(0, 0, 30), rot_vel=(0, 0, 14),
            scale_start=(2.4, 2.4, 2.4), scale_end=(0.65, 0.65, 0.65),
            color_start=SOUL_TEAL, alpha_start=110, color_end=VIOLET_NEON, alpha_end=60,
            billboard=2, blend=2, fade_in=2, fade_out=10,
        ),
        sprite_node(
            "SoulFilaments", "textures/spark_shard.png", count=26, life=36, life_var=6,
            pos=(0, 0.1, 5.4), pos_var=(3.4, 0.65, 2.4),
            vel=(0, 0.01, -0.23), vel_var=(0.08, 0.04, 0.06),
            scale_start=(0.44, 0.44, 0.44), scale_end=(0.05, 0.05, 0.05),
            color_start=SOUL_TEAL, alpha_start=225, color_end=VIOLET_NEON, alpha_end=145,
            billboard=0, blend=2, fade_in=1, fade_out=10,
        ),
    ]), end_frame=48)

    # 8. skill_b_arrive (B landing): Sleek obsidian-purple spatial tear + crisp cyan rim + flat ground seal!
    fx["skill_b_arrive"] = wrap_project("\n".join([
        model_node(
            "RiftTearBase", "models/rift_column.efkmodel", "textures/rift_mask.png",
            life=24, pos=(0, 0.02, 0), rot_vel=(0, 13, 0),
            scale_start=(1.20, 0.88, 1.20), scale_end=(0.42, 1.08, 0.42),
            color_start=ABYSS_DARK, alpha_start=225, color_end=ABYSS_PURPLE, alpha_end=150,
            blend=1, fade_in=1, fade_out=8,
        ),
        model_node(
            "RiftTearCyan", "models/rift_column.efkmodel", "textures/rift_mask.png",
            life=20, pos=(0, 0.04, 0), rot_vel=(0, -15, 0),
            scale_start=(1.12, 0.84, 1.12), scale_end=(0.32, 1.04, 0.32),
            color_start=COLD_CYAN, alpha_start=130, color_end=VIOLET_NEON, alpha_end=75,
            blend=2, fade_in=1, fade_out=7,
        ),
        model_node(
            "StepGroundDisc", "models/ground_disc.efkmodel", "textures/abyss_rune_ring.png",
            life=24, pos=(0, 0.06, 0), rot_vel=(0, 9, 0),
            scale_start=(1.45, 1.0, 1.45), scale_end=(0.65, 1.0, 0.65),
            color_start=PURE_TINT, alpha_start=235, color_end=COLD_CYAN, alpha_end=150,
            blend=1, fade_in=1, fade_out=8,
        ),
        sprite_node(
            "StepShards", "textures/spark_shard.png", count=14, life=22, life_var=4,
            pos=(0, 0.95, 0), pos_var=(0.70, 0.55, 0.70),
            vel=(0, 0.04, 0), vel_var=(0.07, 0.05, 0.07),
            scale_start=(0.36, 0.36, 0.36), scale_end=(0.04, 0.04, 0.04),
            color_start=COLD_CYAN, alpha_start=215, color_end=VIOLET_NEON, alpha_end=135,
            billboard=0, blend=2, fade_in=1, fade_out=7,
        ),
    ]), end_frame=28)

    # 9. skill_r_absorb (R harvest absorb): Clean crimson-violet spiral convergence + rising flat seal (zero whiteout!)
    fx["skill_r_absorb"] = wrap_project("\n".join([
        model_node(
            "AbsorbSpiralBase", "models/rift_column.efkmodel", "textures/rift_mask.png",
            life=34, pos=(0, -0.95, 0), rot_vel=(0, 10, 0),
            scale_start=(1.65, 0.92, 1.65), scale_end=(0.82, 1.12, 0.82),
            color_start=ABYSS_PURPLE, alpha_start=215, color_end=CRIMSON, alpha_end=140,
            blend=1, fade_in=2, fade_out=12,
        ),
        model_node(
            "AbsorbSpiralEdge", "models/rift_column.efkmodel", "textures/rift_mask.png",
            life=30, pos=(0, -0.92, 0), rot_vel=(0, -12, 0),
            scale_start=(1.55, 0.88, 1.55), scale_end=(0.76, 1.08, 0.76),
            color_start=BLOOD_ROSE, alpha_start=120, color_end=MOLTEN_GOLD, alpha_end=70,
            blend=2, fade_in=1, fade_out=10,
        ),
        model_node(
            "AbsorbRisingDisc", "models/ground_disc.efkmodel", "textures/abyss_rune_ring.png",
            life=34, pos=(0, -0.88, 0), vel=(0, 0.052, 0), rot_vel=(0, 8, 0),
            scale_start=(1.85, 1.0, 1.85), scale_end=(0.95, 1.0, 0.95),
            color_start=BLOOD_ROSE, alpha_start=230, color_end=MOLTEN_GOLD, alpha_end=150,
            blend=1, fade_in=2, fade_out=10,
        ),
        sprite_node(
            "AbsorbSparks", "textures/spark_shard.png", count=20, life=32, life_var=6,
            pos=(0, 0.0, 0), pos_var=(1.05, 0.55, 1.05),
            vel=(0, 0.10, 0), vel_var=(0.06, 0.04, 0.06),
            scale_start=(0.40, 0.40, 0.40), scale_end=(0.04, 0.04, 0.04),
            color_start=MOLTEN_GOLD, alpha_start=225, color_end=BLOOD_ROSE, alpha_end=145,
            billboard=0, blend=2, fade_in=1, fade_out=10,
        ),
    ]), end_frame=40)

    # 10. awaken (Irreversible transformation burst): Grand flat bronze-magma ritual seal + 5 beast claws + dark crimson pillar!
    fx["awaken"] = wrap_project("\n".join([
        model_node(
            "AwakenSealDisc", "models/ground_disc.efkmodel", "textures/taotie_rune_ring.png",
            life=64, pos=(0, -0.92, 0), rot_vel=(0, 2.5, 0),
            scale_start=(1.2, 1.0, 1.2), scale_end=(3.6, 1.0, 3.6),
            color_start=PURE_TINT, alpha_start=248, color_end=WARM_TINT, alpha_end=200,
            blend=1, fade_in=2, fade_out=20,
        ),
        model_node(
            "AwakenShockDome", "models/shock_dome.efkmodel", "textures/claw_4stripe.png",
            life=34, pos=(0, -0.94, 0), rot_vel=(0, -6.0, 0),
            scale_start=(0.9, 0.5, 0.9), scale_end=(3.5, 1.75, 3.5),
            color_start=CRIMSON, alpha_start=215, color_end=ABYSS_PURPLE, alpha_end=105,
            blend=1, fade_in=1, fade_out=12,
        ),
        model_node(
            "AwakenClawPillars", "models/slam_claw_pillars.efkmodel", "textures/claw_pillar_magma.png",
            life=54, pos=(0, -0.94, 0), rot_vel=(0, 3.2, 0),
            scale_start=(0.85, 0.25, 0.85), scale_end=(1.55, 1.25, 1.55),
            color_start=PURE_TINT, alpha_start=248, color_end=WARM_TINT, alpha_end=190,
            blend=1, fade_in=2, fade_out=18,
        ),
        model_node(
            "AwakenAbyssColumn", "models/rift_column.efkmodel", "textures/rift_mask.png",
            life=50, pos=(0, -0.94, 0), rot_vel=(0, -7.5, 0),
            scale_start=(1.35, 0.65, 1.35), scale_end=(2.05, 1.48, 2.05),
            color_start=ABYSS_PURPLE, alpha_start=190, color_end=CRIMSON_DEEP, alpha_end=95,
            blend=1, fade_in=2, fade_out=18,
        ),
        sprite_node(
            "AwakenEmbers", "textures/spark_shard.png", count=30, life=58, life_var=10,
            pos=(0, -0.25, 0), pos_var=(1.65, 0.35, 1.65),
            vel=(0, 0.14, 0), vel_var=(0.12, 0.08, 0.12),
            scale_start=(0.46, 0.46, 0.46), scale_end=(0.05, 0.05, 0.05),
            color_start=MOLTEN_GOLD, alpha_start=235, color_end=CRIMSON, alpha_end=150,
            billboard=0, blend=2, fade_in=2, fade_out=16,
        ),
    ]), end_frame=72)

    # 11. devour_complete (Weapon devoured permanent growth pulse): Rising flat bronze-crimson seal + embers!
    fx["devour_complete"] = wrap_project("\n".join([
        model_node(
            "DevourSealDisc", "models/ground_disc.efkmodel", "textures/taotie_rune_ring.png",
            life=36, pos=(0, -0.96, 0), vel=(0, 0.058, 0), rot_vel=(0, 6.5, 0),
            scale_start=(1.95, 1.0, 1.95), scale_end=(0.95, 1.0, 0.95),
            color_start=PURE_TINT, alpha_start=242, color_end=WARM_TINT, alpha_end=185,
            blend=1, fade_in=1, fade_out=10,
        ),
        model_node(
            "DevourSealGlow", "models/ground_disc.efkmodel", "textures/taotie_rune_ring.png",
            life=30, pos=(0, -0.93, 0), vel=(0, 0.062, 0), rot_vel=(0, -8.0, 0),
            scale_start=(1.85, 1.0, 1.85), scale_end=(0.88, 1.0, 0.88),
            color_start=MOLTEN_GOLD, alpha_start=115, color_end=CRIMSON, alpha_end=60,
            blend=2, fade_in=1, fade_out=10,
        ),
        model_node(
            "DevourShock", "models/shock_dome.efkmodel", "textures/claw_4stripe.png",
            life=24, pos=(0, -0.98, 0), rot_vel=(0, 8.0, 0),
            scale_start=(0.8, 0.45, 0.8), scale_end=(2.2, 1.15, 2.2),
            color_start=CRIMSON, alpha_start=185, color_end=ABYSS_PURPLE, alpha_end=85,
            blend=1, fade_in=1, fade_out=8,
        ),
        sprite_node(
            "DevourEmbers", "textures/spark_shard.png", count=20, life=32, life_var=6,
            pos=(0, 0.0, 0), pos_var=(0.95, 0.45, 0.95),
            vel=(0, 0.11, 0), vel_var=(0.08, 0.05, 0.08),
            scale_start=(0.40, 0.40, 0.40), scale_end=(0.04, 0.04, 0.04),
            color_start=MOLTEN_GOLD, alpha_start=225, color_end=ABYSS_PURPLE, alpha_end=145,
            billboard=0, blend=2, fade_in=1, fade_out=10,
        ),
    ]), end_frame=42)

    return fx


def main() -> int:
    parser = argparse.ArgumentParser(description="Build and compile all 11 Taotie Effekseer 1.70e effects.")
    parser.add_argument("--output", type=Path, default=DEFAULT_EFFEK_DIR)
    parser.add_argument("--projects", type=Path, default=DEFAULT_WORK / "projects")
    parser.add_argument("--build-tool", type=Path, default=DEFAULT_BUILD_TOOL)
    args = parser.parse_args()

    dest = args.output.resolve()
    projects = args.projects.resolve()
    dest.mkdir(parents=True, exist_ok=True)
    projects.mkdir(parents=True, exist_ok=True)

    for folder in ("models", "textures"):
        src_folder = dest / folder
        if not src_folder.is_dir():
            raise SystemExit(f"Missing required folder: {src_folder}")
        shutil.copytree(src_folder, projects / folder, dirs_exist_ok=True)

    for name, xml in build_all().items():
        proj = projects / f"{name}.efkproj"
        proj.write_text(xml, encoding="utf-8")
        subprocess.run(
            [sys.executable, str(args.build_tool), "export", str(proj), str(dest / f"{name}.efkefc")],
            check=True,
        )
    print(f"[OK] Built all {len(build_all())} Taotie .efkefc effects into {dest}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
