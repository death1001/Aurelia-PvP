"""Write Blockbench authoring tracks for each baked local transform."""
from motion import *
def identifier(s):return str(uuid.uuid5(uuid.NAMESPACE_URL,'malga/'+s))
path=p/'art/Malga.bbmodel'
bb=json.loads(path.read_bytes())
bb['animations']=[]
for key,clip in json.loads((a/'animations/malga.animation.json').read_bytes())['animations'].items():
    title=key.split('.')[-1]
    track=dict(uuid=identifier(key),name=key,loop='loop' if clip['loop'] else ('hold' if title=='death' else 'once'),
        length=clip['animation_length'],snapping=20,override=False,animators={},markers=[dict(time=t/20,color=2) for t in clips[title][2]])
    for joint,chs in clip['bones'].items():
        anim=dict(name=joint,type='bone',keyframes=[])
        for ch,points in chs.items():
            for time,point in points.items():
                data={k:str(v) for k,v in zip('xyz',point)}
                anim['keyframes'].append(dict(channel=ch,data_points=[data],uuid=identifier('/'.join([key,joint,ch,time])),time=float(time),interpolation='linear',color=-1))
        track['animators'][identifier(joint)]=anim
    bb['animations'].append(track)
path.write_text(json.dumps(bb,separators=(',',':')),encoding='utf8')
print(len(bb['animations']),'clips written to Blockbench project')
