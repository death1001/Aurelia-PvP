"""Validate the reobfuscated distribution and render resources."""
from pathlib import Path
from zipfile import ZipFile
from io import BytesIO
from PIL import Image
import json
root=Path(__file__).resolve().parents[1]
with ZipFile(root/'build/libs/guandao-1.3.0.jar') as jar:
 assert not jar.testzip()
 assert not any('WorldChecks' in f or f.endswith('.nbt') for f in jar.namelist())
 assert b'm_' in jar.read('pvp/guandao/Magic.class')
 for f in jar.namelist():
  if f.endswith(('.json','.mcmeta')):json.loads(jar.read(f))
 assets='assets/guandao/'
 for name,side in [('item/guandao',64),('item/jade',64),('gui/sweep',20),('gui/rush',20),('gui/dragon',20)]:
  im=Image.open(BytesIO(jar.read(assets+'textures/'+name+'.png')))
  assert im.size==(side,side)
  if name=='item/guandao':
   l,t,r,b=im.getbbox()
   print('sprite bounds',l,t,r,b)
   assert l>0 and t>0 and r<side and b<side
 held=json.loads(jar.read(assets+'models/item/held.json'))
 for part in held['elements']:
  for a,b in zip(part['from'],part['to']):assert -16<=a<b<=32,part
  for face in part['faces'].values():
   assert face['texture']=='#jade' and all(0<=i<=16 for i in face['uv'])
 assert b'MixinConfigs: guandao.mixins.json' in jar.read('META-INF/MANIFEST.MF')
 assert b'm_269530_' in jar.read('pvp/guandao/client/mixin/BladeHook.class')
 for name in ['Ink','Profile','RedHare','BladeEffects','Dragon']:
  assert 'pvp/guandao/client/'+name+'.class' in jar.namelist()
 mask=Image.open(BytesIO(jar.read(assets+'textures/effect/ink.png')))
 assert mask.size==(512,512)
 for n in range(16):
  x=n%4*128;y=n//4*128
  assert mask.crop((x,y,x+128,y+128)).getbbox()
 assert len([f for f in jar.namelist() if 'animations/biped/guandao/' in f and f.endswith('.json')])==6
 print(len(held['elements']),'model elements verified')
 assert len(jar.read('pvp/guandao/client/joints.bin'))==48012
 assert b'CC0' in jar.read('SOUND-CREDITS.md')
 import subprocess as sp,numpy as np
 registry=json.loads(jar.read(assets+'sounds.json'))
 assert len(registry)==20
 for key,event in registry.items():
  assert event['sounds'][0]['name']=='guandao:'+key
  a=jar.read(assets+'sounds/'+key+'.ogg')
  assert a[:4]==b'OggS' and a[a.index(b'vorbis')+10]==1
  b=sp.run(['ffmpeg','-v','error','-i','-','-f','f32le','-'],input=a,stdout=sp.PIPE,check=True)
  x=np.frombuffer(b.stdout,np.float32)
  assert len(x)>12000 and .1<abs(x).max()<1 and np.isfinite(x).all(),key
 print('20 mono OGG files decoded and normalized, rig and credits checked')
