"""blender_run.py --script tools/vfx/eclipseking/forge_court.py -- <asset directory>
Y up, +Z front. Each line is one material slot and one UV quad (base to tip).
"""
import bpy,math,sys
from pathlib import Path
out=Path(sys.argv[-1])/'models/radiance'
bpy.ops.wm.read_factory_settings(use_empty=True)
def start():
 global rows
 rows=[]
def forge(name,sections,sides,slot,offset=0):
 vertices=[]; faces=[]
 for y,x,z,w,d in sections:
  for i in range(sides):
   a=i*math.tau/sides+offset
   vertices.append((x+w*math.cos(a),y,z+d*math.sin(a)))
 for j in range(len(sections)-1):
  for i in range(sides):
   q=j*sides+i;r=j*sides+(i+1)%sides
   faces.append((q,r,r+sides,q+sides))
 mesh=bpy.data.meshes.new(name);mesh.from_pydata(vertices,[],faces);assert not mesh.validate()
 obj=bpy.data.objects.new(name,mesh);bpy.context.scene.collection.objects.link(obj)
 for f in mesh.polygons:
  tone=slot[f.index%len(slot)]
  rows.append(str(tone)+' '+' '.join('%.5f'%k for i in f.vertices for k in mesh.vertices[i].co))
def save(name):
 assert len(rows)<320
 (out/(name+'.mesh')).write_text('\n'.join(rows)+'\n',encoding='ascii')
 print(name,len(rows))
start()
forge('Obsidian spear',[(y,0,0,r,r*.68) for y,r in [(0,.001),(1.87,.32),(2.32,.42),(2.64,.17),(2.78,.096),(3.8,.07),(3.9,.17),(4.22,.001)]],8,[1,0,0,1,1,0,0,1])
for s in (-1,1):
 forge('Barb',[(1.86,s*.23,0,.04,.04),(2.47,s*.44,0,.14,.15),(2.95,s*.67,0,.009,.01)],4,[0,1,0,1])
 forge('Blood channel',[(.26,0,s*.032,.003,.008),(1.91,0,s*.23,.068,.03),(2.32,0,s*.294,.094,.038),(2.62,0,s*.14,.01,.02)],4,[2])
for y in (2.71,2.9,3.61):
 forge('Ferrule',[(y,0,0,.11,.11),(y+.048,0,0,.157,.157),(y+.095,0,0,.098,.098)],6,[3])
save('verdict')
start()
forge('Pauldron',[(-.72,0,-.46,.006,.01),(-.19,0,.01,.37,.18),(.29,0,.17,.51,.24),(.63,0,.11,.33,.14),(.83,0,.03,.01,.01)],6,[3,0,3,0,0,0])
forge('Enamel',[(-.42,0,0,.01,.02),(.3,0,.4,.122,.07),(.68,0,.23,.01,.02)],4,[2,2,3,3])
save('mantle')
start()
forge('Sun seed',[(-.41,0,0,.01,.01),(-.07,0,0,.21,.21),(.14,0,0,.17,.17),(.38,0,0,.01,.01)],6,[2,3])
for i in range(4):
 a=i*math.pi/2
 forge('Talon',[(y,r*math.sin(a),r*math.cos(a),w,w) for y,r,w in [(-.48,.34,.002),(-.07,.26,.095),(.19,.18,.072),(.47,.01,.002)]],4,[3,0,0,3],a)
save('cinder')
start()
forge('Hilt',[(y,0,0,r,r) for y,r in [(-.27,.012),(-.21,.075),(-.14,.042),(.14,.043)]],6,[0,3])
forge('Quillons',[(.11,0,0,.12,.061),(.18,0,0,.27,.055),(.23,0,0,.102,.041)],6,[3])
forge('Falchion',[(y,x,0,w,d) for y,x,w,d in [(.18,0,.09,.049),(.86,.012,.114,.042),(1.05,.036,.103,.037),(1.27,.097,.002,.002)]],8,[1,0,0,3,3,0,0,1])
for s in [-1,1]:
 forge('Fuller',[(.24,0,.049*s,.03,.008),(.91,.022,.043*s,.024,.008),(1.12,.049,.027*s,.003,.004)],4,[2])
save('falchion')
