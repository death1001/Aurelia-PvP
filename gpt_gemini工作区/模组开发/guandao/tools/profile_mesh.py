from pathlib import Path
import json
mesh=json.loads(Path("src/main/resources/assets/guandao/models/item/held.json").read_text())["elements"]
s="package pvp.guandao.client;\nimport pvp.guandao.client.Dragon.V;\n// Blade edge and gold relief sampled from held.json in model space.\nfinal class Profile {\n"
for name,tag in [('EDGE','edge'),('RUNE','coiled dragon')]:
 s+='    static final V[] '+name+'={\n'
 for b in mesh:
  if b['name']!=tag:continue
  a,c=b['from'],b['to']
  x=c[0] if name=='EDGE' else (a[0]+c[0])/2
  s+='        new V(%.6f,%.6f,%.6f),\n'%((x-8)/16,((a[1]+c[1])/2-8)/16,(c[2]-8+.027)/16)
 s+='    };\n'
Path("src/main/java/pvp/guandao/client/Profile.java").write_text(s+'}\n')
