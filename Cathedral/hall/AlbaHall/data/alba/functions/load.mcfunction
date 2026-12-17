scoreboard objectives add alba dummy
scoreboard objectives add al_pick trigger
scoreboard objectives add al_exit minecraft.custom:minecraft.leave_game
scoreboard objectives add al_hud dummy
scoreboard objectives setdisplay sidebar al_hud
scoreboard players add #state alba 0
scoreboard players add #round alba 0
scoreboard players add #clock alba 0
execute if score #state alba matches 1 run function alba:cancel
function alba:hud
scoreboard objectives add al_slot dummy
scoreboard players add #batch alba 0
