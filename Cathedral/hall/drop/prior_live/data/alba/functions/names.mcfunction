execute if score #state alba matches 0 run data modify entity @e[tag=al_label,x=13680,y=79,z=-2356,distance=..3,limit=1] text set value '{"text":"✦ 开始游戏 ✦ · 右键金星","color":"gold","bold":true}'
execute if score #state alba matches 1 run data modify entity @e[tag=al_label,x=13680,y=79,z=-2356,distance=..3,limit=1] text set value '{"text":"✦ 启程倒计时 ✦","color":"gold","bold":true}'
execute if score #state alba matches 2 run data modify entity @e[tag=al_label,x=13680,y=79,z=-2356,distance=..3,limit=1] text set value '{"text":"✦ 已启程 · 房主重置 ✦","color":"gold","bold":true}'
