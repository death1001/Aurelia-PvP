"""Optionally carry missing ORIGINAL client models/textures from a trusted existing pvploot JAR.
Usage: python carry_loot_assets.py OLD_PVPLOOT.jar NEW_PVPLOOT.jar NEW_OUTPUT.jar
Writes one new file only; never to either input. No classes or executable scripts copied from old.
"""
import argparse, hashlib, os, re, tempfile, zipfile
from pathlib import Path, PurePosixPath

parser=argparse.ArgumentParser(description=__doc__)
for name in ['old','new','output']:
    parser.add_argument(name,type=Path)
a=parser.parse_args()
src,patched,out=(p.resolve() for p in (a.old,a.new,a.output))
if src==patched or out in (src,patched) or out.exists():parser.error('Three distinct paths required. Output must not already exist.')
def safe_asset(name):
    parts=PurePosixPath(name).parts
    return (name.startswith('assets/pvploot/') and '\\' not in name and '..' not in parts and
            name.lower().endswith(('.json','.png','.mcmeta','.ogg')) and not name.endswith('/'))
def inspect(z):
    names=z.namelist()
    if len(set(names))!=len(names):raise ValueError('Duplicate ZIP members; refusing to process ambiguous archive.')
    if any(re.match(r'META-INF/[^/]+\.(?:SF|RSA|EC|DSA)$',n,re.I) for n in names):raise ValueError('Signed JAR: use a resource pack or ask the signer; do not strip signatures.')
    meta=z.read('META-INF/mods.toml').decode()
    if not re.search(r'^\s*modId\s*=\s*["\']pvploot["\']',meta,re.M):raise ValueError('Not a pvploot JAR.')
    return set(names)
with zipfile.ZipFile(src) as old,zipfile.ZipFile(patched) as new:
    previous,fresh=inspect(old),inspect(new)
    if 'pvp/pvploot/BonusScrollRoll.class' not in fresh:raise ValueError('New JAR is not the scroll-loot build.')
    extra=sorted(n for n in previous-fresh if safe_asset(n))
    if any(old.getinfo(n).file_size>32*1024**2 for n in extra) or sum(old.getinfo(n).file_size for n in extra)>128*1024**2:
        raise ValueError('Unexpectedly large asset set; inspect manually.')
    out.parent.mkdir(parents=True,exist_ok=True)
    fd,tmp=tempfile.mkstemp(dir=str(out.parent),suffix='.jar.tmp');os.close(fd)
    try:
        with zipfile.ZipFile(tmp,'w',compression=zipfile.ZIP_DEFLATED) as target:
            for info in new.infolist():target.writestr(info,new.read(info))
            for n in extra:target.writestr(n,old.read(n))
        with zipfile.ZipFile(tmp) as check:
            if check.testzip() or set(check.namelist())!=fresh|set(extra):raise ValueError('Output verification failed.')
        # Exclusive creation, even if another process chose the destination in the meantime.
        with open(tmp,'rb') as inp,open(out,'xb') as dst:
            import shutil
            shutil.copyfileobj(inp,dst)
    finally:
        if os.path.exists(tmp):os.unlink(tmp)
print('Copied',len(extra),'missing client assets. All new resources won conflicts. No game installation was modified.')
print(hashlib.sha256(out.read_bytes()).hexdigest(),out)
