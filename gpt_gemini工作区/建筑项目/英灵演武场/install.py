"""Install additive world files only while the Windows save lock is available."""
from pathlib import Path
import msvcrt, datetime, shutil, hashlib, subprocess,sys
base=Path(__file__).resolve().parent
instance=base.parents[2]
save=instance/'saves/Aurelia'
source=base/'build'
guard=save/'datapacks/AlbaHall/data/alba/functions/guard.mcfunction'
paths=['datapacks/AureliaTraining','dimensions/aurelia/training_ground']
def digest(p):
    with p.open('rb') as f:return hashlib.file_digest(f,'sha256').digest()
def check(a,b):
    for p in a.rglob('*'):
        if p.is_file() and p.name!='session.lock':
            if digest(p)!=digest(b/p.relative_to(a)):raise RuntimeError(p)
with (save/'session.lock').open('r+b') as lock:
    msvcrt.locking(lock.fileno(),msvcrt.LK_NBLCK,1)
    if any((save/d).exists() for d in paths):raise RuntimeError('Existing training world or pack. No overwrite.')
    old=guard.read_bytes()
    key=b'execute unless entity @s[tag=al_ok] run function alba:back'
    if old.count(key)!=1 or b'training_ground' in old:raise RuntimeError('Unexpected lobby guard')
    updated=old.replace(key,b'execute if dimension aurelia:training_ground run tag @s add al_ok\n'+key)
    subprocess.run([sys.executable,str(base/'verify.py')],check=True)
    marker=source/'last_backup.txt'
    backup=instance/'backups'/('Aurelia-pre-training-'+datetime.datetime.now().strftime('%Y%m%d-%H%M%S'))

    if '--reuse' in sys.argv:
        backup=Path(marker.read_text(encoding='utf8'))
        assert backup.parent==instance/'backups' and backup.is_dir()
    else:
        shutil.copytree(save,backup,ignore=shutil.ignore_patterns('session.lock'))
    print('Checking backup',backup,flush=True)
    check(save,backup)
    marker.write_text(str(backup),encoding='utf8')
    if '--backup-only' in sys.argv:sys.exit(0)
    for d in paths:
        shutil.copytree(source/d,save/d)
        check(source/d,save/d)
    tmp=guard.with_suffix('.training.tmp')
    with tmp.open('xb') as f:f.write(updated)
    tmp.replace(guard)
    assert guard.read_bytes()==updated
    subprocess.run([sys.executable,str(base/'verify.py'),str(save)],check=True)
    print('Installed, guard checked, backup verified.')


