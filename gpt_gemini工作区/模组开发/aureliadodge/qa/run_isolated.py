"""Run the standard project launcher using only this module's private QA directories."""
from pathlib import Path
import importlib.util
import sys
root=Path(__file__).resolve().parents[4]
path=root/'tools/vfx/vfx_ingame_launch.py'
spec=importlib.util.spec_from_file_location("isolated",path)
m=importlib.util.module_from_spec(spec)
spec.loader.exec_module(m)
m.MINIMAL_MOD_PREFIXES=tuple(x for x in m.MINIMAL_MOD_PREFIXES if x not in ('photon-', 'aaa_particles-', 'ldlib-','classskills-'))
here=Path(__file__).resolve().parent
sys.argv=['run_isolated.py','--mod-jar',str(here.parent/'build/libs/aureliadodge-1.0.0.jar'),'--out',str(here/'captures'),'--sandbox',str(here/'isolated_client_v6'),'--world','afterstep_qa','--dual-graphics','--timeout','180','--extra-jvm=-Ddodge.qa=true','--keep-sandbox-saves']
raise SystemExit(m.main())
