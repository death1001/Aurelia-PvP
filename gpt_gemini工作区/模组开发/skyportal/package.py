from pathlib import Path
import json,zipfile,hashlib
from PIL import Image
root=Path('.')
files=sorted([f for name in ('gradle','src') for f in Path(name).rglob('*') if f.is_file()]+[Path(n)for n in ('build.gradle','gradle.properties','settings.gradle','gradlew','gradlew.bat','generate_assets.py','Check.java','build-skyportal.bat','README.md')])
jar=Path('build/libs/skyportal-1.0.0.jar')
assert jar.read_bytes()==(Path('../../../mods')/jar.name).read_bytes()
with zipfile.ZipFile(jar) as z:
 assert z.testzip()==None
 for f in files:
  if f.suffix=='.png':Image.open(f).verify()
  if f.suffix=='.json':json.loads(f.read_text(encoding='utf8'))
  if str(f).startswith('src') and 'resources' in f.parts:assert z.read(f.relative_to('src/main/resources').as_posix())==f.read_bytes()
  if f.suffix=='.java' and f.name!='Check.java':assert 'sky/'+f.stem+'.class' in z.namelist()
out=['# Skyportal · 星轨之门完整工程','## 1. 完整项目目录树','```text','skyportal/']
seen=set()
for f in files:
 for i,v in enumerate(f.parts):
  if f.parts[:i+1] not in seen:out.append('  '*(i+1)+v+('/' if i<len(f.parts)-1 else ''));seen.add(f.parts[:i+1])
out+=['```','## 2. Gradle 与模组配置']
def code(f):
 out.extend(['### '+f.as_posix(),'```'+{'.java':'java','.json':'json','.py':'python','.gradle':'groovy','.toml':'toml'}.get(f.suffix,'text'),f.read_text(encoding='utf8').rstrip(),'```'])
for f in files:
 if f.suffix in ['.gradle','.properties','.toml','.mcmeta']:code(f)
out.append('## 3. 一键素材生成、模型和语言资源')
code(Path('generate_assets.py'))
for f in files:
 if f.suffix=='.json':code(f)
out.append('## 4. Java 完整源码')
for f in files:
 if f.suffix=='.java':code(f)
out.append('## 5. 打包和搭建')
code(Path('build-skyportal.bat'))
out.append(Path('README.md').read_text(encoding='utf8'))
Path('Skyportal完整工程.md').write_text('\n\n'.join(out),encoding='utf8')
with zipfile.ZipFile('Skyportal-source.zip','w',zipfile.ZIP_DEFLATED) as z:
 for f in files+[Path('Skyportal完整工程.md')]:z.write(f,'skyportal/'+f.as_posix())
with zipfile.ZipFile('Skyportal-source.zip') as z:assert z.testzip()==None
print(len(files),hashlib.sha256(jar.read_bytes()).hexdigest())
