from pathlib import Path
import sys,subprocess,json,uuid,os
tools=Path(__file__).resolve().parents[1]
sys.path.insert(0,str(tools))
import vfx_sandbox as safety
root=tools.parents[1]
base=tools/'.work/malga'
name='soak-'+uuid.uuid4().hex[:9]
out=base/name
out.mkdir()
sandbox=out/'runtime'
free=safety.budget(root,512*safety.MIB,20,1536)
safety.prepare_owned(root,sandbox,out)
print(out,flush=True)
try:
    with (out/'server.log').open('wb') as log:
        code=subprocess.call(['gradlew.bat','--offline','--console=plain','-PcombatTests','-PstressSuite='+name+'/runtime/saves/server','runGameTestServer'],cwd=root/'gpt_gemini工作区/模组开发/malga',stdout=log,stderr=subprocess.STDOUT,shell=True)
    sys.exit(code)
finally:
    size=safety.scan(sandbox)
    safety.clean_owned(root,sandbox)
    (out/'disk_postflight.json').write_text(json.dumps(dict(bytes=size,free=free,remaining=safety.scan(sandbox) if sandbox.exists() else 0)))
    safety.budget(root,size,20,1536)
