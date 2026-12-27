#!/usr/bin/env python3
# Rebuild only custom non-musical sound effects. Requires numpy plus ffmpeg/ffprobe.
import csv, hashlib, json, math, pathlib, shutil, subprocess, sys
import numpy as np
ROOT=pathlib.Path(__file__).resolve().parents[1]
RAW=ROOT/'sound_source'/'raw'
OUT=ROOT/'src'/'main'/'resources'/'assets'/'eclipseking'/'sounds'
DOC=ROOT/'sound_source'
OUT.mkdir(parents=True,exist_ok=True)
RATE=48000
def sha(path): return hashlib.sha256(path.read_bytes()).hexdigest()
def ff(*args): return subprocess.check_output(['ffmpeg','-hide_banner','-loglevel','error',*map(str,args)])
def decode(path): return np.frombuffer(ff('-i',path,'-ar',RATE,'-ac',1,'-f','f32le','-'),dtype=np.float32).astype(np.float64)
cache={}
def normalized(x):
    mx=np.max(np.abs(x))
    return x/mx if mx>1e-9 else x
def noise(n,rng,lo,hi):
    w=rng.standard_normal(n)
    fr=np.fft.rfftfreq(n,1/RATE)
    f=np.maximum(fr,1)
    mask=(f/np.sqrt(f*f+lo*lo))**3*(hi/np.sqrt(f*f+hi*hi))**4
    return normalized(np.fft.irfft(np.fft.rfft(w)*mask,n=n))
def env(t,attack,decay):
    return (1-np.exp(-t/max(.0006,attack)))*np.exp(-t/max(.005,decay))
def chirp(t,f0,f1):
    return 2*np.pi*(f0*t+(f1-f0)*t*t/(2*max(t[-1],1e-5)))
