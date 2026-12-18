"""Original *replaceable* runtime art. Rebuild from project root with Python 3, Pillow, ffmpeg."""
import json, math, pathlib, tempfile, wave, struct, subprocess
from PIL import Image, ImageDraw
P=pathlib.Path(__file__).resolve().parents[1]/'src/main/resources/assets/eastaff'
def js(path,data):
    file=P/path; file.parent.mkdir(parents=True,exist_ok=True); file.write_text(json.dumps(data,ensure_ascii=False,indent=2)+'\n',encoding='utf8')
def image(path,size,paint):
    i=Image.new('RGBA',(size,size));d=ImageDraw.Draw(i);paint(d,size);(P/path).parent.mkdir(parents=True,exist_ok=True);i.save(P/path)
def effect(d,s,name):
    c=s/2
    if name in ('gate','warning'):
        if name=='gate':d.ellipse((3,3,61,61),fill=(122,54,19,78))
        for r,w,col in [(30,4 if name=='gate' else 2,'#ffe79d'),(25,2,'#f59d55'),(17,2,'#ffe2a1')]:
            d.ellipse((c-r,c-r,c+r,c+r),outline=col,width=w)
        for j in range(8 if name=='gate' else 4):
            a=j*math.pi/(4 if name=='gate' else 2);v=(math.cos(a),math.sin(a));n=(-v[1],v[0])
            pts=[(c+v[0]*r+n[0]*b,c+v[1]*r+n[1]*b) for r,b in ((18,0),(24,2),(29,0),(24,-2))]
            d.polygon(pts,fill='#ffcd64')
        if name=='warning':d.line([(25,32),(39,32)],fill='white');d.line([(32,25),(32,39)],fill='white')
    elif name=='chain':
        for y in range(0,64,13):d.ellipse((19,y,44,y+16),outline='#ffedb9',width=4)
    elif name=='blade':
        d.polygon([(32,0),(42,16),(36,36),(35,47),(50,48),(50,52),(35,54),(35,61),(32,64),(29,61),(29,54),(14,52),(14,48),(29,47),(26,17)],fill='#fff2bd');d.line([(32,3),(32,46)],fill='white',width=3)
    else:
        d.polygon([(31,0),(40,12),(35,21),(44,33),(34,45),(36,55),(31,63),(26,47),(30,33),(23,23),(29,12)],fill='white')
for k in ['gate','warning','blade','chain','rift']:image('textures/effect/'+k+'.png',64,lambda d,s,k=k:effect(d,s,k))
for k,symbol in [('rift','rift'),('chain','chain'),('crown','gate')]:
    i=Image.new('RGBA',(64,64),'#261b25');d=ImageDraw.Draw(i);effect(d,64,symbol);d.rectangle((0,0,63,63),outline='#9b6b48',width=2);i.resize((32,32),Image.Resampling.LANCZOS).save(P/('textures/gui/'+k+'.png'))
def atlas(d,s):
    for j,col in enumerate(('#16151b','#780f26','#d3a343','#ff6850')):
        d.rectangle((j*8,0,j*8+7,31),fill=col);d.line((j*8+2,0,j*8+2,31),fill=('#45404a','#c12f40','#fbd77b','#ffbd77')[j]);d.line((j*8,16,j*8+7,8),fill=('#63596a','#eb4b43','#ffe1a5','#fff2a0')[j])
image('textures/item/ea_atlas.png',32,atlas)
def box(lo,hi,band,ang=0):
    f={'uv':[band*4+.2,0,band*4+3.8,16],'texture':'#skin'}
    b={'from':lo,'to':hi,'faces':{side:f.copy() for side in ['north','south','west','east','up','down']}}
    if ang:b['rotation']={'origin':[8,(lo[1]+hi[1])/2,8],'axis':'y','angle':ang}
    return b
display={'thirdperson_righthand':{'rotation':[0,92,0],'translation':[0,3,1],'scale':[.81,.81,.81]},'firstperson_righthand':{'rotation':[0,78,-18],'translation':[2,2,0],'scale':[.84,.84,.84]},'gui':{'rotation':[24,34,-38],'translation':[0,-1,0],'scale':[.68,.68,.68]},'ground':{'scale':[.45,.45,.45]},'fixed':{'scale':[.75,.75,.75]}}
for phase in range(3):
    el=[box([7.4,-4,7.4],[8.6,1,8.6],0),box([7,-4.5,7],[9,-3,9],2),box([5.6,1,6.7],[10.4,2.4,9.3],2),box([7.45,2,7.45],[8.55,16.8,8.55],2)]
    for j in range(3):
        y=2.6+4.25*j; angles=[-22.5,0,22.5];a=angles[(j+(phase if j%2==0 else -phase))%3];width=1.8-.16*j
        el+=[box([8-width,y,8-width],[8+width,y+3.8,8+width],0,a),box([8-width-.06,y+.45,7.48],[8+width+.06,y+1.05,8.52],1,a),box([7.52,y+2.36,8-width-.07],[8.48,y+2.95,8+width+.07],3,a)]
    el += [box([7.30,15.25,7.30],[8.70,17.9,8.70],1),box([7.68,17.9,7.68],[8.32,19.0,8.32],2)]
    mod={'parent':'minecraft:item/handheld','textures':{'skin':'eastaff:item/ea_atlas','particle':'#skin','layer0':'#skin'},'elements':el,'display':display,'gui_light':'front'}
    if phase==0:mod['overrides']=[{'predicate':{'eastaff:phase':i*.1},'model':'eastaff:item/ea_phase'+str(i)} for i in [1,2]]
    js('models/item/'+('ea' if phase==0 else 'ea_phase'+str(phase))+'.json',mod)
for loc,val in [('en_us',['Ea · Staff of Severance','Ea: staff skills','Rift','Chains of Heaven','Gate of Babylon','Ea tears the air','Golden chains close','The vault opens','Light blades descend']),('zh_cn',['乖离剑·Ea','乖离剑技能','裂界','天之锁','王之财宝','裂风撕开','金锁收紧','宝库展开','光剑坠落'])]:
    js('lang/'+loc+'.json',dict(zip(['item.eastaff.ea','key.categories.eastaff','key.eastaff.rift','key.eastaff.chain','key.eastaff.crown','subtitles.eastaff.rift','subtitles.eastaff.chain','subtitles.eastaff.gate','subtitles.eastaff.volley'],val)))
sounds={'rift':(155,.35,-62),'chain':(760,.22,80),'gate':(192,.8,112),'volley':(410,.32,-110)}
js('sounds.json',{k:{'subtitle':'subtitles.eastaff.'+k,'sounds':['eastaff:'+k]} for k in sounds})
for key,(hz,dur,shift) in sounds.items():
    with tempfile.TemporaryDirectory() as td:
        f=pathlib.Path(td)/'s.wav'
        with wave.open(str(f),'wb') as w:
            sr=22050;w.setparams((1,2,sr,0,'NONE','not compressed')); samples=bytearray()
            for i in range(round(dur*sr)):
                t=i/sr;e=min(1,t/.012)*(1-t/dur)**2;a=2*math.pi*(hz*t+.5*shift*t*t/dur);v=e*(math.sin(a)+.30*math.sin(a*2.01)+.14*math.sin(a*4.02));samples+=struct.pack('<h',int(9200*v))
            w.writeframes(samples)
        subprocess.run(['ffmpeg','-nostdin','-loglevel','error','-y','-i',str(f),'-c:a','libvorbis','-q:a','3',str(P/('sounds/'+key+'.ogg'))],check=True)
