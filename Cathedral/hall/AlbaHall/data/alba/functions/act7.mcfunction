execute if score #state alba matches 0 run function aurelia:training/enter
execute if score #state alba matches 0 at @s run playsound minecraft:block.amethyst_block.chime player @s ~ ~ ~ 1 1.15
execute if score #state alba matches 1 run tellraw @s {"text":"启程倒计时中，暂无法进入训练场。","color":"gold"}
