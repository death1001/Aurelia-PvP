import bpy,sys,json,random,math
from pathlib import Path
p=Path(sys.argv[sys.argv.index('--')+1]).resolve()
bpy.ops.wm.read_factory_settings(use_empty=True)
bpy.context.preferences.filepaths.save_version=0
rng=random.Random(718)
for i in range(4):
    n=5+i
    verts=[]
    for z,scale in [(-.53,.76),(.16,1),(.59,.68)]:
        for k in range(n):
            a=2*math.pi*k/n+.15*z
            r=scale*rng.uniform(.79,1.12)
            verts.append((r*math.cos(a)+z*.23,.8*r*math.sin(a),z+rng.uniform(-.09,.09)))
    faces=[tuple(reversed(range(n))),tuple(range(2*n,3*n))]
    for k in range(2*n):
        j=k+1 if (k+1)%n else k+1-n
        faces.append((k,j,j+n,k+n))
    m=bpy.data.meshes.new('Basalt'+str(i))
    m.from_pydata(verts,[],faces)
    m.update()
    o=bpy.data.objects.new(m.name,m)
    bpy.context.collection.objects.link(o)
    o.location.x=i*2.7
    m.calc_loop_triangles()
    f=[list(t.vertices) for t in m.loop_triangles]
    edges=[(a,b) for tri in f for a,b in zip(tri,tri[1:]+tri[:1])]
    assert len(set(edges))==len(edges) and all((b,a) in edges for a,b in edges)
    (p/'src/main/resources/assets/malga/star'/('chip%d.json'%i)).write_text(json.dumps([verts,f]))
bpy.ops.wm.save_as_mainfile(filepath=str(p/'art/star/Fragments.blend'))
