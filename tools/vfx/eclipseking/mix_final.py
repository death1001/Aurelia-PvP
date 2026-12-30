"""Rebuild skill cues from the unmodified local 1.0.6 archive. Run from module root."""
import numpy as np, csv,hashlib,zipfile,json,subprocess
from pathlib import Path
v=Path(__file__).resolve().parents[1]
ff=json.loads((v/'vfx_env.json').read_text('utf-8-sig'))['ffmpeg']
root=v.parents[1]
base=next(root/p/'eclipseking-1.0.6.jar' for p in ['mods','backups/eclipseking-solarV'] if (root/p/'eclipseking-1.0.6.jar').exists())
assert hashlib.sha256(base.read_bytes()).hexdigest()=='17c29613795089b0b8ce936bb0a085592e704d2675c7a6680b579b13db41bdcf'
out=v/'.work/eclipseking/solarV'
out.mkdir(exist_ok=True,parents=True)
rate=48000
def run(data,*args):
 return subprocess.run([ff,'-v','error',*args,'pipe:1'],input=data,stdout=subprocess.PIPE,check=True).stdout
def decode(b):
 return np.frombuffer(run(b,'-i','pipe:0','-ar',str(rate),'-ac','1','-f','f32le'),'<f4').astype(float)
def peak(x):return np.max(np.abs(x))
def db(x):return 20*np.log10(max(x,1e-9))
def rms(x):return np.sqrt(np.mean(x*x))
def onset(x):return int(np.flatnonzero(abs(x)>peak(x)*.045)[0])
caps=dict(domain_declare=.55,charge_launch=.29,stomp_ring_inner=.139,stomp_ring_mid=.139,stomp_ring_outer=.138,
          domain_open=.58,totality_impact=1.01,vortex_pull=.32,totality_start=.66,totality_rise=.79)
targets=dict(totality_impact=-16,domain_open=-27,stomp_ring_inner=-19,stomp_ring_mid=-20,stomp_ring_outer=-21,
             totality_pillar=-22,spear_impact=-19,domain_pulse=-24,charge_launch=-22,vortex_cancel=-23,
             ward_perfect=-17,melee_contact=-19,charge_impact=-17,vortex_burst=-17,domain_declare=-21)
mix={}
with zipfile.ZipFile(base) as z,(out/'mix.csv').open('w',newline='') as f:
 w=csv.writer(f);w.writerow('cue old_ms ms trim_samples old_rms_dbfs rms_dbfs peak_dbfs onset_ms'.split())
 for file in sorted(z.namelist()):
  if not file.endswith('.ogg'):continue
  n=Path(file).stem
  if n.startswith(('armor','king','hunter','crown','phase')):continue
  a=decode(z.read(file))
  trim=min(1920,max(0,onset(a)-144))
  b=a[trim:trim+int(rate*caps.get(n,3))].copy()
  # Separate transient and body with a short envelope. Keep original layer offsets.
  t=np.arange(len(b))/rate
  b*=np.minimum(t/.001,1)*np.minimum((len(b)/rate-t)/min(.065,len(b)/rate*.22),1)**1.5
  b*=1+(.30 if n.endswith(('impact','contact','burst')) else .10)*np.exp(-t/.033)
  b*=min(10**(targets.get(n,-21)/20)/rms(b),.61/peak(b))
  ogg=run(b.astype('<f4').tobytes(),'-f','f32le','-ar',str(rate),'-ac','1','-i','pipe:0','-c:a','libvorbis','-q:a','6','-fflags','+bitexact','-f','ogg')
  x=decode(ogg)
  assert np.isfinite(x).all() and .015<peak(x)<.8 and onset(x)<.05*rate,n
  w.writerow([n,*[round(i,3) for i in [len(a)/48,len(x)/48,trim,db(rms(a)),db(rms(x)),db(peak(x)),onset(x)/48]]])
  mix[n]=x
  (Path('src/main/resources')/file).write_bytes(ogg)
x=mix['totality_impact'].copy()
x[:len(mix['domain_open'])]+=.48*mix['domain_open']
print(len(mix),'cues, simultaneous R peak dBFS',db(peak(x)))
assert peak(x)<.9

# B: finite unpitched breath, no baked-in burst. Overlap two filtered source beds.
t=np.arange(int(2.5*rate))/rate
bed=np.zeros_like(t)
for n,step,freq,weight in [('vortex_pull',.19,1.12,.67),('totality_charge',.35,.75,.33)]:
 sample=mix[n]
 grain=np.interp(np.arange(int(len(sample)/freq))*freq,np.arange(len(sample)),sample)
 grain*=np.hanning(len(grain))
 for start in np.arange(0,2.5,step):
  i=int(start*rate)
  bed[i:i+len(grain)]+=grain[:len(bed)-i]*weight
bed*=np.clip((2.5-t)*10,0,1)*(.7+.3*t/2.5)
bed*=min(.42/peak(bed),.077/rms(bed))
raw=run(bed.astype('<f4').tobytes(),'-f','f32le','-ar',str(rate),'-ac','1','-i','pipe:0','-af','highpass=f=49,lowpass=f=510','-c:a','libvorbis','-q:a','6','-fflags','+bitexact','-f','ogg')
check=decode(raw)
assert .02<peak(check)<.6 and 2.46<len(check)/rate<2.54
Path('src/main/resources/assets/eclipseking/sounds/vortex_breath.ogg').write_bytes(raw)
print('breath dBFS',db(rms(check)),db(peak(check)))
