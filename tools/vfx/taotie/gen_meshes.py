#!/usr/bin/env python3
"""Blender headless script: generate 5 custom 3D VFX meshes with clean UVs for Taotie."""

import math
import sys
from pathlib import Path
import bpy
import bmesh


def reset_scene():
    bpy.ops.wm.read_factory_settings(use_empty=True)


def export_mesh(bm: bmesh.types.BMesh, name: str, out_fbx: Path):
    # Convert target Effekseer coords (X, Y_up, Z_fwd) into Blender Z-up coords (X, -Z_fwd, Y_up)
    # so default FBX export + fbxToEffekseerModelConverter preserves exact (X, Y_up, Z_fwd).
    for v in bm.verts:
        x, y, z = v.co.x, v.co.y, v.co.z
        v.co.x, v.co.y, v.co.z = x, -z, y
    mesh = bpy.data.meshes.new(name)
    bm.to_mesh(mesh)
    bm.free()
    obj = bpy.data.objects.new(name, mesh)
    bpy.context.collection.objects.link(obj)
    bpy.context.view_layer.objects.active = obj
    obj.select_set(True)
    out_fbx.parent.mkdir(parents=True, exist_ok=True)
    bpy.ops.export_scene.fbx(
        filepath=str(out_fbx),
        use_selection=True,
        apply_scale_options='FBX_SCALE_ALL',
        use_mesh_modifiers=True,
        mesh_smooth_type='FACE',
        add_leaf_bones=False,
    )
    print(f"[OK] Exported {out_fbx}")


def add_curved_ribbon(bm, uv_layer, segs, points_fn, width_fn, normal_tilt_rad):
    """Build a single double-tapered curved slash ribbon along +Z with clean U(length) V(width)."""
    ring_a = []
    ring_b = []
    ct, st = math.cos(normal_tilt_rad), math.sin(normal_tilt_rad)
    for i in range(segs + 1):
        u = i / segs
        cx, cy, cz = points_fn(u)
        w = width_fn(u) * 0.5
        # Width lies in XY plane tilted by normal_tilt_rad
        dx, dy = ct * w, st * w
        ring_a.append(bm.verts.new((cx - dx, cy - dy, cz)))
        ring_b.append(bm.verts.new((cx + dx, cy + dy, cz)))

    for i in range(segs):
        u0, u1 = i / segs, (i + 1) / segs
        f = bm.faces.new((ring_a[i], ring_b[i], ring_b[i + 1], ring_a[i + 1]))
        f.smooth = True
        for loop, uv in zip(f.loops, [(u0, 0.0), (u0, 1.0), (u1, 1.0), (u1, 0.0)]):
            loop[uv_layer].uv = uv


def build_claw_cross_x(out_fbx: Path):
    """Elongated intersecting X dual claw-rake ribbons along +Z (z=0.7..5.4, hollow center near eye)."""
    reset_scene()
    bm = bmesh.new()
    uv_layer = bm.loops.layers.uv.new("UVMap")

    for sign in (-1.0, 1.0):
        def pts(u, s=sign):
            z = 0.75 + u * 4.65
            # Cross X path: sweeps from one side across to the opposite side
            x = s * (1.25 - 2.50 * u) * (0.85 + 0.15 * math.sin(u * math.pi))
            y = s * (0.42 - 0.84 * u) + 0.12 * math.sin(u * math.pi)
            return (x, y, z)

        def wid(u):
            return 1.35 * (0.28 + 0.72 * math.sin(u * math.pi))

        add_curved_ribbon(bm, uv_layer, 22, pts, wid, sign * math.radians(34.0))

    export_mesh(bm, "claw_cross_x", out_fbx)


def build_claw_arc_fan(out_fbx: Path):
    """Wide 135-deg horizontal claw slash arc (r=1.5..4.0m, hollow near caster for 1st-person clarity)."""
    reset_scene()
    bm = bmesh.new()
    uv_layer = bm.loops.layers.uv.new("UVMap")

    segs = 28
    arc_rad = math.radians(135.0)
    r_inner = 1.55
    r_outer = 4.05

    ring_in = []
    ring_out = []
    for i in range(segs + 1):
        u = i / segs
        a = (u - 0.5) * arc_rad
        taper = math.sin(u * math.pi)
        ri = r_inner + (r_outer - r_inner) * 0.45 * (1.0 - taper)
        ro = r_outer
        y_arch = 0.22 * taper
        ring_in.append(bm.verts.new((math.sin(a) * ri, y_arch * 0.4, math.cos(a) * ri)))
        ring_out.append(bm.verts.new((math.sin(a) * ro, y_arch, math.cos(a) * ro)))

    for i in range(segs):
        u0, u1 = i / segs, (i + 1) / segs
        f = bm.faces.new((ring_in[i], ring_out[i], ring_out[i + 1], ring_in[i + 1]))
        f.smooth = True
        for loop, uv in zip(f.loops, [(u0, 1.0), (u0, 0.0), (u1, 0.0), (u1, 1.0)]):
            loop[uv_layer].uv = uv

    export_mesh(bm, "claw_arc_fan", out_fbx)


