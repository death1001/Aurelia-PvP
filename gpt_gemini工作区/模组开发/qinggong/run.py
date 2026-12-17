from pathlib import Path
import shutil,json,subprocess
r=Path.cwd()
s=r/'qinggong/smoke'
s.mkdir(exist_ok=True)
lib=r.parents[1]/'libraries'
j=json.loads(next(r.glob('1*.json')).read_bytes())
cp=[]
for l in j['libraries']:
 n=l['name']
 if 'natives-' in n and not n.endswith('natives-windows') or 'objc' in n:continue
 a=n.split(':')
 p=lib/l.get('downloads',{}).get('artifact',{}).get('path',a[0].replace('.','/')+'/'+a[1]+'/'+a[2]+'/'+ '-'.join(a[1:])+'.jar')
 if p.exists():cp.append(str(p))
 else:print('missing',n)

for folder in ['mods','global_packs']:
 if not (s/folder).exists():shutil.copytree(r/folder,s/folder)
shutil.copy2(r/'qinggong/build/libs/qinggong-1.0.0.jar',s/'mods')
args=['-Xmx4G','-Xms512M','-XX:ActiveProcessorCount=6','-Dfml.earlyprogresswindow=false']
for a in j['arguments']['jvm']:
 if type(a)==str:args.append(a.replace('${classpath}',';'.join(cp)).replace('${library_directory}',str(lib)).replace('${classpath_separator}',';').replace('${natives_directory}',str(s)).replace('${launcher_name}','test').replace('${launcher_version}','1'))
args+=[j['mainClass'],'--username','JumpTester','--version','1.20.1','--gameDir',str(s),'--assetsDir',str(lib.parent/'assets'),'--assetIndex','5','--uuid','3896e3ab298f4c648d3a33409cb637ad','--accessToken','0','--userType','legacy','--versionType','release','--width','640','--height','480']+j['arguments']['game'][-10:]
(s/'options.txt').write_text('version:3465\nonboardAccessibility:false\npauseOnLostFocus:false\nrenderDistance:4\nsimulationDistance:5\nsoundCategory_master:0.0\nmaxFps:60\n')
with open(s/'probe.log','wb') as f:
 p=subprocess.Popen([r'D:\我的世界\Java\java17\bin\java.exe']+args,cwd=s,stdout=f,stderr=f,creationflags=subprocess.CREATE_NO_WINDOW)
 print(p.pid,flush=True)
 p.wait()



