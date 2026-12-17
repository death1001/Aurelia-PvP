execute store result score #all alba if entity @a[gamemode=!spectator]
execute store result score #ready alba if entity @a[gamemode=!spectator,tag=al_ready]
execute store result score #1 alba if entity @a[gamemode=!spectator,tag=al_t1]
execute store result score #2 alba if entity @a[gamemode=!spectator,tag=al_t2]
execute store result score #3 alba if entity @a[gamemode=!spectator,tag=al_t3]
execute store result score #4 alba if entity @a[gamemode=!spectator,tag=al_t4]
scoreboard players operation §f在线人数 al_hud = #all alba
scoreboard players operation §a已经准备 al_hud = #ready alba
scoreboard players operation §c赤焰小队 al_hud = #1 alba
scoreboard players operation §b苍蓝小队 al_hud = #2 alba
scoreboard players operation §2翠影小队 al_hud = #3 alba
scoreboard players operation §d星辉小队 al_hud = #4 alba
