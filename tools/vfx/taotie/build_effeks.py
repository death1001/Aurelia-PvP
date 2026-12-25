#!/usr/bin/env python3
"""Generate and compile all 11 Effekseer 1.70e .efkefc VFX for Taotie (format 1710).

Timing: Effekseer runs at 60 FPS (1 MC tick = 3 Effekseer frames).
Color palette matches Cinder Liturgy armor & Six Seals icons under no-shader baseline:
- Inferno Claw melee/burst: Crimson Lacquer -> Molten Gold core + Bronze rim
- Taotie Abyss/Devour/Step/Harvest: Abyss Purple -> Soul Teal / Crimson Silk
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

# No-shader high-contrast palette
CRIMSON = (212, 34, 44)
CRIMSON_DARK = (126, 16, 26)
MOLTEN_GOLD = (255, 184, 68)
BRONZE = (204, 154, 76)
WHITE_HOT = (255, 242, 214)

ABYSS_PURPLE = (118, 34, 186)
ABYSS_DARK = (58, 16, 102)
VIOLET_BRIGHT = (204, 104, 255)
SOUL_TEAL = (78, 242, 210)
COLD_CYAN = (86, 226, 255)
BLOOD_ROSE = (232, 46, 86)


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
    alpha_start: int = 240,
    color_end=MOLTEN_GOLD,
    alpha_end: int = 195,
    billboard: int = 0,  # 0=Billboard, 3=Fixed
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
    color_start=CRIMSON,
    alpha_start: int = 230,
    color_end=CRIMSON_DARK,
    alpha_end: int = 185,
    blend: int = 2,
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

    # 1. claw_z_dash (Z): Instant 0-2t peak X-cross 4-claw slash along 6m dash path
    fx["claw_z_dash"] = wrap_project("\n".join([
        model_node(
            "CrossBase", "models/claw_cross_x.efkmodel", "textures/claw_4stripe.png",
            life=28, pos=(0, -0.1, 0), vel=(0, 0, 0.04),
            scale_start=(0.55, 0.55, 0.45), scale_end=(1.15, 1.05, 1.12),
            color_start=CRIMSON, alpha_start=215, color_end=CRIMSON_DARK, alpha_end=150,
            blend=1, fade_in=1, fade_out=10,
        ),
        model_node(
            "CrossCore", "models/claw_cross_x.efkmodel", "textures/claw_4stripe.png",
            life=22, pos=(0, -0.08, 0.05), vel=(0, 0, 0.06),
            scale_start=(0.50, 0.50, 0.40), scale_end=(1.05, 0.95, 1.08),
            color_start=WHITE_HOT, alpha_start=235, color_end=MOLTEN_GOLD, alpha_end=180,
            blend=2, fade_in=1, fade_out=9,
        ),
        sprite_node(
            "DashEmbers", "textures/spark_shard.png", count=18, life=28, life_var=6,
            pos=(0, -0.1, 2.6), pos_var=(1.1, 0.45, 2.0),
            vel=(0, 0.03, 0.14), vel_var=(0.08, 0.04, 0.07),
            scale_start=(0.40, 0.40, 0.40), scale_end=(0.04, 0.04, 0.04),
            color_start=MOLTEN_GOLD, alpha_start=240, color_end=CRIMSON, alpha_end=180,
            billboard=0, blend=2, fade_in=1, fade_out=8,
        ),
    ]), end_frame=34)

    # 2. claw_x_cast (X cast): Narrow forward violet crystal triple-release arc
    fx["claw_x_cast"] = wrap_project("\n".join([
        model_node(
            "VioletFanBase", "models/claw_arc_fan.efkmodel", "textures/claw_4stripe.png",
            life=22, pos=(0, -0.15, -0.35), vel=(0, 0, 0.07),
            scale_start=(0.35, 0.35, 0.35), scale_end=(0.68, 0.55, 0.68),
            color_start=ABYSS_PURPLE, alpha_start=210, color_end=ABYSS_DARK, alpha_end=145,
            blend=1, fade_in=1, fade_out=8,
        ),
        model_node(
            "VioletFanGlow", "models/claw_arc_fan.efkmodel", "textures/claw_4stripe.png",
            life=18, pos=(0, -0.14, -0.30), vel=(0, 0, 0.09),
            scale_start=(0.32, 0.32, 0.32), scale_end=(0.62, 0.48, 0.62),
            color_start=WHITE_HOT, alpha_start=225, color_end=VIOLET_BRIGHT, alpha_end=175,
            blend=2, fade_in=1, fade_out=7,
        ),
        sprite_node(
            "VioletShards", "textures/spark_shard.png", count=10, life=22, life_var=4,
            pos=(0, -0.1, 0.8), pos_var=(0.55, 0.2, 0.2),
            vel=(0, 0.01, 0.16), vel_var=(0.07, 0.04, 0.06),
            scale_start=(0.36, 0.36, 0.36), scale_end=(0.04, 0.04, 0.04),
            color_start=VIOLET_BRIGHT, alpha_start=240, color_end=ABYSS_PURPLE, alpha_end=180,
            billboard=0, blend=2, fade_in=1, fade_out=7,
        ),
    ]), end_frame=28)

    # 3. claw_x_hit (X wave hit): Crisp violet-crimson piercing slash burst
    fx["claw_x_hit"] = wrap_project("\n".join([
        sprite_node(
            "HitFlashA", "textures/spark_shard.png", count=1, life=18, life_var=0,
            rot=(0, 0, 35), rot_vel=(0, 0, 4),
            scale_start=(0.45, 0.9, 0.45), scale_end=(1.65, 2.3, 1.65),
            color_start=WHITE_HOT, alpha_start=240, color_end=VIOLET_BRIGHT, alpha_end=175,
            billboard=0, blend=2, fade_in=1, fade_out=8,
        ),
        sprite_node(
            "HitFlashB", "textures/spark_shard.png", count=1, life=18, life_var=0,
            rot=(0, 0, -55), rot_vel=(0, 0, -4),
            scale_start=(0.40, 0.8, 0.40), scale_end=(1.45, 2.0, 1.45),
            color_start=VIOLET_BRIGHT, alpha_start=220, color_end=BLOOD_ROSE, alpha_end=165,
            billboard=0, blend=2, fade_in=1, fade_out=8,
        ),
        sprite_node(
            "HitShards", "textures/spark_shard.png", count=8, life=20, life_var=4,
            vel=(0, 0.02, 0), vel_var=(0.12, 0.12, 0.12),
            scale_start=(0.34, 0.34, 0.34), scale_end=(0.03, 0.03, 0.03),
            color_start=VIOLET_BRIGHT, alpha_start=240, color_end=CRIMSON, alpha_end=180,
            billboard=0, blend=2, fade_in=1, fade_out=7,
        ),
    ]), end_frame=24)

    # 4. claw_c_start (C roar start): Short crisp ground crimson warning ring (interrupt-safe!)
    fx["claw_c_start"] = wrap_project("\n".join([
        sprite_node(
            "RoarRingBase", "textures/taotie_rune_ring.png", count=1, life=18, life_var=0,
            pos=(0, -0.88, 0), rot=(90, 0, 0), rot_vel=(0, 0, 8),
            scale_start=(0.9, 0.9, 0.9), scale_end=(3.6, 3.6, 3.6),
            color_start=CRIMSON, alpha_start=220, color_end=BRONZE, alpha_end=165,
            billboard=3, blend=1, fade_in=1, fade_out=6,
        ),
        sprite_node(
            "RoarRingGlow", "textures/taotie_rune_ring.png", count=1, life=16, life_var=0,
            pos=(0, -0.84, 0), rot=(90, 0, 0), rot_vel=(0, 0, -10),
            scale_start=(0.8, 0.8, 0.8), scale_end=(3.4, 3.4, 3.4),
            color_start=MOLTEN_GOLD, alpha_start=230, color_end=CRIMSON, alpha_end=175,
            billboard=3, blend=2, fade_in=1, fade_out=6,
        ),
    ]), end_frame=22)

    # 5. claw_c_slash (C 4-hit flurry, client rotates roll per step -28/+28/-8/+42 deg!)
    fx["claw_c_slash"] = wrap_project("\n".join([
        model_node(
            "FlurryArcBase", "models/claw_arc_fan.efkmodel", "textures/claw_4stripe.png",
            life=18, pos=(0, -0.12, 0), vel=(0, 0, 0.05),
            scale_start=(0.72, 0.72, 0.72), scale_end=(1.06, 0.95, 1.06),
            color_start=CRIMSON, alpha_start=220, color_end=CRIMSON_DARK, alpha_end=150,
            blend=1, fade_in=1, fade_out=7,
        ),
        model_node(
            "FlurryArcCore", "models/claw_arc_fan.efkmodel", "textures/claw_4stripe.png",
            life=15, pos=(0, -0.10, 0.04), vel=(0, 0, 0.07),
            scale_start=(0.68, 0.68, 0.68), scale_end=(1.02, 0.90, 1.02),
            color_start=WHITE_HOT, alpha_start=235, color_end=MOLTEN_GOLD, alpha_end=185,
            blend=2, fade_in=1, fade_out=6,
        ),
        sprite_node(
            "FlurrySparks", "textures/spark_shard.png", count=10, life=18, life_var=4,
            pos=(0, -0.05, 2.2), pos_var=(1.5, 0.35, 0.6),
            vel=(0, 0.03, 0.12), vel_var=(0.08, 0.05, 0.06),
            scale_start=(0.38, 0.38, 0.38), scale_end=(0.04, 0.04, 0.04),
            color_start=MOLTEN_GOLD, alpha_start=240, color_end=CRIMSON, alpha_end=185,
            billboard=0, blend=2, fade_in=1, fade_out=6,
        ),
    ]), end_frame=24)

    # 6. claw_c_slam (C 5th-hit execute finisher): Exact 4.8m bronze rune ring + 3 erupting claw pillars
    fx["claw_c_slam"] = wrap_project("\n".join([
        sprite_node(
            "SlamRuneBase", "textures/taotie_rune_ring.png", count=1, life=46, life_var=0,
            pos=(0, 0.08, 0), rot=(90, 0, 0), rot_vel=(0, 0, 2.5),
            scale_start=(2.2, 2.2, 2.2), scale_end=(9.6, 9.6, 9.6),
            color_start=CRIMSON_DARK, alpha_start=225, color_end=BRONZE, alpha_end=150,
            billboard=3, blend=1, fade_in=1, fade_out=16,
        ),
        sprite_node(
            "SlamRuneGlow", "textures/taotie_rune_ring.png", count=1, life=42, life_var=0,
            pos=(0, 0.12, 0), rot=(90, 0, 0), rot_vel=(0, 0, -3.5),
            scale_start=(2.0, 2.0, 2.0), scale_end=(9.4, 9.4, 9.4),
            color_start=MOLTEN_GOLD, alpha_start=235, color_end=CRIMSON, alpha_end=175,
            billboard=3, blend=2, fade_in=1, fade_out=14,
        ),
        model_node(
            "SlamPillarsBase", "models/slam_claw_pillars.efkmodel", "textures/rift_mask.png",
            life=38, pos=(0, 0.02, 0), rot_vel=(0, 3.0, 0),
            scale_start=(0.75, 0.25, 0.75), scale_end=(1.75, 1.25, 1.75),
            color_start=CRIMSON, alpha_start=225, color_end=CRIMSON_DARK, alpha_end=150,
            blend=1, fade_in=1, fade_out=14,
        ),
        model_node(
            "SlamPillarsGlow", "models/slam_claw_pillars.efkmodel", "textures/claw_4stripe.png",
            life=34, pos=(0, 0.04, 0), rot_vel=(0, -4.0, 0),
            scale_start=(0.68, 0.22, 0.68), scale_end=(1.65, 1.18, 1.65),
            color_start=WHITE_HOT, alpha_start=235, color_end=MOLTEN_GOLD, alpha_end=180,
            blend=2, fade_in=1, fade_out=12,
        ),
        sprite_node(
            "SlamDebris", "textures/spark_shard.png", count=24, life=42, life_var=8,
            pos=(0, 0.25, 0), pos_var=(1.8, 0.2, 1.8),
            vel=(0, 0.19, 0), vel_var=(0.18, 0.10, 0.18),
            acc=(0, -0.008, 0),
            scale_start=(0.48, 0.48, 0.48), scale_end=(0.05, 0.05, 0.05),
            color_start=MOLTEN_GOLD, alpha_start=245, color_end=CRIMSON, alpha_end=190,
            billboard=0, blend=2, fade_in=1, fade_out=12,
        ),
    ]), end_frame=52)

    # 7. skill_v_devour (V): Exact 130-deg x 8.5m suction vortex + teal soul filaments pulling inward
    fx["skill_v_devour"] = wrap_project("\n".join([
        model_node(
            "DevourFanBase", "models/devour_fan_vortex.efkmodel", "textures/vortex_streaks.png",
            life=42, pos=(0, -0.78, 0), vel=(0, 0, -0.03),
            scale_start=(1.04, 1.0, 1.04), scale_end=(0.72, 0.85, 0.68),
            color_start=ABYSS_DARK, alpha_start=215, color_end=ABYSS_PURPLE, alpha_end=150,
            blend=1, fade_in=2, fade_out=14,
        ),
        model_node(
            "DevourFanSoul", "models/devour_fan_vortex.efkmodel", "textures/vortex_streaks.png",
            life=38, pos=(0, -0.72, 0.05), vel=(0, 0, -0.05),
            scale_start=(1.02, 1.0, 1.02), scale_end=(0.58, 0.80, 0.52),
            color_start=SOUL_TEAL, alpha_start=225, color_end=VIOLET_BRIGHT, alpha_end=175,
            blend=2, fade_in=1, fade_out=12,
        ),
        sprite_node(
            "DevourMouthRing", "textures/taotie_rune_ring.png", count=1, life=36, life_var=0,
            pos=(0, -0.25, 1.85), rot_vel=(0, 0, -10),
            scale_start=(2.6, 2.6, 2.6), scale_end=(0.55, 0.55, 0.55),
            color_start=VIOLET_BRIGHT, alpha_start=230, color_end=BRONZE, alpha_end=175,
            billboard=3, blend=2, fade_in=2, fade_out=10,
        ),
        sprite_node(
            "SoulFilaments", "textures/spark_shard.png", count=24, life=36, life_var=6,
            pos=(0, -0.2, 5.2), pos_var=(3.2, 0.55, 2.4),
            vel=(0, 0.01, -0.22), vel_var=(0.08, 0.04, 0.06),
            scale_start=(0.42, 0.42, 0.42), scale_end=(0.05, 0.05, 0.05),
            color_start=SOUL_TEAL, alpha_start=245, color_end=VIOLET_BRIGHT, alpha_end=195,
            billboard=0, blend=2, fade_in=1, fade_out=10,
        ),
    ]), end_frame=48)

    # 8. skill_b_arrive (B landing): Crisp vertical spatial-rift tear + ground slit (NOT a shield dome!)
    fx["skill_b_arrive"] = wrap_project("\n".join([
        model_node(
            "RiftTearBase", "models/rift_column.efkmodel", "textures/rift_mask.png",
            life=24, pos=(0, 0.02, 0), rot_vel=(0, 12, 0),
            scale_start=(1.15, 0.85, 1.15), scale_end=(0.35, 1.10, 0.35),
            color_start=ABYSS_DARK, alpha_start=215, color_end=ABYSS_PURPLE, alpha_end=145,
            blend=1, fade_in=1, fade_out=8,
        ),
        model_node(
            "RiftTearEdge", "models/rift_column.efkmodel", "textures/rift_mask.png",
            life=20, pos=(0, 0.04, 0), rot_vel=(0, -14, 0),
            scale_start=(1.05, 0.80, 1.05), scale_end=(0.25, 1.05, 0.25),
            color_start=COLD_CYAN, alpha_start=230, color_end=VIOLET_BRIGHT, alpha_end=175,
            blend=2, fade_in=1, fade_out=7,
        ),
        sprite_node(
            "StepRing", "textures/taotie_rune_ring.png", count=1, life=22, life_var=0,
            pos=(0, 0.06, 0), rot=(90, 0, 0), rot_vel=(0, 0, 9),
            scale_start=(2.2, 2.2, 2.2), scale_end=(0.8, 0.8, 0.8),
            color_start=COLD_CYAN, alpha_start=225, color_end=ABYSS_PURPLE, alpha_end=165,
            billboard=3, blend=2, fade_in=1, fade_out=8,
        ),
        sprite_node(
            "StepShards", "textures/spark_shard.png", count=10, life=22, life_var=4,
            pos=(0, 0.9, 0), pos_var=(0.65, 0.55, 0.65),
            vel=(0, 0.03, 0), vel_var=(0.06, 0.04, 0.06),
            scale_start=(0.36, 0.36, 0.36), scale_end=(0.04, 0.04, 0.04),
            color_start=COLD_CYAN, alpha_start=240, color_end=VIOLET_BRIGHT, alpha_end=185,
            billboard=0, blend=2, fade_in=1, fade_out=7,
        ),
    ]), end_frame=28)

    # 9. skill_r_absorb (R harvest absorb): Inward crimson-purple power surge (scaled by power 1..6 on client)
    fx["skill_r_absorb"] = wrap_project("\n".join([
        model_node(
            "AbsorbColumnBase", "models/rift_column.efkmodel", "textures/rift_mask.png",
            life=34, pos=(0, -0.95, 0), rot_vel=(0, 9, 0),
            scale_start=(1.65, 0.90, 1.65), scale_end=(0.75, 1.15, 0.75),
            color_start=ABYSS_PURPLE, alpha_start=210, color_end=CRIMSON, alpha_end=150,
            blend=1, fade_in=2, fade_out=12,
        ),
        model_node(
            "AbsorbColumnGlow", "models/rift_column.efkmodel", "textures/rift_mask.png",
            life=30, pos=(0, -0.92, 0), rot_vel=(0, -11, 0),
            scale_start=(1.55, 0.85, 1.55), scale_end=(0.68, 1.12, 0.68),
            color_start=BLOOD_ROSE, alpha_start=230, color_end=MOLTEN_GOLD, alpha_end=180,
            blend=2, fade_in=1, fade_out=10,
        ),
        sprite_node(
            "AbsorbRune", "textures/taotie_rune_ring.png", count=1, life=34, life_var=0,
            pos=(0, -0.85, 0), vel=(0, 0.045, 0), rot=(90, 0, 0), rot_vel=(0, 0, 8),
            scale_start=(3.0, 3.0, 3.0), scale_end=(1.2, 1.2, 1.2),
            color_start=BLOOD_ROSE, alpha_start=235, color_end=MOLTEN_GOLD, alpha_end=185,
            billboard=3, blend=2, fade_in=2, fade_out=10,
        ),
        sprite_node(
            "AbsorbSparks", "textures/spark_shard.png", count=18, life=32, life_var=6,
            pos=(0, 0.0, 0), pos_var=(0.95, 0.55, 0.95),
            vel=(0, 0.09, 0), vel_var=(0.05, 0.04, 0.05),
            scale_start=(0.40, 0.40, 0.40), scale_end=(0.04, 0.04, 0.04),
            color_start=MOLTEN_GOLD, alpha_start=245, color_end=BLOOD_ROSE, alpha_end=190,
            billboard=0, blend=2, fade_in=1, fade_out=10,
        ),
    ]), end_frame=40)

    # 10. awaken (Irreversible transformation burst): Bronze ritual circle + claw pillars + abyssal column
    fx["awaken"] = wrap_project("\n".join([
        sprite_node(
            "AwakenRuneBase", "textures/taotie_rune_ring.png", count=1, life=66, life_var=0,
            pos=(0, -0.92, 0), rot=(90, 0, 0), rot_vel=(0, 0, 3.5),
            scale_start=(1.6, 1.6, 1.6), scale_end=(6.2, 6.2, 6.2),
            color_start=CRIMSON_DARK, alpha_start=220, color_end=BRONZE, alpha_end=160,
            billboard=3, blend=1, fade_in=2, fade_out=22,
        ),
        sprite_node(
            "AwakenRuneGlow", "textures/taotie_rune_ring.png", count=1, life=62, life_var=0,
            pos=(0, -0.88, 0), rot=(90, 0, 0), rot_vel=(0, 0, -4.5),
            scale_start=(1.4, 1.4, 1.4), scale_end=(6.0, 6.0, 6.0),
            color_start=MOLTEN_GOLD, alpha_start=235, color_end=CRIMSON, alpha_end=185,
            billboard=3, blend=2, fade_in=2, fade_out=20,
        ),
        model_node(
            "AwakenPillars", "models/slam_claw_pillars.efkmodel", "textures/rift_mask.png",
            life=54, pos=(0, -0.95, 0), rot_vel=(0, 4.0, 0),
            scale_start=(0.8, 0.25, 0.8), scale_end=(1.45, 1.25, 1.45),
            color_start=CRIMSON, alpha_start=220, color_end=ABYSS_PURPLE, alpha_end=165,
            blend=2, fade_in=2, fade_out=18,
        ),
        model_node(
            "AwakenColumn", "models/rift_column.efkmodel", "textures/crackle_noise.png",
            life=50, pos=(0, -0.95, 0), rot_vel=(0, -7.0, 0),
            scale_start=(1.4, 0.6, 1.4), scale_end=(2.2, 1.5, 2.2),
            color_start=ABYSS_PURPLE, alpha_start=190, color_end=CRIMSON, alpha_end=135,
            blend=1, fade_in=2, fade_out=18,
        ),
        sprite_node(
            "AwakenEmbers", "textures/spark_shard.png", count=28, life=60, life_var=10,
            pos=(0, -0.4, 0), pos_var=(1.5, 0.3, 1.5),
            vel=(0, 0.14, 0), vel_var=(0.12, 0.08, 0.12),
            scale_start=(0.48, 0.48, 0.48), scale_end=(0.05, 0.05, 0.05),
            color_start=MOLTEN_GOLD, alpha_start=245, color_end=CRIMSON, alpha_end=190,
            billboard=0, blend=2, fade_in=2, fade_out=16,
        ),
    ]), end_frame=74)

    # 11. devour_complete (Weapon devoured permanent growth pulse)
    fx["devour_complete"] = wrap_project("\n".join([
        sprite_node(
            "DevourPulseBase", "textures/taotie_rune_ring.png", count=1, life=34, life_var=0,
            pos=(0, -0.95, 0), vel=(0, 0.055, 0), rot=(90, 0, 0), rot_vel=(0, 0, 7),
            scale_start=(2.6, 2.6, 2.6), scale_end=(1.1, 1.1, 1.1),
            color_start=CRIMSON, alpha_start=225, color_end=BRONZE, alpha_end=175,
            billboard=3, blend=1, fade_in=1, fade_out=10,
        ),
        sprite_node(
            "DevourPulseGlow", "textures/taotie_rune_ring.png", count=1, life=30, life_var=0,
            pos=(0, -0.92, 0), vel=(0, 0.06, 0), rot=(90, 0, 0), rot_vel=(0, 0, -9),
            scale_start=(2.5, 2.5, 2.5), scale_end=(1.0, 1.0, 1.0),
            color_start=MOLTEN_GOLD, alpha_start=235, color_end=CRIMSON, alpha_end=185,
            billboard=3, blend=2, fade_in=1, fade_out=10,
        ),
        sprite_node(
            "DevourEmbers", "textures/spark_shard.png", count=18, life=32, life_var=6,
            pos=(0, 0.0, 0), pos_var=(0.85, 0.45, 0.85),
            vel=(0, 0.11, 0), vel_var=(0.07, 0.05, 0.07),
            scale_start=(0.40, 0.40, 0.40), scale_end=(0.04, 0.04, 0.04),
            color_start=MOLTEN_GOLD, alpha_start=245, color_end=ABYSS_PURPLE, alpha_end=190,
            billboard=0, blend=2, fade_in=1, fade_out=10,
        ),
    ]), end_frame=40)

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
