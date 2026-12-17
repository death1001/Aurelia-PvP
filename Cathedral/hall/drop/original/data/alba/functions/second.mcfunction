function alba:count
scoreboard players set #clock alba 0
function alba:ui
function alba:gate
execute if score #state alba matches 0..1 run execute as @a[gamemode=!spectator] at @s run function alba:protect
