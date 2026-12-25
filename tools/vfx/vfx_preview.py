"""Approximate CPU preview for flat PVA/easing projects like crescentbow."""
import argparse
import json
import math
import xml.etree.ElementTree as ET
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw
from vfx_validate import mesh, require, resource

QUAD = (np.array([[-.5, .5, 0], [.5, .5, 0], [.5, -.5, 0], [-.5, -.5, 0]]),
        np.array([[0, 0], [1, 0], [1, 1], [0, 1]]), [[0, 1, 2], [0, 2, 3]])


def rotate(angles):
    x, y, z = np.deg2rad(angles)
    a, b, c = np.cos([x, y, z])
    u, v, w = np.sin([x, y, z])
    return (np.array([[b, 0, v], [0, 1, 0], [-v, 0, b]]) @
            np.array([[1, 0, 0], [0, a, -u], [0, u, a]]) @
            np.array([[c, -w, 0], [w, c, 0], [0, 0, 1]]))


def draw(canvas, geometry, points, tex, color, additive):
    size = len(canvas)
    for face in geometry[2]:
        p, q, r = points[face]
        left, top = np.maximum(np.floor(np.minimum(np.minimum(p, q), r)).astype(int), 0)
        right, bottom = np.minimum(np.ceil(np.maximum(np.maximum(p, q), r)).astype(int), size)
        if right <= left or bottom <= top:
            continue
        a, b = q - p
        c, d = r - p
        det = a*d - b*c
        if abs(det) < 1e-6:
            continue
        y, x = np.ogrid[top:bottom, left:right]
        x, y = x + .5 - p[0], y + .5 - p[1]
        s, t = (x*d-y*c)/det, (y*a-x*b)/det
        mask = (s >= 0) & (t >= 0) & (s+t < 1)
        u, v, w = geometry[1][face]
        uv = u + (v-u)*s[mask, None] + (w-u)*t[mask, None]
        i, j = ((uv % 1) * tex.shape[1::-1]).astype(int).T
        rgba = tex[j, i] * color
        area = canvas[top:bottom, left:right]
        alpha = rgba[:, 3:] / 255
        area[mask] = area[mask] * (1 if additive else 1-alpha) + rgba[:, :3]*alpha


def particles(project):
    rng = np.random.default_rng(7)
    tree = ET.parse(project)
    nodes = tree.findall('Root/Children/Node')
    require(nodes, 'no previewable nodes')
    for node in nodes:
        def num(path, default=0):
            return float(node.findtext(path, str(default)))

        def vec(base, channels='XYZ'):
            values = []
            for key in channels:
                path = base + '/' + key
                mid = num(path + '/Center')
                values.append(rng.uniform(num(path+'/Min', mid), num(path+'/Max', mid)))
            return np.array(values)

        common = 'RendererCommonValues/'
        model = node.findtext('DrawingValues/Model/Model')
        require(node.find('Children/Node') is None and
                (model or node.find('DrawingValues/Sprite') is not None) and
                node.find('ScalingValues/Easing') is not None and
                num(common+'AlphaBlend') in (1, 2), 'unsupported node: ' + node.findtext('Name', '?'))
        geo = mesh(resource(project.parent, model)) if model else QUAD
        with Image.open(resource(project.parent, node.findtext(common+'ColorTexture'))) as im:
            texture = np.asarray(im.convert('RGBA'), dtype=np.float32) / 255
        color = 'DrawingValues/' + ('Model/Color_Easing/' if model else 'Sprite/ColorAll_Easing/')
        require(node.find(color+'Start') is not None, 'expected easing color')
        count = int(num('CommonValues/MaxGeneration/Value', 1))
        require(0 < count <= 1000, 'unsupported particle count')
        for k in range(count):
            yield dict(name=node.findtext('Name'), geo=geo, tex=texture,
                       start=k*num('CommonValues/GenerationTime/Center', 1),
                       life=rng.uniform(num('CommonValues/Life/Min'), num('CommonValues/Life/Max')),
                       pos=vec('LocationValues/PVA/Location'), vel=vec('LocationValues/PVA/Velocity'),
                       acc=vec('LocationValues/PVA/Acceleration'), rot=vec('RotationValues/PVA/Rotation'),
                       spin=vec('RotationValues/PVA/Velocity'), fixed=model or num('DrawingValues/Sprite/Billboard') == 3,
                       scale=[vec('ScalingValues/Easing/'+x) for x in ('Start', 'End')],
                       tint=[vec(color+x, 'RGBA') for x in ('Start', 'End')],
                       rise=num(common+'FadeIn/Frame'), fall=num(common+'FadeOut/Frame'),
                       add=num(common+'AlphaBlend') == 2)


def preview(project, out, size, span, yaw):
    parts = list(particles(project))
    camera = rotate([15, yaw, 0])
    end = math.ceil(max(p['start']+p['life'] for p in parts))
    require(0 < end <= 600, 'preview limited to ten seconds')
    frames, timeline = [], []
    for frame in range(0, end+3, 3):
        canvas = np.full((size, size, 3), [12, 18, 32], dtype=np.float32)
        active = 0
        for p in parts:
            t = frame - p['start']
            if not 0 <= t < p['life']:
                continue
            active += 1
            f = t/p['life']
            a, b = p['scale']
            scale = a + (b-a)*f*f*(3-2*f)
            a, b = p['tint']
            color = a + (b-a)*f
            color[3] *= min(1, t/max(.001,p['rise']), (p['life']-t)/max(.001,p['fall']))
            center = camera @ (p['pos'] + p['vel']*t + .5*p['acc']*t*t)
            rot = rotate(p['rot'] + p['spin']*t)
            if p['fixed']:
                rot = camera @ rot
            xyz = (p['geo'][0]*scale) @ rot.T + center
            points = size/2 + xyz[:, :2]*[size/span, -size/span]
            draw(canvas, p['geo'], points, p['tex'], color, p['add'])
        timeline.append(dict(frame=frame, tick=frame//3, ms=frame*1000//60, active=active))
        im = Image.fromarray(canvas.clip(0,255).astype('uint8'))
        label = ImageDraw.Draw(im)
        label.text((10, 9), project.stem + '   /   CPU APPROX', fill='#9cb5d5')
        label.text((10, size-22), f'{frame/60:.2f}s    {frame//3} ticks    {active} active', fill='#9cb5d5')
        frames.append(im)
    out.mkdir(parents=True, exist_ok=True)
    frames[0].save(out/(project.stem+'.gif'), save_all=True, append_images=frames[1:], duration=50, loop=0)
    sheet = Image.new('RGB', (size*3, size*2))
    for i, idx in enumerate(np.linspace(1, len(frames)-2, 6).astype(int)):
        sheet.paste(frames[idx], (size*(i%3), size*(i//3)))
    sheet.save(out/(project.stem+'.png'))
    (out/(project.stem+'.json')).write_text(json.dumps(timeline, indent=2), encoding='utf8')
    print('[CPU approximation]', project.stem, len(frames), 'frames')


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('project', type=Path)
    parser.add_argument('--out', type=Path, default=Path(__file__).parent/'.work/preview')
    parser.add_argument('--size', type=int, default=320)
    parser.add_argument('--span', type=float, default=9)
    parser.add_argument('--yaw', type=float, default=-25)
    args = parser.parse_args()
    require(128 <= args.size <= 640 and args.span > 0, 'invalid size/span')
    projects = sorted(args.project.glob('*.efkproj')) if args.project.is_dir() else [args.project]
    require(projects, 'no projects')
    for project in projects:
        preview(project, args.out, args.size, args.span, args.yaw)
