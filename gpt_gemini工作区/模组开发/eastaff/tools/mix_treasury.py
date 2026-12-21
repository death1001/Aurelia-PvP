import numpy as np, subprocess as sp, json,hashlib,pathlib
P=pathlib.Path
# From the eastaff root, run with Python, NumPy, curl and FFmpeg available.
P('run').mkdir(exist_ok=True)
d={166: {'title': 'impactMetal heavy 000', 'formats': ['ogg'], 'download_url_ogg': 'https://raw.githubusercontent.com/Mcamento8/open-game-sfx-index/main/audio/impact-sounds/impactMetal_heavy_000.ogg', 'sha256_ogg': 'e07045693e4a2b3d165c424e3dab4c781d9ff8880a386880ac89a51315d7f831', 'license': 'CC0-1.0'}, 167: {'title': 'impactMetal heavy 001', 'formats': ['ogg'], 'download_url_ogg': 'https://raw.githubusercontent.com/Mcamento8/open-game-sfx-index/main/audio/impact-sounds/impactMetal_heavy_001.ogg', 'sha256_ogg': '83554049f81f4db9209379e103c30bfa63f65c42189a03f300b045c2c82e23ae', 'license': 'CC0-1.0'}, 171: {'title': 'impactMetal light 000', 'formats': ['ogg'], 'download_url_ogg': 'https://raw.githubusercontent.com/Mcamento8/open-game-sfx-index/main/audio/impact-sounds/impactMetal_light_000.ogg', 'sha256_ogg': '33b5e6e37c6e9d54e07bf5a89b12c76e879f40c1ea83cdd82714df1d6f9fec6d', 'license': 'CC0-1.0'}, 1072: {'title': 'magic1', 'formats': ['wav'], 'download_url_wav': 'https://raw.githubusercontent.com/Mcamento8/open-game-sfx-index/main/audio/oga-rpg-pack/RPG%20Sound%20Pack/battle/magic1.wav', 'sha256_wav': 'cadea162f3fe91c27666ab2a0516fa3bf156997d92d4f8145919126bca7b1e8a', 'license': 'CC0-1.0'}, 1073: {'title': 'spell', 'formats': ['wav'], 'download_url_wav': 'https://raw.githubusercontent.com/Mcamento8/open-game-sfx-index/main/audio/oga-rpg-pack/RPG%20Sound%20Pack/battle/spell.wav', 'sha256_wav': '61d79416a7cbb04e1f46618ded72386f82bb6bd9dc170170480d271f4efb3958', 'license': 'CC0-1.0'}, 1074: {'title': 'swing', 'formats': ['wav'], 'download_url_wav': 'https://raw.githubusercontent.com/Mcamento8/open-game-sfx-index/main/audio/oga-rpg-pack/RPG%20Sound%20Pack/battle/swing.wav', 'sha256_wav': 'c7d50b9cb20ccda5aee6c023f4450915594061e36f3f9e78af241ca9fde0f817', 'license': 'CC0-1.0'}, 1076: {'title': 'swing3', 'formats': ['wav'], 'download_url_wav': 'https://raw.githubusercontent.com/Mcamento8/open-game-sfx-index/main/audio/oga-rpg-pack/RPG%20Sound%20Pack/battle/swing3.wav', 'sha256_wav': 'd725421956c9958de6d7a17c4fca299abe583a1800c59eaec358ec2e82d79bae', 'license': 'CC0-1.0'}, 1077: {'title': 'sword unsheathe', 'formats': ['wav'], 'download_url_wav': 'https://raw.githubusercontent.com/Mcamento8/open-game-sfx-index/main/audio/oga-rpg-pack/RPG%20Sound%20Pack/battle/sword-unsheathe.wav', 'sha256_wav': '2cc0518b65d3a11b4f7cf22a5be6700d36fa1e681491dfb71b87ae5bce2296f6', 'license': 'CC0-1.0'}, 1079: {'title': 'sword unsheathe3', 'formats': ['wav'], 'download_url_wav': 'https://raw.githubusercontent.com/Mcamento8/open-game-sfx-index/main/audio/oga-rpg-pack/RPG%20Sound%20Pack/battle/sword-unsheathe3.wav', 'sha256_wav': '4a1a54402789bd08278c332086ed427805dc5d42c3e7c3fce0f30d1e19e20c91', 'license': 'CC0-1.0'}, 1101: {'title': 'metal ringing', 'formats': ['wav'], 'download_url_wav': 'https://raw.githubusercontent.com/Mcamento8/open-game-sfx-index/main/audio/oga-rpg-pack/RPG%20Sound%20Pack/inventory/metal-ringing.wav', 'sha256_wav': '55b1ba32e57070ef150c3fe88e1e04f0a4dc382f47e0bfc77249d1ac62dba517', 'license': 'CC0-1.0'}, 1182: {'title': 'knifeSlice', 'formats': ['ogg'], 'download_url_ogg': 'https://raw.githubusercontent.com/Mcamento8/open-game-sfx-index/main/audio/rpg-audio/knifeSlice.ogg', 'sha256_ogg': '4cd96dc630bed9840c15f1dd2306da2cc56a4da26a5d3f1a03c5a7265ac5e54f', 'license': 'CC0-1.0'}, 1234: {'title': 'lowFrequency explosion 000', 'formats': ['ogg'], 'download_url_ogg': 'https://raw.githubusercontent.com/Mcamento8/open-game-sfx-index/main/audio/sci-fi-sounds/lowFrequency_explosion_000.ogg', 'sha256_ogg': '3cb48d86dab63140cfb9aaeea4d4a6846abaca5831d157d8adbec0490da26343', 'license': 'CC0-1.0'}}
out=P('src/main/resources/assets/eastaff/sounds')
rate=44100
used={}
def clip(i,speed):
 s=d[i];ext=s['formats'][0];p=P('run/'+str(i)+'.'+ext)
 if not p.exists():
  sp.run(['curl','-fsSL',s['download_url_'+ext],'-o',str(p)],check=True)
 assert s['license']=='CC0-1.0' and hashlib.sha256(p.read_bytes()).hexdigest()==s['sha256_'+ext]
 used[i]=s['download_url_'+ext]
 a=np.frombuffer(sp.check_output(['ffmpeg','-v','error','-i',str(p),'-ac','1','-ar','44100','-f','f32le','-']),dtype='<f4')
 a=a-a.mean()
 return np.interp(np.arange(0,len(a),speed),np.arange(len(a)),a)/max(abs(a))
