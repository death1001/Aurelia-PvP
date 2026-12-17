tag @s remove al_was
execute if entity @s[tag=al_ready] run tag @s add al_was
execute unless entity @s[tag=al_was] run tag @s add al_ready
execute if entity @s[tag=al_was] run tag @s remove al_ready
playsound minecraft:block.amethyst_block.chime player @s ~ ~ ~ 1 1
particle minecraft:happy_villager ~ ~1 ~ 0.45 0.6 0.45 0 15
function alba:status
