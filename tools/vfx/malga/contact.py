"""Cylindrical shaft vs helmet / chest OBB diagnostic."""
from check_motion import *
def probe():
    anim=json.loads((a/'animations/malga.animation.json').read_bytes())['animations']
    failures=[]
    for name,(T,*_) in clips.items():
        ch=anim['animation.malga.'+name]['bones']
        hits={}
        for t in range(T+1):
            m=matrices(ch,t)
            center,H=m['hammer']
            for n in ['head','horn_L','horn_R','chest','furnace_core']:
                q,R=m[n]
                o=P[n]+R.T@(center-q)
                vec=R.T@H[:,0]
                for c in bones[n]['cubes']:
                    orient=Z(c['rotation'][2])
                    u=orient@(o-c['pivot'])
                    d=orient@vec
                    d[abs(d)<1e-8]=1e-8
                    r=V(*c['size'])/2+1.45
                    lo=(-r-u)/d
                    hi=(r-u)/d
                    if max(-45,max(np.minimum(lo,hi)))<min(44,min(np.maximum(lo,hi))):
                        hits.setdefault(n,[]).append(t)
                        break
        if hits:failures.append((name,hits))
    assert not failures,failures
    print('PASS shaft / helmet, horns, chest and hearth')
if __name__=='__main__':probe()

