"""Upgrade only the unchanged I–II map. Windows, run once from this checkout."""
from pathlib import Path
import hashlib,sys,msvcrt,shutil,datetime,subprocess
base=Path(__file__).resolve().parent
instance=base.parents[2]
save=instance/'saves/Aurelia'
source=base/'build'
previous=source/'before-detail'
def digest(p):
    with p.open('rb') as f:return hashlib.file_digest(f,'sha256').digest()
def check(a,b):
    for p in a.rglob('*'):
        if p.is_file() and p.name!='session.lock' and digest(p)!=digest(b/p.relative_to(a)):
            raise RuntimeError('File changed: '+str(p))
region=Path('dimensions/aurelia/training_ground/region')
entry=Path('datapacks/AureliaTraining/data/aurelia/functions/training/enter.mcfunction')
with (save/'session.lock').open('r+b') as lock:
    msvcrt.locking(lock.fileno(),msvcrt.LK_NBLCK,1)
    check(previous/region,save/region)
    check(save/region,previous/region)
    if digest(previous/entry)!=digest(save/entry):raise RuntimeError('Entry changed')
    subprocess.run([sys.executable,str(base/'verify.py')],check=True)
    backup=instance/'backups'/('Aurelia-before-detail-'+datetime.datetime.now().strftime('%Y%m%d-%H%M%S'))
    print('Backup',backup,flush=True)
    shutil.copytree(save,backup,ignore=shutil.ignore_patterns('session.lock'))
    check(save,backup)
    paths=[region/p.name for p in (source/region).glob('*.mca')]+[entry]
    applied=[]
    try:
        for p in paths:
            dest=save/p
            tmp=dest.with_suffix('.detail-new')
            with tmp.open('xb') as f:f.write((source/p).read_bytes())
            if digest(tmp)!=digest(source/p):raise RuntimeError('Copy failed')
            tmp.replace(dest)
            applied.append(p)
        check(source/region,save/region)
        subprocess.run([sys.executable,str(base/'verify.py'),str(save)],check=True)
        if digest(save/entry)!=digest(source/entry):raise RuntimeError('Entry mismatch')
    except BaseException:
        for p in applied:shutil.copy2(backup/p,save/p)
        raise
    print('Installed',len(applied),'files')

