#!/usr/bin/env python3
"""Build and compile all 12 Effekseer 1.70e (.efkefc format 1710) VFX for Zulan Titan.

Rules enforced per docs/VFX_WORKFLOW.md:
- <ToolVersion>1.60</ToolVersion> so Effekseer 1.70e preserves ALL ColorAll_Easing / Color_Easing keys.
- Ground shockwaves use 3D XZ-plane models/ground_disc.efkmodel (100% flat from every angle).
- High-saturation opaque-core silhouettes use AlphaBlend=1 (Alpha) with rich dark->bright RGBA textures;
  controlled accent highlights use low-alpha AlphaBlend=2 (Additive) only where needed, zero whiteout!
"""

import argparse
import shutil
import subprocess
import sys
from pathlib import Path
from xml.sax.saxutils import escape

ROOT = Path(__file__).resolve().parents[3]
DEFAULT_EFFEK_DIR = ROOT / "gpt_gemini工作区/模组开发/zulan_titan/src/main/resources/assets/zulan_titan/effeks"
DEFAULT_WORK = ROOT / "tools/vfx/.work/zulan_titan"
DEFAULT_BUILD_TOOL = ROOT / "tools/vfx/effekseer_build.py"

PURE = (255, 255, 255)
COBALT = (20, 145, 255)
CYAN = (42, 238, 255)
DEEP_BLUE = (18, 86, 235)
INDIGO = (108, 72, 255)
CRIMSON = (255, 34, 48)
MOLTEN = (255, 138, 24)
AMBER = (255, 178, 28)


def pva_vec(x=0.0, y=0.0, z=0.0, dx=0.0, dy=0.0, dz=0.0) -> str:
    def axis(tag, c, d):
        return f"<{tag}><Center>{c:.4f}</Center><Max>{c+d:.4f}</Max><Min>{c-d:.4f}</Min></{tag}>"
    return axis("X", x, dx) + axis("Y", y, dy) + axis("Z", z, dz)


def rgb_block(c, a) -> str:
    r, g, b = c
    def ch(tag, v):
        return f"<{tag}><Center>{v}</Center><Max>{v}</Max><Min>{v}</Min></{tag}>"
    return ch("R", r) + ch("G", g) + ch("B", b) + ch("A", a)


