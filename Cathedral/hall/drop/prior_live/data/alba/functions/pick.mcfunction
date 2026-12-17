function alba:count
execute if score @s al_pick matches 1 if score #1 alba matches 4.. run tellraw @s {"text":"该队已满。","color":"gold"}
execute if score @s al_pick matches 1 if score #1 alba matches ..3 run function alba:join1
execute if score @s al_pick matches 2 if score #2 alba matches 4.. run tellraw @s {"text":"该队已满。","color":"gold"}
execute if score @s al_pick matches 2 if score #2 alba matches ..3 run function alba:join2
execute if score @s al_pick matches 3 if score #3 alba matches 4.. run tellraw @s {"text":"该队已满。","color":"gold"}
execute if score @s al_pick matches 3 if score #3 alba matches ..3 run function alba:join3
execute if score @s al_pick matches 4 if score #4 alba matches 4.. run tellraw @s {"text":"该队已满。","color":"gold"}
execute if score @s al_pick matches 4 if score #4 alba matches ..3 run function alba:join4
execute if score @s al_pick matches 5 run function alba:leave
execute if score @s al_pick matches 5 run tellraw @s {"text":"已退出小队。","color":"gold"}
