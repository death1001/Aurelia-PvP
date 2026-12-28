"""QA-specific adapter to the repository central launcher; one tiny isolated options edit, NO formal write."""
from pathlib import Path
import sys
root = Path(__file__).resolve().parents[4]
sys.path.insert(0, str(root / "tools/vfx"))
import vfx_ingame_launch as central

base_prepare = central.prepare_sandbox
def prepare(*args, **kwargs):
    result = base_prepare(*args, **kwargs)
    # base_prepare has already verified the lock, test-only ownership marker and budget.
    out = args[0] / "options.txt"
    data = (root / "options.txt").read_text(encoding="utf-8-sig").splitlines()
    binds = [line for line in data if line.startswith("key_key.") and ":" in line]
    if not (1 <= len(binds) <= 8192) or sum(map(len, binds)) > 250000:
        raise ValueError("Invalid instance keymap size")
    keys = {line.split(":",1)[0]:line for line in binds}
    if len(keys) != len(binds):
        raise ValueError("Ambiguous duplicate input binding name. Inspect original, do not change it.")
    old = out.read_text(encoding="utf-8").splitlines()
    out.write_text("\n".join([line for line in old if line.split(":",1)[0] not in keys] + binds)+"\n",encoding="utf-8")
    print("[ACADEMY QA] Applied",len(binds),"current in-game key bindings to sandbox only;",keys.get("key_key.swapOffhand"),keys.get("key_key.tacz.refit.desc"),keys.get("key_key.tacz.fire_select.desc"))
    return result

if __name__ == "__main__":
    central.prepare_sandbox = prepare
    raise SystemExit(central.main())