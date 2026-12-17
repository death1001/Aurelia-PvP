from avoid import *
line=json.load(open(base/'line.json'))
for a,b in line:
 M.setdefault(region(a,b),{}).setdefault(ind(a,b),np.zeros((16,16),bool))[b%16,a%16]=1
with lock():
 for n in M:
  if not (bk/n).exists():copy(live/n,bk/n)
a=examine();print(len(set(map(tuple,line))&a));json.dump(list(a),open(base/'avoid.json','w'))
