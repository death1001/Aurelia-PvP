scoreboard players set #loot alba 0
execute store result score #loot alba run pvploot start
execute if score #loot alba matches 1 run function alba:launch
execute unless score #loot alba matches 1 run function alba:cancel
execute unless score #loot alba matches 1 run tellraw @a {"text":"宝箱初始化失败，已暂停启程。","color":"red"}
