"""Contact sheet from native, uncropped client framebuffer captures, with a zoomable role detail crop."""
from pathlib import Path
from PIL import Image,ImageDraw,ImageFont
import sys
root=Path(sys.argv[1]);out=Path(sys.argv[2]);font=Path("C:/Windows/Fonts/msyh.ttc")
def f(n):return ImageFont.truetype(str(font),n)
cases=[("01-crown","Ⅰ · 辉日君王","加冕 / 八枚日权"),("03-cooldown","Ⅱ · 技能释放","改绑 K / 冷却遮罩"),("04-core","核心暴露","失衡窗口"),("05-domain","王的领域","领域存续倒计时"),("06-hunter","讨伐视角","共享生命 / 韧性 / 方位"),("07-danger","终焉警报","危险区域与冲击倒计时")]
canvas=Image.new("RGB",(1500,1090),"#16151b");d=ImageDraw.Draw(canvas);d.text((28,15),"蚀日君王  /  战斗界面",font=f(35),fill="#f6daa0");d.text((29,68),"CHAPTER X     ·     MINECRAFT / FORGE 1.20.1     ·     实机画面 / 联机视角由服务端测试名册驱动",font=f(18),fill="#caac82")
for i,(file,title,sub) in enumerate(cases):
 x=24+(i%2)*737;y=115+(i//2)*312
 mode=1 if i<3 else 2
 fp=next((root/f"mode{mode}").rglob(f"hud-{file}.png"));im=Image.open(fp).convert("RGB")
 # HUD detail dominates instead of six tiny, unreadable full-size screenshots.
 crop=im.crop((im.width*.23,im.height*.035,im.width*.77,im.height*(.40 if mode==1 else .43)))
 if file=="03-cooldown":crop=im.crop((im.width*.30,im.height*.660,im.width*.70,im.height*.866))
 crop.thumbnail((707,245));canvas.paste(crop,(x+(707-crop.width)//2,y+43));d.rectangle((x,y,x+708,y+1),fill="#97764d")
 d.text((x+4,y+6),title,font=f(21),fill="#ffe5ae");d.text((x+190,y+8),sub,font=f(17),fill="#cebfaf")
d.text((28,1058),"界面局部裁切放大；原始截图保留完整第一人称视野。",font=f(16),fill="#a7998a")
canvas.save(out,quality=91)