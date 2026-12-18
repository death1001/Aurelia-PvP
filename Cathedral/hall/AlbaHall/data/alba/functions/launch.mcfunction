execute as @a run function alba:status
scoreboard players set #state alba 2
function alba:hud
title @a title {"text":"✦ 圣门已开启 ✦","color":"gold"}
execute as @a at @s run playsound minecraft:block.beacon.activate player @s ~ ~ ~ 1 1
tag @a remove al_ready
function alba:drop/refill
execute as @a[gamemode=!spectator,sort=random] run function alba:drop/draw
pvpbattle start
