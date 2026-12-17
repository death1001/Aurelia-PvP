execute if score #state alba matches 2 as @a[gamemode=!spectator] unless score @s alba = #round alba run function alba:late
scoreboard players add #clock alba 1
execute if score #clock alba matches 20.. run function alba:second
execute if score #state alba matches 0..1 run function alba:waiting
execute if score #state alba matches 2 run function alba:active
