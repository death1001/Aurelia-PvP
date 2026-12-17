execute as @a run function alba:status
scoreboard players set #state alba 2
function alba:hud
title @a title {"text":"✦ 圣门已开启 ✦","color":"gold"}
tellraw @a {"text":"向南穿过礼拜堂，从正门出发。","color":"gold"}
execute as @a at @s run playsound minecraft:block.beacon.activate player @s ~ ~ ~ 1 1
tag @a remove al_ready
