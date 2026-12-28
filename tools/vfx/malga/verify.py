"""Check static hand/hammer placement, resource references and exported masters."""
import json, hashlib, math, base64, struct, zipfile
from pathlib import Path
from PIL import Image
root=Path(__file__).resolve().parents[3]
p=root/'gpt_gemini工作区/模组开发/malga'
a=p/'src/main/resources/assets/malga'
geo=json.loads((a/'geo/malga.geo.json').read_bytes())['minecraft:geometry'][0]
anim=json.loads((a/'animations/malga.animation.json').read_bytes())['animations']
bb=json.loads((p/'art/Malga.bbmodel').read_bytes())
bones={b['name']:b for b in geo['bones']}
assert len(bones)==len(geo['bones'])
assert set('root pelvis spine_lower spine_upper chest head hammer tabard furnace_core hammer_head'.split())<=bones.keys()
for side in 'LR':
    for part in 'upper_arm upper_forearm upper_hand lower_arm lower_forearm lower_hand thigh shin foot chain grip'.split():
        assert part+'_'+side in bones
for clip in anim.values():assert clip['bones'].keys()<=bones.keys()
cubes=[]
bottom=math.inf
top=-math.inf
for name,b in bones.items():
    parent=name
    visited=set()
    while parent:
        assert parent not in visited
        visited.add(parent)
        parent=bones[parent].get('parent')
    assert 'root' in visited
    assert len(b['pivot'])==3 and all(math.isfinite(v) for v in b['pivot'])
    for c in b['cubes']:
        cubes.append(c)
        assert all(t>0 for t in c['size'])
        assert len(c['uv'])==6
        for uv in c['uv'].values():assert all(0<=u<u+l<=512 for u,l in zip(uv['uv'],uv['uv_size']))
        assert all(abs(o+s/2-q)<.0001 for o,s,q in zip(c['origin'],c['size'],c['pivot']))
        ang=math.radians(c['rotation'][2])
        r=(abs(math.sin(ang))*c['size'][0]+abs(math.cos(ang))*c['size'][1])/2
        bottom=min(bottom,c['pivot'][1]-r)
        top=max(top,c['pivot'][1]+r)
assert abs(bottom)<.001 and abs(top/16-5.5)<.05
shaft=bones['hammer']['cubes'][0]
for s in 'LR':
    g=bones['grip_'+s]['pivot']
    assert g[1:]==shaft['pivot'][1:] and abs(g[0]-shaft['pivot'][0])<shaft['size'][0]/2
    fingers=[c for c in bones['upper_hand_'+s]['cubes'] if c['size'][0]==1.55]
    assert len(fingers)==4 and abs(sum(c['pivot'][0] for c in fingers)/4-g[0])/16<.05
    assert abs(min(c['origin'][1] for c in bones['foot_'+s]['cubes']))<.001
assert len(cubes)==len(bb['elements'])
seen=[]
def visit(node):
    if isinstance(node,str):seen.append(node)
    else:
        assert node['name'] in bones
        for ch in node['children']:visit(ch)
visit(bb['outliner'][0])
assert len(set(seen))==len(seen)==len(cubes)
assert set(seen)=={item['uuid'] for item in bb['elements']}
assert base64.b64decode(bb['textures'][0]['source'].split(',')[1])==(a/'textures/entity/malga.png').read_bytes()
for im in (a/'textures/entity').glob('*.png'):
    with Image.open(im) as src:
        assert src.size==(512,512) and src.mode=='RGBA'
        if 'glow' in im.name:assert src.getextrema()[-1]==(0,255)
        src.load()
glb=(p/'art/Malga.glb').read_bytes()
magic,version,sz,jlen=struct.unpack('<4sIII',glb[:16])
assert magic==b'glTF' and version==2 and len(glb)==sz
scene=json.loads(glb[20:20+jlen])
assert len(scene['meshes'])==len(cubes) and len(scene['images'])>=2
assert bones.keys()<={node['name'] for node in scene['nodes']}
with zipfile.ZipFile(p/'build/libs/malga-0.1.0-showcase.jar') as jar:
    for f in a.rglob('*'):
        if f.is_file():assert jar.read(f.relative_to(a.parents[1]).as_posix())==f.read_bytes()
print('PASS static | groups',len(bones),'| cubes',len(cubes),'| height',round(top/16,4),'| floor',bottom,'| GLB meshes',len(scene['meshes']))
print('Playback, IK, motion collision, performance and multiplayer excluded.')

