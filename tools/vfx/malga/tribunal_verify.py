"""Compare the exact tested QA contents with a clean release and both Malga baselines."""
from pathlib import Path
from hashlib import sha256
from zipfile import ZipFile
import sys,json
T=Path(__file__).resolve().parents[1]
root=T.parents[1]
M=root/'gpt_gemini工作区/模组开发/malga'
def digest(p): return sha256(p.read_bytes()).hexdigest()
def contents(p):
    with ZipFile(p) as z:
        assert not z.testzip() and len(z.namelist())==len(set(z.namelist()))
        return {n:sha256(z.read(n)).hexdigest() for n in z.namelist() if not n.endswith('/')}
def main():
    path=Path(sys.argv[2]).resolve()
    assert path.is_relative_to((T/'.work/malga/forge3').resolve())
    formal=root/'mods/malga-0.8.0.jar'
    previous=M/'releases/malga-0.8.0-forge2-candidate.jar'
    assert digest(formal)=='ed7a3b272c4b074518f9a4d6b50f5dc919bab49097cd6f3a18ef2cca75109791'
    assert digest(previous)=='9613c0959f74dc50218b6991c29863e087bb667742d7e67cc6415a1fd4d8732e'
    assert digest(M/'aggro-patch/Duke.java')==digest(M/'src/main/java/pvp/malga/Duke.java')
    old,base=contents(previous),contents(formal)
    qa=sys.argv[1]=='qa'
    jar=M/'build/forge3/libs'/('malga-0.8.0-tribunal-qa.jar' if qa else 'malga-0.8.0.jar')
    sha=digest(jar); data=contents(jar)
    if qa:
        data.pop('pvp/malga/TribunalQA.class')
    else:
        assert data==json.loads((path/'tested.json').read_text())
    duke=['pvp/malga/Duke'+s+'.class' for s in ('','$Threat','$1')]
    assert all(data[n]==base[n] for n in duke)
    expected=set(old)-{'pvp/malga/Embers$Slag.class'}|{'pvp/malga/Tribunal.class','assets/malga/shaders/core/tribunal.json','assets/malga/shaders/core/tribunal.fsh'}
    assert set(data)==expected,set(data)^expected
    for n in set(data)&set(old):
        if n not in duke and not n.startswith(('pvp/malga/Embers','pvp/malga/DukeClient')):
            assert data[n]==old[n],n
    if qa:
        (path/'tested.json').write_text(json.dumps(data,sort_keys=True,indent=2))
    else:
        out=M/'releases/malga-0.8.0-forge3-candidate.jar'
        if not out.exists():
            jar.rename(out)
        assert digest(out)==sha and contents(out)==data
    print('classes',sum(n.endswith('.class') for n in data),'entries',len(data),'sha256',sha)
if __name__=='__main__':main()
