scoreboard players operation @s alba = #round alba
function alba:leave
gamemode adventure @s
execute in minecraft:overworld run tp @s 13680.5 75 -2335.5 180 -8
title @s times 10 45 10
title @s subtitle {"text":"右键悬浮圣物 · 在绿色祭坛准备","color":"aqua"}
title @s title {"text":"白昼圣殿","color":"gold"}
execute at @s run particle minecraft:end_rod ~ ~1 ~ 1 1 1 0.05 45
execute at @s run playsound minecraft:block.bell.resonate player @s ~ ~ ~ 1 1
