import argparse
import tempfile
import unittest
from unittest.mock import patch
from pathlib import Path
import nbtlib
import numpy as np
from PIL import Image

import effekseer_build
from photon_fx import cmd_pack, cmd_unpack
from tex_gen import make_seamless_noise
from vfx_benchmark import summarize
from vfx_validate import TOOLS, dependencies, resource, validate

ASSETS = TOOLS.parents[1] / 'gpt_gemini工作区/模组开发/crescentbow/src/main/resources/assets/crescentbow/effeks'


class Workflow(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.root = Path(temp.name)

    def test_periodic(self):
        path = self.root / 'tile.png'
        for size in (63, 128, 256):
            for seed in (7, 42, 90):
                make_seamless_noise(size, seed=seed).save(path)
                validate(path, tile=True)
        Image.fromarray(np.tile(np.arange(256, dtype='uint8'), (256, 1))).save(path)
        with self.assertRaises(ValueError):
            validate(path, tile=True)

    def test_assets(self):
        files = sorted(ASSETS.glob('*.efkefc'))
        self.assertGreaterEqual(len(files), 7)
        for f in files:
            validate(f)
        data = files[0].read_bytes()
        for broken in (data[:4], data[:-1], data.replace(b'SKFE', b'XXXX'),
                       data[:16]+bytes(4)+data[20:]):
            with self.assertRaises(ValueError):
                dependencies(broken)

    def test_paths(self):
        for name in ('../bad.png', 'Textures/slash.png', 'textures/absent.png', 'C:/bad'):
            with self.assertRaises(ValueError):
                resource(ASSETS, name)

    def test_model(self):
        f = self.root / 'bad.efkmodel'
        f.write_bytes((ASSETS / 'models/slash_arc.efkmodel').read_bytes()[:-1])
        with self.assertRaises(ValueError):
            validate(f)

    def test_old_output_preserved(self):
        source = self.root / 'source.efkproj'
        source.touch()
        target = self.root / 'old.efkefc'
        target.write_bytes(b'old')
        args = argparse.Namespace(input=source, output=target, command='export', magnification=None)
        with patch('effekseer_build.check_binary'), patch('effekseer_build.subprocess.run'):
            with self.assertRaises(FileNotFoundError):
                effekseer_build.build(args)
        self.assertEqual(target.read_bytes(), b'old')

    def test_photon(self):
        a, b, c = [self.root / name for name in ('a.fx', 'b.json', 'c.fx')]
        for compressed in (True, False):
            nbtlib.File({'tree': nbtlib.List[nbtlib.Compound]([nbtlib.Compound(
                x=nbtlib.Float(1.25), y=nbtlib.IntArray([1, 2]))])},
                root_name='test', gzipped=compressed).save(a)
            cmd_unpack(argparse.Namespace(input=a, output=b))
            cmd_pack(argparse.Namespace(input=b, output=c))
            validate(c)
            self.assertEqual(nbtlib.load(str(c)).gzipped, compressed)
            self.assertEqual(nbtlib.load(str(c)).root_name, 'test')

    def test_benchmark(self):
        path = self.root / 'frames.csv'
        path.write_text('frame_ms\n' + '10\n'*99 + '40\n')
        result = summarize(path, 'frame_ms')
        self.assertEqual(result['low_1pct_fps'], 25)
        self.assertAlmostEqual(result['mean_ms'], 10.3)

    def test_efkproj_guardrails(self):
        bad_ver = self.root / 'bad_ver.efkproj'
        bad_ver.write_text(
            '<EffekseerProject><Root><Children><Node><DrawingValues><Sprite>'
            '<ColorAll_Easing><Start /></ColorAll_Easing></Sprite></DrawingValues>'
            '</Node></Children></Root><ToolVersion>1.70e</ToolVersion></EffekseerProject>',
            encoding='utf-8',
        )
        with self.assertRaises(ValueError):
            validate(bad_ver)

        good_ver = self.root / 'good_ver.efkproj'
        good_ver.write_text(
            bad_ver.read_text(encoding='utf-8').replace('1.70e', '1.60'),
            encoding='utf-8',
        )
        validate(good_ver)

        bad_bb = self.root / 'bad_bb.efkproj'
        bad_bb.write_text(
            '<EffekseerProject><Root><Children><Node><RotationValues><PVA><Rotation>'
            '<X><Center>90.0000</Center></X></Rotation></PVA></RotationValues>'
            '<DrawingValues><Sprite><Billboard>3</Billboard></Sprite></DrawingValues>'
            '</Node></Children></Root><ToolVersion>1.60</ToolVersion></EffekseerProject>',
            encoding='utf-8',
        )
        with self.assertRaises(ValueError):
            validate(bad_bb)

        taotie_slam = TOOLS.parents[1] / 'gpt_gemini工作区/模组开发/taotie/src/main/resources/assets/taotie/effeks/claw_c_slam.efkefc'
        if taotie_slam.exists():
            validate(taotie_slam, strict_color=True)


if __name__ == '__main__':
    unittest.main()
