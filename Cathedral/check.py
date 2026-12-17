import glob,zipfile,json,re,nbtlib as nb,numpy as np,io,zlib,hashlib
from pathlib import Path
world=Path('../saves/Aurelia')
def rec(d,k):
 p=int.from_bytes(d[k*4:k*4+3],'big')*4096
 if p:return d[p:p+4+int.from_bytes(d[p:p+4],'big')]
def parse(r):
 assert r[4]==2
 return nb.File.parse(io.BytesIO(zlib.decompress(r[5:])))
def filename(i):return f'r.{i}.-5.mca'
if __name__=='__main__':
 for i in [28,29]:
  d=(world/'region'/filename(i)).read_bytes()
  if i==28:
   old=(world/'backup_before_cloud_tree_city'/filename(i)).read_bytes()
   print('diff',sum(rec(old,k)!=rec(d,k) for k in range(1024)));d=old
  for j in range(4,23):
   print(-3072+j*16,''.join('.' if not (r:=rec(d,j*32+k)) else 'X' if len(r)>5500 else 'o' for k in range(32)))
  c=parse(rec(d,13*32+(28 if i==28 else 2)));print(c['Status'],c['DataVersion'],len(c['sections']),c['sections'][-1].keys())
 states={};loot={}
 for a in glob.glob('../*.jar')+glob.glob('../mods/*.jar'):
  with zipfile.ZipFile(a) as z:
   for n in z.namelist():
    if m:=re.fullmatch(r'assets/(.+?)/blockstates/(.+)\.json',n):
     try:states[':'.join(m.groups())]=json.loads(z.read(n))
     except:pass
    if m:=re.fullmatch(r'data/(.+?)/loot_tables/blocks/(.+)\.json',n):
     try:loot[':'.join(m.groups())]=json.loads(z.read(n))
     except:pass
 print(len(states),len(loot));json.dump(states,open('states.json','w'));json.dump(loot,open('loot.json','w'))
 for p in ['decorative_blocks','supplementaries','handcrafted','fantasyfurniture','mcwwindows','mcwfurnitures','mcwtrpdoors','farmersdelight','architects_palette']:
  print(p,' '.join(i.split(':')[1] for i in states if i.startswith(p+':') and re.search('^('+p+':)(spruce|daub|.*book_stack|.*roll|.*mug|.*bottle|.*pottery|.*lantern|.*globe|.*candle|stove|.*pie$|.*gable|gilded|.*clock|.*weather|.*chandelier)',i))[:460])
