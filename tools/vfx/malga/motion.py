"""20 Hz deterministic pose authoring. Coordinates X viewer-right, Y up, -Z forward."""
from pathlib import Path
import json,math,itertools,uuid
import numpy as np
root=Path(__file__).resolve().parents[3]
p=root/'gpt_gemini工作区/模组开发/malga'
a=p/'src/main/resources/assets/malga'
g=json.loads((a/'geo/malga.geo.json').read_bytes())['minecraft:geometry'][0]
bones={b['name']:b for b in g['bones']}
P={n:np.array(b['pivot'],float) for n,b in bones.items()}
I=np.eye(3)
def V(*x):return np.array(x,float)
def norm(x):return np.linalg.norm(x)
def unit(x):return x/max(norm(x),1e-9)
def clamp(x):return max(0.,min(1.,x))
def ease(x):
    x=clamp(x)
    return x*x*(3-2*x)
def axis(i,x):
    m=I.copy()
    u,v=(i+1)%3,(i+2)%3
    q=math.radians(x)
    m[u,u]=m[v,v]=math.cos(q)
    m[u,v],m[v,u]=-math.sin(q),math.sin(q)
    return m
def X(x):return axis(0,x)
def Y(y):return axis(1,y)
def Z(z):return axis(2,z)
def euler(m):
    return np.degrees([math.atan2(m[2,1],m[2,2]),math.asin(np.clip(-m[2,0],-1,1)),math.atan2(m[1,0],m[0,0])])
def align(a,b):
    u,v=unit(a),unit(b)
    x,y,z=np.cross(u,v)
    K=np.array([[0,-z,y],[z,0,-x],[-y,x,0]])
    return I+K+K@K/max(1+u@v,1e-9)
def ik(start,end,a,b,pole):
    line=end-start
    d=norm(line)
    v=unit(line)
    along=(d*d+a*a-b*b)/(2*d)
    return start+along*v+math.sqrt(max(0,a*a-along*along))*unit(pole-v*(pole@v))
def vertices(n):
    pts=[]
    for c in bones[n]['cubes']:
        for sign in itertools.product([-1,1],repeat=3):
            pts.append(c['pivot']+Z(-c['rotation'][2])@(V(*sign)*c['size']/2))
    return np.array(pts)
headverts=vertices('hammer_head')-P['hammer']
# Intent controls: yaw, pitch, bank, sink, hammer lift, reach, tilt, secondary arm cast, spread, gaze, heat
def pose(y=0,f=0,b=0,d=0,h=12,r=-6.55,z=0,c=0,s=0,g=0,k=0):
    return V(y,f,b,d,h,r,z,c,s,g,k)
rest=pose()
guard=pose(0,6,0,2,1,18,0,8,8)
lift=pose(-9,-9,3,3,27,4,1,0,18,14,.4)
arch=pose(0,4,0,2,28,-1,0,5,8,5)
slam=pose(49,42,-32,9,-3,17,-5,-13,29,-3,.8)
kneel=pose(12,32,-17,17,-7,16,-6,-6,16,-15,.3)
clips={}
def add(name,T,keys,events=(),loop=False):
    assert keys[0][0]==0 and keys[-1][0]==T
    clips[name]=(T,keys,list(events),loop)
def curve(keys,t):
    for (x,p0),(y,p1) in zip(keys,keys[1:]):
        if t<=y:return p0+(p1-p0)*ease((t-x)/(y-x))
    return keys[-1][1]
for name,T,b in [('idle',50,rest),('breath',50,guard),('patrol',30,rest),('walk',28,guard),('run',20,pose(0,18,0,5,2,17,0,-25,13,9))]:
    add(name,T,[(0,b),(T,b)],loop=True)
