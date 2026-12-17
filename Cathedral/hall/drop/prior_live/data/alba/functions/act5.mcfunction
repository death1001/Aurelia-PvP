function alba:count
execute unless entity @s[nbt={UUID:[I;0,12292,-1718661094,-1763573189]}] run tellraw @s {"text":"仅存档房主可以启程。","color":"gold"}
execute unless score #ready alba = #all alba run tellraw @s {"text":"还有冒险者尚未准备。","color":"gold"}
execute if entity @s[nbt={UUID:[I;0,12292,-1718661094,-1763573189]}] if score #ready alba = #all alba if score #state alba matches 0 run function alba:begin
