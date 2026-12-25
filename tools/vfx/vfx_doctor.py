"""Check the local toolchain against the tested workspace baseline."""
import hashlib
import importlib
import json
import subprocess
from pathlib import Path

HERE = Path(__file__).resolve().parent
ENV = json.loads((HERE / 'vfx_env.json').read_text('utf8'))


def check_binary(exe):
    paths = [exe]
    if exe == Path(ENV['effekseer']):
        core = exe.with_name('EffekseerCore.dll')
        if ENV['effekseer_target_version'].encode('utf-16-le') not in core.read_bytes():
            raise ValueError('unexpected EffekseerCore version')
        paths.append(core)
    for path in paths:
        if hashlib.sha256(path.read_bytes()).hexdigest() != ENV['sha256'][path.name]:
            raise ValueError(f'unknown tool binary: {path}')


def doctor():
    def version(key, flag):
        return subprocess.check_output([ENV[key], flag], timeout=30, errors='replace',
                                       text=True).splitlines()[0]

    def jar(prefix, key):
        files = list((HERE.parents[1] / 'mods').glob(prefix + '*.jar'))
        if len(files) != 1 or files[0].name != prefix + ENV[key] + '.jar':
            raise ValueError(f'expected {prefix}{ENV[key]}.jar, found {files}')
        return files[0].name

    checks = {
        'Effekseer': lambda: check_binary(Path(ENV['effekseer'])),
        'FBX converter': lambda: check_binary(Path(ENV['effekseer_model_converter'])),
        'Blender': lambda: version('blender', '--version'),
        'FFmpeg': lambda: version('ffmpeg', '-version').split(' Copyright')[0],
        'AAA': lambda: jar('aaa_particles-forge-1.20.1-', 'aaa_particles_version'),
        'Photon': lambda: jar('photon-forge-1.20.1-', 'photon_version'),
    }
    for name in ('numpy', 'PIL', 'nbtlib'):
        checks[name] = lambda n=name: importlib.import_module(n).__version__
    failed = False
    for name, check in checks.items():
        try:
            result = check()
            if name == 'Blender' and result.split()[1] != ENV['blender_version']:
                raise ValueError(result)
            print('[OK]', name, result or 'SHA256')
        except Exception as exc:
            print('[ERROR]', name, exc)
            failed = True
    return int(failed)


if __name__ == '__main__':
    raise SystemExit(doctor())
