"""Read-only checks on a solar.ps1 baseline/candidate pair. Visual review is separate."""
import hashlib,json,re,sys,zipfile
from pathlib import Path
module=Path(__file__).resolve().parents[1]
root=module.parents[2]
work=root/'tools/vfx/.work/eclipseking/solarI'
candidate=module/'build/libs/eclipseking-1.0.3.jar'
def check(value,label):
    if not value: raise ValueError(label)
def digest(p):
    return hashlib.sha256(Path(p).read_bytes()).hexdigest().upper()
def contents(p):
    with zipfile.ZipFile(p) as z:
        check(z.testzip() is None,'CRC')
        return {i:z.read(i) for i in z.namelist() if not i.endswith('/')}
def verify(tag):
    jar=contents(candidate)
    check(not any(re.search(r'Witness|QA|Checks|Probe|^test/|tribunal.nbt|gametest',i,re.I) for i in jar),'test leak')
    check('pvp/eclipseking/client/SolarEdge.class' in jar,'edge')
    check('trail' not in json.loads(jar['assets/eclipseking/item_skins/halberd.json']),'stock trail')
    print(digest(candidate),sum(i.endswith('.class') for i in jar),'production classes')
    for mode in ['g1_fancy','g2_fabulous']:
        for name in ['base',tag]:
            out=work/name/mode
            log=(out/'client_launch.log').read_text(encoding='utf8',errors='replace')
            disk=json.loads((out/'disk_postflight.json').read_text(encoding='utf8'))
            check(disk['ownership_marker_removed'] and disk['client_rc']==0 and disk['mode']=='lightweight',out)
            for mark in ['SIX LOOP PASS','IDLE/HOLD PASS','RAPID PASS','siphon=36.0','VANILLA PASS','SOLAR END']:
                check(mark in log,mark)
            check('WITNESS FAILED' not in log,'driver')
            check(re.findall(r'POLEARM HIT .*?auto(\d).*?actual=([.\d]+)',log)[:6]==[(n,'30.0') for n in '123123'],'combo')
            check('12345' in ''.join(re.findall(r'^MELEE \d+ ([1-5])',log,re.M)),'fallback')
            moves=re.findall(r'^STATE (\d+) ([QERFVG]) action=true commit=true',log,re.M)
            check(''.join(dict.fromkeys(x[1] for x in moves))=='QERFVG','skills')
            check('guards=2' in log,'retainers')
            if name!=tag:continue
            for mark in ['PARRY PASS','kind=PARRY','result=COOLING','result=QUEUED','spear_twohand_airslash','spear_dash']:
                check(mark in log,mark)
            hits=re.findall(r'^IMPACT .*?kind=(\w+)',log,re.M)
            check(hits[:8]==['NORMAL','NORMAL','FINISH']*2+['NORMAL']*2 and hits[8:11]==['FINISH','PARRY','COUNTER'],hits)
            replies=re.findall(r'^RECEIPT (\d+).*?seq=(\d+), op=(\d+), result=(\w+)',log,re.M)
            accepted=[(s,o) for t,s,o,r in replies if r=='ACCEPT']
            check(len(accepted)==len(set(accepted))==7,accepted)
            check(any((s,o) in accepted for t,s,o,r in replies if r=='QUEUED'),'buffer')
            for mark in ["FALLBACK 20 hp=1000.0 absorption=64.0","FALLBACK 48 hp=946.0","FALLBACK 74 hp=958.0"]:
                check(mark in log,mark)
            edges=[row.split() for row in log.splitlines() if row.startswith("EDGE ")]
            check({r[2] for r in edges}==set("12345"),"edge coverage")
            check(min(float(r[6]) for r in edges)>0,"below floor")
            print(mode,hits,replies,len(edges),min(float(r[6]) for r in edges))
    check(digest(candidate)==(work/tag/'candidate.sha256').read_text().split()[0],'candidate hash')
if __name__=='__main__':verify(sys.argv[1])
