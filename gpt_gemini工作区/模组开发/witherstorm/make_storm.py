"""Offline synthesis and procedural sprites. Requires NumPy, Pillow and FFmpeg."""
from pathlib import Path
from PIL import Image, ImageDraw, ImageFilter
import numpy as np
import json, subprocess
root=Path(__file__).parent/'src/main/resources/assets/witherstorm'
sounds=root/'sounds'
sounds.mkdir(exist_ok=True)
rate=44100
rng=np.random.default_rng(8841)
events={}
for name,duration in [('awaken',1.55),('vortex',4),('aim',.19),('fire',.42),
                      ('rock',.36),('rend',.3),('collapse',1.18)]:
    files=[]
    for n in range(4 if name=='fire' else 1):
        t=np.arange(round(rate*duration))/rate
        x=t/duration
        def tone(hz):
            return np.sin(np.cumsum(hz+0*t)*2*np.pi/rate)
        def noise(freq):
            samples=rng.normal(size=round(freq*duration)+1)
            samples[-1]=samples[0]
            return np.interp(t*freq,np.arange(len(samples)),samples)
        def sweep(start,end,decay):
            return tone(end+(start-end)*np.exp(-decay*t))
        if name=='awaken':
            growl=58+56*np.exp(-6*t)+6*tone(13)+noise(46)*4
            y=1.4*sweep(214,42,22)*np.exp(-4*t)+sum(tone(growl*k)/k**.65 for k in range(1,10))
            y=(y+.6*noise(1050)+.5*noise(9000)*np.exp(-10*t))*np.exp(-1.8*t)
        if name=='vortex':
            y=(tone(46+2*tone(.75))+.56*tone(92+6*tone(1.5))+.22*tone(139)+.5*noise(280)+.14*noise(3200))*(.78+.18*tone(4)+.14*tone(.5))
        if name=='aim':
            y=(tone(290+1090*x**2)+.32*tone(600+2200*x)+.2*noise(6300))*x**.7
        if name=='fire':
            y=(1.5*sweep(400+40*n,65,38)+.72*sweep(1700+150*n,128,25)+noise(3100)*.65+
               noise(14500)*np.exp(-26*t)+.3*tone(100+noise(70)*35))*np.exp(-9*t)
        if name=='rock':
            y=(1.4*noise(460)+noise(6500)*.8+sweep(139,47,24))*np.exp(-10*t)
        if name=='rend':
            y=(noise(11500)+tone(1200+noise(150)*650)+sweep(620,130,19))*np.exp(-12*t)
        if name=='collapse':
            y=(tone(61+780*t**2)+noise(2200)*.5)*np.exp(-((t-.29)/.16)**2)
            y+=np.where(t>.44,(sweep(3900,41,8)+noise(300)*.8)*np.exp(-5*(t-.44)),0)
        if name!='vortex':
            for delay,amp in [(.053,.22),(.097,.15),(.145,.08)]:
                k=int(delay*rate)
                y[k:]+=y[:-k]*amp
            y*=np.minimum(1,t/.004)*np.minimum(1,(duration-t)/.038)
        y=.8*np.tanh(2*y/np.max(abs(y)))
        key=name+str(n)
        subprocess.run(['ffmpeg','-v','error','-y','-f','f32le','-ar',str(rate),'-ac','1','-i','-',
                        '-c:a','libvorbis','-q:a','5',str(sounds/(key+'.ogg'))],input=y.astype('<f4').tobytes(),check=True)
        files.append('witherstorm:'+key)
    events[name]={'sounds':files}
(root/'sounds.json').write_text(json.dumps(events,indent=2)+'\n')

gui=root/'textures/gui'
gui.mkdir(exist_ok=True)
for i,name in enumerate(['gravity','bomb','storm']):
    im=Image.new('RGBA',(256,256))
    d=ImageDraw.Draw(im)
    def polar(a,r):
        return (128+r*np.cos(a),128+r*np.sin(a))
    for k in range(8):
        a=k*np.pi/4
        d.line([polar(a,114),polar(a+.15,97),polar(a+.47,97),polar(a+.65,114)],'#a158ee',7)
    if i==0:
        for a in np.arange(4)*np.pi/2:
            d.polygon([polar(a-.5,92),polar(a,55),polar(a+.5,92),polar(a,17)],'#f1bfff')
        d.ellipse((109,109,147,147),'white')
    elif i==1:
        d.polygon([(52,121),(68,79),(128,53),(188,79),(204,121),(182,162),(164,162),(164,197),(92,197),(92,162),(74,162)],'#c475ff',outline='#fff0ff',width=8)
        for s in (-1,1):
            d.polygon([(128+s*55,101),(128+s*10,122),(128+s*22,146),(128+s*55,135)],'#290237')
            d.rectangle((128+s*12-4,173,128+s*12+4,201),'#3f0b60')
    else:
        for a in np.arange(6)*np.pi/3:
            d.polygon([polar(a,34),polar(a+.62,98),polar(a+.29,57),polar(a+.8,48)],'#cc66ff')
        d.ellipse((89,89,167,167),'#150724','#ffeaff',10)
        d.polygon([(128,101),(140,128),(128,155),(116,128)],'white')
    Image.alpha_composite(im.filter(ImageFilter.GaussianBlur(12)),im).resize((64,64),Image.Resampling.LANCZOS).save(gui/(name+'.png'))

# Additional atlas cells: opaque singularity, spiral, smooth shock front, glow.
atlas=Image.open(root/'textures/vfx/wither_storm.png').convert('RGBA')
v,u=np.mgrid[-256:256,-256:256]/256
r=np.hypot(u,v)
a=np.arctan2(v,u)
for tile,mask in enumerate([np.clip((.93-r)*48,0,1),
    np.exp(-((r-.7)/.19)**2)*(.51+.31*np.cos(7*a+42*r)+.18*np.sin(13*a+94*r)),
    np.exp(-((r-.90)/.022)**2)+.42*np.exp(-((r-.86)/.08)**2),
    np.maximum(0,1-r)**2],4):
    sprite=Image.new('RGBA',(512,512),'white')
    sprite.putalpha(Image.fromarray(np.uint8(np.clip(mask,0,1)*255)))
    atlas.paste(sprite,((tile%4)*512,512))
atlas.save(root/'textures/vfx/wither_storm.png')
