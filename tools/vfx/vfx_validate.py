"""Strict checks for this pack's Effekseer 1.70e output profile."""
import argparse
import json
import struct
from pathlib import Path

import numpy as np
from PIL import Image

TOOLS = Path(__file__).resolve().parent
ENV = json.loads((TOOLS / 'vfx_env.json').read_text('utf8'))


def require(ok, msg):
    if not ok:
        raise ValueError(msg)


def resource(root, name):
    path = root.resolve()
    for part in name.split('/'):
        require(part not in ('', '.', '..') and ':' not in part and '\\' not in part,
                f'invalid path {name}')
        require(part in {x.name for x in path.iterdir()}, f'missing / wrong case: {name}')
        path = (path / part).resolve()
        require(path.is_relative_to(root.resolve()), f'outside root: {name}')
    require(path.is_file() and path.stat().st_size, f'empty resource {name}')
    return path


def mesh(path):
    data = path.read_bytes()
    version, scale, count, frames, n = struct.unpack_from('<ifIII', data)
    require(version == 5 and frames == 1 and count and n and np.isfinite(scale),
            f'expected static v5 model: {path}')
    vertices = np.frombuffer(data, '<f4', n * 15, 20).reshape(n, 15)
    require(np.isfinite(vertices[:, :14]).all(), 'invalid vertex')
    offset = 20 + n * 60
    faces, = struct.unpack_from('<I', data, offset)
    require(faces and len(data) == offset + 4 + faces * 12, 'invalid face count')
    indices = np.frombuffer(data, '<u4', offset=offset + 4).reshape(-1, 3)
    require(indices.max() < n, 'face index out of bounds')
    return vertices[:, :3], vertices[:, 12:14], indices


def dependencies(data):
    require(data[:8] == b'EFKE\0\0\0\0', 'bad EFKE header')
    chunks = {}
    i = 8
    while i < len(data):
        key, length = struct.unpack_from('<4sI', data, i)
        i += 8
        require(length and i + length <= len(data) and key not in chunks, 'invalid chunk')
        chunks[key] = data[i:i + length]
        i += length
    info = chunks.get(b'INFO', b'')
    binary = chunks.get(b'BIN_', b'')
    version, count = struct.unpack_from('<II', info)
    require(version == ENV['runtime_format'] and len(binary) > 8 and
            binary[:8] == struct.pack('<4sI', b'SKFE', version), 'unexpected runtime format')
    i = 8
    names = []
    for _ in range(count):
        kind, flags, length = struct.unpack_from('<III', info, i)
        i += 12
        end = i + length * 2
        require(length > 1 and end <= len(info) and info[end-2:end] == b'\0\0', 'invalid INFO')
        names.append(info[i:end-2].decode('utf-16-le'))
        i = end
    require(i == len(info), 'unparsed INFO bytes')
    return names


def validate(path, root=None, tile=False):
    ext = path.suffix.lower()
    if ext == '.efkefc':
        refs = dependencies(path.read_bytes())
        for name in refs:
            dep = resource(root or path.parent, name)
            if dep.suffix.lower() in ('.png', '.efkmodel'):
                validate(dep)
        return f'{len(refs)} references'
    if ext == '.efkmodel':
        xyz, _, faces = mesh(path)
        return f'{len(xyz)} vertices, {len(faces)} triangles, XYZ span {np.ptp(xyz, axis=0).round(3)}'
    if ext == '.png':
        with Image.open(path) as im:
            require(im.format == 'PNG', 'bad PNG')
            im.load()
            if tile:
                a = np.asarray(im.convert('RGBA'), dtype=float)
                for axis in (0, 1):
                    b = a.swapaxes(0, axis)
                    seam = np.abs(b[0] - b[-1]).mean(0)
                    mean = np.abs(np.diff(b, axis=0)).mean((0, 1))
                    require(len(b) > 1 and (seam <= 3 * mean + 1).all(), f'seam on axis {axis}')
            return str(im.size)
    if ext == '.fx':
        import nbtlib
        from photon_fx import nbt_to_typed, typed_to_nbt
        tree = nbt_to_typed(nbtlib.load(str(path)))
        require(tree['value'] and tree == nbt_to_typed(typed_to_nbt(tree)), 'NBT mismatch')
        return 'typed NBT'
    raise ValueError(f'unsupported asset {path}')


if __name__ == '__main__':
    parser = argparse.ArgumentParser()
    parser.add_argument('path', type=Path)
    parser.add_argument('--tile', action='store_true', help='Check PNG edges')
    args = parser.parse_args()
    files = sorted(f for f in args.path.rglob('*') if f.suffix.lower() in
                   ('.efkefc', '.efkmodel', '.fx', '.png')) if args.path.is_dir() else [args.path]
    if not files:
        parser.error('no assets')
    errors = 0
    for f in files:
        try:
            print('[OK]', f.name, validate(f, tile=args.tile))
        except Exception as exc:
            print('[ERROR]', f, exc)
            errors += 1
    raise SystemExit(int(bool(errors)))
