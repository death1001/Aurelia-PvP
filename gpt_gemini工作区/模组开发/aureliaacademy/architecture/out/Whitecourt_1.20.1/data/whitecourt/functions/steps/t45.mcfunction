execute unless score #active ac_build matches 1 run scoreboard players set #placed ac_build 0
execute if score #active ac_build matches 1 in aurelia:training_ground store success score #placed ac_build run place template whitecourt:t_160_32_32 464 240 -47
execute if score #active ac_build matches 1 if score #placed ac_build matches 0 run execute in aurelia:training_ground run function whitecourt:failure
execute if score #active ac_build matches 1 if score #placed ac_build matches 1 run scoreboard players add #tile ac_build 1
execute if score #active ac_build matches 1 if score #placed ac_build matches 1 run schedule function whitecourt:steps/t46 2t replace
