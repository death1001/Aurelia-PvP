"""Actual Blender 4.2 emissive asset authoring and orthographic sprite baking.
Run blender -b --python-exit-code 1 --python tools/blender_royal_art.py.
Each source scene is saved in editable art/royal_radiance.blend. Runtime meshes
are explicit material-coloured triangles baked from evaluated Blender geometry.
"""
import bpy,math,random
from pathlib import Path
from mathutils import Vector
from math import sin,cos,pi,sqrt
root=Path(__file__).resolve().parents[1];out=root/'src/main/resources/assets/eclipseking/textures/fx/radiance';out.mkdir(parents=True,exist_ok=True)
art=root/'art/radiance';art.mkdir(parents=True,exist_ok=True)
bpy.ops.wm.read_factory_settings(use_empty=True)
sc=bpy.context.scene;sc.name="Lion sculpture"
def mat(name, rgb):
 m=bpy.data.materials.new(name);m.diffuse_color=(*rgb,1);m.use_nodes=True;n=m.node_tree.nodes;n.clear();e=n.new('ShaderNodeEmission');e.inputs['Color'].default_value=(*rgb,1);o=n.new('ShaderNodeOutputMaterial');m.node_tree.links.new(e.outputs[0],o.inputs[0]);return m
gold=mat("Honey gold",(.27,.115,.023));amber=mat("Amber brass",(.085,.030,.018));dark=mat("Smoked onyx",(.012,.006,.015));ivory=mat("Sunlit ivory",(.74,.455,.155));red=mat("Cinnabar enamel",(.58,.035,.014));eyes=mat("White hot optics",(1,.56,.08))
parts=[]
def ell(name,pos,scale,m,rot=None):
 bpy.ops.mesh.primitive_uv_sphere_add(segments=16,ring_count=10,location=pos);o=bpy.context.object;o.name=name;o.scale=scale
 if rot:o.rotation_euler=rot
 o.data.materials.append(m);parts.append(o);return o
def leaf(name,a,b,w,depth,m):
 a,b=Vector(a),Vector(b);m0=(a+b)*.5
 side=(b-a).cross(Vector((0,1,0))).normalized()*w;up=Vector((0,depth,0))
 v=[a,m0+side,b,m0-side,m0+up,m0-up];faces=[(i,(i+1)%4,4) for i in range(4)]+[(i,5,(i+1)%4) for i in range(4)]
 me=bpy.data.meshes.new(name);me.from_pydata(v,[],faces);o=bpy.data.objects.new(name,me);sc.collection.objects.link(o);me.materials.append(m);parts.append(o)
ell("Skull",(0,.47,.13),(.71,.55,.88),amber)
ell("Facial plate",(0,.71,.08),(.57,.42,.68),gold)
for k in [-1,1]:
 ell("Ear",(k*.54,.47,.82),(.19,.19,.30),amber,(0,k*.24,0))
 ell("Inner ear",(k*.57,.65,.85),(.14,.09,.20),dark)
 ell("Eye black",(k*.32,.99,.34),(.255,.085,.13),dark,(0,-k*.38,0))
 ell("Eye gold",(k*.32,1.075,.34),(.16,.039,.048),eyes,(0,-k*.38,0))
 leaf("Slanted brow",(k*.1,1.02,.47),(k*.63,.73,.62),.12,.12,ivory)
 ell("Muzzle cushion",(k*.23,1.07,-.24),(.25,.24,.21),gold)
 ell("Jowl",(k*.36,.81,-.45),(.28,.32,.30),gold)
 leaf("Fang",(k*.28,1.05,-.38),(k*.22,1.09,-.70),.10,.10,ivory)
 for i in range(4):
  ell("Whisker dimple",(k*(.14+.075*i),1.29-.021*i,-.21-.037*(i%2)),(.022,.019,.025),dark)
 for i in range(12):
  a=(i/11)*pi*.95
  leaf("Mane feather", (k*.44*sin(a),.62,.51*cos(a)),(k*(.88+.27*sin(a))*sin(a),.01-.20*sin(a),1.22*cos(a)),.13+.03*(i%3),.18,[gold,amber,ivory][i%3])
ell("Lower jaw",(0,.78,-.66),(.37,.38,.22),dark)
ell("Chin",(0,.9,-.75),(.30,.30,.17),gold)
ell("Nose",(0,1.30,-.075),(.25,.13,.13),dark)
leaf("Forehead solar prong",(0,1.04,.36),(0,.36,1.27),.22,.17,ivory)
leaf("Forehead scarlet chevron",(0,1.08,.44),(0,.70,.89),.11,.10,red)
bpy.context.view_layer.update()
# Export shaded triangle geometry from the ACTUAL Blender mesh, x/y/z in MC axes.
meshout=root/'src/main/resources/assets/eclipseking/models/radiance';meshout.mkdir(parents=True,exist_ok=True)
deps=bpy.context.evaluated_depsgraph_get();rows=[]
for ob in parts:
 ev=ob.evaluated_get(deps);me=ev.to_mesh();me.calc_loop_triangles()
 rgb=ob.data.materials[0].diffuse_color[:3];normalmat=ob.matrix_world.to_3x3().inverted().transposed()
 for tri in me.loop_triangles:
  n=(normalmat@tri.normal).normalized();l=.56+.44*max(0,n.dot(Vector((-.45,.7,.62)).normalized()))
  col=sum(int(min(1,max(0,(v*l)**(1/2.2)))*255)<<(16-8*j) for j,v in enumerate(rgb))
  coords=[]
  for i in tri.vertices:
   v=ob.matrix_world@me.vertices[i].co;coords+= [v.x,v.z,v.y]
  rows.append(' '.join([str(col)]+[f"{a:.5f}" for a in coords]))
 ev.to_mesh_clear()