def build_devour_fan_vortex(out_fbx: Path):
    """Ground-hugging 130-deg funnel fan sheet (r=1.4..8.2m facing +Z) matching Skill V pull cone."""
    reset_scene()
    bm = bmesh.new()
    uv_layer = bm.loops.layers.uv.new("UVMap")

    a_segs = 26
    r_segs = 8
    arc_rad = math.radians(130.0)
    r_min = 1.35
    r_max = 8.20

    grid = []
    for j in range(r_segs + 1):
        v = j / r_segs
        r = r_min + (r_max - r_min) * v
        # Slightly cup upward at outer rim for clear 3D readability
        y = 0.06 + 0.55 * (v ** 1.4)
        row = []
        for i in range(a_segs + 1):
            u = i / a_segs
            a = (u - 0.5) * arc_rad
            edge_lift = 0.16 * (1.0 - math.sin(u * math.pi)) * v
            row.append(bm.verts.new((math.sin(a) * r, y + edge_lift, math.cos(a) * r)))
        grid.append(row)

    for j in range(r_segs):
        v0, v1 = j / r_segs, (j + 1) / r_segs
        for i in range(a_segs):
            u0, u1 = i / a_segs, (i + 1) / a_segs
            f = bm.faces.new((grid[j][i], grid[j][i + 1], grid[j + 1][i + 1], grid[j + 1][i]))
            f.smooth = True
            for loop, uv in zip(f.loops, [(u0, v0), (u1, v0), (u1, v1), (u0, v1)]):
                loop[uv_layer].uv = uv

    export_mesh(bm, "devour_fan_vortex", out_fbx)


def build_slam_claw_pillars(out_fbx: Path):
    """3 fierce upward-curving claw-spire blades erupting around a hollow center (+Y up)."""
    reset_scene()
    bm = bmesh.new()
    uv_layer = bm.loops.layers.uv.new("UVMap")

    segs = 14
    blade_angles = [0.0, 2.0 * math.pi / 3.0, 4.0 * math.pi / 3.0]
    for base_ang in blade_angles:
        ca, sa = math.cos(base_ang), math.sin(base_ang)
        tx, tz = -sa, ca  # tangent
        left = []
        right = []
        for i in range(segs + 1):
            v = i / segs
            # Curves slightly outward then hooks sharply inward at tip like a beast claw
            rad = 0.85 + 0.95 * math.sin(v * math.pi * 0.72) - 0.35 * (v ** 2.2)
            y = v * 3.55
            half_w = 0.52 * ((1.0 - v) ** 0.65) + 0.04
            cx, cz = ca * rad, sa * rad
            left.append(bm.verts.new((cx - tx * half_w, y, cz - tz * half_w)))
            right.append(bm.verts.new((cx + tx * half_w, y, cz + tz * half_w)))

        for i in range(segs):
            v0, v1 = i / segs, (i + 1) / segs
            f = bm.faces.new((left[i], right[i], right[i + 1], left[i + 1]))
            f.smooth = True
            for loop, uv in zip(f.loops, [(0.0, v0), (1.0, v0), (1.0, v1), (0.0, v1)]):
                loop[uv_layer].uv = uv

    export_mesh(bm, "slam_claw_pillars", out_fbx)


def build_rift_column(out_fbx: Path):
    """Open tapered spatial-rift sleeve (+Y up, y=0..2.3m, hollow interior for B arrive / R absorb / Awaken)."""
    reset_scene()
    bm = bmesh.new()
    uv_layer = bm.loops.layers.uv.new("UVMap")

    segs = 22
    rings = 6
    height = 2.35
    grid = []
    for j in range(rings + 1):
        v = j / rings
        y = v * height
        # Hourglass pinch at waist, flared top and bottom
        r = 0.58 + 0.32 * abs(v - 0.45) * 2.0
        row = []
        for i in range(segs + 1):
            u = i / segs
            a = u * math.pi * 2.0
            row.append(bm.verts.new((math.cos(a) * r, y, math.sin(a) * r)))
        grid.append(row)

    for j in range(rings):
        v0, v1 = j / rings, (j + 1) / rings
        for i in range(segs):
            u0, u1 = i / segs, (i + 1) / segs
            f = bm.faces.new((grid[j][i], grid[j][i + 1], grid[j + 1][i + 1], grid[j + 1][i]))
            f.smooth = True
            for loop, uv in zip(f.loops, [(u0, v0), (u1, v0), (u1, v1), (u0, v1)]):
                loop[uv_layer].uv = uv

    export_mesh(bm, "rift_column", out_fbx)


def main():
    argv = sys.argv
    out_dir = Path(argv[argv.index("--") + 1]) if "--" in argv else Path(__file__).resolve().parents[1] / ".work/taotie/fbx"
    build_claw_cross_x(out_dir / "claw_cross_x.fbx")
    build_claw_arc_fan(out_dir / "claw_arc_fan.fbx")
    build_devour_fan_vortex(out_dir / "devour_fan_vortex.fbx")
    build_slam_claw_pillars(out_dir / "slam_claw_pillars.fbx")
    build_rift_column(out_dir / "rift_column.fbx")


if __name__ == "__main__":
    main()
