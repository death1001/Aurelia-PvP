import json
from pathlib import Path
out=Path(__file__).resolve().parent/'build/datapacks/AureliaTraining'
def write(path,data):
    p=out/path
    p.parent.mkdir(parents=True,exist_ok=True)
    p.write_text((data if isinstance(data,str) else json.dumps(data,ensure_ascii=False,indent=2))+'\n',encoding='utf8')
write('pack.mcmeta',dict(pack=dict(pack_format=15,description='奥瑞利亚 · 英灵演武场 I–II')))
write('data/aurelia/dimension_type/training.json',dict(ultrawarm=False,natural=False,coordinate_scale=1.0,
    has_skylight=True,has_ceiling=False,ambient_light=0.08,fixed_time=5500,piglin_safe=False,bed_works=True,
    respawn_anchor_works=False,has_raids=False,logical_height=320,min_y=0,height=320,
    infiniburn='#minecraft:infiniburn_overworld',effects='minecraft:overworld',monster_spawn_block_light_limit=0,monster_spawn_light_level=0))
write('data/aurelia/dimension/training_ground.json',dict(type='aurelia:training',generator=dict(type='minecraft:flat',
    settings=dict(biome='minecraft:the_void',features=False,lakes=False,structure_overrides=[],layers=[dict(block='minecraft:air',height=1)]))))
for fn in ['load','tick']:write('data/minecraft/tags/functions/'+fn+'.json',dict(values=['aurelia:training/'+fn]))
def func(name,cmd):write('data/aurelia/functions/training/'+name+'.mcfunction',cmd)
func('load','scoreboard objectives add training trigger')
func('enter','''execute in aurelia:training_ground run tp @s 0.5 231 44.5 180 -5
tellraw @s {"text":"英灵演武场  ·  再次输入 /trigger training 返回白昼圣殿","color":"aqua"}''')
func('leave','execute in minecraft:overworld run tp @s 13680.5 75 -2335.5 180 -8')
func('toggle','''execute if dimension aurelia:training_ground run function aurelia:training/leave
execute if dimension minecraft:overworld run function aurelia:training/enter''')
func('tick','''execute if score #state alba matches 0..1 as @a[scores={training=1..}] at @s run function aurelia:training/toggle
scoreboard players reset @a[scores={training=1..}] training
scoreboard players reset @a[scores={training=..-1}] training
execute if score #state alba matches 0..1 run scoreboard players enable @a training
execute in aurelia:training_ground as @a[distance=0..] at @s unless entity @s[y=144,dy=1024] run function aurelia:training/enter''')