(meshout/'lion.mesh').write_text('\n'.join(rows)+'\n','ascii')
print("BLENDER LION",len(parts),"parts",len(rows),"triangles",flush=True)
# Sprite renders: transparent curves plus procedural material masks from Blender.
def fresh(name):
 s=bpy.data.scenes.new(name);bpy.context.window.scene=s
 s.render.engine='BLENDER_EEVEE_NEXT';s.render.resolution_x=512;s.render.resolution_y=512;s.render.resolution_percentage=100
 s.render.image_settings.file_format='PNG';s.render.image_settings.color_mode='RGBA';s.render.film_transparent=True
 s.view_settings.view_transform='Standard';s.view_settings.look='None';s.view_settings.exposure=0
 cam=bpy.data.objects.new(name+" bake camera",bpy.data.cameras.new(name));s.collection.objects.link(cam);cam.location=(0,0,8);cam.data.type='ORTHO';cam.data.ortho_scale=2.25;s.camera=cam
 return s
white=mat("Neutral emissive", (1,1,1))
def stroke(s,name,pts,width,fade=True):
 cu=bpy.data.curves.new(name,'CURVE');cu.dimensions='3D';cu.bevel_depth=width;cu.bevel_resolution=2
 spl=cu.splines.new('POLY');spl.points.add(len(pts)-1)
 for i,(p,pt) in enumerate(zip(spl.points,pts)):
  p.co=(*pt,1);p.radius=max(.06,sin(pi*i/(len(pts)-1))**.48) if fade else 1
 ob=bpy.data.objects.new(name,cu);s.collection.objects.link(ob);cu.materials.append(white);return ob
def ring(s,r,z,w,start=0,arc=2*pi):
 return stroke(s,'Enamel ring',[(r*cos(start+arc*i/180),r*sin(start+arc*i/180),z) for i in range(181)],w,arc<6.2)
def render(s,name):
 s.render.filepath=str(out/(name+'.png'));bpy.ops.render.render(write_still=True,scene=s.name);print("BAKED",name,flush=True)
