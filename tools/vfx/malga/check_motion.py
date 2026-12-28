"""Reconstruct FK from the shipped channel values, independently of IK construction."""
from motion import *
def matrices(ch,t):
    mat={}
    for n,b in bones.items():
        track=ch.get(n,{})
        key=str(t/20)
        def at(c):return V(*track[c][key]) if c in track else V(0,0,0)
        x,y,z=at('rotation')
        A=Z(-z)@Y(y)@X(-x)
        parent=b.get('parent')
        if parent:
            q,R=mat[parent]
            mat[n]=q+R@(P[n]-P[parent]+at('position')),R@A
        else:mat[n]=P[n],A
    return mat
def check():
    anim=json.loads((a/'animations/malga.animation.json').read_bytes())['animations']
    marks=json.loads((a/'motion.json').read_bytes())
    assert len(anim)==len(clips)==len(marks)
    expected={'sweep_1':[6],'sweep_2':[7],'sweep_3':[10],'abyss_hammer':[16],'execution':[8,28],'chain_capture':[16],'furnace_burst':[12],'eight_pillars':[32,56,80,104],'inferno_star':[12,25,54,72,80]}
    pts={n:vertices(n)-P[n] for n in bones if bones[n]['cubes']}
    report={}
    for name,(T,keys,events,loop) in clips.items():
        src=anim['animation.malga.'+name]
        assert src['loop']==loop and src['animation_length']*20==T and marks[name]['duration']==T
        assert name not in expected or expected[name]==marks[name]['events']
        ch=src['bones']
        assert 'root' not in ch and ch.keys()<=bones.keys()
        for tr in ch.values():
            for values in tr.values():
                assert len(values)==T+1 and np.isfinite(list(values.values())).all()
        prev=None
        err=seam=foot=0
        low=(100,'',0)
        contact={}
        for t in range(T+1):
            m=matrices(ch,t)
            if not t:first=m
            if loop and t==T:
                for n in m:
                    seam=max(seam,norm(first[n][1]-m[n][1]),norm(first[n][0]-m[n][0]))
            for l in 'LR':
                hand='upper_hand_'+l
                q,R=m[hand]
                if name!='death' or t<=8:
                    err=max(err,norm(q+R@(P['grip_'+l]-P[hand])-m['grip_'+l][0])/16)
                foot=max(foot,abs(m['foot_'+l][0][1]+min(pts['foot_'+l]@m['foot_'+l][1][1]))/16 if name not in ('walk','patrol','run','turn_L','turn_R','execution') else 0)
            for n,cloud in pts.items():
                q,R=m[n]
                height=float((q[1]+min(cloud@R[1]))/16)
                low=min(low,(height,n,t))
                if (name in ('sweep_3','abyss_hammer') and t in events and n=='hammer_head') or (name=='eight_pillars' and t in events and n=='hammer'):
                    contact[t]=round(height,6)
        print(name,'grip %.6f seam %.5f min %.3f %s %s'%(err,seam,*low),contact)
        assert low[0]>=-.0001 and err<.05 and seam<.001 and foot<.02 and all(abs(x)<.1 for x in contact.values())
        report[name]=dict(samples=T+1,grip=round(err,7),seam=round(seam,7),floor=low,contact=contact)
    (p/'docs/motion-check.json').write_text(json.dumps(report,indent=2))
if __name__=='__main__':check()


