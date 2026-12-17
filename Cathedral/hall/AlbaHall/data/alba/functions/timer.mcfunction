scoreboard players remove #timer alba 1
execute if score #timer alba matches 100 run title @a times 0 18 2
execute if score #timer alba matches 100 run title @a title {"text":"5","color":"gold"}
execute if score #timer alba matches 100 run execute as @a at @s run playsound minecraft:block.bell.use player @s ~ ~ ~ 1 1
execute if score #timer alba matches 100 run particle minecraft:end_rod 13680.5 75.5 -2335.5 4 1 4 0.08 55
execute if score #timer alba matches 80 run title @a times 0 18 2
execute if score #timer alba matches 80 run title @a title {"text":"4","color":"gold"}
execute if score #timer alba matches 80 run execute as @a at @s run playsound minecraft:block.bell.use player @s ~ ~ ~ 1 1
execute if score #timer alba matches 80 run particle minecraft:end_rod 13680.5 75.5 -2335.5 4 1 4 0.08 55
execute if score #timer alba matches 60 run title @a times 0 18 2
execute if score #timer alba matches 60 run title @a title {"text":"3","color":"gold"}
execute if score #timer alba matches 60 run execute as @a at @s run playsound minecraft:block.bell.use player @s ~ ~ ~ 1 1
execute if score #timer alba matches 60 run particle minecraft:end_rod 13680.5 75.5 -2335.5 4 1 4 0.08 55
execute if score #timer alba matches 40 run title @a times 0 18 2
execute if score #timer alba matches 40 run title @a title {"text":"2","color":"gold"}
execute if score #timer alba matches 40 run execute as @a at @s run playsound minecraft:block.bell.use player @s ~ ~ ~ 1 1
execute if score #timer alba matches 40 run particle minecraft:end_rod 13680.5 75.5 -2335.5 4 1 4 0.08 55
execute if score #timer alba matches 20 run title @a times 0 18 2
execute if score #timer alba matches 20 run title @a title {"text":"1","color":"gold"}
execute if score #timer alba matches 20 run execute as @a at @s run playsound minecraft:block.bell.use player @s ~ ~ ~ 1 1
execute if score #timer alba matches 20 run particle minecraft:end_rod 13680.5 75.5 -2335.5 4 1 4 0.08 55
execute if score #timer alba matches 0 run function alba:open_match
