#!/usr/bin/env python3
"""Blender headless script: generate 6 sculpted 3D VFX meshes with clean UVs for Zulan Titan.

Coordinate convention:
- Build geometry in Effekseer target coordinates: (+X right, +Y up, +Z forward).
- export_mesh() converts (X, Y_up, Z_fwd) -> Blender Z-up (X, -Z_fwd, Y_up) so FBX ->
  fbxToEffekseerModelConverter preserves exact (X, Y_up, Z_fwd) in .efkmodel.
"""

import math
import sys
from pathlib import Path
import bpy
import bmesh


def reset_scene():
    bpy.ops.wm.read_factory_settings(use_empty=True)


def export_mesh(bm: bmesh.types.BMesh, name: str, out_fbx: Path):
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


def build_ground_disc(out_fbx: Path):
    """Flat horizontal XZ-plane disc (radius=1.0, y=0.04, 36 segs) for 100% ground-aligned rings."""
    reset_scene()
    bm = bmesh.new()
    uv_layer = bm.loops.layers.uv.new("UVMap")

    segs = 36
    center = bm.verts.new((0.0, 0.04, 0.0))
    ring = []
    for i in range(segs):
        a = (i / segs) * math.pi * 2.0
        ring.append(bm.verts.new((math.cos(a), 0.04, math.sin(a))))

    for i in range(segs):
        v0 = ring[i]
        v1 = ring[(i + 1) % segs]
        f = bm.faces.new((center, v1, v0))
        f.smooth = True
        for loop in f.loops:
            vx, _, vz = loop.vert.co
            loop[uv_layer].uv = (vx * 0.5 + 0.5, vz * 0.5 + 0.5)

    export_mesh(bm, "ground_disc", out_fbx)


def build_shock_wall(out_fbx: Path):
    """Sculpted 3D flared cyber-shockwave crown (r=0.45..1.05, height=0.04..0.92m) for heavy impacts."""
    reset_scene()
    bm = bmesh.new()
    uv_layer = bm.loops.layers.uv.new("UVMap")

    a_segs = 36
    v_segs = 6
    grid = []
    for j in range(v_segs + 1):
        v = j / v_segs
        r = 0.45 + 0.60 * (v ** 0.72)
        y = 0.04 + 0.90 * math.sin(v * math.pi * 0.78)
        row = []
        for i in range(a_segs + 1):
            u = i / a_segs
            a = u * math.pi * 2.0
            row.append(bm.verts.new((math.cos(a) * r, y, math.sin(a) * r)))
        grid.append(row)

    for j in range(v_segs):
        v0, v1 = j / v_segs, (j + 1) / v_segs
        for i in range(a_segs):
            u0, u1 = i / a_segs, (i + 1) / a_segs
            f = bm.faces.new((grid[j][i], grid[j][i + 1], grid[j + 1][i + 1], grid[j + 1][i]))
            f.smooth = True
            for loop, uv in zip(f.loops, [(u0 * 3.0, v0), (u1 * 3.0, v0), (u1 * 3.0, v1), (u0 * 3.0, v1)]):
                loop[uv_layer].uv = uv

    export_mesh(bm, "shock_wall", out_fbx)


def build_dash_cone(out_fbx: Path):
    """Aerodynamic 3D Mach shock-cone + twin plasma jet fins along +Z for Charge Dash."""
    reset_scene()
    bm = bmesh.new()
    uv_layer = bm.loops.layers.uv.new("UVMap")

    a_segs = 28
    z_segs = 8
    grid = []
    for j in range(z_segs + 1):
        v = j / z_segs  # 0=nose (+Z), 1=tail (-Z)
        z = 2.6 - v * 5.4
        r = 0.28 + 2.35 * (v ** 0.82)
        row = []
        for i in range(a_segs + 1):
            u = i / a_segs
            a = u * math.pi * 2.0
            row.append(bm.verts.new((math.cos(a) * r, math.sin(a) * r * 0.88, z)))
        grid.append(row)

    for j in range(z_segs):
        v0, v1 = j / z_segs, (j + 1) / z_segs
        for i in range(a_segs):
            u0, u1 = i / a_segs, (i + 1) / a_segs
            f = bm.faces.new((grid[j][i], grid[j][i + 1], grid[j + 1][i + 1], grid[j + 1][i]))
            f.smooth = True
            for loop, uv in zip(f.loops, [(u0 * 2.0, v0), (u1 * 2.0, v0), (u1 * 2.0, v1), (u0 * 2.0, v1)]):
                loop[uv_layer].uv = uv

    export_mesh(bm, "dash_cone", out_fbx)


