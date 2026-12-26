"""Compatibility entry point for the licensed recording importer."""
import runpy
from pathlib import Path
runpy.run_path(str(Path(__file__).resolve().parents[4]/'tools/vfx/crescentbow/recordings.py'))
