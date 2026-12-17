from lobby import *
pack=root/'AlbaHall'
def file(name,v):
 t=pack/name;t.parent.mkdir(exist_ok=True,parents=True);t.write_text(v if isinstance(v,str) else J(v),encoding='utf8')
def J(v):return json.dumps(v,ensure_ascii=False,separators=(',',':'))
def fn(name,*lines):file('data/alba/functions/'+name+'.mcfunction','\n'.join(filter(None,lines))+'\n')
file('pack.mcmeta',{'pack':{'pack_format':15,'description':'白昼圣殿 | 集结与启程'}})
for t in ['load','tick']:file('data/minecraft/tags/functions/'+t+'.json',{'values':['alba:'+t]})
def msg(t,c='gold'):return J(dict(text=t,color=c))
def tell(t):return 'tellraw @s '+msg(t)
def run(cond,cmd):return f'execute {cond} run {cmd}'
def setv(k,v):return f'scoreboard players set {k} alba {v}'
def match(k,v):return f'if score {k} alba matches {v}'
home='execute in minecraft:overworld run tp @s 13680.5 75 -2335.5 180 -8'
host='@s[nbt={UUID:[I;'+','.join(str(int(i)) for i in nb.load(root/'level.dat')['Data']['Player']['UUID'])+']}]'
teams=['赤焰','苍蓝','翠影','星辉'];colors=['red','aqua','green','light_purple']
load=['scoreboard objectives add alba dummy','scoreboard objectives add al_pick trigger','scoreboard objectives add al_exit minecraft.custom:minecraft.leave_game','scoreboard objectives add al_hud dummy','scoreboard objectives setdisplay sidebar al_hud','scoreboard players add #state alba 0','scoreboard players add #round alba 0','scoreboard players add #clock alba 0',run(match('#state',1),'function alba/cancel'),'function alba/hud']
fn('load',*load)
door='13670 75 -2148 13690 106 -2148 '
fn('gate',*[run('if loaded 13670 75 -2148 if loaded 13690 75 -2148 '+match('#state',v),'fill '+door+cmd) for v,cmd in [('0..1','minecraft:barrier replace minecraft:air'),(2,'minecraft:air replace minecraft:barrier')]])
fn('hud',*[run(match('#state',i),'scoreboard objectives modify al_hud displayname '+msg('✦ 白昼圣殿 · '+t)) for i,t in enumerate(['集结','倒计时','已启程'])],'function alba/gate')
def display(x,y,z,typ,tags,body):
 return f'summon minecraft:{typ} {x+.5} {y} {z+.5} '+'{Tags:'+J(['al_ui',*tags])+',Invulnerable:1b,'+body+'}'
def textui(x,y,z,tag,t,size):
 return display(x,y,z,'text_display',[tag],f"""billboard:"center",brightness:{{block:15,sky:15}},shadow:1b,background:805306368,view_range:0.7f,line_width:240,text:'{J(t)}',transformation:{{scale:[{size}f,{size}f,{size}f],translation:[0f,0f,0f],left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f]}}""")
ui=[]
for i,(dx,dz,name,color,item,_) in enumerate(sites,1):
 x,z=X+dx,Z+dz;tag='al_btn'+str(i)
 body=[display(x,76.8,z,'interaction',[tag,'al_hit'],'width:1.9f,height:2.3f,response:1b'),display(x,77.85,z,'item_display',['al_icon'],f'item:{{id:"minecraft:{item}",Count:1b}},brightness:{{block:15,sky:15}},billboard:"vertical"'),textui(x,78.8,z,'al_label',[dict(text='✦ '+name+' ✦',color=color,bold=True),dict(text='\n'+('右键悬浮圣物' if i<6 else '尚未开放'),color='white')],1.45)]
 fn('make'+str(i),*body)
 ui.append(run(f'if loaded {x} 75 {z} unless entity @e[tag={tag},limit=1]','function alba:make'+str(i)))
 fn('click'+str(i),run('on target at @s if entity @s[type=player,gamemode=!spectator,distance=..6] '+match('#state','0..1'),'function alba:act'+str(i)),'data remove entity @s interaction')
