function alba:leave
function alba:count
scoreboard players set #min alba 4
scoreboard players operation #min alba < #1 alba
scoreboard players operation #min alba < #2 alba
scoreboard players operation #min alba < #3 alba
scoreboard players operation #min alba < #4 alba
tag @e[tag=al_pool] remove al_pool
execute if score #1 alba = #min alba if score #min alba matches ..3 run tag @e[tag=al_btn1] add al_pool
execute if score #2 alba = #min alba if score #min alba matches ..3 run tag @e[tag=al_btn2] add al_pool
execute if score #3 alba = #min alba if score #min alba matches ..3 run tag @e[tag=al_btn3] add al_pool
execute if score #4 alba = #min alba if score #min alba matches ..3 run tag @e[tag=al_btn4] add al_pool
tag @e[tag=al_pool,sort=random,limit=1] add al_draw
execute if entity @e[tag=al_draw,tag=al_btn1] run function alba:join1
execute if entity @e[tag=al_draw,tag=al_btn2] run function alba:join2
execute if entity @e[tag=al_draw,tag=al_btn3] run function alba:join3
execute if entity @e[tag=al_draw,tag=al_btn4] run function alba:join4
tag @e[tag=al_draw] remove al_draw
execute if score #min alba matches 4 run tellraw @s {"text":"所有小队均已满。","color":"gold"}
