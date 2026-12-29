"""Small Anvil/NBT helpers for court deployment; only target entity region is ever changed."""
from pathlib import Path
import datetime,sys,hashlib,io,zlib,struct,uuid,msvcrt,time,gzip
import nbtlib as n
from contextlib import contextmanager
tools=Path(__file__).resolve().parents[1]
sys.path.insert(0,str(tools))
import vfx_sandbox as safety
root=tools.parents[1]
world=root/'saves/Aurelia'
module=root/'gpt_gemini工作区/模组开发/malga'
qa=tools/'.work/malga'
dimpos=(864,-178)
def digest(p):return hashlib.sha256(p.read_bytes()).hexdigest()
@contextmanager
def worldlock():
    with (world/'session.lock').open('r+b') as f:
        f.seek(0);msvcrt.locking(f.fileno(),msvcrt.LK_NBLCK,1)
        try:yield
        finally:f.seek(0);msvcrt.locking(f.fileno(),msvcrt.LK_UNLCK,1)
def rawchunk(buf,i):
    entry=buf[i*4:i*4+4];start=int.from_bytes(entry[:3],'big')*4096
    if not start:return None
    size=int.from_bytes(buf[start:start+4],'big');record=buf[start:start+size+4]
    if start<8192 or size<=1 or len(record)!=size+4 or size>entry[3]*4096-4 or record[4] not in (1,2,3):raise ValueError('invalid or external Anvil record')
    return record
def unzip(raw):
    return {1:gzip.decompress,2:zlib.decompress,3:lambda x:x}[raw[4]](raw[5:])
def append(buf,i,record,stamp):
    count=(len(record)+4095)//4096
    assert count<=255 and len(buf)%4096==0
    start=len(buf)//4096
    buf[i*4:i*4+4]=start.to_bytes(3,'big')+bytes([count])
    buf[4096+i*4:4100+i*4]=stamp
    buf.extend(record.ljust(count*4096,b'\0'))
def rid(cx,cz):return (cx%32)+(cz%32)*32
def rname(cx,cz):return f'r.{cx//32}.{cz//32}.mca'
def uid(b):return str(uuid.UUID(bytes=struct.pack('>iiii',*(int(x) for x in b['UUID']))))
def skan():
    found=[]
    for folder in world.rglob('entities'):
        if not folder.is_dir() or folder.parent!=world and folder.parent.name not in ('DIM-1','DIM1') and 'dimensions' not in folder.parts:continue
        for path in folder.glob('r.*.*.mca'):
            buf=path.read_bytes()
            for i in range(1024):
                record=rawchunk(buf,i)
                if not record:continue
                raw=unzip(record)
                if b'malga:ashen_grand_duke' not in raw:continue
                tag=n.File.parse(io.BytesIO(raw))
                # Include passengers when checking uniqueness.
                def walk(items):
                    for b in items:
                        if str(b.get('id'))=='malga:ashen_grand_duke':found.append((path,i,b))
                        walk(b.get('Passengers',[]))
                walk(tag['Entities'])
    return found
def reborn(region,boss):
    cx,cz=dimpos;i=rid(cx,cz);before=region.read_bytes();buf=bytearray(before);rec=rawchunk(before,i)
    tag=n.File.parse(io.BytesIO(unzip(rec))) if rec else n.File({'DataVersion':n.Int(3465),'Position':n.IntArray([cx,cz]),'Entities':n.List[n.Compound]([])})
    assert tuple(tag['Position'])==dimpos
    prior=len(tag['Entities']);tag['Entities'].append(n.Compound(boss))
    f=io.BytesIO();tag.write(f);payload=b'\x02'+zlib.compress(f.getvalue());append(buf,i,len(payload).to_bytes(4,'big')+payload,int(time.time()).to_bytes(4,'big'))
    for j in range(1024):
        if j==i:continue
        assert before[4*j:4*j+4]==buf[4*j:4*j+4] and before[4096+4*j:4100+4*j]==buf[4096+4*j:4100+4*j]
    assert bytes(buf[8192:len(before)])==before[8192:]
    after=n.File.parse(io.BytesIO(unzip(rawchunk(buf,i))));assert len(after['Entities'])==prior+1 and uid(after['Entities'][-1])==uid(boss)
    return bytes(buf)
if __name__=='__main__':
    with safety.client_lock(tools/'.work/vfx_client_v2'),worldlock():
        print([(str(p.relative_to(world)),i,uid(b),float(b['Health'])) for p,i,b in skan()])
