scoreboard objectives add ac_build dummy
execute unless score #active ac_build matches 1 unless score #complete ac_build matches 1 in aurelia:training_ground run function whitecourt:begin
