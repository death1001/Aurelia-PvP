tellraw @s {"text":"选择小队 · 每队最多四名在线成员","color":"gold"}
tellraw @s [{"text":"  [赤焰] ","color":"red","clickEvent":{"action":"run_command","value":"/trigger al_pick set 1"}},{"selector":"@a[tag=al_t1]"}]
tellraw @s [{"text":"  [苍蓝] ","color":"aqua","clickEvent":{"action":"run_command","value":"/trigger al_pick set 2"}},{"selector":"@a[tag=al_t2]"}]
tellraw @s [{"text":"  [翠影] ","color":"green","clickEvent":{"action":"run_command","value":"/trigger al_pick set 3"}},{"selector":"@a[tag=al_t3]"}]
tellraw @s [{"text":"  [星辉] ","color":"light_purple","clickEvent":{"action":"run_command","value":"/trigger al_pick set 4"}},{"selector":"@a[tag=al_t4]"}]
tellraw @s {"text":"  [退出小队] ","color":"gray","clickEvent":{"action":"run_command","value":"/trigger al_pick set 5"}}
