"""Draw original replaceable 32px icons; run from the project root."""
from pathlib import Path
from PIL import Image,ImageDraw
root=Path('src/main/resources/assets/excalibur/textures')
for n in ['item/excalibur','gui/wind','gui/avalon','gui/light']:
 p=root/(n+'.png');p.parent.mkdir(parents=True,exist_ok=True)
 im=Image.new('RGBA',(32,32));d=ImageDraw.Draw(im)
 if n.startswith('item'):
  d.polygon([(7,21),(24,4),(30,1),(27,9),(11,25)],fill='#93b8c4',outline='#27374c')
  d.line([(9,22),(28,4)],fill='#fff9dc',width=2)
  d.line([(8,22),(3,28)],fill='#192640',width=4);d.line([(8,23),(3,28)],fill='#385885',width=2)
  d.line([(5,16),(6,20),(12,26),(17,26)],fill='#e8b748',width=3);d.rectangle((1,28,4,31),fill='#ecc359')
 elif n.endswith('wind'):
  for j in [0,5,10]:d.arc((1,1+j,30,18+j),8,166,fill='#91dfe5',width=2)
 elif n.endswith('avalon'):
  d.polygon([(5,5),(15,2),(26,5),(24,20),(16,29),(7,20)],fill='#2d5374',outline='#f8ca52',width=2);d.line([(16,7),(16,24)],fill='#f8ca52',width=2)
 else:
  d.polygon([(1,28),(10,19),(27,3),(30,2),(25,11),(13,22)],fill='#f1b445');d.line([(4,27),(28,5)],fill='#ffffea',width=2)
 im.save(p)
