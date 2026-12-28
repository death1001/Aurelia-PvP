"""Safe local fixtures only; these tests never launch Minecraft or touch formal files."""
import argparse
import json
import os
import subprocess
import sys
import tempfile
import time
import unittest
from pathlib import Path
from unittest.mock import patch

import vfx_sandbox as s
import vfx_ingame_launch as launcher

class DiskSafetyTests(unittest.TestCase):
    def setUp(self):
        self.tmp=tempfile.TemporaryDirectory(prefix="aurelia-qa-test-")
        self.root=Path(self.tmp.name)
    def tearDown(self):
        self.tmp.cleanup()

    def test_path_escape_and_root(self):
        self.assertRaises(ValueError,s.confined,self.root,self.root.parent/"outside")
        self.assertRaises(ValueError,s.confined,self.root,self.root)
        self.assertRaises(ValueError,s.confined,self.root,self.root/"a"/".."/".."/"escape")

    def test_symlink_rejected(self):
        dest=self.root/"dest";dest.mkdir()
        other=self.root/"link"
        try:
            other.symlink_to(dest,target_is_directory=True)
        except OSError:
            self.skipTest("symlink creation not permitted")
        self.assertRaises(ValueError,s.confined,self.root,other/"inside")
        self.assertRaises(ValueError,s.scan,self.root)

    @unittest.skipUnless(os.name=="nt","Windows junction test")
    def test_windows_junction_rejected(self):
        target=self.root/"target";target.mkdir()
        (target/"unique.txt").write_bytes(b"untouched")
        link=self.root/"junction"
        command="New-Item -ItemType Junction -Path '"+str(link).replace("'","''")+"' -Target '"+str(target).replace("'","''")+"' | Out-Null"
        result=subprocess.run(["powershell.exe","-NoProfile","-NonInteractive","-Command",command],capture_output=True)
        if result.returncode:
            self.skipTest("junction creation unavailable")
        try:
            self.assertRaises(ValueError,s.confined,self.root,link/"unique.txt")
            self.assertRaises(ValueError,s.scan,self.root)
        finally:
            os.rmdir(link)
        self.assertEqual((target/"unique.txt").read_bytes(),b"untouched")

    def test_budget_rejection(self):
        self.assertRaises(RuntimeError,s.budget,self.root,300*s.MIB,0,256)
        self.assertRaises(RuntimeError,s.budget,self.root,1,100000,256)
        self.assertGreater(s.budget(self.root,1,0,256),0)

    def test_cross_process_lock(self):
        helper=Path(s.__file__).parent
        code=("import sys; sys.path.insert(0,sys.argv[1]); import vfx_sandbox as s; "
              "from pathlib import Path;\ntry:\n with s.client_lock(Path(sys.argv[2])): pass\n"
              "except RuntimeError: sys.exit(9)\n")
        cmd=[sys.executable,"-c",code,str(helper),str(self.root)]
        with s.client_lock(self.root):
            self.assertEqual(subprocess.run(cmd).returncode,9)
        self.assertEqual(subprocess.run(cmd).returncode,0)

    def test_owned_cleanup_preserves_evidence_and_formal(self):
        sandbox=self.root/"run"
        out=self.root/"evidence";out.mkdir()
        (out/"picture.png").write_bytes(b"representative")
        formal=self.root/"formal";formal.mkdir()
        (formal/"level.dat").write_bytes(b"original")
        s.prepare_owned(self.root,sandbox,out)
        (sandbox/"saves").mkdir(); (sandbox/"saves"/"test").write_bytes(b"temp")
        (sandbox/"mods").mkdir();(sandbox/"mods"/"tempcopy.jar").write_bytes(b"temp")
        s.clean_owned(self.root,sandbox)
        self.assertFalse(sandbox.exists())
        self.assertEqual((out/"picture.png").read_bytes(),b"representative")
        self.assertEqual((formal/"level.dat").read_bytes(),b"original")

    def test_existing_state_not_overwritten(self):
        box=self.root/"sandbox";box.mkdir()
        (box/"options.txt").write_text("unique")
        self.assertRaises(RuntimeError,s.prepare_owned,self.root,box,self.root/"out")
        self.assertEqual((box/"options.txt").read_text(),"unique")
        self.assertRaises(RuntimeError,s.clean_owned,self.root,box)

    def test_stale_recovery_only_owned_default(self):
        runs=self.root/"runs";runs.mkdir()
        box=runs/"qa-stale"; box.mkdir()
        out=self.root/"out";out.mkdir()
        (box/s.MARKER).write_text(json.dumps({"owner":"aurelia-vfx-launcher-v2","sandbox":str(box),
            "pid":2147483647,"created":time.time()-90000,"out":str(out)}))
        (box/"saves").mkdir();(box/"saves"/"tmp").write_text("temporary")
        unknown=runs/"qa-unknown";unknown.mkdir()
        (unknown/"unique.txt").write_text("keep")
        self.assertEqual(s.scavenge(self.root,runs,clients_active=True),[])
        with patch.object(s,"process_exists",return_value=False):
            self.assertEqual(s.scavenge(self.root,runs),[str(box)])
        self.assertFalse(box.exists())
        self.assertTrue((unknown/"unique.txt").exists())

    @unittest.skipUnless(os.name=="nt","Windows session lock test")
    def test_open_world_template_refused(self):
        world=self.root/"isolated";world.mkdir()
        lock=world/"session.lock";lock.write_bytes(b"1")
        helper=Path(s.__file__).parent
        code=("import sys;sys.path.insert(0,sys.argv[1]);import vfx_sandbox as s;from pathlib import Path;\n"
              "try:\n s.assert_template_closed(Path(sys.argv[2]))\nexcept RuntimeError:sys.exit(9)\n")
        cmd=[sys.executable,"-B","-c",code,str(helper),str(world)]
        import msvcrt
        with lock.open("r+b") as handle:
            handle.seek(0);msvcrt.locking(handle.fileno(),msvcrt.LK_NBLCK,1)
            try:
                self.assertEqual(subprocess.run(cmd).returncode,9)
            finally:
                handle.seek(0);msvcrt.locking(handle.fileno(),msvcrt.LK_UNLCK,1)
        self.assertEqual(subprocess.run(cmd).returncode,0)
        self.assertEqual(lock.read_bytes(),b"1")

    def test_flat_world_fresh_seed(self):
        import nbtlib
        world=self.root/"world"
        s.make_flat_world(world,"test")
        self.assertEqual([p.name for p in world.iterdir()],["level.dat"])
        data=nbtlib.load(world/"level.dat")["Data"]
        self.assertEqual(int(data["WorldGenSettings"]["seed"]),20261228)
        self.assertEqual(str(data["WorldGenSettings"]["dimensions"]["minecraft:overworld"]["generator"]["type"]),"minecraft:flat")
        self.assertEqual(int(data["SpawnY"]),80)
        self.assertRaises(FileExistsError,s.make_flat_world,world,"test")

    def test_capture_cap_retains_only_budgeted_images(self):
        out=self.root/"fresh";out.mkdir()
        unique=self.root/"outside.png";unique.write_bytes(b"unique")
        for i in range(5):
            f=out/f"{i}.png";f.write_bytes(b"x"*10)
            os.utime(f,(i+100,i+100))
        (out/"diagnostic.log").write_bytes(b"keep")
        kept,dropped,size=launcher.cap_captures(out,2,25)
        self.assertEqual((len(kept),len(dropped),size),(2,3,20))
        self.assertEqual((out/"diagnostic.log").read_bytes(),b"keep")
        self.assertEqual(unique.read_bytes(),b"unique")

    def test_run_once_prepare_error_cleans_owned(self):
        root=self.root
        testjar=root/"fixture.jar";testjar.write_bytes(b"fake")
        work=root/"tools/vfx/.work"
        out=work/"evidence";box=work/"fixture"
        args=argparse.Namespace(sandbox=box,mod_jar=testjar,world="test",extra_mod=[],extra_jvm=[],
                                width=800,height=450,timeout=1)
        def fail(sandbox,*other):
            (sandbox/"saves").mkdir()
            (sandbox/"saves"/"temp").write_bytes(b"disposable")
            raise RuntimeError("synthetic prepare failure")
        with patch.object(launcher,"ROOT",root), patch.object(launcher,"prepare_sandbox",side_effect=fail), \
             patch.object(s,"minecraft_clients",return_value=[]), patch.object(s,"budget",return_value=100*s.GIB):
            self.assertRaisesRegex(RuntimeError,"synthetic prepare",launcher.run_once,args,out,"1")
        self.assertFalse(box.exists())
        self.assertTrue((out/"disk_postflight.json").is_file())
        self.assertTrue(testjar.is_file())

if __name__=="__main__":
    unittest.main(verbosity=2)
