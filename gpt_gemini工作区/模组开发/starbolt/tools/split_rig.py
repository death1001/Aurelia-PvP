"""Bake both handheld rigs from the checked-in static models. No runtime Python."""
import json
from pathlib import Path
root=Path(__file__).resolve().parents[1]/'src/main/resources/assets/starbolt/models'
out=root/'rig'
out.mkdir(exist_ok=True)
for suffix in ('','_overdrive'):
    src=json.loads((root/'item'/('starbolt_crossbow'+suffix+'.json')).read_text())
    parts=src['elements']
    assert len(parts)==65
    groups={'core':[9], 'bolt':[11], 'sled':[64]}
    for side,i in enumerate((18,41)):
        for key,indices in [('root',range(6,10)),('tip',range(10,16)),('line',[16]),('vent',[17]),('rail',[1])]:
            groups[key+str(side)]=[i+k for k in indices]
        for k in range(3):groups['pip'+str(side*3+k)]=[i+18+k]
    groups['frame']=sorted(set(range(65))-set(sum(groups.values(),[])))
    assert sorted(sum(groups.values(),[]))==list(range(65))
    for name,ids in groups.items():
        model=dict(textures=src['textures'],elements=[parts[i] for i in ids])
        if name.startswith('line'):
            # Unit rod along X. Its runtime transform connects the two moving pivots.
            rod=model['elements'][0]
            rod.pop('rotation')
            rod.update({'from':[0,7.925,7.925],'to':[16,8.075,8.075]})
        (out/(name+suffix+'.json')).write_text(json.dumps(model))
