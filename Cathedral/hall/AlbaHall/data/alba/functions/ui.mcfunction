execute if loaded 13659 75 -2336 unless entity @e[tag=al_btn1,limit=1] run function alba:make1
execute if loaded 13701 75 -2336 unless entity @e[tag=al_btn2,limit=1] run function alba:make2
execute if loaded 13659 75 -2324 unless entity @e[tag=al_btn3,limit=1] run function alba:make3
execute if loaded 13701 75 -2324 unless entity @e[tag=al_btn4,limit=1] run function alba:make4
execute if loaded 13680 75 -2356 unless entity @e[tag=al_btn5,limit=1] run function alba:make5
execute if loaded 13659 75 -2348 unless entity @e[tag=al_btn6,limit=1] run function alba:make6
execute if loaded 13701 75 -2348 unless entity @e[tag=al_btn7,limit=1] run function alba:make7
execute if loaded 13680 75 -2346 unless entity @e[tag=al_banner,limit=1] run summon minecraft:text_display 13680.5 81 -2345.5 {Tags:["al_ui","al_banner"],Invulnerable:1b,billboard:"center",alignment:"center",brightness:{block:15,sky:15},shadow:1b,background:805306368,view_range:0.7f,line_width:240,text:'[{"text":"✦ 白昼圣殿 ✦\\n","color":"gold","bold":true},{"text":"已准备  ","color":"white"},{"score":{"name":"#ready","objective":"alba"}},{"text":" / "},{"score":{"name":"#all","objective":"alba"}}]',transformation:{scale:[2.3f,2.3f,2.3f],translation:[0f,0f,0f],left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f]}}
data modify entity @e[tag=al_banner,limit=1] text set value '[{"text":"✦ 白昼圣殿 ✦\\n","color":"gold","bold":true},{"text":"已准备  ","color":"white"},{"score":{"name":"#ready","objective":"alba"}},{"text":" / "},{"score":{"name":"#all","objective":"alba"}}]'
function alba:names
execute if loaded 13680 75 -2336 unless entity @e[tag=al_sun,limit=1] run function alba:ring
execute as @e[tag=al_icon] at @s run particle minecraft:end_rod ~ ~ ~ 0.25 0.25 0.25 0.005 1
