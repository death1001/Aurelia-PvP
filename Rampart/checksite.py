from scan import *
for X,Z in [(13473,-3001),(15215,-2205)]:
 for z in range(Z//16-8,Z//16+9):
  s=''
  for x in range(X//16-9,X//16+10):
   r=rec((world/'region'/region(x*16,z*16)).read_bytes(),ind(x*16,z*16))
   if not r:s+=' ';continue
   u=zlib.decompress(r[5:])
   s+='X' if b'minecraft:full' not in u else '#' if any(k in u for k in (b'_planks',b'_stairs',b'brushable_block',b'minecraft:furnace',b'white_carpet',b':rope',b'cobblestone_wall',b'minecraft:chest',b'farmland')) else '.'
  print(z*16,s)
 print((X//16-9)*16)
