"""Encode the 20 Hz in-game frame sequence. No fabricated or interpolated frames."""
from pathlib import Path
import json,sys,subprocess,shutil,hashlib
from PIL import Image
base=Path(__file__).resolve().parents[1]
p=base.parents[1]/'gpt_gemini工作区/模组开发/malga'
marks=json.loads((p/'src/main/resources/assets/malga/motion.json').read_bytes())
ff=json.loads((base/'vfx_env.json').read_bytes())['ffmpeg']
dest=p/'previews/motion'
dest.mkdir(exist_ok=True)
zh='横肩待机 战斗呼吸 巡逻 行走 奔跑 警觉 进入战斗 轻击反馈 重击反馈 急停 复位 左转 右转 焚铁横扫·正扫 焚铁横扫·反扫 焚铁横扫·纵砸 缚罪锁链 深渊重锤 地狱行刑 熔炉爆裂 八柱炼狱 灰烬之怒 天坠·炼狱之星 死亡'.split()
assert len(zh)==len(marks)
def encode(group):
    run=base/'.work/malga'/sys.argv[1]/group
    shots=run/'screenshots'
    path=dest/group
    path.mkdir(exist_ok=True)
    for nm in ['front','detail','back','left','right','low']:shutil.copyfile(shots/(nm+'.png'),path/(nm+'.png'))
    log=(run/'client_launch.log').read_text(encoding='utf8',errors='replace')
    assert '[REEL] finished 872' in log and 'Shaders are disabled' in log
    assert '[REEL] 0000_idle_000.png '+group[3:] in log
    (path/'capture.md').write_text('~~~text\n'+'\n'.join(s for s in log.splitlines() if s.startswith(('[REEL]','[MALGA]')) or 'Shaders are disabled' in s or 'GL_INVALID_ENUM' in s)+'\n~~~\n',encoding='utf8')
    files=[]; idx=[]
    for (nm,m),label in zip(marks.items(),zh):
        key=([10,10,9,6,4,15,6,2,3,2,4,6,6,6,7,10,16,16,28,12,32,24,54,60][len(idx)])
        idx.append([label,nm,len(files),m['duration'],m['events'],key])
        for t in range(m['duration']+1):
            img=shots/f'{len(files):04d}_{nm}_{t:03d}.png'
            if t==key or (nm=='inferno_star' and t in (12,25,72,80)):
                shutil.copyfile(img,path/f'{nm}_{t}.png')
            files.append(img)
    (dest/'clips.json').write_text(json.dumps(idx,ensure_ascii=False),encoding='utf8')
    h=hashlib.sha256()
    with subprocess.Popen([ff,'-v','error','-y','-f','image2pipe','-framerate','20','-c:v','png','-i','pipe:0','-an','-c:v','libx264','-threads','4','-preset','fast','-crf','15','-g','10','-pix_fmt','yuv420p','-movflags','+faststart',str(dest/(group+'.mp4'))],stdin=subprocess.PIPE) as proc:
        for img in files:
            data=img.read_bytes()
            assert data.startswith(b'\x89PNG') and data[-8:-4]==b'IEND'
            h.update(data)
            proc.stdin.write(data)
        proc.stdin.close()
        assert proc.wait()==0
    print(group,len(files),h.hexdigest())
for group in sys.argv[2:]:encode(group)

