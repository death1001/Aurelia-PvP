from boundary import *
protect=set('urn rail ladder sculk_sensor sculk_shrieker sculk_catalyst chest spawner wall_torch oak_fence deepslate_tile_stairs'.split())
def examine():
 avoid=set()
 for n in M:
  d=(bk/n).read_bytes()
  for k,m in M[n].items():
   c=parse(rec(d,k))
   for s in c['sections']:
    if int(s['Y'])>20:continue
    b=s['block_states'];p=[str(t['Name']).split(':')[1] in protect for t in b['palette']]
    if any(p):
     for z,x in zip(*np.where(np.array(p)[unpack(b)].any(0))):avoid.add((int(c['xPos'])*16+int(x),int(c['zPos'])*16+int(z)))
 return avoid
if __name__=='__main__':
 a=examine();json.dump(list(a),open(base/'avoid.json','w'));print(len(a))
