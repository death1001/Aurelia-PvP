from pathlib import Path
import sys,json,hashlib
p=Path(__file__).resolve().parents[4]/'tools/vfx/.work/eclipseking/solarIV'/sys.argv[1]
modes=['g1_fancy','g2_fabulous']
frames=[('12','升空 · 冠印与失重',0),('55','黑日 · 曲面裂纹',1),('45','世界方向天穹 · 遮日',0),
 ('67','第一人称 · 蓄能',1),('84','敕令柱 · 金属骨架与流芯',0),('93','八柱 · 合围',1),
 ('96','最后六拍 · 收缩',0),('99','结算前一刻',1),('100','三档同亮',0),('100','三档同亮',1),
 ('fp100','第一人称 · 爆发',0),('fp100','第一人称 · 爆发',1),('106','破壳与低亮度余波',1),('122','归地',0),
 ('151','域内 · 赤日',1),('176','领域边界 · 内侧',0),('205','领域边界 · 外侧',1),
 ('224','灼印 · 本地模拟目标',0),('348','熄灭中',1),('368','天色恢复',0)]
html="""<!doctype html><html lang=zh-CN><meta charset=utf-8><meta name=viewport content="width=device-width,initial-scale=1">
<title>蚀日君王 · 日蚀终焉</title><style>
body{margin:4vw auto;background:#130e16;color:#f6ead7;font:16px system-ui;max-width:1550px;padding:0 4vw}h1{font:700 clamp(32px,5vw,64px) serif;color:#f7bf6a;margin-bottom:12px}main{display:grid;grid-template-columns:repeat(auto-fit,minmax(min(500px,100%),1fr));gap:28px}figure{margin:0}a{color:#ffc472}p{line-height:1.8}img{width:100%;display:block}figcaption{padding:12px 0}small{float:right;color:#f8b885}table{border-collapse:collapse;margin-bottom:2em}td,th{padding:8px 12px;border-bottom:1px solid #574439;text-align:right}div{overflow:auto}
</style><h1>日蚀终焉</h1><p>蚀日君王 1.0.6　 /　第四阶段　 /　无光影 Forge 1.20.1<br>
点击查看原始截图。第 100 tick 在三维半径 8、20、30 格同时结算，随后为领域。224t 示意图由测试端临时填入一个灼印位置，未进行真人对战。</p>"""
for mode in modes:
 html+=f'<p>{mode[3:].title()}　<a href="{mode}/frames.csv">逐帧 CSV</a>　<a href="{mode}/stats.json">帧时间统计</a>　<a href="{mode}/client_launch.log">运行日志</a></p>'
html+='<div><table><tr><th>画质</th><th>场景</th><th>帧数</th><th>中位 ms</th><th>P95 ms</th><th>P99 ms</th><th>平均 FPS</th></tr>'
for mode in modes:
 stats=json.loads((p/mode/'stats.json').read_text())
 for name,title in zip(['idle','single','repeat','peak','restored'],['空场','单次','连续十次','爆发','恢复']):
  v=stats[name]
  html+=f'<tr><td>{mode[3:].title()}</td><td>{title}</td><td>{v["frames"]}</td>'+''.join(f'<td>{v[k]:.2f}</td>' for k in ('median_ms','p95_ms','p99_ms','fps'))+'</tr>'
html+='</table></div><main>'
hashes=[]
for stem,title,i in frames:
 file=(stem if stem.startswith('fp') else 'r'+stem)+'.png'
 url=modes[i]+'/screenshots/'+file
 hashes.append(hashlib.sha256((p/url).read_bytes()).hexdigest()+'  '+url)
 html+=f'<figure><a href="{url}"><img src="{url}" alt="{title}"></a><figcaption><small>{modes[i][3:].title()}</small>{stem.removeprefix("fp")} t　{title}</figcaption></figure>'
(p/'index.html').write_text(html+'</main></html>',encoding='utf8')
(p/'frames.sha256').write_text('\n'.join(hashes)+'\n')
