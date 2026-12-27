"""Contact sheet of actual rendered framebuffer screenshots. Does not draw game content."""
from pathlib import Path
from PIL import Image,ImageDraw,ImageFont,ImageOps
import sys,hashlib
root=Path(sys.argv[1])
entries=[("plant","01 / 起手插戟"),("lift","02 / 君王升空"),("sun","03 / 黑日凝聚"),("warning","04 / 安全扇区"),("columns","05 / 天罚八柱"),("first","06 / 第一人称"),("impact","07 / 坍缩贯穿"),("wave","08 / 半球外扩"),("kneel","09 / 开甲反击窗")]
fonts=Path("C:/Windows/Fonts")
font=lambda size:ImageFont.truetype(str(fonts/"msyh.ttc"),size)
for mode in sorted(root.glob("g*")):
    shots=mode/"screenshots";out=Image.new("RGB",(1440,975),"#151322");draw=ImageDraw.Draw(out)
    draw.text((23,12),"蚀日君王  /  终焉·蚀日降临",font=font(31),fill="#fff0d1")
    draw.text((24,59),"PHASE 09     •     FORGE 1.20.1 + EPIC FIGHT     /     "+mode.name.upper()+"     /     实机截图",font=font(17),fill="#c4a77d")
    for i,(key,label) in enumerate(entries):
        f=shots/("ultimate-live-"+key+".png")
        if not f.is_file():continue
        x=16+(i%3)*473;y=105+(i//3)*284
        im=Image.open(f).convert("RGB");im.thumbnail((461,244),Image.Resampling.LANCZOS)
        out.paste(im,(x+(461-im.width)//2,y));draw.text((x+4,y+246),label,font=font(19),fill="#ede4cc")
    draw.text((24,949),"青白色扇区 = 安全方向  |  琥珀色同心环 = 分区边界  |  单次伤害仅发生在第 100 tick",font=font(15),fill="#aebbb8")
    out.save(root/("第九阶段-实机九宫格-"+mode.name+".jpg"),quality=92)
    files=sorted(shots.glob("ultimate-audit-*.png"))
    assert len(files)==140, (mode,len(files))
    # Each ordered tick retains its original size and hash. Make all-frame contact sheets for visual inspection.
    manifest=[];pages=[]
    for j,f in enumerate(files):
        assert f.stem.endswith(f"{j:03d}");im=Image.open(f).convert("RGB");manifest.append(f"{j:03d} {im.width}x{im.height} "+hashlib.sha256(f.read_bytes()).hexdigest())
        if j%35==0:pages.append(Image.new("RGB",(7*200,5*130),"#181620"))
        page=pages[-1];x=(j%7)*200;y=((j%35)//7)*130
        im.thumbnail((196,108),Image.Resampling.LANCZOS);page.paste(im,(x,y));ImageDraw.Draw(page).text((x+2,y+109),f"t{j:03d}",fill="#fff2ca")
    for j,p in enumerate(pages):p.save(root/(mode.name+f"-frames-{j*35:03d}-{34+j*35:03d}.jpg"),quality=91)
    (mode/"audit-manifest.txt").write_text("\n".join(manifest),encoding="utf-8")
html="""<!doctype html><html lang="zh-CN"><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>终焉蚀日降临｜实机验收</title>
<style>body{margin:auto;max-width:1100px;padding:1em;background:#16141d;color:#ece4db;font-family:system-ui}a{color:#98f0d1}img{width:100%;display:block;margin:.6em 0;background:#110f15}label{display:inline-block;margin:.3em}input{width:42vw;vertical-align:middle}small{color:#b9ada0}</style>
<h1>终焉·蚀日降临</h1><p>第九阶段 / Forge 1.20.1 + Epic Fight。九宫格为真实按键释放的关键帧；逐帧页为接收同一快照后在游戏内固定机位的重放。</p>
<label>画质 <select id="g"><option value="g1_fancy">Fancy</option><option value="g2_fabulous">Fabulous</option></select></label> <a id="n">开九宫格</a>　<a id="r">恢复后的实机原图</a>　<a id="h">原图校验表</a>
<div><label>演出 tick <input type="range" id="t" min="0" max="139" step="1" value="35"></label><output id="v"></output></div><img id="p" alt="所选 tick 游戏实机回放"><small>可用滑块或左右方向键查看。青白色表示安全方向；黄红色为危险边界。索引和图片放在一起，无需服务器。</small>
<script>const el=id=>document.getElementById(id),g=el('g'),t=el('t');function show(){let mode=g.value,num=String(t.value).padStart(3,'0');el('v').value=t.value+' / 139';el('p').src=mode+'/screenshots/ultimate-audit-'+num+'.png';el('n').href='第九阶段-实机九宫格-'+mode+'.jpg';el('r').href=mode+'/screenshots/ultimate-restored.png';el('h').href=mode+'/audit-manifest.txt';}g.onchange=t.oninput=show;show();</script></html>"""
(root/"index.html").write_text(html,encoding="utf-8")
