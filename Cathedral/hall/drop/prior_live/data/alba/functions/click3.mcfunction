execute on target if entity @s[type=player,gamemode=!spectator,distance=..6] at @s if score #state alba matches 0..1 run function alba:act3
data remove entity @s interaction
