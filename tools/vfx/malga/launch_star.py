"""Use the closed Malga GameTest world through the central isolated launcher."""
import sys
from pathlib import Path
base=Path(__file__).resolve().parents[1]
sys.path.insert(0,str(base))
import vfx_ingame_launch as launcher

if __name__=="__main__":
    world=base/".work/malga/star/server/world"
    if not (world/"level.dat").is_file():
        raise SystemExit("Generate and close the isolated Malga GameTest world first")
    # Retire the legacy fixed ms6 folder rather than modify previous test state.
    args=sys.argv[1:]
    if "--sandbox" in args:
        i=args.index("--sandbox")
        old=Path(args[i+1]).resolve()
        if old!=(base/".work/vfx_client/ms6").resolve():
            raise SystemExit("Unexpected legacy Malga sandbox; omit --sandbox")
        del args[i:i+2]
    sys.argv=[sys.argv[0],*args,"--world-template",str(world),"--reason",
              "Malga server-generated isolated test arena, required pillar geometry",
              "--max-screenshots","96"]
    raise SystemExit(launcher.main())
