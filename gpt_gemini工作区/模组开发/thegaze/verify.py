"""Validate the reobfuscated distribution without starting Minecraft."""
import json,zipfile,io
from pathlib import Path
from PIL import Image
base=Path(__file__).resolve().parent
import sys
jar=Path(sys.argv[1]) if len(sys.argv)>1 else base/'build/libs/thegaze-1.2.0.jar'
with zipfile.ZipFile(jar) as z:
    assert z.testzip() is None
    for f in (base/'src/main/resources').rglob('*'):
        if f.is_file():
            key=f.relative_to(base/'src/main/resources').as_posix()
            assert z.read(key)==f.read_bytes(),key
            if f.suffix in ('.json','.mcmeta'):json.loads(z.read(key))
    for name in ['Gaze','Gaze$Staff','Gaze$Strike','GazeSkills','S2CGazeEclipsePacket','PressurePacket','FearJudgment','Client','Sky','ShaderPackSky']:
        code=z.read('abyss/'+name+'.class')
        assert int.from_bytes(code[6:8],'big')==61
        if name not in ['Client','Sky','ShaderPackSky']:
            for forbidden in (b'minecraft/client/',b'minecraftforge/client/',b'abyss/Client',b'abyss/Sky',b'com/mojang/blaze3d'):
                assert forbidden not in code,(name,forbidden)
    prefix='assets/thegaze/'
    for key,n in {'item/gaze_staff_icon':32,'item/gaze_staff_3d':64,'fx/gaze_eye_iris':256,
                  'fx/gaze_eyelid':256,'fx/gaze_halo':256,'fx/gaze_pupil':256,'fx/trail':64,'gui/skill_z':32,'gui/skill_x':32,'gui/skill_c':32,'fx/edict_ring':256}.items():
        im=Image.open(io.BytesIO(z.read(prefix+'textures/'+key+'.png')))
        assert im.size==(n,n)
        im.verify()
    read=lambda p:json.loads(z.read(prefix+p+'.json'))
    item=read('models/item/gaze_staff')
    assert item['loader']=='forge:separate_transforms'
    assert set(item['perspectives'])=={'gui','ground','fixed'}
    held=read('models/'+item['base']['parent'].split(':')[1])
    for part in held['elements']:
        assert all(-16<=a<b<=32 for a,b in zip(part['from'],part['to']))
        assert part.get('rotation',{}).get('angle',0) in [-45,-22.5,0,22.5,45]
    for key in [held['textures']['staff'],item['textures']['particle']]:
        assert prefix+'textures/'+key.split(':')[1]+'.png' in z.namelist()
    assert prefix+read('item_skins/gaze_staff')['trail']['texture_path'].split(':')[1] in z.namelist()
    assert json.loads(z.read('data/thegaze/capabilities/weapons/gaze_staff.json'))['type']=='epicfight:spear'
    assert set(read('lang/zh_cn'))==set(read('lang/en_us'))
    print('PASS: Java 17, common class references, packaged resources, textures, models, languages and Epic Fight data.')
