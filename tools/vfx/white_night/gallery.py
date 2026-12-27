from pathlib import Path
import json
out=Path(__file__).resolve().parents[1]/'.work/white_night'
run=out/'run4'
modes=['g1_fancy','g2_fabulous']
files=sorted(p.name for p in (run/modes[0]/'screenshots').glob('*.png'))
labels='偏锋斩 白隙·预警 白隙·穿身 折光步·换位 折光步·斜斩 掠月 逆星 断昼 白夜反刃·格挡 白夜反刃·反击 星轨剑阵·落剑 星轨剑阵·穿梭 御剑逐星 圣骸解放·展翼 圣骸解放·拔剑 贯星·合剑 贯星·突进 无明六闪·起势 无明六闪·锁痕 无明六闪·收剑 第一人称·切入 第一人称·贴身 第三人称·自主对战'.split()
assert len(files)==len(labels)==23
for mode in modes:
    base=run/mode
    assert files==sorted(p.name for p in (base/'screenshots').glob('*.png'))
    log=(base/'client_launch.log').read_text('utf-8',errors='replace')
    for tag in ['wall z=6.5 hp=500.0 edge=0','hit z=-3.5 hp=493.112 edge=1','guard clip=GUARD_COUNTER edge=2 hp=1000.0','reset clip=DORMANT_IDLE edge=0 volley=-1 path=null','clip=RIFT','clip=PHASE_TRANSITION phase=2']:
        assert tag in log,(mode,tag)
    print(mode,len(files),'shots, AI and collision checks OK')
html="""<!doctype html><html lang="zh"><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>白夜 · 圣骸骑士 | 实机镜头</title>
<style>
*{box-sizing:border-box}body{background:#091120;color:#e9f5ff;font:16px/1.7 system-ui;margin:0 auto;max-width:1500px;padding:3vw}
small,b{color:#efc47b;letter-spacing:.12em}h1{font-weight:500;font-size:clamp(26px,4vw,54px);margin:8px 0}p{color:#9fb4cc;margin:5px 0 22px}nav{position:sticky;top:0;display:flex;gap:6px;background:#091120ee;padding:12px 0;z-index:1}
button{border:1px solid #2c4162;border-radius:6px;background:#111f34;color:#cde6ff;cursor:pointer;padding:9px 15px}button.active{background:#9fe2ff;color:#102442}
main{display:grid;grid-template-columns:repeat(auto-fit,minmax(min(100%,520px),1fr));gap:25px 18px}
figure{margin:0}img{width:100%;border-radius:6px;display:block}figcaption{padding:8px 0}b{margin-right:14px}main.pair{grid-template-columns:1fr 1fr}figure.hero{grid-column:1/-1}figure.hero img{max-width:854px}a{color:#9bdcff}
</style>
<small>AURELIA　/　WHITE NIGHT　　02</small><h1>白夜 · 圣骸骑士</h1>
<p>Forge 1.20.1　·　无光影　·　854 × 480　·　隔离测试场<br>同一招式在两次启动中独立拍摄，游戏帧可能略有偏移。点击任一镜头查看原图。</p>
<nav><button onclick="show(0)">高品质</button><button onclick="show(1)">极佳</button><button onclick="show(2)">并排对照</button></nav><main></main>
<p>红色目标描边来自整合包的锁定显示。截图包含创意观察、近身及第三人称，未使用正式存档。</p>
<script>
const files=FILES,labels=LABELS,dirs=['g1_fancy','g2_fabulous']
function show(which){
document.querySelectorAll('button').forEach((b,i)=>b.classList.toggle('active',i===which))
let main=document.querySelector('main');main.className=which===2?'pair':'';main.innerHTML=''
for(let i of [13,6,16,19,...files.map((_,i)=>i).filter(i=>![13,6,16,19].includes(i))]){
for(let m of (which===2?[0,1]:[which])){
let url='run4/'+dirs[m]+'/screenshots/'+files[i]
main.insertAdjacentHTML('beforeend','<figure><a target="_blank" href="'+url+'"><img src="'+url+'" alt="'+labels[i]+'"></a><figcaption><b>'+String(i+1).padStart(2,'0')+'</b>'+labels[i]+'　'+['高品质','极佳'][m]+'</figcaption></figure>')
}}}
show(2)
</script></html>"""
(out/'index.html').write_text(html.replace('FILES',json.dumps(files)).replace('LABELS',json.dumps(labels,ensure_ascii=False)),encoding='utf8')
