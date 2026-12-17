scoreboard players operation @s alba = #round alba
function alba:leave
gamemode adventure @s
execute in minecraft:overworld run tp @s 13680.5 75 -2335.5 180 -8
tellraw @s {"text":"圣门已开启。向南穿过礼拜堂即可出发。","color":"gold"}