# Source key = pack / official filename, and only used source files copied into sound_source/raw.
I='impact-sounds/'; R='rpg-audio/'; S='sci-fi-sounds/'
def mk(pack,stem,index): return f'{pack}{stem}_{index:03d}.ogg'
def imp(stem,i=0): return mk(I,stem,i)
def sci(stem,i=0): return mk(S,stem,i)
def rpg(name): return R+name+'.ogg'
# Event: name, length seconds, master dBFS peak, sound-design profile, (source, gain weight, playback ratio, offset sec, HPF, LPF)...
# The playback ratio is a pitch/time change with linear interpolation. No recognizable musical material.
def layer(key,gain=1,ratio=1,delay=0,hp=80,lp=6500):return (key,gain,ratio,delay,hp,lp)
def row(name,sec,peak,profile,*layers):return (name,sec,peak,profile,layers)
events=[
row('sweep_windup',.22,-10,'air',layer(rpg('drawKnife1'),.85,.85,0,180,8500),layer(sci('thrusterFire',1),.48,1.4,.03,110,4300)),
row('rise_windup',.31,-10,'air_up',layer(rpg('drawKnife2'),.75,1.00),layer(sci('spaceEngineSmall',2),.42,1.42,.02,170,6500)),
row('slam_windup',.6,-8,'rumble_up',layer(rpg('metalLatch'),.52,.72),layer(sci('spaceEngineLow',1),.65,.85,.1,50,3600)),
row('ward_raise',.24,-9,'shield',layer(imp('impactPlate_medium',1),.72,.85),layer(sci('forceField',0),.70,1.15,0,100,6400)),
row('counter_windup',.20,-9,'air_up',layer(rpg('drawKnife3'),.68,1.35),layer(sci('forceField',2),.5,1.4,0,140,5500)),
row('sweep_release',.29,-6,'slash',layer(rpg('knifeSlice'),.95,.80),layer(sci('thrusterFire',2),.55,1.32,0,130,7200)),
row('rise_release',.33,-6,'slash_up',layer(rpg('knifeSlice2'),.88,.91),layer(sci('thrusterFire',3),.61,1.25,0,170,7400)),
row('slam_impact',.62,-4,'boom',layer(imp('impactPlate_heavy',0),.75,.75),layer(sci('explosionCrunch',2),.75,.78,.028),layer(sci('lowFrequency_explosion',0),.42,.95,0,45,1200)),
row('slam_aftershock',.25,-11,'thud',layer(imp('impactPunch_heavy',1),.70,.79),layer(sci('lowFrequency_explosion',1),.42,1.24,0,55,1700)),
row('counter_impact',.39,-5,'shield',layer(imp('impactMetal_heavy',2),.88,.94),layer(sci('forceField',3),.70,.92,.03,140,5000)),
row('melee_contact',.17,-10,'thud',layer(imp('impactPunch_medium',1),.72,.86),layer(imp('impactMetal_light',3),.42,1.1,.012)),
row('ward_perfect',.27,-6,'crystal',layer(imp('impactBell_heavy',3),.8,1.22),layer(imp('impactPlate_light',1),.44,1.29,0,160,10000)),
row('ward_block',.19,-11,'shield',layer(imp('impactPlate_heavy',2),.82,1.08),layer(imp('impactPunch_medium',3),.41,.91,.005)),
row('ward_break',.54,-6,'shatter',layer(imp('impactGlass_heavy',0),.96,.77),layer(imp('impactMetal_medium',3),.59,.8,.024),layer(sci('explosionCrunch',4),.28,1.13,.02)),
row('ward_release',.23,-12,'air',layer(sci('forceField',4),.81,1.7),layer(rpg('metalClick'),.25,.78,.06)),
row('stomp_charge',.43,-7,'roar_up',layer(sci('spaceEngineLarge',1),.77,.74,0,75,1800),layer(sci('thrusterFire',0),.53,.9,.07,140,5100)),
row('stomp_ring_inner',.15,-9,'thud',layer(imp('impactPunch_heavy',0),.7,.78),layer(sci('explosionCrunch',0),.38,1.23,0,80,4600)),
row('stomp_ring_mid',.15,-11,'boom',layer(imp('impactPlate_heavy',4),.67,.87),layer(sci('lowFrequency_explosion',1),.47,.95,0,60,1800)),
row('stomp_ring_outer',.16,-9,'boom',layer(sci('explosionCrunch',3),.78,.75),layer(imp('impactMining',2),.36,.78,.028,100,4300)),
row('charge_windup',.49,-9,'roar_up',layer(sci('spaceEngineLow',3),.68,.8),layer(rpg('metalLatch'),.5,.72,.12)),
row('charge_launch',.62,-6,'roar',layer(sci('thrusterFire',4),.85,.90,0,85,6000),layer(sci('spaceEngineLarge',0),.70,.84,.02,48,2200)),
row('charge_impact',.58,-5,'boom',layer(imp('impactPunch_heavy',2),.68,.72),layer(sci('explosionCrunch',1),.72,.82,.03),layer(imp('impactPlate_heavy',1),.44,.84,.08)),
row('spear_charge',.95,-12,'air_up',layer(sci('forceField',1),.74,.67,0,120,3800),layer(imp('impactBell_heavy',0),.48,.79,.06,100,6000)),
row('spear_lock',.22,-10,'crystal',layer(imp('impactBell_heavy',2),.82,1.32),layer(rpg('metalClick'),.36,1.16,.015)),
row('spear_impact',.16,-13,'slash',layer(imp('impactMetal_medium',2),.76,.96),layer(sci('laserLarge',3),.40,1.42,.002,180,4300)),
row('vortex_charge',.66,-9,'rumble_up',layer(sci('spaceEngineLow',4),.84,.69,0,40,2300),layer(sci('forceField',0),.31,.75,.13,90,3000)),
row('vortex_pull',.45,-12,'suction',layer(sci('spaceEngineLarge',3),.70,.75,0,65,2100),layer(sci('thrusterFire',3),.36,.85,0,100,3300)),
row('vortex_cancel',.22,-14,'air',layer(sci('forceField',2),.8,1.43),layer(rpg('metalClick'),.21,.76,.08)),
row('vortex_burst',.72,-5,'boom',layer(sci('lowFrequency_explosion',0),.76,.67,0,40,2000),layer(sci('explosionCrunch',4),.57,.74,.027),layer(imp('impactPlate_heavy',3),.39,.69,.085)),
row('domain_declare',1.05,-9,'bell',layer(imp('impactBell_heavy',1),.97,.66,0,110,5400),layer(sci('forceField',2),.28,.70,.08,110,2900)),
row('domain_open',.74,-8,'shield',layer(sci('forceField',4),.80,.70,0,75,3800),layer(imp('impactBell_heavy',4),.46,.84,.105)),
row('domain_pulse',.30,-15,'thud',layer(sci('lowFrequency_explosion',1),.69,1.30,0,65,1250),layer(imp('impactMetal_light',0),.32,1.22,0,220,6400)),
row('domain_close',.54,-11,'suction',layer(sci('spaceEngineLow',2),.80,.94,0,70,2300),layer(imp('impactGlass_medium',2),.35,.61,.06,180,5200)),
row('totality_start',.86,-7,'bell',layer(imp('impactBell_heavy',0),.75,.58),layer(sci('spaceEngineLow',1),.63,.69,.08,40,1900)),
row('totality_rise',.85,-10,'air_up',layer(sci('thrusterFire',1),.7,.8),layer(sci('spaceEngineLarge',4),.73,.74,.055,55,2600)),
row('totality_charge',.58,-13,'rumble_up',layer(sci('spaceEngineLow',0),.77,.70,0,40,1900),layer(sci('forceField',3),.36,.76,.045,90,3500)),
row('totality_pillar',.12,-14,'boom',layer(sci('explosionCrunch',2),.55,1.04),layer(imp('impactMetal_medium',0),.65,.86,0,120,4500)),
row('totality_impact',1.12,-3.5,'final',layer(sci('lowFrequency_explosion',0),.86,.61,0,45,2700),layer(sci('explosionCrunch',3),.67,.57,.03,85,6000),layer(imp('impactPlate_heavy',2),.32,.64,.13),layer(imp('impactBell_heavy',3),.20,.71,.17)),
row('totality_landing',.40,-10,'thud',layer(imp('impactPunch_heavy',4),.76,.7),layer(imp('impactPlate_heavy',0),.40,.76,.02),layer(sci('lowFrequency_explosion',1),.30,.95)),
row('crown_ritual',1.65,-10,'bell',layer(imp('impactBell_heavy',2),.85,.67,0,100,5400),layer(sci('forceField',1),.55,.61,.105,85,3200)),
row('crown_cancel',.35,-12,'suction',layer(sci('forceField',3),.71,1.42),layer(imp('impactGlass_light',0),.35,.72,.08)),
row('crown_commit',.78,-7,'crystal',layer(imp('impactBell_heavy',4),.86,.77),layer(sci('forceField',4),.50,.81,.06),layer(imp('impactPlate_medium',1),.30,.63,.09)),
row('king_death',1.25,-7,'final',layer(sci('lowFrequency_explosion',1),.7,.66),layer(imp('impactGlass_heavy',4),.54,.71,.05),layer(imp('impactBell_heavy',1),.35,.58,.09)),
row('phase_two',.72,-8,'roar_up',layer(sci('spaceEngineLarge',2),.76,.68,0,60,3400),layer(imp('impactBell_heavy',0),.40,.74,.12)),
row('phase_three',.95,-6,'roar',layer(sci('spaceEngineLarge',4),.78,.62,0,50,3300),layer(sci('explosionCrunch',0),.43,.7,.065),layer(imp('impactBell_heavy',3),.40,.64,.13)),
row('armor_break',.50,-7,'shatter',layer(imp('impactGlass_heavy',3),.84,.81),layer(imp('impactMetal_heavy',3),.50,.76,.021)),
row('armor_recover',.47,-12,'shield',layer(sci('forceField',1),.7,.94),layer(imp('impactPlate_light',3),.45,1.08,.06)),
row('king_victory',1.30,-9,'bell',layer(imp('impactBell_heavy',0),.84,.59),layer(sci('forceField',2),.30,.75,.18)),
row('hunter_victory',1.18,-9,'bell',layer(imp('impactBell_heavy',2),.88,.92),layer(imp('impactGlass_light',3),.30,.73,.12))
]
def shape(kind,n,rng):
    t=np.arange(n)/RATE; sec=n/RATE
    if kind in ('air','air_up','slash','slash_up','suction'):
        ramp=(np.sin(np.pi*np.clip(t/sec,0,1)))**(0.7 if 'slash' in kind else 1.3)
        fade=np.exp(-t/(.29 if 'slash' in kind else .42))
        lo,hi=(100,3500) if kind=='suction' else (200,7400)
        whoosh=noise(n,rng,lo,hi)
        fs=(710,1500) if 'up' in kind else (1100,130)
        return (whoosh*.25+np.sin(chirp(t,*fs))*.035)*ramp*fade
    if kind in ('thud','boom','final'):
        env1=env(t,.001,sec*.30); bass=np.sin(chirp(t,118 if kind=='thud' else 82,45 if kind=='final' else 60))*env1
        gravel=noise(n,rng,190,3100)*env(t,.001,sec*.11)
        ring=noise(n,rng,70,650)*env(t,.007,sec*.31)
        return bass*.35+gravel*.20+ring*.14
    if kind in ('bell','crystal','shield'):
        ring=np.zeros(n)
        # One non-pitched metallic transient with inharmonic partials, not melody.
        for f,g in [(367,.09),(611,.055),(1009,.04),(1631,.025),(2603,.014)]:
            ring+=np.sin(2*np.pi*f*t+rng.uniform(0,.3))*env(t,.001,sec*.30)*g
        return ring+noise(n,rng,500,5600)*env(t,.001,.065)*.13
    if kind=='shatter':
        return noise(n,rng,650,9100)*env(t,.001,sec*.15)*.22 + noise(n,rng,1500,8800)*env(t,.04,.045)*.06
    if kind in ('roar','roar_up','rumble_up'):
        sig=noise(n,rng,45,820)
        low=np.sin(chirp(t,49,100 if 'up' in kind else 41))
        swell=(np.sin(np.pi*np.clip(t/sec,0,1)))**.6
        return (sig*.43+low*.17)*(0.77+.23*np.sin(2*np.pi*23*t))*swell
    raise ValueError(kind)
