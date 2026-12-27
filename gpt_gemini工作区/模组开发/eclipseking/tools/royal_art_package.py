"""Portable release plus the exact small visual source delta, not a copy of the PvP repository."""
from pathlib import Path
import argparse,hashlib,zipfile,tarfile
ap=argparse.ArgumentParser();ap.add_argument('qa',type=Path);args=ap.parse_args()
mod=Path(__file__).resolve().parents[1];out=args.qa/'deliver';out.mkdir(exist_ok=True)
jar=mod/'build/libs/eclipseking-0.10.1.jar'
doc=mod/'王权特效-0.10.1实测记录.md';assert doc.exists()
with tarfile.open(mod/'run/pre-vfx-0.10.1/source-before.tar') as t:
 before={m.name.replace(chr(92),'/').removeprefix('./'):hashlib.sha256(t.extractfile(m).read()).digest() for m in t.getmembers() if m.isfile()}
src=[f for f in (mod/'src').rglob('*') if f.is_file()]
src=[f for f in src if before.get(f.relative_to(mod).as_posix())!=hashlib.sha256(f.read_bytes()).digest()]
extra=[mod/'build.gradle',mod/'tools/royal_art_trial.py',mod/'tools/royal_art_receipt.py',mod/'tools/royal_art_package.py',*mod.glob('verify*.ps1')]
pack=out/'蚀日君王-0.10.1-视觉重制-Forge1.20.1.zip'
with zipfile.ZipFile(pack,'w',zipfile.ZIP_DEFLATED,compresslevel=6) as z:
 z.write(jar,jar.name)
 z.writestr('安装说明.txt','只将根目录 eclipseking-0.10.1.jar 替换进 mods；先备份原 JAR，不要两个同名模组并存。源码差量只能叠加在阶段十本地 0.10.0 的完整工程上。未直接安装或提交 Git。\nSHA256: '+hashlib.sha256(jar.read_bytes()).hexdigest()+'\n')
 for f in sorted(mod.glob('王权特效-0.10.1*.md')):z.write(f,'docs/'+f.name)
 for f in sorted(out.glob('*.jpg')):z.write(f,'preview/'+f.name)
 for f in sorted(set(src+extra)):z.write(f,'local_source_delta/'+f.relative_to(mod).as_posix())
with zipfile.ZipFile(pack) as z:assert not z.testzip()
print(pack,pack.stat().st_size,hashlib.sha256(pack.read_bytes()).hexdigest())
