import bpy,sys,json,random,math
from pathlib import Path
p=Path(sys.argv[sys.argv.index('--')+1])
bpy.ops.wm.read_factory_settings(use_empty=True)
bpy.context.preferences.filepaths.save_version=0
rnd=random.Random(219)
pieces=[]
for i in range(3):
    n=5+i
    vs=[]
    for y,r in [(-.52,.68),(.15,1),(.49,.77)]:
        for j in range(n):
            a=j*math.tau/n
            k=r*rnd.uniform(.82,1.08)
            vs.append((k*math.cos(a)+y*.24,k*math.sin(a),y+.17*math.sin(a)+rnd.uniform(-.072,.072)))
    fs=[list(reversed(range(n))),list(range(2*n,3*n))]
    for j in range(2*n):
        k=j+1 if (j+1)%n else j+1-n
        fs.append([j,k,k+n,j+n])
    mesh=bpy.data.meshes.new('Slab'+str(i))
    mesh.from_pydata(vs,[],fs);mesh.update();mesh.calc_loop_triangles()
    ob=bpy.data.objects.new(mesh.name,mesh);bpy.context.collection.objects.link(ob);ob.location.x=3*i
    tr=[list(t.vertices) for t in mesh.loop_triangles]
    assert len(tr)==2*len(vs)-4
    pieces.append([[[x,z,-y] for x,y,z in vs],tr])
(p/'slabs.json').write_text(json.dumps({'pieces':pieces}))
bpy.ops.wm.save_as_mainfile(filepath=str(p/'Slabs.blend'))