score=lambda k:dict(score=dict(name=k,objective='alba'))
banner=[dict(text='✦ 白昼圣殿 ✦\n',color='gold',bold=True),dict(text='已准备  ',color='white'),score('#ready'),dict(text=' / '),score('#all')]
ui.append(run('if loaded 13680 75 -2346 unless entity @e[tag=al_banner,limit=1]',textui(X,81,Z-10,'al_banner',banner,2.3)))
ui.append("data modify entity @e[tag=al_banner,limit=1] text set value '"+J(banner)+"'")
ring=[display(X,85,Z,'item_display',['al_sun'],'item:{id:"minecraft:sunflower",Count:1b},billboard:"vertical",brightness:{block:15,sky:15},transformation:{scale:[3f,3f,3f],translation:[0f,0f,0f],left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f]}')]
for j in range(16):
 t=j*math.pi/8
 ring.append(display(round(X+2.6*math.cos(t),3),round(85+2.6*math.sin(t),3),Z,'item_display',['al_gem'],'item:{id:"minecraft:'+('gold_nugget' if j%2 else 'prismarine_crystals')+'",Count:1b},billboard:"center",brightness:{block:15,sky:15}'))
fn('ring',*ring)
fn('names',*[run(match('#state',v),"data modify entity @e[tag=al_label,x=13680,y=79,z=-2356,distance=..3,limit=1] text set value '"+J(dict(text=t,color='gold',bold=True))+"'") for v,t in [('0','✦ 开始游戏 ✦ · 右键金星'),('1','✦ 启程倒计时 ✦'),('2','✦ 已启程 · 房主重置 ✦')]])
fn('ui',*ui,'function alba/names','execute if loaded 13680 75 -2336 unless entity @e[tag=al_sun,limit=1] run function alba:ring','execute as @e[tag=al_icon] at @s run particle minecraft:end_rod ~ ~ ~ 0.25 0.25 0.25 0.005 1')
fn('act1', 'function alba/menu')
def button(t,i,c):return dict(text='  ['+t+'] ',color=c,clickEvent=dict(action='run_command',value=f'/trigger al_pick set {i}'))
fn('menu',tell('选择小队 · 每队最多四名在线成员'),*['tellraw @s '+J([button(t,i,colors[i-1]),dict(selector='@a[tag=al_t'+str(i)+']')]) for i,t in enumerate(teams,1)],'tellraw @s '+J(button('退出小队',5,'gray')))
fn('leave',*['tag @s remove al_t'+str(i) for i in range(1,5)],'tag @s remove al_ready')
fn('count',*[f'execute store result score #{k} alba if entity @a[gamemode=!spectator{v}]' for k,v in [('all',''),('ready',',tag=al_ready')]+[(str(i),',tag=al_t'+str(i)) for i in range(1,5)]],*[f'scoreboard players operation {label} al_hud = #{k} alba' for label,k in zip(['§f在线人数','§a已经准备','§c赤焰小队','§b苍蓝小队','§2翠影小队','§d星辉小队'],['all','ready',1,2,3,4])])
for i,t in enumerate(teams,1):
 fn('join'+str(i),'function alba/leave',f'tag @s add al_t{i}',tell('已加入'+t+'小队，请重新准备。'),'function alba/count')