# A genuine Blender UV shader using math/Noise procedural nodes: soft filaments with sharp core.
def stripe(name,style):
 s=fresh(name);me=bpy.data.meshes.new(name);me.from_pydata([(-1.125,-1.125,0),(1.125,-1.125,0),(1.125,1.125,0),(-1.125,1.125,0)],[],[(0,1,2,3)])
 ob=bpy.data.objects.new(name+' authored shader plate',me);s.collection.objects.link(ob)
 m=bpy.data.materials.new(name+' layered procedural emission');m.use_nodes=True;me.materials.append(m);n=m.node_tree.nodes;l=m.node_tree.links;n.clear()
 def node(kind):return n.new(kind)
 def wire(v,inp):
  if isinstance(v,(int,float)):inp.default_value=v
  else:l.new(v,inp)
 def calc(op,a,b=None):
  k=node('ShaderNodeMath');k.operation=op;wire(a,k.inputs[0])
  if b is not None:wire(b,k.inputs[1])
  return k.outputs[0]
 uv=node('ShaderNodeTexCoord');sep=node('ShaderNodeSeparateXYZ');wire(uv.outputs['Generated'],sep.inputs[0]);x,y=sep.outputs['X'],sep.outputs['Y']
 xx=calc('SUBTRACT',x,.5);yy=calc('SUBTRACT',y,.5)
 noise=node('ShaderNodeTexNoise');noise.inputs['Scale'].default_value=7;noise.inputs['Detail'].default_value=4.;wire(uv.outputs['Generated'],noise.inputs['Vector'])
 nz=calc('SUBTRACT',noise.outputs['Fac'],.5)
 if style in ['beam','plasma','trail']:
  # Longitudinal strand pattern and moving flow, stretched along Y.
  vv=calc('MULTIPLY',x,math.tau*3);warp=calc('ADD',vv,calc('ADD',calc('MULTIPLY',nz,4),calc('MULTIPLY',y,math.tau)))
  filament=calc('POWER',calc('ADD',.5,calc('MULTIPLY',calc('SINE',warp),.5)),4)
  r=calc('ABSOLUTE',xx)
  mask=calc('POWER',calc('MAXIMUM',0,calc('SUBTRACT',1,calc('MULTIPLY',r,2))), .8 if style=='beam' else 1.8)
  a=calc('MULTIPLY',mask,calc('ADD',.55 if style=='beam' else .13,calc('MULTIPLY',.45 if style=='beam' else .87,filament)))
  if style=='trail':a=calc('MULTIPLY',a,calc('POWER',calc('SINE',calc('MULTIPLY',y,pi)),.46))
 elif style=='slash':
  # Long horizontal sweep, bright knife edge, smoky tail with a wavy tapered edge.
  yy=calc('SUBTRACT',y,.70);dist=calc('ABSOLUTE',calc('ADD',yy,calc('MULTIPLY',nz,.13)))
  taper=calc('POWER',calc('MAXIMUM',0,calc('SINE',calc('MULTIPLY',x,pi))),.34)
  razor=calc('POWER',calc('MAXIMUM',0,calc('SUBTRACT',1,calc('MULTIPLY',dist,12))),1.15)
  bloom=calc('POWER',calc('MAXIMUM',0,calc('SUBTRACT',1,calc('MULTIPLY',dist,2.65))),1.7)
  a=calc('MULTIPLY',taper,calc('MINIMUM',1,calc('ADD',razor,calc('MULTIPLY',.67,bloom))))
 else:
  r=calc('SQRT',calc('ADD',calc('MULTIPLY',xx,xx),calc('MULTIPLY',yy,yy)))
  rr=calc('MINIMUM',1,calc('MULTIPLY',r,2))
  a=calc('POWER',calc('SUBTRACT',1,rr),3 if style=='halo' else 1.2)
  if style=='flare':
   rays=calc('POWER',calc('MAXIMUM',0,calc('SUBTRACT',1,calc('MULTIPLY',calc('MINIMUM',calc('ABSOLUTE',xx),calc('ABSOLUTE',yy)),22))),2)
   a=calc('MINIMUM',1,calc('ADD',a,calc('MULTIPLY',rays,calc('POWER',calc('SUBTRACT',1,rr),.65))))
 trans=node('ShaderNodeBsdfTransparent');em=node('ShaderNodeEmission');em.inputs['Color'].default_value=(1,1,1,1);mix=node('ShaderNodeMixShader');wire(a,mix.inputs[0]);wire(trans.outputs[0],mix.inputs[1]);wire(em.outputs[0],mix.inputs[2]);output=node('ShaderNodeOutputMaterial');wire(mix.outputs[0],output.inputs[0]);m.surface_render_method='DITHERED'
 render(s,name)
for name,style in [('solar_core','beam'),('solar_mantle','plasma'),('solar_stream','trail'),('sunblade','slash'),('sunhalo','halo'),('sunstreak','flare')]:stripe(name,style)
s=fresh('Imperial circular sigil')
for r,w in [(.96,.006),(.90,.011),(.83,.006),(.68,.011),(.58,.005),(.35,.009)]:ring(s,r,0,w)
for i in range(16):
 a=i*pi/8
 pts=[(.68*cos(a-.12),.68*sin(a-.12),.02),(.79*cos(a),.79*sin(a),.02),(.68*cos(a+.12),.68*sin(a+.12),.02)]
 stroke(s,"Spearhead glyph",pts,.009,False)
 for j in range(3):
  q=a+(j-1)*.042;stroke(s,'Radial tick',[(.87*cos(q),.87*sin(q),.02),(.925*cos(q),.925*sin(q),.02)],.005,False)
for i in range(8):
 a=i*pi/4;stroke(s,'Crown lattice',[(r*cos(q),r*sin(q),.025) for r,q in [(.13,a),(.37,a-.10),(.54,a),(.37,a+.10),(.13,a)]],.007,False)
render(s,'imperial_seal')
s=fresh('Solar corona')
random.seed(55)
for i in range(72):
 a=i*2*pi/72;length=random.uniform(.12,.51)
 pts=[]
 for j in range(36):
  t=j/35;r=.48+t*length;ang=a+.14*sin(t*pi)+.026*sin(t*9+i);pts.append((r*cos(ang),r*sin(ang),.03))
 stroke(s,'Corona plasma strand',pts,random.uniform(.0025,.014))
ring(s,.48,.025,.009);render(s,'corona_burst')
s=fresh('Shock ring')
for i in range(54):
 a=i*2*pi/54
 for j in range(2):
  r=.79-j*.095;arc=random.uniform(.03,.15);ring(s,r+.022*sin(a*9),0,.008 if j else .014,a,arc)
  q=a+.08;stroke(s,'Flame wake',[(r*cos(q),r*sin(q),.02),((r+.09)*cos(q+.021),(r+.09)*sin(q+.021),.02),((r+.14)*cos(q+.06),(r+.14)*sin(q+.06),.02)],.008)
render(s,'solar_shock')
bpy.context.window.scene=bpy.data.scenes['Lion sculpture'];bpy.ops.wm.save_as_mainfile(filepath=str(art/'royal_radiance.blend'))
print("BLENDER ART COMPLETE",flush=True)
