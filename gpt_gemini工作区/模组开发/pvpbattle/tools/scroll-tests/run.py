"""Run production policy tests with a Java 17+ JDK and no external dependencies."""
from pathlib import Path
import tempfile, subprocess, shutil, sys, json

root=Path(__file__).resolve().parents[2]
src=root/'src/main/java/pvp/pvpbattle'
assets=root/'src/main/resources/assets/pvpbattle'
props=['teleport_scroll','revival_scroll','binding_scroll','demon_scroll']
langs=[json.loads((assets/f'lang/{code}.json').read_text(encoding='utf-8')) for code in ['zh_cn','en_us']]
assert langs[0].keys()==langs[1].keys()
for id in props:
    assert all(d[f'item.pvpbattle.{id}'] and d[f'item.pvpbattle.{id}.hint'] for d in langs)
    assert json.loads((assets/f'models/item/{id}.json').read_text(encoding='utf-8'))=={'parent':'minecraft:item/generated','textures':{'layer0':f'pvpbattle:item/{id}'}}
# All literal user-facing keys, not just the two item registrations.
import re
handler='\n'.join((src/n).read_text(encoding='utf-8') for n in ['BattleScrolls.java','CombatScrolls.java'])
literal_keys=set('scroll.pvpbattle.'+n for n in re.findall(r'message\(\w+,"([a-z_]+)"\)',handler))
literal_keys.add('scroll.pvpbattle.revived')
assert all(literal_keys<=d.keys() for d in langs)
srcs=[src/'RaidRound.java',Path(__file__).with_name('RaidRoundTest.java'),src/'ScrollRules.java',Path(__file__).with_name('ScrollRulesTest.java'),src/'FollowerCleanupRules.java',Path(__file__).with_name('FollowerCleanupRulesTest.java')]
with tempfile.TemporaryDirectory() as out:
    if shutil.which('javac'):
        compiler=['javac']
    else:
        compiler=['java','-m','jdk.compiler/com.sun.tools.javac.Main']
    args=['-encoding','UTF-8','--release','17','-d',out,*map(str,srcs)]
    r=subprocess.run(compiler+args,capture_output=True,text=True)
    if r.returncode!=0 and ('release version 17 not supported' in r.stderr or 'release version 17 not supported' in r.stdout):
        print('Full --release 17 API signature table not installed; using -source 17 -target 17 (not a JDK 17 validation).',flush=True)
        args[2:4]=['-source','17','-target','17']
        subprocess.run(compiler+args,check=True)
    elif r.returncode:
        sys.exit(r.stderr or r.stdout)
    from struct import unpack
    assert unpack('>H',(Path(out)/'pvp/pvpbattle/ScrollRules.class').read_bytes()[6:8])[0]==61
    assert unpack('>H',(Path(out)/'pvp/pvpbattle/FollowerCleanupRules.class').read_bytes()[6:8])[0]==61
    subprocess.run(['java','-ea','-cp',out,'pvp.pvpbattle.RaidRoundTest'],check=True)
    subprocess.run(['java','-ea','-cp',out,'pvp.pvpbattle.ScrollRulesTest'],check=True)
    subprocess.run(['java','-ea','-cp',out,'pvp.pvpbattle.FollowerCleanupRulesTest'],check=True)
print('PASS class-file major 61; both languages, custom models. No Forge client/server is started by this test.')
