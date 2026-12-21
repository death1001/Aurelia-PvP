from pathlib import Path
import urllib.request as req,concurrent.futures as cf,re,hashlib
out=Path('build/audio')
out.mkdir(exist_ok=True,parents=True)
packs={'impact-sounds':'impactBell_heavy_000 impactMetal_heavy_000 impactMetal_light_000 impactWood_heavy_000 impactMining_000 impactPlate_heavy_000 impactPunch_heavy_000 impactGlass_light_000','rpg-audio':'drawKnife1 knifeSlice cloth2 chop','sci-fi-sounds':'explosionCrunch_000 lowFrequency_explosion_000 forceField_000'}
files={}
def read(url):return req.urlopen(url,timeout=18).read()
def source(name):
 url='https://kenney.nl/assets/'+name
 assert 'publicdomain/zero/1.0/' in read(url).decode()
 for key in packs[name].split():
  files[key]=('Kenney',url,'https://raw.githubusercontent.com/Mcamento8/open-game-sfx-index/34bbe8b525b5ceff3804915ea745532af11f6055/audio/'+name+'/'+key+'.ogg')
def sound(args):
 key,author,id=args
 url=f'https://freesound.org/people/{author}/sounds/{id}/'
 s=read(url).decode()
 assert 'zero/1.0' in s
 files[key]=(author,url,re.findall('https[^" ]{0,90}hq.mp3',s)[0])
def get(key):
 author,page,url=files[key]
 path=out/(key+url[-4:])
 if not path.exists():
  data=read(url)
  assert len(data)>500 and not data.startswith(b'<')
  path.write_bytes(data)
 print(key,path.stat().st_size)
 return f'- [{key}]({url}) · [{author}]({page}) · SHA256 `{hashlib.sha256(path.read_bytes()).hexdigest()}`'
with cf.ThreadPoolExecutor(6) as ex:
 list(ex.map(source,packs))
 list(ex.map(sound,[('whinny','craigsmith',437110),('roar','JoelAudio',85568)]))
 lines=list(ex.map(get,sorted(files)))
Path('SOUND-CREDITS.md').write_text('# 青龙偃月刀 1.3.0 音源\n\n以下素材均在作者页面标明 [CC0 1.0](https://creativecommons.org/publicdomain/zero/1.0/)。Kenney 包取自 Open Game SFX Index 对应版本，Freesound 使用作者页面的 HQ 试听音频。剪辑、变速、分层、合成鼓点与风声、混响和单声道混音见 tools/mix.py。\n\n'+'\n'.join(lines)+'\n',encoding='utf8')
