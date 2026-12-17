execute as @a[gamemode=!spectator] unless score @s alba = #round alba run function alba:welcome
execute as @a[gamemode=!spectator] at @s run function alba:guard
tag @a[scores={al_exit=1..}] remove al_ready
scoreboard players set @a[scores={al_exit=1..}] al_exit 0
execute as @a[gamemode=!spectator,scores={al_pick=1..5}] run function alba:pick
scoreboard players set @a[scores={al_pick=..-1}] al_pick 0
scoreboard players set @a[scores={al_pick=1..}] al_pick 0
scoreboard players enable @a al_pick
execute as @e[tag=al_btn1,nbt={interaction:{}}] at @s run function alba:click1
execute as @e[tag=al_btn2,nbt={interaction:{}}] at @s run function alba:click2
execute as @e[tag=al_btn3,nbt={interaction:{}}] at @s run function alba:click3
execute as @e[tag=al_btn4,nbt={interaction:{}}] at @s run function alba:click4
execute as @e[tag=al_btn5,nbt={interaction:{}}] at @s run function alba:click5
execute as @e[tag=al_btn6,nbt={interaction:{}}] at @s run function alba:click6
execute as @e[tag=al_btn7,nbt={interaction:{}}] at @s run function alba:click7
function alba:count
execute if score #state alba matches 1 unless score #all alba = #ready alba run function alba:cancel
execute if score #state alba matches 1 unless score #all alba = #start alba run function alba:cancel
execute if score #state alba matches 1 run function alba:timer
