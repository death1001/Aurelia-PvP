"""Print one Malga arenaLayout TOML entry, never edit a world."""
import argparse,math,re,json
p=argparse.ArgumentParser()
p.add_argument("dimension")
p.add_argument("center",nargs=3,type=float,metavar="XYZ")
p.add_argument("--radius",type=float,default=34)
p.add_argument("--angle",type=float,default=0,help="degrees from +X toward +Z")
p.add_argument("--arena",type=float,default=40,help="min(battleRadius,pillars.range)")
p.add_argument("--impact",type=float,default=40,help="min(battleRadius,star.range)")
p.add_argument("--width",type=float,default=1.6,help="pillarHalfWidth")
a=p.parse_args()
if not re.fullmatch(r'[a-z0-9_.-]+:[a-z0-9_./-]+',a.dimension):p.error("bad dimension")
if not all(math.isfinite(x) for x in [*a.center,a.radius,a.angle,a.arena,a.impact,a.width]):p.error("non-finite")
if not (0<a.arena<=96 and 0<a.impact<=96 and a.width>0 and .65*a.arena<=a.radius<=1.2*a.arena and a.radius+a.width+.6<a.impact):p.error("leave space for cover inside the impact radius")
x,y,z=a.center
def coord(x,y,z):
    if abs(y)>=4096 or max(abs(x),abs(z))>=29999984:p.error("out of bounds")
    return ",".join(f"{v:.6f}".rstrip("0").rstrip(".") for v in (x,y,z))
parts=[a.dimension,coord(x,y,z)]
for i in range(8):
    theta=math.radians(a.angle+i*45)
    parts.append(coord(x+a.radius*math.cos(theta),y,z+a.radius*math.sin(theta)))
print("arenaLayout = "+json.dumps(";".join(parts)))