fn('pick','function alba/count',*[run(f'if score @s al_pick matches {i} '+match('#'+str(i),v),cmd) for i in range(1,5) for v,cmd in [('4..',tell('该队已满。')),('..3','function alba/join'+str(i))]],run('if score @s al_pick matches 5','function alba/leave'),run('if score @s al_pick matches 5',tell('已退出小队。')))
fn('act2','function alba/leave','function alba/count',setv('#min',4),*[f'scoreboard players operation #min alba < #{i} alba' for i in range(1,5)],'tag @e[tag=al_pool] remove al_pool',*[run(f'if score #{i} alba = #min alba '+match('#min','..3'),f'tag @e[tag=al_btn{i}] add al_pool') for i in range(1,5)],'tag @e[tag=al_pool,sort=random,limit=1] add al_draw',*[run(f'if entity @e[tag=al_draw,tag=al_btn{i}]',f'function alba/join{i}') for i in range(1,5)],'tag @e[tag=al_draw] remove al_draw',run(match('#min',4),tell('所有小队均已满。')))
fn('act3',tell('✦ 奥瑞利亚 · 启程指南'),tell('一  左右蓝紫祭坛可选队或随机分配。也可独自启程。'),tell('二  使用已有技能树发展角色。绿色祭坛切换准备。'),tell('三  全员准备后房主右键北侧金星，五秒后南门开放。'),tell('四  离队、换队或退出会取消准备。训练场暂未开放。'),'function alba/menu')
fn('act4','tag @s remove al_was','execute if entity @s[tag=al_ready] run tag @s add al_was','execute unless entity @s[tag=al_was] run tag @s add al_ready','execute if entity @s[tag=al_was] run tag @s remove al_ready','playsound minecraft:block.amethyst_block.chime player @s ~ ~ ~ 1 1','particle minecraft:happy_villager ~ ~1 ~ 0.45 0.6 0.45 0 15','function alba/status')
for i in [6,7]:fn('act'+str(i),tell('圣物仍在封印中，暂未开放。'))
fn('status','title @s actionbar '+J([dict(text='✦ ',color='gold')]+[dict(selector=f'@s[tag=al_t{i}]',color=colors[i-1],extra=[dict(text=' · '+t+'  ')]) for i,t in enumerate(teams,1)]+[dict(text='准备状态见侧栏')]))
fn('status',*[run('if entity @s['+('tag=al_t'+str(i) if i else ','.join('tag=!al_t'+str(j) for j in range(1,5)))+',tag='+r+'al_ready]','title @s actionbar '+msg(t+'  |  '+('未准备' if r else '已准备'),'yellow' if r else 'green')) for i,t in enumerate(['自由冒险者']+teams) for r in ['','!']])
fn('act5','function alba/count',run('unless entity '+host,tell('仅存档房主可以启程。')),run('unless score #ready alba = #all alba',tell('还有冒险者尚未准备。')),run('if entity '+host+' if score #ready alba = #all alba '+match('#state',0),'function alba/begin'))
fn('begin',setv('#state',1),setv('#timer',101),'scoreboard players operation #start alba = #all alba','function alba/hud')
fn('cancel',setv('#state',0),'title @a clear','tellraw @a '+msg('集结状态改变，倒计时已取消。'),'function alba/hud')
fn('launch','execute as @a run function alba/status',setv('#state',2),'function alba/hud','title @a title '+msg('✦ 圣门已开启 ✦'),'tellraw @a '+msg('向南穿过礼拜堂，从正门出发。'),'execute as @a at @s run playsound minecraft:block.beacon.activate player @s ~ ~ ~ 1 1','tag @a remove al_ready')
fn('timer','scoreboard players remove #timer alba 1',*[run(match('#timer',i*20),s) for i in range(5,0,-1) for s in ['title @a times 0 18 2','title @a title '+msg(str(i)),'execute as @a at @s run playsound minecraft:block.bell.use player @s ~ ~ ~ 1 1','particle minecraft:end_rod 13680.5 75.5 -2335.5 4 1 4 0.08 55']],run(match('#timer',0),'function alba/launch'))
fn('reset','execute as @e[tag=al_hit] run data remove entity @s interaction','scoreboard players add #round alba 1',setv('#state',0),'function alba/hud','tellraw @a '+msg('新的集结已开启。'))
fn('welcome','scoreboard players operation @s alba = #round alba','function alba/leave','gamemode adventure @s',home,'title @s times 10 45 10','title @s subtitle '+msg('右键悬浮圣物 · 在绿色祭坛准备','aqua'),'title @s title '+msg('白昼圣殿'),'execute at @s run particle minecraft:end_rod ~ ~1 ~ 1 1 1 0.05 45','execute at @s run playsound minecraft:block.bell.resonate player @s ~ ~ ~ 1 1')
fn('back',home,'title @s actionbar '+msg('圣门尚未开启'))
fn('guard','tag @s remove al_ok',*[run(f'if dimension minecraft:overworld if entity @s[x={x},y=74,z={z},dx={dx},dy=65,dz={dz}]','tag @s add al_ok') for x,z,dx,dz in [(13640,-2477,80,327),(13577,-2355,206,38),(13665,-2480,30,5)]],run('unless entity @s[tag=al_ok]','function alba/back'))
fn('second','function alba/count',setv('#clock',0),'function alba/ui','function alba/gate',run(match('#state','0..1'),'execute as @a[gamemode=!spectator] at @s run function alba/protect'))
fn('protect','effect give @s minecraft:resistance 2 4 true','effect give @s minecraft:saturation 1 0 true','function alba/status')
fn('waiting','execute as @a[gamemode=!spectator] unless score @s alba = #round alba run function alba/welcome','execute as @a[gamemode=!spectator] at @s run function alba/guard','tag @a[scores={al_exit=1..}] remove al_ready','scoreboard players set @a[scores={al_exit=1..}] al_exit 0','execute as @a[gamemode=!spectator,scores={al_pick=1..5}] run function alba/pick','scoreboard players set @a[scores={al_pick=..-1}] al_pick 0','scoreboard players set @a[scores={al_pick=1..}] al_pick 0','scoreboard players enable @a al_pick',*[run(f'as @e[tag=al_btn{i},nbt={{interaction:{{}}}}]',f'function alba/click{i}') for i in range(1,8)],'function alba/count',*[run(match('#state',1)+' unless score #all alba = #'+k+' alba','function alba/cancel') for k in ['ready','start']],run(match('#state',1),'function alba/timer'))
fn('late','scoreboard players operation @s alba = #round alba','function alba/leave','gamemode adventure @s',home,tell('圣门已开启。向南穿过礼拜堂即可出发。'))
fn('tick','execute if score #state alba matches 2 as @a[gamemode=!spectator] unless score @s alba = #round alba run function alba/late','scoreboard players add #clock alba 1',run(match('#clock','20..'),'function alba/second'),run(match('#state','0..1'),'function alba/waiting'),run(match('#state',2),'function alba/active'))
fn('running',tell('冒险已开始。房主可点击下方选项召集全员。'),run('if entity '+host,'tellraw @s '+J(button('确认重置并全员返回圣殿',9,'red'))))
fn('active','execute as @e[tag=al_btn5,nbt={interaction:{}}] at @s on target if entity @s[distance=..6] run function alba/running','execute as @e[tag=al_hit,nbt={interaction:{}}] run data remove entity @s interaction','execute as @a[scores={al_pick=9},x=13680,y=77,z=-2356,distance=..7] if entity '+host+' run function alba/reset','scoreboard players set @a[scores={al_pick=1..}] al_pick 0','scoreboard players enable @a al_pick')
for f in pack.rglob('*.mcfunction'):
 s=f.read_text(encoding='utf8').replace('function alba/','function alba:').replace('on target at @s if entity','on target if entity').replace('distance=..6] if score','distance=..6] at @s if score').replace('as @e[tag=al_btn','as @e[tag=al_btn').replace('}}] run function alba:click','}}] at @s run function alba:click')
 if 'summon minecraft:text_display' in s or 'text set value' in s:s=s.replace('\\n','\\\\n')
 f.write_text(s,encoding='utf8')
sys.path.insert(0,'hall/parser')
from mecha import Mecha
mc=Mecha(version='1.20.1')
errors=0
for f in pack.rglob('*.mcfunction'):
 try:mc.parse(f.read_text(encoding='utf8'))
 except Exception as e:print(f.name,str(e)[:230]);errors+=1
print('errors',errors)
assert not errors
