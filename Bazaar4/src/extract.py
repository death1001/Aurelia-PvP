import bpy,json,mathutils
out=[]
for o in bpy.context.scene.objects:
 if o.type not in ('MESH','CURVE') or o.hide_render:continue
 p=[o.matrix_world@mathutils.Vector(c) for c in o.bound_box]
 out.append([o.name,o.users_collection[0].name,*[round(f(v),2) for f in (min,max) for v in zip(*p)], [m.name for m in o.data.materials if m]])
json.dump(out,open('geometry.json','w'))
