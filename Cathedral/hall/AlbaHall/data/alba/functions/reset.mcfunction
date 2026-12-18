execute as @e[tag=al_hit] run data remove entity @s interaction
scoreboard players add #round alba 1
scoreboard players set #state alba 0
pvpbattle stop
function alba:hud
tellraw @a {"text":"新的集结已开启。","color":"gold"}
