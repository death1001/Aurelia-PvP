"""Usage: python verify_release.py previous.jar release.jar mapShowcase.jar
Reject unrelated gameplay changes and test-only code in the formal release."""
import hashlib
import json
import sys
from zipfile import ZipFile
def entries(path):
    with ZipFile(path) as archive:
        assert archive.testzip() is None, path
        return {f.filename:hashlib.sha256(archive.read(f)).hexdigest()
                for f in archive.infolist() if not f.is_dir()}
a,b,q=map(entries,sys.argv[1:4])
extra=set(b)-set(a)
expected={'assets/pvpbattle/textures/map_survey/'+n+'.png' for n in ['training','court_south','court_east','court_west']}
expected.update({'pvp/pvpbattle/PublicMapSurvey.class','pvp/pvpbattle/PublicMapSurvey$Sheet.class'})
changes={i for i in set(a)&set(b) if a[i]!=b[i]}
assert extra==expected,extra^expected
assert set(a)<=set(b)
assert changes=={'META-INF/mods.toml','pvp/pvpbattle/FtbMapOverlayRenderer.class','pvp/pvpbattle/client/mixin/FtbChunksRegionMapMixin.class'},changes
assert set(q)-set(b)=={'pvp/pvpbattle/MapShowcase.class','data/aurelia/dimension/training_ground.json','data/aurelia/dimension_type/training.json'}
assert all(q.get(i)==v for i,v in b.items()),'formal bytecode differs from real client tests'
print(json.dumps({'changed':sorted(changes),'added':sorted(extra),'preserved':len(a)-len(changes),'qa_parity':'all formal runtime entries byte-identical'},indent=2))
