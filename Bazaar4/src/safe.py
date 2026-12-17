from check import *
import os,msvcrt,shutil
backup=Path('rollback')
def lock():
 f=(world/'session.lock').open('r+b')
 msvcrt.locking(f.fileno(),msvcrt.LK_NBLCK,1)
 return f
def copy(a,b):
 t=b.with_suffix('.cloudtmp')
 assert not t.exists()
 shutil.copyfile(a,t);assert t.read_bytes()==a.read_bytes()
 os.replace(t,b)
if __name__=='__main__':
 with lock():
  backup.mkdir()
  for i in (28,29):
   n=filename(i);p=world/'region'/n;copy(p,backup/n);print(n,hashlib.sha256(p.read_bytes()).hexdigest())
  n=filename(28);b=world/'backup_before_cloud_tree_city'/n
  assert b.read_bytes()==(backup/n).read_bytes()
  copy(b,world/'region'/n)
  print('restored')