def load_src(key):
    if key not in cache:
        path=RAW/key
        if not path.exists(): raise FileNotFoundError(path)
        cache[key]=decode(path)
    return cache[key]
def make(event):
    name,sec,peak,profile,layers=event;n=round(sec*RATE)
    seed=int(hashlib.sha256(name.encode()).hexdigest()[:16],16)
    rng=np.random.default_rng(seed); y=shape(profile,n,rng)
    for key,gain,ratio,delay,hp,lp in layers:
        x=load_src(key); pos=np.arange(0,len(x)-1,ratio)
        x=np.interp(pos,np.arange(len(x)),x)
        fr=np.maximum(np.fft.rfftfreq(len(x),1/RATE),1)
        h=(fr/np.sqrt(fr*fr+hp*hp))**2*(lp/np.sqrt(fr*fr+lp*lp))**4
        x=np.fft.irfft(np.fft.rfft(x)*h,n=len(x))
        x=normalized(x)*gain
        start=int(delay*RATE); take=min(n-start,len(x))
        x=x[:take].copy()
        fi=min(int(.004*RATE),take);fo=min(int(.02*RATE),take)
        x[:fi]*=np.linspace(0,1,fi);x[-fo:]*=np.linspace(1,0,fo)
        y[start:start+take]+=x
    # Keep headroom even after decoded lossy encoding; retain crest and transients.
    y=np.tanh(y*.78)
    y=normalized(y)*10**(peak/20)
    fi=min(n//3,int(.004*RATE));fo=min(n//3,round(.028*RATE))
    y[:fi]*=np.linspace(0,1,fi);y[-fo:]*=np.linspace(1,0,fo)
    path=OUT/(name+'.ogg')
    subprocess.run(['ffmpeg','-hide_banner','-loglevel','error','-y','-f','f32le','-ar',str(RATE),'-ac','1','-i','-','-c:a','libvorbis','-q:a','5',str(path)],input=y.astype('<f4').tobytes(),check=True)
    probe=json.loads(subprocess.check_output(['ffprobe','-v','error','-show_streams','-show_format','-of','json',str(path)]))
    stream=probe['streams'][0];z=decode(path)
    db=20*np.log10(max(np.max(np.abs(z)),1e-12));rms=20*np.log10(max(np.sqrt(np.mean(z*z)),1e-12));duration=float(probe['format']['duration'])
    assert stream['codec_name']=='vorbis' and stream['channels']==1 and stream['sample_rate']==str(RATE)
    assert abs(duration-sec)<.015 and db < -.5 and rms > -46
    return [name,f'{duration:.3f}',f'{db:.2f}',f'{rms:.2f}',path.stat().st_size,sha(path),profile,'; '.join(f'{key}|gain={g}|rate={r}|offset={d}|HP={hp}|LP={lp}' for key,g,r,d,hp,lp in layers)]
def preview():
    seq=[('00:00','sweep_windup',0),('00:00.30','sweep_release',.30),('00:01.0','ward_raise',1),('00:01.35','ward_perfect',1.35),('00:02.2','stomp_charge',2.2),('00:02.66','stomp_ring_inner',2.66),('00:02.81','stomp_ring_mid',2.81),('00:02.99','stomp_ring_outer',2.99),('00:04.0','charge_windup',4),('00:04.51','charge_launch',4.51),('00:05.13','charge_impact',5.13),('00:06.2','spear_lock',6.2),('00:06.55','spear_impact',6.55),('00:06.75','spear_impact',6.75),('00:06.95','spear_impact',6.95),('00:07.9','vortex_charge',7.9),('00:08.6','vortex_pull',8.6),('00:09.06','vortex_burst',9.06),('00:10.16','domain_declare',10.16),('00:11.5','totality_start',11.5),('00:12.45','totality_rise',12.45),('00:13.35','totality_pillar',13.35),('00:13.55','totality_pillar',13.55),('00:14.68','totality_impact',14.68),('00:15.95','totality_landing',15.95)]
    p=np.zeros(int(16.9*RATE))
    for _,name,start in seq:
        q=decode(OUT/(name+'.ogg'));i=round(start*RATE);p[i:i+len(q)]+=q
    p=np.tanh(p*.9);p=normalized(p)*.83
    subprocess.run(['ffmpeg','-hide_banner','-loglevel','error','-y','-f','f32le','-ar',str(RATE),'-ac','1','-i','-','-c:a','libvorbis','-q:a','5',str(DOC/'skill_sfx_preview.ogg')],input=p.astype('<f4').tobytes(),check=True)
    (DOC/'试听时间表.md').write_text('# 十一式音效试听（16.9 秒，非音乐）\n\n'+ '\n'.join(f'- {stamp}：{event}' for stamp,event,_ in seq),encoding='utf8')
if __name__=='__main__':
    if '--seed-sources' in sys.argv:
        donor=pathlib.Path(sys.argv[sys.argv.index('--seed-sources')+1])
        selected=sorted({x[0] for ev in events for x in ev[4]})
        for key in selected:
            pack,name=key.split('/')
            hits=list((donor/'assets'/'kenney'/pack).rglob(name));assert len(hits)==1,(key,hits)
            target=RAW/key;target.parent.mkdir(parents=True,exist_ok=True);shutil.copyfile(hits[0],target)
        lic=DOC/'licenses';lic.mkdir(parents=True,exist_ok=True)
        for file in (donor/'LICENSES').glob('*.txt'):shutil.copyfile(file,lic/file.name)
    print(f'Producing {len(events)} individual effects',flush=True)
    results=[make(e) for e in events]
    assert len({x[5] for x in results})==len(events)
    with (DOC/'effect_provenance.csv').open('w',encoding='utf-8-sig',newline='') as f:
        w=csv.writer(f);w.writerow(['event','seconds','decoded_peak_dBFS','decoded_rms_dBFS','size','SHA256','original_synthetic_layer','source_layers_and_processing']);w.writerows(results)
    with (DOC/'raw_sha256.csv').open('w',encoding='utf-8-sig',newline='') as f:
        w=csv.writer(f);w.writerow(['pack_and_original_filename','SHA256','license']);w.writerows((p.relative_to(RAW).as_posix(),sha(p),'CC0-1.0') for p in sorted(RAW.rglob('*.ogg')))
    preview()
    print(f'PASS {len(results)} OGG Vorbis, unique SHA-256, 48 kHz mono, peak {max(float(x[2]) for x in results):.2f} dBFS; {len(list(RAW.rglob("*.ogg")))} source clips; {sum(int(x[4]) for x in results)} bytes',flush=True)