add('alert',20,[(0,rest),(6,pose(-11,4,-2,3,10,-7,0,-9,9)),(15,pose(12,-4,2,1,17,-9,2,20,14,1)),(20,pose(5,-2,0,1,15,-9,0,14,7))])
add('engage',18,[(0,clips['alert'][1][-1][1]),(4,pose(0,5,0,1,28,-8,0,8,9)),(6,arch),(10,pose(0,5,0,2,22,15,0,15,15)),(15,pose(0,10,0,4,-2,18,0,12,6)),(18,guard)])
for name,T,q in [('hit_light',6,pose(10,-3,-4,3,4,17,0,1,14,-6)),('hit_heavy',10,pose(-22,-13,11,6,6,17,-2,-19,21,-13)),('stop',10,pose(6,19,-4,6,-2,17,1,21,16)),('recover',16,kneel)]:
    add(name,T,[(0,q if name in ('stop','recover') else guard),(max(2,T//3),q),(T,guard)])
for side,l in [(-1,'L'),(1,'R')]:
    add('turn_'+l,12,[(0,guard),(6,pose(side*37,8,-side*6,4,1,17,0,8,15)),(12,guard)])
add('sweep_1',16,[(0,guard),(3,pose(-48,1,10,4,6,16,4,-19,21)),(6,pose(57,12,-6,6,-4,19,-1,-28,27)),(10,pose(96,16,-12,7,-5,16,-4,0,20)),(16,guard)],[6])
add('sweep_2',18,[(0,guard),(4,pose(109,14,-9,5,-3,17,-1,-26,22)),(7,pose(62,5,1,4,2,19,0,-15,32)),(12,pose(-51,-4,13,3,8,16,5,22,18)),(18,guard)],[7])
add('sweep_3',24,[(0,guard),(5,pose(-18,-6,6,4,20,15,4,-7,14,5)),(7,lift),(10,slam),(13,slam),(18,kneel),(24,guard)],[10])
add('chain_capture',32,[(0,guard),(9,pose(-12,13,4,5,9,16,2,-56,21)),(13,pose(4,16,-2,5,11,15,1,44,6)),(16,pose(0,17,0,6,12,16,0,83,-7)),(19,pose(0,6,1,4,10,16,0,80,-10)),(26,pose(-5,-15,-6,6,5,16,2,24,13)),(32,guard)],[16])
add('abyss_hammer',40,[(0,guard),(6,pose(-13,9,0,6,13,15,1,-20,10)),(12,lift),(14,pose(6,-16,5,4,28,-2,2,8,26,9,.7)),(16,slam),(20,slam),(24,kneel),(31,pose(21,20,-14,8,-2,17,-3,3,19)),(40,guard)],[16])
drag=pose(-47,31,-29,8,-7,18,-4,-42,22,12)
add('execution',48,[(0,guard),(8,drag),(23,drag),(25,pose(13,31,-26,9,-6,16,-5,-37,19)),(28,pose(59,1,13,3,9,16,5,3,27)),(32,pose(82,-14,21,2,18,12,6,27,20,12)),(40,pose(32,13,6,6,4,16,1,6,16)),(48,guard)],[8,28])
add('furnace_burst',34,[(0,guard),(6,pose(0,-7,0,4,12,17,0,-16,28,12,.58)),(11,pose(0,-18,0,5,21,12,0,-27,51,20,1)),(12,pose(0,4,0,6,18,15,0,24,61,8,1)),(15,pose(0,18,0,7,14,15,0,23,38,-5,.4)),(21,pose(0,20,0,9,-6,17,0,4,5,-8)),(34,guard)],[12])
waves=[32,56,80,104]
pillar=pose(0,0,51,10,0,16,0,7,49,9,.35)
keys=[(0,guard),(16,pillar)]
for j,u in enumerate(waves):
    sign=(-1)**j
    keys.extend([(u-6,pose(-28*sign,-3,51,10,0,16,0,-12,30,6,.6)),(u,pose(16*sign,2,50,11,0,16,0,36,52,8,1)),(u+7,pillar)])
add('eight_pillars',144,keys+[(124,kneel),(144,guard)],waves)
add('phase2_transition',40,[(0,guard),(8,pose(15,12,-8,7,0,18,0,8,18,-9,.4)),(16,kneel),(24,pose(-6,37,-16,18,-7,16,0,-18,11,-17,1)),(31,pose(0,-16,0,9,12,16,0,-27,51,20,1)),(37,pose(0,-7,0,1,14,15,0,10,31,14,1)),(40,guard)],[24,40])
add('inferno_star',110,[(0,guard),(7,pose(0,0,0,3,19,15,0,-24,22,15,.3)),(12,pose(0,-11,0,3,28,-2,0,-34,38,30,.55)),(19,pose(0,-12,0,5,27,-5,0,63,38,27,.66)),(25,pose(0,-12,0,4,27,-6,0,137,39,32,.7)),(40,pose(-5,-16,4,6,27,-6,0,125,36,25,.8)),(54,pose(0,-21,0,9,27,-5,0,116,38,32,.95)),(63,pose(0,-7,0,6,22,14,0,91,26,22,1)),(69,pose(0,21,0,8,3,18,0,34,39,6,1)),(72,pose(0,39,0,16,-7,16,0,-18,31,-7,1)),(80,pose(0,36,0,18,-8,15,0,-10,15,-14,.42)),(94,kneel),(110,guard)],[12,25,54,72,80])
dead=pose(4,51,-8,19,-8,16,0,-21,1,-22)
add('death',60,[(0,guard),(8,pose(-12,-12,6,5,5,17,0,-27,18,8)),(20,kneel),(36,pose(6,34,-8,18,-7,16,0,-18,8,-9)),(54,dead),(60,dead)],[20,54,60])
def frame(name,t):
    T,keys,events,loop=clips[name]
    y,f,b,d,h,r,z,c,spread,gaze,heat=curve(keys,t)
    w=math.tau*t/T
    stride=0
    if name in ('walk','run','patrol'):
        stride=dict(walk=9,patrol=7,run=14)[name]
    if name=='execution':
        stride=12*min(ease((t-7)/3),ease((26-t)/3))
        w=math.tau*(t-8)/10
    if stride:
        y+=math.sin(w)*stride*.7
        b+=2*math.sin(w)
        d+=stride*.18+stride*.14*(.5+.5*math.cos(2*w))
        h+=1.2*math.sin(2*w)
    if name in ('idle','breath'):
        f+=1.7*math.sin(w)
        h+=.7*math.sin(w-.2)
        b+=.85*math.sin(w)
        gaze+=2*math.sin(w+.4)
        spread+=2.3*math.sin(w)
    if name in ('phase2_transition','inferno_star'):
        b+=heat*math.sin(t*1.67)*1.5
    M={'root':(P['root'],I)}
    local={}
    def link(n,R=I,dp=None,absolute=False):
        parent=bones[n]['parent']
        a,A=M[parent]
        pos=a+A@(P[n]-P[parent])
        if absolute:
            local[n]=(A.T@R,A.T@(dp-pos) if dp is not None else V(0,0,0))
            M[n]=(dp if dp is not None else pos,R)
        else:
            local[n]=(R,dp if dp is not None else V(0,0,0))
            M[n]=(pos+(A@dp if dp is not None else 0),A@R)
    stepShift=math.sin(w)*stride*.15
    # Plant the feet. The hips and three spine segments distribute the load.
    if name in ('death','phase2_transition','inferno_star'):d=min(17.28,d)
    hips=V(stepShift,40-d,0)
    hipYaw=y*.23
    if name.startswith('turn'):hipYaw=y*.65
    link('pelvis',Y(hipYaw),hips,True)
    for n,k in [('spine_lower',.36),('spine_upper',.73),('chest',1)]:
        link(n,Y(hipYaw+(y-hipYaw)*k)@Z(b*k)@X(-f*k),absolute=True)
    A,C=M['chest']
    shoulder=A+C@V(0,7,0)
    link('head',Y(-y*.5 if not name.startswith('turn') else y*.28)@Z(-b*.6)@X(gaze+f*.35))
    link('tabard',X(9+d*1.46+stride*.8+2*math.sin(w)),V(0,max(0,d-14)*.44,0))
    link('furnace_core')
    for j in range(3):
        link('magma_'+str(j),I,V(0,(.32+heat*.37)*math.sin((w*round(T/10) if loop else t*math.tau/10)+j*2),0))
    if (name=='sweep_3' and t in (8,9)) or (name=='abyss_hammer' and t==15):r=max(16,r)
    if name=='eight_pillars' and 111<t<124:r+=3*math.sin((t-111)*math.pi/13)
    H=C@Z(z)
    center=shoulder+C@V(0,h,-r)
    if name=='eight_pillars':
        factor=min(ease(t/16),ease((124-t)/13))
        H=Y(y)@Z(b+(90-b)*factor)@X(-f*(1-factor))
        center=center*(1-factor)+(V(0,49.6,0)+Y(y)@V(-13,0,-16))*factor
    # Determine floor support from all transformed hammer-head corners.
    if name in ('sweep_3','abyss_hammer'):
        u=10 if name=='sweep_3' else 16
        mix=min(ease((t-u+2)/2),ease((u+7-t)/3))
        center[1]+=mix*(-min(headverts@H[1])-center[1])
    center[1]=max(center[1],-min(headverts@H[1]),49.6*H[1,0]+3*abs(H[1,1]))
    release=ease((t-8)/12) if name=='death' else 0
    if release:
        center=(1-release)*center+release*V(0,7,-33)
        H=Y(y*(1-release))@Z((b+z)*(1-release))@X(-f*(1-release)+90*release)
        center[1]=max(center[1],-min(headverts@H[1]))
    link('hammer',H,center,True)
    stats={'floor':float(min(headverts@H[1])+center[1]),'raise':0.,'heat':float(heat)}
    for s,l in [(-1,'R'),(1,'L')]:
        # Raised weapon tucks the outer shoulder leaves back.
        link('pauldron_'+l,Z(-s*(clamp((h-9)/18)*11+spread*.11))@X(-spread*.12))
        arm,fore,hand=['upper_'+n+'_'+l for n in ('arm','forearm','hand')]
        target=center+H@(P[hand]-P['hammer'])
        if release:
            target=(1-release)*(shoulder+C@V(s*34,-4,-16))+release*(shoulder+C@V(s*19,-17,-12))
        start=shoulder+C@V(s*19,0,0)
        ab=P[fore]-P[arm]; bc=P[hand]-P[fore]
        aim=target-start
        shrug=max(0,norm(aim)-norm(ab)-norm(bc)+.025)
        stats['raise']=max(stats['raise'],float(shrug))
        start=start+unit(aim)*shrug
        pole=C@V(s*.74,-1,.17)
        elbow=ik(start,target,norm(ab),norm(bc),pole)
        link(arm,C@align(ab,C.T@(elbow-start)),start,True)
        link(fore,C@align(bc,C.T@(target-elbow)),elbow,True)
        link(hand,H if release<.01 else Y(y)@Z(b*(1-release))@X(-f*(1-release)+release*85),target,True)
        # Secondary arms have staggered shoulder / elbow / wrist keys.
        lead=0 if s<0 else .85
        cc=curve(keys,max(0,t-lead))[7]
        elbowCast=curve(keys,max(0,t-lead-1.4))[7]
        wristCast=curve(keys,max(0,t-lead-2.35))[7]
        sway=s*stride*1.32*math.cos(w)
        if name in ('idle','breath'):sway=3*math.sin(w+s*.75)
        toss=min(ease((t-13-lead)/11),ease((69-t+lead)/10)) if name=='inferno_star' else 0
        link('lower_arm_'+l,Y(s*12*toss)@X(cc*.92*(1-toss)+65*toss+sway)@Z(s*((spread-18*clamp(cc/80))*(1-toss)+27*toss)))
        link('lower_forearm_'+l,X(elbowCast*.39+sway*.35+18*toss)@Z(s*(-9*clamp(cc/60)+spread*.18+16*toss)))
        link('lower_hand_'+l,X(wristCast*.2-cc*.14)@Z(s*spread*.08))
        chain='chain_'+l
        hp,hr=M['lower_hand_'+l]
        base=hp+hr@(P[chain]-P['lower_hand_'+l])
        swing=math.sin(w*2+s*.75)*4+sway*.65+max(-22,min(36,(cc-wristCast)*.8))
        if name=='chain_capture':swing+=65*min(ease((t-10)/6),ease((26-t)/10))
        if name=='inferno_star':swing+=136*min(ease((t-12)/13),ease((72-t)/18))
        bank=math.degrees(math.acos(clamp((base[1]-2.3)/24))) if base[1]<26.3 else 4
        if name=='death':swing*=1-release
        link(chain,Y(y*.65)@Z(s*(bank-45*toss))@X(swing),absolute=True)
        # Opposed stance, constant velocity in stance phase. Feet stay level.
        thigh,shin,foot=[n+'_'+l for n in ('thigh','shin','foot')]
        hip=hips+Y(hipYaw)@(P[thigh]-P['pelvis'])
        phase=(w/math.tau+(.5 if s>0 else 0))%1
        step=(4*phase-1 if phase<.5 else math.cos(math.tau*(phase-.5)))
        liftFoot=0 if phase<.5 else stride*.46*math.sin(math.tau*(phase-.5))**2
        if name.startswith('turn'):liftFoot=4*math.sin(w)**2 if (s>0)==(t<T/2) else 0
        fold=0
        if name=='death':fold=ease((t-(11 if s>0 else 20))/15)
        if name=='phase2_transition' and s>0:fold=min(ease((t-6)/10),ease((31-t)/7))
        if name=='inferno_star':fold=min(ease((t-68)/12),ease((107-t)/14))
        toe=X(-11*fold)
        heel=5*toe[1,1]+11*toe[1,2]-5
        tip=P[foot]+V(0,liftFoot+heel,stride*step+14*fold)
        ab=P[shin]-P[thigh]; bc=P[foot]-P[shin]
        knee=ik(hip,tip,norm(ab),norm(bc),V(.1*s,0,-1))
        link(thigh,align(ab,knee-hip),hip,True)
        link(shin,align(bc,tip-knee),knee,True)
        link(foot,Y(hipYaw if name.startswith('turn') else 0)@toe,tip,True)
    return local,stats

def bake():
    animations={}; marks={}
    for name,(T,keys,events,loop) in clips.items():
        frames=[frame(name,t) for t in range(T+1)]
        channels={}
        for n in frames[0][0]:
            r=np.array([euler(f[n][0]) for f,_ in frames])
            r=np.degrees(np.unwrap(np.radians(r),axis=0))
            pos=np.array([f[n][1] for f,_ in frames])
            channels[n]={}
            for ch,array in [('rotation',r*[-1,1,-1]),('position',pos)]:
                if np.max(np.abs(array))<1e-5:continue
                channels[n][ch]={str(t/20):v.round(5).tolist() for t,v in enumerate(array)}
            if not channels[n]:del channels[n]
        animations['animation.malga.'+name]=dict(animation_length=T/20,loop=loop,bones=channels)
        marks[name]=dict(duration=T,events=events,loop=loop,heat=[round(q['heat'],3) for _,q in frames])
        print(name,'head',round(min(q['floor'] for _,q in frames),2),'shoulder',round(max(q['raise'] for _,q in frames),2))
    def save(file,data):file.write_text(json.dumps(data,separators=(',',':')),encoding='utf8')
    save(a/'animations/malga.animation.json',dict(format_version='1.8.0',animations=animations))
    save(a/'motion.json',marks)
if __name__=='__main__':bake()






