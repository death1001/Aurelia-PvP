"""Strict checks for this pack's Effekseer 1.70e output profile."""
import argparse
import json
import re
import struct
import zlib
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


def _parse_chunks(data):
    require(data[:8] == b'EFKE\0\0\0\0', 'bad EFKE header')
    chunks = {}
    i = 8
    while i < len(data):
        key, length = struct.unpack_from('<4sI', data, i)
        i += 8
        require(length and i + length <= len(data) and key not in chunks, 'invalid chunk')
        chunks[key] = data[i:i + length]
        i += length
    return chunks


def _edit_keys(chunks):
    raw_edit = chunks.get(b'EDIT')
    if not raw_edit:
        return None
    try:
        raw = zlib.decompress(raw_edit)
        pos = 0
        nk, = struct.unpack_from('<H', raw, pos)
        pos += 2
        keys = []
        for _ in range(nk):
            l, = struct.unpack_from('<H', raw, pos)
            pos += 2
            keys.append(raw[pos:pos + l].decode('utf-8', errors='replace'))
            pos += l + 2
        return keys
    except Exception:
        return None


def has_color_keys(data):
    """Return True if the compiled .efkefc EDIT chunk retains node color keys (not silently dropped)."""
    chunks = _parse_chunks(data)
    keys = _edit_keys(chunks)
    if keys is None:
        return None
    color_tags = {'ColorAll', 'ColorAll_Fixed', 'ColorAll_Easing', 'ColorAll_Random',
                  'Color', 'Color_Fixed', 'Color_Easing', 'Color_Random',
                  'OuterColor', 'InnerColor', 'CenterColor'}
    return any(k in color_tags for k in keys)


def dependencies(data):
    chunks = _parse_chunks(data)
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


def check_efkproj(path):
    """Static guardrails for Effekseer .efkproj XML before compilation."""
    text = path.read_text(encoding='utf-8', errors='replace')
    m_ver = re.search(r'<ToolVersion>\s*([^<\s]+)\s*</ToolVersion>', text)
    tool_ver = m_ver.group(1) if m_ver else ''
    uses_legacy_color = bool(re.search(r'<(ColorAll_Easing|Color_Easing|ColorAll_Fixed|Color_Fixed)>', text))
    if tool_ver.startswith('1.70') and uses_legacy_color:
        raise ValueError(
            f'{path.name}: ToolVersion={tool_ver} with 1.6x color tags silently drops all node colors '
            f'to pure white in Effekseer 1.70e; use <ToolVersion>1.60</ToolVersion>'
        )
    # Catch Billboard=3 (RotatedBillboard) mistakenly paired with ~90 deg X rotation for ground rings
    for node_m in re.finditer(r'<Node>.*?</Node>', text, re.S):
        blk = node_m.group(0)
        if '<Billboard>3</Billboard>' in blk and re.search(r'<Rotation>.*?<X>\s*<Center>\s*-?90(?:\.0*)?\s*</Center>', blk, re.S):
            raise ValueError(
                f'{path.name}: Sprite uses <Billboard>3</Billboard> (RotatedBillboard) with X=90 ground rotation; '
                f'use <Billboard>2</Billboard> (Fixed) or a 3D XZ ground_disc.efkmodel'
            )
    return f'XML ok (ToolVersion={tool_ver or "unset"})'


def validate(path, root=None, tile=False, strict_color=False):
    ext = path.suffix.lower()
    if ext == '.efkproj':
        return check_efkproj(path)
    if ext == '.efkefc':
        raw = path.read_bytes()
        refs = dependencies(raw)
        for name in refs:
            dep = resource(root or path.parent, name)
            if dep.suffix.lower() in ('.png', '.efkmodel'):
                validate(dep)
        col = has_color_keys(raw)
        if strict_color:
            require(col is True, f'no color keys in compiled EDIT chunk (likely silent whiteout): {path.name}')
        note = '' if col is not False else ' [WARN: no color keys in EDIT chunk]'
        return f'{len(refs)} references{note}'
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
    parser.add_argument('--strict-color', action='store_true',
                        help='Fail .efkefc files whose compiled EDIT chunk lacks node color keys')
    args = parser.parse_args()
    valid_exts = ('.efkefc', '.efkmodel', '.efkproj', '.fx', '.png')
    files = sorted(f for f in args.path.rglob('*') if f.suffix.lower() in valid_exts) if args.path.is_dir() else [args.path]
    if not files:
        parser.error('no assets')
    errors = 0
    for f in files:
        try:
            print('[OK]', f.name, validate(f, tile=args.tile, strict_color=args.strict_color))
        except Exception as exc:
            print('[ERROR]', f, exc)
            errors += 1
    raise SystemExit(int(bool(errors)))