def wrap_project(nodes_xml: str, end_frame: int = 75) -> str:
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
    scale_end=(1.6, 1.6, 1.6),
    color_start=PURE,
    alpha_start: int = 250,
    color_end=CYAN,
    alpha_end: int = 185,
    billboard: int = 0,
    blend: int = 1,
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
    life: int = 30,
    pos=(0.0, 0.0, 0.0),
    vel=(0.0, 0.0, 0.0),
    rot=(0.0, 0.0, 0.0),
    rot_vel=(0.0, 0.0, 0.0),
    scale_start=(1.0, 1.0, 1.0),
    scale_end=(2.0, 2.0, 2.0),
    color_start=PURE,
    alpha_start: int = 252,
    color_end=PURE,
    alpha_end: int = 210,
    blend: int = 1,
    culling: int = 2,
    fade_in: int = 1,
    fade_out: int = 10,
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

    # 1. wake_pulse: startup scan ring + optic shards
    fx["wake_pulse"] = wrap_project("\n".join([
        model_node("ScanRingOuter", "models/ground_disc.efkmodel", "textures/mech_shock_ring.png",
                   life=42, pos=(0, 0.05, 0), rot_vel=(0, 2.2, 0),
                   scale_start=(1.6, 1.0, 1.6), scale_end=(6.8, 1.0, 6.8),
                   color_start=PURE, alpha_start=252, color_end=COBALT, alpha_end=195, blend=1, fade_out=12),
        model_node("ScanRingInner", "models/ground_disc.efkmodel", "textures/mech_gravity_sigil.png",
                   life=36, pos=(0, 0.10, 0), rot_vel=(0, -3.5, 0),
                   scale_start=(1.2, 1.0, 1.2), scale_end=(4.2, 1.0, 4.2),
                   color_start=CYAN, alpha_start=240, color_end=DEEP_BLUE, alpha_end=175, blend=1, fade_out=10),
        sprite_node("WakeShards", "textures/mech_spark_shard.png", count=26, life=28, gen_time=0.4,
                    pos=(0, 2.8, 0), pos_var=(1.8, 1.5, 1.8), vel=(0, 0.12, 0), vel_var=(0.14, 0.08, 0.14),
                    scale_start=(0.55, 0.95, 0.55), scale_end=(0.18, 0.35, 0.18),
                    color_start=PURE, alpha_start=250, color_end=CYAN, alpha_end=160, blend=1),
    ]), end_frame=50)

    # 2. charge_dash_burst: Mach shock-cone + roaring plasma slipstream
    fx["charge_dash_burst"] = wrap_project("\n".join([
        model_node("MachConeMain", "models/dash_cone.efkmodel", "textures/mech_dash_cone.png",
                   life=30, pos=(0, 0.0, 0.4), vel=(0, 0, 0.08), rot_vel=(0, 0, 6.5),
                   scale_start=(0.95, 0.95, 0.85), scale_end=(1.55, 1.55, 1.45),
                   color_start=PURE, alpha_start=255, color_end=COBALT, alpha_end=210, blend=1, fade_out=10),
        model_node("MachConeInner", "models/dash_cone.efkmodel", "textures/mech_dash_cone.png",
                   life=24, pos=(0, 0.0, 0.8), vel=(0, 0, 0.10), rot_vel=(0, 0, -9.0),
                   scale_start=(0.65, 0.65, 0.72), scale_end=(1.15, 1.15, 1.20),
                   color_start=CYAN, alpha_start=145, color_end=COBALT, alpha_end=80, blend=2, fade_out=8),
        sprite_node("JetShards", "textures/mech_spark_shard.png", count=34, life=22, gen_time=0.25,
                    pos=(0, 0.0, -0.5), pos_var=(1.6, 1.4, 1.2), vel=(0, 0.02, -0.28), vel_var=(0.12, 0.10, 0.12),
                    scale_start=(0.62, 1.25, 0.62), scale_end=(0.20, 0.45, 0.20),
                    color_start=PURE, alpha_start=252, color_end=COBALT, alpha_end=165, blend=1),
    ]), end_frame=36)

    # 3. charge_dash_impact: Heavy kinetic collision burst
    fx["charge_dash_impact"] = wrap_project("\n".join([
        model_node("HitWall", "models/shock_wall.efkmodel", "textures/mech_shock_wall.png",
                   life=24, pos=(0, 0.0, 0), rot=(90, 0, 0), rot_vel=(0, 0, 5.0),
                   scale_start=(1.0, 0.9, 1.0), scale_end=(3.6, 2.2, 3.6),
                   color_start=PURE, alpha_start=252, color_end=COBALT, alpha_end=195, blend=1, fade_out=8),
        sprite_node("HitSparks", "textures/mech_spark_shard.png", count=28, life=20, gen_time=0.1,
                    pos=(0, 0, 0), pos_var=(0.5, 0.5, 0.5), vel=(0, 0.08, 0), vel_var=(0.30, 0.22, 0.30),
                    acc=(0, -0.012, 0), scale_start=(0.70, 1.10, 0.70), scale_end=(0.18, 0.30, 0.18),
                    color_start=PURE, alpha_start=255, color_end=CYAN, alpha_end=170, blend=1),
    ]), end_frame=30)

    # 4. ground_punch_wave: Massive expanding 3D hex shockwave disc + rising plasma wave wall (normal blue)
    fx["ground_punch_wave"] = wrap_project("\n".join([
        model_node("PunchRingMain", "models/ground_disc.efkmodel", "textures/mech_shock_ring.png",
                   life=42, pos=(0, 0.05, 0), rot_vel=(0, 2.6, 0),
                   scale_start=(1.6, 1.0, 1.6), scale_end=(9.5, 1.0, 9.5),
                   color_start=PURE, alpha_start=255, color_end=COBALT, alpha_end=215, blend=1, fade_out=12),
        model_node("PunchRingInner", "models/ground_disc.efkmodel", "textures/mech_shock_ring.png",
                   life=34, pos=(0, 0.09, 0), rot_vel=(0, -4.2, 0),
                   scale_start=(1.0, 1.0, 1.0), scale_end=(6.4, 1.0, 6.4),
                   color_start=CYAN, alpha_start=150, color_end=COBALT, alpha_end=85, blend=2, fade_out=10),
        model_node("PunchShockWall", "models/shock_wall.efkmodel", "textures/mech_shock_wall.png",
                   life=36, pos=(0, 0.02, 0), rot_vel=(0, 3.0, 0),
                   scale_start=(1.4, 0.8, 1.4), scale_end=(8.6, 2.6, 8.6),
                   color_start=PURE, alpha_start=252, color_end=DEEP_BLUE, alpha_end=195, blend=1, fade_out=11),
        sprite_node("PunchShards", "textures/mech_spark_shard.png", count=42, life=30, gen_time=0.15,
                    pos=(0, 0.4, 0), pos_var=(2.4, 0.3, 2.4), vel=(0, 0.34, 0), vel_var=(0.36, 0.18, 0.36),
                    acc=(0, -0.018, 0), scale_start=(0.75, 1.35, 0.75), scale_end=(0.24, 0.42, 0.24),
                    color_start=PURE, alpha_start=255, color_end=CYAN, alpha_end=180, blend=1),
    ]), end_frame=48)

    # 5. ground_punch_wave_overload: Crimson overload variant
    fx["ground_punch_wave_overload"] = wrap_project("\n".join([
        model_node("PunchRingRed", "models/ground_disc.efkmodel", "textures/mech_shock_ring_red.png",
                   life=42, pos=(0, 0.05, 0), rot_vel=(0, 3.0, 0),
                   scale_start=(1.8, 1.0, 1.8), scale_end=(10.5, 1.0, 10.5),
                   color_start=PURE, alpha_start=255, color_end=CRIMSON, alpha_end=220, blend=1, fade_out=12),
        model_node("PunchWallRed", "models/shock_wall.efkmodel", "textures/mech_shock_wall_red.png",
                   life=36, pos=(0, 0.02, 0), rot_vel=(0, -3.6, 0),
                   scale_start=(1.6, 0.9, 1.6), scale_end=(9.2, 2.9, 9.2),
                   color_start=PURE, alpha_start=252, color_end=MOLTEN, alpha_end=195, blend=1, fade_out=11),
        sprite_node("PunchShardsRed", "textures/mech_spark_shard_red.png", count=46, life=30, gen_time=0.15,
                    pos=(0, 0.4, 0), pos_var=(2.6, 0.3, 2.6), vel=(0, 0.38, 0), vel_var=(0.40, 0.20, 0.40),
                    acc=(0, -0.018, 0), scale_start=(0.80, 1.40, 0.80), scale_end=(0.26, 0.45, 0.26),
                    color_start=PURE, alpha_start=255, color_end=MOLTEN, alpha_end=185, blend=1),
    ]), end_frame=48)

    # 6. light_sweep_charge: Tight converging optic charge ring at chest lens
    fx["light_sweep_charge"] = wrap_project("\n".join([
        model_node("OpticChargeDisc", "models/ground_disc.efkmodel", "textures/mech_shock_ring.png",
                   life=34, pos=(0, 0, 0), rot=(90, 0, 0), rot_vel=(0, 0, 10.0),
                   scale_start=(2.6, 1.0, 2.6), scale_end=(0.55, 1.0, 0.55),
                   color_start=PURE, alpha_start=252, color_end=CYAN, alpha_end=235, blend=1, fade_out=6),
        sprite_node("OpticNeedles", "textures/mech_spark_shard.png", count=24, life=24, gen_time=0.5,
                    pos=(0, 0, 0), pos_var=(1.8, 1.8, 0.8), vel=(0, 0, 0), vel_var=(0.06, 0.06, 0.06),
                    scale_start=(0.48, 0.90, 0.48), scale_end=(0.12, 0.25, 0.12),
                    color_start=PURE, alpha_start=252, color_end=CYAN, alpha_end=190, blend=1),
    ]), end_frame=40)

    # 7. gravity_pull_field: Swirling 3D gravity vortex funnel + indigo-cobalt hex ground sigil
    fx["gravity_pull_field"] = wrap_project("\n".join([
        model_node("GravGroundHex", "models/ground_disc.efkmodel", "textures/mech_gravity_sigil.png",
                   life=64, pos=(0, 0.06, 0), rot_vel=(0, -3.4, 0),
                   scale_start=(8.6, 1.0, 8.6), scale_end=(3.2, 1.0, 3.2),
                   color_start=PURE, alpha_start=252, color_end=INDIGO, alpha_end=215, blend=1, fade_out=12),
        model_node("GravFunnel", "models/gravity_vortex.efkmodel", "textures/mech_shock_wall.png",
                   life=58, pos=(0, 0.04, 0), rot_vel=(0, 5.2, 0),
                   scale_start=(2.2, 1.5, 2.2), scale_end=(0.95, 1.05, 0.95),
                   color_start=PURE, alpha_start=248, color_end=INDIGO, alpha_end=200, blend=1, fade_out=12),
        sprite_node("GravPullShards", "textures/mech_spark_shard.png", count=40, life=36, gen_time=0.6,
                    pos=(0, 1.8, 0), pos_var=(5.5, 1.6, 5.5), vel=(0, -0.05, 0), vel_var=(0.16, 0.08, 0.16),
                    scale_start=(0.65, 1.15, 0.65), scale_end=(0.22, 0.35, 0.22),
                    color_start=PURE, alpha_start=250, color_end=INDIGO, alpha_end=180, blend=1),
    ]), end_frame=70)

    # 8. gravity_slam_ring: High-impact crush wave at tick 51 of Gravity Pull
    fx["gravity_slam_ring"] = wrap_project("\n".join([
        model_node("SlamRingOuter", "models/ground_disc.efkmodel", "textures/mech_gravity_sigil.png",
                   life=42, pos=(0, 0.06, 0), rot_vel=(0, 4.0, 0),
                   scale_start=(1.8, 1.0, 1.8), scale_end=(9.2, 1.0, 9.2),
                   color_start=PURE, alpha_start=255, color_end=COBALT, alpha_end=215, blend=1, fade_out=12),
        model_node("SlamWall", "models/shock_wall.efkmodel", "textures/mech_shock_wall.png",
                   life=36, pos=(0, 0.04, 0), rot_vel=(0, -3.5, 0),
                   scale_start=(1.5, 1.0, 1.5), scale_end=(8.4, 3.0, 8.4),
                   color_start=PURE, alpha_start=252, color_end=INDIGO, alpha_end=200, blend=1, fade_out=10),
        sprite_node("SlamBurst", "textures/mech_spark_shard.png", count=44, life=30, gen_time=0.12,
                    pos=(0, 0.5, 0), pos_var=(2.2, 0.4, 2.2), vel=(0, 0.40, 0), vel_var=(0.38, 0.20, 0.38),
                    acc=(0, -0.020, 0), scale_start=(0.75, 1.35, 0.75), scale_end=(0.24, 0.40, 0.24),
                    color_start=PURE, alpha_start=255, color_end=CYAN, alpha_end=185, blend=1),
    ]), end_frame=48)

    # 9. overload_ignite: Explosive crimson protocol-override eruption around the 6-block mech
    fx["overload_ignite"] = wrap_project("\n".join([
        model_node("OverloadSpires", "models/overload_spire.efkmodel", "textures/mech_overload_burst.png",
                   life=48, pos=(0, 0.0, 0), rot_vel=(0, 3.2, 0),
                   scale_start=(0.65, 0.55, 0.65), scale_end=(1.55, 1.35, 1.55),
                   color_start=PURE, alpha_start=255, color_end=CRIMSON, alpha_end=210, blend=1, fade_out=14),
        model_node("OverloadGround", "models/ground_disc.efkmodel", "textures/mech_shock_ring_red.png",
                   life=50, pos=(0, 0.06, 0), rot_vel=(0, -4.0, 0),
                   scale_start=(2.0, 1.0, 2.0), scale_end=(10.2, 1.0, 10.2),
                   color_start=PURE, alpha_start=255, color_end=MOLTEN, alpha_end=215, blend=1, fade_out=14),
        model_node("OverloadWall", "models/shock_wall.efkmodel", "textures/mech_shock_wall_red.png",
                   life=42, pos=(0, 0.04, 0), rot_vel=(0, 2.4, 0),
                   scale_start=(1.8, 1.0, 1.8), scale_end=(8.6, 3.2, 8.6),
                   color_start=PURE, alpha_start=252, color_end=CRIMSON, alpha_end=195, blend=1, fade_out=12),
        sprite_node("OverloadSparks", "textures/mech_spark_shard_red.png", count=54, life=38, gen_time=0.25,
                    pos=(0, 3.0, 0), pos_var=(2.2, 1.8, 2.2), vel=(0, 0.24, 0), vel_var=(0.36, 0.24, 0.36),
                    acc=(0, -0.008, 0), scale_start=(0.82, 1.45, 0.82), scale_end=(0.24, 0.45, 0.24),
                    color_start=PURE, alpha_start=255, color_end=MOLTEN, alpha_end=185, blend=1),
    ]), end_frame=56)

    # 10. adaptive_armor_flash: Crisp curved hexagonal reactive armor barrier
    fx["adaptive_armor_flash"] = wrap_project("\n".join([
        model_node("HexShield", "models/hex_shield_arc.efkmodel", "textures/mech_hex_shield.png",
                   life=26, pos=(0, 0.0, 0), rot_vel=(0, 1.8, 0),
                   scale_start=(0.95, 0.95, 0.95), scale_end=(1.18, 1.15, 1.18),
                   color_start=PURE, alpha_start=250, color_end=CYAN, alpha_end=195, blend=1, fade_out=8),
        sprite_node("ArmorSparks", "textures/mech_spark_shard.png", count=18, life=20, gen_time=0.15,
                    pos=(0, 2.8, 0), pos_var=(1.8, 1.4, 1.8), vel=(0, 0.06, 0), vel_var=(0.20, 0.14, 0.20),
                    scale_start=(0.55, 0.88, 0.55), scale_end=(0.16, 0.28, 0.16),
                    color_start=PURE, alpha_start=252, color_end=CYAN, alpha_end=180, blend=1),
    ]), end_frame=32)

    # 11. orb_launch_flash: Pneumatic satellite bay ejection flash
    fx["orb_launch_flash"] = wrap_project("\n".join([
        model_node("BayRing", "models/ground_disc.efkmodel", "textures/mech_shock_ring.png",
                   life=22, pos=(0, 0, 0), rot=(90, 0, 0), rot_vel=(0, 0, 8.0),
                   scale_start=(0.45, 1.0, 0.45), scale_end=(2.4, 1.0, 2.4),
                   color_start=PURE, alpha_start=252, color_end=CYAN, alpha_end=195, blend=1, fade_out=7),
        sprite_node("BaySparks", "textures/mech_spark_shard.png", count=16, life=18, gen_time=0.1,
                    pos=(0, 0, 0), pos_var=(0.35, 0.35, 0.35), vel=(0, 0.14, 0), vel_var=(0.18, 0.16, 0.18),
                    scale_start=(0.50, 0.90, 0.50), scale_end=(0.16, 0.28, 0.16),
                    color_start=PURE, alpha_start=252, color_end=COBALT, alpha_end=175, blend=1),
    ]), end_frame=28)

    # 12. death_overload_collapse: Amber core venting & shutdown impact ring
    fx["death_overload_collapse"] = wrap_project("\n".join([
        model_node("CollapseRing", "models/ground_disc.efkmodel", "textures/mech_shock_ring_red.png",
                   life=50, pos=(0, 0.06, 0), rot_vel=(0, 1.8, 0),
                   scale_start=(1.6, 1.0, 1.6), scale_end=(8.2, 1.0, 8.2),
                   color_start=AMBER, alpha_start=250, color_end=CRIMSON, alpha_end=190, blend=1, fade_out=14),
        sprite_node("AmberSparks", "textures/mech_spark_shard_amber.png", count=48, life=42, gen_time=0.35,
                    pos=(0, 2.2, 0), pos_var=(2.0, 1.6, 2.0), vel=(0, 0.22, 0), vel_var=(0.28, 0.20, 0.28),
                    acc=(0, -0.014, 0), scale_start=(0.68, 1.15, 0.68), scale_end=(0.20, 0.34, 0.20),
                    color_start=PURE, alpha_start=252, color_end=AMBER, alpha_end=175, blend=1),
    ]), end_frame=56)

    return fx


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--effek-dir", type=Path, default=DEFAULT_EFFEK_DIR)
    parser.add_argument("--work", type=Path, default=DEFAULT_WORK)
    args = parser.parse_args()

    effek_dir = args.effek_dir.resolve()
    work = args.work.resolve()
    proj_dir = work / "projects"
    proj_dir.mkdir(parents=True, exist_ok=True)
    effek_dir.mkdir(parents=True, exist_ok=True)

    # Copy textures & models beside projects so Effekseer embeds exact relative paths
    for sub in ("textures", "models"):
        src = effek_dir / sub
        dst = proj_dir / sub
        if dst.exists():
            shutil.rmtree(dst)
        if src.exists():
            shutil.copytree(src, dst)

    effects = build_all()
    for name, xml in effects.items():
        proj_path = proj_dir / f"{name}.efkproj"
        out_path = effek_dir / f"{name}.efkefc"
        proj_path.write_text(xml, encoding="utf-8")
        print(f"[BUILD] {name}.efkproj -> {out_path.name}")
        subprocess.run(
            [sys.executable, str(DEFAULT_BUILD_TOOL), "export", str(proj_path), str(out_path)],
            check=True,
        )


if __name__ == "__main__":
    main()
