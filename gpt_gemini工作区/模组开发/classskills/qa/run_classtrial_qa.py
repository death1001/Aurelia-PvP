#!/usr/bin/env python3
"""Isolated Forge QA runner for ClassTrialQA via central vfx_ingame_launch.run_once."""

import argparse
import json
import shutil
import sys
import uuid
import zipfile
from pathlib import Path

MODULE = Path(__file__).resolve().parents[1]
ROOT = Path(__file__).resolve().parents[4]
sys.path.insert(0, str(ROOT / "tools" / "vfx"))
import vfx_ingame_launch as launcher


def find_single_mod(pattern: str) -> Path:
    matches = sorted((ROOT / "mods").glob(pattern))
    if len(matches) != 1:
        raise RuntimeError(f"Expected exactly one runtime mod matching {pattern}, found {len(matches)}")
    return matches[0]


def verify_qa_jar(jar: Path) -> None:
    with zipfile.ZipFile(jar, "r") as zf:
        names = set(zf.namelist())
        if "pvp/classskills/qa/ClassTrialQA.class" not in names or "data/aurelia/dimension/training_ground.json" not in names:
            raise RuntimeError(f"Not a valid ClassTrialQA JAR: {jar}")


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--qa-jar", type=Path, required=True)
    parser.add_argument("--out", type=Path, default=None)
    args = parser.parse_args()

    qa_jar = args.qa_jar.resolve(strict=True)
    verify_qa_jar(qa_jar)

    out_dir = args.out.resolve() if args.out else (MODULE / "qa" / f"trial-run-{uuid.uuid4().hex}")
    extra_mods = [
        find_single_mod("kubejs-forge-*.jar"),
        find_single_mod("rhino-forge-*.jar"),
        find_single_mod("pufferfishskillsjs-*.jar"),
        find_single_mod("aureliatraining-*.jar"),
        find_single_mod("curios-forge-*.jar"),
        find_single_mod("aureliacurios-*.jar"),
        find_single_mod("playerstats-*.jar"),
    ]

    orig_prepare = launcher.prepare_sandbox

    def wrapped_prepare(sandbox: Path, mod_jar: Path, world_name: str, graphics_mode=None, extra_mods_arg=None):
        orig_prepare(sandbox, mod_jar, world_name, graphics_mode, extra_mods_arg)
        # Copy only the pvp_character_skills datapack and pvp_classes_and_reset.js (<1 MiB total)
        dp_src = ROOT / "global_packs" / "required_data" / "pvp_character_skills"
        dp_dst = sandbox / "saves" / world_name / "datapacks" / "pvp_character_skills"
        shutil.copytree(dp_src, dp_dst)

        kjs_src = ROOT / "kubejs" / "server_scripts" / "pvp_classes_and_reset.js"
        kjs_dst = sandbox / "kubejs" / "server_scripts" / "pvp_classes_and_reset.js"
        kjs_dst.parent.mkdir(parents=True, exist_ok=True)
        shutil.copy2(kjs_src, kjs_dst)

    launcher.prepare_sandbox = wrapped_prepare

    run_args = argparse.Namespace(
        mod_jar=qa_jar,
        out=out_dir,
        sandbox=None,
        world="classtrial_qa",
        world_template=None,
        full_map=False,
        full_pack=False,
        replace_prefix=["classskills-", "photon-"],
        reason="Copy pvp_character_skills datapack and pvp_classes_and_reset.js into isolated QA sandbox for live class-trial verification.",
        width=960,
        height=540,
        timeout=240,
        graphics_mode="1",
        dual_graphics=False,
        extra_jvm=["-Dclassskills.trialqa=true"],
        extra_mod=extra_mods,
        keep_sandbox_saves=False,
        floor_gib=20,
        scratch_mib=1536,
        max_screenshots=1,
        evidence_mib=8,
        sequence=False,
        render_distance=2,
        projected_extra_mib=4,
    )

    try:
        rc = launcher.run_once(run_args, out_dir, "1")
    except (RuntimeError, ValueError, OSError) as ex:
        print(f"[CLASSTRIAL QA REFUSED] {ex}", file=sys.stderr)
        return 2

    if rc != 0:
        print(f"[CLASSTRIAL QA FAILED] launcher rc={rc}; see {out_dir}", file=sys.stderr)
        return rc

    log_text = (out_dir / "client_launch.log").read_text(encoding="utf-8", errors="replace")
    postflight = json.loads((out_dir / "disk_postflight.json").read_text(encoding="utf-8"))
    if "CLASSSKILLS_TRIAL_QA_PASS checks=" not in log_text or "CLASSSKILLS_TRIAL_QA_FAIL" in log_text:
        print(f"[CLASSTRIAL QA FAILED] Missing PASS marker or FAIL logged; see {out_dir / 'client_launch.log'}", file=sys.stderr)
        return 1
    if not postflight.get("ownership_marker_removed") or postflight.get("cleanup_error"):
        print(f"[CLASSTRIAL QA FAILED] Postflight cleanup check failed: {postflight}", file=sys.stderr)
        return 1
    print(f"[CLASSTRIAL QA PASSED] Output: {out_dir}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
