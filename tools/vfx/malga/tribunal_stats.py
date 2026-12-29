"""Summarize the opt-in TribunalQA frame record. Does not launch any client."""
from pathlib import Path
import sys,json,subprocess
import numpy as np
T=Path(__file__).resolve().parents[1]
for arg in sys.argv[1:]:
    root=Path(arg).resolve(strict=True)
    assert root.is_relative_to((T/'.work/malga/forge3').resolve())
    for src in root.rglob('frames.csv'):
        d=src.parent
        check=json.loads((d/'disk_postflight.json').read_text())
        assert check['client_rc']==0 and check['ownership_marker_removed'] and not check['cleanup_error']
        ticks,ms=np.loadtxt(src,delimiter=',').T
        assert np.all(ms>0) and np.isfinite(ms).all()
        if max(ticks)>3000:
            groups=['empty','single','ten','four','eight']
            start=615 if max(ticks)>3400 else 135
            sets=[(ticks>=start+i*600)&(ticks<start+(i+1)*600) for i in range(5)]
        else:
            groups=['idle','all_casts']
            sets=[ticks<135,(ticks>=135)&(ticks<477)]
            if max(ticks)>1095:
                groups.append('sustained')
                sets.append((ticks>=495)&(ticks<1095))
        files=[]
        for group,mask in zip(groups,sets):
            f=d/(group+'.csv')
            files.append(f)
            np.savetxt(f,ms[mask],header='frame_ms',comments='',fmt='%.6f')
        stats=subprocess.check_output([sys.executable,'-B',T/'vfx_benchmark.py',*files])
        (d/'stats.jsonl').write_bytes(stats)
        for name,line in zip(groups,stats.splitlines()):
            rec=json.loads(line)
            data=rec.get('stats',rec.get('baseline'))
            print(root.name,d.name,name,*[round(float(data[k]),2) for k in ('fps','p95_ms','p99_ms','max_ms')])