def build_gravity_vortex(out_fbx: Path):
    """3D inward-curving gravity well funnel + raised containment ring (r=0.8..4.8m, y=0.1..2.4m)."""
    reset_scene()
    bm = bmesh.new()
    uv_layer = bm.loops.layers.uv.new("UVMap")

    a_segs = 32
    v_segs = 8
    grid = []
    for j in range(v_segs + 1):
        v = j / v_segs
        r = 0.85 + 3.95 * (v ** 0.85)
        y = 0.08 + 2.25 * (v ** 1.35)
        twist = v * math.radians(55.0)
        row = []
        for i in range(a_segs + 1):
            u = i / a_segs
            a = u * math.pi * 2.0 + twist
            row.append(bm.verts.new((math.cos(a) * r, y, math.sin(a) * r)))
        grid.append(row)

    for j in range(v_segs):
        v0, v1 = j / v_segs, (j + 1) / v_segs
        for i in range(a_segs):
            u0, u1 = i / a_segs, (i + 1) / a_segs
            f = bm.faces.new((grid[j][i], grid[j][i + 1], grid[j + 1][i + 1], grid[j + 1][i]))
            f.smooth = True
            for loop, uv in zip(f.loops, [(u0 * 2.0, v0), (u1 * 2.0, v0), (u1 * 2.0, v1), (u0 * 2.0, v1)]):
                loop[uv_layer].uv = uv

    export_mesh(bm, "gravity_vortex", out_fbx)


def build_overload_spire(out_fbx: Path):
    """8 radial jagged crimson reactor vent plasma blades erupting outward around the 6-block mech."""
    reset_scene()
    bm = bmesh.new()
    uv_layer = bm.loops.layers.uv.new("UVMap")

    num_blades = 8
    segs = 10
    for idx in range(num_blades):
        ang = (idx / num_blades) * math.pi * 2.0
        ca, sa = math.cos(ang), math.sin(ang)
        tx, tz = -sa, ca
        h_max = 4.6 if (idx % 2 == 0) else 3.5
        for fin in (0, 1):
            left = []
            right = []
            for k in range(segs + 1):
                v = k / segs
                rad = 1.15 + 2.35 * (v ** 0.78)
                y = 0.4 + v * h_max
                hw = (0.68 if fin == 0 else 0.45) * ((1.0 - v * 0.85) ** 0.7)
                cx, cz = ca * rad, sa * rad
                dx, dz = (tx * hw, tz * hw) if fin == 0 else (ca * hw, sa * hw)
                left.append(bm.verts.new((cx - dx, y, cz - dz)))
                right.append(bm.verts.new((cx + dx, y, cz + dz)))
            for k in range(segs):
                v0, v1 = k / segs, (k + 1) / segs
                f = bm.faces.new((left[k], right[k], right[k + 1], left[k + 1]))
                f.smooth = True
                for loop, uv in zip(f.loops, [(0.0, v0), (1.0, v0), (1.0, v1), (0.0, v1)]):
                    loop[uv_layer].uv = uv

    export_mesh(bm, "overload_spire", out_fbx)


def build_hex_shield_arc(out_fbx: Path):
    """Curved hexagonal reactive armor dome arc around the torso for Adaptive Armor flash."""
    reset_scene()
    bm = bmesh.new()
    uv_layer = bm.loops.layers.uv.new("UVMap")

    a_segs = 24
    v_segs = 8
    arc = math.radians(220.0)
    grid = []
    for j in range(v_segs + 1):
        v = j / v_segs
        phi = (v - 0.5) * math.radians(105.0)
        r = 2.65 * math.cos(phi)
        y = 2.8 + 2.55 * math.sin(phi)
        row = []
        for i in range(a_segs + 1):
            u = i / a_segs
            a = (u - 0.5) * arc
            row.append(bm.verts.new((math.sin(a) * r, y, math.cos(a) * r)))
        grid.append(row)

    for j in range(v_segs):
        v0, v1 = j / v_segs, (j + 1) / v_segs
        for i in range(a_segs):
            u0, u1 = i / a_segs, (i + 1) / a_segs
            f = bm.faces.new((grid[j][i], grid[j][i + 1], grid[j + 1][i + 1], grid[j + 1][i]))
            f.smooth = True
            for loop, uv in zip(f.loops, [(u0, v0), (u1, v0), (u1, v1), (u0, v1)]):
                loop[uv_layer].uv = uv

    export_mesh(bm, "hex_shield_arc", out_fbx)


def main():
    argv = sys.argv
    out_dir = Path(argv[argv.index("--") + 1]) if "--" in argv else Path(__file__).resolve().parents[1] / ".work/zulan_titan/fbx"
    build_ground_disc(out_dir / "ground_disc.fbx")
    build_shock_wall(out_dir / "shock_wall.fbx")
    build_dash_cone(out_dir / "dash_cone.fbx")
    build_gravity_vortex(out_dir / "gravity_vortex.fbx")
    build_overload_spire(out_dir / "overload_spire.fbx")
    build_hex_shield_arc(out_dir / "hex_shield_arc.fbx")


if __name__ == "__main__":
    main()
