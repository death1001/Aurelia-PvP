#!/usr/bin/env python3
"""Blender headless script: generate 7 sculpted 3D VFX meshes with clean UVs for Taotie.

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


def add_quad_ribbon(bm, uv_layer, segs, points_fn, width_fn, normal_tilt_rad):
    """Double-tapered curved ribbon along +Z with clean U(length) V(width)."""
    ring_a = []
    ring_b = []
    ct, st = math.cos(normal_tilt_rad), math.sin(normal_tilt_rad)
    for i in range(segs + 1):
        u = i / segs
        cx, cy, cz = points_fn(u)
        w = width_fn(u) * 0.5
        dx, dy = ct * w, st * w
        ring_a.append(bm.verts.new((cx - dx, cy - dy, cz)))
        ring_b.append(bm.verts.new((cx + dx, cy + dy, cz)))

    for i in range(segs):
        u0, u1 = i / segs, (i + 1) / segs
        f = bm.faces.new((ring_a[i], ring_b[i], ring_b[i + 1], ring_a[i + 1]))
        f.smooth = True
        for loop, uv in zip(f.loops, [(u0, 0.0), (u0, 1.0), (u1, 1.0), (u1, 0.0)]):
            loop[uv_layer].uv = uv


def build_ground_disc(out_fbx: Path):
    """True horizontal XZ-plane circular quad disc (radius=1.0 at y=0, UVs 0..1).
    Guarantees 100% flat ground alignment for rune circles, craters, and rising seals.
    """
    reset_scene()
    bm = bmesh.new()
    uv_layer = bm.loops.layers.uv.new("UVMap")

    segs = 32
    center = bm.verts.new((0.0, 0.0, 0.0))
    ring = []
    for i in range(segs):
        a = (i / segs) * math.pi * 2.0
        ring.append(bm.verts.new((math.cos(a), 0.0, math.sin(a))))

    for i in range(segs):
        v0 = ring[i]
        v1 = ring[(i + 1) % segs]
        f = bm.faces.new((center, v1, v0))
        f.smooth = True
        for loop in f.loops:
            vx, _, vz = loop.vert.co
            loop[uv_layer].uv = (vx * 0.5 + 0.5, vz * 0.5 + 0.5)

    export_mesh(bm, "ground_disc", out_fbx)


def build_shock_dome(out_fbx: Path):
    """Low sculpted volcanic shockwave crown/ring wall (r=0.5..1.0, height=0..0.48m).
    Gives C Slam and Awaken true 3D height and impact silhouette from eye-level 3P camera.
    """
    reset_scene()
    bm = bmesh.new()
    uv_layer = bm.loops.layers.uv.new("UVMap")

    a_segs = 32
    v_segs = 6
    grid = []
    for j in range(v_segs + 1):
        v = j / v_segs
        # Flared shockwave lip: starts flat on ground, arcs upward and outward cleanly
        r = 0.42 + 0.58 * (v ** 0.78)
        y = 0.03 + 0.46 * math.sin(v * math.pi * 0.85)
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
            for loop, uv in zip(f.loops, [(u0, v0), (u1, v0), (u1, v1), (u0, v1)]):
                loop[uv_layer].uv = uv

    export_mesh(bm, "shock_dome", out_fbx)


def build_claw_cross_x(out_fbx: Path):
    """Sculpted 3D twin-X beast claw-rend ribbons + outer rushing side fins along +Z (z=1.15..6.0m).
    Hollow near caster (z<1.15m) so 1st-person center stays clear while 3P reads massive crimson X-rend.
    """
    reset_scene()
    bm = bmesh.new()
    uv_layer = bm.loops.layers.uv.new("UVMap")

    # Main intersecting X-claw slashes with wide 3D sweep so 3P behind-the-back reads bold & dramatic
    for sign in (-1.0, 1.0):
        def pts(u, s=sign):
            z = 1.15 + u * 4.85
            x = s * (1.95 - 3.90 * u) * (0.86 + 0.14 * math.sin(u * math.pi))
            y = s * (0.92 - 1.84 * u) + 0.18 * math.sin(u * math.pi)
            return (x, y, z)

        def wid(u):
            return 1.85 * (0.28 + 0.72 * math.sin(u * math.pi))

        add_quad_ribbon(bm, uv_layer, 24, pts, wid, sign * math.radians(32.0))
        add_quad_ribbon(bm, uv_layer, 24, pts, lambda u: wid(u) * 0.62, sign * math.radians(-52.0))

    # Twin side wind-wake streaks flanking the 6m dash path (clear of center sightline)
    for side in (-1.0, 1.0):
        def wake_pts(u, s=side):
            z = 0.85 + u * 5.15
            x = s * (1.28 + 0.42 * math.sin(u * math.pi))
            y = -0.10 + 0.36 * math.sin(u * math.pi)
            return (x, y, z)

        def wake_wid(u):
            return 0.92 * math.sin(u * math.pi)

        add_quad_ribbon(bm, uv_layer, 18, wake_pts, wake_wid, side * math.radians(66.0))

    export_mesh(bm, "claw_cross_x", out_fbx)


def build_claw_arc_fan(out_fbx: Path):
    """Volumetric 3D 165-deg beast-claw slash crescent (r=1.65..4.10m, tall curved ribbon!).
    Built with BOTH a wide forward-tilted sweep sheet (angled so behind-camera ALWAYS sees its broad
    face instead of edge-on!) AND a tall 1.45m curved outer claw wall for anime-tier 3P impact.
    """
    reset_scene()
    bm = bmesh.new()
    uv_layer = bm.loops.layers.uv.new("UVMap")

    segs = 32
    arc_rad = math.radians(165.0)
    r_inner = 1.65
    r_outer = 4.10

    # Sheet 1: Wide forward-dipped sweep (inner high, outer dipped/arced so 3P behind sees full 4-claw face!)
    ring_in = []
    ring_out = []
    for i in range(segs + 1):
        u = i / segs
        a = (u - 0.5) * arc_rad
        taper = math.sin(u * math.pi)
        ri = r_inner + (r_outer - r_inner) * 0.36 * (1.0 - taper)
        ro = r_outer
        y_center = 0.20 + 0.55 * taper
        ring_in.append(bm.verts.new((math.sin(a) * ri, y_center - 0.55 * taper, math.cos(a) * ri)))
        ring_out.append(bm.verts.new((math.sin(a) * ro, y_center + 0.62 * taper, math.cos(a) * ro)))

    for i in range(segs):
        u0, u1 = i / segs, (i + 1) / segs
        f = bm.faces.new((ring_in[i], ring_out[i], ring_out[i + 1], ring_in[i + 1]))
        f.smooth = True
        for loop, uv in zip(f.loops, [(u0, 1.0), (u0, 0.0), (u1, 0.0), (u1, 1.0)]):
            loop[uv_layer].uv = uv

    # Sheet 2: Tall sculpted curved outer slash wall (1.45m vertical height across the front arc!)
    wall_bot = []
    wall_top = []
    for i in range(segs + 1):
        u = i / segs
        a = (u - 0.5) * arc_rad
        taper = math.sin(u * math.pi)
        r_mid = r_outer - 0.25 * (1.0 - taper)
        y_center = 0.20 + 0.35 * taper
        h = 0.85 * taper + 0.06
        wall_bot.append(bm.verts.new((math.sin(a) * (r_mid - 0.35), y_center - h * 0.72, math.cos(a) * (r_mid - 0.35))))
        wall_top.append(bm.verts.new((math.sin(a) * (r_mid + 0.25), y_center + h * 0.98, math.cos(a) * (r_mid + 0.25))))

    for i in range(segs):
        u0, u1 = i / segs, (i + 1) / segs
        f = bm.faces.new((wall_bot[i], wall_top[i], wall_top[i + 1], wall_bot[i + 1]))
        f.smooth = True
        for loop, uv in zip(f.loops, [(u0, 0.95), (u0, 0.05), (u1, 0.05), (u1, 0.95)]):
            loop[uv_layer].uv = uv

    export_mesh(bm, "claw_arc_fan", out_fbx)


def build_devour_fan_vortex(out_fbx: Path):
    """3D sculpted 130-deg x 8.3m abyssal suction funnel + twin curved spiral suction ribbons.
    Curls cleanly upward along the sides & outer rim (y=0.10..1.75m) so 3P camera reads a vast
    swirling devouring cone pulling straight toward the caster's maw.
    """
    reset_scene()
    bm = bmesh.new()
    uv_layer = bm.loops.layers.uv.new("UVMap")

    a_segs = 30
    r_segs = 10
    arc_rad = math.radians(130.0)
    r_min = 1.45
    r_max = 8.30

    # Main cupped abyssal funnel sheet
    grid = []
    for j in range(r_segs + 1):
        v = j / r_segs
        r = r_min + (r_max - r_min) * v
        row = []
        for i in range(a_segs + 1):
            u = i / a_segs
            a = (u - 0.5) * arc_rad
            # Bowl-shaped curl: stays low in center, sweeps high along outer cone cheeks
            side_curl = (abs(u - 0.5) * 2.0) ** 1.65
            y = 0.08 + 0.42 * (v ** 1.15) + 1.15 * side_curl * (0.25 + 0.75 * v)
            row.append(bm.verts.new((math.sin(a) * r, y, math.cos(a) * r)))
        grid.append(row)

    for j in range(r_segs):
        v0, v1 = j / r_segs, (j + 1) / r_segs
        for i in range(a_segs):
            u0, u1 = i / a_segs, (i + 1) / a_segs
            f = bm.faces.new((grid[j][i], grid[j][i + 1], grid[j + 1][i + 1], grid[j + 1][i]))
            f.smooth = True
            for loop, uv in zip(f.loops, [(u0, v0), (u1, v0), (u1, v1), (u0, v1)]):
                loop[uv_layer].uv = uv

    # 3 elevated vertical spiral-suction current ribbons sweeping inward through the cone
    for idx, base_u in enumerate([0.22, 0.50, 0.78]):
        rib_a = []
        rib_b = []
        r_steps = 16
        for k in range(r_steps + 1):
            t = k / r_steps  # 0=near maw, 1=outer rim
            r = r_min + (r_max - r_min) * t
            a = ((base_u - 0.5) + 0.09 * math.sin(t * math.pi * 1.6 + idx * 1.4)) * arc_rad
            y_base = 0.35 + 0.85 * math.sin(t * math.pi * 0.85) + (0.25 if idx != 1 else 0.0)
            h = 0.55 * math.sin(t * math.pi) + 0.08
            cx, cz = math.sin(a) * r, math.cos(a) * r
            rib_a.append(bm.verts.new((cx, y_base - h * 0.4, cz)))
            rib_b.append(bm.verts.new((cx, y_base + h * 0.6, cz)))
        for k in range(r_steps):
            t0, t1 = k / r_steps, (k + 1) / r_steps
            f = bm.faces.new((rib_a[k], rib_b[k], rib_b[k + 1], rib_a[k + 1]))
            f.smooth = True
            for loop, uv in zip(f.loops, [(0.15, t0), (0.85, t0), (0.85, t1), (0.15, t1)]):
                loop[uv_layer].uv = uv

    export_mesh(bm, "devour_fan_vortex", out_fbx)


def build_slam_claw_pillars(out_fbx: Path):
    """5 fierce curved volcanic beast-claw spires with crossed 3D fin depth erupting around center (+Y up)."""
    reset_scene()
    bm = bmesh.new()
    uv_layer = bm.loops.layers.uv.new("UVMap")

    segs = 14
    num_claws = 5
    for idx in range(num_claws):
        base_ang = (idx / num_claws) * math.pi * 2.0
        ca, sa = math.cos(base_ang), math.sin(base_ang)
        tx, tz = -sa, ca  # tangent
        height = 3.45 if (idx % 2 == 0) else 2.85

        # Tangential blade + radial dorsal fin (crossed profile = solid 3D claw from every angle!)
        for fin in (0, 1):
            left = []
            right = []
            for i in range(segs + 1):
                v = i / segs
                rad = 1.05 + 1.05 * math.sin(v * math.pi * 0.72) - 0.52 * (v ** 2.1)
                y = v * height
                half_w = (0.58 if fin == 0 else 0.42) * ((1.0 - v) ** 0.60) + 0.03
                cx, cz = ca * rad, sa * rad
                if fin == 0:
                    dx, dz = tx * half_w, tz * half_w
                else:
                    dx, dz = ca * half_w, sa * half_w
                left.append(bm.verts.new((cx - dx, y, cz - dz)))
                right.append(bm.verts.new((cx + dx, y, cz + dz)))

            for i in range(segs):
                v0, v1 = i / segs, (i + 1) / segs
                f = bm.faces.new((left[i], right[i], right[i + 1], left[i + 1]))
                f.smooth = True
                for loop, uv in zip(f.loops, [(0.0, v0), (1.0, v0), (1.0, v1), (0.0, v1)]):
                    loop[uv_layer].uv = uv

    export_mesh(bm, "slam_claw_pillars", out_fbx)


def build_rift_column(out_fbx: Path):
    """Twisted open spatial-rift vortex sleeve (+Y up, y=0..2.5m) with diagonal spiral energy twist."""
    reset_scene()
    bm = bmesh.new()
    uv_layer = bm.loops.layers.uv.new("UVMap")

    segs = 26
    rings = 8
    height = 2.50
    grid = []
    for j in range(rings + 1):
        v = j / rings
        y = v * height
        # Sleek hourglass waist that flares gently at feet and shoulders
        r = 0.56 + 0.36 * (abs(v - 0.42) * 2.0) ** 1.2
        twist = v * math.radians(75.0)
        row = []
        for i in range(segs + 1):
            u = i / segs
            a = u * math.pi * 2.0 + twist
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
    build_ground_disc(out_dir / "ground_disc.fbx")
    build_shock_dome(out_dir / "shock_dome.fbx")
    build_claw_cross_x(out_dir / "claw_cross_x.fbx")
    build_claw_arc_fan(out_dir / "claw_arc_fan.fbx")
    build_devour_fan_vortex(out_dir / "devour_fan_vortex.fbx")
    build_slam_claw_pillars(out_dir / "slam_claw_pillars.fbx")
    build_rift_column(out_dir / "rift_column.fbx")


if __name__ == "__main__":
    main()