def mix(name,length,level,parts):
 b=np.zeros(round(length*rate))
 for i,start,speed,gain in parts:
  a=clip(i,speed);j=round(start*rate);n=min(len(a),len(b)-j)
  b[j:j+n]+=a[:n]*gain
 b[:120]*=np.linspace(0,1,120)
 n=int(min(.28,length*.21)*rate);b[-n:]*=np.linspace(1,0,n)**2
 b=b*level/max(abs(b))
 sp.run(['ffmpeg','-v','error','-y','-f','f32le','-ar','44100','-ac','1','-i','-','-c:a','libvorbis','-q:a','6',str(out/(name+'.ogg'))],input=b.astype('<f4').tobytes(),check=True)
mix('summon',2.6,.64,[(1073,0,1.22,.55),(1101,.3,.73,.32),(1079,1.17,.7,.39),(1072,1.71,1.08,.48),(1077,2.16,1.3,.56)])
mix('gate',2.42,.79,[(1234,0,.83,.79),(166,.02,.57,.6),(1077,.07,.74,.68),(1101,.23,.55,.34),(1072,.21,.64,.35),(1101,.52,.75,.21)])
for i in range(3):
 mix('flight'+str(i),.48,.44,[(1074,0,.72+i*.12,.65),(1182,.055,1.12+i*.1,.44),(1076,.24,.85,.48)])
 mix('volley'+(str(i) if i else ''),.67,.57,[(166,.01,.78+.11*i,.58),(167,.042,.73+.12*i,.47),(171,.10,1.1-.12*i,.32),(1101,.12,1.39-.1*i,.23),(1079,.02,1.16,.29)])
mix('requiem',2.7,.68,[(1101,0,.57,.65),(1101,.085,.85,.36),(1073,.03,1.23,.38),(1077,.33,.62,.31),(1101,.8,1.14,.23),(1101,1.4,1.43,.16)])
P('SOUND-CREDITS.md').write_text('# Ea 2.0.1 — CC0 1.0\n\nKenney — Impact Sounds, RPG Audio, Sci-Fi Sounds. Artisticdude — RPG Sound Pack.\n\nSource index [Open Game SFX Index](https://github.com/Mcamento8/open-game-sfx-index/blob/main/SOURCES.md). Audio edited, pitched, layered and mixed in mono.\n\n'+'\n'.join('- ['+d[i]['title']+']('+url+')' for i,url in sorted(used.items())),encoding='utf8')
