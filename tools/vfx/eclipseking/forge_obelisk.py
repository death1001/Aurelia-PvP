"""Blender Y-up obelisk. Reuse the court quad exporter without rebuilding other assets."""
from pathlib import Path
import ast
src=Path(__file__).with_name('forge_court.py')
tree=ast.parse(src.read_text('utf8'))
tree.body=tree.body[:next(i for i,n in enumerate(tree.body) if isinstance(n,ast.FunctionDef) and n.name=='save')+1]
exec(compile(tree,str(src),'exec'))
start()
for i in range(4):
 a=i*math.pi/2
 forge('Lancet',[(y,r*math.sin(a),r*math.cos(a),w,w) for y,r,w in [(0,.82,.005),(.72,.54,.22),(1.22,.5,.13),(6.7,.4,.09),(7.8,.61,.19),(9.7,.96,.002)]],4,[0,3,0,1],a)
for y in [.8,6.8]:
 forge('Cuff',[(y,0,0,.55,.55),(y+.14,0,0,.76,.76),(y+.25,0,0,.52,.52)],8,[3,0])
forge('Fang',[(y,0,0,r,r) for y,r in [(7.08,.001),(8,.32),(9.55,.001)]],6,[2,3])
save('obelisk')
