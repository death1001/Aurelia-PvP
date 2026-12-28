"""Rebuild and preview the reference effects without changing game assets."""
import hashlib
import json
import subprocess
import sys
from pathlib import Path
from tempfile import mkdtemp

from vfx_validate import TOOLS, validate

work = TOOLS / '.work'
bow = TOOLS / 'crescentbow'


def run(script, *args):
    subprocess.run([sys.executable, '-B', str(TOOLS / script), *map(str, args)], check=True)


def main():
    work.mkdir(exist_ok=True)
    root = Path(mkdtemp(prefix='check-', dir=work))
    print('Run directory:', root, flush=True)
    run('vfx_doctor.py')
    run('test_workflow.py')
    run('test_vfx_sandbox.py')
    run('tex_gen.py', 'seamless_noise', root/'noise.png', '--seed', 7)
    run('blender_run.py', '--script', bow/'gen_meshes.py', '--', root/'fbx')
    meshes = list((root/'fbx').glob('*.fbx'))
    if len(meshes) != 4:
        raise ValueError('expected four reference meshes')
    for fbx in meshes:
        run('effekseer_build.py', 'fbx2model', fbx, '--scale', 1)
    run('crescentbow/build_effeks.py', '--output', root/'assets')
    for model in (root/'fbx').glob('*.efkmodel'):
        (root/'assets/models'/model.name).write_bytes(model.read_bytes())
        (root/'projects/models'/model.name).write_bytes(model.read_bytes())
    run('vfx_validate.py', root/'assets')
    run('vfx_preview.py', root/'projects', '--out', root/'preview')
    effects = list((root/'assets').glob('*.efkefc'))
    if len(effects) != 7:
        raise ValueError('expected seven reference effects')
    for effect in effects:
        validate(root/'preview'/(effect.stem+'.png'))
        if not (root/'preview'/(effect.stem+'.gif')).stat().st_size:
            raise ValueError('empty GIF')
    manifest = {f.relative_to(root).as_posix(): hashlib.sha256(f.read_bytes()).hexdigest()
                for f in sorted(root.rglob('*')) if f.is_file()}
    (root/'sha256.json').write_text(json.dumps(manifest, indent=2), encoding='utf8')
    print('[OK] offline only:', root, flush=True)


if __name__ == '__main__':
    main()
