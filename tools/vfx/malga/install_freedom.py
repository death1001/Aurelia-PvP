"""0.7.1 -> 0.8.0. The user explicitly requested a single neutral respawn after defeating the old Duke."""
from court_vitality_check import *
import re,shutil,json,tomllib,zipfile,os
def checked():
    for mode in ('g1_fancy','g2_fabulous'):
        r=qa/'freedom-r3'/mode
        post=json.loads((r/'disk_postflight.json').read_text())
        text=(r/'client_launch.log').read_text(encoding='utf8',errors='replace')
        assert post['client_rc']==0 and post['ownership_marker_removed'] and not post['cleanup_error']
        assert all(w in text for w in ('hp=1200.0','[FREEDOM] verified','hit=0 hp=40.0','hit=1 hp=100.0','hit=2 hp=79.0')) and 'java.lang.AssertionError' not in text
    server=Path(sys.argv[1]).resolve()
    assert server.parent.parent==qa and server.name=='server.log'
    data=server.read_text(errors='replace')
    assert all(w in data for w in ('[MALGA PASS] natural seven skills + single phase','[MALGA PASS] all gone cleanup','BUILD SUCCESSFUL','1200.0/1200.0/1200.0/1200.0/1200.0','480 triggers'))
    return server.parent.name
def upgrade(text):
    # Preserve existing keys, comments, all unrelated server settings, including any post-deployment edits.
    before=tomllib.loads(text);wanted=tomllib.loads(text)
    for k,v in [('health',300),('perAdditionalPlayer',180),('healthCap',1024)]:
        assert wanted.pop(k)==v
        text,count=re.subn(r'(?m)(?:^[ \t]*#Range:[^\n]*\n)?^'+k+r'\s*=.*\n','',text);assert count==1
    for key,a,b in [('reverseDamage',4,12),('finisherDamage',6,18),('fissureDamage',2,6)]:
        assert wanted[key]==a;wanted[key]=b
        text,count=re.subn(r'(?m)^('+key+r'\s*=\s*)[\d.]+',lambda m:m[1]+str(b)+'.0',text);assert count==1
    for key,a,b in [('sweep',4,12),('chain',3,9),('hammer',7,21),('execution',6,18),('furnace',5,15),('pillars',5,15),('star',14,60)]:
        assert wanted[key]['damage']==a;wanted[key]['damage']=b
        text,count=re.subn(r'(?ms)(^\['+key+r'\][^\[]*?^\s*damage\s*=\s*)[\d.]+',lambda m:m[1]+str(b)+'.0',text);assert count==1
    assert tomllib.loads(text)==wanted
    return text
def install():
    proof=checked()
    jar=module/'build/libs/malga-0.8.0.jar'
    with zipfile.ZipFile(jar) as z:
        assert not z.testzip() and b'0.8.0' in z.read('META-INF/mods.toml') and 'pvp/malga/DukeVitality.class' in z.namelist()
        assert not any(re.search('Showcase|CombatChecks|pvp/probe/|gameteststructures',s) for s in z.namelist())
    boss=n.load(qa/'freedom-r3/g1_fancy/neutral.dat')
    assert boss['id']=='malga:ashen_grand_duke' and int(boss['PersistenceRequired'])==1 and float(boss['Health'])==1200 and not boss.get('NoAI',0) and not boss.get('returning',0) and int(boss['malgaVitalityVersion'])==1
    assert list(boss['Pos'])==[13824.5,-7,-2847.5] and list(boss['Rotation'])==[0,0]
    # Assign a fresh identity to the genuine neutral NBT exported by the tested shipping jar.
    boss['UUID']=n.IntArray(struct.unpack('>iiii',uuid.uuid4().bytes))
    old=root/'mods/malga-0.7.1.jar';new=old.with_name(jar.name)
    cfg=world/'serverconfig/malga-server.toml';region=world/'entities'/rname(*dimpos)
    backup=Path('D:/Aurelia-Backups')/('Malga-Freedom-'+datetime.datetime.now().strftime('%Y%m%d-%H%M%S'))
    with safety.client_lock(tools/'.work/vfx_client_v2'),worldlock():
        assert not safety.minecraft_clients() and list(old.parent.glob('malga-*.jar'))==[old] and digest(old)=='8f894ed5060bd3253c2623d900658d5b3f726778ebc3c357a735fd23f4f5d1ad'
        assert not skan(),'Another Duke appeared; do not respawn'
        cfgtext=upgrade(cfg.read_text(encoding='utf-8-sig'));newregion=reborn(region,boss)
        pending=[p.with_suffix(p.suffix+'.malga-pending') for p in (new,cfg,region)]
        assert not any(p.exists() for p in pending) and not new.exists()
        backup.mkdir(exist_ok=False,parents=True)
        for f in (old,cfg,region):
            shutil.copy2(f,backup/f.name);assert digest(f)==digest(backup/f.name)
        try:
            shutil.copyfile(jar,pending[0]);assert digest(jar)==digest(pending[0])
            pending[1].write_text(cfgtext,encoding='utf8',newline='\n');pending[2].write_bytes(newregion)
            for src,dst in zip(pending,(new,cfg,region)):os.replace(src,dst)
            old.unlink()
            assert digest(new)==digest(jar) and list(new.parent.glob('malga-*.jar'))==[new] and tomllib.loads(cfg.read_text(encoding='utf8'))==tomllib.loads(cfgtext)
            found=skan();assert len(found)==1 and found[0][0]==region and uid(found[0][2])==uid(boss) and float(found[0][2]['Health'])==1200
            data={'uuid':uid(boss),'installedJar':digest(new),'installedConfig':digest(cfg),'installedEntityRegion':digest(region),'backup':str(backup),'previous':{f.name:digest(backup/f.name) for f in (old,cfg,region)},'serverRun':proof,'slot':rid(*dimpos),'terrainOrPlayerWrite':False}
            (backup/'manifest.json').write_text(json.dumps(data,indent=2),encoding='utf8');print(json.dumps(data,indent=2))
        except BaseException:
            for f in (old,cfg,region):shutil.copy2(backup/f.name,f)
            for f in [new,*pending]:
                if f.exists():f.unlink()
            raise
if __name__=='__main__':install()
