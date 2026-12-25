#!/usr/bin/env python3
"""Blender headless script: generate custom 3D VFX meshes with clean UVs for crescentbow."""

import math
import sys
from pathlib import Path
import bpy
import bmesh


def reset_scene():
    bpy.ops.wm.read_factory_settings(use_empty=True)


def export_mesh(bm: bmesh.types.BMesh, name: str, out_fbx: Path):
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


def build_slash_arc(out_fbx: Path):
    """Curved crescent slash ribbon (130 deg arc) with U along sweep, V across width."""
    reset_scene()
    bm = bmesh.new()
    uv_layer = bm.loops.layers.uv.new("UVMap")

    segs = 28
    arc_rad = math.radians(130.0)
    r_inner = 0.72
    r_outer = 1.48

    ring_in = []
    ring_out = []
    for i in range(segs + 1):
        u = i / segs
        a = (u - 0.5) * arc_rad
        # Taper thickness at tips, slight graceful upward arch in center
        taper = math.sin(u * math.pi)
        ri = r_inner + (r_outer - r_inner) * 0.42 * (1.0 - taper)
        ro = r_outer
        y_arch = 0.14 * math.sin(u * math.pi)
        # Lies in XZ plane facing +Z forward (Effekseer +Z forward)
        v_in = bm.verts.new((math.sin(a) * ri, y_arch * 0.5, math.cos(a) * ri))
        v_out = bm.verts.new((math.sin(a) * ro, y_arch, math.cos(a) * ro))
        ring_in.append(v_in)
        ring_out.append(v_out)

    for i in range(segs):
        u0 = i / segs
        u1 = (i + 1) / segs
        f = bm.faces.new((ring_in[i], ring_out[i], ring_out[i + 1], ring_in[i + 1]))
        f.smooth = True
        uvs = [(u0, 1.0), (u0, 0.0), (u1, 0.0), (u1, 1.0)]
        for loop, uv in zip(f.loops, uvs):
            loop[uv_layer].uv = uv

    export_mesh(bm, "slash_arc", out_fbx)


def build_shock_cone(out_fbx: Path):
    """Tapered shockwave cone aligned along +Z with smooth axial V UV."""
    reset_scene()
    bm = bmesh.new()
    uv_layer = bm.loops.layers.uv.new("UVMap")

    segs = 24
    rings = 6
    length = 2.4
    r_tip = 0.08
    r_base = 0.85

    grid = []
    for j in range(rings + 1):
        v = j / rings
        z = (1.0 - v) * length
        r = r_tip + (r_base - r_tip) * (v ** 0.75)
        row = []
        for i in range(segs + 1):
            u = i / segs
            a = u * math.pi * 2.0
            row.append(bm.verts.new((math.cos(a) * r, math.sin(a) * r, z)))
        grid.append(row)

    for j in range(rings):
        v0, v1 = j / rings, (j + 1) / rings
        for i in range(segs):
            u0, u1 = i / segs, (i + 1) / segs
            f = bm.faces.new((grid[j][i], grid[j][i + 1], grid[j + 1][i + 1], grid[j + 1][i]))
            f.smooth = True
            for loop, uv in zip(f.loops, [(u0, v0), (u1, v0), (u1, v1), (u0, v1)]):
                loop[uv_layer].uv = uv

    export_mesh(bm, "shock_cone", out_fbx)


def build_star_dome(out_fbx: Path):
    """Hemisphere impact dome (+Y up) with radial UV for burst shockwaves."""
    reset_scene()
    bm = bmesh.new()
    uv_layer = bm.loops.layers.uv.new("UVMap")

    segs = 24
    rings = 8
    radius = 1.0

    grid = []
    for j in range(rings + 1):
        v = j / rings
        phi = v * (math.pi * 0.5)
        y = math.cos(phi) * radius
        r = math.sin(phi) * radius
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

    export_mesh(bm, "star_dome", out_fbx)


def build_hex_shield(out_fbx: Path):
    """Thin beveled hexagonal crystal disc facing +Z with planar UV."""
    reset_scene()
    bm = bmesh.new()
    uv_layer = bm.loops.layers.uv.new("UVMap")

    center = bm.verts.new((0.0, 0.0, 0.04))
    rim = []
    r = 0.85
    for i in range(6):
        a = i * math.pi / 3.0
        rim.append(bm.verts.new((math.cos(a) * r, math.sin(a) * r, 0.0)))

    for i in range(6):
        v1 = rim[i]
        v2 = rim[(i + 1) % 6]
        f = bm.faces.new((center, v1, v2))
        f.smooth = False
        for loop in f.loops:
            co = loop.vert.co
            loop[uv_layer].uv = (0.5 + co.x / (2.0 * r), 0.5 + co.y / (2.0 * r))

    export_mesh(bm, "hex_shield", out_fbx)


def main():
    argv = sys.argv
    out_dir = Path(argv[argv.index("--") + 1]) if "--" in argv else Path(__file__).resolve().parents[1] / ".work/crescentbow/fbx"
    build_slash_arc(out_dir / "slash_arc.fbx")
    build_shock_cone(out_dir / "shock_cone.fbx")
    build_star_dome(out_dir / "star_dome.fbx")
    build_hex_shield(out_dir / "hex_shield.fbx")


if __name__ == "__main__":
    main()
