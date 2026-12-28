"""Final archive check, including decoded video frame counts."""
import json,hashlib,subprocess,uuid
from pathlib import Path
base=Path(__file__).resolve().parents[1]
p=base.parents[1]/'gpt_gemini工作区/模组开发/malga'
a=p/'src/main/resources/assets/malga'
ff=json.loads((base/'vfx_env.json').read_bytes())['ffmpeg']
dest=p/'previews/motion'
clips=json.loads((dest/'clips.json').read_bytes())
bb=json.loads((p/'art/Malga.bbmodel').read_bytes())
runtime=json.loads((a/'animations/malga.animation.json').read_bytes())['animations']
assert len(clips)==len(runtime)==len(bb['animations'])==24
frames=0
guide=['|动作|资源名|Blender 帧|视频起始秒|时长 t|事件 t|','|---|---|---:|---:|---:|---|']
for (title,nm,start,T,ev,k),clip in zip(clips,bb['animations']):
    assert start==frames and clip['name']=='animation.malga.'+nm and round(clip['length']*20)==T
    guide.append(f"|{title}|{nm}|{start+1}–{start+T+1}|{start/20:.2f}|{T}|{', '.join(map(str,ev)) or '—'}|")
    frames+=T+1
    channels=runtime[clip['name']]['bones']
    assert len(channels)==len(clip['animators'])
    for uid,track in clip['animators'].items():
        assert uid==str(uuid.uuid5(uuid.NAMESPACE_URL,'malga/'+track['name']))
        data=channels[track['name']]
        assert len(track['keyframes'])==sum(len(samples) for samples in data.values())
        for key in track['keyframes']:
            assert data[key['channel']][str(key['time'])]==[float(key['data_points'][0][axis]) for axis in 'xyz']
assert frames==872
(p/'docs/动画事件表.md').write_text('# 动作索引与事件表\n\n每段含首尾两个姿势。事件为动作设计标记，尚未执行伤害。\n\n'+'\n'.join(guide)+'\n',encoding='utf8')
for group in ('g1_fancy','g2_fabulous'):
    video=dest/(group+'.mp4')
    out=subprocess.check_output([ff,'-v','error','-xerror','-i',str(video),'-progress','pipe:1','-f','null','-'],text=True)
    assert int(out.split('frame=')[-1].splitlines()[0])==frames
    for title,nm,start,T,ev,k in clips:
        assert (dest/group/(nm+'_'+str(k)+'.png')).is_file()
    assert len(list((dest/group).glob('*.png')))==34
    print(group,frames,video.stat().st_size)
files=[x for folder in ['art','src/main/resources','previews','build/libs','src/showcase'] for x in (p/folder).rglob('*') if x.is_file()]
(p/'docs/sha256-motion.json').write_text(json.dumps({x.relative_to(p).as_posix():hashlib.sha256(x.read_bytes()).hexdigest() for x in files},indent=2))
print('verified',len(files),'files')
