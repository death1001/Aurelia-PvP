execute as @e[tag=al_btn5,nbt={interaction:{}}] at @s on target if entity @s[distance=..6] run function alba:running
execute as @e[tag=al_hit,nbt={interaction:{}}] run data remove entity @s interaction
execute as @a[scores={al_pick=9},x=13680,y=77,z=-2356,distance=..7] if entity @s[nbt={UUID:[I;0,12292,-1718661094,-1763573189]}] run function alba:reset
scoreboard players set @a[scores={al_pick=1..}] al_pick 0
scoreboard players enable @a al_pick
